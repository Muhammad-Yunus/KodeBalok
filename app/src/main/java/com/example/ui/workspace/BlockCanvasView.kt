package com.example.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.model.*
import com.example.ui.theme.*
import com.example.ui.workspace.BlocklyGerasPaths.drawGerasBlock
import com.example.viewmodel.DragState
import com.example.viewmodel.DropSlot
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun BlockCanvasView(
    program: SketchProgram,
    selectedBlockId: String?,
    dragState: DragState?,
    canvasPan: Offset,
    canvasZoom: Float,
    onPanCanvas: (Offset) -> Unit,
    onSelectBlock: (String?) -> Unit,
    onRegisterSlot: (DropSlot, Rect) -> Unit,
    onStartDragExisting: (BlockNode, Offset) -> Unit,
    onUpdateDrag: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onParamClick: (BlockNode, BlockParam) -> Unit,
    onMutatorClick: (BlockNode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRootSelected = selectedBlockId == "root"

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PureWhite)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onPanCanvas(dragAmount)
                }
            }
            .clickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            ) {
                onSelectBlock(null)
            },
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .wrapContentSize(Alignment.Center, unbounded = true)
                .graphicsLayer {
                    translationX = canvasPan.x
                    translationY = canvasPan.y
                    scaleX = canvasZoom
                    scaleY = canvasZoom
                }
                .padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            program.customFunctions.forEach { fn ->
                UnifiedFunctionHatBlock(
                    fn = fn,
                    program = program,
                    selectedBlockId = selectedBlockId,
                    dragState = dragState,
                    onSelectBlock = onSelectBlock,
                    onRegisterSlot = onRegisterSlot,
                    onStartDragExisting = onStartDragExisting,
                    onUpdateDrag = onUpdateDrag,
                    onEndDrag = onEndDrag,
                    onParamClick = onParamClick,
                    onMutatorClick = onMutatorClick,
                )
            }

            UnifiedSetupLoopBlock(
                program = program,
                isRootSelected = isRootSelected,
                selectedBlockId = selectedBlockId,
                dragState = dragState,
                onSelectBlock = onSelectBlock,
                onRegisterSlot = onRegisterSlot,
                onStartDragExisting = onStartDragExisting,
                onUpdateDrag = onUpdateDrag,
                onEndDrag = onEndDrag,
                onParamClick = onParamClick,
                onMutatorClick = onMutatorClick,
            )
        }

        // Scrollbar pill indicators matching Blockoli screenshots
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp, end = 90.dp)
                .width(240.dp)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ScrollbarTrackGray.copy(alpha = 0.7f)),
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp, top = 70.dp, bottom = 70.dp)
                .width(8.dp)
                .fillMaxHeight(0.65f)
                .clip(RoundedCornerShape(4.dp))
                .background(ScrollbarTrackGray.copy(alpha = 0.7f)),
        )
    }
}

@Composable
private fun UnifiedSetupLoopBlock(
    program: SketchProgram,
    isRootSelected: Boolean,
    selectedBlockId: String?,
    dragState: DragState?,
    onSelectBlock: (String?) -> Unit,
    onRegisterSlot: (DropSlot, Rect) -> Unit,
    onStartDragExisting: (BlockNode, Offset) -> Unit,
    onUpdateDrag: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onParamClick: (BlockNode, BlockParam) -> Unit,
    onMutatorClick: (BlockNode) -> Unit,
) {
    val density = LocalDensity.current
    val spineWPx = with(density) { 15.dp.toPx() }.roundToInt()
    val minBarWPx = with(density) { 210.dp.toPx() }.roundToInt()
    val minMouthHPx = with(density) { 28.dp.toPx() }.roundToInt()
    val bottomArmHPx = with(density) { 14.dp.toPx() }.roundToInt()

    var topBarHState by remember { mutableIntStateOf(0) }
    var setupMouthHState by remember { mutableIntStateOf(minMouthHPx) }
    var midBarHState by remember { mutableIntStateOf(0) }
    var loopMouthHState by remember { mutableIntStateOf(minMouthHPx) }
    var barWidthState by remember { mutableIntStateOf(minBarWPx) }

    Layout(
        modifier = Modifier
            .clickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            ) {
                onSelectBlock("root")
            }
            .drawBehind {
                if (topBarHState <= 0 || midBarHState <= 0) return@drawBehind
                val bw = barWidthState.toFloat()
                val path = BlocklyGerasPaths.buildSetupLoopPath(
                    topBarW = bw,
                    topBarH = topBarHState.toFloat(),
                    setupMouthH = setupMouthHState.toFloat(),
                    midBarW = bw,
                    midBarH = midBarHState.toFloat(),
                    loopMouthH = loopMouthHState.toFloat(),
                    bottomArmW = bw,
                    bottomArmH = bottomArmHPx.toFloat(),
                    spineW = spineWPx.toFloat(),
                    d = this,
                )
                drawGerasBlock(path = path, fillColor = CatSetupSage, isSelected = isRootSelected)
            },
        content = {
            // 0: Setup Header
            Box(modifier = Modifier.padding(start = 12.dp, end = 24.dp, top = 16.dp, bottom = 9.dp)) {
                Text(
                    text = "Run once : setup()",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 15.sp,
                    color = PureWhite,
                )
            }
            // 1: Setup Children Stack
            BlockSlotColumn(
                children = program.setupBlocks,
                slotForIndex = { DropSlot.Setup(it) },
                program = program,
                selectedBlockId = selectedBlockId,
                dragState = dragState,
                onSelectBlock = onSelectBlock,
                onRegisterSlot = onRegisterSlot,
                onStartDragExisting = onStartDragExisting,
                onUpdateDrag = onUpdateDrag,
                onEndDrag = onEndDrag,
                onParamClick = onParamClick,
                onMutatorClick = onMutatorClick,
            )
            // 2: Loop Header
            Box(modifier = Modifier.padding(start = 12.dp, end = 24.dp, top = 8.dp, bottom = 8.dp)) {
                Text(
                    text = "Run repeatedly : loop()",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 15.sp,
                    color = PureWhite,
                )
            }
            // 3: Loop Children Stack
            BlockSlotColumn(
                children = program.loopBlocks,
                slotForIndex = { DropSlot.Loop(it) },
                program = program,
                selectedBlockId = selectedBlockId,
                dragState = dragState,
                onSelectBlock = onSelectBlock,
                onRegisterSlot = onRegisterSlot,
                onStartDragExisting = onStartDragExisting,
                onUpdateDrag = onUpdateDrag,
                onEndDrag = onEndDrag,
                onParamClick = onParamClick,
                onMutatorClick = onMutatorClick,
            )
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val topHeader = measurables[0].measure(loose)
        val setupBody = measurables[1].measure(loose)
        val midHeader = measurables[2].measure(loose)
        val loopBody = measurables[3].measure(loose)

        val barW = max(minBarWPx, max(topHeader.width, midHeader.width))
        val setupMouthH = max(minMouthHPx, setupBody.height)
        val loopMouthH = max(minMouthHPx, loopBody.height)

        topBarHState = topHeader.height
        setupMouthHState = setupMouthH
        midBarHState = midHeader.height
        loopMouthHState = loopMouthH
        barWidthState = barW

        val totalW = max(barW, spineWPx + max(setupBody.width, loopBody.width))
        val totalH = topHeader.height + setupMouthH + midHeader.height + loopMouthH + bottomArmHPx

        layout(totalW, totalH) {
            topHeader.placeRelative(0, 0)
            setupBody.placeRelative(spineWPx, topHeader.height)
            midHeader.placeRelative(0, topHeader.height + setupMouthH)
            loopBody.placeRelative(spineWPx, topHeader.height + setupMouthH + midHeader.height)
        }
    }
}

@Composable
private fun UnifiedFunctionHatBlock(
    fn: BlockNode,
    program: SketchProgram,
    selectedBlockId: String?,
    dragState: DragState?,
    onSelectBlock: (String?) -> Unit,
    onRegisterSlot: (DropSlot, Rect) -> Unit,
    onStartDragExisting: (BlockNode, Offset) -> Unit,
    onUpdateDrag: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onParamClick: (BlockNode, BlockParam) -> Unit,
    onMutatorClick: (BlockNode) -> Unit,
) {
    val isSelected = selectedBlockId == fn.id
    val hasReturn = fn.type == "func_define_return"
    val density = LocalDensity.current
    val spineWPx = with(density) { 16.dp.toPx() }.roundToInt()
    val minArmWPx = with(density) { 196.dp.toPx() }.roundToInt()
    val minMouthHPx = with(density) { 26.dp.toPx() }.roundToInt()
    val defaultBottomHPx = with(density) { 14.dp.toPx() }.roundToInt()

    var topBarWState by remember { mutableIntStateOf(minArmWPx) }
    var topBarHState by remember { mutableIntStateOf(0) }
    var mouthHState by remember { mutableIntStateOf(minMouthHPx) }
    var bottomWState by remember { mutableIntStateOf(minArmWPx) }
    var bottomHState by remember { mutableIntStateOf(defaultBottomHPx) }
    var blockOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    Layout(
        modifier = Modifier
            .onGloballyPositioned { blockOriginInRoot = it.positionInRoot() }
            .pointerInput(fn.id) {
                detectDragGestures(
                    onDragStart = { local -> onStartDragExisting(fn, blockOriginInRoot + local) },
                    onDrag = { change, _ ->
                        change.consume()
                        onUpdateDrag(blockOriginInRoot + change.position)
                    },
                    onDragEnd = { onEndDrag() },
                    onDragCancel = { onEndDrag() },
                )
            }
            .clickable { onSelectBlock(fn.id) }
            .drawBehind {
                if (topBarHState <= 0) return@drawBehind
                val path = BlocklyGerasPaths.buildCBlockPath(
                    topBarW = topBarWState.toFloat(),
                    topBarH = topBarHState.toFloat(),
                    spineW = spineWPx.toFloat(),
                    primaryMouthH = mouthHState.toFloat(),
                    elseBarW = 0f,
                    elseBarH = 0f,
                    secondaryMouthH = 0f,
                    bottomArmW = bottomWState.toFloat(),
                    bottomArmH = bottomHState.toFloat(),
                    hasElse = false,
                    hasTopNotch = false,
                    hasBottomTab = false,
                    isHatDome = true,
                    d = this,
                )
                drawGerasBlock(path = path, fillColor = CatFunctionRed, isSelected = isSelected)
            },
        content = {
            // 0: Function Hat Header
            Box(modifier = Modifier.padding(start = 12.dp, end = 20.dp, top = 16.dp, bottom = 9.dp)) {
                BlockChipRow(
                    block = fn,
                    program = program,
                    isInteractive = true,
                    hoveredSlot = dragState?.hoveredSlot,
                    onRegisterSlot = onRegisterSlot,
                    onParamClick = onParamClick,
                    onMutatorClick = onMutatorClick,
                )
            }
            // 1: Body
            BlockSlotColumn(
                children = fn.primaryChildren,
                slotForIndex = { DropSlot.FuncBody(fn.id, it) },
                program = program,
                selectedBlockId = selectedBlockId,
                dragState = dragState,
                onSelectBlock = onSelectBlock,
                onRegisterSlot = onRegisterSlot,
                onStartDragExisting = onStartDragExisting,
                onUpdateDrag = onUpdateDrag,
                onEndDrag = onEndDrag,
                onParamClick = onParamClick,
                onMutatorClick = onMutatorClick,
            )
            // 2: Optional Return footer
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
                                isInteractive = true,
                                hoveredSlot = dragState?.hoveredSlot,
                                onRegisterSlot = onRegisterSlot,
                                onParamClick = onParamClick,
                            )
                        }
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val header = measurables[0].measure(loose)
        val body = measurables[1].measure(loose)
        val footer = measurables[2].measure(loose)

        val topW = max(minArmWPx, header.width)
        val mouthH = max(minMouthHPx, body.height)
        val botH = if (hasReturn) max(defaultBottomHPx, footer.height) else defaultBottomHPx
        val botW = if (hasReturn) max(topW, spineWPx + footer.width + 60) else topW

        topBarWState = topW
        topBarHState = header.height
        mouthHState = mouthH
        bottomWState = botW
        bottomHState = botH

        val totalW = max(max(topW, botW), spineWPx + body.width)
        val totalH = header.height + mouthH + botH

        layout(totalW, totalH) {
            header.placeRelative(0, 0)
            body.placeRelative(spineWPx, header.height)
            if (hasReturn) {
                footer.placeRelative(botW - footer.width, header.height + mouthH)
            }
        }
    }
}

@Composable
fun UnifiedCBlock(
    block: BlockNode,
    program: SketchProgram,
    isInteractive: Boolean,
    isSelected: Boolean,
    selectedBlockId: String?,
    dragState: DragState?,
    onSelectBlock: (String?) -> Unit,
    onRegisterSlot: (DropSlot, Rect) -> Unit,
    onStartDragExisting: (BlockNode, Offset) -> Unit,
    onUpdateDrag: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onParamClick: (BlockNode, BlockParam) -> Unit,
    onMutatorClick: (BlockNode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val catColor = effectiveBlockColor(block)
    val hasElse = block.type == "if_else"
    val isDoWhile = block.type == "do_while"
    val density = LocalDensity.current

    val spineW = when (block.type) {
        "if", "if_else" -> with(density) { 46.dp.toPx() }.roundToInt()
        "repeat", "while", "do_while", "count_for" -> with(density) { 36.dp.toPx() }.roundToInt()
        else -> with(density) { 24.dp.toPx() }.roundToInt()
    }
    val minArmW = with(density) { 96.dp.toPx() }.roundToInt()
    val minMouthH = with(density) { 26.dp.toPx() }.roundToInt()
    val defaultBottomH = with(density) { 14.dp.toPx() }.roundToInt()

    var topWState by remember { mutableIntStateOf(minArmW) }
    var topHState by remember { mutableIntStateOf(0) }
    var mouth1HState by remember { mutableIntStateOf(minMouthH) }
    var elseWState by remember { mutableIntStateOf(minArmW) }
    var elseHState by remember { mutableIntStateOf(0) }
    var mouth2HState by remember { mutableIntStateOf(minMouthH) }
    var botWState by remember { mutableIntStateOf(minArmW) }
    var botHState by remember { mutableIntStateOf(defaultBottomH) }

    val slot1Label = when (block.type) {
        "if", "if_else" -> "Then"
        "repeat", "while", "do_while", "count_for" -> "Do"
        else -> ""
    }

    Layout(
        modifier = modifier.drawBehind {
            if (topHState <= 0) return@drawBehind
            val path = BlocklyGerasPaths.buildCBlockPath(
                topBarW = topWState.toFloat(),
                topBarH = topHState.toFloat(),
                spineW = spineW.toFloat(),
                primaryMouthH = mouth1HState.toFloat(),
                elseBarW = elseWState.toFloat(),
                elseBarH = elseHState.toFloat(),
                secondaryMouthH = mouth2HState.toFloat(),
                bottomArmW = botWState.toFloat(),
                bottomArmH = botHState.toFloat(),
                hasElse = hasElse,
                hasTopNotch = true,
                hasBottomTab = true,
                isHatDome = false,
                d = this,
            )
            drawGerasBlock(path = path, fillColor = catColor, isSelected = isSelected)
        },
        content = {
            // 0: Top Header Row
            Box(modifier = Modifier.padding(start = 10.dp, end = 14.dp, top = 7.dp, bottom = 7.dp)) {
                BlockChipRow(
                    block = block,
                    program = program,
                    isInteractive = isInteractive,
                    hoveredSlot = dragState?.hoveredSlot,
                    onRegisterSlot = onRegisterSlot,
                    onParamClick = onParamClick,
                    onMutatorClick = onMutatorClick,
                )
            }
            // 1: Spine 1 Label ("Then" / "Do")
            Box(modifier = Modifier.padding(start = 10.dp, top = 6.dp)) {
                if (slot1Label.isNotEmpty()) {
                    BlockText(slot1Label)
                }
            }
            // 2: Primary Children Slot
            if (isInteractive) {
                BlockSlotColumn(
                    children = block.primaryChildren,
                    slotForIndex = { DropSlot.CPrimary(block.id, it) },
                    program = program,
                    selectedBlockId = selectedBlockId,
                    dragState = dragState,
                    onSelectBlock = onSelectBlock,
                    onRegisterSlot = onRegisterSlot,
                    onStartDragExisting = onStartDragExisting,
                    onUpdateDrag = onUpdateDrag,
                    onEndDrag = onEndDrag,
                    onParamClick = onParamClick,
                    onMutatorClick = onMutatorClick,
                )
            } else {
                Spacer(modifier = Modifier.width(60.dp).height(24.dp))
            }
            // 3: Else Bar (only for if_else)
            Box(modifier = Modifier.padding(start = 10.dp, end = 16.dp, top = 5.dp, bottom = 5.dp)) {
                if (hasElse) BlockText("Else")
            }
            // 4: Spine 2 Label ("Then")
            Box(modifier = Modifier.padding(start = 10.dp, top = 6.dp)) {
                if (hasElse) BlockText("Then")
            }
            // 5: Secondary Children Slot
            if (isInteractive && hasElse) {
                BlockSlotColumn(
                    children = block.secondaryChildren,
                    slotForIndex = { DropSlot.CSecondary(block.id, it) },
                    program = program,
                    selectedBlockId = selectedBlockId,
                    dragState = dragState,
                    onSelectBlock = onSelectBlock,
                    onRegisterSlot = onRegisterSlot,
                    onStartDragExisting = onStartDragExisting,
                    onUpdateDrag = onUpdateDrag,
                    onEndDrag = onEndDrag,
                    onParamClick = onParamClick,
                    onMutatorClick = onMutatorClick,
                )
            } else {
                Spacer(modifier = Modifier.width(60.dp).height(if (hasElse) 24.dp else 0.dp))
            }
            // 6: Bottom Arm Row (for do_while: "While [true] is true")
            Box(modifier = Modifier.padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp)) {
                if (isDoWhile) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BlockText("While")
                        block.param("cond")?.let { condParam ->
                            ParamChipOrSocket(
                                parentBlock = block,
                                param = condParam,
                                parentColor = catColor,
                                isInteractive = isInteractive,
                                hoveredSlot = dragState?.hoveredSlot,
                                onRegisterSlot = onRegisterSlot,
                                onParamClick = onParamClick,
                            )
                        }
                        BlockText("is true")
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val header = measurables[0].measure(loose)
        val spine1 = measurables[1].measure(loose)
        val slot1 = measurables[2].measure(loose)
        val elseBar = measurables[3].measure(loose)
        val spine2 = measurables[4].measure(loose)
        val slot2 = measurables[5].measure(loose)
        val bottomRow = measurables[6].measure(loose)

        val topW = max(minArmW, header.width)
        val mouth1H = max(minMouthH, slot1.height)
        val eBarH = if (hasElse) elseBar.height else 0
        val eBarW = if (hasElse) max(minArmW, elseBar.width + 24) else 0
        val mouth2H = if (hasElse) max(minMouthH, slot2.height) else 0
        val botH = if (isDoWhile) max(defaultBottomH, bottomRow.height) else defaultBottomH
        val botW = if (isDoWhile) max(minArmW, bottomRow.width) else minArmW

        topWState = topW
        topHState = header.height
        mouth1HState = mouth1H
        elseWState = eBarW
        elseHState = eBarH
        mouth2HState = mouth2H
        botWState = botW
        botHState = botH

        val maxContentW = max(
            max(topW, botW),
            max(eBarW, spineW + max(slot1.width, slot2.width)),
        )
        val totalH = header.height + mouth1H + eBarH + mouth2H + botH

        layout(maxContentW, totalH) {
            header.placeRelative(0, 0)
            spine1.placeRelative(0, header.height)
            slot1.placeRelative(spineW, header.height)
            var y = header.height + mouth1H
            if (hasElse) {
                elseBar.placeRelative(0, y)
                y += eBarH
                spine2.placeRelative(0, y)
                slot2.placeRelative(spineW, y)
                y += mouth2H
            }
            if (isDoWhile) {
                bottomRow.placeRelative(0, y)
            }
        }
    }
}

@Composable
private fun BlockSlotColumn(
    children: List<BlockNode>,
    slotForIndex: (Int) -> DropSlot,
    program: SketchProgram,
    selectedBlockId: String?,
    dragState: DragState?,
    onSelectBlock: (String?) -> Unit,
    onRegisterSlot: (DropSlot, Rect) -> Unit,
    onStartDragExisting: (BlockNode, Offset) -> Unit,
    onUpdateDrag: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onParamClick: (BlockNode, BlockParam) -> Unit,
    onMutatorClick: (BlockNode) -> Unit,
) {
    Column(modifier = Modifier.defaultMinSize(minWidth = 110.dp)) {
        if (children.isEmpty()) {
            DropSlotIndicator(
                slot = slotForIndex(0),
                isHovered = dragState?.hoveredSlot == slotForIndex(0),
                onRegisterSlot = onRegisterSlot,
                restingHeight = 28,
            )
        } else {
            children.forEachIndexed { idx, child ->
                DropSlotIndicator(
                    slot = slotForIndex(idx),
                    isHovered = dragState?.hoveredSlot == slotForIndex(idx),
                    onRegisterSlot = onRegisterSlot,
                    restingHeight = 0,
                )
                // Reverse zIndex so upper block's male tab renders cleanly into lower block's female notch
                Box(modifier = Modifier.zIndex((children.size - idx).toFloat())) {
                    RenderedCanvasBlock(
                        block = child,
                        program = program,
                        selectedBlockId = selectedBlockId,
                        dragState = dragState,
                        onSelectBlock = onSelectBlock,
                        onRegisterSlot = onRegisterSlot,
                        onStartDragExisting = onStartDragExisting,
                        onUpdateDrag = onUpdateDrag,
                        onEndDrag = onEndDrag,
                        onParamClick = onParamClick,
                        onMutatorClick = onMutatorClick,
                    )
                }
            }
            DropSlotIndicator(
                slot = slotForIndex(children.size),
                isHovered = dragState?.hoveredSlot == slotForIndex(children.size),
                onRegisterSlot = onRegisterSlot,
                restingHeight = 6,
            )
        }
    }
}

@Composable
fun RenderedCanvasBlock(
    block: BlockNode,
    program: SketchProgram,
    selectedBlockId: String?,
    dragState: DragState?,
    onSelectBlock: (String?) -> Unit,
    onRegisterSlot: (DropSlot, Rect) -> Unit,
    onStartDragExisting: (BlockNode, Offset) -> Unit,
    onUpdateDrag: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onParamClick: (BlockNode, BlockParam) -> Unit,
    onMutatorClick: (BlockNode) -> Unit,
) {
    val isSelected = selectedBlockId == block.id
    val catColor = effectiveBlockColor(block)
    var blockOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    val dragModifier = Modifier
        .onGloballyPositioned { coords ->
            blockOriginInRoot = coords.positionInRoot()
        }
        .pointerInput(block.id) {
            detectDragGestures(
                onDragStart = { localOffset ->
                    onStartDragExisting(block, blockOriginInRoot + localOffset)
                },
                onDrag = { change, _ ->
                    change.consume()
                    onUpdateDrag(blockOriginInRoot + change.position)
                },
                onDragEnd = { onEndDrag() },
                onDragCancel = { onEndDrag() },
            )
        }
        .clickable { onSelectBlock(block.id) }

    if (block.type == "text_join") {
        TextJoinBlock(
            block = block,
            isInteractive = true,
            isSelected = isSelected,
            hoveredSlot = dragState?.hoveredSlot,
            onRegisterSlot = onRegisterSlot,
            onParamClick = onParamClick,
            onMutatorClick = onMutatorClick,
            modifier = dragModifier,
        )
    } else if (block.shape == BlockShapeKind.C_BLOCK) {
        UnifiedCBlock(
            block = block,
            program = program,
            isInteractive = true,
            isSelected = isSelected,
            selectedBlockId = selectedBlockId,
            dragState = dragState,
            onSelectBlock = onSelectBlock,
            onRegisterSlot = onRegisterSlot,
            onStartDragExisting = onStartDragExisting,
            onUpdateDrag = onUpdateDrag,
            onEndDrag = onEndDrag,
            onParamClick = onParamClick,
            onMutatorClick = onMutatorClick,
            modifier = dragModifier,
        )
    } else {
        val isExpr = block.shape == BlockShapeKind.EXPRESSION
        val startPad = if (isExpr) 13.dp else 12.dp
        val endPad = if (isExpr) 9.dp else 12.dp
        val vertPad = if (isExpr) 6.dp else 8.dp
        Box(
            modifier = dragModifier
                .blockPuzzleBackground(
                    color = catColor,
                    shapeKind = block.shape,
                    isSelected = isSelected,
                    hasTopNotch = !block.isInitializerStatement(),
                    hasBottomTab = !block.isTerminalStatement(),
                    isInitializer = block.isInitializerStatement(),
                )
                .padding(start = startPad, end = endPad, top = vertPad, bottom = vertPad),
        ) {
            BlockChipRow(
                block = block,
                program = program,
                isInteractive = true,
                hoveredSlot = dragState?.hoveredSlot,
                onRegisterSlot = onRegisterSlot,
                onParamClick = onParamClick,
                onMutatorClick = onMutatorClick,
            )
        }
    }
}

@Composable
private fun DropSlotIndicator(
    slot: DropSlot,
    isHovered: Boolean,
    onRegisterSlot: (DropSlot, Rect) -> Unit,
    restingHeight: Int,
) {
    val h = if (isHovered) 22.dp else restingHeight.dp
    Box(
        modifier = Modifier
            .widthIn(min = 120.dp)
            .height(h)
            .onGloballyPositioned { coords ->
                onRegisterSlot(slot, coords.boundsInRoot())
            }
            .then(
                if (isHovered) {
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(CatSetupHighlight.copy(alpha = 0.40f))
                        .border(2.dp, CatSetupHighlight, RoundedCornerShape(6.dp))
                } else Modifier
            ),
    )
}
