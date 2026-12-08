package com.example.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*
import com.example.ui.workspace.BlocklyGerasPaths.drawGerasBlock
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun BlockFlyoutDrawer(
    category: BlockCategory,
    program: SketchProgram,
    onQuickInsert: (BlockNode) -> Unit,
    onStartDragFromFlyout: (BlockNode, Offset) -> Unit,
    onUpdateDrag: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onOpenNewVariableDialog: () -> Unit,
    onOpenNewArrayDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val templates = remember(category, program.variables, program.customFunctions) {
        BlockCatalog.blocksForCategory(category, program.variables, program.customFunctions)
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(340.dp)
            .clip(RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
            .background(FlyoutFrostedBg)
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 36.dp),
        ) {
            if (category == BlockCategory.VARIABLES) {
                item {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF7D8083))
                            .clickable(onClick = onOpenNewVariableDialog)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = "New variable",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = PureWhite,
                        )
                    }
                }
            } else if (category == BlockCategory.ARRAY) {
                item {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF7D8083))
                            .clickable(onClick = onOpenNewArrayDialog)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = "New array",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = PureWhite,
                        )
                    }
                }
            }

            itemsIndexed(
                items = templates,
                key = { idx, tpl -> "${category.name}_${idx}_${tpl.type}_${tpl.params.joinToString("_") { p -> p.value }}" },
            ) { _, tpl ->
                var itemRootOffset by remember { mutableStateOf(Offset.Zero) }

                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .onGloballyPositioned { coords ->
                            itemRootOffset = coords.positionInRoot()
                        }
                        .pointerInput(tpl) {
                            detectDragGestures(
                                onDragStart = { local ->
                                    onStartDragFromFlyout(tpl, itemRootOffset + local)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    onUpdateDrag(itemRootOffset + change.position)
                                },
                                onDragEnd = { onEndDrag() },
                                onDragCancel = { onEndDrag() },
                            )
                        }
                        .clickable { onQuickInsert(tpl) },
                ) {
                    FlyoutBlockPreview(tpl = tpl, program = program)
                }
            }
        }
    }
}

@Composable
private fun FlyoutBlockPreview(
    tpl: BlockNode,
    program: SketchProgram,
) {
    if (tpl.type == "func_define" || tpl.type == "func_define_return") {
        FunctionHatPreview(fn = tpl, program = program)
    } else if (tpl.type == "text_join") {
        TextJoinBlock(
            block = tpl,
            isInteractive = false,
            isSelected = false,
            hoveredSlot = null,
            onRegisterSlot = { _, _ -> },
            onParamClick = { _, _ -> },
            onMutatorClick = {},
        )
    } else if (tpl.shape == BlockShapeKind.C_BLOCK) {
        UnifiedCBlock(
            block = tpl,
            program = program,
            isInteractive = false,
            isSelected = false,
            selectedBlockId = null,
            dragState = null,
            onSelectBlock = {},
            onRegisterSlot = { _, _ -> },
            onStartDragExisting = { _, _ -> },
            onUpdateDrag = {},
            onEndDrag = {},
            onParamClick = { _, _ -> },
            onMutatorClick = {},
        )
    } else {
        val catColor = effectiveBlockColor(tpl)
        val isExpr = tpl.shape == BlockShapeKind.EXPRESSION
        val startPad = if (isExpr) 13.dp else 12.dp
        val endPad = if (isExpr) 9.dp else 12.dp
        val vertPad = if (isExpr) 6.dp else 8.dp
        Box(
            modifier = Modifier
                .blockPuzzleBackground(
                    color = catColor,
                    shapeKind = tpl.shape,
                    isSelected = false,
                    hasTopNotch = !tpl.isInitializerStatement(),
                    hasBottomTab = !tpl.isTerminalStatement(),
                    isInitializer = tpl.isInitializerStatement(),
                )
                .padding(start = startPad, end = endPad, top = vertPad, bottom = vertPad),
        ) {
            BlockChipRow(
                block = tpl,
                program = program,
                isInteractive = false,
                hoveredSlot = null,
                onRegisterSlot = { _, _ -> },
                onParamClick = { _, _ -> },
                onMutatorClick = {},
            )
        }
    }
}

@Composable
private fun FunctionHatPreview(
    fn: BlockNode,
    program: SketchProgram,
) {
    val hasReturn = fn.type == "func_define_return"
    val density = LocalDensity.current
    val spineWPx = with(density) { 16.dp.toPx() }.roundToInt()
    val minArmWPx = with(density) { 196.dp.toPx() }.roundToInt()
    val mouthHPx = with(density) { 26.dp.toPx() }.roundToInt()
    val defaultBottomHPx = with(density) { 14.dp.toPx() }.roundToInt()

    var topWState by remember { mutableIntStateOf(minArmWPx) }
    var topHState by remember { mutableIntStateOf(0) }
    var botWState by remember { mutableIntStateOf(minArmWPx) }
    var botHState by remember { mutableIntStateOf(defaultBottomHPx) }

    Layout(
        modifier = Modifier.drawBehind {
            if (topHState <= 0) return@drawBehind
            val path = BlocklyGerasPaths.buildCBlockPath(
                topBarW = topWState.toFloat(),
                topBarH = topHState.toFloat(),
                spineW = spineWPx.toFloat(),
                primaryMouthH = mouthHPx.toFloat(),
                elseBarW = 0f,
                elseBarH = 0f,
                secondaryMouthH = 0f,
                bottomArmW = botWState.toFloat(),
                bottomArmH = botHState.toFloat(),
                hasElse = false,
                hasTopNotch = false,
                hasBottomTab = false,
                isHatDome = true,
                d = this,
            )
            drawGerasBlock(path = path, fillColor = CatFunctionRed, isSelected = false)
        },
        content = {
            Box(modifier = Modifier.padding(start = 12.dp, end = 20.dp, top = 16.dp, bottom = 9.dp)) {
                BlockChipRow(
                    block = fn,
                    program = program,
                    isInteractive = false,
                    hoveredSlot = null,
                    onRegisterSlot = { _, _ -> },
                    onParamClick = { _, _ -> },
                    onMutatorClick = {},
                )
            }
            Box(modifier = Modifier.padding(end = 4.dp, top = 4.dp, bottom = 4.dp)) {
                if (hasReturn) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BlockText("return")
                        fn.param("ret")?.let { p ->
                            ParamChipOrSocket(
                                parentBlock = fn,
                                param = p,
                                parentColor = CatFunctionRed,
                                isInteractive = false,
                                hoveredSlot = null,
                                onRegisterSlot = { _, _ -> },
                                onParamClick = { _, _ -> },
                            )
                        }
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val header = measurables[0].measure(loose)
        val footer = measurables[1].measure(loose)

        val topW = max(minArmWPx, header.width)
        val botH = if (hasReturn) max(defaultBottomHPx, footer.height) else defaultBottomHPx
        val botW = if (hasReturn) max(topW, spineWPx + footer.width + 60) else topW

        topWState = topW
        topHState = header.height
        botWState = botW
        botHState = botH

        val totalW = max(topW, botW)
        val totalH = header.height + mouthHPx + botH
        layout(totalW, totalH) {
            header.placeRelative(0, 0)
            if (hasReturn) {
                footer.placeRelative(botW - footer.width, header.height + mouthHPx)
            }
        }
    }
}
