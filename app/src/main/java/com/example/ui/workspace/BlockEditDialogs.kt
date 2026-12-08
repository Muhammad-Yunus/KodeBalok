package com.example.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.UserSettings
import com.example.engine.CompileLogLevel
import com.example.engine.CompileProgressState
import com.example.engine.Esp32Compiler
import com.example.engine.ServerLibraryInfo
import com.example.model.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompileResultDialog(
    progress: CompileProgressState,
    board: Esp32Board,
    lineCount: Int,
    onDismiss: () -> Unit,
    onCopyLog: (String) -> Unit,
    onExportIno: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenOtaUpload: () -> Unit,
) {
    val result = progress.result
    val logListState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(progress.logs.size) {
        if (progress.logs.isNotEmpty()) {
            logListState.animateScrollToItem(progress.logs.lastIndex)
        }
    }

    val headerColor = when {
        progress.isCompiling -> BlockoliGreen
        result?.success == true -> BlockoliSuccessGreen
        else -> CatFunctionRed
    }

    val headerTitle = when {
        progress.isCompiling -> "Compiling ESP32 Firmware..."
        result != null -> result.title
        else -> "ESP32 Compiler"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = PureWhite,
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .fillMaxHeight(0.90f)
                .widthIn(max = 880.dp)
                .heightIn(max = 580.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerColor)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (progress.isCompiling) {
                            CircularProgressIndicator(
                                color = PureWhite,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(PureWhite.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (result?.success == true) Icons.Rounded.Check else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = PureWhite,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Column {
                            Text(
                                text = headerTitle,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = PureWhite,
                            )
                            Text(
                                text = "${board.displayName} • ${board.fqbn}",
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                color = PureWhite.copy(alpha = 0.88f),
                            )
                        }
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = PureWhite)
                    }
                }

                // Spacious Two-Pane Landscape Body
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Left Pane: Progress, Summary, Metrics & Actions
                    Column(
                        modifier = Modifier
                            .weight(0.39f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            // Stage & Progress Bar
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = progress.stageLabel.ifBlank { "Ready" },
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = TextPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${(progress.progressFraction.coerceIn(0f, 1f) * 100).roundToInt()}%",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = headerColor,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progress.progressFraction.coerceIn(0f, 1f) },
                                    color = headerColor,
                                    trackColor = Color(0xFFE5E7EB),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                )
                            }

                            // Summary + Metrics
                            if (result != null) {
                                Text(
                                    text = result.summary,
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.sp,
                                    color = if (result.success) TextPrimary else CatFunctionRed,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    CompileMetricChip("$lineCount lines C++")
                                    if (result.estimatedFlashKb > 0) {
                                        val flashPrefix = if (result.firmwareBytes != null) "Binary" else "Est. Flash"
                                        CompileMetricChip("$flashPrefix ${result.estimatedFlashKb} KB")
                                    }
                                    if (result.estimatedRamBytes > 0) {
                                        CompileMetricChip("Est. SRAM ${result.estimatedRamBytes / 1024} KB")
                                    }
                                    result.firmwareMd5?.let { md5 ->
                                        CompileMetricChip("MD5 ${md5.take(8)}…")
                                    }
                                    result.requiredLibraries.forEach { lib ->
                                        CompileMetricChip(lib, tint = BlockoliMintChipBg)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Left Pane Footer Buttons
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (result != null) {
                                if (result.firmwareBytes != null) {
                                    Button(
                                        onClick = {
                                            onDismiss()
                                            onOpenOtaUpload()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = BlockoliGreen),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(42.dp)
                                            .testTag("compile_flash_ota_button"),
                                    ) {
                                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Flash via OTA", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                onDismiss()
                                                onOpenSettings()
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(40.dp),
                                        ) {
                                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Compiler URL", fontSize = 12.sp, maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = onExportIno,
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(40.dp),
                                        ) {
                                            Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Export .ino", fontSize = 12.sp, maxLines = 1)
                                        }
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .testTag("compile_close_button"),
                            ) {
                                Text(
                                    text = if (progress.isCompiling) "Cancel" else stringResource(R.string.action_close),
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }

                    // Right Pane: Full-Height Dark Monospace Compilation Output Log
                    Column(
                        modifier = Modifier
                            .weight(0.61f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Terminal,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Compilation Output Log",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = TextPrimary,
                                )
                                if (progress.logs.isNotEmpty()) {
                                    Text(
                                        text = "(${progress.logs.size})",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = TextSecondary,
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SidebarIceBg,
                                border = androidx.compose.foundation.BorderStroke(1.dp, BorderLight),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val fullLog = progress.logs.joinToString("\n") {
                                            "[${it.timestamp}] [${it.stage}] ${it.message}"
                                        }
                                        clipboard.setText(AnnotatedString(fullLog))
                                        onCopyLog(fullLog)
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy Log",
                                        tint = BlockoliGreen,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "Copy Log",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.5.sp,
                                        color = BlockoliGreen,
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF0F172A))
                                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
                                .padding(14.dp),
                        ) {
                            if (progress.logs.isEmpty()) {
                                Text(
                                    text = "Starting ESP32 toolchain verification...",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = Color(0xFF94A3B8),
                                )
                            } else {
                                SelectionContainer(modifier = Modifier.fillMaxSize()) {
                                    LazyColumn(
                                        state = logListState,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxSize(),
                                    ) {
                                        items(progress.logs) { entry ->
                                            val msgColor = when (entry.level) {
                                                CompileLogLevel.INFO -> Color(0xFFE2E8F0)
                                                CompileLogLevel.WARN -> Color(0xFFFBBF24)
                                                CompileLogLevel.ERROR -> Color(0xFFF87171)
                                                CompileLogLevel.SUCCESS -> Color(0xFF34D399)
                                            }
                                            val stageColor = when (entry.level) {
                                                CompileLogLevel.ERROR -> Color(0xFFEF4444)
                                                CompileLogLevel.WARN -> Color(0xFFF59E0B)
                                                CompileLogLevel.SUCCESS -> Color(0xFF10B981)
                                                CompileLogLevel.INFO -> Color(0xFF38BDF8)
                                            }
                                            Text(
                                                text = buildAnnotatedString {
                                                    withStyle(SpanStyle(color = Color(0xFF64748B))) {
                                                        append("${entry.timestamp} ")
                                                    }
                                                    withStyle(SpanStyle(color = stageColor, fontWeight = FontWeight.Bold)) {
                                                        append("[${entry.stage}] ")
                                                    }
                                                    withStyle(SpanStyle(color = msgColor)) {
                                                        append(entry.message)
                                                    }
                                                },
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 12.sp,
                                                lineHeight = 18.sp,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompileMetricChip(
    label: String,
    tint: Color = SidebarIceBg,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = tint,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderLight),
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun ParamEditorDialog(
    block: BlockNode,
    param: BlockParam,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    when (param.kind) {
        ParamKind.PIN -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = PureWhite,
                title = { Text("Select ESP32 GPIO Pin", fontWeight = FontWeight.Bold) },
                text = {
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                        items(Esp32Pins.allPins) { pinInfo ->
                            ListItem(
                                headlineContent = { Text("GPIO ${pinInfo.label}") },
                                supportingContent = {
                                    val caps = buildList {
                                        if (pinInfo.supportsOutput) add("OUT")
                                        if (pinInfo.supportsAdc) add("ADC")
                                        if (pinInfo.supportsPwm) add("PWM")
                                        if (pinInfo.note.isNotBlank()) add(pinInfo.note)
                                    }.joinToString(" • ")
                                    Text(caps, fontSize = 12.sp, color = TextSecondary)
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onSave(pinInfo.label)
                                        onDismiss()
                                    },
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                },
            )
        }
        ParamKind.DROPDOWN, ParamKind.BOOLEAN_EXPR -> {
            val opts = param.options.ifEmpty { listOf("true", "false") }
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = PureWhite,
                title = { Text("Select Value", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        opts.forEach { opt ->
                            ListItem(
                                headlineContent = { Text(opt, fontWeight = FontWeight.Medium) },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onSave(opt)
                                        onDismiss()
                                    },
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                },
            )
        }
        else -> {
            var text by remember { mutableStateOf(param.value) }
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = PureWhite,
                title = { Text("Edit Value", fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onSave(text)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BlockoliGreen),
                    ) {
                        Text("Apply")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                },
            )
        }
    }
}

@Composable
fun CreateVariableOrArrayDialog(
    isArray: Boolean,
    onCreate: (name: String, type: String, extra: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(if (isArray) "readings" else "sensorVal") }
    var type by remember { mutableStateOf("int") }
    var extra by remember { mutableStateOf(if (isArray) "5" else "0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Text(if (isArray) "New Array" else "New Variable", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Identifier Name") },
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("int", "float", "String").forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t) },
                        )
                    }
                }
                OutlinedTextField(
                    value = extra,
                    onValueChange = { extra = it },
                    label = { Text(if (isArray) "Array Size" else "Initial Value") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(name, type, extra)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = CatVariablesOrange),
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    settings: UserSettings,
    onSelectBoard: (Esp32Board) -> Unit,
    onSaveCompilerConfig: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var compilerUrl by remember(settings.compilerServerUrl) { mutableStateOf(settings.compilerServerUrl) }
    var compilerApiKey by remember(settings.compilerApiKey) { mutableStateOf(settings.compilerApiKey) }
    var showApiKey by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    var isChecking by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var serverLibraries by remember { mutableStateOf<List<ServerLibraryInfo>>(emptyList()) }
    var newLibInput by remember { mutableStateOf("") }
    var isInstallingLib by remember { mutableStateOf(false) }

    fun refreshServerInfo() {
        scope.launch {
            isChecking = true
            statusMessage = null
            val res = Esp32Compiler.testServerConnection(compilerUrl, compilerApiKey)
            res.onSuccess { info ->
                statusIsError = false
                statusMessage = info.message
                Esp32Compiler.fetchInstalledLibraries(compilerUrl, compilerApiKey)
                    .onSuccess { libs -> serverLibraries = libs }
            }.onFailure { err ->
                statusIsError = true
                statusMessage = err.message ?: "Connection failed"
                serverLibraries = emptyList()
            }
            isChecking = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = PureWhite,
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .fillMaxHeight(0.88f)
                .widthIn(max = 780.dp)
                .heightIn(max = 560.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BlockoliGreen)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = PureWhite)
                        Text(
                            text = "ESP32 Target & Compiler Settings",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = PureWhite,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = PureWhite)
                    }
                }

                // Body (Two columns in landscape)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    // Left column: Board + URL + Auth Key
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Target ESP32 Board", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextPrimary)
                        Esp32Board.entries.forEach { b ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (settings.board == b) BlockoliMintChipBg else SidebarIceBg)
                                    .clickable { onSelectBoard(b) }
                                    .padding(vertical = 5.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = settings.board == b, onClick = { onSelectBoard(b) })
                                Spacer(Modifier.width(4.dp))
                                Column {
                                    Text(b.displayName, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                    Text(b.fqbn, fontSize = 11.sp, color = TextSecondary)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = compilerUrl,
                            onValueChange = { compilerUrl = it },
                            label = { Text("arduino-cli Server URL (Optional)") },
                            placeholder = { Text("http://192.168.1.50:8080") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_compiler_url_input"),
                        )

                        OutlinedTextField(
                            value = compilerApiKey,
                            onValueChange = { compilerApiKey = it },
                            label = { Text("Server API Key (Optional)") },
                            placeholder = { Text("X-API-Key / Bearer token") },
                            singleLine = true,
                            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle API key visibility",
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_api_key_input"),
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = { refreshServerInfo() },
                                enabled = !isChecking && compilerUrl.isNotBlank(),
                                modifier = Modifier.testTag("settings_test_connection_button"),
                            ) {
                                if (isChecking) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(6.dp))
                                } else {
                                    Icon(Icons.Rounded.WifiFind, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text("Test Connection", fontSize = 12.sp)
                            }
                            statusMessage?.let { msg ->
                                Text(
                                    text = msg,
                                    fontSize = 11.5.sp,
                                    color = if (statusIsError) CatFunctionRed else BlockoliSuccessGreen,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    // Right column: Arduino Library Lifecycle
                    Column(
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SidebarIceBg)
                            .border(1.dp, BorderLight, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("Server Arduino Libraries", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = TextPrimary)
                                Text(
                                    text = "Missing #include libs also auto-install on compile.",
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                )
                            }
                            CompileMetricChip("${serverLibraries.size} installed")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = newLibInput,
                                onValueChange = { newLibInput = it },
                                label = { Text("Install Library") },
                                placeholder = { Text("e.g. ArduinoJson") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    val libName = newLibInput.trim()
                                    if (libName.isNotBlank()) {
                                        scope.launch {
                                            isInstallingLib = true
                                            val res = Esp32Compiler.installServerLibrary(compilerUrl, compilerApiKey, libName)
                                            res.onSuccess { msg ->
                                                statusIsError = false
                                                statusMessage = msg
                                                newLibInput = ""
                                                Esp32Compiler.fetchInstalledLibraries(compilerUrl, compilerApiKey)
                                                    .onSuccess { serverLibraries = it }
                                            }.onFailure { err ->
                                                statusIsError = true
                                                statusMessage = err.message ?: "Install failed"
                                            }
                                            isInstallingLib = false
                                        }
                                    }
                                },
                                enabled = !isInstallingLib && compilerUrl.isNotBlank() && newLibInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = BlockoliGreen),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text(if (isInstallingLib) "..." else "Install", fontSize = 12.sp)
                            }
                        }

                        if (serverLibraries.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (compilerUrl.isBlank()) {
                                        "Enter a compile-server URL and tap Test Connection to view & manage Arduino libraries."
                                    } else {
                                        "Tap Test Connection to load installed libraries from your compile-server."
                                    },
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                items(serverLibraries, key = { it.name }) { lib ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(PureWhite)
                                            .border(1.dp, BorderLight, RoundedCornerShape(10.dp))
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(lib.name, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = TextPrimary)
                                            if (lib.version.isNotBlank()) {
                                                Text("v${lib.version}", fontSize = 11.sp, color = TextSecondary)
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                scope.launch {
                                                    val res = Esp32Compiler.uninstallServerLibrary(compilerUrl, compilerApiKey, lib.name)
                                                    res.onSuccess { msg ->
                                                        statusIsError = false
                                                        statusMessage = msg
                                                        Esp32Compiler.fetchInstalledLibraries(compilerUrl, compilerApiKey)
                                                            .onSuccess { serverLibraries = it }
                                                    }.onFailure { err ->
                                                        statusIsError = true
                                                        statusMessage = err.message ?: "Remove failed"
                                                    }
                                                }
                                            },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Uninstall ${lib.name}",
                                                tint = TextSecondary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Footer Buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSaveCompilerConfig(compilerUrl, compilerApiKey)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BlockoliGreen),
                        modifier = Modifier.testTag("settings_save_button"),
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}
