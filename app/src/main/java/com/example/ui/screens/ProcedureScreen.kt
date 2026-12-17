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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.ProcedureStage
import com.example.domain.model.StageState
import com.example.domain.model.StageStatus
import com.example.ui.ExtremeRootUiState
import com.example.ui.components.TechStatusPill
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DarkSlate
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCompatible
import com.example.ui.theme.StatusCompatibleBg
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusNeutral
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg

@Composable
fun ProcedureScreen(
    state: ExtremeRootUiState,
    onExecuteStage: (ProcedureStage) -> Unit
) {
    val diag = state.diagnostics

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Safety Gate Status Header
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = "Extreme Syndicate Engine",
                            tint = ElectricBlue
                        )
                        Text(
                            text = "Extreme Syndicate Engine (10 etapas)",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Text(
                        text = "Solo se automatizan etapas verificadas para ${diag.model} (Bootloader ${diag.bootloaderRevision}). " +
                            "Toda operación de flasheo exige confirmación explícita previa.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val pillAccent = when (diag.compatibility) {
                            com.example.domain.model.CompatibilityClassification.COMPATIBLE -> StatusCompatible
                            com.example.domain.model.CompatibilityClassification.PARTIAL -> StatusWarning
                            com.example.domain.model.CompatibilityClassification.UNVERIFIED -> ElectricBlue
                            com.example.domain.model.CompatibilityClassification.INCOMPATIBLE -> StatusError
                        }
                        val pillBg = when (diag.compatibility) {
                            com.example.domain.model.CompatibilityClassification.COMPATIBLE -> StatusCompatibleBg
                            com.example.domain.model.CompatibilityClassification.PARTIAL -> StatusWarningBg
                            com.example.domain.model.CompatibilityClassification.UNVERIFIED -> DarkSlate
                            com.example.domain.model.CompatibilityClassification.INCOMPATIBLE -> StatusErrorBg
                        }
                        TechStatusPill(
                            label = diag.compatibility.labelEs,
                            accentColor = pillAccent,
                            backgroundColor = pillBg
                        )
                        TechStatusPill(
                            label = if (state.bridgeStatus.isConnected) "Bridge OK" else "Bridge Off",
                            accentColor = if (state.bridgeStatus.isConnected) StatusCompatible else StatusWarning,
                            backgroundColor = if (state.bridgeStatus.isConnected) StatusCompatibleBg else StatusWarningBg
                        )
                    }

                    if (state.isFlashingInProgress) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = StatusWarningBg,
                            border = BorderStroke(1.dp, StatusWarning)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = StatusWarning
                                )
                                Text(
                                    text = "Flasheo activo en progreso: NO desconectes el cable USB ni cierres la aplicación.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusWarning,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        items(state.stages, key = { it.stage.stageNumber }) { stageState ->
            StageCard(
                stageState = stageState,
                isFlashingBusy = state.isFlashingInProgress,
                onExecute = { onExecuteStage(stageState.stage) }
            )
        }
    }
}

@Composable
private fun StageCard(
    stageState: StageState,
    isFlashingBusy: Boolean,
    onExecute: () -> Unit
) {
    val stage = stageState.stage
    val (accent, bg, icon) = when (stageState.status) {
        StageStatus.COMPLETED -> Triple(StatusCompatible, StatusCompatibleBg, Icons.Filled.CheckCircle)
        StageStatus.RUNNING -> Triple(ElectricBlue, MaterialTheme.colorScheme.primaryContainer, Icons.Filled.PlayArrow)
        StageStatus.AWAITING_CONFIRMATION -> Triple(StatusWarning, StatusWarningBg, Icons.Filled.Warning)
        StageStatus.BLOCKED, StageStatus.FAILED -> Triple(StatusError, StatusErrorBg, Icons.Filled.Block)
        StageStatus.READY -> Triple(ElectricBlue, DarkSlate, Icons.Filled.PlayArrow)
        StageStatus.PENDING -> Triple(StatusNeutral, DarkSlate, Icons.Filled.Lock)
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (stageState.status == StageStatus.COMPLETED) StatusCompatible.copy(alpha = 0.4f) else BorderSlate)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stage.titleEs,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                TechStatusPill(
                    label = stageState.status.labelEs,
                    accentColor = accent,
                    backgroundColor = bg,
                    icon = icon
                )
            }

            Text(
                text = stage.descriptionEs,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (stageState.detailMessage.isNotBlank()) {
                Text(
                    text = stageState.detailMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }

            Button(
                onClick = onExecute,
                enabled = !isFlashingBusy && stageState.status != StageStatus.RUNNING,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("execute_stage_${stage.stageNumber}"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (stage.requiresFlashConfirmation) DarkSlate else ElectricBlue,
                    contentColor = if (stage.requiresFlashConfirmation) ElectricBlue else ObsidianBlack
                ),
                border = if (stage.requiresFlashConfirmation) BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f)) else null
            ) {
                if (stageState.status == StageStatus.RUNNING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Ejecutar ${stage.titleEs}",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = if (stage.requiresFlashConfirmation) {
                        "Preparar y confirmar etapa ${stage.stageNumber}"
                    } else {
                        "Ejecutar etapa ${stage.stageNumber}"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
