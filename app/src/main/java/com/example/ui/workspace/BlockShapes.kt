package com.example.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*
import com.example.ui.workspace.BlocklyGerasPaths.drawGerasBlock
import com.example.viewmodel.DropSlot
import kotlin.math.max

fun BlockNode.isInitializerStatement(): Boolean {
    return type == "serial_begin" ||
        type == "serial_clear" ||
        type == "ai_start" ||
        type == "ai_set_state" ||
        type == "ai_learn_data" ||
        type == "in_hr_update" ||
        type == "esp_wifi_connect" ||
        type == "esp_ota_begin" ||
        type == "esp_bridge_start" ||
        type.endsWith("_start")
}

fun BlockNode.isTerminalStatement(): Boolean {
    return type == "loop_flow" || type == "time_forever"
}

@Composable
fun BlockChipRow(
    block: BlockNode,
    program: SketchProgram,
    isInteractive: Boolean,
    hoveredSlot: DropSlot?,
    onRegisterSlot: (DropSlot, Rect) -> Unit,
    onParamClick: (BlockNode, BlockParam) -> Unit,
    onMutatorClick: (BlockNode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val parentColor = block.category().color
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (block.hasMutator) {
            Box(
                modifier = Modifier
                    .size(19.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF2855D6))
                    .then(
                        if (isInteractive) Modifier.clickable { onMutatorClick(block) } else Modifier
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Configure block",
                    tint = PureWhite,
                    modifier = Modifier.size(13.dp),
                )
            }
        }

        when (block.type) {
            "if", "if_else" -> {
                BlockText("If")
                ParamChipOrSocket(block, block.param("cond")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("then")
            }
            "ternary" -> {
                BlockText("If")
                ParamChipOrSocket(block, block.param("cond")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("is true : return")
                ParamChipOrSocket(block, block.param("thenVal")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("Else : return")
                ParamChipOrSocket(block, block.param("elseVal")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
            }
            "repeat" -> {
                BlockText("Repeat")
                ParamChipOrSocket(block, block.param("count")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("times")
            }
            "while" -> {
                BlockText("While")
                ParamChipOrSocket(block, block.param("cond")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("is true")
            }
            "do_while" -> {
                Spacer(Modifier.height(2.dp))
            }
            "count_for" -> {
                BlockText("Count with")
                ParamChipOrSocket(block, block.param("var")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("from")
                ParamChipOrSocket(block, block.param("from")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("to")
                ParamChipOrSocket(block, block.param("to")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("by")
                ParamChipOrSocket(block, block.param("by")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
            }
            "logic_compare", "logic_and_or", "math_op" -> {
                block.params.forEach { p ->
                    ParamChipOrSocket(block, p, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                }
            }
            "math_modulo" -> {
                BlockText("Remainder of dividing")
                ParamChipOrSocket(block, block.param("a")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("by")
                ParamChipOrSocket(block, block.param("b")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
            }
            "math_round" -> {
                ParamChipOrSocket(block, block.param("fn")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                ParamChipOrSocket(block, block.param("val")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("to decimal places")
            }
            "math_map" -> {
                BlockText("Mapping range of values in")
                ParamChipOrSocket(block, block.param("val")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("converted from")
                ParamChipOrSocket(block, block.param("inMin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("~")
                ParamChipOrSocket(block, block.param("inMax")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("to")
                ParamChipOrSocket(block, block.param("outMin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("~")
                ParamChipOrSocket(block, block.param("outMax")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
            }
            "math_random" -> {
                BlockText("Random number from")
                ParamChipOrSocket(block, block.param("min")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("to")
                ParamChipOrSocket(block, block.param("max")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
            }
            "text_char", "text_string" -> {
                BlockText("“")
                val p = block.params.first()
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF9ED5B4))
                        .then(
                            if (isInteractive) Modifier.clickable { onParamClick(block, p) } else Modifier
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = p.value.ifBlank { " " },
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = Color(0xFF1A221D),
                    )
                }
                BlockText("”")
            }
            "text_join" -> {
                BlockText("Join")
                block.params.forEach { p ->
                    ParamChipOrSocket(block, p, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                }
            }
            "math_number" -> {
                val p = block.params.first()
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF428B5D))
                        .border(1.dp, Color(0xFF83B898), RoundedCornerShape(3.dp))
                        .then(
                            if (isInteractive) Modifier.clickable { onParamClick(block, p) } else Modifier
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = p.value.ifBlank { "0" },
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = Color(0xFF102418),
                    )
                }
            }
            "serial_print" -> {
                BlockText("Print")
                ParamChipOrSocket(block, block.param("val")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("on serial monitor : Add a newline")
                val nl = block.param("newline")!!
                val checked = nl.value == "true"
                Box(
                    modifier = Modifier
                        .size(17.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(PureWhite.copy(alpha = 0.78f))
                        .then(
                            if (isInteractive) Modifier.clickable { onParamClick(block, nl) } else Modifier
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (checked) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Newline",
                            tint = Color(0xFF1D1F21),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
            "serial_begin" -> {
                BlockText("Serial begin : baudrate")
                ParamChipOrSocket(block, block.param("baud")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("bps")
            }
            "serial_read" -> BlockText("SerialRead value")
            "serial_available" -> BlockText("SerialAvailable length")
            "serial_clear" -> BlockText("Clear serial communication reception value")
            "serial_prompt" -> {
                BlockText("“")
                ParamChipOrSocket(block, block.param("prompt")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("” Entered")
                ParamChipOrSocket(block, block.param("dtype")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("value after printing")
            }
            "time_delay_s" -> {
                BlockText("Wait")
                ParamChipOrSocket(block, block.param("val")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("second(s)")
            }
            "time_delay_ms" -> {
                BlockText("Wait")
                ParamChipOrSocket(block, block.param("val")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("millisecond(s)")
            }
            "time_delay_us" -> {
                BlockText("Wait")
                ParamChipOrSocket(block, block.param("val")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("microsecond(s)")
            }
            "time_millis" -> BlockText("Current elapsed Time (ms)")
            "time_micros" -> BlockText("Current elapsed Time (μs)")
            "time_forever" -> BlockText("Wait forever (End program)")
            "func_define", "func_define_return" -> {
                BlockText("Function")
                ParamChipOrSocket(block, block.param("name")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("Define")
            }
            "func_return_if" -> {
                BlockText("If")
                ParamChipOrSocket(block, block.param("cond")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("return")
                ParamChipOrSocket(block, block.param("val")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("and end function")
            }
            "io_digital_write" -> {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BlockText("Set digital pin#")
                        ParamChipOrSocket(block, block.param("pin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BlockText("to")
                        ParamChipOrSocket(block, block.param("state")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                    }
                }
            }
            "io_builtin_led" -> {
                BlockText("Set")
                ParamChipOrSocket(block, block.param("led")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("to")
                ParamChipOrSocket(block, block.param("state")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
            }
            "esp_ota_handle" -> BlockText("OTA Handle()")
            "esp_wifi_ip" -> BlockText("WiFi Local IP")
            "ai_learning_state" -> BlockText("Learning State")
            "ai_learn_data" -> BlockText("Learn the data")
            "ai_error_result" -> BlockText("Error Test Result")
            "in_hr_update" -> BlockText("Heart Rate : Update")
            "in_hr_value" -> BlockText("Heart Rate : Heart rate value")
            "out_lcd_clear" -> BlockText("LCD : Clear")
            "in_button_state", "in_ir_state", "in_photo_state" -> {
                val p = block.param("pin")!!
                BlockText(p.label)
                ParamChipOrSocket(block, p, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText(": State")
            }
            "in_potentiometer" -> {
                BlockText("Potentiometer - pin")
                ParamChipOrSocket(block, block.param("pin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText(": Resistance value")
            }
            "in_ultrasonic" -> {
                BlockText("Ultrasonic - Trig")
                ParamChipOrSocket(block, block.param("trig")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("Echo")
                ParamChipOrSocket(block, block.param("echo")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText(": Distance value")
            }
            "in_microphone" -> {
                BlockText("Microphone - pin")
                ParamChipOrSocket(block, block.param("pin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText(": Loudness value ( range : 0 ~")
                ParamChipOrSocket(block, block.param("max")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText(")")
            }
            "in_photo_brightness" -> {
                BlockText("Photoresistor - pin")
                ParamChipOrSocket(block, block.param("pin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText(": Brightness value")
            }
            "in_dht11" -> {
                BlockText("DHT11 - pin")
                ParamChipOrSocket(block, block.param("pin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText(":")
                ParamChipOrSocket(block, block.param("metric")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("value")
            }
            "in_soil" -> {
                BlockText("Soil Moisture - pin")
                ParamChipOrSocket(block, block.param("pin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText(": Soil moisture value")
            }
            "in_dust" -> {
                BlockText("Fine Dust - Vled")
                ParamChipOrSocket(block, block.param("vled")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("Vout")
                ParamChipOrSocket(block, block.param("vout")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText(": Dust value")
            }
            "in_wind_motor" -> {
                BlockText("Wind motor pin")
                ParamChipOrSocket(block, block.param("pin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("voltage value")
            }
            "in_solar_panel" -> {
                BlockText("Solar panel pin")
                ParamChipOrSocket(block, block.param("pin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("voltage value")
            }
            "out_servo_180_set" -> {
                BlockText("180° Servo Motor - pin")
                ParamChipOrSocket(block, block.param("pin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText(": Set the angle")
                ParamChipOrSocket(block, block.param("angle")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("degrees")
            }
            "out_servo_180_get" -> {
                BlockText("180° Servo Motor - pin")
                ParamChipOrSocket(block, block.param("pin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText(": Angular value")
            }
            "out_servo_180_timed" -> {
                BlockText("180° servo motor pin moves at")
                ParamChipOrSocket(block, block.param("pin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("angle")
                ParamChipOrSocket(block, block.param("angle")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("degrees for")
                ParamChipOrSocket(block, block.param("secs")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("seconds")
            }
            "out_neopixel_start" -> {
                BlockText("Neopixel - pin")
                ParamChipOrSocket(block, block.param("pin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText(": Start name")
                ParamChipOrSocket(block, block.param("name")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("#")
                ParamChipOrSocket(block, block.param("count")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("of pixels")
            }
            "out_buzzer_stop" -> {
                BlockText("Passive Buzzer - pin")
                ParamChipOrSocket(block, block.param("pin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("tone : Stop")
            }
            "in_ir_distance" -> {
                BlockText("Infrared - pin")
                ParamChipOrSocket(block, block.param("pin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText(": Distance value (cm)")
            }
            "out_servo_360" -> {
                BlockText("360° Servo Motor - pin")
                ParamChipOrSocket(block, block.param("pin")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText(": Rotate")
                ParamChipOrSocket(block, block.param("dir")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("Speed")
                ParamChipOrSocket(block, block.param("speed")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
            }
            "array_get" -> {
                BlockText("Array")
                ParamChipOrSocket(block, block.param("name")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("[")
                ParamChipOrSocket(block, block.param("idx")!!, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                BlockText("]")
            }
            else -> {
                block.params.forEach { p ->
                    if (p.label.isNotBlank()) BlockText(p.label)
                    ParamChipOrSocket(block, p, parentColor, isInteractive, hoveredSlot, onRegisterSlot, onParamClick)
                }
            }
        }
    }
}

@Composable
fun BlockText(text: String) {
    Text(
        text = text,
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        color = PureWhite,
        maxLines = 1,
    )
}

@Composable
fun ParamChipOrSocket(
    parentBlock: BlockNode,
    param: BlockParam,
    parentColor: Color,
    isInteractive: Boolean,
    hoveredSlot: DropSlot?,
    onRegisterSlot: (DropSlot, Rect) -> Unit,
    onParamClick: (BlockNode, BlockParam) -> Unit,
) {
    val socketSlot = DropSlot.ParamSocket(parentBlock.id, param.key)
    val isAcceptingExpr = param.kind == ParamKind.BOOLEAN_EXPR ||
        param.kind == ParamKind.VALUE_EXPR ||
        param.kind == ParamKind.NUMBER ||
        param.kind == ParamKind.PIN ||
        param.kind == ParamKind.STRING
    val isHovered = hoveredSlot == socketSlot

    val socketMod = if (isInteractive && isAcceptingExpr) {
        Modifier.onGloballyPositioned { coords ->
            onRegisterSlot(socketSlot, coords.boundsInRoot())
        }
    } else Modifier

    val plugged = param.pluggedExpr
    if (plugged != null) {
        if (plugged.type == "text_join") {
            TextJoinBlock(
                block = plugged,
                isInteractive = isInteractive,
                isSelected = isHovered,
                hoveredSlot = hoveredSlot,
                onRegisterSlot = onRegisterSlot,
                onParamClick = onParamClick,
                onMutatorClick = {},
                modifier = socketMod,
            )
            return
        }
        val exprColor = effectiveBlockColor(plugged)
        Box(
            modifier = socketMod
                .blockPuzzleBackground(
                    color = exprColor,
                    shapeKind = BlockShapeKind.EXPRESSION,
                    isSelected = isHovered,
                )
                .padding(start = 11.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        ) {
            BlockChipRow(
                block = plugged,
                program = SketchProgram(),
                isInteractive = isInteractive,
                hoveredSlot = hoveredSlot,
                onRegisterSlot = onRegisterSlot,
                onParamClick = onParamClick,
                onMutatorClick = {},
            )
        }
        return
    }

    // Check if this param should render as an empty white jigsaw puzzle socket
    val isEmptySocket = (param.kind == ParamKind.VALUE_EXPR || param.kind == ParamKind.BOOLEAN_EXPR) &&
        (param.value.isBlank() || param.value == "\"Hello ESP32\"" || (parentBlock.type == "logic_compare") ||
            (parentBlock.type == "ternary" && param.key != "cond") ||
            (parentBlock.type == "func_return_if" && param.key == "val") ||
            (parentBlock.type == "func_define_return" && param.key == "ret") ||
            (parentBlock.type == "text_join"))

    if (isEmptySocket) {
        val density = LocalDensity.current
        Box(
            modifier = socketMod
                .defaultMinSize(minWidth = 26.dp, minHeight = 26.dp)
                .drawBehind {
                    val path = BlocklyGerasPaths.buildSocketCutoutPath(size.width, size.height, density)
                    drawPath(path, if (isHovered) CatSetupHighlight.copy(alpha = 0.45f) else PureWhite)
                    drawPath(
                        path,
                        color = if (isHovered) CatSetupHighlight else Color.Black.copy(alpha = 0.22f),
                        style = Stroke(width = if (isHovered) 2.dp.toPx() else 1.dp.toPx()),
                    )
                }
                .then(
                    if (isInteractive) Modifier.clickable { onParamClick(parentBlock, param) } else Modifier
                )
                .padding(start = 10.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Spacer(Modifier.width(8.dp))
        }
        return
    }

    val density = LocalDensity.current

    when (param.kind) {
        ParamKind.PIN -> {
            // Vivid purple Blockly nested puzzle chip with inner bordered value box
            Box(
                modifier = socketMod
                    .drawBehind {
                        val path = BlocklyGerasPaths.buildExpressionPath(size.width, size.height, density)
                        drawGerasBlock(path, CatIoChipPurple, isHovered)
                    }
                    .then(if (isInteractive) Modifier.clickable { onParamClick(parentBlock, param) } else Modifier)
                    .padding(start = 10.dp, end = 5.dp, top = 3.dp, bottom = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFFB366CC))
                        .border(1.dp, Color(0xFFD69EE8), RoundedCornerShape(3.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = param.value,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = Color(0xFF1C0C24),
                    )
                    Text("▾", fontSize = 10.sp, color = Color(0xFF1C0C24))
                }
            }
        }

        ParamKind.NUMBER -> {
            // Classic Blockly nested dark-green number puzzle chip
            val isMathParent = parentBlock.category() == BlockCategory.MATH &&
                (parentBlock.type == "math_modulo" && param.key == "a" ||
                    parentBlock.type == "math_round" ||
                    parentBlock.type == "math_map" && param.key == "val")
            val chipFill = if (isMathParent) Color(0xFF9DD9B8) else CatMathDarkGreen
            val boxBg = if (isMathParent) Color(0xFFBDE8D0) else Color(0xFF428B5D)
            val txtColor = if (isMathParent) Color(0xFF12281A) else Color(0xFF102418)

            Box(
                modifier = socketMod
                    .drawBehind {
                        val path = BlocklyGerasPaths.buildExpressionPath(size.width, size.height, density)
                        drawGerasBlock(path, chipFill, isHovered)
                    }
                    .then(if (isInteractive) Modifier.clickable { onParamClick(parentBlock, param) } else Modifier)
                    .padding(start = 10.dp, end = 5.dp, top = 3.dp, bottom = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(boxBg)
                        .border(1.dp, PureWhite.copy(alpha = 0.25f), RoundedCornerShape(3.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = param.value.ifBlank { "0" },
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = txtColor,
                    )
                }
            }
        }

        ParamKind.STRING, ParamKind.CHAR -> {
            // Nested dark green string puzzle chip with curly quotes
            Box(
                modifier = socketMod
                    .drawBehind {
                        val path = BlocklyGerasPaths.buildExpressionPath(size.width, size.height, density)
                        drawGerasBlock(path, CatTextDarkGreen, isHovered)
                    }
                    .then(if (isInteractive) Modifier.clickable { onParamClick(parentBlock, param) } else Modifier)
                    .padding(start = 10.dp, end = 6.dp, top = 3.dp, bottom = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text("“", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PureWhite)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF9ED5B4))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = param.value.ifBlank { " " },
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = Color(0xFF1A221D),
                        )
                    }
                    Text("”", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PureWhite)
                }
            }
        }

        ParamKind.BOOLEAN_EXPR -> {
            // Pale pastel Blockly shadow boolean puzzle chip ("true ▾") inside If / While / And-Or
            val tintBg = parentColor.blendWithWhite(0.68f)
            Box(
                modifier = socketMod
                    .drawBehind {
                        val path = BlocklyGerasPaths.buildExpressionPath(size.width, size.height, density)
                        drawGerasBlock(path, tintBg, isHovered)
                    }
                    .then(if (isInteractive) Modifier.clickable { onParamClick(parentBlock, param) } else Modifier)
                    .padding(start = 11.dp, end = 7.dp, top = 3.dp, bottom = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(PureWhite.copy(alpha = 0.45f))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = param.value.ifBlank { "true" },
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = Color(0xFF1D1F21),
                    )
                    Text("▾", fontSize = 10.sp, color = Color(0xFF4B5563))
                }
            }
        }

        ParamKind.DROPDOWN, ParamKind.IDENTIFIER, ParamKind.VALUE_EXPR, ParamKind.CHECKBOX -> {
            val isIoHighLowChip = (parentBlock.type == "io_digital_write" || parentBlock.type == "io_builtin_led") &&
                param.key == "state"
            if (isIoHighLowChip) {
                val ioSocketMod = if (isInteractive) {
                    Modifier.onGloballyPositioned { coords ->
                        onRegisterSlot(socketSlot, coords.boundsInRoot())
                    }
                } else Modifier
                Box(
                    modifier = ioSocketMod
                        .drawBehind {
                            val path = BlocklyGerasPaths.buildExpressionPath(size.width, size.height, density)
                            drawGerasBlock(path, CatIoChipPurple, isHovered)
                        }
                        .then(if (isInteractive) Modifier.clickable { onParamClick(parentBlock, param) } else Modifier)
                        .padding(start = 11.dp, end = 6.dp, top = 3.dp, bottom = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFFB366CC))
                            .border(1.dp, Color(0xFFD69EE8), RoundedCornerShape(3.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = param.value.ifBlank { "HIGH" },
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = Color(0xFF1C0C24),
                        )
                        Text("▾", fontSize = 10.sp, color = Color(0xFF1C0C24))
                    }
                }
            } else {
                val isDropdown = param.kind == ParamKind.DROPDOWN
                Row(
                    modifier = socketMod
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isHovered) CatSetupHighlight.copy(alpha = 0.4f) else PureWhite.copy(alpha = 0.78f))
                        .border(
                            width = if (isHovered) 2.dp else 1.dp,
                            color = if (isHovered) CatSetupHighlight else Color.Black.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(4.dp),
                        )
                        .then(
                            if (isInteractive) Modifier.clickable { onParamClick(parentBlock, param) } else Modifier
                        )
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = param.value.ifBlank { "   " },
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = Color(0xFF1D1F21),
                    )
                    if (isDropdown) {
                        Text("▾", fontSize = 10.sp, color = Color(0xFF4B5563))
                    }
                }
            }
        }
    }
}

@Composable
fun TextJoinBlock(
    block: BlockNode,
    isInteractive: Boolean,
    isSelected: Boolean,
    hoveredSlot: DropSlot?,
    onRegisterSlot: (DropSlot, Rect) -> Unit,
    onParamClick: (BlockNode, BlockParam) -> Unit,
    onMutatorClick: (BlockNode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = block.params.ifEmpty {
        listOf(
            BlockParam("a", "Join", ParamKind.VALUE_EXPR, ""),
            BlockParam("b", "", ParamKind.VALUE_EXPR, ""),
        )
    }
    val density = LocalDensity.current
    var measuredWidth by remember { mutableIntStateOf(0) }
    var measuredRowHeights by remember(rows.size) {
        mutableStateOf(List(rows.size) { 0f })
    }
    val hasRightSocket = rows.map { it.pluggedExpr == null }

    Layout(
        modifier = modifier.drawBehind {
            if (measuredWidth <= 0 || measuredRowHeights.any { it <= 0f }) return@drawBehind
            val path = BlocklyGerasPaths.buildTextJoinPath(
                width = measuredWidth.toFloat(),
                rowHeights = measuredRowHeights,
                hasRightSocket = hasRightSocket,
                d = this,
            )
            drawGerasBlock(path = path, fillColor = CatTextGreen, isSelected = isSelected)
        },
        content = {
            rows.forEachIndexed { idx, p ->
                // Left side item (2 * idx)
                Row(
                    modifier = Modifier.padding(start = 12.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (idx == 0) {
                        Box(
                            modifier = Modifier
                                .size(19.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF2855D6))
                                .then(
                                    if (isInteractive) Modifier.clickable { onMutatorClick(block) } else Modifier
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Configure Join inputs",
                                tint = PureWhite,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                        BlockText("Join")
                    } else {
                        Spacer(modifier = Modifier.width(42.dp).height(18.dp))
                    }
                }

                // Right side socket/plugged chip item (2 * idx + 1)
                val socketSlot = DropSlot.ParamSocket(block.id, p.key)
                val isHovered = hoveredSlot == socketSlot
                val slotMod = if (isInteractive) {
                    Modifier.onGloballyPositioned { coords ->
                        onRegisterSlot(socketSlot, coords.boundsInRoot())
                    }
                } else Modifier

                if (p.pluggedExpr != null) {
                    Box(modifier = Modifier.padding(top = 3.dp, bottom = 3.dp)) {
                        ParamChipOrSocket(
                            parentBlock = block,
                            param = p,
                            parentColor = CatTextGreen,
                            isInteractive = isInteractive,
                            hoveredSlot = hoveredSlot,
                            onRegisterSlot = onRegisterSlot,
                            onParamClick = onParamClick,
                        )
                    }
                } else {
                    Box(
                        modifier = slotMod
                            .width(20.dp)
                            .height(22.dp)
                            .then(
                                if (isInteractive) Modifier.clickable { onParamClick(block, p) } else Modifier
                            )
                            .then(
                                if (isHovered) {
                                    Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(CatSetupHighlight.copy(alpha = 0.45f))
                                } else Modifier
                            ),
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val leftPlaceables = (rows.indices).map { i -> measurables[i * 2].measure(loose) }
        val rightPlaceables = (rows.indices).map { i -> measurables[i * 2 + 1].measure(loose) }
        val minW = with(density) { 104.dp.toPx() }.toInt()
        val gapPx = with(density) { 10.dp.toPx() }.toInt()
        val maxRowW = rows.indices.maxOfOrNull { i -> leftPlaceables[i].width + gapPx + rightPlaceables[i].width } ?: minW
        val maxW = max(minW, maxRowW)
        val minRowH = with(density) { 28.dp.toPx() }.toInt()
        val heights = rows.indices.map { i -> max(minRowH, max(leftPlaceables[i].height, rightPlaceables[i].height)) }
        measuredWidth = maxW
        measuredRowHeights = heights.map { it.toFloat() }
        val totalH = heights.sum()
        layout(maxW, totalH) {
            var y = 0
            rows.indices.forEach { i ->
                val left = leftPlaceables[i]
                val right = rightPlaceables[i]
                val rh = heights[i]
                left.placeRelative(0, y + (rh - left.height) / 2)
                right.placeRelative(maxW - right.width, y + (rh - right.height) / 2)
                y += rh
            }
        }
    }
}

/**
 * Matches Blockoli's darker shade on literal leaf blocks (Number, String/Char, Pin, HIGH/LOW).
 */
fun effectiveBlockColor(block: BlockNode): Color {
    return when (block.type) {
        "math_number" -> CatMathDarkGreen
        "text_char", "text_string" -> CatTextDarkGreen
        "io_pin", "io_state" -> CatIoChipPurple
        else -> block.category().color
    }
}

private fun Color.blendWithWhite(ratio: Float): Color {
    val r = red + (1f - red) * ratio
    val g = green + (1f - green) * ratio
    val b = blue + (1f - blue) * ratio
    return Color(r, g, b, 1f)
}

fun Modifier.blockPuzzleBackground(
    color: Color,
    shapeKind: BlockShapeKind,
    isSelected: Boolean = false,
    hasTopNotch: Boolean = true,
    hasBottomTab: Boolean = true,
    isInitializer: Boolean = false,
): Modifier = this.drawBehind {
    val w = size.width
    val h = size.height
    val path = when (shapeKind) {
        BlockShapeKind.EXPRESSION -> BlocklyGerasPaths.buildExpressionPath(w, h, this)
        BlockShapeKind.STATEMENT, BlockShapeKind.C_BLOCK -> BlocklyGerasPaths.buildStatementPath(
            width = w,
            height = h,
            hasTopNotch = hasTopNotch,
            hasBottomTab = hasBottomTab,
            isInitializer = isInitializer,
            d = this,
        )
    }
    drawGerasBlock(path = path, fillColor = color, isSelected = isSelected)
}
