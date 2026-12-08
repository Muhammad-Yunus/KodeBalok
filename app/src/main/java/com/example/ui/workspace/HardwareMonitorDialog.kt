package com.example.ui.workspace

import android.hardware.usb.UsbDevice
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.UserSettings
import com.example.hardware.ConnectionMode
import com.example.hardware.HardwareState
import com.example.model.Esp32Pins
import com.example.ui.theme.*

@Composable
fun HardwareMonitorDialog(
    hardwareState: HardwareState,
    settings: UserSettings,
    companionBridgeCode: String,
    onScanDevices: () -> Unit,
    onRefreshUsb: () -> Unit,
    onConnectUsb: (UsbDevice) -> Unit,
    onConnectWifi: (String, Int) -> Unit,
    onConnectTcp: (String, Int) -> Unit,
    onDisconnect: () -> Unit,
    onBaudChange: (Int) -> Unit,
    onSendSerial: (String, Boolean) -> Unit,
    onClearSerial: () -> Unit,
    onSetGpio: (String, Int, Int, String, Int) -> Unit,
    onSaveEndpoint: (String, String, String) -> Unit,
    onLoadBridgeBlocks: () -> Unit,
    onDismiss: () -> Unit,
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Serial, 1 = Real-Time GPIO
    var ipInput by remember(settings.lastEspIp) { mutableStateOf(settings.lastEspIp) }
    var httpPortInput by remember(settings.lastEspHttpPort) { mutableStateOf(settings.lastEspHttpPort) }
    var serialInput by remember { mutableStateOf("") }
    var appendNewline by remember { mutableStateOf(true) }
    var autoScroll by remember { mutableStateOf(true) }
    var showBaudMenu by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(hardwareState.serialLines.size, autoScroll) {
        if (autoScroll && hardwareState.serialLines.isNotEmpty()) {
            listState.animateScrollToItem(hardwareState.serialLines.lastIndex)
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
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.88f),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BlockoliTealHeader)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, tint = PureWhite)
                        Text(
                            text = "ESP32 Serial Monitor & Real-Time GPIO",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = PureWhite,
                        )
                        val statusColor = if (hardwareState.connectionMode == ConnectionMode.DISCONNECTED) {
                            Color(0xFFFCA5A5)
                        } else Color(0xFF86EFAC)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.22f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(statusColor))
                            Text(
                                text = hardwareState.connectedTargetLabel.ifBlank { "Disconnected" },
                                fontSize = 12.sp,
                                color = PureWhite,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Serial Monitor", "Real-Time GPIO").forEachIndexed { idx, label ->
                            val selected = activeTab == idx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(if (selected) PureWhite else PureWhite.copy(alpha = 0.18f))
                                    .clickable { activeTab = idx }
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) BlockoliTealHeader else PureWhite,
                                )
                            }
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = PureWhite)
                        }
                    }
                }

                // Connection Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SidebarIceBg)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = ipInput,
                        onValueChange = { ipInput = it },
                        label = { Text("ESP32 IP", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.width(150.dp),
                    )
                    OutlinedTextField(
                        value = httpPortInput,
                        onValueChange = { httpPortInput = it },
                        label = { Text("Port", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.width(80.dp),
                    )
                    Button(
                        onClick = {
                            onSaveEndpoint(ipInput, httpPortInput, settings.lastOtaPort)
                            onConnectWifi(ipInput, httpPortInput.toIntOrNull() ?: 80)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BlockoliGreen),
                    ) {
                        Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Wi-Fi", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            onSaveEndpoint(ipInput, httpPortInput, settings.lastOtaPort)
                            onConnectTcp(ipInput, httpPortInput.toIntOrNull() ?: 23)
                        },
                    ) {
                        Text("TCP", fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = onScanDevices) {
                        Text(if (hardwareState.isScanning) "Scanning..." else "mDNS", fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = onRefreshUsb) {
                        Icon(Icons.Rounded.Usb, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("USB (${hardwareState.usbDevices.size})", fontSize = 12.sp)
                    }
                    if (hardwareState.connectionMode != ConnectionMode.DISCONNECTED) {
                        TextButton(onClick = onDisconnect) {
                            Text("Disconnect", color = CatFunctionRed, fontSize = 12.sp)
                        }
                    }
                }

                // Discovered USB or mDNS chips
                if (hardwareState.usbDevices.isNotEmpty() || hardwareState.discoveredDevices.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        hardwareState.usbDevices.forEach { dev ->
                            AssistChip(
                                onClick = { onConnectUsb(dev) },
                                label = { Text("USB: ${dev.productName ?: dev.deviceName}", fontSize = 11.sp) },
                                leadingIcon = { Icon(Icons.Rounded.Usb, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            )
                        }
                        hardwareState.discoveredDevices.forEach { dev ->
                            AssistChip(
                                onClick = {
                                    ipInput = dev.host
                                    httpPortInput = dev.port.toString()
                                    onConnectWifi(dev.host, dev.port)
                                },
                                label = { Text("${dev.name} (${dev.host}:${dev.port})", fontSize = 11.sp) },
                                leadingIcon = { Icon(Icons.Rounded.Router, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            )
                        }
                    }
                }

                // Body
                if (activeTab == 0) {
                    // Serial Monitor Console
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box {
                                    OutlinedButton(onClick = { showBaudMenu = true }) {
                                        Text("${hardwareState.baudRate} bps ▾", fontSize = 12.sp)
                                    }
                                    DropdownMenu(expanded = showBaudMenu, onDismissRequest = { showBaudMenu = false }) {
                                        listOf(9600, 57600, 115200, 230400, 460800, 921600).forEach { b ->
                                            DropdownMenuItem(
                                                text = { Text("$b bps") },
                                                onClick = {
                                                    showBaudMenu = false
                                                    onBaudChange(b)
                                                },
                                            )
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = appendNewline, onCheckedChange = { appendNewline = it })
                                    Text("\\n", fontSize = 12.sp)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = autoScroll, onCheckedChange = { autoScroll = it })
                                    Text("Auto-scroll", fontSize = 12.sp)
                                }
                            }

                            TextButton(onClick = onClearSerial) {
                                Text("Clear", color = TextSecondary, fontSize = 12.sp)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF161B22))
                                .padding(12.dp),
                        ) {
                            if (hardwareState.serialLines.isEmpty()) {
                                Text(
                                    text = "Connect an ESP32 via USB-OTG or Wi-Fi Bridge to view live serial output.",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 13.sp,
                                    color = Color(0xFF8B949E),
                                )
                            } else {
                                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                                    items(hardwareState.serialLines) { line ->
                                        val color = when {
                                            line.isSystem -> Color(0xFFFBBF24)
                                            line.isOutgoing -> Color(0xFF4ADE80)
                                            else -> Color(0xFFE6EDF3)
                                        }
                                        Text(
                                            text = "[${line.timestamp}] ${if (line.isOutgoing) "> " else ""}${line.text}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 12.sp,
                                            color = color,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = serialInput,
                                onValueChange = { serialInput = it },
                                placeholder = { Text("Send serial command to ESP32...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("serial_tx_input"),
                            )
                            Button(
                                onClick = {
                                    if (serialInput.isNotBlank()) {
                                        onSendSerial(serialInput, appendNewline)
                                        serialInput = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BlockoliGreen),
                                modifier = Modifier.height(52.dp).testTag("serial_send_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                            }
                        }
                    }
                } else {
                    // Real-Time GPIO Matrix
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Live ESP32 GPIO & Analog Pin Control",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = TextPrimary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    clipboard.setText(AnnotatedString(companionBridgeCode))
                                }) {
                                    Text("Copy Bridge .ino", fontSize = 12.sp)
                                }
                                Button(
                                    onClick = {
                                        onLoadBridgeBlocks()
                                        onDismiss()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = BlockoliTealHeader),
                                ) {
                                    Text("Load Bridge Blocks", fontSize = 12.sp)
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 210.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(Esp32Pins.allPins) { pin ->
                                val live = hardwareState.gpioStates[pin.gpio]
                                val value = live?.value ?: 0
                                val isHigh = value > 0
                                val portNum = httpPortInput.toIntOrNull() ?: 80

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SidebarIceBg,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, BorderLight, RoundedCornerShape(12.dp)),
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column {
                                                Text(
                                                    text = "GPIO ${pin.label}",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = TextPrimary,
                                                )
                                                Text(
                                                    text = pin.note.ifBlank {
                                                        if (pin.supportsAdc) "Digital / ADC" else "Digital IO"
                                                    },
                                                    fontSize = 11.sp,
                                                    color = TextSecondary,
                                                )
                                            }
                                            if (pin.supportsOutput) {
                                                Switch(
                                                    checked = isHigh,
                                                    onCheckedChange = { checked ->
                                                        onSetGpio(
                                                            ipInput,
                                                            portNum,
                                                            pin.gpio,
                                                            "OUT",
                                                            if (checked) 1 else 0,
                                                        )
                                                    },
                                                )
                                            } else {
                                                Text(
                                                    text = "VAL: $value",
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = BlockoliTealHeader,
                                                )
                                            }
                                        }
                                        if (pin.supportsOutput && pin.supportsPwm) {
                                            var pwm by remember(value) { mutableFloatStateOf(if (value > 1) value.toFloat() else if (isHigh) 255f else 0f) }
                                            Slider(
                                                value = pwm,
                                                onValueChange = { pwm = it },
                                                onValueChangeFinished = {
                                                    onSetGpio(ipInput, portNum, pin.gpio, "PWM", pwm.toInt())
                                                },
                                                valueRange = 0f..255f,
                                                modifier = Modifier.height(24.dp),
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
