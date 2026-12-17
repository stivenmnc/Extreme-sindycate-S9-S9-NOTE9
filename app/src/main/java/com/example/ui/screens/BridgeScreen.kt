package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.BridgeConfig
import com.example.domain.model.BridgeTransport
import com.example.ui.ExtremeRootUiState
import com.example.ui.components.TechStatusPill
import com.example.ui.components.TelemetryRow
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DarkSlate
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCompatible
import com.example.ui.theme.StatusCompatibleBg
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg

@Composable
fun BridgeScreen(
    state: ExtremeRootUiState,
    onSaveAndConnect: (BridgeConfig) -> Unit
) {
    var transport by remember { mutableStateOf(state.bridgeConfig.transport) }
    var host by remember { mutableStateOf(state.bridgeConfig.host) }
    var portText by remember { mutableStateOf(state.bridgeConfig.port.toString()) }
    var token by remember { mutableStateOf(state.bridgeConfig.authToken) }

    LaunchedEffect(state.bridgeConfig) {
        transport = state.bridgeConfig.transport
        host = state.bridgeConfig.host
        portText = state.bridgeConfig.port.toString()
        token = state.bridgeConfig.authToken
    }

    val status = state.bridgeStatus

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, BorderSlate)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Computer,
                                contentDescription = "ExtremeRoot Bridge PC",
                                tint = ElectricBlue
                            )
                            Text(
                                text = "ExtremeRoot Bridge (Windows)",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        TechStatusPill(
                            label = if (status.isConnected) "Conectado" else "Desconectado",
                            accentColor = if (status.isConnected) StatusCompatible else StatusError,
                            backgroundColor = if (status.isConnected) StatusCompatibleBg else StatusErrorBg
                        )
                    }

                    Text(
                        text = "Conecta esta aplicación con extreme_root_bridge.py en Windows para detectar ADB, Modo Download (04E8:685D), drivers Samsung y gestionar Odin de forma autenticada.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = transport == BridgeTransport.USB_ADB_REVERSE,
                            onClick = { transport = BridgeTransport.USB_ADB_REVERSE },
                            label = { Text("USB (adb reverse)") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Usb,
                                    contentDescription = "Transporte USB",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                                selectedLabelColor = ElectricBlue
                            ),
                            modifier = Modifier.testTag("transport_usb_chip")
                        )
                        FilterChip(
                            selected = transport == BridgeTransport.LOCAL_WIFI,
                            onClick = { transport = BridgeTransport.LOCAL_WIFI },
                            label = { Text("Wi-Fi LAN") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Wifi,
                                    contentDescription = "Transporte Wi-Fi",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                                selectedLabelColor = ElectricBlue
                            ),
                            modifier = Modifier.testTag("transport_wifi_chip")
                        )
                    }

                    if (transport == BridgeTransport.LOCAL_WIFI) {
                        OutlinedTextField(
                            value = host,
                            onValueChange = { host = it },
                            label = { Text("IP local del PC Windows (ej. 192.168.1.50)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bridge_host_input")
                        )
                    } else {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = DarkSlate,
                            border = BorderStroke(1.dp, BorderSlate)
                        ) {
                            Text(
                                text = "Modo USB: ExtremeRoot Bridge ejecuta 'adb reverse tcp:8765 tcp:8765' automáticamente hacia 127.0.0.1.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ElectricBlue,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = portText,
                        onValueChange = { portText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Puerto Bridge (por defecto 8765)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bridge_port_input")
                    )

                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text("Token de autenticación (mostrado en Bridge PC)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bridge_token_input")
                    )

                    Button(
                        onClick = {
                            onSaveAndConnect(
                                BridgeConfig(
                                    transport = transport,
                                    host = host.trim(),
                                    port = portText.toIntOrNull() ?: 8765,
                                    authToken = token.trim()
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("connect_bridge_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricBlue,
                            contentColor = ObsidianBlack
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = "Guardar y conectar Bridge"
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Conectar y sincronizar Bridge PC", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Windows Host Telemetry
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, BorderSlate)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Estado del entorno Windows",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TelemetryRow(
                        label = "Equipo Windows",
                        value = status.windowsHostName.ifBlank { "No conectado" }
                    )
                    TelemetryRow(
                        label = "Versión Bridge",
                        value = status.bridgeVersion
                    )
                    TelemetryRow(
                        label = "ADB en PC",
                        value = if (status.adbAvailable) "Disponible" else "No detectado",
                        valueColor = if (status.adbAvailable) StatusCompatible else StatusError
                    )
                    TelemetryRow(
                        label = "Drivers USB Samsung",
                        value = if (status.samsungDriversInstalled) "Instalados" else "No verificados",
                        valueColor = if (status.samsungDriversInstalled) StatusCompatible else StatusError
                    )
                    TelemetryRow(
                        label = "Modo Download (04E8:685D)",
                        value = if (status.downloadModeDetected) status.downloadModeDevices.joinToString(", ") else "No detectado"
                    )
                    TelemetryRow(
                        label = "Odin compatible",
                        value = if (status.odinDetected) status.odinPath else "No importado en ExtremeRoot/Odin/",
                        monoValue = true
                    )
                    if (!status.lastError.isNullOrBlank()) {
                        Text(
                            text = status.lastError,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusError
                        )
                    }
                }
            }
        }
    }
}
