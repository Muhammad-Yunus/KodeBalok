package com.example.hardware

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okio.BufferedSink
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class DiscoveredEspDevice(
    val name: String,
    val host: String,
    val port: Int,
    val transport: String, // "ESPOTA", "HTTP", "USB"
)

data class SerialLine(
    val timestamp: String,
    val text: String,
    val isOutgoing: Boolean = false,
    val isSystem: Boolean = false,
)

data class LiveGpioPinState(
    val gpio: Int,
    val mode: String = "INPUT", // INPUT, OUTPUT, PWM
    val value: Int = 0, // 0/1 or 0..255 or 0..4095 ADC
)

enum class ConnectionMode {
    DISCONNECTED,
    WIFI_HTTP_WS,
    WIFI_TCP,
    USB_SERIAL,
}

data class HardwareState(
    val connectionMode: ConnectionMode = ConnectionMode.DISCONNECTED,
    val connectedTargetLabel: String = "",
    val baudRate: Int = 115200,
    val isScanning: Boolean = false,
    val discoveredDevices: List<DiscoveredEspDevice> = emptyList(),
    val usbDevices: List<UsbDevice> = emptyList(),
    val serialLines: List<SerialLine> = emptyList(),
    val gpioStates: Map<Int, LiveGpioPinState> = emptyMap(),
    val otaProgress: Float? = null,
    val otaStatus: String = "",
    val lastError: String? = null,
)

class Esp32DeviceManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow(HardwareState())
    val state: StateFlow<HardwareState> = _state.asStateFlow()

    private var webSocket: WebSocket? = null
    private var tcpSocket: Socket? = null
    private var tcpOut: OutputStream? = null
    private var tcpReadJob: Job? = null
    private var gpioPollJob: Job? = null

    private var usbConnection: UsbDeviceConnection? = null
    private var usbInterface: UsbInterface? = null
    private var usbInEndpoint: UsbEndpoint? = null
    private var usbOutEndpoint: UsbEndpoint? = null
    private var usbReadJob: Job? = null

    private val discoveryListeners = mutableListOf<NsdManager.DiscoveryListener>()
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    companion object {
        private const val ACTION_USB_PERMISSION = "com.aistudio.blockoli.USB_PERMISSION"
        private val SUPPORTED_ESP_USB_VIDS = setOf(
            0x10C4, // Silicon Labs CP210x
            0x1A86, // WCH CH340 / CH9102
            0x0403, // FTDI
            0x303A, // Espressif Native USB JTAG/Serial
        )
    }

    private val usbPermissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (intent.action == ACTION_USB_PERMISSION) {
                val device: UsbDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                }
                val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                if (granted && device != null) {
                    openUsbSerial(device, _state.value.baudRate)
                } else {
                    appendSystemLog("USB permission denied for ${device?.deviceName ?: "device"}.")
                }
            }
        }
    }

    init {
        val filter = IntentFilter(ACTION_USB_PERMISSION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(usbPermissionReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(usbPermissionReceiver, filter)
        }
        refreshUsbDevices()
    }

    fun refreshUsbDevices() {
        val list = usbManager?.deviceList?.values?.toList().orEmpty()
        _state.update { it.copy(usbDevices = list) }
    }

    fun startMdnsScan() {
        stopMdnsScan()
        refreshUsbDevices()
        val manager = nsdManager ?: return
        _state.update { it.copy(isScanning = true, discoveredDevices = emptyList(), lastError = null) }

        listOf("_arduino._tcp.", "_http._tcp.").forEach { serviceType ->
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {}
                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    @Suppress("DEPRECATION")
                    manager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(si: NsdServiceInfo, errorCode: Int) {}
                        override fun onServiceResolved(resolved: NsdServiceInfo) {
                            @Suppress("DEPRECATION")
                            val hostIp = resolved.host?.hostAddress ?: return
                            val transport = if (serviceType.contains("arduino")) "ESPOTA" else "HTTP"
                            val item = DiscoveredEspDevice(
                                name = resolved.serviceName,
                                host = hostIp,
                                port = resolved.port,
                                transport = transport,
                            )
                            _state.update { st ->
                                val updated = (st.discoveredDevices + item)
                                    .distinctBy { "${it.host}:${it.port}" }
                                st.copy(discoveredDevices = updated)
                            }
                        }
                    })
                }
                override fun onServiceLost(serviceInfo: NsdServiceInfo) {}
                override fun onDiscoveryStopped(serviceType: String) {}
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    _state.update { it.copy(isScanning = false) }
                }
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            }
            runCatching {
                manager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
                discoveryListeners.add(listener)
            }
        }
        scope.launch {
            delay(8000)
            stopMdnsScan()
        }
    }

    fun stopMdnsScan() {
        val manager = nsdManager ?: return
        discoveryListeners.forEach { listener ->
            runCatching { manager.stopServiceDiscovery(listener) }
        }
        discoveryListeners.clear()
        _state.update { it.copy(isScanning = false) }
    }

    fun setBaudRate(baud: Int) {
        _state.update { it.copy(baudRate = baud) }
        if (_state.value.connectionMode == ConnectionMode.USB_SERIAL) {
            usbConnection?.let { conn ->
                configureUsbBaud(conn, baud)
                appendSystemLog("USB baud rate updated to $baud bps.")
            }
        }
    }

    fun connectUsbDevice(device: UsbDevice) {
        val manager = usbManager ?: run {
            appendSystemLog("USB Host API unavailable on this device.")
            return
        }
        if (!manager.hasPermission(device)) {
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_MUTABLE
            } else {
                0
            }
            val pi = PendingIntent.getBroadcast(context, 0, Intent(ACTION_USB_PERMISSION), flags)
            manager.requestPermission(device, pi)
            appendSystemLog("Requesting USB permission for ${device.productName ?: device.deviceName}...")
        } else {
            openUsbSerial(device, _state.value.baudRate)
        }
    }

    private fun openUsbSerial(device: UsbDevice, baud: Int) {
        disconnect()
        val manager = usbManager ?: return
        val conn = manager.openDevice(device) ?: run {
            _state.update { it.copy(lastError = "Unable to open USB device.") }
            appendSystemLog("Failed to open USB device.")
            return
        }
        var targetIface: UsbInterface? = null
        var inEp: UsbEndpoint? = null
        var outEp: UsbEndpoint? = null

        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            var foundIn: UsbEndpoint? = null
            var foundOut: UsbEndpoint? = null
            for (e in 0 until iface.endpointCount) {
                val ep = iface.getEndpoint(e)
                if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                    if (ep.direction == UsbConstants.USB_DIR_IN) foundIn = ep
                    else if (ep.direction == UsbConstants.USB_DIR_OUT) foundOut = ep
                }
            }
            if (foundIn != null && foundOut != null) {
                targetIface = iface
                inEp = foundIn
                outEp = foundOut
                break
            }
        }

        if (targetIface == null || inEp == null || outEp == null || !conn.claimInterface(targetIface, true)) {
            conn.close()
            _state.update { it.copy(lastError = "No bulk serial endpoints found on USB device.") }
            appendSystemLog("USB serial interface claim failed.")
            return
        }

        usbConnection = conn
        usbInterface = targetIface
        usbInEndpoint = inEp
        usbOutEndpoint = outEp
        configureUsbBaud(conn, baud)

        val label = "${device.productName ?: "ESP32 USB"} (${device.vendorId.toString(16)})"
        _state.update {
            it.copy(
                connectionMode = ConnectionMode.USB_SERIAL,
                connectedTargetLabel = label,
                lastError = null,
            )
        }
        appendSystemLog("Connected via USB-OTG Serial to $label @ $baud bps")

        usbReadJob = scope.launch {
            val buffer = ByteArray(1024)
            val lineAccum = StringBuilder()
            while (isActive && usbConnection != null) {
                val n = conn.bulkTransfer(inEp, buffer, buffer.size, 250)
                if (n > 0) {
                    val chunk = buffer.copyOf(n).decodeToString()
                    chunk.forEach { ch ->
                        if (ch == '\n') {
                            val line = lineAccum.toString().trimEnd('\r')
                            lineAccum.clear()
                            if (line.isNotEmpty()) handleIncomingSerialLine(line)
                        } else {
                            lineAccum.append(ch)
                        }
                    }
                }
            }
        }
    }

    private fun configureUsbBaud(conn: UsbDeviceConnection, baud: Int) {
        // CDC-ACM SET_LINE_CODING (0x20) + SET_CONTROL_LINE_STATE (0x22)
        val lineCoding = byteArrayOf(
            (baud and 0xFF).toByte(),
            ((baud shr 8) and 0xFF).toByte(),
            ((baud shr 16) and 0xFF).toByte(),
            ((baud shr 24) and 0xFF).toByte(),
            0, 0, 8,
        )
        conn.controlTransfer(0x21, 0x20, 0, 0, lineCoding, lineCoding.size, 500)
        conn.controlTransfer(0x21, 0x22, 0x03, 0, null, 0, 500)
        // CP210x IFC_ENABLE & SET_BAUDRATE
        conn.controlTransfer(0x41, 0x00, 0x0001, 0, null, 0, 500)
        val baudBytes = byteArrayOf(
            (baud and 0xFF).toByte(),
            ((baud shr 8) and 0xFF).toByte(),
            ((baud shr 16) and 0xFF).toByte(),
            ((baud shr 24) and 0xFF).toByte(),
        )
        conn.controlTransfer(0x41, 0x1E, 0, 0, baudBytes, 4, 500)
    }

    fun connectWifiBridge(host: String, httpPort: Int = 80, wsPath: String = "/ws") {
        disconnect()
        val cleanHost = host.trim()
        if (cleanHost.isBlank()) {
            _state.update { it.copy(lastError = "Enter an ESP32 IP address or hostname.") }
            return
        }
        appendSystemLog("Connecting to ESP32 Wi-Fi bridge at $cleanHost:$httpPort...")

        // Try HTTP /ping + WebSocket /ws
        scope.launch {
            val req = Request.Builder().url("http://$cleanHost:$httpPort/ping").get().build()
            runCatching {
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        appendSystemLog("HTTP Bridge responded: ${resp.body?.string().orEmpty()}")
                    }
                }
            }.onFailure { err ->
                appendSystemLog("HTTP /ping note: ${err.message}. Attempting WebSocket serial...")
            }

            val wsReq = Request.Builder().url("ws://$cleanHost:$httpPort$wsPath").build()
            webSocket = httpClient.newWebSocket(wsReq, object : WebSocketListener() {
                override fun onOpen(ws: WebSocket, response: Response) {
                    _state.update {
                        it.copy(
                            connectionMode = ConnectionMode.WIFI_HTTP_WS,
                            connectedTargetLabel = "$cleanHost:$httpPort",
                            lastError = null,
                        )
                    }
                    appendSystemLog("WebSocket Serial connected ($cleanHost:$httpPort$wsPath)")
                }

                override fun onMessage(ws: WebSocket, text: String) {
                    text.lines().filter { it.isNotBlank() }.forEach { handleIncomingSerialLine(it) }
                }

                override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                    _state.update {
                        it.copy(
                            connectionMode = ConnectionMode.WIFI_HTTP_WS,
                            connectedTargetLabel = "$cleanHost:$httpPort (HTTP)",
                            lastError = null,
                        )
                    }
                    appendSystemLog("WebSocket unavailable (${t.message}); HTTP GPIO control remains active.")
                }

                override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                    appendSystemLog("WebSocket closed ($reason)")
                }
            })

            startGpioPolling(cleanHost, httpPort)
        }
    }

    fun connectTcpSerial(host: String, port: Int = 23) {
        disconnect()
        val cleanHost = host.trim()
        tcpReadJob = scope.launch {
            try {
                val sock = Socket(cleanHost, port)
                tcpSocket = sock
                tcpOut = sock.getOutputStream()
                _state.update {
                    it.copy(
                        connectionMode = ConnectionMode.WIFI_TCP,
                        connectedTargetLabel = "$cleanHost:$port (TCP)",
                        lastError = null,
                    )
                }
                appendSystemLog("Connected TCP Serial to $cleanHost:$port")
                val reader = sock.getInputStream().bufferedReader()
                while (isActive && !sock.isClosed) {
                    val line = reader.readLine() ?: break
                    handleIncomingSerialLine(line)
                }
            } catch (e: Exception) {
                _state.update { it.copy(lastError = e.message) }
                appendSystemLog("TCP Serial failed: ${e.message}")
            }
        }
    }

    private fun startGpioPolling(host: String, port: Int) {
        gpioPollJob?.cancel()
        gpioPollJob = scope.launch {
            while (isActive) {
                runCatching {
                    val req = Request.Builder().url("http://$host:$port/gpio/state").get().build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body?.string().orEmpty()
                            parseGpioStateJson(body)
                        }
                    }
                }
                delay(750)
            }
        }
    }

    private fun parseGpioStateJson(raw: String) {
        runCatching {
            val json = JSONObject(raw)
            val pinsObj = if (json.has("pins")) json.getJSONObject("pins") else json
            val map = _state.value.gpioStates.toMutableMap()
            pinsObj.keys().forEach { key ->
                val gpio = key.toIntOrNull() ?: return@forEach
                val v = pinsObj.optJSONObject(key)
                if (v != null) {
                    map[gpio] = LiveGpioPinState(
                        gpio = gpio,
                        mode = v.optString("mode", "INPUT"),
                        value = v.optInt("val", 0),
                    )
                } else {
                    map[gpio] = LiveGpioPinState(
                        gpio = gpio,
                        mode = map[gpio]?.mode ?: "INPUT",
                        value = pinsObj.optInt(key, 0),
                    )
                }
            }
            _state.update { it.copy(gpioStates = map) }
        }
    }

    private fun handleIncomingSerialLine(line: String) {
        if (line.startsWith("{") && line.contains("\"pins\"")) {
            parseGpioStateJson(line)
        }
        _state.update { st ->
            val updated = (st.serialLines + SerialLine(timeFormat.format(Date()), line)).takeLast(400)
            st.copy(serialLines = updated)
        }
    }

    fun sendSerialCommand(text: String, appendNewline: Boolean = true) {
        val payload = if (appendNewline) "$text\n" else text
        val bytes = payload.toByteArray()
        scope.launch {
            when (_state.value.connectionMode) {
                ConnectionMode.USB_SERIAL -> {
                    val conn = usbConnection
                    val out = usbOutEndpoint
                    if (conn != null && out != null) {
                        conn.bulkTransfer(out, bytes, bytes.size, 500)
                    }
                }
                ConnectionMode.WIFI_TCP -> {
                    runCatching {
                        tcpOut?.write(bytes)
                        tcpOut?.flush()
                    }
                }
                ConnectionMode.WIFI_HTTP_WS -> {
                    webSocket?.send(payload)
                }
                ConnectionMode.DISCONNECTED -> {
                    appendSystemLog("Not connected. Connect via USB-OTG or Wi-Fi first.")
                    return@launch
                }
            }
            _state.update { st ->
                val updated = (st.serialLines + SerialLine(timeFormat.format(Date()), text, isOutgoing = true)).takeLast(400)
                st.copy(serialLines = updated)
            }
        }
    }

    fun setRealTimeGpio(host: String, httpPort: Int, gpio: Int, mode: String, value: Int) {
        scope.launch {
            _state.update { st ->
                val next = st.gpioStates.toMutableMap()
                next[gpio] = LiveGpioPinState(gpio, mode, value)
                st.copy(gpioStates = next)
            }
            when (_state.value.connectionMode) {
                ConnectionMode.USB_SERIAL -> {
                    val cmd = "{\"cmd\":\"gpio\",\"pin\":$gpio,\"mode\":\"$mode\",\"val\":$value}\n"
                    val b = cmd.toByteArray()
                    usbOutEndpoint?.let { out -> usbConnection?.bulkTransfer(out, b, b.size, 500) }
                }
                ConnectionMode.WIFI_HTTP_WS, ConnectionMode.DISCONNECTED -> {
                    val cleanHost = host.trim()
                    if (cleanHost.isNotEmpty()) {
                        val url = "http://$cleanHost:$httpPort/gpio/set?pin=$gpio&mode=$mode&val=$value"
                        val req = Request.Builder().url(url).post("".toRequestBody()).build()
                        runCatching {
                            httpClient.newCall(req).execute().use { resp ->
                                if (!resp.isSuccessful) {
                                    appendSystemLog("GPIO $gpio HTTP ${resp.code}")
                                }
                            }
                        }.onFailure { err ->
                            appendSystemLog("GPIO $gpio request failed: ${err.message}")
                        }
                    }
                }
                ConnectionMode.WIFI_TCP -> {
                    val cmd = "GPIO:$gpio:$mode:$value\n".toByteArray()
                    runCatching {
                        tcpOut?.write(cmd)
                        tcpOut?.flush()
                    }
                }
            }
        }
    }

    suspend fun uploadOtaHttp(host: String, port: Int, firmware: ByteArray): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            _state.update { it.copy(otaProgress = 0f, otaStatus = "Uploading HTTP OTA to $host:$port/update...") }
            val progressBody = object : RequestBody() {
                override fun contentType() = "application/octet-stream".toMediaType()
                override fun contentLength() = firmware.size.toLong()
                override fun writeTo(sink: BufferedSink) {
                    var offset = 0
                    val chunk = 4096
                    while (offset < firmware.size) {
                        val len = minOf(chunk, firmware.size - offset)
                        sink.write(firmware, offset, len)
                        offset += len
                        _state.update { it.copy(otaProgress = offset.toFloat() / firmware.size.coerceAtLeast(1)) }
                    }
                }
            }
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("firmware", "firmware.bin", progressBody)
                .build()

            val request = Request.Builder()
                .url("http://${host.trim()}:$port/update")
                .post(multipart)
                .build()

            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code}: ${resp.body?.string().orEmpty()}")
                }
                _state.update { it.copy(otaProgress = 1f, otaStatus = "OTA Complete! ESP32 rebooting...") }
                "OTA Upload Successful (${firmware.size / 1024} KB)"
            }
        }.onFailure { err ->
            _state.update { it.copy(otaProgress = null, otaStatus = "OTA Failed: ${err.message}") }
        }
    }

    suspend fun uploadEspOta(host: String, otaPort: Int, firmware: ByteArray): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            _state.update { it.copy(otaProgress = 0f, otaStatus = "Starting espota handshake with $host:$otaPort...") }
            val md5 = MessageDigest.getInstance("MD5").digest(firmware)
                .joinToString("") { "%02x".format(it) }

            ServerSocket(0).use { serverSocket ->
                serverSocket.soTimeout = 15000
                val localTcpPort = serverSocket.localPort
                val invite = "0 $localTcpPort ${firmware.size} $md5\n".toByteArray()

                DatagramSocket().use { udp ->
                    udp.soTimeout = 8000
                    val addr = InetAddress.getByName(host.trim())
                    udp.send(DatagramPacket(invite, invite.size, addr, otaPort))
                    val replyBuf = ByteArray(128)
                    val replyPacket = DatagramPacket(replyBuf, replyBuf.size)
                    udp.receive(replyPacket)
                    val reply = replyBuf.copyOf(replyPacket.length).decodeToString().trim()
                    if (!reply.startsWith("OK")) {
                        error("ESPOTA handshake rejected: $reply")
                    }
                }

                _state.update { it.copy(otaStatus = "Handshake accepted. Streaming ${firmware.size / 1024} KB...") }
                serverSocket.accept().use { client ->
                    client.soTimeout = 15000
                    val out = client.getOutputStream()
                    val inp = BufferedInputStream(client.getInputStream())
                    var offset = 0
                    val chunkSize = 1024
                    while (offset < firmware.size) {
                        val len = minOf(chunkSize, firmware.size - offset)
                        out.write(firmware, offset, len)
                        offset += len
                        _state.update { it.copy(otaProgress = offset.toFloat() / firmware.size.coerceAtLeast(1)) }
                    }
                    out.flush()
                    val ack = ByteArray(64)
                    val n = inp.read(ack)
                    val ackText = if (n > 0) ack.copyOf(n).decodeToString().trim() else ""
                    if (!ackText.contains("OK")) {
                        error("ESP32 OTA final ack missing: $ackText")
                    }
                }
            }
            _state.update { it.copy(otaProgress = 1f, otaStatus = "ESPOTA Complete! ESP32 rebooting...") }
            "ESPOTA Flash Successful (${firmware.size / 1024} KB)"
        }.onFailure { err ->
            _state.update { it.copy(otaProgress = null, otaStatus = "ESPOTA Failed: ${err.message}") }
        }
    }

    fun clearSerialLog() {
        _state.update { it.copy(serialLines = emptyList()) }
    }

    fun resetOtaBanner() {
        _state.update { it.copy(otaProgress = null, otaStatus = "") }
    }

    fun disconnect() {
        gpioPollJob?.cancel()
        gpioPollJob = null
        tcpReadJob?.cancel()
        tcpReadJob = null
        usbReadJob?.cancel()
        usbReadJob = null
        runCatching { webSocket?.close(1000, "Disconnect") }
        webSocket = null
        runCatching { tcpSocket?.close() }
        tcpSocket = null
        tcpOut = null
        runCatching {
            usbInterface?.let { usbConnection?.releaseInterface(it) }
            usbConnection?.close()
        }
        usbConnection = null
        usbInterface = null
        usbInEndpoint = null
        usbOutEndpoint = null
        _state.update {
            it.copy(connectionMode = ConnectionMode.DISCONNECTED, connectedTargetLabel = "")
        }
    }

    private fun appendSystemLog(msg: String) {
        _state.update { st ->
            val updated = (st.serialLines + SerialLine(timeFormat.format(Date()), msg, isSystem = true)).takeLast(400)
            st.copy(serialLines = updated)
        }
    }

    fun release() {
        stopMdnsScan()
        disconnect()
        runCatching { context.unregisterReceiver(usbPermissionReceiver) }
        scope.cancel()
    }

    private fun String.toRequestBody() = RequestBody.create("text/plain".toMediaType(), this)

    fun companionBridgeSketch(ssid: String = "YOUR_WIFI_SSID", pass: String = "YOUR_WIFI_PASSWORD"): String = """
#include <WiFi.h>
#include <ESPmDNS.h>
#include <ArduinoOTA.h>
#include <WebServer.h>
#include <Update.h>

const char* ssid = "$ssid";
const char* password = "$pass";

WebServer server(80);
int trackedPins[] = {2, 4, 5, 12, 13, 14, 15, 18, 19, 21, 22, 23, 25, 26, 27, 32, 33, 34, 35, 36, 39};

void setup() {
  Serial.begin(115200);
  WiFi.mode(WIFI_STA);
  WiFi.begin(ssid, password);
  while (WiFi.status() != WL_CONNECTED) { delay(250); }
  Serial.print("KodeBalok ESP32 IP: ");
  Serial.println(WiFi.localIP());

  ArduinoOTA.setHostname("esp32-blockoli");
  ArduinoOTA.begin();

  server.on("/ping", HTTP_GET, []() {
    server.send(200, "application/json", "{\"board\":\"ESP32\",\"status\":\"ready\"}");
  });

  server.on("/gpio/state", HTTP_GET, []() {
    String json = "{\"pins\":{";
    for (int i = 0; i < 21; i++) {
      int p = trackedPins[i];
      int val = (p >= 34) ? analogRead(p) : digitalRead(p);
      json += "\"" + String(p) + "\":{\"mode\":\"IO\",\"val\":" + String(val) + "}";
      if (i < 20) json += ",";
    }
    json += "}}";
    server.send(200, "application/json", json);
  });

  server.on("/gpio/set", HTTP_POST, []() {
    int p = server.arg("pin").toInt();
    int v = server.arg("val").toInt();
    String m = server.arg("mode");
    if (m == "PWM") {
      analogWrite(p, v);
    } else {
      pinMode(p, OUTPUT);
      digitalWrite(p, v > 0 ? HIGH : LOW);
    }
    server.send(200, "application/json", "{\"ok\":true}");
  });

  server.on("/update", HTTP_POST, []() {
    server.send(200, "text/plain", (Update.hasError()) ? "FAIL" : "OK");
    delay(300);
    ESP.restart();
  }, []() {
    HTTPUpload& upload = server.upload();
    if (upload.status == UPLOAD_FILE_START) {
      Update.begin(UPDATE_SIZE_UNKNOWN);
    } else if (upload.status == UPLOAD_FILE_WRITE) {
      Update.write(upload.buf, upload.currentSize);
    } else if (upload.status == UPLOAD_FILE_END) {
      Update.end(true);
    }
  });

  server.begin();
}

void loop() {
  ArduinoOTA.handle();
  server.handleClient();
}
    """.trimIndent()
}
