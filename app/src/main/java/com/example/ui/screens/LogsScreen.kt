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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.domain.model.LogSeverity
import com.example.ui.ExtremeRootUiState
import com.example.ui.components.RootVerificationCard
import com.example.ui.components.TechStatusPill
import com.example.ui.components.formatTime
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

@Composable
fun LogsScreen(
    state: ExtremeRootUiState,
    onVerifyRoot: () -> Unit,
    onExportLogs: () -> Unit,
    onClearLogs: () -> Unit
) {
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Registros de auditoría y verificación Root",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Todas las operaciones se guardan automáticamente en ExtremeRoot/Logs/ y en la base local.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onVerifyRoot,
                            enabled = !state.isVerifyingRoot,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("logs_verify_root_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = ObsidianBlack
                            )
                        ) {
                            if (state.isVerifyingRoot) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = ObsidianBlack
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = "Comprobar root"
                                )
                            }
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Comprobar root", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onExportLogs,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("export_logs_button"),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FileDownload,
                                contentDescription = "Exportar registros",
                                tint = ElectricBlue
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Exportar", color = ElectricBlue)
                        }

                        OutlinedButton(
                            onClick = onClearLogs,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("clear_logs_button"),
                            border = BorderStroke(1.dp, BorderSlate)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CleaningServices,
                                contentDescription = "Limpiar vista de registros"
                            )
                        }
                    }
                }
            }
        }

        state.rootVerification?.let { verification ->
            item {
                RootVerificationCard(result = verification)
            }
        }

        item {
            Text(
                text = "Historial de eventos (${state.logs.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        items(state.logs, key = { it.id }) { item ->
            val (accent, bg) = when (item.severity) {
                LogSeverity.SUCCESS -> StatusCompatible to StatusCompatibleBg
                LogSeverity.WARNING -> StatusWarning to StatusWarningBg
                LogSeverity.SECURITY, LogSeverity.ERROR -> StatusError to StatusErrorBg
                LogSeverity.INFO -> ElectricBlue to DarkSlate
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, BorderSlate)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TechStatusPill(
                            label = "${item.severity.labelEs} · ${item.category}",
                            accentColor = accent,
                            backgroundColor = bg
                        )
                        Text(
                            text = formatTime(item.timestampMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = item.message,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    if (item.details.isNotBlank()) {
                        Text(
                            text = item.details,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
