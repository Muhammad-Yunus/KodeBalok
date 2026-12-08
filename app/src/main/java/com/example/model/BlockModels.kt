package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.*
import com.squareup.moshi.JsonClass
import java.util.UUID

enum class BlockPack(val title: String) {
    BASIC("Basic Blocks"),
    INPUT_MODULES("Input Modules"),
    OUTPUT_MODULES("Output Modules"),
}

enum class BlockCategory(
    val title: String,
    val pack: BlockPack,
    val color: Color,
) {
    // Basic Blocks
    CONDITIONALS("Conditionals", BlockPack.BASIC, CatConditionalsBlue),
    LOOPS("Loops", BlockPack.BASIC, CatLoopsBlue),
    LOGIC("Logic", BlockPack.BASIC, CatLogicBlue),
    MATH("Math", BlockPack.BASIC, CatMathGreen),
    TEXT("Text", BlockPack.BASIC, CatTextGreen),
    VARIABLES("Variables", BlockPack.BASIC, CatVariablesOrange),
    ARRAY("Array", BlockPack.BASIC, CatArrayOrange),
    FUNCTION("Function", BlockPack.BASIC, CatFunctionRed),
    INPUT_OUTPUT("Input/Output", BlockPack.BASIC, CatIoPurple),
    TIME("Time", BlockPack.BASIC, CatTimeSlate),
    SERIAL("Serial", BlockPack.BASIC, CatSerialGray),
    AI("A.I", BlockPack.BASIC, CatAiCharcoal),
    ESP32_OTA("ESP32 WiFi/OTA", BlockPack.BASIC, CatEsp32Teal),

    // Input Modules
    BUTTON("Button", BlockPack.INPUT_MODULES, CatInputIndigo),
    JOYSTICK("Joystick", BlockPack.INPUT_MODULES, CatInputIndigo),
    POTENTIOMETER("Potentiometer", BlockPack.INPUT_MODULES, CatInputIndigo),
    INFRARED("Infrared", BlockPack.INPUT_MODULES, CatInputLime),
    ULTRASONIC("Ultrasonic", BlockPack.INPUT_MODULES, CatInputLime),
    MICROPHONE("Microphone", BlockPack.INPUT_MODULES, CatInputLime),
    HEART_RATE("Heart Rate", BlockPack.INPUT_MODULES, CatInputLime),
    PHOTORESISTOR("Photoresistor", BlockPack.INPUT_MODULES, CatInputPink),
    TEMP_HUMIDITY("Temp/Humidity", BlockPack.INPUT_MODULES, CatInputPink),
    SOIL_MOISTURE("Soil Moisture", BlockPack.INPUT_MODULES, CatInputPink),
    FINE_DUST("Fine Dust", BlockPack.INPUT_MODULES, CatInputPink),
    WIND_MOTOR("Wind power motor", BlockPack.INPUT_MODULES, CatInputAmber),
    SOLAR_PANEL("Solar panel", BlockPack.INPUT_MODULES, CatInputAmber),

    // Output Modules
    PIEZO_BUZZER("Piezo Buzzer", BlockPack.OUTPUT_MODULES, CatOutputCoral),
    SERVO("Servo", BlockPack.OUTPUT_MODULES, CatOutputServoOrange),
    TRAFFIC_LED("Traffic LED", BlockPack.OUTPUT_MODULES, CatOutputOlive),
    RGB_LED("3-Color LED", BlockPack.OUTPUT_MODULES, CatOutputOlive),
    NEOPIXEL("Neopixel", BlockPack.OUTPUT_MODULES, CatOutputOlive),
    SEVEN_SEGMENT("7-Segment", BlockPack.OUTPUT_MODULES, CatOutputBrown),
    DOT_MATRIX("Dot Matrix", BlockPack.OUTPUT_MODULES, CatOutputBrown),
    LCD("LCD", BlockPack.OUTPUT_MODULES, CatOutputBrown),
}

enum class BlockShapeKind {
    STATEMENT,
    C_BLOCK,
    EXPRESSION,
}

enum class Esp32Board(
    val displayName: String,
    val fqbn: String,
    val builtInLedPin: Int,
) {
    ESP32_DEVKIT("ESP32 DevKit v1", "esp32:esp32:esp32", 2),
    ESP32_S3("ESP32-S3 DevKitC", "esp32:esp32:esp32s3", 48),
    ESP32_C3("ESP32-C3 SuperMini", "esp32:esp32:esp32c3", 8),
}

data class Esp32PinInfo(
    val gpio: Int,
    val label: String,
    val supportsOutput: Boolean = true,
    val supportsAdc: Boolean = false,
    val supportsPwm: Boolean = true,
    val note: String = "",
)

object Esp32Pins {
    val allPins = listOf(
        Esp32PinInfo(2, "2", supportsOutput = true, supportsAdc = true, note = "Built-in LED"),
        Esp32PinInfo(4, "4", supportsOutput = true, supportsAdc = true),
        Esp32PinInfo(5, "5", supportsOutput = true, supportsAdc = false),
        Esp32PinInfo(12, "12", supportsOutput = true, supportsAdc = true),
        Esp32PinInfo(13, "13", supportsOutput = true, supportsAdc = true),
        Esp32PinInfo(14, "14", supportsOutput = true, supportsAdc = true),
        Esp32PinInfo(15, "15", supportsOutput = true, supportsAdc = true),
        Esp32PinInfo(16, "16", supportsOutput = true, note = "UART2 RX"),
        Esp32PinInfo(17, "17", supportsOutput = true, note = "UART2 TX"),
        Esp32PinInfo(18, "18", supportsOutput = true, note = "SPI SCK"),
        Esp32PinInfo(19, "19", supportsOutput = true, note = "SPI MISO"),
        Esp32PinInfo(21, "21", supportsOutput = true, note = "I2C SDA"),
        Esp32PinInfo(22, "22", supportsOutput = true, note = "I2C SCL"),
        Esp32PinInfo(23, "23", supportsOutput = true, note = "SPI MOSI"),
        Esp32PinInfo(25, "25", supportsOutput = true, supportsAdc = true, note = "DAC1"),
        Esp32PinInfo(26, "26", supportsOutput = true, supportsAdc = true, note = "DAC2"),
        Esp32PinInfo(27, "27", supportsOutput = true, supportsAdc = true),
        Esp32PinInfo(32, "32", supportsOutput = true, supportsAdc = true, note = "ADC1_CH4"),
        Esp32PinInfo(33, "33", supportsOutput = true, supportsAdc = true, note = "ADC1_CH5"),
        Esp32PinInfo(34, "34", supportsOutput = false, supportsAdc = true, supportsPwm = false, note = "Input only"),
        Esp32PinInfo(35, "35", supportsOutput = false, supportsAdc = true, supportsPwm = false, note = "Input only"),
        Esp32PinInfo(36, "A0", supportsOutput = false, supportsAdc = true, supportsPwm = false, note = "GPIO36 / VP"),
        Esp32PinInfo(39, "39", supportsOutput = false, supportsAdc = true, supportsPwm = false, note = "GPIO39 / VN"),
    )

    fun resolveGpioNumber(label: String): Int {
        return when (label.trim()) {
            "A0" -> 36
            "A3" -> 39
            "A4" -> 32
            "A5" -> 33
            "A6" -> 34
            "A7" -> 35
            "BuiltIn LED" -> 2
            else -> label.trim().toIntOrNull() ?: 2
        }
    }

    fun isInputOnly(gpio: Int): Boolean = gpio in listOf(34, 35, 36, 39)
}

@JsonClass(generateAdapter = true)
data class BlockParam(
    val key: String,
    val label: String,
    val kind: ParamKind,
    val value: String,
    val options: List<String> = emptyList(),
    val pluggedExpr: BlockNode? = null,
)

enum class ParamKind {
    PIN,
    NUMBER,
    STRING,
    CHAR,
    DROPDOWN,
    BOOLEAN_EXPR,
    VALUE_EXPR,
    CHECKBOX,
    IDENTIFIER,
}

@JsonClass(generateAdapter = true)
data class BlockNode(
    val id: String = UUID.randomUUID().toString(),
    val type: String,
    val categoryName: String,
    val shape: BlockShapeKind,
    val params: List<BlockParam> = emptyList(),
    val primaryChildren: List<BlockNode> = emptyList(),
    val secondaryChildren: List<BlockNode> = emptyList(),
    val hasMutator: Boolean = false,
) {
    fun category(): BlockCategory {
        return BlockCategory.entries.firstOrNull { it.name == categoryName }
            ?: BlockCategory.CONDITIONALS
    }

    fun paramValue(key: String, default: String = ""): String {
        return params.firstOrNull { it.key == key }?.value ?: default
    }

    fun param(key: String): BlockParam? = params.firstOrNull { it.key == key }
}

@JsonClass(generateAdapter = true)
data class VariableDecl(
    val name: String,
    val type: String = "int",
    val initialValue: String = "0",
    val isArray: Boolean = false,
    val arraySize: Int = 5,
)

@JsonClass(generateAdapter = true)
data class SketchProgram(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "My ESP32 Sketch",
    val boardName: String = Esp32Board.ESP32_DEVKIT.name,
    val setupBlocks: List<BlockNode> = emptyList(),
    val loopBlocks: List<BlockNode> = emptyList(),
    val customFunctions: List<BlockNode> = emptyList(),
    val variables: List<VariableDecl> = emptyList(),
    val canvasOffsetX: Float = 0f,
    val canvasOffsetY: Float = 0f,
    val canvasZoom: Float = 1f,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun board(): Esp32Board {
        return Esp32Board.entries.firstOrNull { it.name == boardName }
            ?: Esp32Board.ESP32_DEVKIT
    }
}
