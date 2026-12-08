package com.example.viewmodel

import android.app.Application
import android.hardware.usb.UsbDevice
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.PreferencesRepository
import com.example.data.SketchRepository
import com.example.data.UserSettings
import com.example.engine.CompileProgressState
import com.example.engine.CompileResult
import com.example.engine.CppGenerator
import com.example.engine.Esp32Compiler
import com.example.hardware.Esp32DeviceManager
import com.example.hardware.HardwareState
import com.example.model.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

enum class AppScreen {
    SPLASH,
    NICKNAME,
    HOME,
    WORKSPACE,
}

sealed class DropSlot {
    data class Setup(val index: Int) : DropSlot()
    data class Loop(val index: Int) : DropSlot()
    data class CPrimary(val parentId: String, val index: Int) : DropSlot()
    data class CSecondary(val parentId: String, val index: Int) : DropSlot()
    data class FuncBody(val funcId: String, val index: Int) : DropSlot()
    data class ParamSocket(val blockId: String, val paramKey: String) : DropSlot()
}

data class DragState(
    val block: BlockNode,
    val fromExistingBlockId: String? = null,
    val pointerRootOffset: Offset = Offset.Zero,
    val hoveredSlot: DropSlot? = null,
    val isOverTrash: Boolean = false,
)

data class WorkspaceUiState(
    val currentScreen: AppScreen = AppScreen.SPLASH,
    val settings: UserSettings = UserSettings(),
    val savedSketches: List<SketchProgram> = emptyList(),
    val program: SketchProgram = SketchProgram(),
    val generatedCode: String = "",
    val selectedPack: BlockPack = BlockPack.BASIC,
    val selectedCategory: BlockCategory? = null,
    val selectedBlockId: String? = null,
    val isFabMenuExpanded: Boolean = false,
    val isCodeSplitVisible: Boolean = false,
    val splitRatio: Float = 0.54f,
    val isMoreMenuOpen: Boolean = false,
    val isMonitorOpen: Boolean = false,
    val isUploadOtaOpen: Boolean = false,
    val isSettingsDialogOpen: Boolean = false,
    val isCompiling: Boolean = false,
    val compileProgress: CompileProgressState? = null,
    val compileResult: CompileResult? = null,
    val toastMessage: String? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val dragState: DragState? = null,
    val canvasPan: Offset = Offset.Zero,
    val canvasZoom: Float = 1f,
)

class BlockoliViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PreferencesRepository(application)
    private val sketchRepo = SketchRepository(AppDatabase.getInstance(application).sketchDao())
    val deviceManager = Esp32DeviceManager(application)

    private val undoStack = ArrayDeque<SketchProgram>()
    private val redoStack = ArrayDeque<SketchProgram>()

    private val dropSlotBounds = mutableMapOf<DropSlot, Rect>()
    private var trashBounds: Rect? = null
    private var compileJob: Job? = null

    private val _uiState = MutableStateFlow(WorkspaceUiState())
    val uiState: StateFlow<WorkspaceUiState> = _uiState.asStateFlow()
    val hardwareState: StateFlow<HardwareState> = deviceManager.state

    init {
        viewModelScope.launch {
            prefsRepo.settings.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            sketchRepo.sketches.collect { list ->
                _uiState.update { it.copy(savedSketches = list) }
            }
        }
        viewModelScope.launch {
            delay(1300)
            val currentSettings = prefsRepo.settings.first()
            _uiState.update { state ->
                val next = if (currentSettings.nickname.isBlank()) AppScreen.NICKNAME else AppScreen.HOME
                state.copy(currentScreen = next)
            }
        }
        updateCodeForProgram(_uiState.value.program)
    }

    fun navigateTo(screen: AppScreen) {
        _uiState.update { it.copy(currentScreen = screen, isMoreMenuOpen = false) }
    }

    fun saveNickname(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            prefsRepo.setNickname(clean)
            _uiState.update { it.copy(currentScreen = AppScreen.HOME) }
        }
    }

    fun createNewSketch(name: String = "ESP32 Sketch") {
        undoStack.clear()
        redoStack.clear()
        val fresh = SketchProgram(
            id = UUID.randomUUID().toString(),
            name = name,
            boardName = _uiState.value.settings.board.name,
            setupBlocks = emptyList(),
            loopBlocks = emptyList(),
        )
        _uiState.update {
            it.copy(
                program = fresh,
                generatedCode = CppGenerator.generate(fresh),
                currentScreen = AppScreen.WORKSPACE,
                selectedCategory = null,
                selectedBlockId = null,
                isCodeSplitVisible = false,
                isFabMenuExpanded = false,
                canUndo = false,
                canRedo = false,
                canvasPan = Offset.Zero,
                canvasZoom = 1f,
            )
        }
    }

    fun openSketch(sketch: SketchProgram) {
        undoStack.clear()
        redoStack.clear()
        _uiState.update {
            it.copy(
                program = sketch,
                generatedCode = CppGenerator.generate(sketch),
                currentScreen = AppScreen.WORKSPACE,
                selectedCategory = null,
                selectedBlockId = null,
                isCodeSplitVisible = false,
                isFabMenuExpanded = false,
                canUndo = false,
                canRedo = false,
                canvasPan = Offset.Zero,
                canvasZoom = 1f,
            )
        }
    }

    fun deleteSketch(id: String) {
        viewModelScope.launch {
            sketchRepo.deleteSketch(id)
        }
    }

    fun saveCurrentSketch() {
        viewModelScope.launch {
            val current = _uiState.value.program
            sketchRepo.saveSketch(current)
            showToast("Saved '${current.name}'")
        }
    }

    fun renameCurrentSketch(newName: String) {
        val clean = newName.trim().ifBlank { return }
        commitProgram(_uiState.value.program.copy(name = clean))
    }

    fun exportSketchJson(): String = sketchRepo.exportJson(_uiState.value.program)

    fun exportCppSource(): String = _uiState.value.generatedCode

    fun importSketchFromText(raw: String, fileName: String? = null) {
        val parsed = sketchRepo.importJson(raw)
        if (parsed != null) {
            val loaded = parsed.copy(id = UUID.randomUUID().toString(), updatedAt = System.currentTimeMillis())
            viewModelScope.launch {
                sketchRepo.saveSketch(loaded)
                openSketch(loaded)
                showToast("Loaded '${loaded.name}'")
            }
        } else {
            showToast("Could not parse .blockoli.json file (${fileName ?: "unknown"}). Please select a KodeBalok JSON sketch.")
        }
    }

    fun loadCompanionBridgeSketch() {
        val fresh = SketchProgram(
            id = UUID.randomUUID().toString(),
            name = "ESP32 OTA & GPIO Bridge",
            boardName = _uiState.value.settings.board.name,
            setupBlocks = listOf(
                BlockCatalog.serialBeginBlock("115200"),
                BlockCatalog.wifiConnectBlock(),
                BlockCatalog.otaBeginBlock(),
                BlockCatalog.espBridgeStartBlock(),
                BlockCatalog.serialPrintBlock().let { b ->
                    b.copy(params = b.params.map {
                        if (it.key == "val") it.copy(pluggedExpr = BlockCatalog.wifiLocalIpExpr()) else it
                    })
                },
            ),
            loopBlocks = listOf(
                BlockCatalog.otaHandleBlock(),
            ),
        )
        openSketch(fresh)
        showToast("Loaded ESP32 Wi-Fi OTA & GPIO Bridge blocks!")
    }

    fun selectPack(pack: BlockPack) {
        val firstCat = BlockCategory.entries.first { it.pack == pack }
        _uiState.update { it.copy(selectedPack = pack, selectedCategory = firstCat) }
    }

    fun toggleCategory(cat: BlockCategory) {
        _uiState.update { state ->
            val next = if (state.selectedCategory == cat) null else cat
            state.copy(selectedCategory = next)
        }
    }

    fun closeFlyout() {
        _uiState.update { it.copy(selectedCategory = null) }
    }

    fun selectBlock(id: String?) {
        _uiState.update { it.copy(selectedBlockId = id) }
    }

    fun toggleFabMenu() {
        _uiState.update { it.copy(isFabMenuExpanded = !it.isFabMenuExpanded) }
    }

    fun toggleCodeSplit() {
        _uiState.update { it.copy(isCodeSplitVisible = !it.isCodeSplitVisible) }
    }

    fun updateSplitRatio(deltaFraction: Float) {
        _uiState.update {
            it.copy(splitRatio = (it.splitRatio + deltaFraction).coerceIn(0.32f, 0.72f))
        }
    }

    fun setMoreMenuOpen(open: Boolean) {
        _uiState.update { it.copy(isMoreMenuOpen = open) }
    }

    fun setMonitorOpen(open: Boolean) {
        _uiState.update { it.copy(isMonitorOpen = open) }
    }

    fun setUploadOtaOpen(open: Boolean) {
        _uiState.update { it.copy(isUploadOtaOpen = open) }
    }

    fun setSettingsDialogOpen(open: Boolean) {
        _uiState.update { it.copy(isSettingsDialogOpen = open) }
    }

    fun updateBoard(board: Esp32Board) {
        viewModelScope.launch {
            prefsRepo.setBoard(board)
            commitProgram(_uiState.value.program.copy(boardName = board.name))
        }
    }

    fun updateCompilerUrl(url: String) {
        viewModelScope.launch {
            prefsRepo.setCompilerUrl(url)
            showToast("Compiler settings updated")
        }
    }

    fun updateCompilerConfig(url: String, apiKey: String) {
        viewModelScope.launch {
            prefsRepo.setCompilerConfig(url, apiKey)
            showToast("Compiler settings & API key saved")
        }
    }

    fun updateEspEndpoint(ip: String, httpPort: String, otaPort: String) {
        viewModelScope.launch {
            prefsRepo.setEspEndpoint(ip, httpPort, otaPort)
        }
    }

    fun panCanvas(delta: Offset) {
        _uiState.update { it.copy(canvasPan = it.canvasPan + delta) }
    }

    fun centerCanvas() {
        _uiState.update { it.copy(canvasPan = Offset.Zero, canvasZoom = 1f) }
    }

    fun zoomCanvas(factor: Float) {
        _uiState.update { it.copy(canvasZoom = (it.canvasZoom * factor).coerceIn(0.65f, 1.45f)) }
    }

    // --- Drop-slot registration for accurate Drag & Drop ---
    fun registerDropSlot(slot: DropSlot, bounds: Rect) {
        dropSlotBounds[slot] = bounds
    }

    fun clearDropSlots() {
        dropSlotBounds.clear()
    }

    fun registerTrashBounds(bounds: Rect?) {
        trashBounds = bounds
    }

    fun startDragFromFlyout(template: BlockNode, pointerRootOffset: Offset) {
        val freshBlock = deepCloneWithNewIds(template)
        _uiState.update {
            it.copy(
                dragState = DragState(
                    block = freshBlock,
                    fromExistingBlockId = null,
                    pointerRootOffset = pointerRootOffset,
                ),
            )
        }
    }

    fun startDragExistingBlock(block: BlockNode, pointerRootOffset: Offset) {
        _uiState.update {
            it.copy(
                selectedBlockId = block.id,
                dragState = DragState(
                    block = block,
                    fromExistingBlockId = block.id,
                    pointerRootOffset = pointerRootOffset,
                ),
            )
        }
    }

    fun updateDragPosition(pointerRootOffset: Offset) {
        val drag = _uiState.value.dragState ?: return
        val overTrash = drag.fromExistingBlockId != null && (trashBounds?.contains(pointerRootOffset) == true)
        val hovered = if (overTrash) null else findNearestDropSlot(drag.block, drag.fromExistingBlockId, pointerRootOffset)
        _uiState.update {
            it.copy(
                dragState = drag.copy(
                    pointerRootOffset = pointerRootOffset,
                    hoveredSlot = hovered,
                    isOverTrash = overTrash,
                ),
            )
        }
    }

    fun endDrag() {
        val drag = _uiState.value.dragState ?: return
        _uiState.update { it.copy(dragState = null) }

        if (drag.isOverTrash && drag.fromExistingBlockId != null) {
            deleteBlock(drag.fromExistingBlockId)
            return
        }

        val slot = drag.hoveredSlot ?: return
        if (drag.fromExistingBlockId != null) {
            if (isBlockDescendantOrSelf(drag.block, slot)) return
            val withoutOld = removeBlockFromProgram(_uiState.value.program, drag.fromExistingBlockId)
            val updated = insertBlockIntoProgram(withoutOld, drag.block, slot)
            commitProgram(updated)
        } else {
            if (drag.block.type == "func_define" || drag.block.type == "func_define_return") {
                val prog = _uiState.value.program
                commitProgram(prog.copy(customFunctions = prog.customFunctions + drag.block))
            } else {
                val updated = insertBlockIntoProgram(_uiState.value.program, drag.block, slot)
                commitProgram(updated)
            }
            _uiState.update { it.copy(selectedCategory = null, selectedBlockId = drag.block.id) }
        }
    }

    fun cancelDrag() {
        _uiState.update { it.copy(dragState = null) }
    }

    private fun findNearestDropSlot(
        block: BlockNode,
        draggingId: String?,
        pointer: Offset,
    ): DropSlot? {
        val isExpr = block.shape == BlockShapeKind.EXPRESSION
        var best: DropSlot? = null
        var bestDist = Float.MAX_VALUE
        val threshold = 110f

        dropSlotBounds.forEach { (slot, rect) ->
            val matchesShape = when (slot) {
                is DropSlot.ParamSocket -> isExpr && slot.blockId != draggingId
                else -> !isExpr && when (slot) {
                    is DropSlot.CPrimary -> slot.parentId != draggingId
                    is DropSlot.CSecondary -> slot.parentId != draggingId
                    is DropSlot.FuncBody -> slot.funcId != draggingId
                    else -> true
                }
            }
            if (!matchesShape) return@forEach

            val inflated = rect.inflate(36f)
            if (inflated.contains(pointer)) {
                val center = rect.center
                val dist = (center - pointer).getDistance()
                if (dist < bestDist && dist < threshold * 2f) {
                    bestDist = dist
                    best = slot
                }
            }
        }
        return best
    }

    private fun isBlockDescendantOrSelf(dragged: BlockNode, slot: DropSlot): Boolean {
        val targetId = when (slot) {
            is DropSlot.CPrimary -> slot.parentId
            is DropSlot.CSecondary -> slot.parentId
            is DropSlot.FuncBody -> slot.funcId
            is DropSlot.ParamSocket -> slot.blockId
            else -> return false
        }
        if (dragged.id == targetId) return true
        return CppGenerator.collectAllBlocks(
            SketchProgram(setupBlocks = listOf(dragged))
        ).any { it.id == targetId }
    }

    fun quickInsertBlock(template: BlockNode) {
        val fresh = deepCloneWithNewIds(template)
        val prog = _uiState.value.program
        if (fresh.type == "func_define" || fresh.type == "func_define_return") {
            commitProgram(prog.copy(customFunctions = prog.customFunctions + fresh))
            _uiState.update { it.copy(selectedCategory = null, selectedBlockId = fresh.id) }
            return
        }
        if (fresh.shape == BlockShapeKind.EXPRESSION) {
            showToast("Drag this value block onto a puzzle socket inside a statement block.")
            return
        }
        val targetSlot = when {
            fresh.type == "serial_begin" || fresh.type == "esp_wifi_connect" ||
                fresh.type == "esp_ota_begin" || fresh.type == "esp_bridge_start" ||
                fresh.type.endsWith("_start") -> DropSlot.Setup(prog.setupBlocks.size)
            else -> DropSlot.Loop(prog.loopBlocks.size)
        }
        commitProgram(insertBlockIntoProgram(prog, fresh, targetSlot))
        _uiState.update { it.copy(selectedCategory = null, selectedBlockId = fresh.id) }
    }

    fun deleteBlock(blockId: String) {
        val updated = removeBlockFromProgram(_uiState.value.program, blockId)
        commitProgram(updated)
        _uiState.update { it.copy(selectedBlockId = null) }
    }

    fun updateBlockParam(blockId: String, paramKey: String, newValue: String) {
        val updated = mapBlocksInProgram(_uiState.value.program) { b ->
            if (b.id == blockId) {
                b.copy(
                    params = b.params.map { p ->
                        if (p.key == paramKey) p.copy(value = newValue, pluggedExpr = null) else p
                    },
                )
            } else b
        }
        commitProgram(updated)
    }

    fun toggleIfMutator(blockId: String) {
        val updated = mapBlocksInProgram(_uiState.value.program) { b ->
            if (b.id == blockId) {
                when (b.type) {
                    "if" -> b.copy(type = "if_else")
                    "if_else" -> b.copy(type = "if", secondaryChildren = emptyList())
                    "text_join" -> {
                        val keys = listOf("a", "b", "c", "d")
                        val nextCount = when (b.params.size) {
                            2 -> 3
                            3 -> 4
                            else -> 2
                        }
                        val nextParams = (0 until nextCount).map { i ->
                            b.params.getOrNull(i) ?: BlockParam(
                                key = keys[i],
                                label = if (i == 0) "Join" else "",
                                kind = ParamKind.VALUE_EXPR,
                                value = "\"\"",
                            )
                        }
                        b.copy(params = nextParams)
                    }
                    else -> b
                }
            } else b
        }
        commitProgram(updated)
    }

    fun addVariable(name: String, type: String = "int", initialValue: String = "0") {
        val clean = name.trim().replace(Regex("[^a-zA-Z0-9_]"), "_")
        if (clean.isEmpty()) return
        val prog = _uiState.value.program
        if (prog.variables.any { it.name == clean }) return
        commitProgram(prog.copy(variables = prog.variables + VariableDecl(clean, type, initialValue, isArray = false)))
        showToast("Variable '$clean' created")
    }

    fun addArray(name: String, type: String = "int", size: Int = 5) {
        val clean = name.trim().replace(Regex("[^a-zA-Z0-9_]"), "_")
        if (clean.isEmpty()) return
        val prog = _uiState.value.program
        if (prog.variables.any { it.name == clean }) return
        commitProgram(prog.copy(variables = prog.variables + VariableDecl(clean, type, "0", isArray = true, arraySize = size.coerceIn(1, 256))))
        showToast("Array '$clean[$size]' created")
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val prev = undoStack.removeLast()
        redoStack.addLast(_uiState.value.program)
        applyProgramState(prev)
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val next = redoStack.removeLast()
        undoStack.addLast(_uiState.value.program)
        applyProgramState(next)
    }

    private fun commitProgram(newProgram: SketchProgram) {
        undoStack.addLast(_uiState.value.program)
        if (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()
        applyProgramState(newProgram)
    }

    private fun applyProgramState(program: SketchProgram) {
        _uiState.update {
            it.copy(
                program = program,
                generatedCode = CppGenerator.generate(program),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
        viewModelScope.launch {
            sketchRepo.saveSketch(program)
        }
    }

    private fun updateCodeForProgram(program: SketchProgram) {
        _uiState.update { it.copy(generatedCode = CppGenerator.generate(program)) }
    }

    fun compileSketch() {
        compileJob?.cancel()
        val programSnapshot = _uiState.value.program
        val codeSnapshot = _uiState.value.generatedCode
        val compilerUrl = _uiState.value.settings.compilerServerUrl
        val compilerApiKey = _uiState.value.settings.compilerApiKey
        compileJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCompiling = true,
                    compileProgress = CompileProgressState(
                        isCompiling = true,
                        stageLabel = "Initializing ESP32 compiler...",
                        progressFraction = 0.05f,
                    ),
                )
            }
            try {
                Esp32Compiler.compileWithProgress(
                    program = programSnapshot,
                    sourceCode = codeSnapshot,
                    remoteCompilerUrl = compilerUrl,
                    remoteApiKey = compilerApiKey,
                ).collect { progressState ->
                    _uiState.update { state ->
                        state.copy(
                            isCompiling = progressState.isCompiling,
                            compileProgress = progressState,
                            compileResult = progressState.result ?: state.compileResult,
                        )
                    }
                }
            } finally {
                _uiState.update { it.copy(isCompiling = false) }
            }
        }
    }

    fun dismissCompileResult() {
        compileJob?.cancel()
        compileJob = null
        _uiState.update { it.copy(isCompiling = false, compileProgress = null) }
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
        viewModelScope.launch {
            delay(2500)
            _uiState.update { if (it.toastMessage == msg) it.copy(toastMessage = null) else it }
        }
    }

    // Hardware proxies
    fun scanDevices() = deviceManager.startMdnsScan()
    fun refreshUsb() = deviceManager.refreshUsbDevices()
    fun connectUsb(device: UsbDevice) = deviceManager.connectUsbDevice(device)
    fun connectWifi(ip: String, httpPort: Int) = deviceManager.connectWifiBridge(ip, httpPort)
    fun connectTcp(ip: String, port: Int) = deviceManager.connectTcpSerial(ip, port)
    fun disconnectDevice() = deviceManager.disconnect()
    fun setBaudRate(baud: Int) = deviceManager.setBaudRate(baud)
    fun sendSerial(text: String, newline: Boolean) = deviceManager.sendSerialCommand(text, newline)
    fun clearSerial() = deviceManager.clearSerialLog()
    fun setGpio(ip: String, port: Int, gpio: Int, mode: String, value: Int) =
        deviceManager.setRealTimeGpio(ip, port, gpio, mode, value)

    fun uploadOta(host: String, port: Int, useEspOta: Boolean, firmware: ByteArray) {
        viewModelScope.launch {
            val res = if (useEspOta) {
                deviceManager.uploadEspOta(host, port, firmware)
            } else {
                deviceManager.uploadOtaHttp(host, port, firmware)
            }
            res.onSuccess { msg -> showToast(msg) }
                .onFailure { err -> showToast(err.message ?: "OTA upload failed") }
        }
    }

    override fun onCleared() {
        super.onCleared()
        deviceManager.release()
    }

    // --- AST Helper Utilities ---
    private fun deepCloneWithNewIds(node: BlockNode): BlockNode {
        return node.copy(
            id = UUID.randomUUID().toString(),
            params = node.params.map { p ->
                p.copy(pluggedExpr = p.pluggedExpr?.let { deepCloneWithNewIds(it) })
            },
            primaryChildren = node.primaryChildren.map { deepCloneWithNewIds(it) },
            secondaryChildren = node.secondaryChildren.map { deepCloneWithNewIds(it) },
        )
    }

    private fun removeBlockFromProgram(program: SketchProgram, targetId: String): SketchProgram {
        fun filterList(list: List<BlockNode>): List<BlockNode> {
            return list.filter { it.id != targetId }.map { b ->
                b.copy(
                    params = b.params.map { p ->
                        p.copy(
                            pluggedExpr = p.pluggedExpr?.let { expr ->
                                if (expr.id == targetId) null else filterList(listOf(expr)).firstOrNull()
                            }
                        )
                    },
                    primaryChildren = filterList(b.primaryChildren),
                    secondaryChildren = filterList(b.secondaryChildren),
                )
            }
        }
        return program.copy(
            setupBlocks = filterList(program.setupBlocks),
            loopBlocks = filterList(program.loopBlocks),
            customFunctions = filterList(program.customFunctions),
        )
    }

    private fun insertBlockIntoProgram(program: SketchProgram, block: BlockNode, slot: DropSlot): SketchProgram {
        return when (slot) {
            is DropSlot.Setup -> {
                val list = program.setupBlocks.toMutableList()
                list.add(slot.index.coerceIn(0, list.size), block)
                program.copy(setupBlocks = list)
            }
            is DropSlot.Loop -> {
                val list = program.loopBlocks.toMutableList()
                list.add(slot.index.coerceIn(0, list.size), block)
                program.copy(loopBlocks = list)
            }
            is DropSlot.FuncBody -> {
                program.copy(
                    customFunctions = program.customFunctions.map { fn ->
                        if (fn.id == slot.funcId) {
                            val list = fn.primaryChildren.toMutableList()
                            list.add(slot.index.coerceIn(0, list.size), block)
                            fn.copy(primaryChildren = list)
                        } else fn
                    }
                )
            }
            is DropSlot.CPrimary -> mapBlocksInProgram(program) { b ->
                if (b.id == slot.parentId) {
                    val list = b.primaryChildren.toMutableList()
                    list.add(slot.index.coerceIn(0, list.size), block)
                    b.copy(primaryChildren = list)
                } else b
            }
            is DropSlot.CSecondary -> mapBlocksInProgram(program) { b ->
                if (b.id == slot.parentId) {
                    val list = b.secondaryChildren.toMutableList()
                    list.add(slot.index.coerceIn(0, list.size), block)
                    b.copy(secondaryChildren = list)
                } else b
            }
            is DropSlot.ParamSocket -> mapBlocksInProgram(program) { b ->
                if (b.id == slot.blockId) {
                    b.copy(
                        params = b.params.map { p ->
                            if (p.key == slot.paramKey) p.copy(pluggedExpr = block) else p
                        }
                    )
                } else b
            }
        }
    }

    private fun mapBlocksInProgram(program: SketchProgram, transform: (BlockNode) -> BlockNode): SketchProgram {
        fun mapNode(node: BlockNode): BlockNode {
            val mappedChildren = node.copy(
                params = node.params.map { p ->
                    p.copy(pluggedExpr = p.pluggedExpr?.let { mapNode(it) })
                },
                primaryChildren = node.primaryChildren.map { mapNode(it) },
                secondaryChildren = node.secondaryChildren.map { mapNode(it) },
            )
            return transform(mappedChildren)
        }
        return program.copy(
            setupBlocks = program.setupBlocks.map { mapNode(it) },
            loopBlocks = program.loopBlocks.map { mapNode(it) },
            customFunctions = program.customFunctions.map { mapNode(it) },
        )
    }
}
