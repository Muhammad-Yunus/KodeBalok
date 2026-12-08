package com.example.ui.screens

import android.hardware.usb.UsbDevice
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hardware.HardwareState
import com.example.model.*
import com.example.ui.theme.*
import com.example.ui.workspace.*
import com.example.viewmodel.DropSlot
import com.example.viewmodel.WorkspaceUiState
import kotlin.math.roundToInt

@Composable
fun WorkspaceScreen(
    uiState: WorkspaceUiState,
    hardwareState: HardwareState,
    companionBridgeCode: String,
    pickedBinaryName: String?,
    pickedBinaryBytes: ByteArray?,
    onBackHome: () -> Unit,
    onSelectPack: (BlockPack) -> Unit,
    onToggleCategory: (BlockCategory) -> Unit,
    onCloseFlyout: () -> Unit,
    onSelectBlock: (String?) -> Unit,
    onPanCanvas: (Offset) -> Unit,
    onCenterCanvas: () -> Unit,
    onRegisterDropSlot: (DropSlot, Rect) -> Unit,
    onClearDropSlots: () -> Unit,
    onRegisterTrashBounds: (Rect?) -> Unit,
    onQuickInsertBlock: (BlockNode) -> Unit,
    onStartDragFromFlyout: (BlockNode, Offset) -> Unit,
    onStartDragExistingBlock: (BlockNode, Offset) -> Unit,
    onUpdateDragPosition: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onUpdateBlockParam: (String, String, String) -> Unit,
    onToggleIfMutator: (String) -> Unit,
    onDeleteBlock: (String) -> Unit,
    onAddVariable: (String, String, String) -> Unit,
    onAddArray: (String, String, Int) -> Unit,
    onRenameSketch: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSetMoreMenuOpen: (Boolean) -> Unit,
    onSaveSketch: () -> Unit,
    onExportJsonClick: () -> Unit,
    onExportInoClick: () -> Unit,
    onLoadFileClick: () -> Unit,
    onToggleFabMenu: () -> Unit,
    onToggleCodeSplit: () -> Unit,
    onUpdateSplitRatio: (Float) -> Unit,
    onCompileClick: () -> Unit,
    onDismissCompileResult: () -> Unit,
    onOpenMonitor: () -> Unit,
    onDismissMonitor: () -> Unit,
    onOpenUploadOta: () -> Unit,
    onDismissUploadOta: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissSettings: () -> Unit,
    onSelectBoard: (Esp32Board) -> Unit,
    onSaveCompilerConfig: (String, String) -> Unit,
    onScanDevices: () -> Unit,
    onRefreshUsb: () -> Unit,
    onConnectUsb: (UsbDevice) -> Unit,
    onConnectWifi: (String, Int) -> Unit,
    onConnectTcp: (String, Int) -> Unit,
    onDisconnectDevice: () -> Unit,
    onBaudChange: (Int) -> Unit,
    onSendSerial: (String, Boolean) -> Unit,
    onClearSerial: () -> Unit,
    onSetGpio: (String, Int, Int, String, Int) -> Unit,
    onSaveEndpoint: (String, String, String) -> Unit,
    onLoadBridgeBlocks: () -> Unit,
    onPickBinaryFile: () -> Unit,
    onStartOta: (String, Int, Boolean, ByteArray) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPackMenu by remember { mutableStateOf(false) }
    var editingParam by remember { mutableStateOf<Pair<BlockNode, BlockParam>?>(null) }
    var newVarOrArrayIsArray by remember { mutableStateOf<Boolean?>(null) }
    var showExportChoiceDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var workspaceWidthPx by remember { mutableIntStateOf(1) }

    val categoriesInPack = remember(uiState.selectedPack) {
        BlockCategory.entries.filter { it.pack == uiState.selectedPack }
    }

    DisposableEffect(Unit) {
        onDispose {
            onClearDropSlots()
            onRegisterTrashBounds(null)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PureWhite),
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Left Sidebar (#FFF6F3 warm blush-peach)
            Column(
                modifier = Modifier
                    .width(204.dp)
                    .fillMaxHeight()
                    .background(SidebarIceBg)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Left + WindowInsetsSides.Vertical)
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                // Top Back Button
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .shadow(6.dp, CircleShape, clip = false)
                        .clip(CircleShape)
                        .background(PureWhite)
                        .clickable(onClick = onBackHome)
                        .testTag("workspace_back_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back to Sketch List",
                        tint = TextPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Pack Dropdown Pill ("Basic Blocks ⌄" / "Input Modules ⌄" / "Output Modules ⌄")
                Box {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = PureWhite,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable { showPackMenu = true }
                            .testTag("pack_selector_dropdown"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = uiState.selectedPack.title,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Select block pack",
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showPackMenu,
                        onDismissRequest = { showPackMenu = false },
                        containerColor = PureWhite,
                    ) {
                        BlockPack.entries.forEach { pack ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = pack.title,
                                        fontWeight = if (pack == uiState.selectedPack) FontWeight.Bold else FontWeight.Normal,
                                        color = if (pack == uiState.selectedPack) BlockoliGreen else TextPrimary,
                                    )
                                },
                                onClick = {
                                    showPackMenu = false
                                    onSelectPack(pack)
                                },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Category List with 8dp colored dots and solid colored active pill
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    items(categoriesInPack, key = { it.name }) { cat ->
                        val isSelected = uiState.selectedCategory == cat
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(cat.color)
                                    .clickable { onToggleCategory(cat) }
                                    .padding(horizontal = 14.dp)
                                    .testTag("category_${cat.name}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = cat.title,
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { onToggleCategory(cat) }
                                    .padding(horizontal = 10.dp)
                                    .testTag("category_${cat.name}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(cat.color),
                                )
                                Text(
                                    text = cat.title,
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 14.sp,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Right Main Workspace Area (Canvas + optional draggable Code Split View)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onSizeChanged { workspaceWidthPx = it.width.coerceAtLeast(1) },
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    BlockCanvasView(
                        program = uiState.program,
                        selectedBlockId = uiState.selectedBlockId,
                        dragState = uiState.dragState,
                        canvasPan = uiState.canvasPan,
                        canvasZoom = uiState.canvasZoom,
                        onPanCanvas = onPanCanvas,
                        onSelectBlock = { id ->
                            if (uiState.selectedCategory != null) onCloseFlyout()
                            if (uiState.isMoreMenuOpen) onSetMoreMenuOpen(false)
                            onSelectBlock(id)
                        },
                        onRegisterSlot = onRegisterDropSlot,
                        onStartDragExisting = onStartDragExistingBlock,
                        onUpdateDrag = onUpdateDragPosition,
                        onEndDrag = onEndDrag,
                        onParamClick = { block, param ->
                            if (param.kind == ParamKind.CHECKBOX) {
                                val toggled = if (param.value == "true") "false" else "true"
                                onUpdateBlockParam(block.id, param.key, toggled)
                            } else {
                                editingParam = block to param
                            }
                        },
                        onMutatorClick = { block ->
                            onToggleIfMutator(block.id)
                        },
                        modifier = Modifier
                            .weight(if (uiState.isCodeSplitVisible) uiState.splitRatio else 1f)
                            .fillMaxHeight(),
                    )

                    if (uiState.isCodeSplitVisible) {
                        // Draggable vertical divider handle
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .fillMaxHeight()
                                .background(Color(0xFFE5E7EB))
                                .pointerInput(workspaceWidthPx) {
                                    detectHorizontalDragGestures { change, dragAmount ->
                                        change.consume()
                                        onUpdateSplitRatio(dragAmount / workspaceWidthPx.toFloat())
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(TextMuted),
                            )
                        }

                        CodeSplitPanel(
                            code = uiState.generatedCode,
                            onCopyCode = { onShowToast("Copied ESP32 C++ code") },
                            onExportIno = onExportInoClick,
                            modifier = Modifier
                                .weight(1f - uiState.splitRatio)
                                .fillMaxHeight(),
                        )
                    }
                }

                // Translucent Block Flyout Drawer anchored to left edge of canvas
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.selectedCategory != null,
                    enter = fadeIn() + slideInHorizontally { -it / 3 },
                    exit = fadeOut() + slideOutHorizontally { -it / 3 },
                    modifier = Modifier.align(Alignment.CenterStart),
                ) {
                    uiState.selectedCategory?.let { cat ->
                        BlockFlyoutDrawer(
                            category = cat,
                            program = uiState.program,
                            onQuickInsert = onQuickInsertBlock,
                            onStartDragFromFlyout = onStartDragFromFlyout,
                            onUpdateDrag = onUpdateDragPosition,
                            onEndDrag = onEndDrag,
                            onOpenNewVariableDialog = { newVarOrArrayIsArray = false },
                            onOpenNewArrayDialog = { newVarOrArrayIsArray = true },
                        )
                    }
                }

                // Top-Right Floating Controls: Selected Delete, Undo, Redo, "..." Green-Bordered Menu Button
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Right)
                        )
                        .padding(top = 12.dp, end = 16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (uiState.selectedBlockId != null && uiState.selectedBlockId != "root") {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFEE2E2))
                                    .border(1.2.dp, CatFunctionRed, CircleShape)
                                    .clickable { onDeleteBlock(uiState.selectedBlockId) }
                                    .testTag("delete_selected_block_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete selected block",
                                    tint = CatFunctionRed,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (uiState.canUndo) UndoActiveGray else UndoDisabledGray)
                                .clickable(enabled = uiState.canUndo, onClick = onUndo)
                                .testTag("undo_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = "Undo",
                                tint = PureWhite,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (uiState.canRedo) UndoActiveGray else UndoDisabledGray)
                                .clickable(enabled = uiState.canRedo, onClick = onRedo)
                                .testTag("redo_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Redo,
                                contentDescription = "Redo",
                                tint = PureWhite,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(PureWhite.copy(alpha = 0.92f))
                                .border(1.4.dp, BlockoliGreen, CircleShape)
                                .clickable { onSetMoreMenuOpen(!uiState.isMoreMenuOpen) }
                                .testTag("more_menu_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "More actions",
                                tint = BlockoliGreen,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    // Green-Bordered Popup Menu matching Screenshot 1 (Home, Save, Export, Load + Settings)
                    AnimatedVisibility(
                        visible = uiState.isMoreMenuOpen,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = PureWhite,
                            shadowElevation = 10.dp,
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .width(176.dp)
                                .border(1.3.dp, BlockoliGreen, RoundedCornerShape(18.dp)),
                        ) {
                            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                MoreMenuItem(
                                    icon = Icons.Outlined.Home,
                                    label = "Home",
                                    testTag = "menu_home",
                                    onClick = {
                                        onSetMoreMenuOpen(false)
                                        onBackHome()
                                    },
                                )
                                MoreMenuItem(
                                    icon = Icons.Outlined.Save,
                                    label = "Save",
                                    testTag = "menu_save",
                                    onClick = {
                                        onSetMoreMenuOpen(false)
                                        onSaveSketch()
                                    },
                                )
                                MoreMenuItem(
                                    icon = Icons.Rounded.FileDownload,
                                    label = "Export",
                                    testTag = "menu_export",
                                    onClick = {
                                        onSetMoreMenuOpen(false)
                                        showExportChoiceDialog = true
                                    },
                                )
                                MoreMenuItem(
                                    icon = Icons.Rounded.Output,
                                    label = "Load",
                                    testTag = "menu_load",
                                    onClick = {
                                        onSetMoreMenuOpen(false)
                                        onLoadFileClick()
                                    },
                                )
                                HorizontalDivider(
                                    color = BorderLight.copy(alpha = 0.6f),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                                )
                                MoreMenuItem(
                                    icon = Icons.Outlined.Edit,
                                    label = "Rename",
                                    testTag = "menu_rename",
                                    onClick = {
                                        onSetMoreMenuOpen(false)
                                        showRenameDialog = true
                                    },
                                )
                                MoreMenuItem(
                                    icon = Icons.Outlined.Settings,
                                    label = "Board & Compiler",
                                    testTag = "menu_settings",
                                    onClick = {
                                        onSetMoreMenuOpen(false)
                                        onOpenSettings()
                                    },
                                )
                            }
                        }
                    }
                }

                // Bottom-Right Center Crosshair + Expanding FAB Menu (Code, Monitor, Compile, Upload)
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Right)
                        )
                        .padding(end = 20.dp, bottom = 18.dp),
                ) {
                    // Crosshair center button above the main FAB
                    Box(
                        modifier = Modifier
                            .padding(end = 9.dp)
                            .size(38.dp)
                            .shadow(6.dp, CircleShape, clip = false)
                            .clip(CircleShape)
                            .background(PureWhite)
                            .clickable(onClick = onCenterCanvas)
                            .testTag("center_canvas_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterCenterFocus,
                            contentDescription = "Center canvas",
                            tint = BlockoliGreen,
                            modifier = Modifier.size(19.dp),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        AnimatedVisibility(
                            visible = uiState.isFabMenuExpanded,
                            enter = fadeIn() + slideInHorizontally { it / 2 },
                            exit = fadeOut() + slideOutHorizontally { it / 2 },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                FabMintOption(
                                    icon = Icons.Rounded.Code,
                                    label = "Code",
                                    isActive = uiState.isCodeSplitVisible,
                                    testTag = "fab_code",
                                    onClick = onToggleCodeSplit,
                                )
                                FabMintOption(
                                    icon = Icons.Rounded.Terminal,
                                    label = "Monitor",
                                    isActive = uiState.isMonitorOpen,
                                    testTag = "fab_monitor",
                                    onClick = onOpenMonitor,
                                )
                                FabMintOption(
                                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                                    label = if (uiState.isCompiling) "..." else "Compile",
                                    isActive = false,
                                    testTag = "fab_compile",
                                    onClick = onCompileClick,
                                )
                                FabMintOption(
                                    icon = Icons.Rounded.FileUpload,
                                    label = "Upload",
                                    isActive = uiState.isUploadOtaOpen,
                                    testTag = "fab_upload",
                                    onClick = onOpenUploadOta,
                                )
                            }
                        }

                        // Main Green Circular FAB (+ / ×)
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .shadow(6.dp, CircleShape, clip = false)
                                .clip(CircleShape)
                                .background(BlockoliGreenFab)
                                .clickable(onClick = onToggleFabMenu)
                                .testTag("main_fab_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (uiState.isFabMenuExpanded) Icons.Rounded.Close else Icons.Rounded.Add,
                                contentDescription = if (uiState.isFabMenuExpanded) "Close tools" else "Open tools",
                                tint = PureWhite,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }

                // Bottom-Center Trash Drop Target while dragging an existing block
                if (uiState.dragState?.fromExistingBlockId != null) {
                    val overTrash = uiState.dragState.isOverTrash
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 26.dp)
                            .size(if (overTrash) 68.dp else 56.dp)
                            .onGloballyPositioned { coords ->
                                onRegisterTrashBounds(coords.boundsInRoot())
                            }
                            .shadow(8.dp, CircleShape)
                            .clip(CircleShape)
                            .background(if (overTrash) CatFunctionRed else Color(0xFFFEE2E2))
                            .border(2.dp, CatFunctionRed, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Drop here to delete block",
                            tint = if (overTrash) PureWhite else CatFunctionRed,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                } else {
                    SideEffect { onRegisterTrashBounds(null) }
                }

                // Toast Banner
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.toastMessage != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                        .padding(top = 14.dp),
                ) {
                    uiState.toastMessage?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = TextPrimary.copy(alpha = 0.88f),
                            shadowElevation = 6.dp,
                        ) {
                            Text(
                                text = msg,
                                fontFamily = InterFontFamily,
                                fontSize = 13.sp,
                                color = PureWhite,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }

        // Floating Drag Ghost following user finger anywhere on screen
        uiState.dragState?.let { drag ->
            val ghostModifier = Modifier
                .offset {
                    IntOffset(
                        (drag.pointerRootOffset.x - 40f).roundToInt(),
                        (drag.pointerRootOffset.y - 24f).roundToInt(),
                    )
                }
                .alpha(0.88f)
            if (drag.block.type == "text_join") {
                TextJoinBlock(
                    block = drag.block,
                    isInteractive = false,
                    isSelected = true,
                    hoveredSlot = null,
                    onRegisterSlot = { _, _ -> },
                    onParamClick = { _, _ -> },
                    onMutatorClick = {},
                    modifier = ghostModifier,
                )
            } else if (drag.block.shape == BlockShapeKind.C_BLOCK) {
                UnifiedCBlock(
                    block = drag.block,
                    program = uiState.program,
                    isInteractive = false,
                    isSelected = true,
                    selectedBlockId = null,
                    dragState = null,
                    onSelectBlock = {},
                    onRegisterSlot = { _, _ -> },
                    onStartDragExisting = { _, _ -> },
                    onUpdateDrag = {},
                    onEndDrag = {},
                    onParamClick = { _, _ -> },
                    onMutatorClick = {},
                    modifier = ghostModifier,
                )
            } else {
                val isExpr = drag.block.shape == BlockShapeKind.EXPRESSION
                Box(
                    modifier = ghostModifier
                        .blockPuzzleBackground(
                            color = effectiveBlockColor(drag.block),
                            shapeKind = drag.block.shape,
                            isSelected = true,
                            hasTopNotch = !drag.block.isInitializerStatement(),
                            hasBottomTab = !drag.block.isTerminalStatement(),
                            isInitializer = drag.block.isInitializerStatement(),
                        )
                        .padding(
                            start = if (isExpr) 13.dp else 12.dp,
                            end = if (isExpr) 9.dp else 12.dp,
                            top = if (isExpr) 6.dp else 8.dp,
                            bottom = if (isExpr) 6.dp else 8.dp,
                        ),
                ) {
                    BlockChipRow(
                        block = drag.block,
                        program = uiState.program,
                        isInteractive = false,
                        hoveredSlot = null,
                        onRegisterSlot = { _, _ -> },
                        onParamClick = { _, _ -> },
                        onMutatorClick = {},
                    )
                }
            }
        }
    }

    // Modals & Hardware Dialogs
    uiState.compileProgress?.let { progress ->
        CompileResultDialog(
            progress = progress,
            board = uiState.program.board(),
            lineCount = uiState.generatedCode.lines().size,
            onDismiss = onDismissCompileResult,
            onCopyLog = { onShowToast("Copied compilation log") },
            onExportIno = onExportInoClick,
            onOpenSettings = onOpenSettings,
            onOpenOtaUpload = onOpenUploadOta,
        )
    }

    editingParam?.let { (block, param) ->
        ParamEditorDialog(
            block = block,
            param = param,
            onSave = { newVal -> onUpdateBlockParam(block.id, param.key, newVal) },
            onDismiss = { editingParam = null },
        )
    }

    newVarOrArrayIsArray?.let { isArray ->
        CreateVariableOrArrayDialog(
            isArray = isArray,
            onCreate = { name, type, extra ->
                if (isArray) {
                    onAddArray(name, type, extra.toIntOrNull() ?: 5)
                } else {
                    onAddVariable(name, type, extra)
                }
            },
            onDismiss = { newVarOrArrayIsArray = null },
        )
    }

    if (uiState.isSettingsDialogOpen) {
        SettingsDialog(
            settings = uiState.settings,
            onSelectBoard = onSelectBoard,
            onSaveCompilerConfig = onSaveCompilerConfig,
            onDismiss = onDismissSettings,
        )
    }

    if (uiState.isMonitorOpen) {
        HardwareMonitorDialog(
            hardwareState = hardwareState,
            settings = uiState.settings,
            companionBridgeCode = companionBridgeCode,
            onScanDevices = onScanDevices,
            onRefreshUsb = onRefreshUsb,
            onConnectUsb = onConnectUsb,
            onConnectWifi = onConnectWifi,
            onConnectTcp = onConnectTcp,
            onDisconnect = onDisconnectDevice,
            onBaudChange = onBaudChange,
            onSendSerial = onSendSerial,
            onClearSerial = onClearSerial,
            onSetGpio = onSetGpio,
            onSaveEndpoint = onSaveEndpoint,
            onLoadBridgeBlocks = onLoadBridgeBlocks,
            onDismiss = onDismissMonitor,
        )
    }

    if (uiState.isUploadOtaOpen) {
        OtaUploadDialog(
            hardwareState = hardwareState,
            settings = uiState.settings,
            compileResult = uiState.compileResult,
            pickedBinaryName = pickedBinaryName,
            pickedBinaryBytes = pickedBinaryBytes,
            onScanDevices = onScanDevices,
            onPickBinaryFile = onPickBinaryFile,
            onSaveEndpoint = onSaveEndpoint,
            onStartOta = onStartOta,
            onDismiss = onDismissUploadOta,
        )
    }

    if (showExportChoiceDialog) {
        AlertDialog(
            onDismissRequest = { showExportChoiceDialog = false },
            containerColor = PureWhite,
            title = { Text("Export Sketch", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ListItem(
                        headlineContent = { Text("KodeBalok Sketch (.blockoli.json)") },
                        supportingContent = { Text("Re-openable block project file") },
                        leadingContent = { Icon(Icons.Rounded.Widgets, contentDescription = null, tint = BlockoliGreen) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showExportChoiceDialog = false
                                onExportJsonClick()
                            },
                    )
                    ListItem(
                        headlineContent = { Text("Arduino C++ Source (.ino)") },
                        supportingContent = { Text("Ready to open in Arduino IDE or PlatformIO") },
                        leadingContent = { Icon(Icons.Rounded.Code, contentDescription = null, tint = BlockoliTealHeader) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showExportChoiceDialog = false
                                onExportInoClick()
                            },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showExportChoiceDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showRenameDialog) {
        var nameInput by remember(uiState.program.name) { mutableStateOf(uiState.program.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = PureWhite,
            title = { Text("Rename Sketch", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameSketch(nameInput)
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BlockoliGreen),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun MoreMenuItem(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextPrimary,
            modifier = Modifier.size(19.dp),
        )
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            color = TextPrimary,
        )
    }
}

@Composable
private fun FabMintOption(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .shadow(4.dp, CircleShape, clip = false)
            .clip(CircleShape)
            .background(if (isActive) Color(0xFFFFD6E4) else BlockoliMintChipBg)
            .then(
                if (isActive) Modifier.border(1.5.dp, BlockoliGreen, CircleShape) else Modifier
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = TextPrimary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
                color = TextPrimary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
