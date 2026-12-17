package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.downloads.CanonicalCatalogSeed
import com.example.data.downloads.DownloadCompatibilityChecker
import com.example.data.downloads.GitHubReleaseAssetInfo
import com.example.data.downloads.GitHubSearchFinding
import com.example.data.downloads.ResumableDownloader
import com.example.data.downloads.SourceSearchService
import com.example.data.local.AppDatabase
import com.example.data.local.DownloadItemEntity
import com.example.data.local.OperationLogEntity
import com.example.data.local.PackageRecordEntity
import com.example.data.local.SourceEntryEntity
import com.example.data.local.WorkspaceManager
import com.example.data.packages.PackageClassifier
import com.example.domain.model.ArtifactOriginKind
import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.DownloadCatalogItem
import com.example.domain.model.DownloadCategory
import com.example.domain.model.DownloadCenterFilter
import com.example.domain.model.DownloadTransferStatus
import com.example.domain.model.DownloadVerificationState
import com.example.domain.model.ExactSamsungModel
import com.example.domain.model.IntegrityStatus
import com.example.domain.model.LogSeverity
import com.example.domain.model.OperationLogItem
import com.example.domain.model.SourceEntry
import com.example.domain.model.SourceType
import com.example.domain.model.SupportedFamily
import com.example.domain.model.SyndicateStageRequirement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class DownloadCenterUiState(
    val activeFilter: DownloadCenterFilter = DownloadCenterFilter.EXTREME_SYNDICATE,
    val selectedExactModel: ExactSamsungModel = ExactSamsungModel.G965U,
    val catalogItems: List<DownloadCatalogItem> = emptyList(),
    val sources: List<SourceEntry> = emptyList(),
    val duplicateSourceUrls: List<String> = emptyList(),
    val searchQuery: String = "Extreme Syndicate sdm845",
    val searchResults: List<GitHubSearchFinding> = emptyList(),
    val inspectedRepoName: String = "",
    val inspectedReleases: List<GitHubReleaseAssetInfo> = emptyList(),
    val heimdallReleases: List<GitHubReleaseAssetInfo> = emptyList(),
    val isSearching: Boolean = false,
    val isCheckingSources: Boolean = false,
    val isLoadingHeimdall: Boolean = false,
    val availableStorageBytes: Long = 0L,
    val snackbarMessage: String? = null
)

class DownloadCenterViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val downloadDao = db.downloadDao()
    private val sourceDao = db.sourceDao()
    private val packageDao = db.packageDao()
    private val logDao = db.operationLogDao()

    private val workspaceManager = WorkspaceManager(application)
    private val searchService = SourceSearchService()
    private val downloader = ResumableDownloader(application, workspaceManager)

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val pauseFlags = ConcurrentHashMap<String, Boolean>()
    private val cancelFlags = ConcurrentHashMap<String, Boolean>()

    private val _activeFilter = MutableStateFlow(DownloadCenterFilter.EXTREME_SYNDICATE)
    private val _selectedModel = MutableStateFlow(ExactSamsungModel.G965U)
    private val _duplicateUrls = MutableStateFlow<List<String>>(emptyList())
    private val _searchQuery = MutableStateFlow("Extreme Syndicate sdm845")
    private val _searchResults = MutableStateFlow<List<GitHubSearchFinding>>(emptyList())
    private val _inspectedRepoName = MutableStateFlow("")
    private val _inspectedReleases = MutableStateFlow<List<GitHubReleaseAssetInfo>>(emptyList())
    private val _heimdallReleases = MutableStateFlow<List<GitHubReleaseAssetInfo>>(emptyList())
    private val _isSearching = MutableStateFlow(false)
    private val _isCheckingSources = MutableStateFlow(false)
    private val _isLoadingHeimdall = MutableStateFlow(false)
    private val _availableBytes = MutableStateFlow(downloader.getAvailableWorkspaceBytes())
    private val _snackbar = MutableStateFlow<String?>(null)

    private val catalogFlow = downloadDao.observeAll()
    private val sourcesFlow = sourceDao.observeAll()

    val uiState: StateFlow<DownloadCenterUiState> = combine(
        combine(_activeFilter, _selectedModel, catalogFlow, sourcesFlow, _duplicateUrls) {
                filter, model, cat, srcs, dups ->
            listOf(filter, model, cat, srcs, dups)
        },
        combine(_searchQuery, _searchResults, _inspectedRepoName, _inspectedReleases, _heimdallReleases) {
                q, res, repo, rels, heim ->
            listOf(q, res, repo, rels, heim)
        },
        combine(_isSearching, _isCheckingSources, _isLoadingHeimdall, _availableBytes, _snackbar) {
                searching, checking, heimLoad, bytes, snack ->
            listOf(searching, checking, heimLoad, bytes, snack)
        }
    ) { g1, g2, g3 ->
        @Suppress("UNCHECKED_CAST")
        val catEntities = g1[2] as List<DownloadItemEntity>
        @Suppress("UNCHECKED_CAST")
        val srcEntities = g1[3] as List<SourceEntryEntity>
        @Suppress("UNCHECKED_CAST")
        val dups = g1[4] as List<String>
        @Suppress("UNCHECKED_CAST")
        val searchRes = g2[1] as List<GitHubSearchFinding>
        @Suppress("UNCHECKED_CAST")
        val rels = g2[3] as List<GitHubReleaseAssetInfo>
        @Suppress("UNCHECKED_CAST")
        val heim = g2[4] as List<GitHubReleaseAssetInfo>

        DownloadCenterUiState(
            activeFilter = g1[0] as DownloadCenterFilter,
            selectedExactModel = g1[1] as ExactSamsungModel,
            catalogItems = catEntities.map { it.toDomain() },
            sources = srcEntities.map { it.toDomain() },
            duplicateSourceUrls = dups,
            searchQuery = g2[0] as String,
            searchResults = searchRes,
            inspectedRepoName = g2[2] as String,
            inspectedReleases = rels,
            heimdallReleases = heim,
            isSearching = g3[0] as Boolean,
            isCheckingSources = g3[1] as Boolean,
            isLoadingHeimdall = g3[2] as Boolean,
            availableStorageBytes = g3[3] as Long,
            snackbarMessage = g3[4] as String?
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DownloadCenterUiState(availableStorageBytes = downloader.getAvailableWorkspaceBytes())
    )

    init {
        viewModelScope.launch {
            workspaceManager.ensureDirectoryStructure()
            if (downloadDao.getAllOnce().isEmpty()) {
                downloadDao.upsertAll(CanonicalCatalogSeed.defaultCatalogItems().map {
                    DownloadItemEntity.fromDomain(it)
                })
            }
            if (sourceDao.getAllOnce().isEmpty()) {
                sourceDao.upsertAll(CanonicalCatalogSeed.defaultSources().map {
                    SourceEntryEntity.fromDomain(it)
                })
            }
        }
    }

    fun clearSnackbar() {
        _snackbar.value = null
    }

    fun syncSelectedModelWithDevice(diagnostics: DeviceDiagnostics) {
        val exact = ExactSamsungModel.fromModelCode(diagnostics.model)
        if (exact != null) {
            _selectedModel.value = exact
        }
    }

    fun selectFilter(filter: DownloadCenterFilter) {
        _activeFilter.value = filter
        when (filter) {
            DownloadCenterFilter.GALAXY_S9 -> {
                if (_selectedModel.value.family != SupportedFamily.S9) {
                    _selectedModel.value = ExactSamsungModel.G960U
                }
            }
            DownloadCenterFilter.GALAXY_S9_PLUS -> {
                if (_selectedModel.value.family != SupportedFamily.S9_PLUS) {
                    _selectedModel.value = ExactSamsungModel.G965U
                }
            }
            DownloadCenterFilter.GALAXY_NOTE9 -> {
                if (_selectedModel.value.family != SupportedFamily.NOTE9) {
                    _selectedModel.value = ExactSamsungModel.N960U
                }
            }
            DownloadCenterFilter.HEIMDALL_ARM64 -> {
                if (_heimdallReleases.value.isEmpty()) refreshHeimdallReleases()
            }
            else -> Unit
        }
    }

    fun selectExactModel(model: ExactSamsungModel) {
        _selectedModel.value = model
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun searchGitHub(query: String = _searchQuery.value) {
        viewModelScope.launch {
            _isSearching.value = true
            _searchQuery.value = query
            val res = searchService.searchGitHubRepositories(query)
            res.onSuccess { findings ->
                _searchResults.value = findings
                appendLog(
                    LogSeverity.INFO,
                    "BUSCADOR_GITHUB",
                    "Búsqueda en GitHub '$query': ${findings.size} repositorio(s) encontrados (sin verificación automática)."
                )
            }.onFailure { err ->
                _snackbar.value = "Error consultando GitHub: ${err.message}"
                appendLog(LogSeverity.WARNING, "BUSCADOR_GITHUB", "Error buscando '$query'", err.message.orEmpty())
            }
            _isSearching.value = false
        }
    }

    fun inspectRepoReleases(ownerRepo: String) {
        viewModelScope.launch {
            _isSearching.value = true
            _inspectedRepoName.value = ownerRepo
            searchService.fetchGitHubRepoReleases(ownerRepo)
                .onSuccess { assets ->
                    _inspectedReleases.value = assets
                    if (assets.isEmpty()) {
                        _snackbar.value = "$ownerRepo no tiene releases publicadas en GitHub."
                    }
                }
                .onFailure { err ->
                    _snackbar.value = err.message ?: "No se pudieron obtener releases."
                }
            _isSearching.value = false
        }
    }

    fun refreshHeimdallReleases() {
        viewModelScope.launch {
            _isLoadingHeimdall.value = true
            searchService.fetchGitHubRepoReleases("Benjamin-Dobell/Heimdall")
                .onSuccess { assets ->
                    _heimdallReleases.value = assets
                    appendLog(LogSeverity.INFO, "HEIMDALL", "Releases de Benjamin-Dobell/Heimdall actualizadas (${assets.size} entradas).")
                }
                .onFailure { err ->
                    _snackbar.value = "No se pudo consultar GitHub Heimdall: ${err.message}"
                }
            _isLoadingHeimdall.value = false
        }
    }

    fun addGitHubAssetToCatalog(
        asset: GitHubReleaseAssetInfo,
        repoName: String,
        category: DownloadCategory,
        targetModel: ExactSamsungModel?
    ) {
        viewModelScope.launch {
            val isExec = asset.name.lowercase().let { it.endsWith(".exe") || it.endsWith(".bat") }
            val newItem = DownloadCatalogItem(
                id = "gh_${repoName.hashCode().toUInt()}_${asset.name.hashCode().toUInt()}",
                name = "${asset.name} ($repoName ${asset.tagName})",
                compatibleModels = targetModel?.let { listOf(it) } ?: ExactSamsungModel.entries,
                category = category,
                version = asset.tagName.ifBlank { "GitHub Release" },
                androidVersion = if (category == DownloadCategory.HEIMDALL_ARM64) "ARM64 / Termux / PC" else "Según release",
                bootloaderRequirement = "Verificar compatibilidad antes de usar",
                sizeBytes = asset.sizeBytes,
                totalBytes = asset.sizeBytes,
                sourceName = "GitHub: $repoName",
                sourceUrl = "https://github.com/$repoName",
                directDownloadUrl = asset.downloadUrl,
                releaseDate = asset.publishedAt,
                publishedSha256 = asset.sha256Hint,
                originKind = ArtifactOriginKind.ORIGINAL,
                verificationState = when {
                    isExec -> DownloadVerificationState.QUARANTINED
                    asset.sha256Hint != null -> DownloadVerificationState.LINK_CHECKED
                    else -> DownloadVerificationState.UNVERIFIED
                },
                isUnknownExecutable = isExec
            )
            downloadDao.upsert(DownloadItemEntity.fromDomain(newItem))
            _snackbar.value = "Añadido al catálogo: ${asset.name}"
            appendLog(LogSeverity.INFO, "SOURCE_MANAGER", "Recurso GitHub añadido: ${asset.name} ($repoName)")
        }
    }

    fun addCustomSource(
        title: String,
        url: String,
        category: DownloadCategory,
        targetModel: ExactSamsungModel?,
        publishedSha256: String?
    ) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://")) {
            _snackbar.value = "Introduce una URL válida que comience por https:// o http://"
            return
        }
        viewModelScope.launch {
            val sourceEntry = SourceEntry(
                id = "user_src_${cleanUrl.hashCode().toUInt()}",
                title = title.trim().ifBlank { cleanUrl.substringAfter("://").substringBefore('/') },
                url = cleanUrl,
                sourceType = if (cleanUrl.contains("github.com", ignoreCase = true)) {
                    SourceType.GITHUB_REPO
                } else {
                    SourceType.USER_MIRROR
                },
                priorityRank = 3,
                provenanceNote = "Añadida manualmente por el usuario."
            )
            sourceDao.upsert(SourceEntryEntity.fromDomain(sourceEntry))

            val catalogItem = searchService.convertCustomUrlToCatalogItem(
                title = title,
                url = cleanUrl,
                category = category,
                models = targetModel?.let { listOf(it) } ?: ExactSamsungModel.entries,
                publishedSha256 = publishedSha256
            )
            downloadDao.upsert(DownloadItemEntity.fromDomain(catalogItem))
            appendLog(LogSeverity.INFO, "SOURCE_MANAGER", "Fuente añadida: ${sourceEntry.title}", cleanUrl)
            _snackbar.value = "Fuente añadida al Source Manager y catálogo."
            verifyAllSources()
        }
    }

    fun removeSource(sourceId: String) {
        viewModelScope.launch {
            sourceDao.deleteById(sourceId)
            appendLog(LogSeverity.INFO, "SOURCE_MANAGER", "Fuente eliminada ($sourceId).")
        }
    }

    fun verifyAllSources() {
        viewModelScope.launch {
            _isCheckingSources.value = true
            val current = sourceDao.getAllOnce().map { it.toDomain() }
            val report = searchService.verifyAllSources(current)
            sourceDao.upsertAll(report.updatedSources.map { SourceEntryEntity.fromDomain(it) })
            _duplicateUrls.value = report.duplicateUrls
            _snackbar.value = "Fuentes comprobadas: ${report.updatedSources.size} · Enlaces rotos: ${report.brokenCount}"
            appendLog(
                if (report.brokenCount == 0) LogSeverity.SUCCESS else LogSeverity.WARNING,
                "SOURCE_MANAGER",
                "Comprobación de enlaces completada (rotos=${report.brokenCount}, duplicados=${report.duplicateUrls.size})."
            )
            _isCheckingSources.value = false
        }
    }

    fun startOrResumeDownload(item: DownloadCatalogItem, activeDevice: DeviceDiagnostics) {
        val compat = DownloadCompatibilityChecker.checkItemCompatibility(item, _selectedModel.value, activeDevice)
        if (!compat.isAllowedToSelect) {
            _snackbar.value = compat.blockReason ?: "Archivo incompatible."
            viewModelScope.launch {
                appendLog(LogSeverity.SECURITY, "DESCARGA_BLOQUEADA", compat.blockReason ?: "Incompatible", item.name)
            }
            return
        }
        if (item.directDownloadUrl.isNullOrBlank()) {
            _snackbar.value = "Sin enlace directo verificable. Añade un enlace directo en Source Manager o importa vía USB OTG."
            return
        }
        if (activeJobs.containsKey(item.id)) return

        pauseFlags[item.id] = false
        cancelFlags[item.id] = false

        val job = viewModelScope.launch {
            downloadDao.upsert(
                DownloadItemEntity.fromDomain(
                    item.copy(transferStatus = DownloadTransferStatus.DOWNLOADING)
                )
            )
            appendLog(LogSeverity.INFO, "DESCARGA", "Iniciando/reanudando ${item.name}", item.directDownloadUrl)

            val result = downloader.downloadOrResume(
                item = item,
                selectedModel = _selectedModel.value,
                isCancelledOrPaused = {
                    (cancelFlags[item.id] == true) || (pauseFlags[item.id] == true)
                },
                isPauseRequested = { pauseFlags[item.id] == true },
                onProgress = { downloaded, total ->
                    viewModelScope.launch {
                        val current = downloadDao.getById(item.id)?.toDomain() ?: item
                        downloadDao.upsert(
                            DownloadItemEntity.fromDomain(
                                current.copy(
                                    transferStatus = DownloadTransferStatus.DOWNLOADING,
                                    downloadedBytes = downloaded,
                                    totalBytes = total
                                )
                            )
                        )
                    }
                }
            )
            downloadDao.upsert(DownloadItemEntity.fromDomain(result.updatedItem))
            _availableBytes.value = downloader.getAvailableWorkspaceBytes()
            _snackbar.value = result.message
            appendLog(
                severity = when (result.updatedItem.verificationState) {
                    DownloadVerificationState.VERIFIED -> LogSeverity.SUCCESS
                    DownloadVerificationState.CORRUPTED -> LogSeverity.ERROR
                    DownloadVerificationState.QUARANTINED -> LogSeverity.SECURITY
                    else -> LogSeverity.INFO
                },
                category = "DESCARGA",
                message = result.message,
                details = result.updatedItem.computedSha256?.let { "SHA-256: $it" }.orEmpty()
            )
            if (result.updatedItem.transferStatus == DownloadTransferStatus.COMPLETED &&
                result.updatedItem.localFilePath != null &&
                result.updatedItem.verificationState != DownloadVerificationState.CORRUPTED
            ) {
                registerCompletedDownloadInPackageRegistry(result.updatedItem)
            }
            activeJobs.remove(item.id)
        }
        activeJobs[item.id] = job
    }

    fun pauseDownload(itemId: String) {
        pauseFlags[itemId] = true
    }

    fun cancelDownload(itemId: String) {
        cancelFlags[itemId] = true
        activeJobs[itemId]?.cancel()
        activeJobs.remove(itemId)
        viewModelScope.launch {
            val current = downloadDao.getById(itemId)?.toDomain() ?: return@launch
            downloadDao.upsert(
                DownloadItemEntity.fromDomain(
                    current.copy(transferStatus = DownloadTransferStatus.CANCELLED, downloadedBytes = 0L)
                )
            )
            appendLog(LogSeverity.INFO, "DESCARGA", "Descarga cancelada: ${current.name}")
        }
    }

    fun importFromUsbOtg(uri: Uri, targetItem: DownloadCatalogItem, activeDevice: DeviceDiagnostics) {
        val compat = DownloadCompatibilityChecker.checkItemCompatibility(targetItem, _selectedModel.value, activeDevice)
        if (!compat.isAllowedToSelect) {
            _snackbar.value = compat.blockReason ?: "Archivo incompatible."
            return
        }
        viewModelScope.launch {
            val result = downloader.importFromUsbOtgOrUri(uri, targetItem, _selectedModel.value)
            downloadDao.upsert(DownloadItemEntity.fromDomain(result.updatedItem))
            _availableBytes.value = downloader.getAvailableWorkspaceBytes()
            _snackbar.value = result.message
            appendLog(LogSeverity.INFO, "USB_OTG", result.message, result.updatedItem.computedSha256.orEmpty())
            if (result.updatedItem.transferStatus == DownloadTransferStatus.COMPLETED &&
                result.updatedItem.verificationState != DownloadVerificationState.CORRUPTED
            ) {
                registerCompletedDownloadInPackageRegistry(result.updatedItem)
            }
        }
    }

    fun verifyDownloadedItem(item: DownloadCatalogItem) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { downloader.verifyExistingFile(item) }
            downloadDao.upsert(DownloadItemEntity.fromDomain(result.updatedItem))
            _snackbar.value = result.message
            appendLog(LogSeverity.INFO, "VERIFICACION_ARCHIVO", result.message)
        }
    }

    fun verifyAllDownloadedFiles() {
        viewModelScope.launch {
            val items = downloadDao.getAllOnce().map { it.toDomain() }
                .filter { it.localFilePath != null }
            if (items.isEmpty()) {
                _snackbar.value = "No hay archivos descargados localmente para verificar."
                return@launch
            }
            var verifiedCount = 0
            var corruptedCount = 0
            items.forEach { item ->
                val res = withContext(Dispatchers.IO) { downloader.verifyExistingFile(item) }
                downloadDao.upsert(DownloadItemEntity.fromDomain(res.updatedItem))
                if (res.updatedItem.verificationState == DownloadVerificationState.CORRUPTED) corruptedCount++
                else verifiedCount++
            }
            _snackbar.value = "Verificados: $verifiedCount · Corruptos: $corruptedCount"
            appendLog(
                if (corruptedCount == 0) LogSeverity.SUCCESS else LogSeverity.ERROR,
                "VERIFICACION_MASIVA",
                "Verificación completada: $verifiedCount archivo(s) íntegros, $corruptedCount corrupto(s)."
            )
        }
    }

    fun buildOriginalSyndicateStageMatrix(
        catalogItems: List<DownloadCatalogItem>,
        activeDevice: DeviceDiagnostics
    ): List<SyndicateStageRequirement> {
        val stageSpecs = listOf(
            Triple(5, "ETAPA 5 · Firmware Combination (mismo bit BL)", DownloadCategory.COMBINATION_FIRMWARE),
            Triple(6, "ETAPA 6 · Root Installer", DownloadCategory.ROOT_INSTALLER),
            Triple(7, "ETAPA 7 · BootSwap", DownloadCategory.BOOTSWAP),
            Triple(8, "ETAPA 8 · SuperSU + FlashFire (Oreo 8.1)", DownloadCategory.SUPERSU),
            Triple(9, "ETAPA 9 · System.img + Vendor.img + ODM_Root.zip", DownloadCategory.SYSTEM_VENDOR_ODM)
        )
        return stageSpecs.map { (stageNum, title, cat) ->
            val matching = catalogItems.filter { it.category == cat }
            val local = matching.filter { it.transferStatus == DownloadTransferStatus.COMPLETED }
            val verified = local.filter { it.verificationState == DownloadVerificationState.VERIFIED }
            val incompatible = matching.filter {
                !DownloadCompatibilityChecker.checkItemCompatibility(it, _selectedModel.value, activeDevice).isCompatible
            }
            SyndicateStageRequirement(
                stageNumber = stageNum,
                stageTitle = title,
                requiredCategory = cat,
                artifactDescription = when (cat) {
                    DownloadCategory.COMBINATION_FIRMWARE -> "Firmware de ingeniería Combination coincidente en modelo y bit binario."
                    DownloadCategory.ROOT_INSTALLER -> "Scripts/paquete Root Installer para inyección inicial por ADB."
                    DownloadCategory.BOOTSWAP -> "Paquete BootSwap del método Extreme Syndicate."
                    DownloadCategory.SUPERSU -> "APK/binario SuperSU y gestor FlashFire del procedimiento original."
                    else -> "Imágenes System, Vendor Android 8.1 Oreo y ODM_Root.zip."
                },
                expectedOriginKind = if (cat == DownloadCategory.COMBINATION_FIRMWARE || cat == DownloadCategory.SUPERSU) {
                    ArtifactOriginKind.ORIGINAL
                } else {
                    ArtifactOriginKind.MODIFIED
                },
                matchedLocalCount = local.size,
                verifiedCount = verified.size,
                incompatibleCount = incompatible.size
            )
        }
    }

    private suspend fun registerCompletedDownloadInPackageRegistry(item: DownloadCatalogItem) {
        val localPath = item.localFilePath ?: return
        val file = File(localPath)
        if (!file.exists()) return
        val ext = file.name.substringAfterLast('.', "").lowercase()
        val header = ByteArray(minOf(64L, file.length()).toInt())
        runCatching { file.inputStream().use { it.read(header) } }
        val classification = PackageClassifier.classify(file.name, ext, header)
        val relPath = runCatching { file.relativeTo(workspaceManager.rootDir).path }.getOrDefault(file.name)
        val entity = PackageRecordEntity(
            fileName = file.name,
            extension = ext,
            sha256 = item.computedSha256.orEmpty(),
            sizeBytes = file.length(),
            targetFamilyName = (item.compatibleModels.firstOrNull()?.family ?: classification.targetFamily)?.name,
            modelTag = item.compatibleModels.firstOrNull()?.modelCode ?: classification.modelTag,
            detectedBootloaderBit = item.requiredBootloaderBit ?: classification.detectedBootloaderBit,
            componentTypeName = classification.componentType.name,
            integrityStatusName = when (item.verificationState) {
                DownloadVerificationState.VERIFIED -> IntegrityStatus.VERIFIED.name
                DownloadVerificationState.QUARANTINED -> IntegrityStatus.QUARANTINED.name
                else -> IntegrityStatus.WARNING.name
            },
            integrityDetail = "Origen: ${item.sourceName} · ${item.verificationState.labelEs}",
            localRelativePath = relPath,
            isExecutableQuarantined = item.isUnknownExecutable,
            userApprovedExecution = false,
            importedAtMillis = System.currentTimeMillis()
        )
        packageDao.insert(entity)
    }

    private suspend fun appendLog(
        severity: LogSeverity,
        category: String,
        message: String,
        details: String = ""
    ) {
        val logItem = OperationLogItem(
            timestampMillis = System.currentTimeMillis(),
            severity = severity,
            category = category,
            message = message,
            details = details
        )
        logDao.insert(OperationLogEntity.fromDomain(logItem))
        withContext(Dispatchers.IO) {
            workspaceManager.appendLogLine(logItem)
        }
    }
}
