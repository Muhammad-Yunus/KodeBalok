package com.example.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.UserSettings
import com.example.engine.CompileResult
import com.example.hardware.HardwareState
import com.example.ui.theme.*

@Composable
fun OtaUploadDialog(
    hardwareState: HardwareState,
    settings: UserSettings,
    compileResult: CompileResult?,
    pickedBinaryName: String?,
    pickedBinaryBytes: ByteArray?,
    onScanDevices: () -> Unit,
    onPickBinaryFile: () -> Unit,
    onSaveEndpoint: (String, String, String) -> Unit,
    onStartOta: (host: String, port: Int, useEspOta: Boolean, firmware: ByteArray) -> Unit,
    onDismiss: () -> Unit,
) {
    var hostInput by remember(settings.lastEspIp) { mutableStateOf(settings.lastEspIp) }
    var useEspOta by remember { mutableStateOf(true) }
    var portInput by remember(settings.lastOtaPort, settings.lastEspHttpPort, useEspOta) {
        mutableStateOf(if (useEspOta) settings.lastOtaPort else settings.lastEspHttpPort)
    }

    val activeFirmware = pickedBinaryBytes ?: compileResult?.firmwareBytes
    val activeFirmwareLabel = when {
        pickedBinaryBytes != null -> "${pickedBinaryName ?: "firmware.bin"} (${pickedBinaryBytes.size / 1024} KB)"
        compileResult?.firmwareBytes != null -> "Compiled Sketch Binary (${compileResult.firmwareBytes.size / 1024} KB)"
        else -> "No .bin firmware loaded yet"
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
                .fillMaxWidth(0.76f)
                .fillMaxHeight(0.84f),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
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
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = PureWhite)
                        Text(
                            text = "ESP32 Over-the-Air (OTA) Firmware Upload",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = PureWhite,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = PureWhite)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Target IP & Protocol
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = hostInput,
                            onValueChange = { hostInput = it },
                            label = { Text("ESP32 IP / Hostname") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = portInput,
                            onValueChange = { portInput = it },
                            label = { Text("OTA Port") },
                            singleLine = true,
                            modifier = Modifier.width(110.dp),
                        )
                        OutlinedButton(onClick = onScanDevices) {
                            Text(if (hardwareState.isScanning) "Scanning..." else "Scan mDNS")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = useEspOta,
                            onClick = {
                                useEspOta = true
                                portInput = settings.lastOtaPort
                            },
                            label = { Text("ArduinoOTA (espota :3232)") },
                        )
                        FilterChip(
                            selected = !useEspOta,
                            onClick = {
                                useEspOta = false
                                portInput = settings.lastEspHttpPort
                            },
                            label = { Text("WebOTA HTTP (/update)") },
                        )
                    }

                    // Discovered mDNS targets
                    if (hardwareState.discoveredDevices.isNotEmpty()) {
                        Text("Discovered ESP32 Devices", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        LazyColumn(modifier = Modifier.heightIn(max = 90.dp)) {
                            items(hardwareState.discoveredDevices) { dev ->
                                ListItem(
                                    headlineContent = { Text("${dev.name} (${dev.transport})") },
                                    supportingContent = { Text("${dev.host}:${dev.port}") },
                                    leadingContent = { Icon(Icons.Rounded.Memory, contentDescription = null, tint = BlockoliGreen) },
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            hostInput = dev.host
                                            portInput = dev.port.toString()
                                            useEspOta = dev.transport == "ESPOTA"
                                        },
                                )
                            }
                        }
                    }

                    // Firmware Binary Selector
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SidebarIceBg,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Firmware Binary (.bin)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(activeFirmwareLabel, fontSize = 12.sp, color = TextSecondary)
                            }
                            OutlinedButton(
                                onClick = onPickBinaryFile,
                                modifier = Modifier.testTag("pick_bin_button"),
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Choose .bin")
                            }
                        }
                    }

                    if (hardwareState.otaProgress != null || hardwareState.otaStatus.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(hardwareState.otaStatus, fontSize = 13.sp, color = TextPrimary)
                            hardwareState.otaProgress?.let { p ->
                                LinearProgressIndicator(
                                    progress = { p },
                                    color = BlockoliGreen,
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Button(
                            onClick = {
                                val fw = activeFirmware ?: return@Button
                                val p = portInput.toIntOrNull() ?: if (useEspOta) 3232 else 80
                                onSaveEndpoint(
                                    hostInput,
                                    if (!useEspOta) p.toString() else settings.lastEspHttpPort,
                                    if (useEspOta) p.toString() else settings.lastOtaPort,
                                )
                                onStartOta(hostInput, p, useEspOta, fw)
                            },
                            enabled = activeFirmware != null && hostInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = BlockoliGreen),
                            modifier = Modifier.height(48.dp).testTag("start_ota_upload_button"),
                        ) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Flash OTA Firmware", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
