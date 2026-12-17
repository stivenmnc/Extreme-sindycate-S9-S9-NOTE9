package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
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
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.downloads.GitHubReleaseAssetInfo
import com.example.domain.model.ArtifactOriginKind
import com.example.domain.model.DownloadCategory
import com.example.domain.model.ExactSamsungModel
import com.example.domain.model.LinkHealthStatus
import com.example.domain.model.SyndicateStageRequirement
import com.example.ui.DownloadCenterUiState
import com.example.ui.components.TechStatusPill
import com.example.ui.components.TelemetryRow
import com.example.ui.components.formatBytes
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.DarkSlate
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusCompatible
import com.example.ui.theme.StatusCompatibleBg
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusNeutral
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg

@Composable
fun GitHubAutoSearchPanel(
    state: DownloadCenterUiState,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onInspectRepo: (String) -> Unit,
    onAddAssetToCatalog: (GitHubReleaseAssetInfo, String, DownloadCategory, ExactSamsungModel?) -> Unit
) {
    val uriHandler = LocalUriHandler.current

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, BorderSlate)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Buscador automático de fuentes (GitHub / Documentación)",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Consulta repositorios reales en GitHub. Los resultados se muestran como referencias sin verificación hasta comprobar hash y compatibilidad.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onQueryChange,
                    label = { Text("Buscar (Heimdall, BootSwap, SM-G965U...)") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dc_search_input")
                )
                Button(
                    onClick = { onSearch(state.searchQuery) },
                    enabled = !state.isSearching,
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("dc_search_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricBlue,
                        contentColor = ObsidianBlack
                    )
                ) {
                    if (state.isSearching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ObsidianBlack)
                    } else {
                        Icon(imageVector = Icons.Filled.Search, contentDescription = "Buscar")
                    }
                }
            }

            if (state.searchResults.isNotEmpty()) {
                state.searchResults.take(5).forEach { repo ->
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = repo.fullName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ElectricBlueBright,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "★ ${repo.stars}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusWarning
                                )
                            }
                            Text(
                                text = repo.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onInspectRepo(repo.fullName) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Ver Releases")
                                }
                                OutlinedButton(
                                    onClick = { runCatching { uriHandler.openUri(repo.htmlUrl) } },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.OpenInBrowser, contentDescription = "Abrir en navegador", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Abrir GitHub")
                                }
                            }
                        }
                    }
                }
            }

            if (state.inspectedReleases.isNotEmpty()) {
                Text(
                    text = "Releases en ${state.inspectedRepoName}:",
                    style = MaterialTheme.typography.titleSmall,
                    color = ElectricBlue
                )
                state.inspectedReleases.take(6).forEach { asset ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = DarkSlate,
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(asset.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${asset.tagName} · ${asset.publishedAt} · ${if (asset.sizeBytes > 0) formatBytes(asset.sizeBytes) else "Código fuente"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val cat = if (state.inspectedRepoName.contains("Heimdall", ignoreCase = true)) {
                                        DownloadCategory.HEIMDALL_ARM64
                                    } else {
                                        DownloadCategory.TOOLS_AND_DRIVERS
                                    }
                                    onAddAssetToCatalog(asset, state.inspectedRepoName, cat, state.selectedExactModel)
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Añadir")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceManagerPanel(
    state: DownloadCenterUiState,
    onAddSource: (String, String, DownloadCategory, ExactSamsungModel?, String?) -> Unit,
    onRemoveSource: (String) -> Unit,
    onVerifyAllSources: () -> Unit
) {
    var titleInput by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }
    var shaInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(DownloadCategory.COMBINATION_FIRMWARE) }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SOURCE MANAGER",
                    style = MaterialTheme.typography.titleMedium,
                    color = ElectricBlueBright
                )
                OutlinedButton(
                    onClick = onVerifyAllSources,
                    enabled = !state.isCheckingSources,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("source_verify_all_button")
                ) {
                    if (state.isCheckingSources) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = "Comprobar fuentes", modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.size(6.dp))
                    Text("Comprobar enlaces")
                }
            }

            if (state.duplicateSourceUrls.isNotEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = StatusWarningBg,
                    border = BorderStroke(1.dp, StatusWarning)
                ) {
                    Text(
                        text = "Enlaces duplicados detectados: ${state.duplicateSourceUrls.joinToString()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusWarning,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            OutlinedTextField(
                value = titleInput,
                onValueChange = { titleInput = it },
                label = { Text("Nombre del paquete o fuente") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("source_title_input")
            )
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                label = { Text("URL directa HTTPS/HTTP o repositorio GitHub") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("source_url_input")
            )
            OutlinedTextField(
                value = shaInput,
                onValueChange = { shaInput = it },
                label = { Text("SHA-256 publicado (opcional, 64 hex)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("source_sha_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    DownloadCategory.COMBINATION_FIRMWARE,
                    DownloadCategory.STOCK_FIRMWARE,
                    DownloadCategory.OREO_FIRMWARE,
                    DownloadCategory.EXTREME_SYNDICATE,
                    DownloadCategory.BOOTSWAP,
                    DownloadCategory.HEIMDALL_ARM64
                ).forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.labelEs) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue.copy(alpha = 0.2f),
                            selectedLabelColor = ElectricBlue
                        )
                    )
                }
            }

            Button(
                onClick = {
                    onAddSource(titleInput, urlInput, selectedCategory, state.selectedExactModel, shaInput.ifBlank { null })
                    titleInput = ""
                    urlInput = ""
                    shaInput = ""
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("source_add_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = ObsidianBlack)
            ) {
                Icon(Icons.Filled.AddLink, contentDescription = "Añadir fuente")
                Spacer(Modifier.size(6.dp))
                Text("Añadir URL al catálogo (${state.selectedExactModel.modelCode})", fontWeight = FontWeight.Bold)
            }

            state.sources.forEach { src ->
                val (healthColor, healthBg) = when (src.linkHealth) {
                    LinkHealthStatus.ONLINE -> StatusCompatible to StatusCompatibleBg
                    LinkHealthStatus.REDIRECT -> ElectricBlue to DarkSlate
                    LinkHealthStatus.BROKEN -> StatusError to StatusErrorBg
                    LinkHealthStatus.UNCHECKED -> StatusNeutral to DarkSlate
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = DarkSlate,
                    border = BorderStroke(1.dp, BorderSlate)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(src.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = src.url,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = ElectricBlue
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TechStatusPill(
                                    label = src.linkHealth.labelEs + (src.httpStatusCode?.let { " ($it)" } ?: ""),
                                    accentColor = healthColor,
                                    backgroundColor = healthBg
                                )
                                TechStatusPill(
                                    label = "Prioridad ${src.priorityRank} · ${src.sourceType.labelEs}",
                                    accentColor = StatusNeutral,
                                    backgroundColor = ObsidianBlack
                                )
                            }
                        }
                        if (!src.isBuiltIn) {
                            IconButton(onClick = { onRemoveSource(src.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Eliminar fuente ${src.title}")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HeimdallPackSection(
    state: DownloadCenterUiState,
    onRefreshHeimdall: () -> Unit,
    onAddAsset: (GitHubReleaseAssetInfo) -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f))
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Terminal, contentDescription = "Heimdall ARM64", tint = ElectricBlue)
                    Text("HEIMDALL DOWNLOAD PACK (ARM64)", style = MaterialTheme.typography.titleLarge)
                }
                OutlinedButton(
                    onClick = onRefreshHeimdall,
                    enabled = !state.isLoadingHeimdall,
                    modifier = Modifier.height(48.dp)
                ) {
                    if (state.isLoadingHeimdall) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = "Actualizar releases Heimdall", modifier = Modifier.size(16.dp))
                    }
                }
            }

            TelemetryRow("Repositorio oficial", "github.com/Benjamin-Dobell/Heimdall", monoValue = true)
            TelemetryRow("Compatibilidad USB", "Samsung Download Mode VID 04E8 / PID 685D (protocolo Loke/Odin)")
            TelemetryRow("Dependencias ARM64", "libusb, zlib, cmake, clang, ninja, git (vía Termux)")
            TelemetryRow("Seguridad", "No se descargan binarios no verificados ni se ejecutan scripts automáticamente")

            Surface(
                shape = MaterialTheme.shapes.small,
                color = DarkSlate,
                border = BorderStroke(1.dp, BorderSlate)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Instrucciones manuales de compilación en Termux (ARM64):",
                        style = MaterialTheme.typography.titleSmall,
                        color = ElectricBlueBright
                    )
                    Text(
                        text = "pkg update && pkg install git cmake clang libusb termux-api\n" +
                            "git clone https://github.com/Benjamin-Dobell/Heimdall.git\n" +
                            "mkdir Heimdall/build && cd Heimdall/build\n" +
                            "cmake -DDISABLE_FRONTEND=ON -DCMAKE_BUILD_TYPE=Release ..\n" +
                            "make -j$(nproc)\n" +
                            "# Uso USB OTG en Android sin root: termux-usb -r -e ./bin/heimdall /dev/bus/usb/...",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (state.heimdallReleases.isNotEmpty()) {
                Text("Releases oficiales detectadas en GitHub:", style = MaterialTheme.typography.titleSmall)
                state.heimdallReleases.forEach { asset ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = DarkSlate,
                        border = BorderStroke(1.dp, BorderSlate)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(asset.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "Tag: ${asset.tagName} · Fecha: ${asset.publishedAt}" +
                                        (asset.sha256Hint?.let { " · SHA256: ${it.take(12)}..." } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { onAddAsset(asset) },
                                modifier = Modifier.height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = ObsidianBlack)
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = "Añadir release", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Preparar")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExtremeSyndicateOriginalSection(
    stageMatrix: List<SyndicateStageRequirement>,
    selectedModel: ExactSamsungModel
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "EXTREME SYNDICATE ORIGINAL · ${selectedModel.modelCode}",
                style = MaterialTheme.typography.titleLarge,
                color = ElectricBlueBright
            )
            Text(
                text = "Ficha técnica por etapas. Nunca se fabrican archivos faltantes; diferencia claramente originales, modificados, verificados, sin verificar e incompatibles.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            stageMatrix.forEach { req ->
                val statusOk = req.matchedLocalCount > 0 && req.incompatibleCount == 0
                val (color, bg, icon) = when {
                    req.incompatibleCount > 0 -> Triple(StatusError, StatusErrorBg, Icons.Filled.Error)
                    req.verifiedCount > 0 -> Triple(StatusCompatible, StatusCompatibleBg, Icons.Filled.CheckCircle)
                    req.matchedLocalCount > 0 -> Triple(StatusWarning, StatusWarningBg, Icons.Filled.Warning)
                    else -> Triple(StatusError, StatusErrorBg, Icons.Filled.Warning)
                }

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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = req.stageTitle,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            TechStatusPill(
                                label = req.expectedOriginKind.labelEs,
                                accentColor = if (req.expectedOriginKind == ArtifactOriginKind.ORIGINAL) ElectricBlue else StatusWarning,
                                backgroundColor = ObsidianBlack
                            )
                        }
                        Text(
                            text = req.artifactDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TechStatusPill(
                            label = if (statusOk) {
                                "Disponible (${req.matchedLocalCount}) · Verificados: ${req.verifiedCount}"
                            } else if (req.incompatibleCount > 0) {
                                "Archivo incompatible detectado (${req.incompatibleCount})"
                            } else {
                                "Faltante · Importa o añade fuente oficial"
                            },
                            accentColor = color,
                            backgroundColor = bg,
                            icon = icon
                        )
                    }
                }
            }
        }
    }
}
