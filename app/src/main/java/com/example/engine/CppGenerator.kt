package com.example.engine

import com.example.model.*

object CppGenerator {

    fun generate(program: SketchProgram): String {
        val allBlocks = collectAllBlocks(program)
        val types = allBlocks.map { it.type }.toSet()

        val includes = linkedSetOf<String>()
        val globals = mutableListOf<String>()
        val helpers = mutableListOf<String>()
        val autoSetupLines = linkedSetOf<String>()

        // Detect needed ESP32 libraries & declarations
        if (types.any { it.startsWith("esp_wifi") || it.startsWith("esp_ota") || it == "esp_bridge_start" }) {
            includes.add("#include <WiFi.h>")
        }
        if (types.any { it.startsWith("esp_ota") }) {
            includes.add("#include <ESPmDNS.h>")
            includes.add("#include <WiFiUdp.h>")
            includes.add("#include <ArduinoOTA.h>")
        }
        if ("esp_bridge_start" in types) {
            includes.add("#include <WebServer.h>")
            includes.add("#include <Update.h>")
            val httpPort = allBlocks.firstOrNull { it.type == "esp_bridge_start" }
                ?.paramValue("port", "80")?.toIntOrNull() ?: 80
            globals.add("WebServer kodebalokServer($httpPort);")
        }
        if (types.any { it.startsWith("out_servo_") }) {
            includes.add("#include <ESP32Servo.h>")
            val servoPins = allBlocks
                .filter { it.type.startsWith("out_servo_") }
                .map { Esp32Pins.resolveGpioNumber(it.paramValue("pin", "2")) }
                .distinct()
            servoPins.forEach { gpio ->
                globals.add("Servo servo_$gpio;")
                autoSetupLines.add("  servo_$gpio.attach($gpio);")
            }
        }
        if (types.any { it.startsWith("out_neopixel_") }) {
            includes.add("#include <Adafruit_NeoPixel.h>")
            allBlocks.filter { it.type == "out_neopixel_start" }.forEach { b ->
                val name = sanitizeId(b.paramValue("name", "strip"))
                val pin = Esp32Pins.resolveGpioNumber(b.paramValue("pin", "2"))
                val count = b.paramValue("count", "6")
                globals.add("Adafruit_NeoPixel $name($count, $pin, NEO_GRB + NEO_KHZ800);")
            }
        }
        if ("in_dht11" in types) {
            includes.add("#include <DHT.h>")
            val dhtPins = allBlocks.filter { it.type == "in_dht11" }
                .map { Esp32Pins.resolveGpioNumber(it.paramValue("pin", "4")) }
                .distinct()
            dhtPins.forEach { gpio ->
                globals.add("DHT dht_$gpio($gpio, DHT11);")
                autoSetupLines.add("  dht_$gpio.begin();")
            }
        }
        if (types.any { it.startsWith("out_lcd_") }) {
            includes.add("#include <Wire.h>")
            includes.add("#include <LiquidCrystal_I2C.h>")
            val addr = allBlocks.firstOrNull { it.type == "out_lcd_start" }?.paramValue("addr", "0x27") ?: "0x27"
            globals.add("LiquidCrystal_I2C lcd($addr, 16, 2);")
        }
        if (types.any { it.startsWith("out_7seg_") }) {
            includes.add("#include <TM1637Display.h>")
            allBlocks.filter { it.type == "out_7seg_start" }.forEach { b ->
                val name = sanitizeId(b.paramValue("name", "module_name"))
                val clk = Esp32Pins.resolveGpioNumber(b.paramValue("clk", "2"))
                val dio = Esp32Pins.resolveGpioNumber(b.paramValue("dio", "4"))
                globals.add("TM1637Display $name($clk, $dio);")
            }
        }
        if (types.any { it.startsWith("out_dotmatrix_") }) {
            includes.add("#include <LedControl.h>")
            allBlocks.filter { it.type == "out_dotmatrix_start" }.forEach { b ->
                val name = sanitizeId(b.paramValue("name", "module_name"))
                val din = Esp32Pins.resolveGpioNumber(b.paramValue("din", "2"))
                val cs = Esp32Pins.resolveGpioNumber(b.paramValue("cs", "4"))
                val clk = Esp32Pins.resolveGpioNumber(b.paramValue("clk", "5"))
                globals.add("LedControl $name = LedControl($din, $clk, $cs, 1);")
            }
        }
        if ("in_ultrasonic" in types) {
            helpers.add(
                """
                |float readUltrasonicCm(int trigPin, int echoPin) {
                |  pinMode(trigPin, OUTPUT);
                |  pinMode(echoPin, INPUT);
                |  digitalWrite(trigPin, LOW);
                |  delayMicroseconds(2);
                |  digitalWrite(trigPin, HIGH);
                |  delayMicroseconds(10);
                |  digitalWrite(trigPin, LOW);
                |  long duration = pulseIn(echoPin, HIGH, 30000);
                |  return duration * 0.034f / 2.0f;
                |}
                """.trimMargin()
            )
        }
        if ("in_dust" in types) {
            helpers.add(
                """
                |float readFineDustUg(int vledPin, int voutPin) {
                |  pinMode(vledPin, OUTPUT);
                |  digitalWrite(vledPin, LOW);
                |  delayMicroseconds(280);
                |  int raw = analogRead(voutPin);
                |  delayMicroseconds(40);
                |  digitalWrite(vledPin, HIGH);
                |  delayMicroseconds(9680);
                |  float voltage = raw * (3.3f / 4095.0f);
                |  return max(0.0f, (0.17f * voltage - 0.1f) * 1000.0f);
                |}
                """.trimMargin()
            )
        }
        if (types.any { it.startsWith("ai_") }) {
            globals.add("String kodebalokAiDataset = \"Auto-Driving Data\";")
            globals.add("String kodebalokAiState = \"Learning\";")
            globals.add("float kodebalokAiW1 = 0.5f, kodebalokAiW2 = 0.5f, kodebalokAiBias = 0.0f;")
        }
        if (types.any { it.startsWith("in_hr_") }) {
            globals.add("int kodebalokHeartRateBpm = 72;")
        }

        // User variables & arrays
        program.variables.forEach { v ->
            if (v.isArray) {
                globals.add("${v.type} ${sanitizeId(v.name)}[${v.arraySize}];")
            } else {
                globals.add("${v.type} ${sanitizeId(v.name)} = ${v.initialValue};")
            }
        }

        // Auto pinMode for direct GPIO blocks
        allBlocks.forEach { b ->
            when (b.type) {
                "io_digital_write", "out_buzzer_pitch", "out_buzzer_freq", "out_buzzer_stop" -> {
                    val gpio = Esp32Pins.resolveGpioNumber(b.paramValue("pin", "2"))
                    autoSetupLines.add("  pinMode($gpio, OUTPUT);")
                }
                "io_builtin_led" -> {
                    autoSetupLines.add("  pinMode(${program.board().builtInLedPin}, OUTPUT);")
                }
                "io_digital_read", "in_button_state", "in_ir_state", "in_photo_state" -> {
                    val gpio = Esp32Pins.resolveGpioNumber(b.paramValue("pin", "2"))
                    autoSetupLines.add("  pinMode($gpio, INPUT);")
                }
                "io_digital_read_pullup" -> {
                    val gpio = Esp32Pins.resolveGpioNumber(b.paramValue("pin", "2"))
                    autoSetupLines.add("  pinMode($gpio, INPUT_PULLUP);")
                }
            }
        }

        val sb = StringBuilder()
        if (includes.isNotEmpty()) {
            includes.forEach { sb.appendLine(it) }
            sb.appendLine()
        }
        if (globals.isNotEmpty()) {
            globals.forEach { sb.appendLine(it) }
            sb.appendLine()
        }
        if (helpers.isNotEmpty()) {
            helpers.forEach {
                sb.appendLine(it)
                sb.appendLine()
            }
        }

        // Custom functions
        program.customFunctions.forEach { fn ->
            val fnName = sanitizeId(fn.paramValue("name", "function_name"))
            val isReturning = fn.type == "func_define_return"
            val sig = if (isReturning) "int $fnName()" else "void $fnName()"
            sb.appendLine("$sig {")
            fn.primaryChildren.forEach { child ->
                appendStatement(sb, child, indent = 1, program = program)
            }
            if (isReturning) {
                sb.appendLine("  return ${renderParam(fn.param("ret"), program)};")
            }
            sb.appendLine("}")
            sb.appendLine()
        }

        // setup()
        sb.appendLine("void setup() {")
        autoSetupLines.forEach { sb.appendLine(it) }
        program.setupBlocks.forEach { block ->
            appendStatement(sb, block, indent = 1, program = program)
        }
        sb.appendLine("}")
        sb.appendLine()

        // loop()
        sb.appendLine("void loop() {")
        if ("esp_bridge_start" in types) {
            sb.appendLine("  kodebalokServer.handleClient();")
        }
        program.loopBlocks.forEach { block ->
            appendStatement(sb, block, indent = 1, program = program)
        }
        sb.appendLine("}")

        return sb.toString().trimEnd()
    }

    private fun appendStatement(
        sb: StringBuilder,
        block: BlockNode,
        indent: Int,
        program: SketchProgram,
    ) {
        val pad = "  ".repeat(indent)
        when (block.type) {
            "if" -> {
                val cond = renderParam(block.param("cond"), program, "true")
                sb.appendLine("${pad}if ($cond) {")
                block.primaryChildren.forEach { appendStatement(sb, it, indent + 1, program) }
                sb.appendLine("${pad}}")
            }
            "if_else" -> {
                val cond = renderParam(block.param("cond"), program, "true")
                sb.appendLine("${pad}if ($cond) {")
                block.primaryChildren.forEach { appendStatement(sb, it, indent + 1, program) }
                sb.appendLine("${pad}} else {")
                block.secondaryChildren.forEach { appendStatement(sb, it, indent + 1, program) }
                sb.appendLine("${pad}}")
            }
            "repeat" -> {
                val count = renderParam(block.param("count"), program, "10")
                sb.appendLine("${pad}for (int _rep$indent = 0; _rep$indent < $count; _rep$indent++) {")
                block.primaryChildren.forEach { appendStatement(sb, it, indent + 1, program) }
                sb.appendLine("${pad}}")
            }
            "while" -> {
                val cond = renderParam(block.param("cond"), program, "true")
                sb.appendLine("${pad}while ($cond) {")
                block.primaryChildren.forEach { appendStatement(sb, it, indent + 1, program) }
                sb.appendLine("${pad}}")
            }
            "do_while" -> {
                val cond = renderParam(block.param("cond"), program, "true")
                sb.appendLine("${pad}do {")
                block.primaryChildren.forEach { appendStatement(sb, it, indent + 1, program) }
                sb.appendLine("${pad}} while ($cond);")
            }
            "count_for" -> {
                val v = sanitizeId(block.paramValue("var", "i"))
                val from = renderParam(block.param("from"), program, "0")
                val to = renderParam(block.param("to"), program, "9")
                val by = renderParam(block.param("by"), program, "1")
                sb.appendLine("${pad}for (int $v = $from; $v <= $to; $v += $by) {")
                block.primaryChildren.forEach { appendStatement(sb, it, indent + 1, program) }
                sb.appendLine("${pad}}")
            }
            "loop_flow" -> {
                sb.appendLine("${pad}${block.paramValue("flow", "break")};")
            }
            "var_set" -> {
                val name = sanitizeId(block.paramValue("name", "sensorVal"))
                val v = renderParam(block.param("val"), program, "0")
                sb.appendLine("${pad}$name = $v;")
            }
            "array_set" -> {
                val name = sanitizeId(block.paramValue("name", "readings"))
                val idx = renderParam(block.param("idx"), program, "0")
                val v = renderParam(block.param("val"), program, "0")
                sb.appendLine("${pad}$name[$idx] = $v;")
            }
            "func_return_if" -> {
                val cond = renderParam(block.param("cond"), program, "true")
                val ret = renderParam(block.param("val"), program, "0")
                sb.appendLine("${pad}if ($cond) { return $ret; }")
            }
            "func_call" -> {
                val name = sanitizeId(block.paramValue("name", "function_name"))
                sb.appendLine("${pad}$name();")
            }
            "io_digital_write" -> {
                val pin = renderPin(block.param("pin"), program)
                val state = renderParam(block.param("state"), program, "HIGH")
                sb.appendLine("${pad}digitalWrite($pin, $state);")
            }
            "io_builtin_led" -> {
                val state = renderParam(block.param("state"), program, "HIGH")
                sb.appendLine("${pad}digitalWrite(${program.board().builtInLedPin}, $state);")
            }
            "io_analog_write" -> {
                val pin = renderPin(block.param("pin"), program)
                val v = renderParam(block.param("val"), program, "255")
                sb.appendLine("${pad}analogWrite($pin, $v);")
            }
            "time_delay_s" -> {
                val secs = renderParam(block.param("val"), program, "1")
                sb.appendLine("${pad}delay(($secs) * 1000);")
            }
            "time_delay_ms" -> {
                val ms = renderParam(block.param("val"), program, "1000")
                sb.appendLine("${pad}delay($ms);")
            }
            "time_delay_us" -> {
                val us = renderParam(block.param("val"), program, "100")
                sb.appendLine("${pad}delayMicroseconds($us);")
            }
            "time_forever" -> {
                sb.appendLine("${pad}while (true) { delay(100); }")
            }
            "serial_begin" -> {
                val baud = block.paramValue("baud", "115200")
                sb.appendLine("${pad}Serial.begin($baud);")
            }
            "serial_print" -> {
                val expr = renderParam(block.param("val"), program, "\"\"")
                val nl = block.paramValue("newline", "true") == "true"
                val fn = if (nl) "println" else "print"
                sb.appendLine("${pad}Serial.$fn($expr);")
            }
            "serial_clear" -> {
                sb.appendLine("${pad}while (Serial.available() > 0) { Serial.read(); }")
            }
            "esp_wifi_connect" -> {
                val ssid = escapeC(block.paramValue("ssid", "MyWiFi"))
                val pass = escapeC(block.paramValue("pass", "password"))
                sb.appendLine("${pad}WiFi.mode(WIFI_STA);")
                sb.appendLine("${pad}WiFi.begin(\"$ssid\", \"$pass\");")
                sb.appendLine("${pad}while (WiFi.status() != WL_CONNECTED) { delay(250); }")
            }
            "esp_ota_begin" -> {
                val host = escapeC(block.paramValue("host", "esp32-kodebalok"))
                val port = block.paramValue("port", "3232")
                sb.appendLine("${pad}ArduinoOTA.setHostname(\"$host\");")
                sb.appendLine("${pad}ArduinoOTA.setPort($port);")
                sb.appendLine("${pad}ArduinoOTA.begin();")
            }
            "esp_ota_handle" -> {
                sb.appendLine("${pad}ArduinoOTA.handle();")
            }
            "esp_bridge_start" -> {
                sb.appendLine("${pad}kodebalokServer.on(\"/ping\", [](){ kodebalokServer.send(200, \"application/json\", \"{\\\"board\\\":\\\"ESP32\\\",\\\"status\\\":\\\"ready\\\"}\"); });")
                sb.appendLine("${pad}kodebalokServer.on(\"/gpio/set\", [](){")
                sb.appendLine("${pad}  int p = kodebalokServer.arg(\"pin\").toInt();")
                sb.appendLine("${pad}  int v = kodebalokServer.arg(\"val\").toInt();")
                sb.appendLine("${pad}  String m = kodebalokServer.arg(\"mode\");")
                sb.appendLine("${pad}  if (m == \"PWM\") { analogWrite(p, v); } else { pinMode(p, OUTPUT); digitalWrite(p, v > 0 ? HIGH : LOW); }")
                sb.appendLine("${pad}  kodebalokServer.send(200, \"application/json\", \"{\\\"ok\\\":true}\");")
                sb.appendLine("${pad}});")
                sb.appendLine("${pad}kodebalokServer.begin();")
            }
            "ai_start" -> {
                val ds = escapeC(block.paramValue("dataset", "Auto-Driving Data"))
                sb.appendLine("${pad}kodebalokAiDataset = \"$ds\";")
            }
            "ai_set_state" -> {
                val st = escapeC(block.paramValue("state", "Learning"))
                sb.appendLine("${pad}kodebalokAiState = \"$st\";")
            }
            "ai_learn_data" -> {
                sb.appendLine("${pad}kodebalokAiState = \"Done\";")
            }
            "in_joystick_start" -> {
                val sw = renderPin(block.param("sw"), program)
                sb.appendLine("${pad}pinMode($sw, INPUT_PULLUP);")
            }
            "in_hr_update" -> {
                sb.appendLine("${pad}kodebalokHeartRateBpm = map(analogRead(34), 0, 4095, 55, 130);")
            }
            "out_buzzer_pitch" -> {
                val pin = renderPin(block.param("pin"), program)
                val freq = when (block.paramValue("pitch", "C")) {
                    "C" -> 262
                    "D" -> 294
                    "E" -> 330
                    "F" -> 349
                    "G" -> 392
                    "A" -> 440
                    "B" -> 494
                    else -> 523
                }
                sb.appendLine("${pad}tone($pin, $freq);")
            }
            "out_buzzer_freq" -> {
                val pin = renderPin(block.param("pin"), program)
                val freq = renderParam(block.param("freq"), program, "523")
                sb.appendLine("${pad}tone($pin, $freq);")
            }
            "out_buzzer_stop" -> {
                val pin = renderPin(block.param("pin"), program)
                sb.appendLine("${pad}noTone($pin);")
            }
            "out_servo_180_set" -> {
                val gpio = Esp32Pins.resolveGpioNumber(block.paramValue("pin", "2"))
                val angle = renderParam(block.param("angle"), program, "90")
                sb.appendLine("${pad}servo_$gpio.write($angle);")
            }
            "out_servo_180_timed" -> {
                val gpio = Esp32Pins.resolveGpioNumber(block.paramValue("pin", "2"))
                val angle = renderParam(block.param("angle"), program, "90")
                val secs = block.paramValue("secs", "1")
                sb.appendLine("${pad}servo_$gpio.write($angle);")
                sb.appendLine("${pad}delay($secs * 1000);")
            }
            "out_servo_360" -> {
                val gpio = Esp32Pins.resolveGpioNumber(block.paramValue("pin", "2"))
                val dir = block.paramValue("dir", "clockwise")
                val speed = renderParam(block.param("speed"), program, "0")
                val us = if (dir == "clockwise") "1500 + ($speed * 5)" else "1500 - ($speed * 5)"
                sb.appendLine("${pad}servo_$gpio.writeMicroseconds($us);")
            }
            "out_traffic_start" -> {
                val r = renderPin(block.param("r"), program)
                val y = renderPin(block.param("y"), program)
                val g = renderPin(block.param("g"), program)
                sb.appendLine("${pad}pinMode($r, OUTPUT); pinMode($y, OUTPUT); pinMode($g, OUTPUT);")
            }
            "out_traffic_set" -> {
                val modName = sanitizeId(block.paramValue("name", "module_name"))
                val startBlock = collectAllBlocks(program).firstOrNull {
                    it.type == "out_traffic_start" && sanitizeId(it.paramValue("name", "module_name")) == modName
                }
                val rPin = Esp32Pins.resolveGpioNumber(startBlock?.paramValue("r", "2") ?: "2")
                val yPin = Esp32Pins.resolveGpioNumber(startBlock?.paramValue("y", "4") ?: "4")
                val gPin = Esp32Pins.resolveGpioNumber(startBlock?.paramValue("g", "5") ?: "5")
                val state = block.paramValue("state", "HIGH")
                val light = block.paramValue("light", "Red")
                val pin = when (light) {
                    "Red" -> rPin
                    "Yellow" -> yPin
                    else -> gPin
                }
                sb.appendLine("${pad}digitalWrite($pin, $state);")
            }
            "out_rgb_start" -> {
                val r = renderPin(block.param("r"), program)
                val g = renderPin(block.param("g"), program)
                val b = renderPin(block.param("b"), program)
                sb.appendLine("${pad}pinMode($r, OUTPUT); pinMode($g, OUTPUT); pinMode($b, OUTPUT);")
            }
            "out_rgb_set" -> {
                val modName = sanitizeId(block.paramValue("name", "module_name"))
                val startBlock = collectAllBlocks(program).firstOrNull {
                    it.type == "out_rgb_start" && sanitizeId(it.paramValue("name", "module_name")) == modName
                }
                val rPin = Esp32Pins.resolveGpioNumber(startBlock?.paramValue("r", "2") ?: "2")
                val gPin = Esp32Pins.resolveGpioNumber(startBlock?.paramValue("g", "4") ?: "4")
                val bPin = Esp32Pins.resolveGpioNumber(startBlock?.paramValue("b", "5") ?: "5")
                val r = renderParam(block.param("r"), program, "255")
                val g = renderParam(block.param("g"), program, "0")
                val b = renderParam(block.param("b"), program, "0")
                sb.appendLine("${pad}analogWrite($rPin, $r); analogWrite($gPin, $g); analogWrite($bPin, $b);")
            }
            "out_neopixel_start" -> {
                val name = sanitizeId(block.paramValue("name", "module_name"))
                sb.appendLine("${pad}$name.begin();")
                sb.appendLine("${pad}$name.show();")
            }
            "out_neopixel_set" -> {
                val name = sanitizeId(block.paramValue("name", "module_name"))
                val idx = renderParam(block.param("idx"), program, "0")
                val r = renderParam(block.param("r"), program, "0")
                val g = renderParam(block.param("g"), program, "255")
                val b = renderParam(block.param("b"), program, "0")
                sb.appendLine("${pad}$name.setPixelColor($idx, $name.Color($r, $g, $b));")
            }
            "out_neopixel_show" -> {
                val name = sanitizeId(block.paramValue("name", "module_name"))
                sb.appendLine("${pad}$name.show();")
            }
            "out_7seg_start" -> {
                val name = sanitizeId(block.paramValue("name", "module_name"))
                sb.appendLine("${pad}$name.setBrightness(0x0f);")
            }
            "out_7seg_display" -> {
                val name = sanitizeId(block.paramValue("name", "module_name"))
                val v = renderParam(block.param("val"), program, "1234")
                sb.appendLine("${pad}$name.showNumberDec($v);")
            }
            "out_dotmatrix_start" -> {
                val name = sanitizeId(block.paramValue("name", "module_name"))
                sb.appendLine("${pad}$name.shutdown(0, false);")
                sb.appendLine("${pad}$name.setIntensity(0, 8);")
                sb.appendLine("${pad}$name.clearDisplay(0);")
            }
            "out_dotmatrix_led" -> {
                val name = sanitizeId(block.paramValue("name", "module_name"))
                val row = renderParam(block.param("row"), program, "0")
                val col = renderParam(block.param("col"), program, "0")
                val stateBool = if (block.paramValue("state", "HIGH") == "HIGH") "true" else "false"
                sb.appendLine("${pad}$name.setLed(0, $row, $col, $stateBool);")
            }
            "out_dotmatrix_clear" -> {
                val name = sanitizeId(block.paramValue("name", "module_name"))
                sb.appendLine("${pad}$name.clearDisplay(0);")
            }
            "out_lcd_start" -> {
                sb.appendLine("${pad}lcd.init();")
                sb.appendLine("${pad}lcd.backlight();")
            }
            "out_lcd_print" -> {
                val t = renderParam(block.param("text"), program, "\"Hello ESP32\"")
                sb.appendLine("${pad}lcd.setCursor(0, 0);")
                sb.appendLine("${pad}lcd.print($t);")
            }
            "out_lcd_clear" -> {
                sb.appendLine("${pad}lcd.clear();")
            }
        }
    }

    private fun renderPin(param: BlockParam?, program: SketchProgram): String {
        if (param?.pluggedExpr != null) {
            return renderExpr(param.pluggedExpr, program)
        }
        return Esp32Pins.resolveGpioNumber(param?.value ?: "2").toString()
    }

    private fun renderParam(param: BlockParam?, program: SketchProgram, fallback: String = "0"): String {
        if (param == null) return fallback
        if (param.pluggedExpr != null) return renderExpr(param.pluggedExpr, program)
        return when (param.kind) {
            ParamKind.STRING -> "\"${escapeC(param.value)}\""
            ParamKind.CHAR -> "'${param.value.firstOrNull() ?: 'A'}'"
            ParamKind.IDENTIFIER -> sanitizeId(param.value)
            ParamKind.PIN -> Esp32Pins.resolveGpioNumber(param.value).toString()
            else -> param.value.ifBlank { fallback }
        }
    }

    fun renderExpr(expr: BlockNode, program: SketchProgram): String {
        return when (expr.type) {
            "bool_literal" -> expr.paramValue("val", "true")
            "math_number" -> expr.paramValue("val", "0").ifBlank { "0" }
            "text_char" -> "'${expr.paramValue("val", "A").firstOrNull() ?: 'A'}'"
            "text_string" -> "\"${escapeC(expr.paramValue("val", ""))}\""
            "io_pin" -> Esp32Pins.resolveGpioNumber(expr.paramValue("pin", "2")).toString()
            "io_state" -> expr.paramValue("state", "HIGH")
            "var_get" -> sanitizeId(expr.paramValue("name", "sensorVal"))
            "array_get" -> "${sanitizeId(expr.paramValue("name", "readings"))}[${renderParam(expr.param("idx"), program)}]"
            "ternary" -> {
                val c = renderParam(expr.param("cond"), program, "true")
                val t = renderParam(expr.param("thenVal"), program, "1")
                val e = renderParam(expr.param("elseVal"), program, "0")
                "(($c) ? ($t) : ($e))"
            }
            "logic_compare" -> {
                val a = renderParam(expr.param("a"), program, "0")
                val op = when (expr.paramValue("op", "=")) {
                    "=" -> "=="
                    else -> expr.paramValue("op", "==")
                }
                val b = renderParam(expr.param("b"), program, "0")
                "($a $op $b)"
            }
            "logic_and_or" -> {
                val a = renderParam(expr.param("a"), program, "true")
                val op = if (expr.paramValue("op", "and") == "and") "&&" else "||"
                val b = renderParam(expr.param("b"), program, "true")
                "($a $op $b)"
            }
            "logic_not" -> "!(${renderParam(expr.param("val"), program, "true")})"
            "math_op" -> {
                val a = renderParam(expr.param("a"), program, "0")
                val op = expr.paramValue("op", "+")
                val b = renderParam(expr.param("b"), program, "0")
                "($a $op $b)"
            }
            "math_modulo" -> "(${renderParam(expr.param("a"), program, "0")} % ${renderParam(expr.param("b"), program, "2")})"
            "math_round" -> {
                val fn = when (expr.paramValue("fn", "Round")) {
                    "Floor" -> "floor"
                    "Ceil" -> "ceil"
                    "Abs" -> "fabs"
                    "Sqrt" -> "sqrt"
                    else -> "round"
                }
                val v = renderParam(expr.param("val"), program, "0")
                "$fn($v)"
            }
            "math_map" -> {
                val v = renderParam(expr.param("val"), program, "0")
                val i0 = renderParam(expr.param("inMin"), program, "0")
                val i1 = renderParam(expr.param("inMax"), program, "4095")
                val o0 = renderParam(expr.param("outMin"), program, "0")
                val o1 = renderParam(expr.param("outMax"), program, "100")
                "map($v, $i0, $i1, $o0, $o1)"
            }
            "math_random" -> "random(${renderParam(expr.param("min"), program, "1")}, ${renderParam(expr.param("max"), program, "100")} + 1)"
            "math_cast" -> {
                val c = when (expr.paramValue("cast", "Integer")) {
                    "Float" -> "float"
                    "Long" -> "long"
                    else -> "int"
                }
                "($c)(${renderParam(expr.param("val"), program, "0")})"
            }
            "text_join" -> {
                val parts = expr.params.ifEmpty {
                    listOf(
                        BlockParam("a", "Join", ParamKind.VALUE_EXPR, "\"\""),
                        BlockParam("b", "", ParamKind.VALUE_EXPR, "\"\""),
                    )
                }.joinToString(" + ") { p ->
                    "String(${renderParam(p, program, "\"\"")})"
                }
                "($parts)"
            }
            "text_length" -> "String(${renderParam(expr.param("val"), program, "\"\"")}).length()"
            "io_digital_read", "io_digital_read_pullup" -> "digitalRead(${renderPin(expr.param("pin"), program)})"
            "io_analog_read" -> "analogRead(${renderPin(expr.param("pin"), program)})"
            "time_millis" -> "millis()"
            "time_micros" -> "micros()"
            "serial_read" -> "Serial.read()"
            "serial_available" -> "Serial.available()"
            "serial_prompt" -> when (expr.paramValue("dtype", "String")) {
                "int" -> "Serial.parseInt()"
                "float" -> "Serial.parseFloat()"
                else -> "Serial.readStringUntil('\\n')"
            }
            "esp_wifi_ip" -> "WiFi.localIP().toString()"
            "ai_learning_state" -> "kodebalokAiState"
            "ai_state_lit" -> "\"${expr.paramValue("val", "Learning")}\""
            "ai_error_result" -> "(kodebalokAiState == \"Done\" ? \"Pass\" : \"Fail\")"
            "ai_result_lit" -> "\"${expr.paramValue("val", "Pass")}\""
            "ai_predict" -> "((${renderParam(expr.param("x1"), program, "0")} * kodebalokAiW1 + ${renderParam(expr.param("x2"), program, "0")} * kodebalokAiW2) + kodebalokAiBias)"
            "in_button_state" -> "digitalRead(${renderPin(expr.param("pin"), program)})"
            "in_button_lit" -> if (expr.paramValue("val", "pressed") == "pressed") "LOW" else "HIGH"
            "in_joystick_axis" -> {
                val modName = sanitizeId(expr.paramValue("name", "module_name"))
                val startBlock = collectAllBlocks(program).firstOrNull {
                    it.type == "in_joystick_start" && sanitizeId(it.paramValue("name", "module_name")) == modName
                }
                val vrx = Esp32Pins.resolveGpioNumber(startBlock?.paramValue("vrx", "A0") ?: "A0")
                val vry = Esp32Pins.resolveGpioNumber(startBlock?.paramValue("vry", "39") ?: "39")
                val sw = Esp32Pins.resolveGpioNumber(startBlock?.paramValue("sw", "2") ?: "2")
                when (expr.paramValue("axis", "X")) {
                    "X" -> "analogRead($vrx)"
                    "Y" -> "analogRead($vry)"
                    else -> "digitalRead($sw)"
                }
            }
            "in_potentiometer", "in_photo_brightness", "in_soil", "in_wind_motor", "in_solar_panel" ->
                "analogRead(${renderPin(expr.param("pin"), program)})"
            "in_ir_state", "in_photo_state" -> "digitalRead(${renderPin(expr.param("pin"), program)})"
            "in_ir_lit" -> if (expr.paramValue("val", "detected") == "detected") "LOW" else "HIGH"
            "in_ir_distance" -> "(analogRead(${renderPin(expr.param("pin"), program)}) * 0.08f)"
            "in_ultrasonic" -> "readUltrasonicCm(${renderPin(expr.param("trig"), program)}, ${renderPin(expr.param("echo"), program)})"
            "in_microphone" -> "map(analogRead(${renderPin(expr.param("pin"), program)}), 0, 4095, 0, ${renderParam(expr.param("max"), program, "7")})"
            "in_hr_value" -> "kodebalokHeartRateBpm"
            "in_photo_lit" -> if (expr.paramValue("val", "bright") == "bright") "HIGH" else "LOW"
            "in_dht11" -> {
                val gpio = Esp32Pins.resolveGpioNumber(expr.paramValue("pin", "4"))
                when (expr.paramValue("metric", "Temperature")) {
                    "Humidity" -> "dht_$gpio.readHumidity()"
                    "Discomfort" -> "(0.81f * dht_$gpio.readTemperature() + 0.01f * dht_$gpio.readHumidity() * (0.99f * dht_$gpio.readTemperature() - 14.3f) + 46.3f)"
                    else -> "dht_$gpio.readTemperature()"
                }
            }
            "in_dust" -> "readFineDustUg(${renderPin(expr.param("vled"), program)}, ${renderPin(expr.param("vout"), program)})"
            "out_servo_180_get" -> "servo_${Esp32Pins.resolveGpioNumber(expr.paramValue("pin", "2"))}.read()"
            else -> "0"
        }
    }

    fun collectAllBlocks(program: SketchProgram): List<BlockNode> {
        val out = mutableListOf<BlockNode>()
        fun walk(node: BlockNode) {
            out.add(node)
            node.params.forEach { p -> p.pluggedExpr?.let { walk(it) } }
            node.primaryChildren.forEach { walk(it) }
            node.secondaryChildren.forEach { walk(it) }
        }
        program.setupBlocks.forEach { walk(it) }
        program.loopBlocks.forEach { walk(it) }
        program.customFunctions.forEach { walk(it) }
        return out
    }

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_]"), "_")
        return if (cleaned.isEmpty() || cleaned.first().isDigit()) "v_$cleaned" else cleaned
    }

    private fun escapeC(raw: String): String {
        return raw.replace("\\", "\\\\").replace("\"", "\\\"")
    }
}
