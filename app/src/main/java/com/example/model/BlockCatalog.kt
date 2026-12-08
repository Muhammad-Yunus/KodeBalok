package com.example.model

object BlockCatalog {

    fun blocksForCategory(
        category: BlockCategory,
        variables: List<VariableDecl> = emptyList(),
        functions: List<BlockNode> = emptyList(),
    ): List<BlockNode> {
        return when (category) {
            BlockCategory.CONDITIONALS -> listOf(
                ifBlock(),
                ifElseBlock(),
                ternaryBlock(),
            )
            BlockCategory.LOOPS -> listOf(
                repeatBlock(),
                whileBlock(),
                doWhileBlock(),
                countForBlock(),
                breakBlock(),
            )
            BlockCategory.LOGIC -> listOf(
                logicCompareBlock(),
                logicAndOrBlock(),
                boolTrueBlock(),
                boolFalseBlock(),
                logicNotBlock(),
            )
            BlockCategory.MATH -> listOf(
                numberBlock(),
                mathOpBlock(),
                mathModuloBlock(),
                mathRoundBlock(),
                mathMapBlock(),
                mathRandomBlock(),
                mathCastBlock(),
            )
            BlockCategory.TEXT -> listOf(
                charBlock(),
                stringBlock(),
                textJoinBlock(),
                textLengthBlock(),
            )
            BlockCategory.VARIABLES -> buildList {
                variables.filter { !it.isArray }.forEach { v ->
                    add(varSetBlock(v.name))
                    add(varGetBlock(v.name))
                }
                if (variables.none { !it.isArray }) {
                    add(varSetBlock("sensorVal"))
                    add(varGetBlock("sensorVal"))
                }
            }
            BlockCategory.ARRAY -> buildList {
                variables.filter { it.isArray }.forEach { arr ->
                    add(arraySetBlock(arr.name))
                    add(arrayGetBlock(arr.name))
                }
                if (variables.none { it.isArray }) {
                    add(arraySetBlock("readings"))
                    add(arrayGetBlock("readings"))
                }
            }
            BlockCategory.FUNCTION -> buildList {
                add(functionDefineBlock())
                add(functionDefineReturnBlock())
                add(functionReturnIfBlock())
                functions.forEach { fn ->
                    val fnName = fn.paramValue("name", "function_name")
                    add(functionCallBlock(fnName))
                }
            }
            BlockCategory.INPUT_OUTPUT -> listOf(
                pinLiteralBlock("2"),
                digitalWriteBlock(),
                digitalReadBlock(),
                digitalReadPullupBlock(),
                builtInLedBlock(),
                analogWriteBlock(),
                analogReadBlock(),
                stateHighBlock(),
                stateLowBlock(),
            )
            BlockCategory.TIME -> listOf(
                waitSecondsBlock(),
                waitMillisBlock(),
                waitMicrosBlock(),
                elapsedMillisBlock(),
                elapsedMicrosBlock(),
                waitForeverBlock(),
            )
            BlockCategory.SERIAL -> listOf(
                serialBeginBlock(),
                serialPrintBlock(),
                serialReadBlock(),
                serialAvailableBlock(),
                serialClearBlock(),
                serialPromptBlock(),
            )
            BlockCategory.AI -> listOf(
                aiStartBlock(),
                aiSetLearningStateBlock(),
                aiLearningStateExpr(),
                aiStateOptionExpr("Learning"),
                aiStateOptionExpr("Done"),
                aiLearnDataBlock(),
                aiErrorTestResultExpr(),
                aiResultOptionExpr("Pass"),
                aiResultOptionExpr("Fail"),
                aiPredictBlock(),
            )
            BlockCategory.ESP32_OTA -> listOf(
                wifiConnectBlock(),
                otaBeginBlock(),
                otaHandleBlock(),
                espBridgeStartBlock(),
                wifiLocalIpExpr(),
            )
            BlockCategory.BUTTON -> listOf(
                pushButtonStateExpr(),
                buttonOptionExpr("pressed"),
                buttonOptionExpr("unpressed"),
            )
            BlockCategory.JOYSTICK -> listOf(
                joystickStartBlock(),
                joystickAxisExpr("X"),
                joystickAxisExpr("Y"),
            )
            BlockCategory.POTENTIOMETER -> listOf(potentiometerExpr())
            BlockCategory.INFRARED -> listOf(
                irStateExpr(),
                irOptionExpr("detected"),
                irOptionExpr("undetected"),
                irDistanceExpr(),
            )
            BlockCategory.ULTRASONIC -> listOf(ultrasonicExpr())
            BlockCategory.MICROPHONE -> listOf(microphoneExpr())
            BlockCategory.HEART_RATE -> listOf(heartRateUpdateBlock(), heartRateValueExpr())
            BlockCategory.PHOTORESISTOR -> listOf(
                photoBrightnessExpr(),
                photoStateExpr(),
                photoOptionExpr("bright"),
                photoOptionExpr("dark"),
            )
            BlockCategory.TEMP_HUMIDITY -> listOf(
                dhtExpr("Temperature"),
                dhtExpr("Humidity"),
                dhtExpr("Discomfort"),
            )
            BlockCategory.SOIL_MOISTURE -> listOf(soilMoistureExpr())
            BlockCategory.FINE_DUST -> listOf(fineDustExpr())
            BlockCategory.WIND_MOTOR -> listOf(windMotorExpr())
            BlockCategory.SOLAR_PANEL -> listOf(solarPanelExpr())
            BlockCategory.PIEZO_BUZZER -> listOf(
                buzzerPitchBlock(),
                buzzerFreqBlock(),
                buzzerStopBlock(),
            )
            BlockCategory.SERVO -> listOf(
                servo180SetBlock(),
                servo180AngleExpr(),
                servo180TimedBlock(),
                servo360RotateBlock(),
            )
            BlockCategory.TRAFFIC_LED -> listOf(
                trafficLedStartBlock(),
                trafficLedSetBlock(),
            )
            BlockCategory.RGB_LED -> listOf(
                rgbLedStartBlock(),
                rgbLedSetBlock(),
            )
            BlockCategory.NEOPIXEL -> listOf(
                neopixelStartBlock(),
                neopixelSetPixelBlock(),
                neopixelShowBlock(),
            )
            BlockCategory.SEVEN_SEGMENT -> listOf(
                sevenSegStartBlock(),
                sevenSegDisplayBlock(),
            )
            BlockCategory.DOT_MATRIX -> listOf(
                dotMatrixStartBlock(),
                dotMatrixSetLedBlock(),
                dotMatrixClearBlock(),
            )
            BlockCategory.LCD -> listOf(
                lcdStartBlock(),
                lcdPrintBlock(),
                lcdClearBlock(),
            )
        }
    }

    // Conditionals
    fun ifBlock() = BlockNode(
        type = "if",
        categoryName = BlockCategory.CONDITIONALS.name,
        shape = BlockShapeKind.C_BLOCK,
        hasMutator = true,
        params = listOf(
            BlockParam("cond", "If", ParamKind.BOOLEAN_EXPR, "true", listOf("true", "false")),
        ),
    )

    fun ifElseBlock() = BlockNode(
        type = "if_else",
        categoryName = BlockCategory.CONDITIONALS.name,
        shape = BlockShapeKind.C_BLOCK,
        hasMutator = true,
        params = listOf(
            BlockParam("cond", "If", ParamKind.BOOLEAN_EXPR, "true", listOf("true", "false")),
        ),
    )

    fun ternaryBlock() = BlockNode(
        type = "ternary",
        categoryName = BlockCategory.CONDITIONALS.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("cond", "If", ParamKind.BOOLEAN_EXPR, "true", listOf("true", "false")),
            BlockParam("thenVal", "return", ParamKind.VALUE_EXPR, "1"),
            BlockParam("elseVal", "Else", ParamKind.VALUE_EXPR, "0"),
        ),
    )

    // Loops
    fun repeatBlock() = BlockNode(
        type = "repeat",
        categoryName = BlockCategory.LOOPS.name,
        shape = BlockShapeKind.C_BLOCK,
        params = listOf(BlockParam("count", "Repeat", ParamKind.NUMBER, "10")),
    )

    fun whileBlock() = BlockNode(
        type = "while",
        categoryName = BlockCategory.LOOPS.name,
        shape = BlockShapeKind.C_BLOCK,
        params = listOf(BlockParam("cond", "While", ParamKind.BOOLEAN_EXPR, "true", listOf("true", "false"))),
    )

    fun doWhileBlock() = BlockNode(
        type = "do_while",
        categoryName = BlockCategory.LOOPS.name,
        shape = BlockShapeKind.C_BLOCK,
        params = listOf(BlockParam("cond", "While", ParamKind.BOOLEAN_EXPR, "true", listOf("true", "false"))),
    )

    fun countForBlock() = BlockNode(
        type = "count_for",
        categoryName = BlockCategory.LOOPS.name,
        shape = BlockShapeKind.C_BLOCK,
        params = listOf(
            BlockParam("var", "with", ParamKind.DROPDOWN, "i", listOf("i", "j", "k", "idx")),
            BlockParam("from", "from", ParamKind.NUMBER, "0"),
            BlockParam("to", "to", ParamKind.NUMBER, "9"),
            BlockParam("by", "by", ParamKind.NUMBER, "1"),
        ),
    )

    fun breakBlock() = BlockNode(
        type = "loop_flow",
        categoryName = BlockCategory.LOOPS.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(BlockParam("flow", "", ParamKind.DROPDOWN, "break", listOf("break", "continue"))),
    )

    // Logic
    fun logicCompareBlock() = BlockNode(
        type = "logic_compare",
        categoryName = BlockCategory.LOGIC.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("a", "", ParamKind.VALUE_EXPR, "0"),
            BlockParam("op", "", ParamKind.DROPDOWN, "=", listOf("=", "!=", "<", "<=", ">", ">=")),
            BlockParam("b", "", ParamKind.VALUE_EXPR, "0"),
        ),
    )

    fun logicAndOrBlock() = BlockNode(
        type = "logic_and_or",
        categoryName = BlockCategory.LOGIC.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("a", "", ParamKind.BOOLEAN_EXPR, "true", listOf("true", "false")),
            BlockParam("op", "", ParamKind.DROPDOWN, "and", listOf("and", "or")),
            BlockParam("b", "", ParamKind.BOOLEAN_EXPR, "true", listOf("true", "false")),
        ),
    )

    fun boolTrueBlock() = BlockNode(
        type = "bool_literal",
        categoryName = BlockCategory.LOGIC.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("val", "", ParamKind.DROPDOWN, "true", listOf("true", "false"))),
    )

    fun boolFalseBlock() = BlockNode(
        type = "bool_literal",
        categoryName = BlockCategory.LOGIC.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("val", "", ParamKind.DROPDOWN, "false", listOf("true", "false"))),
    )

    fun logicNotBlock() = BlockNode(
        type = "logic_not",
        categoryName = BlockCategory.LOGIC.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("val", "Not", ParamKind.BOOLEAN_EXPR, "true", listOf("true", "false"))),
    )

    // Math
    fun numberBlock(defaultVal: String = "0") = BlockNode(
        type = "math_number",
        categoryName = BlockCategory.MATH.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("val", "", ParamKind.NUMBER, defaultVal)),
    )

    fun mathOpBlock() = BlockNode(
        type = "math_op",
        categoryName = BlockCategory.MATH.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("a", "", ParamKind.NUMBER, "0"),
            BlockParam("op", "", ParamKind.DROPDOWN, "+", listOf("+", "-", "*", "/")),
            BlockParam("b", "", ParamKind.NUMBER, "0"),
        ),
    )

    fun mathModuloBlock() = BlockNode(
        type = "math_modulo",
        categoryName = BlockCategory.MATH.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("a", "Remainder of dividing", ParamKind.NUMBER, "0"),
            BlockParam("b", "by", ParamKind.NUMBER, "2"),
        ),
    )

    fun mathRoundBlock() = BlockNode(
        type = "math_round",
        categoryName = BlockCategory.MATH.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("fn", "", ParamKind.DROPDOWN, "Round", listOf("Round", "Floor", "Ceil", "Abs", "Sqrt")),
            BlockParam("val", "", ParamKind.NUMBER, "0"),
        ),
    )

    fun mathMapBlock() = BlockNode(
        type = "math_map",
        categoryName = BlockCategory.MATH.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("val", "Mapping range of values in", ParamKind.NUMBER, "0"),
            BlockParam("inMin", "converted from", ParamKind.NUMBER, "0"),
            BlockParam("inMax", "~", ParamKind.NUMBER, "1023"),
            BlockParam("outMin", "to", ParamKind.NUMBER, "0"),
            BlockParam("outMax", "~", ParamKind.NUMBER, "100"),
        ),
    )

    fun mathRandomBlock() = BlockNode(
        type = "math_random",
        categoryName = BlockCategory.MATH.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("min", "Random number from", ParamKind.NUMBER, "1"),
            BlockParam("max", "to", ParamKind.NUMBER, "100"),
        ),
    )

    fun mathCastBlock() = BlockNode(
        type = "math_cast",
        categoryName = BlockCategory.MATH.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("cast", "", ParamKind.DROPDOWN, "Integer", listOf("Integer", "Float", "Long")),
            BlockParam("val", "", ParamKind.NUMBER, "0"),
        ),
    )

    // Text
    fun charBlock() = BlockNode(
        type = "text_char",
        categoryName = BlockCategory.TEXT.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("val", "", ParamKind.CHAR, "A")),
    )

    fun stringBlock(defaultText: String = "Enter a string") = BlockNode(
        type = "text_string",
        categoryName = BlockCategory.TEXT.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("val", "", ParamKind.STRING, defaultText)),
    )

    fun textJoinBlock() = BlockNode(
        type = "text_join",
        categoryName = BlockCategory.TEXT.name,
        shape = BlockShapeKind.EXPRESSION,
        hasMutator = true,
        params = listOf(
            BlockParam("a", "Join", ParamKind.VALUE_EXPR, "\"Hello \""),
            BlockParam("b", "", ParamKind.VALUE_EXPR, "\"ESP32\""),
        ),
    )

    fun textLengthBlock() = BlockNode(
        type = "text_length",
        categoryName = BlockCategory.TEXT.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("val", "Length of a string", ParamKind.STRING, "Hello")),
    )

    // Variables & Arrays
    fun varSetBlock(name: String) = BlockNode(
        type = "var_set",
        categoryName = BlockCategory.VARIABLES.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("name", "Set", ParamKind.IDENTIFIER, name),
            BlockParam("val", "to", ParamKind.NUMBER, "0"),
        ),
    )

    fun varGetBlock(name: String) = BlockNode(
        type = "var_get",
        categoryName = BlockCategory.VARIABLES.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("name", "", ParamKind.IDENTIFIER, name)),
    )

    fun arraySetBlock(name: String) = BlockNode(
        type = "array_set",
        categoryName = BlockCategory.ARRAY.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("name", "Array", ParamKind.IDENTIFIER, name),
            BlockParam("idx", "[", ParamKind.NUMBER, "0"),
            BlockParam("val", "] =", ParamKind.NUMBER, "0"),
        ),
    )

    fun arrayGetBlock(name: String) = BlockNode(
        type = "array_get",
        categoryName = BlockCategory.ARRAY.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("name", "Array", ParamKind.IDENTIFIER, name),
            BlockParam("idx", "[", ParamKind.NUMBER, "0"),
        ),
    )

    // Function
    fun functionDefineBlock() = BlockNode(
        type = "func_define",
        categoryName = BlockCategory.FUNCTION.name,
        shape = BlockShapeKind.C_BLOCK,
        hasMutator = true,
        params = listOf(BlockParam("name", "Function", ParamKind.IDENTIFIER, "function_name")),
    )

    fun functionDefineReturnBlock() = BlockNode(
        type = "func_define_return",
        categoryName = BlockCategory.FUNCTION.name,
        shape = BlockShapeKind.C_BLOCK,
        hasMutator = true,
        params = listOf(
            BlockParam("name", "Function", ParamKind.IDENTIFIER, "function_name"),
            BlockParam("ret", "return", ParamKind.VALUE_EXPR, "0"),
        ),
    )

    fun functionReturnIfBlock() = BlockNode(
        type = "func_return_if",
        categoryName = BlockCategory.FUNCTION.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("cond", "If", ParamKind.BOOLEAN_EXPR, "true", listOf("true", "false")),
            BlockParam("val", "return", ParamKind.VALUE_EXPR, "0"),
        ),
    )

    fun functionCallBlock(name: String) = BlockNode(
        type = "func_call",
        categoryName = BlockCategory.FUNCTION.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(BlockParam("name", "Call", ParamKind.IDENTIFIER, name)),
    )

    // Input/Output
    fun pinLiteralBlock(pin: String = "2") = BlockNode(
        type = "io_pin",
        categoryName = BlockCategory.INPUT_OUTPUT.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("pin", "", ParamKind.PIN, pin)),
    )

    fun digitalWriteBlock(pin: String = "2", state: String = "HIGH") = BlockNode(
        type = "io_digital_write",
        categoryName = BlockCategory.INPUT_OUTPUT.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("pin", "Set digital pin#", ParamKind.PIN, pin),
            BlockParam("state", "to", ParamKind.DROPDOWN, state, listOf("HIGH", "LOW")),
        ),
    )

    fun digitalReadBlock() = BlockNode(
        type = "io_digital_read",
        categoryName = BlockCategory.INPUT_OUTPUT.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("pin", "Read digital pin#", ParamKind.PIN, "2")),
    )

    fun digitalReadPullupBlock() = BlockNode(
        type = "io_digital_read_pullup",
        categoryName = BlockCategory.INPUT_OUTPUT.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("pin", "Read digital with Pull-up pin#", ParamKind.PIN, "2")),
    )

    fun builtInLedBlock() = BlockNode(
        type = "io_builtin_led",
        categoryName = BlockCategory.INPUT_OUTPUT.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("led", "Set", ParamKind.DROPDOWN, "BuiltIn LED", listOf("BuiltIn LED")),
            BlockParam("state", "to", ParamKind.DROPDOWN, "HIGH", listOf("HIGH", "LOW")),
        ),
    )

    fun analogWriteBlock() = BlockNode(
        type = "io_analog_write",
        categoryName = BlockCategory.INPUT_OUTPUT.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("pin", "Set analog value pin#", ParamKind.PIN, "2"),
            BlockParam("val", "to", ParamKind.NUMBER, "255"),
        ),
    )

    fun analogReadBlock() = BlockNode(
        type = "io_analog_read",
        categoryName = BlockCategory.INPUT_OUTPUT.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("pin", "Read analog pin#", ParamKind.PIN, "34")),
    )

    fun stateHighBlock() = BlockNode(
        type = "io_state",
        categoryName = BlockCategory.INPUT_OUTPUT.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("state", "", ParamKind.DROPDOWN, "HIGH", listOf("HIGH", "LOW"))),
    )

    fun stateLowBlock() = BlockNode(
        type = "io_state",
        categoryName = BlockCategory.INPUT_OUTPUT.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("state", "", ParamKind.DROPDOWN, "LOW", listOf("HIGH", "LOW"))),
    )

    // Time
    fun waitSecondsBlock(secs: String = "1") = BlockNode(
        type = "time_delay_s",
        categoryName = BlockCategory.TIME.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(BlockParam("val", "Wait", ParamKind.NUMBER, secs)),
    )

    fun waitMillisBlock() = BlockNode(
        type = "time_delay_ms",
        categoryName = BlockCategory.TIME.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(BlockParam("val", "Wait", ParamKind.NUMBER, "1000")),
    )

    fun waitMicrosBlock() = BlockNode(
        type = "time_delay_us",
        categoryName = BlockCategory.TIME.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(BlockParam("val", "Wait", ParamKind.NUMBER, "100")),
    )

    fun elapsedMillisBlock() = BlockNode(
        type = "time_millis",
        categoryName = BlockCategory.TIME.name,
        shape = BlockShapeKind.EXPRESSION,
    )

    fun elapsedMicrosBlock() = BlockNode(
        type = "time_micros",
        categoryName = BlockCategory.TIME.name,
        shape = BlockShapeKind.EXPRESSION,
    )

    fun waitForeverBlock() = BlockNode(
        type = "time_forever",
        categoryName = BlockCategory.TIME.name,
        shape = BlockShapeKind.STATEMENT,
    )

    // Serial
    fun serialBeginBlock(baud: String = "115200") = BlockNode(
        type = "serial_begin",
        categoryName = BlockCategory.SERIAL.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(BlockParam("baud", "Serial begin : baudrate", ParamKind.DROPDOWN, baud, listOf("9600", "57600", "115200", "230400", "460800", "921600"))),
    )

    fun serialPrintBlock() = BlockNode(
        type = "serial_print",
        categoryName = BlockCategory.SERIAL.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("val", "Print", ParamKind.VALUE_EXPR, "\"Hello ESP32\""),
            BlockParam("newline", "Add a newline", ParamKind.CHECKBOX, "true"),
        ),
    )

    fun serialReadBlock() = BlockNode(
        type = "serial_read",
        categoryName = BlockCategory.SERIAL.name,
        shape = BlockShapeKind.EXPRESSION,
    )

    fun serialAvailableBlock() = BlockNode(
        type = "serial_available",
        categoryName = BlockCategory.SERIAL.name,
        shape = BlockShapeKind.EXPRESSION,
    )

    fun serialClearBlock() = BlockNode(
        type = "serial_clear",
        categoryName = BlockCategory.SERIAL.name,
        shape = BlockShapeKind.STATEMENT,
    )

    fun serialPromptBlock() = BlockNode(
        type = "serial_prompt",
        categoryName = BlockCategory.SERIAL.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("prompt", "", ParamKind.STRING, "Enter a string"),
            BlockParam("dtype", "Entered", ParamKind.DROPDOWN, "String", listOf("String", "int", "float")),
        ),
    )

    // AI
    fun aiStartBlock() = BlockNode(
        type = "ai_start",
        categoryName = BlockCategory.AI.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(BlockParam("dataset", "AI Start : Set the data to", ParamKind.DROPDOWN, "Auto-Driving Data", listOf("Auto-Driving Data", "Gesture Data", "Sensor Anomaly"))),
    )

    fun aiSetLearningStateBlock() = BlockNode(
        type = "ai_set_state",
        categoryName = BlockCategory.AI.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(BlockParam("state", "Set the learning state to", ParamKind.DROPDOWN, "Learning", listOf("Learning", "Done"))),
    )

    fun aiLearningStateExpr() = BlockNode(
        type = "ai_learning_state",
        categoryName = BlockCategory.AI.name,
        shape = BlockShapeKind.EXPRESSION,
    )

    fun aiStateOptionExpr(v: String) = BlockNode(
        type = "ai_state_lit",
        categoryName = BlockCategory.AI.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("val", "", ParamKind.DROPDOWN, v, listOf("Learning", "Done"))),
    )

    fun aiLearnDataBlock() = BlockNode(
        type = "ai_learn_data",
        categoryName = BlockCategory.AI.name,
        shape = BlockShapeKind.STATEMENT,
    )

    fun aiErrorTestResultExpr() = BlockNode(
        type = "ai_error_result",
        categoryName = BlockCategory.AI.name,
        shape = BlockShapeKind.EXPRESSION,
    )

    fun aiResultOptionExpr(v: String) = BlockNode(
        type = "ai_result_lit",
        categoryName = BlockCategory.AI.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("val", "", ParamKind.DROPDOWN, v, listOf("Pass", "Fail"))),
    )

    fun aiPredictBlock() = BlockNode(
        type = "ai_predict",
        categoryName = BlockCategory.AI.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("x1", "Predicted results of enter", ParamKind.NUMBER, "0"),
            BlockParam("x2", "", ParamKind.NUMBER, "0"),
        ),
    )

    // ESP32 Wi-Fi & OTA
    fun wifiConnectBlock() = BlockNode(
        type = "esp_wifi_connect",
        categoryName = BlockCategory.ESP32_OTA.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("ssid", "WiFi SSID", ParamKind.STRING, "MyWiFi"),
            BlockParam("pass", "Password", ParamKind.STRING, "password"),
        ),
    )

    fun otaBeginBlock() = BlockNode(
        type = "esp_ota_begin",
        categoryName = BlockCategory.ESP32_OTA.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("host", "OTA Hostname", ParamKind.STRING, "esp32-kodebalok"),
            BlockParam("port", "Port", ParamKind.NUMBER, "3232"),
        ),
    )

    fun otaHandleBlock() = BlockNode(
        type = "esp_ota_handle",
        categoryName = BlockCategory.ESP32_OTA.name,
        shape = BlockShapeKind.STATEMENT,
    )

    fun espBridgeStartBlock() = BlockNode(
        type = "esp_bridge_start",
        categoryName = BlockCategory.ESP32_OTA.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(BlockParam("port", "GPIO & WebOTA HTTP Port", ParamKind.NUMBER, "80")),
    )

    fun wifiLocalIpExpr() = BlockNode(
        type = "esp_wifi_ip",
        categoryName = BlockCategory.ESP32_OTA.name,
        shape = BlockShapeKind.EXPRESSION,
    )

    // Input Modules
    fun pushButtonStateExpr() = BlockNode(
        type = "in_button_state",
        categoryName = BlockCategory.BUTTON.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("pin", "Push Button - pin", ParamKind.PIN, "2")),
    )

    fun buttonOptionExpr(v: String) = BlockNode(
        type = "in_button_lit",
        categoryName = BlockCategory.BUTTON.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("val", "", ParamKind.DROPDOWN, v, listOf("pressed", "unpressed"))),
    )

    fun joystickStartBlock() = BlockNode(
        type = "in_joystick_start",
        categoryName = BlockCategory.JOYSTICK.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("name", "Joystick : Start Name", ParamKind.IDENTIFIER, "module_name"),
            BlockParam("vrx", "VRx", ParamKind.PIN, "A0"),
            BlockParam("vry", "VRy", ParamKind.PIN, "39"),
            BlockParam("sw", "SW", ParamKind.PIN, "2"),
        ),
    )

    fun joystickAxisExpr(axis: String) = BlockNode(
        type = "in_joystick_axis",
        categoryName = BlockCategory.JOYSTICK.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("name", "Joystick", ParamKind.IDENTIFIER, "module_name"),
            BlockParam("axis", "axis", ParamKind.DROPDOWN, axis, listOf("X", "Y", "SW")),
        ),
    )

    fun potentiometerExpr() = BlockNode(
        type = "in_potentiometer",
        categoryName = BlockCategory.POTENTIOMETER.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("pin", "Potentiometer - pin", ParamKind.PIN, "A0")),
    )

    fun irStateExpr() = BlockNode(
        type = "in_ir_state",
        categoryName = BlockCategory.INFRARED.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("pin", "Infrared - pin", ParamKind.PIN, "2")),
    )

    fun irOptionExpr(v: String) = BlockNode(
        type = "in_ir_lit",
        categoryName = BlockCategory.INFRARED.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("val", "", ParamKind.DROPDOWN, v, listOf("detected", "undetected"))),
    )

    fun irDistanceExpr() = BlockNode(
        type = "in_ir_distance",
        categoryName = BlockCategory.INFRARED.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("pin", "Infrared pin", ParamKind.PIN, "A0")),
    )

    fun ultrasonicExpr() = BlockNode(
        type = "in_ultrasonic",
        categoryName = BlockCategory.ULTRASONIC.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("trig", "Ultrasonic - Trig", ParamKind.PIN, "2"),
            BlockParam("echo", "Echo", ParamKind.PIN, "4"),
        ),
    )

    fun microphoneExpr() = BlockNode(
        type = "in_microphone",
        categoryName = BlockCategory.MICROPHONE.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("pin", "Microphone - pin", ParamKind.PIN, "A0"),
            BlockParam("max", "range : 0 ~", ParamKind.NUMBER, "7"),
        ),
    )

    fun heartRateUpdateBlock() = BlockNode(
        type = "in_hr_update",
        categoryName = BlockCategory.HEART_RATE.name,
        shape = BlockShapeKind.STATEMENT,
    )

    fun heartRateValueExpr() = BlockNode(
        type = "in_hr_value",
        categoryName = BlockCategory.HEART_RATE.name,
        shape = BlockShapeKind.EXPRESSION,
    )

    fun photoBrightnessExpr() = BlockNode(
        type = "in_photo_brightness",
        categoryName = BlockCategory.PHOTORESISTOR.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("pin", "Photoresistor - pin", ParamKind.PIN, "A0")),
    )

    fun photoStateExpr() = BlockNode(
        type = "in_photo_state",
        categoryName = BlockCategory.PHOTORESISTOR.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("pin", "Photoresistor - pin", ParamKind.PIN, "2")),
    )

    fun photoOptionExpr(v: String) = BlockNode(
        type = "in_photo_lit",
        categoryName = BlockCategory.PHOTORESISTOR.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("val", "", ParamKind.DROPDOWN, v, listOf("bright", "dark"))),
    )

    fun dhtExpr(metric: String) = BlockNode(
        type = "in_dht11",
        categoryName = BlockCategory.TEMP_HUMIDITY.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("pin", "DHT11 - pin", ParamKind.PIN, "4"),
            BlockParam("metric", ":", ParamKind.DROPDOWN, metric, listOf("Temperature", "Humidity", "Discomfort")),
        ),
    )

    fun soilMoistureExpr() = BlockNode(
        type = "in_soil",
        categoryName = BlockCategory.SOIL_MOISTURE.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("pin", "Soil Moisture - pin", ParamKind.PIN, "A0")),
    )

    fun fineDustExpr() = BlockNode(
        type = "in_dust",
        categoryName = BlockCategory.FINE_DUST.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(
            BlockParam("vled", "Fine Dust - Vled", ParamKind.PIN, "2"),
            BlockParam("vout", "Vout", ParamKind.PIN, "A0"),
        ),
    )

    fun windMotorExpr() = BlockNode(
        type = "in_wind_motor",
        categoryName = BlockCategory.WIND_MOTOR.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("pin", "Wind motor pin", ParamKind.PIN, "A0")),
    )

    fun solarPanelExpr() = BlockNode(
        type = "in_solar_panel",
        categoryName = BlockCategory.SOLAR_PANEL.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("pin", "Solar panel pin", ParamKind.PIN, "A0")),
    )

    // Output Modules
    fun buzzerPitchBlock() = BlockNode(
        type = "out_buzzer_pitch",
        categoryName = BlockCategory.PIEZO_BUZZER.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("pin", "Passive Buzzer - pin", ParamKind.PIN, "2"),
            BlockParam("pitch", "tone : Pitch", ParamKind.DROPDOWN, "C", listOf("C", "D", "E", "F", "G", "A", "B", "C5")),
        ),
    )

    fun buzzerFreqBlock() = BlockNode(
        type = "out_buzzer_freq",
        categoryName = BlockCategory.PIEZO_BUZZER.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("pin", "Passive Buzzer - pin", ParamKind.PIN, "2"),
            BlockParam("freq", "tone : Frequency", ParamKind.NUMBER, "523"),
        ),
    )

    fun buzzerStopBlock() = BlockNode(
        type = "out_buzzer_stop",
        categoryName = BlockCategory.PIEZO_BUZZER.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(BlockParam("pin", "Passive Buzzer - pin", ParamKind.PIN, "2")),
    )

    fun servo180SetBlock() = BlockNode(
        type = "out_servo_180_set",
        categoryName = BlockCategory.SERVO.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("pin", "180° Servo Motor - pin", ParamKind.PIN, "2"),
            BlockParam("angle", "Set the angle", ParamKind.NUMBER, "90"),
        ),
    )

    fun servo180AngleExpr() = BlockNode(
        type = "out_servo_180_get",
        categoryName = BlockCategory.SERVO.name,
        shape = BlockShapeKind.EXPRESSION,
        params = listOf(BlockParam("pin", "180° Servo Motor - pin", ParamKind.PIN, "2")),
    )

    fun servo180TimedBlock() = BlockNode(
        type = "out_servo_180_timed",
        categoryName = BlockCategory.SERVO.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("pin", "180° servo motor pin moves at", ParamKind.PIN, "2"),
            BlockParam("angle", "angle", ParamKind.NUMBER, "90"),
            BlockParam("secs", "degrees for", ParamKind.DROPDOWN, "1", listOf("1", "2", "3", "5")),
        ),
    )

    fun servo360RotateBlock() = BlockNode(
        type = "out_servo_360",
        categoryName = BlockCategory.SERVO.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("pin", "360° Servo Motor - pin", ParamKind.PIN, "2"),
            BlockParam("dir", "Rotate", ParamKind.DROPDOWN, "clockwise", listOf("clockwise", "counterclockwise")),
            BlockParam("speed", "Speed", ParamKind.NUMBER, "0"),
        ),
    )

    fun trafficLedStartBlock() = BlockNode(
        type = "out_traffic_start",
        categoryName = BlockCategory.TRAFFIC_LED.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("name", "Traffic LED : Start name", ParamKind.IDENTIFIER, "module_name"),
            BlockParam("r", "R", ParamKind.PIN, "2"),
            BlockParam("y", "Y", ParamKind.PIN, "4"),
            BlockParam("g", "G", ParamKind.PIN, "5"),
        ),
    )

    fun trafficLedSetBlock() = BlockNode(
        type = "out_traffic_set",
        categoryName = BlockCategory.TRAFFIC_LED.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("name", "Traffic LED", ParamKind.IDENTIFIER, "module_name"),
            BlockParam("light", "set", ParamKind.DROPDOWN, "Red", listOf("Red", "Yellow", "Green")),
            BlockParam("state", "", ParamKind.DROPDOWN, "HIGH", listOf("HIGH", "LOW")),
        ),
    )

    fun rgbLedStartBlock() = BlockNode(
        type = "out_rgb_start",
        categoryName = BlockCategory.RGB_LED.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("name", "3-Color LED : Start name", ParamKind.IDENTIFIER, "module_name"),
            BlockParam("r", "R", ParamKind.PIN, "2"),
            BlockParam("g", "G", ParamKind.PIN, "4"),
            BlockParam("b", "B", ParamKind.PIN, "5"),
        ),
    )

    fun rgbLedSetBlock() = BlockNode(
        type = "out_rgb_set",
        categoryName = BlockCategory.RGB_LED.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("name", "3-Color LED", ParamKind.IDENTIFIER, "module_name"),
            BlockParam("r", "R", ParamKind.NUMBER, "255"),
            BlockParam("g", "G", ParamKind.NUMBER, "0"),
            BlockParam("b", "B", ParamKind.NUMBER, "0"),
        ),
    )

    fun neopixelStartBlock() = BlockNode(
        type = "out_neopixel_start",
        categoryName = BlockCategory.NEOPIXEL.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("pin", "Neopixel - pin", ParamKind.PIN, "2"),
            BlockParam("name", "Start name", ParamKind.IDENTIFIER, "module_name"),
            BlockParam("count", "#", ParamKind.NUMBER, "6"),
        ),
    )

    fun neopixelSetPixelBlock() = BlockNode(
        type = "out_neopixel_set",
        categoryName = BlockCategory.NEOPIXEL.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("name", "Neopixel", ParamKind.IDENTIFIER, "module_name"),
            BlockParam("idx", "pixel", ParamKind.NUMBER, "0"),
            BlockParam("r", "R", ParamKind.NUMBER, "0"),
            BlockParam("g", "G", ParamKind.NUMBER, "255"),
            BlockParam("b", "B", ParamKind.NUMBER, "0"),
        ),
    )

    fun neopixelShowBlock() = BlockNode(
        type = "out_neopixel_show",
        categoryName = BlockCategory.NEOPIXEL.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(BlockParam("name", "Neopixel show", ParamKind.IDENTIFIER, "module_name")),
    )

    fun sevenSegStartBlock() = BlockNode(
        type = "out_7seg_start",
        categoryName = BlockCategory.SEVEN_SEGMENT.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("name", "7-Segment : Start name", ParamKind.IDENTIFIER, "module_name"),
            BlockParam("clk", "CLK", ParamKind.PIN, "2"),
            BlockParam("dio", "DIO", ParamKind.PIN, "4"),
        ),
    )

    fun sevenSegDisplayBlock() = BlockNode(
        type = "out_7seg_display",
        categoryName = BlockCategory.SEVEN_SEGMENT.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("name", "7-Segment", ParamKind.IDENTIFIER, "module_name"),
            BlockParam("val", "display", ParamKind.NUMBER, "1234"),
        ),
    )

    fun dotMatrixStartBlock() = BlockNode(
        type = "out_dotmatrix_start",
        categoryName = BlockCategory.DOT_MATRIX.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("name", "Dotmatrix : Start name", ParamKind.IDENTIFIER, "module_name"),
            BlockParam("din", "DIN", ParamKind.PIN, "2"),
            BlockParam("cs", "CS", ParamKind.PIN, "4"),
            BlockParam("clk", "CLK", ParamKind.PIN, "5"),
        ),
    )

    fun dotMatrixSetLedBlock() = BlockNode(
        type = "out_dotmatrix_led",
        categoryName = BlockCategory.DOT_MATRIX.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(
            BlockParam("name", "Dotmatrix", ParamKind.IDENTIFIER, "module_name"),
            BlockParam("row", "row", ParamKind.NUMBER, "0"),
            BlockParam("col", "col", ParamKind.NUMBER, "0"),
            BlockParam("state", "set", ParamKind.DROPDOWN, "HIGH", listOf("HIGH", "LOW")),
        ),
    )

    fun dotMatrixClearBlock() = BlockNode(
        type = "out_dotmatrix_clear",
        categoryName = BlockCategory.DOT_MATRIX.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(BlockParam("name", "Dotmatrix clear", ParamKind.IDENTIFIER, "module_name")),
    )

    fun lcdStartBlock() = BlockNode(
        type = "out_lcd_start",
        categoryName = BlockCategory.LCD.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(BlockParam("addr", "LCD : Start address", ParamKind.DROPDOWN, "0x27", listOf("0x27", "0x3F"))),
    )

    fun lcdPrintBlock() = BlockNode(
        type = "out_lcd_print",
        categoryName = BlockCategory.LCD.name,
        shape = BlockShapeKind.STATEMENT,
        params = listOf(BlockParam("text", "LCD print", ParamKind.STRING, "Hello ESP32")),
    )

    fun lcdClearBlock() = BlockNode(
        type = "out_lcd_clear",
        categoryName = BlockCategory.LCD.name,
        shape = BlockShapeKind.STATEMENT,
    )
}
