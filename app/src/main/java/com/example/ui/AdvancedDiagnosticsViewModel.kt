package com.example.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.diagnostics.DeviceReadinessReportGenerator
import com.example.data.diagnostics.HeimdallDependencyChecker
import com.example.data.diagnostics.UsbOtgDiagnosticsManager
import com.example.data.local.AppDatabase
import com.example.data.local.OperationLogEntity
import com.example.data.local.WorkspaceManager
import com.example.domain.model.BridgeStatus
import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.DeviceReadinessReport
import com.example.domain.model.DownloadCatalogItem
import com.example.domain.model.HeimdallDependencyStatus
import com.example.domain.model.ImportedPackageRecord
import com.example.domain.model.LogSeverity
import com.example.domain.model.OperationLogItem
import com.example.domain.model.PackageVerificationReport
import com.example.domain.model.UsbCommunicationTestResult
import com.example.domain.model.UsbOtgDeviceInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AdvancedDiagnosticsUiState(
    val usbHostSupported: Boolean = false,
    val attachedUsbDevices: List<UsbOtgDeviceInfo> = emptyList(),
    val usbProbeResult: UsbCommunicationTestResult = UsbCommunicationTestResult(),
    val heimdallStatus: HeimdallDependencyStatus? = null,
    val readinessReport: DeviceReadinessReport? = null,
    val isRunningProbe: Boolean = false,
    val lastReportFilePath: String? = null,
    val snackbarMessage: String? = null
)

class AdvancedDiagnosticsViewModel(application: Application) : AndroidViewModel(application) {

    private val workspaceManager = WorkspaceManager(application)
    private val usbManager = UsbOtgDiagnosticsManager(application)
    private val heimdallChecker = HeimdallDependencyChecker(application, workspaceManager)
    private val logDao = AppDatabase.getInstance(application).operationLogDao()

    private val _uiState = MutableStateFlow(
        AdvancedDiagnosticsUiState(
            usbHostSupported = usbManager.isUsbHostSupported(),
            attachedUsbDevices = usbManager.scanAttachedUsbDevices(),
            heimdallStatus = heimdallChecker.inspect()
        )
    )
    val uiState: StateFlow<AdvancedDiagnosticsUiState> = _uiState.asStateFlow()

    private var usbReceiver: BroadcastReceiver? = null

    init {
        usbReceiver = runCatching {
            usbManager.registerUsbEventsReceiver {
                refreshUsbAndHeimdall()
            }
        }.getOrNull()
    }

    override fun onCleared() {
        super.onCleared()
        usbReceiver?.let { runCatching { getApplication<Application>().unregisterReceiver(it) } }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun refreshUsbAndHeimdall() {
        val attached = usbManager.scanAttachedUsbDevices()
        val heimdall = heimdallChecker.inspect()
        _uiState.update {
            it.copy(
                usbHostSupported = usbManager.isUsbHostSupported(),
                attachedUsbDevices = attached,
                heimdallStatus = heimdall
            )
        }
    }

    fun requestUsbPermission(deviceName: String) {
        val requested = usbManager.requestUsbPermission(deviceName)
        if (!requested) {
            _uiState.update { it.copy(snackbarMessage = "No se encontró el dispositivo USB especificado.") }
        }
    }

    fun runNonDestructiveUsbTest(
        activeDevice: DeviceDiagnostics,
        bridgeStatus: BridgeStatus,
        importedPackages: List<ImportedPackageRecord>,
        downloadedItems: List<DownloadCatalogItem>,
        packageReport: PackageVerificationReport?
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningProbe = true) }
            val probe = usbManager.runNonDestructiveUsbProbe()
            val attached = usbManager.scanAttachedUsbDevices()
            val heimdall = withContext(Dispatchers.IO) { heimdallChecker.inspect() }
            val report = DeviceReadinessReportGenerator.generate(
                activeDevice = activeDevice,
                bridgeStatus = bridgeStatus,
                usbDevices = attached,
                usbProbe = probe,
                heimdallStatus = heimdall,
                importedPackages = importedPackages,
                downloadedItems = downloadedItems,
                packageReport = packageReport
            )

            _uiState.update {
                it.copy(
                    isRunningProbe = false,
                    attachedUsbDevices = attached,
                    usbProbeResult = probe,
                    heimdallStatus = heimdall,
                    readinessReport = report,
                    snackbarMessage = probe.summaryMessage
                )
            }

            appendLog(
                severity = if (probe.passed) LogSeverity.SUCCESS else LogSeverity.WARNING,
                category = "USB_OTG_TEST",
                message = probe.summaryMessage,
                details = probe.technicalNotes.joinToString(" | ")
            )
        }
    }

    fun generateReadinessReport(
        activeDevice: DeviceDiagnostics,
        bridgeStatus: BridgeStatus,
        importedPackages: List<ImportedPackageRecord>,
        downloadedItems: List<DownloadCatalogItem>,
        packageReport: PackageVerificationReport?,
        saveToWorkspaceLogs: Boolean = true
    ) {
        viewModelScope.launch {
            val attached = usbManager.scanAttachedUsbDevices()
            val heimdall = withContext(Dispatchers.IO) { heimdallChecker.inspect() }
            val probe = _uiState.value.usbProbeResult
            val report = DeviceReadinessReportGenerator.generate(
                activeDevice = activeDevice,
                bridgeStatus = bridgeStatus,
                usbDevices = attached,
                usbProbe = probe,
                heimdallStatus = heimdall,
                importedPackages = importedPackages,
                downloadedItems = downloadedItems,
                packageReport = packageReport
            )

            var savedPath: String? = null
            if (saveToWorkspaceLogs) {
                val file = withContext(Dispatchers.IO) {
                    DeviceReadinessReportGenerator.saveTechnicalReportToLogs(
                        workspaceManager,
                        report,
                        probe,
                        heimdall
                    )
                }
                savedPath = file.absolutePath
                appendLog(
                    LogSeverity.INFO,
                    "READINESS_REPORT",
                    "Informe técnico generado: ${file.name}",
                    "USB_OK=${report.usbProbePassed}, Faltantes=${report.missingFiles.size}"
                )
            }

            _uiState.update {
                it.copy(
                    attachedUsbDevices = attached,
                    heimdallStatus = heimdall,
                    readinessReport = report,
                    lastReportFilePath = savedPath,
                    snackbarMessage = if (savedPath != null) "Informe técnico guardado en ExtremeRoot/Logs/." else null
                )
            }
        }
    }

    fun exportTechnicalReportToUri(uri: Uri) {
        val current = _uiState.value
        val report = current.readinessReport ?: return
        val heimdall = current.heimdallStatus ?: return
        val text = DeviceReadinessReportGenerator.formatTechnicalReportText(
            report = report,
            usbProbe = current.usbProbeResult,
            heimdallStatus = heimdall
        )
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(text.toByteArray(Charsets.UTF_8))
                    }
                }
            }
            _uiState.update {
                it.copy(
                    snackbarMessage = if (res.isSuccess) "Informe técnico exportado correctamente." else "Error exportando informe."
                )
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
