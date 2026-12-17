package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ImportedPackageRecord
import com.example.domain.model.IntegrityStatus
import com.example.domain.model.SupportedFamily
import com.example.ui.ExtremeRootUiState
import com.example.ui.components.TechStatusPill
import com.example.ui.components.formatBytes
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DarkSlate
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCompatible
import com.example.ui.theme.StatusCompatibleBg
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PackagesScreen(
    state: ExtremeRootUiState,
    onSelectFamily: (SupportedFamily) -> Unit,
    onImportClick: () -> Unit,
    onVerifyClick: () -> Unit,
    onApproveExecutable: (ImportedPackageRecord) -> Unit,
    onDeleteRecord: (ImportedPackageRecord) -> Unit
) {
    val report = state.verificationReport
    val activeFamily = state.selectedTargetFamily

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Import & Verification Header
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
                    Text(
                        text = "Administrador de paquetes Extreme Syndicate",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Importa paquetes reales (.zip, .rar, .tar, .tar.md5, .img, .bat, .exe, .dll). " +
                            "Cada archivo se verifica con SHA-256 y se aísla por modelo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SupportedFamily.entries.forEach { family ->
                            FilterChip(
                                selected = activeFamily == family,
                                onClick = { onSelectFamily(family) },
                                label = { Text(family.folderName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                                    selectedLabelColor = ElectricBlue
                                ),
                                modifier = Modifier.testTag("family_chip_${family.folderName.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onImportClick,
                            enabled = !state.isImportingPackages,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("import_packages_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = ObsidianBlack
                            )
                        ) {
                            if (state.isImportingPackages) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = ObsidianBlack
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.UploadFile,
                                    contentDescription = "Importar archivos"
                                )
                            }
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Importar archivos", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onVerifyClick,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("verify_packages_button"),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Comprobar",
                                tint = ElectricBlue
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Comprobar", color = ElectricBlue)
                        }
                    }
                }
            }
        }

        // Workspace Folder Hierarchy Summary
        state.workspaceSummary?.let { ws ->
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, BorderSlate)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Folder,
                                contentDescription = "Carpetas ExtremeRoot",
                                tint = ElectricBlue
                            )
                            Text(
                                text = "Estructura ExtremeRoot/ (${formatBytes(ws.totalBytes)})",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ws.folderFileCounts.forEach { (folder, count) ->
                                TechStatusPill(
                                    label = "$folder/ ($count)",
                                    accentColor = if (count > 0) ElectricBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                    backgroundColor = DarkSlate
                                )
                            }
                        }
                    }
                }
            }
        }

        // Cross-Model or Revision Mismatch Security Alerts
        if (report != null && (report.incompatibleModelFiles.isNotEmpty() || report.revisionMismatches.isNotEmpty())) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = StatusErrorBg,
                    border = BorderStroke(1.dp, StatusError)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Bloqueo de protección contra archivos incorrectos",
                            style = MaterialTheme.typography.titleSmall,
                            color = StatusError
                        )
                        report.incompatibleModelFiles.forEach { rec ->
                            Text(
                                text = "• ${rec.fileName} pertenece a ${rec.targetFamily?.displayName ?: "otro modelo"} y no puede usarse en ${activeFamily?.displayName ?: "este dispositivo"}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        report.revisionMismatches.forEach { rec ->
                            Text(
                                text = "• ${rec.fileName} tiene revisión U${rec.detectedBootloaderBit} distinta al bootloader U${report.activeBootloaderBit}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // 9-Component Extreme Syndicate Checklist
        if (report != null) {
            item {
                Text(
                    text = "Componentes Extreme Syndicate (${9 - report.missingRequiredComponents.size}/9)",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(report.checklist, key = { it.componentType.name }) { item ->
                val accent = when {
                    item.isPresent && item.isRevisionCompatible -> StatusCompatible
                    item.isPresent -> StatusWarning
                    else -> StatusError
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, BorderSlate)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (item.isPresent && item.isRevisionCompatible) {
                                Icons.Filled.CheckCircle
                            } else {
                                Icons.Filled.Warning
                            },
                            contentDescription = item.componentType.displayName,
                            tint = accent
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.componentType.displayName,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = item.statusDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Imported Files Inventory with SHA-256 & Quarantine Controls
        item {
            Text(
                text = "Archivos importados (${state.importedPackages.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        if (state.importedPackages.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = DarkSlate,
                    border = BorderStroke(1.dp, BorderSlate)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderZip,
                            contentDescription = "Sin paquetes importados",
                            tint = ElectricBlue,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No hay paquetes importados aún",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Pulsa 'Importar archivos' para cargar tus paquetes verificados de Extreme Syndicate.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.importedPackages, key = { it.id }) { pkg ->
                ImportedPackageCard(
                    record = pkg,
                    onApprove = { onApproveExecutable(pkg) },
                    onDelete = { onDeleteRecord(pkg) }
                )
            }
        }
    }
}

@Composable
private fun ImportedPackageCard(
    record: ImportedPackageRecord,
    onApprove: () -> Unit,
    onDelete: () -> Unit
) {
    val (statusColor, statusBg) = when (record.integrityStatus) {
        IntegrityStatus.VERIFIED -> StatusCompatible to StatusCompatibleBg
        IntegrityStatus.WARNING -> StatusWarning to StatusWarningBg
        IntegrityStatus.QUARANTINED -> StatusWarning to StatusWarningBg
        IntegrityStatus.CORRUPTED -> StatusError to StatusErrorBg
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, BorderSlate)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${record.componentType.displayName} · ${record.localRelativePath} · ${formatBytes(record.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ElectricBlue
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_pkg_${record.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Eliminar ${record.fileName}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            TechStatusPill(
                label = record.integrityStatus.labelEs,
                accentColor = statusColor,
                backgroundColor = statusBg,
                icon = if (record.isExecutableQuarantined && !record.userApprovedExecution) Icons.Filled.Lock else null
            )

            Text(
                text = "SHA-256: ${record.sha256}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = record.integrityDetail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (record.isExecutableQuarantined && !record.userApprovedExecution) {
                OutlinedButton(
                    onClick = onApprove,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("approve_exec_${record.id}"),
                    border = BorderStroke(1.dp, StatusWarning)
                ) {
                    Text("Marcar script/ejecutable como revisado", color = StatusWarning)
                }
            }
        }
    }
}
