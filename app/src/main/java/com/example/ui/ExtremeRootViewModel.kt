package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.bridge.BridgeClient
import com.example.data.diagnostics.LocalDeviceInspector
import com.example.data.diagnostics.RootVerifier
import com.example.data.local.AppDatabase
import com.example.data.local.BridgePreferencesRepository
import com.example.data.local.OperationLogEntity
import com.example.data.local.PackageRecordEntity
import com.example.data.local.WorkspaceDirectorySummary
import com.example.data.local.WorkspaceManager
import com.example.data.packages.ArchiveExtractor
import com.example.data.packages.ExtremeSyndicateEngine
import com.example.domain.model.BridgeConfig
import com.example.domain.model.BridgeStatus
import com.example.domain.model.CompatibilityClassification
import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.FlashConfirmationRequest
import com.example.domain.model.ImportedPackageRecord
import com.example.domain.model.IntegrityStatus
import com.example.domain.model.LogSeverity
import com.example.domain.model.OperationLogItem
import com.example.domain.model.PackageVerificationReport
import com.example.domain.model.ProcedureStage
import com.example.domain.model.RootVerificationResult
import com.example.domain.model.StageState
import com.example.domain.model.StageStatus
import com.example.domain.model.SupportedFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ExtremeRootUiState(
    val diagnostics: DeviceDiagnostics = DeviceDiagnostics(),
    val selectedTargetFamily: SupportedFamily? = null,
    val bridgeConfig: BridgeConfig = BridgeConfig(),
    val bridgeStatus: BridgeStatus = BridgeStatus(),
    val workspaceSummary: WorkspaceDirectorySummary? = null,
    val importedPackages: List<ImportedPackageRecord> = emptyList(),
    val verificationReport: PackageVerificationReport? = null,
    val stages: List<StageState> = ProcedureStage.entries.map { StageState(stage = it) },
    val activeConfirmation: FlashConfirmationRequest? = null,
    val isFlashingInProgress: Boolean = false,
    val isImportingPackages: Boolean = false,
    val isRunningDiagnostic: Boolean = false,
    val isVerifyingRoot: Boolean = false,
    val rootVerification: RootVerificationResult? = null,
    val logs: List<OperationLogItem> = emptyList(),
    val statusBannerMessage: String = "Esperando diagnóstico.",
    val snackbarMessage: String? = null
)

class ExtremeRootViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val packageDao = db.packageDao()
    private val logDao = db.operationLogDao()
    private val bridgePrefs = BridgePreferencesRepository(application)
    private val workspaceManager = WorkspaceManager(application)
    private val localInspector = LocalDeviceInspector(application)
    private val archiveExtractor = ArchiveExtractor(application, workspaceManager)
    private val syndicateEngine = ExtremeSyndicateEngine()
    private val rootVerifier = RootVerifier(application)
    private val bridgeClient = BridgeClient()

    private val _diagnostics = MutableStateFlow(DeviceDiagnostics())
    private val _selectedFamily = MutableStateFlow<SupportedFamily?>(null)
    private val _bridgeStatus = MutableStateFlow(BridgeStatus())
    private val _workspaceSummary = MutableStateFlow(workspaceManager.getSummary())
    private val _stages = MutableStateFlow(ProcedureStage.entries.map { StageState(stage = it) })
    private val _activeConfirmation = MutableStateFlow<FlashConfirmationRequest?>(null)
    private val _isFlashing = MutableStateFlow(false)
    private val _isImporting = MutableStateFlow(false)
    private val _isDiagnosing = MutableStateFlow(false)
    private val _isVerifyingRoot = MutableStateFlow(false)
    private val _rootVerification = MutableStateFlow<RootVerificationResult?>(null)
    private val _statusBanner = MutableStateFlow("Esperando diagnóstico.")
    private val _snackbar = MutableStateFlow<String?>(null)

    private val packagesFlow = packageDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val logsFlow = logDao.observeLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val bridgeConfigFlow = bridgePrefs.configFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BridgeConfig())

    val uiState: StateFlow<ExtremeRootUiState> = combine(
        combine(_diagnostics, _selectedFamily, bridgeConfigFlow, _bridgeStatus, _workspaceSummary) {
                diag, fam, bConf, bStat, ws ->
            listOf(diag, fam, bConf, bStat, ws)
        },
        combine(packagesFlow, _stages, _activeConfirmation, _isFlashing, _isImporting) {
                pkgs, stg, conf, flash, imp ->
            listOf(pkgs, stg, conf, flash, imp)
        },
        combine(_isDiagnosing, _isVerifyingRoot, _rootVerification, logsFlow, _statusBanner) {
                diagBusy, rootBusy, rootRes, logs, banner ->
            listOf(diagBusy, rootBusy, rootRes, logs, banner)
        },
        _snackbar
    ) { g1, g2, g3, snack ->
        val diag = g1[0] as DeviceDiagnostics
        val fam = g1[1] as SupportedFamily?
        val bConf = g1[2] as BridgeConfig
        val bStat = g1[3] as BridgeStatus
        val ws = g1[4] as WorkspaceDirectorySummary
        @Suppress("UNCHECKED_CAST")
        val pkgEntities = g2[0] as List<PackageRecordEntity>
        val pkgs = pkgEntities.map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val stages = g2[1] as List<StageState>
        val conf = g2[2] as FlashConfirmationRequest?
        val flashing = g2[3] as Boolean
        val importing = g2[4] as Boolean
        val diagBusy = g3[0] as Boolean
        val rootBusy = g3[1] as Boolean
        val rootRes = g3[2] as RootVerificationResult?
        @Suppress("UNCHECKED_CAST")
        val logEntities = g3[3] as List<OperationLogEntity>
        val banner = g3[4] as String

        val report = syndicateEngine.analyzePackages(pkgs, diag, fam)
        ExtremeRootUiState(
            diagnostics = diag,
            selectedTargetFamily = fam ?: diag.detectedFamily,
            bridgeConfig = bConf,
            bridgeStatus = bStat,
            workspaceSummary = ws,
            importedPackages = pkgs,
            verificationReport = report,
            stages = stages,
            activeConfirmation = conf,
            isFlashingInProgress = flashing,
            isImportingPackages = importing,
            isRunningDiagnostic = diagBusy,
            isVerifyingRoot = rootBusy,
            rootVerification = rootRes,
            logs = logEntities.map { it.toDomain() },
            statusBannerMessage = banner,
            snackbarMessage = snack
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ExtremeRootUiState(workspaceSummary = workspaceManager.getSummary())
    )

    init {
        viewModelScope.launch {
            workspaceManager.ensureDirectoryStructure()
            appendLog(
                LogSeverity.INFO,
                "SISTEMA",
                "Extreme Root Manager iniciado",
                "Espacio de trabajo: ${workspaceManager.rootDir.absolutePath}"
            )
            detectDevice(preferBridge = false)
        }
    }

    fun clearSnackbar() {
        _snackbar.value = null
    }

    fun selectTargetFamily(family: SupportedFamily) {
        _selectedFamily.value = family
        viewModelScope.launch {
            appendLog(LogSeverity.INFO, "PERFIL", "Perfil de trabajo seleccionado: ${family.displayName}")
        }
    }

    fun detectDevice(preferBridge: Boolean = true) {
        viewModelScope.launch {
            _isDiagnosing.value = true
            _statusBanner.value = "Analizando hardware, propiedades y bootloader..."
            try {
                val bConfig = bridgeConfigFlow.value
                var bStatus = _bridgeStatus.value
                if (preferBridge && bConfig.authToken.isNotBlank()) {
                    val previousConnected = bStatus.isConnected
                    bStatus = bridgeClient.fetchStatus(bConfig)
                    _bridgeStatus.value = bStatus
                    if (previousConnected && !bStatus.isConnected) {
                        appendLog(
                            LogSeverity.SECURITY,
                            "USB/BRIDGE",
                            "Desconexión detectada con ExtremeRoot Bridge",
                            bStatus.lastError.orEmpty()
                        )
                    }
                }

                val adbDevice = bStatus.connectedAdbDevices.firstOrNull()
                val diag = withContext(Dispatchers.IO) {
                    if (adbDevice != null) {
                        localInspector.buildFromBridgeAdb(adbDevice, bStatus)
                    } else {
                        localInspector.inspectLocalDevice()
                    }
                }
                _diagnostics.value = diag
                if (diag.detectedFamily != null) {
                    _selectedFamily.value = diag.detectedFamily
                }

                _statusBanner.value = "${diag.compatibility.labelEs} · ${diag.model}"
                updateStage(
                    ProcedureStage.STAGE_1_DIAGNOSTIC,
                    if (diag.isCompatibleForAutomation) StageStatus.COMPLETED else StageStatus.BLOCKED,
                    "${diag.compatibility.labelEs}: ${diag.compatibilityReasons.firstOrNull().orEmpty()}"
                )
                appendLog(
                    severity = when (diag.compatibility) {
                        CompatibilityClassification.COMPATIBLE -> LogSeverity.SUCCESS
                        CompatibilityClassification.PARTIAL -> LogSeverity.WARNING
                        CompatibilityClassification.UNVERIFIED -> LogSeverity.INFO
                        CompatibilityClassification.INCOMPATIBLE -> LogSeverity.SECURITY
                    },
                    category = "DIAGNOSTICO",
                    message = "Modelo=${diag.model}, SoC=${diag.boardPlatform}, BL=${diag.bootloaderRevision}, Estado=${diag.compatibility.labelEs}",
                    details = diag.compatibilityReasons.joinToString(" | ")
                )
            } finally {
                _isDiagnosing.value = false
            }
        }
    }

    fun saveAndTestBridge(config: BridgeConfig) {
        viewModelScope.launch {
            bridgePrefs.saveConfig(config)
            _statusBanner.value = "Conectando con ExtremeRoot Bridge (${config.effectiveHost}:${config.port})..."
            val status = bridgeClient.fetchStatus(config)
            _bridgeStatus.value = status
            if (status.isConnected) {
                appendLog(
                    LogSeverity.SUCCESS,
                    "BRIDGE",
                    "Conectado a ExtremeRoot Bridge v${status.bridgeVersion} en ${status.windowsHostName}",
                    "ADB=${status.adbAvailable}, Drivers=${status.samsungDriversInstalled}, Odin=${status.odinDetected}, DownloadMode=${status.downloadModeDetected}"
                )
                _snackbar.value = "Bridge conectado (${status.windowsHostName})"
                detectDevice(preferBridge = true)
            } else {
                appendLog(
                    LogSeverity.ERROR,
                    "BRIDGE",
                    "Fallo de conexión con ExtremeRoot Bridge",
                    status.lastError.orEmpty()
                )
                _snackbar.value = status.lastError ?: "No se pudo conectar con Bridge PC"
            }
        }
    }

    fun importPackages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImporting.value = true
            _statusBanner.value = "Importando y calculando SHA-256..."
            var importedCount = 0
            try {
                val activeFam = _diagnostics.value.detectedFamily ?: _selectedFamily.value
                uris.forEach { uri ->
                    runCatching {
                        val outcome = archiveExtractor.importFromUri(uri, activeFam)
                        outcome.records.forEach { rec ->
                            packageDao.insert(PackageRecordEntity.fromDomain(rec))
                            importedCount++
                            appendLog(
                                severity = if (rec.isExecutableQuarantined) LogSeverity.SECURITY
                                else if (rec.integrityStatus == IntegrityStatus.CORRUPTED) LogSeverity.ERROR
                                else LogSeverity.SUCCESS,
                                category = "IMPORTACION",
                                message = "${rec.fileName} -> ${rec.componentType.displayName} (${rec.targetFamily?.folderName ?: "Común"})",
                                details = "SHA256=${rec.sha256.take(16)}... · ${rec.integrityDetail}"
                            )
                        }
                        outcome.notes.forEach { note ->
                            appendLog(LogSeverity.INFO, "PAQUETE", note)
                        }
                    }.onFailure { err ->
                        appendLog(LogSeverity.ERROR, "IMPORTACION", "Error importando archivo", err.message.orEmpty())
                    }
                }
                _workspaceSummary.value = workspaceManager.getSummary()
                verifyAllImportedPackages()
                _snackbar.value = "Se importaron $importedCount archivo(s) al repositorio ExtremeRoot/."
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun approveQuarantinedExecutable(record: ImportedPackageRecord) {
        viewModelScope.launch {
            packageDao.updateExecutionApproval(
                id = record.id,
                approved = true,
                statusName = IntegrityStatus.VERIFIED.name
            )
            appendLog(
                LogSeverity.SECURITY,
                "CUARENTENA",
                "Usuario aprobó manualmente ${record.fileName}",
                "SHA256=${record.sha256}"
            )
        }
    }

    fun deletePackage(record: ImportedPackageRecord) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                workspaceManager.deleteFileIfInsideWorkspace(record.localRelativePath)
            }
            packageDao.deleteById(record.id)
            _workspaceSummary.value = workspaceManager.getSummary()
            appendLog(LogSeverity.INFO, "PAQUETE", "Archivo eliminado: ${record.fileName}")
        }
    }

    fun verifyAllImportedPackages() {
        viewModelScope.launch {
            val pkgs = packageDao.getAllOnce().map { it.toDomain() }
            val report = syndicateEngine.analyzePackages(pkgs, _diagnostics.value, _selectedFamily.value)
            val missingCount = report.missingRequiredComponents.size
            val status = when {
                report.incompatibleModelFiles.isNotEmpty() || report.revisionMismatches.isNotEmpty() ->
                    StageStatus.BLOCKED
                missingCount == 0 -> StageStatus.COMPLETED
                else -> StageStatus.READY
            }
            val msg = buildString {
                if (missingCount == 0) append("Todos los 9 componentes Extreme Syndicate están presentes.")
                else append("Faltan $missingCount componente(s): ${report.missingRequiredComponents.joinToString { it.displayName }}.")
                if (report.incompatibleModelFiles.isNotEmpty()) {
                    append(" Bloqueo: ${report.incompatibleModelFiles.size} archivo(s) de otro modelo.")
                }
                if (report.revisionMismatches.isNotEmpty()) {
                    append(" Revisión bootloader incompatible en ${report.revisionMismatches.size} archivo(s).")
                }
            }
            updateStage(ProcedureStage.STAGE_2_PACKAGE_CHECK, status, msg)
            _statusBanner.value = msg
            appendLog(
                if (status == StageStatus.COMPLETED) LogSeverity.SUCCESS else LogSeverity.WARNING,
                "VERIFICACION",
                msg
            )
        }
    }

    fun prepareRootEnvironment() {
        viewModelScope.launch {
            // Runs Stages 1, 2, 3 (diagnostic + package check + real backup)
            detectDevice(preferBridge = true)
            verifyAllImportedPackages()
            executeStage(ProcedureStage.STAGE_3_BACKUP)
        }
    }

    fun requestStageExecution(stage: ProcedureStage) {
        viewModelScope.launch {
            if (_isFlashing.value) {
                _snackbar.value = "Hay un flasheo en curso. No se permite interrumpir la operación."
                return@launch
            }

            val diag = _diagnostics.value
            val pkgs = packageDao.getAllOnce().map { it.toDomain() }
            val report = syndicateEngine.analyzePackages(pkgs, diag, _selectedFamily.value)

            // Safety gate 1: Compatibility check
            if (stage.stageNumber >= 4 && !diag.isCompatibleForAutomation) {
                val reason = "Operación bloqueada en ${stage.titleEs}: dispositivo ${diag.compatibility.labelEs}."
                updateStage(stage, StageStatus.BLOCKED, reason)
                appendLog(LogSeverity.SECURITY, "SEGURIDAD", reason)
                _snackbar.value = reason
                return@launch
            }

            // Safety gate 2: Battery check before flashing/preparation
            if (stage.stageNumber >= 4 && diag.batteryPercent in 0 until 30) {
                val reason = "Batería insuficiente (${diag.batteryPercent}%). Se requiere >= 30% (recomendado 50%) para continuar."
                updateStage(stage, StageStatus.BLOCKED, reason)
                appendLog(LogSeverity.SECURITY, "BATERIA", reason)
                _snackbar.value = reason
                return@launch
            }

            // Safety gate 3: Cross-model / bootloader mismatch guard & firmware analyzer check
            val firmwareCheck = com.example.data.diagnostics.FirmwarePackageAnalyzer.analyzeAll(
                activeDevice = diag,
                importedPackages = pkgs,
                downloadedItems = emptyList()
            )
            val incompatibleFirmware = firmwareCheck.filter { !it.matchesDetectedModel || !it.bootloaderCompatible }
            if (stage.stageNumber >= 5 && (report.incompatibleModelFiles.isNotEmpty() || report.revisionMismatches.isNotEmpty() || incompatibleFirmware.isNotEmpty())) {
                val reason = "Bloqueo anti-rollback / firmware incompatible: " +
                    (incompatibleFirmware.firstOrNull()?.compatibilityVerdict
                        ?: "existen archivos de otro modelo o bit de bootloader incompatible.")
                updateStage(stage, StageStatus.BLOCKED, reason)
                appendLog(LogSeverity.SECURITY, "SEGURIDAD", reason)
                _snackbar.value = reason
                return@launch
            }

            // Safety gate 4: Strict complete-package verification before flashing stages (Objective 12)
            if (stage.requiresFlashConfirmation && !report.isReadyForProcedure) {
                val missingList = report.missingRequiredComponents.joinToString { it.displayName }
                val reason = if (missingList.isNotBlank()) {
                    "Flasheo bloqueado hasta verificar el paquete completo Extreme Syndicate. Faltan: $missingList."
                } else {
                    "Flasheo bloqueado: verifica primero la compatibilidad completa del paquete y revisión de bootloader en Etapa 2."
                }
                updateStage(stage, StageStatus.BLOCKED, reason)
                appendLog(LogSeverity.SECURITY, "ETAPA_${stage.stageNumber}", reason)
                _snackbar.value = reason
                return@launch
            }

            // Safety gate 5: Required component check
            val reqComp = stage.requiredComponent
            if (reqComp != null) {
                val item = report.checklist.firstOrNull { it.componentType == reqComp }
                if (item == null || !item.isPresent || !item.isRevisionCompatible) {
                    val reason = "Falta componente válido o compatible: ${reqComp.displayName}."
                    updateStage(stage, StageStatus.BLOCKED, reason)
                    appendLog(LogSeverity.WARNING, "ETAPA_${stage.stageNumber}", reason)
                    _snackbar.value = reason
                    return@launch
                }
            }

            // Safety gate 6: Explicit user confirmation modal before any flashing stage
            if (stage.requiresFlashConfirmation) {
                val filesForStage = stageFilesFor(stage, pkgs, diag.detectedFamily)
                updateStage(stage, StageStatus.AWAITING_CONFIRMATION, "Esperando confirmación explícita del usuario.")
                _activeConfirmation.value = FlashConfirmationRequest(
                    stage = stage,
                    targetModel = diag.model,
                    bootloaderRevision = diag.bootloaderRevision,
                    filesToProcess = filesForStage,
                    warningMessage = "ATENCIÓN: Esta etapa modifica particiones del dispositivo (${diag.model}, bootloader ${diag.bootloaderRevision}). " +
                        "El método Extreme Syndicate provocará pérdida total de datos (/data). No desconectes el cable USB ni interrumpas el flasheo una vez iniciado."
                )
                return@launch
            }

            executeStage(stage)
        }
    }

    fun confirmAndExecutePendingFlash() {
        val request = _activeConfirmation.value ?: return
        _activeConfirmation.value = null
        viewModelScope.launch {
            appendLog(
                LogSeverity.SECURITY,
                "CONFIRMACION",
                "Usuario confirmó explícitamente ${request.stage.titleEs} para ${request.targetModel}",
                "Archivos: ${request.filesToProcess.joinToString { "${it.fileName} (${it.sha256.take(12)})" }}"
            )
            executeStage(request.stage, confirmedByUser = true)
        }
    }

    fun dismissPendingFlash() {
        val request = _activeConfirmation.value ?: return
        _activeConfirmation.value = null
        viewModelScope.launch {
            updateStage(request.stage, StageStatus.READY, "Confirmación cancelada por el usuario antes de iniciar flasheo.")
            appendLog(LogSeverity.INFO, "CONFIRMACION", "Operación cancelada por el usuario antes de flashear (${request.stage.titleEs}).")
        }
    }

    private suspend fun executeStage(stage: ProcedureStage, confirmedByUser: Boolean = false) {
        updateStage(stage, StageStatus.RUNNING, "Ejecutando ${stage.titleEs}...")
        when (stage) {
            ProcedureStage.STAGE_1_DIAGNOSTIC -> detectDevice(preferBridge = true)
            ProcedureStage.STAGE_2_PACKAGE_CHECK -> verifyAllImportedPackages()
            ProcedureStage.STAGE_3_BACKUP -> {
                val diag = _diagnostics.value
                var bridgeBackupNote = ""
                val bConfig = bridgeConfigFlow.value
                val bStatus = _bridgeStatus.value
                if (bStatus.isConnected && bStatus.connectedAdbDevices.isNotEmpty()) {
                    val serial = bStatus.connectedAdbDevices.first().serial
                    val res = bridgeClient.runRemoteBackup(bConfig, serial)
                    bridgeBackupNote = if (res.success) {
                        "Respaldo ADB en PC: ${res.message}\n${res.output}"
                    } else {
                        "Nota Bridge: ${res.message}"
                    }
                }
                val file = withContext(Dispatchers.IO) {
                    workspaceManager.createDiagnosticBackup(diag, bridgeBackupNote)
                }
                _workspaceSummary.value = workspaceManager.getSummary()
                updateStage(stage, StageStatus.COMPLETED, "Respaldo guardado en ${file.name}")
                appendLog(LogSeverity.SUCCESS, "RESPALDO", "Copia de seguridad creada: ${file.name}", bridgeBackupNote)
            }
            ProcedureStage.STAGE_4_FLASH_TOOLS,
            ProcedureStage.STAGE_5_COMBINATION,
            ProcedureStage.STAGE_6_ROOT_INSTALLER,
            ProcedureStage.STAGE_7_BOOTSWAP,
            ProcedureStage.STAGE_8_OREO_COMPONENTS,
            ProcedureStage.STAGE_9_SYSTEM_VENDOR_ODM -> {
                val bConfig = bridgeConfigFlow.value
                val status = bridgeClient.fetchStatus(bConfig)
                _bridgeStatus.value = status
                if (!status.isConnected) {
                    val msg = "Se requiere conexión activa con ExtremeRoot Bridge (PC Windows) para ejecutar ${stage.titleEs}."
                    updateStage(stage, StageStatus.BLOCKED, msg)
                    appendLog(LogSeverity.SECURITY, "BRIDGE", msg)
                    _snackbar.value = msg
                    return
                }

                // Never interrupt an active flash!
                val isFlashingStage = stage.requiresFlashConfirmation
                if (isFlashingStage) _isFlashing.value = true
                try {
                    val diag = _diagnostics.value
                    val pkgs = packageDao.getAllOnce().map { it.toDomain() }
                    val files = stageFilesFor(stage, pkgs, diag.detectedFamily)
                    val serial = status.connectedAdbDevices.firstOrNull()?.serial.orEmpty()

                    // Sync verified files to Windows ExtremeRoot Bridge if present locally
                    for (pkg in files) {
                        val localFile = workspaceManager.resolveWorkspaceFile(pkg.localRelativePath)
                        if (localFile != null) {
                            val folder = pkg.targetFamily?.folderName ?: when (pkg.componentType) {
                                com.example.domain.model.SyndicateComponentType.ODIN_TOOLS -> "Odin"
                                com.example.domain.model.SyndicateComponentType.DRIVER_PACKAGE -> "Drivers"
                                else -> "Logs"
                            }
                            val upRes = bridgeClient.uploadFileToBridge(bConfig, localFile, folder, pkg.sha256)
                            if (!upRes.success) {
                                val failMsg = "Error sincronizando ${pkg.fileName} hacia Bridge PC: ${upRes.message}"
                                updateStage(stage, StageStatus.FAILED, failMsg)
                                appendLog(LogSeverity.ERROR, "SYNC", failMsg)
                                return
                            }
                        }
                    }

                    val execRes = bridgeClient.executeStageOnBridge(
                        config = bConfig,
                        stageNumber = stage.stageNumber,
                        serial = serial,
                        model = diag.model,
                        bootloader = diag.bootloaderRevision,
                        relativeFilePaths = files.map { it.localRelativePath },
                        confirmedByUser = confirmedByUser
                    )

                    if (execRes.success) {
                        updateStage(stage, StageStatus.COMPLETED, execRes.message)
                        appendLog(LogSeverity.SUCCESS, "ETAPA_${stage.stageNumber}", execRes.message, execRes.output)
                    } else {
                        updateStage(stage, StageStatus.BLOCKED, execRes.message)
                        appendLog(LogSeverity.WARNING, "ETAPA_${stage.stageNumber}", execRes.message, execRes.output)
                    }
                } finally {
                    _isFlashing.value = false
                }
            }
            ProcedureStage.STAGE_10_VERIFICATION -> verifyRootStatus()
        }
    }

    fun verifyRootStatus() {
        viewModelScope.launch {
            _isVerifyingRoot.value = true
            _statusBanner.value = "Verificando acceso root real, SuperSU y estado de particiones..."
            try {
                val bConfig = bridgeConfigFlow.value
                val bStatus = _bridgeStatus.value
                val serial = bStatus.connectedAdbDevices.firstOrNull()?.serial

                val remoteResult = if (bStatus.isConnected && !serial.isNullOrBlank()) {
                    bridgeClient.verifyRootViaBridge(bConfig, serial)
                } else null

                val result = remoteResult ?: rootVerifier.verifyLocal()
                _rootVerification.value = result
                val stageStatus = if (result.uidZeroConfirmed) StageStatus.COMPLETED else StageStatus.READY
                updateStage(
                    ProcedureStage.STAGE_10_VERIFICATION,
                    stageStatus,
                    "${result.status.labelEs} · ${result.privilegeCheckOutput}"
                )
                _statusBanner.value = result.status.labelEs
                appendLog(
                    if (result.uidZeroConfirmed) LogSeverity.SUCCESS else LogSeverity.INFO,
                    "VERIFICACION_ROOT",
                    result.status.labelEs,
                    "suFound=${result.suBinaryFound}, superSU=${result.superSuInstalled}, cmd=${result.privilegeCheckOutput}"
                )
            } finally {
                _isVerifyingRoot.value = false
            }
        }
    }

    fun exportLogsToUri(uri: Uri) {
        viewModelScope.launch {
            val allLogs = logDao.getAllOnce().map { it.toDomain() }
            val text = workspaceManager.formatLogsForExport(allLogs)
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(text.toByteArray(Charsets.UTF_8))
                    }
                }
            }
            if (result.isSuccess) {
                _snackbar.value = "Registros exportados correctamente (${allLogs.size} entradas)."
                appendLog(LogSeverity.INFO, "REGISTROS", "Archivo de registros exportado por el usuario.")
            } else {
                _snackbar.value = "No se pudieron exportar los registros."
            }
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            logDao.clearAll()
            appendLog(LogSeverity.INFO, "SISTEMA", "Historial de interfaz reiniciado (archivos en ExtremeRoot/Logs/ conservados).")
        }
    }

    private fun stageFilesFor(
        stage: ProcedureStage,
        pkgs: List<ImportedPackageRecord>,
        family: SupportedFamily?
    ): List<ImportedPackageRecord> {
        val targetTypes = when (stage) {
            ProcedureStage.STAGE_4_FLASH_TOOLS -> listOf(
                com.example.domain.model.SyndicateComponentType.ODIN_TOOLS,
                com.example.domain.model.SyndicateComponentType.DRIVER_PACKAGE
            )
            ProcedureStage.STAGE_5_COMBINATION -> listOf(com.example.domain.model.SyndicateComponentType.COMBINATION_FIRMWARE)
            ProcedureStage.STAGE_6_ROOT_INSTALLER -> listOf(com.example.domain.model.SyndicateComponentType.ROOT_INSTALLER)
            ProcedureStage.STAGE_7_BOOTSWAP -> listOf(com.example.domain.model.SyndicateComponentType.BOOTSWAP)
            ProcedureStage.STAGE_8_OREO_COMPONENTS -> listOf(
                com.example.domain.model.SyndicateComponentType.SUPERSU,
                com.example.domain.model.SyndicateComponentType.FLASHFIRE
            )
            ProcedureStage.STAGE_9_SYSTEM_VENDOR_ODM -> listOf(
                com.example.domain.model.SyndicateComponentType.SYSTEM_IMAGE,
                com.example.domain.model.SyndicateComponentType.VENDOR_IMAGE,
                com.example.domain.model.SyndicateComponentType.ODM_ROOT
            )
            else -> emptyList()
        }
        return pkgs.filter { rec ->
            rec.componentType in targetTypes &&
                rec.integrityStatus != IntegrityStatus.CORRUPTED &&
                (family == null || rec.targetFamily == null || rec.targetFamily == family ||
                    rec.componentType == com.example.domain.model.SyndicateComponentType.ODIN_TOOLS)
        }
    }

    private fun updateStage(stage: ProcedureStage, status: StageStatus, detail: String) {
        _stages.update { list ->
            list.map { item ->
                if (item.stage == stage) {
                    item.copy(status = status, detailMessage = detail, lastUpdatedMillis = System.currentTimeMillis())
                } else {
                    item
                }
            }
        }
    }

    private suspend fun appendLog(
        severity: LogSeverity,
        category: String,
        message: String,
        details: String = ""
    ) {
        val item = OperationLogItem(
            timestampMillis = System.currentTimeMillis(),
            severity = severity,
            category = category,
            message = message,
            details = details
        )
        logDao.insert(OperationLogEntity.fromDomain(item))
        withContext(Dispatchers.IO) {
            workspaceManager.appendLogLine(item)
        }
    }
}
