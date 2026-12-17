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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.UsbSamsungMode
import com.example.ui.AdvancedDiagnosticsUiState
import com.example.ui.components.TechStatusPill
import com.example.ui.components.TelemetryRow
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
fun AdvancedDiagnosticsScreen(
    state: AdvancedDiagnosticsUiState,
    onRefreshScan: () -> Unit,
    onRequestUsbPermission: (String) -> Unit,
    onRunNonDestructiveProbe: () -> Unit,
    onGenerateReport: () -> Unit,
    onExportReport: () -> Unit
) {
    val heimdall = state.heimdallStatus
    val report = state.readinessReport
    val probe = state.usbProbeResult

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Primary Non-Destructive Controls
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ADVANCED DIAGNOSTICS 3.0",
                                style = MaterialTheme.typography.headlineSmall,
                                color = ElectricBlueBright
                            )
                            Text(
                                text = "Detección USB OTG, prueba no destructiva, revisión de firmware y DEVICE READINESS REPORT.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TechStatusPill(
                            label = if (state.usbHostSupported) "USB Host OK" else "Sin USB Host",
                            accentColor = if (state.usbHostSupported) StatusCompatible else StatusWarning,
                            backgroundColor = if (state.usbHostSupported) StatusCompatibleBg else StatusWarningBg
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onRunNonDestructiveProbe,
                            enabled = !state.isRunningProbe,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("run_usb_probe_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = ObsidianBlack
                            )
                        ) {
                            if (state.isRunningProbe) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ObsidianBlack)
                            } else {
                                Icon(Icons.Filled.Usb, contentDescription = "Prueba USB no destructiva", modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.size(6.dp))
                            Text("Prueba USB segura", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onRefreshScan,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("refresh_otg_button"),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f))
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Reescanear USB", tint = ElectricBlue)
                            Spacer(Modifier.size(4.dp))
                            Text("Escanear", color = ElectricBlue)
                        }
                    }

                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = DarkSlate,
                        border = BorderStroke(1.dp, BorderSlate)
                    ) {
                        Text(
                            text = "Garantía de seguridad: las pruebas leen únicamente descriptores e interfaces USB. Nunca escriben particiones ni ejecutan flasheos destructivos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // Attached USB OTG Devices + Probe Result
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, BorderSlate)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Usb, contentDescription = "USB OTG", tint = ElectricBlue)
                        Text("Dispositivos USB OTG detectados (${state.attachedUsbDevices.size})", style = MaterialTheme.typography.titleMedium)
                    }

                    if (state.attachedUsbDevices.isEmpty()) {
                        Text(
                            text = "No se detectan dispositivos conectados por USB OTG en este momento.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.attachedUsbDevices.forEach { dev ->
                            val isDownloadMode = dev.samsungMode == UsbSamsungMode.DOWNLOAD_MODE
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = DarkSlate,
                                border = BorderStroke(1.dp, if (isDownloadMode) StatusWarning else BorderSlate)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${dev.manufacturerName} · ${dev.productName}", style = MaterialTheme.typography.titleSmall)
                                        TechStatusPill(
                                            label = dev.vidPidHex,
                                            accentColor = if (dev.isSamsungVendor) ElectricBlue else StatusWarning,
                                            backgroundColor = ObsidianBlack
                                        )
                                    }
                                    TelemetryRow("Modo Samsung", dev.samsungMode.labelEs)
                                    TelemetryRow("Ruta USB", dev.deviceName, monoValue = true)
                                    TelemetryRow("Serie", dev.serialNumber, monoValue = true)
                                    TelemetryRow("Interfaces / Permiso", "${dev.interfaceCount} interfaces · Permiso=${if (dev.hasPermission) "Concedido" else "Pendiente"}")
                                    if (dev.termuxUsbCommand.isNotBlank()) {
                                        TelemetryRow("Comando termux-usb", dev.termuxUsbCommand, monoValue = true)
                                    }

                                    if (!dev.hasPermission) {
                                        OutlinedButton(
                                            onClick = { onRequestUsbPermission(dev.deviceName) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("request_usb_perm_button"),
                                            border = BorderStroke(1.dp, ElectricBlue)
                                        ) {
                                            Text("Solicitar permiso USB OTG", color = ElectricBlue)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (probe.executed) {
                        HorizontalDivider(color = BorderSlate.copy(alpha = 0.6f))
                        TechStatusPill(
                            label = if (probe.lokeHandshakeVerified) {
                                "Download Mode Loke OK (sin escritura)"
                            } else if (probe.passed) {
                                "Prueba USB aprobada (no destructiva)"
                            } else {
                                "Prueba USB no completada"
                            },
                            accentColor = if (probe.passed) StatusCompatible else StatusWarning,
                            backgroundColor = if (probe.passed) StatusCompatibleBg else StatusWarningBg,
                            icon = if (probe.passed) Icons.Filled.CheckCircle else Icons.Filled.Warning
                        )
                        Text(probe.summaryMessage, style = MaterialTheme.typography.bodySmall)
                        if (probe.usbFileDescriptor != null) {
                            TelemetryRow("Descriptor USB (FD)", probe.usbFileDescriptor.toString(), monoValue = true)
                        }
                        if (probe.lokeHandshakeAttempted) {
                            TelemetryRow(
                                label = "Handshake Download Mode",
                                value = if (probe.lokeHandshakeVerified) "ODIN -> ${probe.lokeResponseText} (Verificado)" else "Intentado sin respuesta LOKE",
                                valueColor = if (probe.lokeHandshakeVerified) StatusCompatible else StatusWarning,
                                monoValue = true
                            )
                        }
                        probe.technicalNotes.forEach { note ->
                            Text("• $note", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Heimdall ARM64 Dependencies & License Compliance Card
        if (heimdall != null) {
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Terminal, contentDescription = "Heimdall ARM64", tint = ElectricBlue)
                            Text("Auditoría Heimdall ARM64 y Licencias", style = MaterialTheme.typography.titleMedium)
                        }

                        TelemetryRow("ABI del sistema", heimdall.supportedAbis.joinToString(), monoValue = true)
                        TelemetryRow("Termux / Termux:API", "${if (heimdall.termuxInstalled) "Sí" else "No"} / ${if (heimdall.termuxApiInstalled) "Sí" else "No"}")
                        TelemetryRow("Embebido NDK en APK", if (heimdall.ndkNativeBinaryBundled) "Sí (libheimdall.so)" else "No integrado en APK")
                        TelemetryRow("Binario heimdall", heimdall.heimdallBinaryPath ?: "No localizado", monoValue = true)
                        TelemetryRow("Ejecución ARM64", heimdall.heimdallVersionOutput, monoValue = true)
                        TelemetryRow("libusb-1.0.so", heimdall.libUsbPath ?: "No localizada", monoValue = true)
                        TelemetryRow("Paquete en Downloads/Heimdall", if (heimdall.heimdallPackDownloaded) "Presente" else "No descargado")
                        TelemetryRow(
                            label = "Flasheo directo Android",
                            value = if (heimdall.canFlashDirectlyFromAndroid) "Verificado ARM64 (sujeto a USB)" else "No integrado como ejecutable",
                            valueColor = if (heimdall.canFlashDirectlyFromAndroid) StatusWarning else StatusError
                        )

                        heimdall.licenseComplianceNotes.forEach { lic ->
                            Text("• $lic", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        heimdall.blockingReasons.forEach { reason ->
                            Text("• $reason", style = MaterialTheme.typography.bodySmall, color = StatusWarning)
                        }
                    }
                }
            }
        }

        // DEVICE READINESS REPORT Generator & Viewer
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Assessment, contentDescription = "Device Readiness Report", tint = ElectricBlue)
                        Text("DEVICE READINESS REPORT", style = MaterialTheme.typography.titleLarge, color = ElectricBlueBright)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onGenerateReport,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("generate_readiness_report_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = ObsidianBlack
                            )
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = "Generar informe técnico", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Generar Informe", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onExportReport,
                            enabled = report != null,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("export_readiness_report_button"),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f))
                        ) {
                            Icon(Icons.Filled.FileDownload, contentDescription = "Exportar informe", tint = ElectricBlue)
                            Spacer(Modifier.size(4.dp))
                            Text("Exportar", color = ElectricBlue)
                        }
                    }

                    if (report != null) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = DarkSlate,
                            border = BorderStroke(1.dp, BorderSlate)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                TelemetryRow("Modelo detectado", report.detectedModel)
                                TelemetryRow("Firmware", report.firmwareSummary)
                                TelemetryRow("Bootloader", report.bootloaderSummary, monoValue = true)
                                TelemetryRow("Estado USB", report.usbStatusSummary)
                                TelemetryRow("Estado Download Mode", report.downloadModeSummary)
                                TelemetryRow("Estado Heimdall", report.heimdallStatusSummary)
                                TelemetryRow("Compatibilidad paquete", report.packageCompatibilitySummary)
                            }
                        }

                        if (report.stageAndroidFeasibility.isNotEmpty()) {
                            Text("Etapas ejecutables desde Android (1–10):", style = MaterialTheme.typography.titleSmall, color = ElectricBlueBright)
                            report.stageAndroidFeasibility.forEach { st ->
                                val isAndroidOnly = st.supportLevel == com.example.domain.model.StageAndroidSupportLevel.ANDROID_ONLY
                                val isExperimental = st.supportLevel == com.example.domain.model.StageAndroidSupportLevel.ANDROID_HOST_OTG_EXPERIMENTAL ||
                                    st.supportLevel == com.example.domain.model.StageAndroidSupportLevel.POST_ROOT_ANDROID
                                val pillColor = when {
                                    isAndroidOnly -> StatusCompatible
                                    isExperimental -> StatusWarning
                                    else -> StatusError
                                }
                                val pillBg = when {
                                    isAndroidOnly -> StatusCompatibleBg
                                    isExperimental -> StatusWarningBg
                                    else -> StatusErrorBg
                                }
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = DarkSlate,
                                    border = BorderStroke(1.dp, BorderSlate)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(st.stageTitle, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                            TechStatusPill(
                                                label = st.supportLevel.labelEs,
                                                accentColor = pillColor,
                                                backgroundColor = pillBg
                                            )
                                        }
                                        Text(st.explanationEs, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        if (report.firmwareAnalyses.isNotEmpty()) {
                            Text("Análisis Combination / Stock / LZ4:", style = MaterialTheme.typography.titleSmall)
                            report.firmwareAnalyses.forEach { fw ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = DarkSlate,
                                    border = BorderStroke(1.dp, if (fw.bootloaderCompatible && fw.matchesDetectedModel) StatusCompatible.copy(alpha = 0.4f) else StatusError.copy(alpha = 0.5f))
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${fw.fileName} (${fw.firmwareKind.labelEs})", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "Modelo: ${fw.parsedModel ?: "?"} · BL: ${fw.parsedBootloaderRevision ?: "?"} (U${fw.parsedBootloaderBit ?: "?"}) · Android: ${fw.androidHint}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricBlue
                                        )
                                        Text(
                                            text = fw.compatibilityVerdict,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (fw.bootloaderCompatible && fw.matchesDetectedModel) StatusCompatible else StatusError
                                        )
                                    }
                                }
                            }
                        }

                        Text("Archivos faltantes (${report.missingFiles.size}):", style = MaterialTheme.typography.titleSmall)
                        report.missingFiles.forEach { missing ->
                            Text("• $missing", style = MaterialTheme.typography.bodySmall, color = StatusWarning)
                        }

                        Text("Operaciones disponibles:", style = MaterialTheme.typography.titleSmall, color = StatusCompatible)
                        report.availableOperations.forEach { op ->
                            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusCompatible, modifier = Modifier.size(16.dp))
                                Text(op, style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        Text("Operaciones NO compatibles desde Android:", style = MaterialTheme.typography.titleSmall, color = StatusError)
                        report.incompatibleOperations.forEach { op ->
                            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Block, contentDescription = null, tint = StatusError, modifier = Modifier.size(16.dp))
                                Text(op, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
