package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.SyndicateTechnicalGuidance
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DarkSlate
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.StatusCompatible
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusWarning

@Composable
fun SyndicateTechnicalGuidanceCard(
    guidance: SyndicateTechnicalGuidance,
    modifier: Modifier = Modifier
) {
    if (guidance.bootloaderDiagnosisSummary.isBlank()) return
    val uriHandler = LocalUriHandler.current

    var expandMethodAndLimits by remember { mutableStateOf(false) }
    var expandOtgAlternative by remember { mutableStateOf(true) }
    var expandSources by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = "Análisis técnico Extreme Syndicate",
                    tint = ElectricBlue
                )
                Text(
                    text = "Análisis real Extreme Syndicate y Bootloader",
                    style = MaterialTheme.typography.titleMedium,
                    color = ElectricBlueBright
                )
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = DarkSlate,
                border = BorderStroke(1.dp, BorderSlate)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Nivel de soporte: ${guidance.supportTier.labelEs}",
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricBlueBright,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = guidance.bootloaderDiagnosisSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (guidance.documentedCombinationPattern.isNotBlank()) {
                        Text(
                            text = "Combination requerido: ${guidance.documentedCombinationPattern}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricBlue
                        )
                    }
                    if (guidance.documentedBootSwapPattern.isNotBlank()) {
                        Text(
                            text = "BootSwap requerido: ${guidance.documentedBootSwapPattern}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusCompatible
                        )
                    }
                    HorizontalDivider(color = BorderSlate.copy(alpha = 0.5f))
                    guidance.bootloaderRevisionMatrix.forEach { row ->
                        Text(
                            text = "• $row",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Section: 4-tier Classification Legend
            Text(
                text = "Criterios de diagnóstico:",
                style = MaterialTheme.typography.labelLarge,
                color = ElectricBlue
            )
            guidance.classificationLegend.forEach { line ->
                Text(
                    text = "• $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Toggle 1: Method Architecture & Real Limitations
            SectionToggleButton(
                title = "Funcionamiento original (6 componentes) y limitaciones",
                expanded = expandMethodAndLimits,
                onClick = { expandMethodAndLimits = !expandMethodAndLimits },
                testTag = "toggle_syndicate_architecture"
            )
            if (expandMethodAndLimits) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = DarkSlate,
                    border = BorderStroke(1.dp, BorderSlate)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        guidance.architectureSteps.forEach { step ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = step.component,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ElectricBlueBright,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = step.roleEs,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Limitación: ${step.limitationEs}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusWarning
                                )
                            }
                        }
                        HorizontalDivider(color = BorderSlate.copy(alpha = 0.6f))
                        Text(
                            text = "Limitaciones conocidas del método:",
                            style = MaterialTheme.typography.labelLarge,
                            color = StatusWarning
                        )
                        guidance.methodLimitations.forEach { lim ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = StatusWarning,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = lim,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Toggle 2: Android + Heimdall + USB OTG without PC
            SectionToggleButton(
                title = "¿Se puede sin computadora con Heimdall + USB OTG?",
                expanded = expandOtgAlternative,
                onClick = { expandOtgAlternative = !expandOtgAlternative },
                testTag = "toggle_heimdall_otg"
            )
            if (expandOtgAlternative) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = DarkSlate,
                    border = BorderStroke(1.dp, BorderSlate)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Usb,
                                contentDescription = "Heimdall OTG",
                                tint = ElectricBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Lo que SÍ permite Android + Termux + Heimdall OTG:",
                                style = MaterialTheme.typography.labelLarge,
                                color = StatusCompatible
                            )
                        }
                        guidance.heimdallOtgFeasibleParts.forEach { item ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = StatusCompatible,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = item,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        HorizontalDivider(color = BorderSlate.copy(alpha = 0.5f))
                        Text(
                            text = "Limitaciones técnicas frente a PC (Odin):",
                            style = MaterialTheme.typography.labelLarge,
                            color = StatusError
                        )
                        guidance.heimdallOtgBlockers.forEach { blocker ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Block,
                                    contentDescription = null,
                                    tint = StatusError,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = blocker,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Toggle 3: Original Documentation & Sources
            SectionToggleButton(
                title = "Documentación y fuentes originales (${guidance.officialSources.size})",
                expanded = expandSources,
                onClick = { expandSources = !expandSources },
                testTag = "toggle_official_sources"
            )
            if (expandSources) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    guidance.officialSources.forEach { src ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = DarkSlate,
                            border = BorderStroke(1.dp, BorderSlate)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = src.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ElectricBlueBright
                                )
                                Text(
                                    text = src.descriptionEs,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = { runCatching { uriHandler.openUri(src.url) } },
                                    modifier = Modifier.height(48.dp),
                                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.OpenInBrowser,
                                        contentDescription = "Abrir ${src.title}",
                                        tint = ElectricBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.size(6.dp))
                                    Text("Abrir fuente", color = ElectricBlue)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionToggleButton(
    title: String,
    expanded: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag(testTag),
        border = BorderStroke(1.dp, BorderSlate)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = ElectricBlueBright,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = if (expanded) "Contraer" else "Expandir",
            tint = ElectricBlue
        )
    }
}
