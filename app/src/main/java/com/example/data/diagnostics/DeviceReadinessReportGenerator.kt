package com.example.data.diagnostics

import com.example.data.local.WorkspaceManager
import com.example.domain.model.BridgeStatus
import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.DeviceReadinessReport
import com.example.domain.model.DownloadCatalogItem
import com.example.domain.model.HeimdallDependencyStatus
import com.example.domain.model.ImportedPackageRecord
import com.example.domain.model.PackageVerificationReport
import com.example.domain.model.UsbCommunicationTestResult
import com.example.domain.model.UsbOtgDeviceInfo
import com.example.domain.model.UsbSamsungMode
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DeviceReadinessReportGenerator {

    fun generate(
        activeDevice: DeviceDiagnostics,
        bridgeStatus: BridgeStatus,
        usbDevices: List<UsbOtgDeviceInfo>,
        usbProbe: UsbCommunicationTestResult,
        heimdallStatus: HeimdallDependencyStatus,
        importedPackages: List<ImportedPackageRecord>,
        downloadedItems: List<DownloadCatalogItem>,
        packageReport: PackageVerificationReport?
    ): DeviceReadinessReport {
        val firmwareAnalyses = FirmwarePackageAnalyzer.analyzeAll(
            activeDevice = activeDevice,
            importedPackages = importedPackages,
            downloadedItems = downloadedItems
        )

        val samsungUsb = usbDevices.firstOrNull { it.isSamsungVendor } ?: usbDevices.firstOrNull()

        val detectedModelText = buildString {
            append("${activeDevice.marketingName} (${activeDevice.model})")
            if (samsungUsb != null) {
                append(" · USB ${samsungUsb.vidPidHex} (${samsungUsb.productName})")
            }
        }

        val firmwareText = buildString {
            append("Instalado: Android ${activeDevice.androidVersion} · Compilación ${activeDevice.buildNumber} · Banda base ${activeDevice.baseband}")
            if (firmwareAnalyses.isNotEmpty()) {
                append(" | Analizados ${firmwareAnalyses.size} archivo(s) Combination/Stock.")
            }
        }

        val bootloaderText = "${activeDevice.bootloaderRevision} (Bit binario: ${activeDevice.bootloaderBinaryBit ?: "Desconocido"}) · ${activeDevice.compatibility.labelEs}"

        val usbStatusText = when {
            samsungUsb == null && bridgeStatus.isConnected ->
                "Sin USB OTG directo; conectado vía ExtremeRoot Bridge PC (${bridgeStatus.windowsHostName})."
            samsungUsb == null ->
                "No se detectan dispositivos USB OTG conectados."
            usbProbe.executed && usbProbe.passed ->
                "Verificado (${samsungUsb.vidPidHex} · ${usbProbe.descriptorBytesRead}B descriptores, ${usbProbe.claimableInterfaceCount} interfaces)."
            samsungUsb.hasPermission ->
                "Detectado ${samsungUsb.vidPidHex} (${samsungUsb.samsungMode.labelEs}); ejecuta prueba no destructiva."
            else ->
                "Detectado ${samsungUsb.vidPidHex} (${samsungUsb.samsungMode.labelEs}); falta permiso USB OTG."
        }

        val otgDownloadMode = usbDevices.any { it.samsungMode == UsbSamsungMode.DOWNLOAD_MODE }
        val downloadModeText = when {
            otgDownloadMode ->
                "Detectado por USB OTG (04E8:685D). Nota: detectar Download Mode no garantiza que Heimdall pueda flashear desde Android sin libusb/termux-usb."
            bridgeStatus.downloadModeDetected ->
                "Detectado por Windows Bridge (${bridgeStatus.downloadModeDevices.joinToString()})."
            else ->
                "Download Mode no detectado actualmente."
        }

        val pkgCompatText = when {
            packageReport == null -> "Sin evaluación de paquete."
            packageReport.incompatibleModelFiles.isNotEmpty() ->
                "BLOQUEADO: ${packageReport.incompatibleModelFiles.size} archivo(s) de modelo incompatible."
            packageReport.revisionMismatches.isNotEmpty() ->
                "BLOQUEADO: ${packageReport.revisionMismatches.size} archivo(s) con bit de bootloader incompatible."
            packageReport.isReadyForProcedure ->
                "Todos los componentes Extreme Syndicate alineados con ${activeDevice.model}."
            else ->
                "Parcial: faltan ${packageReport.missingRequiredComponents.size} componente(s) requerido(s)."
        }

        val missingFiles = packageReport?.missingRequiredComponents?.map { it.displayName }
            ?: listOf("Ejecuta verificación de paquetes Extreme Syndicate")

        val availableOps = mutableListOf<String>()
        availableOps.add("Diagnóstico de hardware, bootloader y compatibilidad (no destructivo)")
        availableOps.add("Verificación SHA-256 / MD5 de paquetes Combination, Stock y Extreme Syndicate")
        availableOps.add("Respaldo de metadatos y propiedades en ExtremeRoot/Backups/")
        availableOps.add("Descarga reanudable e importación USB OTG en Download Center 2.0")
        if (usbDevices.isNotEmpty()) {
            availableOps.add("Prueba de comunicación USB OTG no destructiva (lectura de descriptores)")
        }
        if (heimdallStatus.termuxInstalled) {
            availableOps.add("Alternativa OTG sin PC (2.º Android anfitrión): termux-usb + Heimdall ARM64 para detect/print-pit y flasheo de .img descomprimidos (requiere validar protocolo Loke en sdm845)")
        }
        if (bridgeStatus.isConnected) {
            availableOps.add("Respaldo ADB remoto y flasheo asistido Odin en PC Windows (con confirmación)")
        }

        val incompatibleOps = mutableListOf<String>()
        incompatibleOps.add("Autoflasheo desde el propio teléfono sin anfitrión externo (PC o segundo Android por USB OTG)")
        incompatibleOps.add("Ejecución nativa de Odin3.exe, scripts .bat (Root_Installer.bat) o drivers .exe/.inf de Windows dentro de Android")
        incompatibleOps.add("Flasheo directo con Heimdall de paquetes .tar.md5 o imágenes comprimidas .lz4 sin descomprimir ni mapear al PIT")
        incompatibleOps.add("Degradación de bootloader por debajo del bit e-fuse U${activeDevice.bootloaderBinaryBit ?: "?"}")
        if (!heimdallStatus.canFlashDirectlyFromAndroid) {
            incompatibleOps.add("Flasheo directo con Heimdall desde Android (${heimdallStatus.blockingReasons.firstOrNull() ?: "faltan dependencias ARM64/libusb"})")
        }
        if (!activeDevice.isCompatibleForAutomation) {
            incompatibleOps.add("Automatización Extreme Syndicate (dispositivo clasificado como ${activeDevice.compatibility.labelEs})")
        }
        if (firmwareAnalyses.any { !it.matchesDetectedModel || !it.bootloaderCompatible }) {
            incompatibleOps.add("Flasheo de paquetes marcados como incompatibles en modelo o bootloader")
        }

        return DeviceReadinessReport(
            detectedModel = detectedModelText,
            firmwareSummary = firmwareText,
            bootloaderSummary = bootloaderText,
            usbStatusSummary = usbStatusText,
            downloadModeSummary = downloadModeText,
            heimdallStatusSummary = heimdallStatus.readinessSummary,
            packageCompatibilitySummary = pkgCompatText,
            missingFiles = missingFiles,
            availableOperations = availableOps,
            incompatibleOperations = incompatibleOps,
            firmwareAnalyses = firmwareAnalyses,
            usbProbePassed = usbProbe.passed || (bridgeStatus.isConnected && bridgeStatus.adbAvailable),
            generatedAtMillis = System.currentTimeMillis()
        )
    }

    fun formatTechnicalReportText(
        report: DeviceReadinessReport,
        usbProbe: UsbCommunicationTestResult,
        heimdallStatus: HeimdallDependencyStatus
    ): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        return buildString {
            appendLine("============================================================")
            appendLine("EXTREME ROOT MANAGER 3.0 — DEVICE READINESS REPORT")
            appendLine("Generado: ${fmt.format(Date(report.generatedAtMillis))}")
            appendLine("============================================================")
            appendLine("1. Modelo detectado: ${report.detectedModel}")
            appendLine("2. Firmware: ${report.firmwareSummary}")
            appendLine("3. Bootloader: ${report.bootloaderSummary}")
            appendLine("4. Estado USB: ${report.usbStatusSummary}")
            appendLine("5. Estado Download Mode: ${report.downloadModeSummary}")
            appendLine("6. Estado Heimdall ARM64: ${report.heimdallStatusSummary}")
            appendLine("   - ABI soportadas: ${heimdallStatus.supportedAbis.joinToString()}")
            appendLine("   - Termux instalado: ${heimdallStatus.termuxInstalled}")
            appendLine("   - Binario heimdall: ${heimdallStatus.heimdallBinaryPath ?: "No encontrado"}")
            appendLine("   - libusb-1.0.so: ${heimdallStatus.libUsbPath ?: "No encontrada"}")
            appendLine("7. Compatibilidad del paquete: ${report.packageCompatibilitySummary}")
            appendLine()
            appendLine("8. Archivos faltantes:")
            report.missingFiles.forEach { appendLine("   - $it") }
            appendLine()
            appendLine("9. Prueba de comunicación USB no destructiva:")
            appendLine("   - Ejecutada: ${usbProbe.executed} | Aprobada: ${usbProbe.passed} | Sin escritura: ${usbProbe.nonDestructiveConfirmed}")
            appendLine("   - Resultado: ${usbProbe.summaryMessage}")
            usbProbe.technicalNotes.forEach { appendLine("   * $it") }
            appendLine()
            appendLine("10. Análisis de archivos Combination / Stock:")
            if (report.firmwareAnalyses.isEmpty()) {
                appendLine("   - No hay archivos Combination o Stock importados/descargados.")
            } else {
                report.firmwareAnalyses.forEach { fw ->
                    appendLine("   - ${fw.fileName} [${fw.firmwareKind.labelEs}]")
                    appendLine("     Modelo=${fw.parsedModel ?: "?"} | BL=${fw.parsedBootloaderRevision ?: "?"} (U${fw.parsedBootloaderBit ?: "?"}) | ${fw.compatibilityVerdict}")
                }
            }
            appendLine()
            appendLine("11. Operaciones disponibles:")
            report.availableOperations.forEach { appendLine("   + $it") }
            appendLine()
            appendLine("12. Operaciones NO compatibles desde Android / bloqueadas:")
            report.incompatibleOperations.forEach { appendLine("   ! $it") }
            appendLine()
            appendLine("13. Nota técnica Android + Heimdall + OTG sin PC:")
            appendLine("   - Requiere un segundo teléfono Android anfitrión con Termux + termux-usb.")
            appendLine("   - Heimdall exige extraer .tar.md5 y descomprimir .img.lz4 antes de flashear.")
            appendLine("   - En Snapdragon sdm845, Odin 3.13.1+ en PC sigue siendo la ruta de mayor compatibilidad para Combination y BootSwap.")
        }
    }

    fun saveTechnicalReportToLogs(
        workspaceManager: WorkspaceManager,
        report: DeviceReadinessReport,
        usbProbe: UsbCommunicationTestResult,
        heimdallStatus: HeimdallDependencyStatus
    ): File {
        workspaceManager.ensureDirectoryStructure()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(File(workspaceManager.rootDir, "Logs"), "readiness_report_$stamp.txt")
        file.writeText(formatTechnicalReportText(report, usbProbe, heimdallStatus))
        return file
    }
}
