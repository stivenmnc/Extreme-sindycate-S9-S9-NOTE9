package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.CompatibilityClassification
import com.example.ui.ExtremeRootUiState
import com.example.ui.components.CompatibilityBadge
import com.example.ui.components.RootVerificationCard
import com.example.ui.components.SyndicateTechnicalGuidanceCard
import com.example.ui.components.TechStatusPill
import com.example.ui.components.TelemetryRow
import com.example.ui.components.formatBytes
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DarkSlate
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCompatible
import com.example.ui.theme.StatusCompatibleBg
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg

@Composable
fun DashboardScreen(
    state: ExtremeRootUiState,
    onConnectSamsung: () -> Unit,
    onOpenBridgePc: () -> Unit,
    onOpenDownloadCenter: () -> Unit,
    onOpenAdvancedDiagnostics: () -> Unit,
    onDetectDevice: () -> Unit,
    onImportSyndicate: () -> Unit,
    onVerifyFiles: () -> Unit,
    onPrepareRoot: () -> Unit,
    onStartProcedure: () -> Unit,
    onViewLogs: () -> Unit,
    onVerifyRoot: () -> Unit
) {
    val diag = state.diagnostics

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ElectricBlue.copy(alpha = 0.08f),
                        ObsidianBlack,
                        ObsidianBlack
                    )
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header & Primary [ CONECTAR SAMSUNG ] CTA
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "EXTREME ROOT MANAGER",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Extreme Syndicate Engine · Galaxy S9 / S9+ / Note9 Snapdragon",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElectricBlueBright
                                )
                            }
                            TechStatusPill(
                                label = if (state.bridgeStatus.isConnected) "Bridge PC OK" else "Bridge PC Off",
                                accentColor = if (state.bridgeStatus.isConnected) StatusCompatible else StatusWarning,
                                backgroundColor = if (state.bridgeStatus.isConnected) StatusCompatibleBg else StatusWarningBg
                            )
                        }

                        Button(
                            onClick = onConnectSamsung,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("connect_samsung_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = ObsidianBlack
                            ),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Usb,
                                contentDescription = "Conectar Samsung",
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = "CONECTAR SAMSUNG",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Detected Device Summary + Full Smart Diagnostics Card
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, BorderSlate)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                    imageVector = Icons.Filled.DeveloperBoard,
                                    contentDescription = "Diagnóstico del dispositivo",
                                    tint = ElectricBlue
                                )
                                Text(
                                    text = "Diagnóstico inteligente",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            if (state.isRunningDiagnostic) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = ElectricBlue
                                )
                            }
                        }

                        CompatibilityBadge(classification = diag.compatibility)

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = DarkSlate,
                            border = BorderStroke(1.dp, BorderSlate.copy(alpha = 0.7f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                TelemetryRow(
                                    label = "Dispositivo detectado",
                                    value = "${diag.marketingName} (${diag.model})",
                                    valueColor = ElectricBlueBright
                                )
                                TelemetryRow(label = "Procesador", value = diag.processor)
                                TelemetryRow(label = "Android", value = diag.androidVersion)
                                TelemetryRow(label = "One UI", value = diag.oneUiVersion)
                                TelemetryRow(label = "Compilación", value = diag.buildNumber, monoValue = true)
                                TelemetryRow(label = "Banda base", value = diag.baseband, monoValue = true)
                                TelemetryRow(
                                    label = "Bootloader",
                                    value = "${diag.bootloaderRevision} (Bit ${diag.bootloaderBinaryBit ?: "?"})",
                                    monoValue = true,
                                    valueColor = when (diag.compatibility) {
                                        CompatibilityClassification.INCOMPATIBLE -> StatusError
                                        CompatibilityClassification.COMPATIBLE -> StatusCompatible
                                        CompatibilityClassification.PARTIAL -> StatusWarning
                                        CompatibilityClassification.UNVERIFIED -> ElectricBlueBright
                                    }
                                )
                                TelemetryRow(label = "Conexión ADB", value = diag.adbConnectionState)
                                TelemetryRow(label = "Modo Download", value = diag.downloadModeState)
                                TelemetryRow(
                                    label = "Espacio disponible",
                                    value = if (diag.availableStorageBytes > 0L) formatBytes(diag.availableStorageBytes) else "Desconocido"
                                )
                                TelemetryRow(
                                    label = "Batería",
                                    value = if (diag.batteryPercent >= 0) {
                                        "${diag.batteryPercent}%${if (diag.isCharging) " (Cargando)" else ""}"
                                    } else {
                                        "No disponible"
                                    },
                                    valueColor = when {
                                        diag.batteryPercent in 0 until 30 -> StatusError
                                        diag.batteryPercent in 30 until 50 -> StatusWarning
                                        else -> StatusCompatible
                                    }
                                )
                            }
                        }

                        HorizontalDivider(color = BorderSlate.copy(alpha = 0.6f))

                        Text(
                            text = "Estado: ${state.statusBannerMessage}",
                            style = MaterialTheme.typography.titleSmall,
                            color = ElectricBlueBright
                        )

                        diag.compatibilityReasons.forEach { reason ->
                            Text(
                                text = "• $reason",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        diag.securityNotes.forEach { note ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = StatusErrorBg.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, StatusError.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusWarning,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Real Extreme Syndicate Bootloader / Architecture / Heimdall OTG Technical Analysis
            item {
                SyndicateTechnicalGuidanceCard(guidance = diag.technicalGuidance)
            }

            // 7 Core Action Controls from Section 9
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, BorderSlate)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Acciones operativas",
                            style = MaterialTheme.typography.titleMedium
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ActionGridButton(
                                label = "Detectar dispositivo",
                                icon = Icons.Filled.Radar,
                                onClick = onDetectDevice,
                                modifier = Modifier.weight(1f),
                                testTag = "btn_detect_device"
                            )
                            ActionGridButton(
                                label = "Importar Extreme Syndicate",
                                icon = Icons.Filled.FolderZip,
                                onClick = onImportSyndicate,
                                modifier = Modifier.weight(1f),
                                testTag = "btn_import_syndicate"
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ActionGridButton(
                                label = "Verificar archivos",
                                icon = Icons.Filled.VerifiedUser,
                                onClick = onVerifyFiles,
                                modifier = Modifier.weight(1f),
                                testTag = "btn_verify_files"
                            )
                            ActionGridButton(
                                label = "Preparar root",
                                icon = Icons.Filled.Build,
                                onClick = onPrepareRoot,
                                modifier = Modifier.weight(1f),
                                testTag = "btn_prepare_root"
                            )
                        }

                        Button(
                            onClick = onStartProcedure,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("btn_start_procedure"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = ObsidianBlack
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Iniciar procedimiento"
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Iniciar procedimiento", fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = onOpenDownloadCenter,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_open_download_center"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DarkSlate,
                                contentColor = ElectricBlueBright
                            ),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.65f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderZip,
                                contentDescription = "Abrir Download Center",
                                tint = ElectricBlue
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("DOWNLOAD CENTER 2.0", fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = onOpenAdvancedDiagnostics,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_open_advanced_diagnostics"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DarkSlate,
                                contentColor = ElectricBlueBright
                            ),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.65f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Radar,
                                contentDescription = "Abrir Advanced Diagnostics 3.0",
                                tint = ElectricBlue
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("ADVANCED DIAGNOSTICS 3.0", fontWeight = FontWeight.Bold)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onViewLogs,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("btn_view_logs"),
                                border = BorderStroke(1.dp, BorderSlate)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Description,
                                    contentDescription = "Ver registros",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Ver registros")
                            }
                            OutlinedButton(
                                onClick = onVerifyRoot,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("btn_verify_root"),
                                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = "Verificar root",
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Verificar root", color = ElectricBlue)
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenBridgePc,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_open_bridge_pc"),
                            border = BorderStroke(1.dp, BorderSlate)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Usb,
                                contentDescription = "Configurar ExtremeRoot Bridge PC",
                                tint = ElectricBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Configurar ExtremeRoot Bridge (PC Windows)")
                        }
                    }
                }
            }

            // Real Root Verification Result Card (if executed)
            state.rootVerification?.let { verification ->
                item {
                    RootVerificationCard(result = verification)
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun ActionGridButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier
            .height(56.dp)
            .testTag(testTag),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = DarkSlate,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = ElectricBlue,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.size(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2
        )
    }
}
