package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.CompatibilityClassification
import com.example.domain.model.FlashConfirmationRequest
import com.example.domain.model.RootStatus
import com.example.domain.model.RootVerificationResult
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DarkSlate
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCompatible
import com.example.ui.theme.StatusCompatibleBg
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusNeutral
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
        else -> "$bytes B"
    }
}

fun formatTime(millis: Long): String {
    if (millis <= 0L) return "--:--:--"
    return SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(millis))
}

@Composable
fun TechStatusPill(
    label: String,
    accentColor: Color,
    backgroundColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = backgroundColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CompatibilityBadge(
    classification: CompatibilityClassification,
    modifier: Modifier = Modifier
) {
    val (color, bg, icon) = when (classification) {
        CompatibilityClassification.COMPATIBLE ->
            Triple(StatusCompatible, StatusCompatibleBg, Icons.Filled.CheckCircle)
        CompatibilityClassification.PARTIAL ->
            Triple(StatusWarning, StatusWarningBg, Icons.Filled.Warning)
        CompatibilityClassification.UNVERIFIED ->
            Triple(ElectricBlue, DarkSlate, Icons.AutoMirrored.Filled.Help)
        CompatibilityClassification.INCOMPATIBLE ->
            Triple(StatusError, StatusErrorBg, Icons.Filled.Error)
    }
    TechStatusPill(
        label = classification.labelEs,
        accentColor = color,
        backgroundColor = bg,
        icon = icon,
        modifier = modifier
    )
}

@Composable
fun TelemetryRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    monoValue: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = if (monoValue) {
                MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily)
            } else {
                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
            },
            color = valueColor,
            modifier = Modifier.weight(0.58f)
        )
    }
}

@Composable
fun RootVerificationCard(
    result: RootVerificationResult,
    modifier: Modifier = Modifier
) {
    val (accent, bg) = when (result.status) {
        RootStatus.ROOT_VERIFIED -> StatusCompatible to StatusCompatibleBg
        RootStatus.PARTIAL_OR_UNGRANTED -> StatusWarning to StatusWarningBg
        RootStatus.NOT_ROOTED -> StatusError to StatusErrorBg
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                        imageVector = Icons.Filled.Security,
                        contentDescription = "Verificación Root",
                        tint = accent
                    )
                    Text(
                        text = "Verificación real de Root",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                TechStatusPill(
                    label = if (result.checkedViaBridgeAdb) "ADB PC" else "Local",
                    accentColor = ElectricBlue,
                    backgroundColor = MaterialTheme.colorScheme.primaryContainer
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            TechStatusPill(
                label = result.status.labelEs,
                accentColor = accent,
                backgroundColor = bg
            )
            Spacer(modifier = Modifier.height(12.dp))

            TelemetryRow(
                label = "Binario su",
                value = if (result.suBinaryFound) result.suBinaryPaths.joinToString(", ") else "No encontrado",
                monoValue = true
            )
            TelemetryRow(
                label = "Gestor SuperSU",
                value = if (result.superSuInstalled) "Detectado (${result.superSuVersion ?: "OK"})" else "No instalado"
            )
            TelemetryRow(
                label = "Privilegio uid=0",
                value = result.privilegeCheckOutput,
                valueColor = if (result.uidZeroConfirmed) StatusCompatible else MaterialTheme.colorScheme.onSurface,
                monoValue = true
            )
            TelemetryRow(label = "Partición /system", value = result.systemMountState, monoValue = true)
            TelemetryRow(label = "Partición /vendor", value = result.vendorMountState, monoValue = true)
            TelemetryRow(label = "Partición /odm", value = result.odmMountState, monoValue = true)
            TelemetryRow(label = "Verified Boot", value = result.verifiedBootState, monoValue = true)
            TelemetryRow(label = "Flash Lock", value = result.flashLockState, monoValue = true)
        }
    }
}

@Composable
fun FlashConfirmationDialog(
    request: FlashConfirmationRequest,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = StatusWarning,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = "Confirmación de flasheo",
                    tint = StatusWarning
                )
                Text(
                    text = "Confirmar operación crítica",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = request.stage.titleEs,
                    style = MaterialTheme.typography.titleSmall,
                    color = ElectricBlue
                )
                Text(
                    text = request.warningMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = DarkSlate,
                    border = BorderStroke(1.dp, BorderSlate)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Destino: ${request.targetModel} · BL: ${request.bootloaderRevision}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricBlue
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (request.filesToProcess.isEmpty()) {
                            Text(
                                text = "Sin archivos asociados para esta etapa.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusError
                            )
                        } else {
                            request.filesToProcess.forEach { file ->
                                Text(
                                    text = "• ${file.fileName}\n  SHA-256: ${file.sha256.take(24)}...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = StatusWarning,
                    contentColor = ObsidianBlack
                ),
                modifier = Modifier.testTag("confirm_flash_button")
            ) {
                Text("Confirmar y ejecutar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_flash_button")
            ) {
                Text("Cancelar")
            }
        }
    )
}
