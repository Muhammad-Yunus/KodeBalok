package com.example

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NicknameScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.BlockoliTheme
import com.example.ui.workspace.SettingsDialog
import com.example.viewmodel.AppScreen
import com.example.viewmodel.BlockoliViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BlockoliTheme {
                BlockoliApp()
            }
        }
    }
}

@Composable
fun BlockoliApp(viewModel: BlockoliViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val hardwareState by viewModel.hardwareState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var pickedBinaryName by remember { mutableStateOf<String?>(null) }
    var pickedBinaryBytes by remember { mutableStateOf<ByteArray?>(null) }

    val loadSketchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val fileName = queryDisplayName(context, uri)
                viewModel.importSketchFromText(text, fileName)
            }.onFailure { err ->
                viewModel.showToast("Failed to read file: ${err.message}")
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(viewModel.exportSketchJson())
                }
                viewModel.showToast("Exported .blockoli.json sketch")
            }.onFailure { err ->
                viewModel.showToast("Export failed: ${err.message}")
            }
        }
    }

    val exportInoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(viewModel.exportCppSource())
                }
                viewModel.showToast("Exported Arduino .ino source")
            }.onFailure { err ->
                viewModel.showToast("Export failed: ${err.message}")
            }
        }
    }

    val pickBinaryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null && bytes.isNotEmpty()) {
                    pickedBinaryBytes = bytes
                    pickedBinaryName = queryDisplayName(context, uri) ?: "firmware.bin"
                    viewModel.showToast("Loaded ${pickedBinaryName} (${bytes.size / 1024} KB)")
                } else {
                    viewModel.showToast("Selected binary file was empty.")
                }
            }.onFailure { err ->
                viewModel.showToast("Failed to load binary: ${err.message}")
            }
        }
    }

    Crossfade(
        targetState = uiState.currentScreen,
        label = "screen_transition",
        modifier = Modifier.fillMaxSize(),
    ) { screen ->
        when (screen) {
            AppScreen.SPLASH -> {
                SplashScreen()
            }

            AppScreen.NICKNAME -> {
                val hasExistingNickname = uiState.settings.nickname.isNotBlank()
                BackHandler(enabled = hasExistingNickname) {
                    viewModel.navigateTo(AppScreen.HOME)
                }
                NicknameScreen(
                    initialNickname = uiState.settings.nickname,
                    onBackClick = if (hasExistingNickname) {
                        { viewModel.navigateTo(AppScreen.HOME) }
                    } else null,
                    onNextClick = { name -> viewModel.saveNickname(name) },
                )
            }

            AppScreen.HOME -> {
                HomeScreen(
                    nickname = uiState.settings.nickname.ifBlank { "Maker" },
                    sketches = uiState.savedSketches,
                    selectedBoard = uiState.settings.board,
                    onNewSketch = { title -> viewModel.createNewSketch(title) },
                    onOpenSketch = { sketch -> viewModel.openSketch(sketch) },
                    onDeleteSketch = { id -> viewModel.deleteSketch(id) },
                    onLoadFileClick = { loadSketchLauncher.launch(arrayOf("*/*")) },
                    onLoadBridgeSketch = { viewModel.loadCompanionBridgeSketch() },
                    onOpenSettings = { viewModel.setSettingsDialogOpen(true) },
                    onEditNickname = { viewModel.navigateTo(AppScreen.NICKNAME) },
                )
                if (uiState.isSettingsDialogOpen) {
                    SettingsDialog(
                        settings = uiState.settings,
                        onSelectBoard = { viewModel.updateBoard(it) },
                        onSaveCompilerConfig = { url, apiKey -> viewModel.updateCompilerConfig(url, apiKey) },
                        onDismiss = { viewModel.setSettingsDialogOpen(false) },
                    )
                }
            }

            AppScreen.WORKSPACE -> {
                BackHandler {
                    when {
                        uiState.isMoreMenuOpen -> viewModel.setMoreMenuOpen(false)
                        uiState.isMonitorOpen -> viewModel.setMonitorOpen(false)
                        uiState.isUploadOtaOpen -> viewModel.setUploadOtaOpen(false)
                        uiState.isSettingsDialogOpen -> viewModel.setSettingsDialogOpen(false)
                        uiState.compileProgress != null -> viewModel.dismissCompileResult()
                        uiState.selectedCategory != null -> viewModel.closeFlyout()
                        else -> viewModel.navigateTo(AppScreen.HOME)
                    }
                }
                val safeBaseName = uiState.program.name
                    .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                    .ifBlank { "esp32_sketch" }

                WorkspaceScreen(
                    uiState = uiState,
                    hardwareState = hardwareState,
                    companionBridgeCode = viewModel.deviceManager.companionBridgeSketch(),
                    pickedBinaryName = pickedBinaryName,
                    pickedBinaryBytes = pickedBinaryBytes,
                    onBackHome = { viewModel.navigateTo(AppScreen.HOME) },
                    onSelectPack = { viewModel.selectPack(it) },
                    onToggleCategory = { viewModel.toggleCategory(it) },
                    onCloseFlyout = { viewModel.closeFlyout() },
                    onSelectBlock = { viewModel.selectBlock(it) },
                    onPanCanvas = { viewModel.panCanvas(it) },
                    onCenterCanvas = { viewModel.centerCanvas() },
                    onRegisterDropSlot = { slot, rect -> viewModel.registerDropSlot(slot, rect) },
                    onClearDropSlots = { viewModel.clearDropSlots() },
                    onRegisterTrashBounds = { viewModel.registerTrashBounds(it) },
                    onQuickInsertBlock = { viewModel.quickInsertBlock(it) },
                    onStartDragFromFlyout = { b, pos -> viewModel.startDragFromFlyout(b, pos) },
                    onStartDragExistingBlock = { b, pos -> viewModel.startDragExistingBlock(b, pos) },
                    onUpdateDragPosition = { viewModel.updateDragPosition(it) },
                    onEndDrag = { viewModel.endDrag() },
                    onUpdateBlockParam = { id, key, v -> viewModel.updateBlockParam(id, key, v) },
                    onToggleIfMutator = { viewModel.toggleIfMutator(it) },
                    onDeleteBlock = { viewModel.deleteBlock(it) },
                    onAddVariable = { n, t, init -> viewModel.addVariable(n, t, init) },
                    onAddArray = { n, t, sz -> viewModel.addArray(n, t, sz) },
                    onRenameSketch = { viewModel.renameCurrentSketch(it) },
                    onUndo = { viewModel.undo() },
                    onRedo = { viewModel.redo() },
                    onSetMoreMenuOpen = { viewModel.setMoreMenuOpen(it) },
                    onSaveSketch = { viewModel.saveCurrentSketch() },
                    onExportJsonClick = { exportJsonLauncher.launch("$safeBaseName.blockoli.json") },
                    onExportInoClick = { exportInoLauncher.launch("$safeBaseName.ino") },
                    onLoadFileClick = { loadSketchLauncher.launch(arrayOf("*/*")) },
                    onToggleFabMenu = { viewModel.toggleFabMenu() },
                    onToggleCodeSplit = { viewModel.toggleCodeSplit() },
                    onUpdateSplitRatio = { viewModel.updateSplitRatio(it) },
                    onCompileClick = { viewModel.compileSketch() },
                    onDismissCompileResult = { viewModel.dismissCompileResult() },
                    onOpenMonitor = {
                        viewModel.refreshUsb()
                        viewModel.setMonitorOpen(true)
                    },
                    onDismissMonitor = { viewModel.setMonitorOpen(false) },
                    onOpenUploadOta = { viewModel.setUploadOtaOpen(true) },
                    onDismissUploadOta = { viewModel.setUploadOtaOpen(false) },
                    onOpenSettings = { viewModel.setSettingsDialogOpen(true) },
                    onDismissSettings = { viewModel.setSettingsDialogOpen(false) },
                    onSelectBoard = { viewModel.updateBoard(it) },
                    onSaveCompilerConfig = { url, apiKey -> viewModel.updateCompilerConfig(url, apiKey) },
                    onScanDevices = { viewModel.scanDevices() },
                    onRefreshUsb = { viewModel.refreshUsb() },
                    onConnectUsb = { viewModel.connectUsb(it) },
                    onConnectWifi = { ip, port -> viewModel.connectWifi(ip, port) },
                    onConnectTcp = { ip, port -> viewModel.connectTcp(ip, port) },
                    onDisconnectDevice = { viewModel.disconnectDevice() },
                    onBaudChange = { viewModel.setBaudRate(it) },
                    onSendSerial = { txt, nl -> viewModel.sendSerial(txt, nl) },
                    onClearSerial = { viewModel.clearSerial() },
                    onSetGpio = { ip, port, gpio, mode, v -> viewModel.setGpio(ip, port, gpio, mode, v) },
                    onSaveEndpoint = { ip, httpP, otaP -> viewModel.updateEspEndpoint(ip, httpP, otaP) },
                    onLoadBridgeBlocks = { viewModel.loadCompanionBridgeSketch() },
                    onPickBinaryFile = { pickBinaryLauncher.launch(arrayOf("*/*")) },
                    onStartOta = { host, port, espOta, fw -> viewModel.uploadOta(host, port, espOta, fw) },
                    onShowToast = { viewModel.showToast(it) },
                )
            }
        }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx)
        }
    }
    return uri.lastPathSegment
}
