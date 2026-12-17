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
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import com.example.data.downloads.DownloadCompatibilityChecker
import com.example.data.downloads.GitHubReleaseAssetInfo
import com.example.domain.model.ArtifactOriginKind
import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.DownloadCatalogItem
import com.example.domain.model.DownloadCategory
import com.example.domain.model.DownloadCenterFilter
import com.example.domain.model.DownloadTransferStatus
import com.example.domain.model.DownloadVerificationState
import com.example.domain.model.ExactSamsungModel
import com.example.domain.model.SupportedFamily
import com.example.domain.model.SyndicateStageRequirement
import com.example.ui.DownloadCenterUiState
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
import com.example.ui.theme.StatusNeutral
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadCenterScreen(
    state: DownloadCenterUiState,
    activeDevice: DeviceDiagnostics,
    stageMatrix: List<SyndicateStageRequirement>,
    onSelectFilter: (DownloadCenterFilter) -> Unit,
    onSelectModel: (ExactSamsungModel) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchGitHub: (String) -> Unit,
    onInspectRepo: (String) -> Unit,
    onAddGitHubAsset: (GitHubReleaseAssetInfo, String, DownloadCategory, ExactSamsungModel?) -> Unit,
    onAddCustomSource: (String, String, DownloadCategory, ExactSamsungModel?, String?) -> Unit,
    onRemoveSource: (String) -> Unit,
    onVerifyAllSources: () -> Unit,
    onRefreshHeimdall: () -> Unit,
    onStartOrResumeDownload: (DownloadCatalogItem) -> Unit,
    onPauseDownload: (String) -> Unit,
    onCancelDownload: (String) -> Unit,
    onVerifyItem: (DownloadCatalogItem) -> Unit,
    onVerifyAllFiles: () -> Unit,
    onImportUsbOtgForItem: (DownloadCatalogItem) -> Unit
) {
    var showSourceManager by remember { mutableStateOf(false) }
    var showSearchPanel by remember { mutableStateOf(false) }

    val filteredCatalog = remember(state.catalogItems, state.activeFilter, state.selectedExactModel) {
        filterCatalog(state.catalogItems, state.activeFilter, state.selectedExactModel)
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Storage + Source Manager / Search toggles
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
                                text = "DOWNLOAD CENTER",
                                style = MaterialTheme.typography.headlineSmall,
                                color = ElectricBlueBright
                            )
                            Text(
                                text = "Catálogo verificado · ${state.selectedExactModel.modelCode} (${state.selectedExactModel.regionLabel})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TechStatusPill(
                            label = "Libre: ${formatBytes(state.availableStorageBytes)}",
                            accentColor = ElectricBlue,
                            backgroundColor = DarkSlate
                        )
                    }

                    // Exact Model Selector Chips (9 Samsung Snapdragon models)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExactSamsungModel.entries.forEach { model ->
                            FilterChip(
                                selected = state.selectedExactModel == model,
                                onClick = { onSelectModel(model) },
                                label = { Text(model.modelCode) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricBlue.copy(alpha = 0.22f),
                                    selectedLabelColor = ElectricBlue
                                ),
                                modifier = Modifier.testTag("dc_model_${model.shortFolder.lowercase()}")
                            )
                        }
                    }

                    // Required 10 Download Center Quick-Navigation Buttons
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DownloadCenterFilter.entries.forEach { filter ->
                            val selected = state.activeFilter == filter
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (filter == DownloadCenterFilter.VERIFICAR_ARCHIVOS) {
                                        onVerifyAllFiles()
                                    }
                                    onSelectFilter(filter)
                                },
                                label = { Text(filter.labelEs, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricBlue,
                                    selectedLabelColor = ObsidianBlack
                                ),
                                modifier = Modifier.testTag("dc_filter_${filter.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showSearchPanel = !showSearchPanel },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("toggle_github_search_button"),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f))
                        ) {
                            Icon(Icons.Filled.CloudDownload, contentDescription = "Buscador automático", tint = ElectricBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(if (showSearchPanel) "Ocultar Buscador" else "Buscador GitHub")
                        }
                        OutlinedButton(
                            onClick = { showSourceManager = !showSourceManager },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("toggle_source_manager_button"),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f))
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = "Source Manager", tint = ElectricBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(if (showSourceManager) "Ocultar Fuentes" else "Source Manager")
                        }
                    }
                }
            }
        }

        if (showSearchPanel) {
            item {
                GitHubAutoSearchPanel(
                    state = state,
                    onQueryChange = onSearchQueryChange,
                    onSearch = onSearchGitHub,
                    onInspectRepo = onInspectRepo,
                    onAddAssetToCatalog = onAddGitHubAsset
                )
            }
        }

        if (showSourceManager) {
            item {
                SourceManagerPanel(
                    state = state,
                    onAddSource = onAddCustomSource,
                    onRemoveSource = onRemoveSource,
                    onVerifyAllSources = onVerifyAllSources
                )
            }
        }

        if (state.activeFilter == DownloadCenterFilter.HEIMDALL_ARM64) {
            item {
                HeimdallPackSection(
                    state = state,
                    onRefreshHeimdall = onRefreshHeimdall,
                    onAddAsset = { asset ->
                        onAddGitHubAsset(
                            asset,
                            "Benjamin-Dobell/Heimdall",
                            DownloadCategory.HEIMDALL_ARM64,
                            null
                        )
                    }
                )
            }
        }

        if (state.activeFilter == DownloadCenterFilter.EXTREME_SYNDICATE) {
            item {
                ExtremeSyndicateOriginalSection(
                    stageMatrix = stageMatrix,
                    selectedModel = state.selectedExactModel
                )
            }
        }

        item {
            Text(
                text = "Catálogo (${filteredCatalog.size} elementos · ${state.selectedExactModel.modelCode})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        items(filteredCatalog, key = { it.id }) { item ->
            DownloadCatalogCard(
                item = item,
                selectedModel = state.selectedExactModel,
                activeDevice = activeDevice,
                onDownloadOrResume = { onStartOrResumeDownload(item) },
                onPause = { onPauseDownload(item.id) },
                onCancel = { onCancelDownload(item.id) },
                onVerify = { onVerifyItem(item) },
                onImportUsbOtg = { onImportUsbOtgForItem(item) }
            )
        }
    }
}

@Composable
private fun DownloadCatalogCard(
    item: DownloadCatalogItem,
    selectedModel: ExactSamsungModel,
    activeDevice: DeviceDiagnostics,
    onDownloadOrResume: () -> Unit,
    onPause: () -> Unit,
    onCancel: () -> Unit,
    onVerify: () -> Unit,
    onImportUsbOtg: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val compat = remember(item, selectedModel, activeDevice) {
        DownloadCompatibilityChecker.checkItemCompatibility(item, selectedModel, activeDevice)
    }

    val (verColor, verBg) = when (item.verificationState) {
        DownloadVerificationState.VERIFIED -> StatusCompatible to StatusCompatibleBg
        DownloadVerificationState.LINK_CHECKED -> ElectricBlue to DarkSlate
        DownloadVerificationState.REFERENCE_ONLY,
        DownloadVerificationState.UNVERIFIED -> StatusWarning to StatusWarningBg
        DownloadVerificationState.QUARANTINED -> StatusWarning to StatusWarningBg
        DownloadVerificationState.CORRUPTED,
        DownloadVerificationState.INCOMPATIBLE -> StatusError to StatusErrorBg
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (!compat.isAllowedToSelect) StatusError.copy(alpha = 0.6f) else BorderSlate
        )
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
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = item.category.labelEs,
                        style = MaterialTheme.typography.bodySmall,
                        color = ElectricBlueBright
                    )
                }
                TechStatusPill(
                    label = item.originKind.labelEs,
                    accentColor = if (item.originKind == ArtifactOriginKind.ORIGINAL) ElectricBlue else StatusWarning,
                    backgroundColor = DarkSlate
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TechStatusPill(
                    label = if (!compat.isAllowedToSelect) "Archivo incompatible" else item.verificationState.labelEs,
                    accentColor = if (!compat.isAllowedToSelect) StatusError else verColor,
                    backgroundColor = if (!compat.isAllowedToSelect) StatusErrorBg else verBg,
                    icon = if (item.verificationState == DownloadVerificationState.VERIFIED) Icons.Filled.CheckCircle else null
                )
                if (item.transferStatus != DownloadTransferStatus.NOT_DOWNLOADED) {
                    TechStatusPill(
                        label = item.transferStatus.labelEs,
                        accentColor = ElectricBlue,
                        backgroundColor = DarkSlate
                    )
                }
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = DarkSlate,
                border = BorderStroke(1.dp, BorderSlate.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    TelemetryRow(
                        label = "Modelo compatible",
                        value = if (item.compatibleModels.size >= 9) "S9 / S9+ / Note9 Snapdragon"
                        else item.compatibleModels.joinToString(", ") { it.modelCode }
                    )
                    TelemetryRow(label = "Versión", value = item.version)
                    TelemetryRow(label = "Android", value = item.androidVersion)
                    TelemetryRow(label = "Bootloader", value = item.bootloaderRequirement)
                    TelemetryRow(
                        label = "Tamaño",
                        value = if (item.sizeBytes > 0L) formatBytes(item.sizeBytes) else "Variable / por determinar"
                    )
                    TelemetryRow(label = "Fuente original", value = item.sourceName)
                    TelemetryRow(label = "Enlace", value = item.directDownloadUrl ?: item.sourceUrl, monoValue = true)
                    TelemetryRow(label = "Publicación", value = item.releaseDate)
                    TelemetryRow(
                        label = "SHA-256",
                        value = item.computedSha256 ?: item.publishedSha256 ?: "No publicado",
                        monoValue = true
                    )
                }
            }

            if (!compat.isAllowedToSelect && compat.blockReason != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = StatusErrorBg,
                    border = BorderStroke(1.dp, StatusError)
                ) {
                    Text(
                        text = compat.blockReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusError,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            if (item.transferStatus == DownloadTransferStatus.DOWNLOADING ||
                item.transferStatus == DownloadTransferStatus.PAUSED
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (item.totalBytes > 0L) {
                        LinearProgressIndicator(
                            progress = { item.progressFraction },
                            modifier = Modifier.fillMaxWidth(),
                            color = ElectricBlue
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = ElectricBlue
                        )
                    }
                    Text(
                        text = "${formatBytes(item.downloadedBytes)} / ${if (item.totalBytes > 0) formatBytes(item.totalBytes) else "?"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricBlueBright
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (item.transferStatus == DownloadTransferStatus.DOWNLOADING) {
                    OutlinedButton(
                        onClick = onPause,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Pause, contentDescription = "Pausar descarga", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Pausar")
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Cancel, contentDescription = "Cancelar descarga", tint = StatusError, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Cancelar", color = StatusError)
                    }
                } else {
                    if (item.directDownloadUrl != null) {
                        Button(
                            onClick = onDownloadOrResume,
                            enabled = compat.isAllowedToSelect,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = ObsidianBlack
                            )
                        ) {
                            Icon(
                                imageVector = if (item.transferStatus == DownloadTransferStatus.PAUSED) Icons.Filled.PlayArrow else Icons.Filled.Download,
                                contentDescription = "Descargar",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.size(4.dp))
                            Text(
                                text = when (item.transferStatus) {
                                    DownloadTransferStatus.PAUSED -> "Reanudar"
                                    DownloadTransferStatus.COMPLETED -> "Re-descargar"
                                    else -> "Descargar"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { runCatching { uriHandler.openUri(item.sourceUrl) } },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f))
                        ) {
                            Icon(Icons.Filled.OpenInBrowser, contentDescription = "Abrir fuente oficial", tint = ElectricBlue, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Abrir fuente", color = ElectricBlue)
                        }
                    }

                    OutlinedButton(
                        onClick = onImportUsbOtg,
                        enabled = compat.isAllowedToSelect,
                        modifier = Modifier
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Usb, contentDescription = "Importar desde USB OTG", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("USB OTG")
                    }

                    if (item.localFilePath != null) {
                        OutlinedButton(
                            onClick = onVerify,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.Verified, contentDescription = "Verificar SHA-256", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun filterCatalog(
    items: List<DownloadCatalogItem>,
    filter: DownloadCenterFilter,
    selectedModel: ExactSamsungModel
): List<DownloadCatalogItem> {
    return when (filter) {
        DownloadCenterFilter.GALAXY_S9 -> items.filter { item ->
            item.compatibleModels.any { it.family == SupportedFamily.S9 } &&
                (item.compatibleModels.size >= 9 || selectedModel.family != SupportedFamily.S9 || selectedModel in item.compatibleModels)
        }
        DownloadCenterFilter.GALAXY_S9_PLUS -> items.filter { item ->
            item.compatibleModels.any { it.family == SupportedFamily.S9_PLUS } &&
                (item.compatibleModels.size >= 9 || selectedModel.family != SupportedFamily.S9_PLUS || selectedModel in item.compatibleModels)
        }
        DownloadCenterFilter.GALAXY_NOTE9 -> items.filter { item ->
            item.compatibleModels.any { it.family == SupportedFamily.NOTE9 } &&
                (item.compatibleModels.size >= 9 || selectedModel.family != SupportedFamily.NOTE9 || selectedModel in item.compatibleModels)
        }
        DownloadCenterFilter.EXTREME_SYNDICATE -> items.filter {
            it.category in setOf(
                DownloadCategory.EXTREME_SYNDICATE,
                DownloadCategory.BOOTSWAP,
                DownloadCategory.ROOT_INSTALLER,
                DownloadCategory.SUPERSU,
                DownloadCategory.FLASHFIRE,
                DownloadCategory.SYSTEM_VENDOR_ODM
            ) && (it.compatibleModels.size >= 9 || selectedModel in it.compatibleModels)
        }
        DownloadCenterFilter.COMBINATION_FIRMWARE -> items.filter {
            it.category == DownloadCategory.COMBINATION_FIRMWARE &&
                (it.compatibleModels.size >= 9 || selectedModel in it.compatibleModels)
        }
        DownloadCenterFilter.STOCK_FIRMWARE -> items.filter {
            it.category == DownloadCategory.STOCK_FIRMWARE &&
                (it.compatibleModels.size >= 9 || selectedModel in it.compatibleModels)
        }
        DownloadCenterFilter.ANDROID_OREO -> items.filter {
            (it.category == DownloadCategory.OREO_FIRMWARE || it.androidVersion.contains("8.1")) &&
                (it.compatibleModels.size >= 9 || selectedModel in it.compatibleModels)
        }
        DownloadCenterFilter.HEIMDALL_ARM64 -> items.filter {
            it.category == DownloadCategory.HEIMDALL_ARM64 || it.category == DownloadCategory.TOOLS_AND_DRIVERS
        }
        DownloadCenterFilter.DESCARGAS -> items.filter {
            it.transferStatus != DownloadTransferStatus.NOT_DOWNLOADED || it.directDownloadUrl != null
        }
        DownloadCenterFilter.VERIFICAR_ARCHIVOS -> items.filter {
            it.localFilePath != null || it.transferStatus == DownloadTransferStatus.COMPLETED
        }
    }
}
