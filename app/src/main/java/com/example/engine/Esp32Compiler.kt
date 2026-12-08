package com.example.engine

import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class CompileIssue(
    val severity: Severity,
    val line: Int?,
    val message: String,
) {
    enum class Severity { ERROR, WARNING }
}

enum class CompileLogLevel {
    INFO,
    WARN,
    ERROR,
    SUCCESS,
}

data class CompileLogLine(
    val timestamp: String,
    val stage: String,
    val level: CompileLogLevel,
    val message: String,
)

data class CompileResult(
    val success: Boolean,
    val title: String,
    val summary: String,
    val issues: List<CompileIssue> = emptyList(),
    val logs: List<CompileLogLine> = emptyList(),
    val requiredLibraries: List<String> = emptyList(),
    val estimatedFlashKb: Int = 0,
    val estimatedRamBytes: Int = 0,
    val firmwareBytes: ByteArray? = null,
    val firmwareMd5: String? = null,
    val compiledOnRemoteServer: Boolean = false,
)

data class CompileProgressState(
    val isCompiling: Boolean = false,
    val stageLabel: String = "",
    val progressFraction: Float = 0f,
    val logs: List<CompileLogLine> = emptyList(),
    val result: CompileResult? = null,
)

data class ServerLibraryInfo(
    val name: String,
    val version: String,
    val sentence: String = "",
)

data class ServerHealthInfo(
    val ok: Boolean,
    val arduinoCli: String = "",
    val authEnabled: Boolean = false,
    val message: String = "",
)

object Esp32Compiler {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val esp32Adc2Gpios = setOf(0, 2, 4, 12, 13, 14, 15, 25, 26, 27)
    private val esp32StrappingGpios = setOf(0, 2, 5, 12, 15)

    private fun nowTag(): String {
        return SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date()).dropLast(1)
    }

    private fun makeLog(stage: String, level: CompileLogLevel, msg: String): CompileLogLine {
        return CompileLogLine(timestamp = nowTag(), stage = stage, level = level, message = msg)
    }

    fun validateLocally(program: SketchProgram, sourceCode: String): List<CompileIssue> {
        val issues = mutableListOf<CompileIssue>()
        val allBlocks = CppGenerator.collectAllBlocks(program)
        val types = allBlocks.map { it.type }.toSet()
        val hasWifi = types.any { it.startsWith("esp_wifi") || it.startsWith("esp_ota") || it == "esp_bridge_start" }

        // 1. Check ESP32 output on input-only pins (34, 35, 36, 39)
        allBlocks.forEach { b ->
            val outputPinKeys = when (b.type) {
                "io_digital_write", "io_analog_write", "out_buzzer_pitch", "out_buzzer_freq",
                "out_buzzer_stop", "out_servo_180_set", "out_servo_180_timed", "out_servo_360",
                "out_neopixel_start" -> listOf("pin")
                "out_traffic_start", "out_rgb_start" -> listOf("r", "y", "g", "b")
                "out_7seg_start" -> listOf("clk", "dio")
                "out_dotmatrix_start" -> listOf("din", "cs", "clk")
                else -> emptyList()
            }
            outputPinKeys.forEach { key ->
                b.param(key)?.let { p ->
                    val gpio = Esp32Pins.resolveGpioNumber(p.value)
                    if (Esp32Pins.isInputOnly(gpio)) {
                        issues.add(
                            CompileIssue(
                                severity = CompileIssue.Severity.ERROR,
                                line = findLineForPin(sourceCode, gpio),
                                message = "GPIO $gpio is input-only on ESP32 and cannot drive output ('${b.type}').",
                            )
                        )
                    }
                    if (gpio == 12) {
                        issues.add(
                            CompileIssue(
                                severity = CompileIssue.Severity.WARNING,
                                line = findLineForPin(sourceCode, gpio),
                                message = "GPIO 12 is an ESP32 MTDI strapping pin; pulling it HIGH at boot may halt flash memory.",
                            )
                        )
                    }
                }
            }
        }

        // 2. Check ESP32 ADC2 conflict with Wi-Fi (analogRead on ADC2 fails while Wi-Fi is active)
        if (hasWifi) {
            val analogReadBlocks = listOf(
                "io_analog_read" to "pin",
                "in_potentiometer" to "pin",
                "in_photo_brightness" to "pin",
                "in_soil" to "pin",
                "in_wind_motor" to "pin",
                "in_solar_panel" to "pin",
                "in_microphone" to "pin",
                "in_ir_distance" to "pin",
                "in_dust" to "vout",
            )
            allBlocks.forEach { b ->
                val pinKey = analogReadBlocks.firstOrNull { it.first == b.type }?.second
                if (pinKey != null) {
                    val gpio = Esp32Pins.resolveGpioNumber(b.paramValue(pinKey, "36"))
                    if (gpio in esp32Adc2Gpios) {
                        issues.add(
                            CompileIssue(
                                severity = CompileIssue.Severity.ERROR,
                                line = findLineContaining(sourceCode, "analogRead($gpio)"),
                                message = "GPIO $gpio uses ADC2 which is unavailable while Wi-Fi/OTA is active. Move analog input to ADC1 (32, 33, 34, 35, A0/36, 39).",
                            )
                        )
                    }
                }
            }
        }

        // 3. Check peripheral modules used without matching _start initializer
        fun checkModuleInit(useType: String, startType: String, label: String) {
            allBlocks.filter { it.type == useType }.forEach { b ->
                val name = b.paramValue("name", "module_name")
                val hasStart = allBlocks.any { it.type == startType && it.paramValue("name", "module_name") == name }
                if (!hasStart) {
                    issues.add(
                        CompileIssue(
                            severity = CompileIssue.Severity.WARNING,
                            line = null,
                            message = "$label '$name' is used without its '$label : Start' initializer block.",
                        )
                    )
                }
            }
        }
        checkModuleInit("out_traffic_set", "out_traffic_start", "Traffic LED")
        checkModuleInit("out_rgb_set", "out_rgb_start", "3-Color LED")
        checkModuleInit("out_neopixel_set", "out_neopixel_start", "Neopixel")
        checkModuleInit("out_neopixel_show", "out_neopixel_start", "Neopixel")
        checkModuleInit("out_7seg_display", "out_7seg_start", "7-Segment")
        checkModuleInit("out_dotmatrix_led", "out_dotmatrix_start", "Dot Matrix")
        checkModuleInit("out_dotmatrix_clear", "out_dotmatrix_start", "Dot Matrix")
        checkModuleInit("in_joystick_axis", "in_joystick_start", "Joystick")

        if ((types.contains("out_lcd_print") || types.contains("out_lcd_clear")) && !types.contains("out_lcd_start")) {
            issues.add(
                CompileIssue(
                    severity = CompileIssue.Severity.WARNING,
                    line = findLineContaining(sourceCode, "lcd."),
                    message = "LCD command used without 'LCD : Start' in setup().",
                )
            )
        }

        // 4. Check custom function calls reference existing defined functions
        val definedFuncs = program.customFunctions.map { it.paramValue("name", "function_name") }.toSet()
        allBlocks.filter { it.type == "func_call" }.forEach { call ->
            val target = call.paramValue("name", "function_name")
            if (target !in definedFuncs) {
                issues.add(
                    CompileIssue(
                        severity = CompileIssue.Severity.ERROR,
                        line = findLineContaining(sourceCode, "$target();"),
                        message = "Function '$target()' is called but no 'Function $target Define' block exists.",
                    )
                )
            }
        }

        // 5. Check Serial usage without Serial.begin()
        val hasSerialPrint = allBlocks.any { it.type in listOf("serial_print", "serial_read", "serial_available", "serial_prompt") }
        val hasSerialBegin = allBlocks.any { it.type == "serial_begin" }
        if (hasSerialPrint && !hasSerialBegin) {
            issues.add(
                CompileIssue(
                    severity = CompileIssue.Severity.WARNING,
                    line = findLineContaining(sourceCode, "Serial."),
                    message = "Serial I/O used without 'Serial begin : baudrate'. Add it inside setup().",
                )
            )
        }

        // 6. Check OTA begin without Wi-Fi or OTA handle
        val hasOtaBegin = allBlocks.any { it.type == "esp_ota_begin" }
        val hasOtaHandle = allBlocks.any { it.type == "esp_ota_handle" }
        if (hasOtaBegin && !hasOtaHandle) {
            issues.add(
                CompileIssue(
                    severity = CompileIssue.Severity.WARNING,
                    line = findLineContaining(sourceCode, "ArduinoOTA.begin"),
                    message = "OTA Begin is configured without 'OTA Handle()' inside loop().",
                )
            )
        }
        if ((hasOtaBegin || types.contains("esp_bridge_start")) && !types.contains("esp_wifi_connect")) {
            issues.add(
                CompileIssue(
                    severity = CompileIssue.Severity.WARNING,
                    line = findLineContaining(sourceCode, "ArduinoOTA"),
                    message = "Network service configured without 'WiFi SSID' connection block in setup().",
                )
            )
        }

        // 7. C++ structural brace/paren/quote validation
        var braces = 0
        var parens = 0
        sourceCode.lines().forEachIndexed { idx, line ->
            val clean = line.replace(Regex("\\\\\""), "").replace(Regex("\".*?\""), "")
            clean.forEach { ch ->
                when (ch) {
                    '{' -> braces++
                    '}' -> braces--
                    '(' -> parens++
                    ')' -> parens--
                }
            }
            if (braces < 0 || parens < 0) {
                issues.add(
                    CompileIssue(
                        severity = CompileIssue.Severity.ERROR,
                        line = idx + 1,
                        message = "Unmatched delimiter on line ${idx + 1}.",
                    )
                )
            }
        }
        if (braces != 0 || parens != 0) {
            issues.add(
                CompileIssue(
                    severity = CompileIssue.Severity.ERROR,
                    line = sourceCode.lines().size,
                    message = "Unbalanced C++ braces or parentheses in generated sketch.",
                )
            )
        }

        return issues
    }

    fun compileWithProgress(
        program: SketchProgram,
        sourceCode: String,
        remoteCompilerUrl: String,
        remoteApiKey: String = "",
    ): Flow<CompileProgressState> = flow {
        val logs = mutableListOf<CompileLogLine>()
        val board = program.board()
        val allBlocks = CppGenerator.collectAllBlocks(program)
        val lines = sourceCode.lines()

        suspend fun pushLog(stage: String, level: CompileLogLevel, message: String, progress: Float, stageLabel: String) {
            logs.add(makeLog(stage, level, message))
            emit(
                CompileProgressState(
                    isCompiling = true,
                    stageLabel = stageLabel,
                    progressFraction = progress,
                    logs = logs.toList(),
                )
            )
        }

        // Stage 1: Block AST & Symbol Resolution
        pushLog(
            "AST",
            CompileLogLevel.INFO,
            "Target: ${board.displayName} (FQBN: ${board.fqbn})",
            0.12f,
            "Scanning Block AST & Symbols...",
        )
        delay(60)
        pushLog(
            "AST",
            CompileLogLevel.INFO,
            "Parsed ${allBlocks.size} block(s): setup=${program.setupBlocks.size}, loop=${program.loopBlocks.size}, functions=${program.customFunctions.size}, vars=${program.variables.size}",
            0.22f,
            "Scanning Block AST & Symbols...",
        )

        // Stage 2: ESP32 Hardware & Pin Rule Validation
        delay(60)
        pushLog(
            "GPIO",
            CompileLogLevel.INFO,
            "Validating ESP32 GPIO capabilities, ADC1/ADC2 muxing, and peripheral initializers...",
            0.38f,
            "Checking ESP32 Hardware & Pins...",
        )
        val localIssues = validateLocally(program, sourceCode)
        localIssues.forEach { issue ->
            val lineTag = if (issue.line != null) "Line ${issue.line}: " else ""
            val lvl = if (issue.severity == CompileIssue.Severity.ERROR) CompileLogLevel.ERROR else CompileLogLevel.WARN
            logs.add(makeLog("CHECK", lvl, "$lineTag${issue.message}"))
        }
        emit(
            CompileProgressState(
                isCompiling = true,
                stageLabel = "Checking ESP32 Hardware & Pins...",
                progressFraction = 0.48f,
                logs = logs.toList(),
            )
        )

        // Stage 3: Source Audit & Memory Footprint
        delay(60)
        val requiredLibs = lines
            .filter { it.trim().startsWith("#include <") }
            .map { it.trim().removePrefix("#include <").removeSuffix(">") }
        val libSummary = if (requiredLibs.isEmpty()) "Arduino Core (ESP32)" else requiredLibs.joinToString(", ")
        val hasWifiStack = requiredLibs.any { it in listOf("WiFi.h", "WebServer.h", "ArduinoOTA.h", "ESPmDNS.h") }
        val estFlashKb = 245 + (if (hasWifiStack) 490 else 0) + (requiredLibs.size * 18) + (lines.size / 4)
        val estRamBytes = 14800 + (if (hasWifiStack) 31200 else 0) + (program.variables.sumOf { if (it.isArray) it.arraySize * 4 else 8 }) + (allBlocks.size * 12)

        pushLog(
            "CPP",
            CompileLogLevel.INFO,
            "Generated ${lines.size} lines of C++ (${sourceCode.length} bytes). Libraries: $libSummary",
            0.64f,
            "Auditing C++ & Memory Footprint...",
        )
        pushLog(
            "MEM",
            CompileLogLevel.INFO,
            "Estimated ESP32 static usage: ~$estFlashKb KB program flash, ~$estRamBytes bytes global SRAM",
            0.72f,
            "Auditing C++ & Memory Footprint...",
        )

        val errors = localIssues.filter { it.severity == CompileIssue.Severity.ERROR }
        if (errors.isNotEmpty()) {
            pushLog(
                "BUILD",
                CompileLogLevel.ERROR,
                "Aborted: ${errors.size} error(s) found during pre-compile verification.",
                1f,
                "Compilation Failed",
            )
            val failResult = CompileResult(
                success = false,
                title = "Compile Failed",
                summary = errors.first().message,
                issues = localIssues,
                logs = logs.toList(),
                requiredLibraries = requiredLibs,
                estimatedFlashKb = estFlashKb,
                estimatedRamBytes = estRamBytes,
            )
            emit(
                CompileProgressState(
                    isCompiling = false,
                    stageLabel = "Compilation Failed",
                    progressFraction = 1f,
                    logs = logs.toList(),
                    result = failResult,
                )
            )
            return@flow
        }

        // Stage 4: Remote arduino-cli Binary Compilation (if configured)
        val trimmedUrl = remoteCompilerUrl.trim()
        if (trimmedUrl.isNotEmpty()) {
            val cleanBase = trimmedUrl.trimEnd('/')
            val endpoint = if (cleanBase.endsWith("/compile")) cleanBase else "$cleanBase/compile"
            pushLog(
                "CLI",
                CompileLogLevel.INFO,
                "Connecting to arduino-cli server: POST $endpoint",
                0.82f,
                "Compiling .bin on arduino-cli Server...",
            )
            try {
                val payload = JSONObject().apply {
                    put("fqbn", board.fqbn)
                    put("sketchName", program.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "kodebalok_sketch" })
                    put("code", sourceCode)
                    put("libraries", org.json.JSONArray(requiredLibs))
                    put("autoInstallLibs", true)
                }
                val reqBuilder = Request.Builder()
                    .url(endpoint)
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                val trimmedKey = remoteApiKey.trim()
                if (trimmedKey.isNotEmpty()) {
                    reqBuilder.addHeader("X-API-Key", trimmedKey)
                    reqBuilder.addHeader("Authorization", "Bearer $trimmedKey")
                }
                val request = reqBuilder.build()

                client.newCall(request).execute().use { response ->
                    val bytes = response.body?.bytes() ?: ByteArray(0)
                    val contentType = response.header("Content-Type").orEmpty()
                    if (!response.isSuccessful) {
                        val errMsg = bytes.decodeToString().ifBlank { "HTTP ${response.code}" }
                        errMsg.lines().filter { it.isNotBlank() }.forEach { ln ->
                            logs.add(makeLog("GCC", CompileLogLevel.ERROR, ln))
                        }
                        val failResult = CompileResult(
                            success = false,
                            title = "Compiler Error (${response.code})",
                            summary = errMsg.lines().firstOrNull() ?: "Server returned HTTP ${response.code}",
                            issues = localIssues + CompileIssue(CompileIssue.Severity.ERROR, null, errMsg),
                            logs = logs.toList(),
                            requiredLibraries = requiredLibs,
                            estimatedFlashKb = estFlashKb,
                            estimatedRamBytes = estRamBytes,
                            compiledOnRemoteServer = true,
                        )
                        emit(
                            CompileProgressState(
                                isCompiling = false,
                                stageLabel = "Server Compile Failed",
                                progressFraction = 1f,
                                logs = logs.toList(),
                                result = failResult,
                            )
                        )
                        return@flow
                    }

                    if (contentType.contains("application/octet-stream") && bytes.isNotEmpty()) {
                        val md5 = md5Hex(bytes)
                        logs.add(makeLog("BIN", CompileLogLevel.SUCCESS, "Firmware binary built: ${bytes.size} bytes (${bytes.size / 1024} KB), MD5=$md5"))
                        val okResult = CompileResult(
                            success = true,
                            title = "Compile Successful (.bin Ready)",
                            summary = "ESP32 binary built (${bytes.size / 1024} KB) for ${board.displayName}.",
                            issues = localIssues,
                            logs = logs.toList(),
                            requiredLibraries = requiredLibs,
                            estimatedFlashKb = bytes.size / 1024,
                            estimatedRamBytes = estRamBytes,
                            firmwareBytes = bytes,
                            firmwareMd5 = md5,
                            compiledOnRemoteServer = true,
                        )
                        emit(
                            CompileProgressState(
                                isCompiling = false,
                                stageLabel = "Firmware Ready (.bin)",
                                progressFraction = 1f,
                                logs = logs.toList(),
                                result = okResult,
                            )
                        )
                        return@flow
                    }

                    val jsonStr = bytes.decodeToString()
                    val json = JSONObject(jsonStr)
                    val ok = json.optBoolean("success", true)
                    val serverLog = json.optString("log", json.optString("stdout", "Compiled on arduino-cli backend."))
                    val stderr = json.optString("stderr", "")
                    serverLog.lines().filter { it.isNotBlank() }.forEach { ln ->
                        val lvl = when {
                            ln.contains("error:", ignoreCase = true) -> CompileLogLevel.ERROR
                            ln.contains("warning:", ignoreCase = true) -> CompileLogLevel.WARN
                            else -> CompileLogLevel.INFO
                        }
                        logs.add(makeLog("CLI", lvl, ln))
                    }
                    stderr.lines().filter { it.isNotBlank() }.forEach { ln ->
                        val lvl = if (ln.contains("warning:", ignoreCase = true)) CompileLogLevel.WARN else CompileLogLevel.ERROR
                        logs.add(makeLog("GCC", lvl, ln))
                    }
                    val binB64 = json.optString("firmwareBase64", "")
                    val fwBytes = if (binB64.isNotEmpty()) {
                        android.util.Base64.decode(binB64, android.util.Base64.DEFAULT)
                    } else null
                    val md5 = fwBytes?.let { md5Hex(it) }
                    if (ok && fwBytes != null) {
                        logs.add(makeLog("BIN", CompileLogLevel.SUCCESS, "Firmware ready: ${fwBytes.size} bytes (${fwBytes.size / 1024} KB), MD5=$md5"))
                    }
                    val res = CompileResult(
                        success = ok,
                        title = if (ok && fwBytes != null) "Compile Successful (.bin Ready)" else if (ok) "Compile Successful" else "Compile Failed",
                        summary = serverLog.lines().firstOrNull()?.ifBlank { null }
                            ?: if (ok) "Firmware binary compiled via arduino-cli." else "Compilation failed on server.",
                        issues = localIssues,
                        logs = logs.toList(),
                        requiredLibraries = requiredLibs,
                        estimatedFlashKb = fwBytes?.size?.div(1024) ?: estFlashKb,
                        estimatedRamBytes = estRamBytes,
                        firmwareBytes = fwBytes,
                        firmwareMd5 = md5,
                        compiledOnRemoteServer = true,
                    )
                    emit(
                        CompileProgressState(
                            isCompiling = false,
                            stageLabel = if (ok) "Firmware Ready (.bin)" else "Compilation Failed",
                            progressFraction = 1f,
                            logs = logs.toList(),
                            result = res,
                        )
                    )
                    return@flow
                }
            } catch (e: Exception) {
                logs.add(makeLog("CLI", CompileLogLevel.ERROR, "Connection error: ${e.message ?: "Unreachable"}"))
                val failResult = CompileResult(
                    success = false,
                    title = "Compiler Server Unreachable",
                    summary = "${e.message ?: "Connection failed"}. Check Compiler URL in Settings or leave blank for local C++ verification.",
                    issues = localIssues + CompileIssue(CompileIssue.Severity.ERROR, null, e.message ?: "Connection failed"),
                    logs = logs.toList(),
                    requiredLibraries = requiredLibs,
                    estimatedFlashKb = estFlashKb,
                    estimatedRamBytes = estRamBytes,
                    compiledOnRemoteServer = false,
                )
                emit(
                    CompileProgressState(
                        isCompiling = false,
                        stageLabel = "Server Unreachable",
                        progressFraction = 1f,
                        logs = logs.toList(),
                        result = failResult,
                    )
                )
                return@flow
            }
        }

        // Local verification completed cleanly without remote binary server
        delay(60)
        logs.add(
            makeLog(
                "DONE",
                CompileLogLevel.SUCCESS,
                "Local C++ & ESP32 pin checks passed (${localIssues.count { it.severity == CompileIssue.Severity.WARNING }} warning(s), 0 error(s)).",
            )
        )
        logs.add(
            makeLog(
                "NOTE",
                CompileLogLevel.INFO,
                "To generate a flashable .bin for OTA directly in-app, set an arduino-cli server URL in Board & Compiler Settings, or export the .ino file.",
            )
        )
        val localResult = CompileResult(
            success = true,
            title = "Local Verification Passed",
            summary = "C++ AST & ESP32 pin checks passed (${lines.size} lines, ${board.displayName}). Configure Compiler URL to build .bin.",
            issues = localIssues,
            logs = logs.toList(),
            requiredLibraries = requiredLibs,
            estimatedFlashKb = estFlashKb,
            estimatedRamBytes = estRamBytes,
            compiledOnRemoteServer = false,
        )
        emit(
            CompileProgressState(
                isCompiling = false,
                stageLabel = "Verification Complete (No .bin)",
                progressFraction = 1f,
                logs = logs.toList(),
                result = localResult,
            )
        )
    }.flowOn(Dispatchers.IO)

    private fun normalizeBaseUrl(rawUrl: String): String {
        return rawUrl.trim().trimEnd('/').removeSuffix("/compile").trimEnd('/')
    }

    private fun Request.Builder.withOptionalAuth(apiKey: String): Request.Builder {
        val clean = apiKey.trim()
        if (clean.isNotEmpty()) {
            addHeader("X-API-Key", clean)
            addHeader("Authorization", "Bearer $clean")
        }
        return this
    }

    suspend fun testServerConnection(baseUrl: String, apiKey: String): Result<ServerHealthInfo> = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(baseUrl)
        if (base.isBlank()) return@withContext Result.failure(IllegalArgumentException("Compiler URL is empty"))
        try {
            val healthReq = Request.Builder().url("$base/health").get().build()
            client.newCall(healthReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("HTTP ${resp.code}: $raw"))
                }
                val json = JSONObject(raw)
                val authEnabled = json.optBoolean("authEnabled", false)
                val cli = json.optString("arduinoCli", "ready")

                // Also verify auth on /boards if authEnabled or apiKey provided
                if (authEnabled || apiKey.isNotBlank()) {
                    val authCheckReq = Request.Builder()
                        .url("$base/boards")
                        .withOptionalAuth(apiKey)
                        .get()
                        .build()
                    client.newCall(authCheckReq).execute().use { authResp ->
                        if (authResp.code == 401) {
                            return@withContext Result.failure(Exception("Server reachable, but API Key is invalid or missing (401)."))
                        }
                    }
                }
                Result.success(
                    ServerHealthInfo(
                        ok = json.optString("status") == "ok",
                        arduinoCli = cli,
                        authEnabled = authEnabled,
                        message = "Connected ($cli${if (authEnabled) ", Auth OK" else ""})",
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchInstalledLibraries(baseUrl: String, apiKey: String): Result<List<ServerLibraryInfo>> = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(baseUrl)
        if (base.isBlank()) return@withContext Result.failure(IllegalArgumentException("Compiler URL is empty"))
        try {
            val req = Request.Builder()
                .url("$base/libraries")
                .withOptionalAuth(apiKey)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("HTTP ${resp.code}: $raw"))
                }
                val json = JSONObject(raw)
                val arr = json.optJSONArray("libraries")
                val list = buildList {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val name = obj.optString("name")
                            if (name.isNotBlank()) {
                                add(
                                    ServerLibraryInfo(
                                        name = name,
                                        version = obj.optString("version", ""),
                                        sentence = obj.optString("sentence", ""),
                                    )
                                )
                            }
                        }
                    }
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun installServerLibrary(baseUrl: String, apiKey: String, name: String): Result<String> = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(baseUrl)
        if (base.isBlank()) return@withContext Result.failure(IllegalArgumentException("Compiler URL is empty"))
        try {
            val bodyJson = JSONObject().put("name", name.trim()).toString()
            val req = Request.Builder()
                .url("$base/libraries/install")
                .withOptionalAuth(apiKey)
                .post(bodyJson.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val err = runCatching { JSONObject(raw).optString("error") }.getOrNull().orEmpty()
                    return@withContext Result.failure(Exception(err.ifBlank { "HTTP ${resp.code}" }))
                }
                Result.success("Installed '$name'")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uninstallServerLibrary(baseUrl: String, apiKey: String, name: String): Result<String> = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(baseUrl)
        if (base.isBlank()) return@withContext Result.failure(IllegalArgumentException("Compiler URL is empty"))
        try {
            val bodyJson = JSONObject().put("name", name.trim()).toString()
            val req = Request.Builder()
                .url("$base/libraries/uninstall")
                .withOptionalAuth(apiKey)
                .post(bodyJson.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val err = runCatching { JSONObject(raw).optString("error") }.getOrNull().orEmpty()
                    return@withContext Result.failure(Exception(err.ifBlank { "HTTP ${resp.code}" }))
                }
                Result.success("Removed '$name'")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun md5Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("MD5").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun findLineForPin(code: String, gpio: Int): Int? {
        return code.lines().indexOfFirst {
            it.contains("($gpio,") || it.contains("($gpio)") || it.contains(" $gpio,")
        }.takeIf { it >= 0 }?.plus(1)
    }

    private fun findLineContaining(code: String, token: String): Int? {
        return code.lines().indexOfFirst { it.contains(token) }
            .takeIf { it >= 0 }?.plus(1)
    }
}
