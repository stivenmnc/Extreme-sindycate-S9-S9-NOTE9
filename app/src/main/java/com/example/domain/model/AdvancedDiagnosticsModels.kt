package com.example.domain.model

enum class UsbSamsungMode(val labelEs: String) {
    DOWNLOAD_MODE("Samsung Download Mode (Odin / Loke)"),
    ADB_MTP_COMPOSITE("Samsung MTP + ADB"),
    ADB_MODEM("Samsung ADB / Modem"),
    SERIAL_BOOTLOADER("Samsung Bootloader / Serial"),
    OTHER_SAMSUNG("Dispositivo USB Samsung"),
    NON_SAMSUNG("Dispositivo USB no Samsung"),
    NONE("Sin dispositivo USB OTG conectado")
}

data class UsbEndpointSummary(
    val interfaceId: Int,
    val interfaceClass: Int,
    val interfaceSubclass: Int,
    val interfaceProtocol: Int,
    val hasBulkIn: Boolean,
    val hasBulkOut: Boolean
)

data class UsbOtgDeviceInfo(
    val deviceName: String,
    val vendorId: Int,
    val productId: Int,
    val manufacturerName: String,
    val productName: String,
    val serialNumber: String,
    val isSamsungVendor: Boolean,
    val samsungMode: UsbSamsungMode,
    val hasPermission: Boolean,
    val interfaceCount: Int,
    val interfaces: List<UsbEndpointSummary>,
    val termuxUsbCommand: String = ""
) {
    val vidPidHex: String
        get() = String.format("%04X:%04X", vendorId, productId)
}

data class UsbCommunicationTestResult(
    val executed: Boolean = false,
    val passed: Boolean = false,
    val nonDestructiveConfirmed: Boolean = true,
    val descriptorBytesRead: Int = 0,
    val claimableInterfaceCount: Int = 0,
    val bulkEndpointsReady: Boolean = false,
    val downloadModeDetected: Boolean = false,
    val lokeHandshakeAttempted: Boolean = false,
    val lokeHandshakeVerified: Boolean = false,
    val lokeResponseText: String = "",
    val usbFileDescriptor: Int? = null,
    val heimdallDirectFlashGuaranteed: Boolean = false,
    val summaryMessage: String = "Prueba USB no destructiva aún no ejecutada.",
    val technicalNotes: List<String> = emptyList(),
    val timestampMillis: Long = 0L
)

enum class AnalyzedFirmwareKind(val labelEs: String) {
    COMBINATION("Combination Firmware"),
    STOCK_AP("Stock AP"),
    STOCK_BL("Stock Bootloader (BL)"),
    STOCK_CP("Stock Modem (CP)"),
    STOCK_CSC("Stock CSC"),
    STOCK_ARCHIVE("Paquete Stock Firmware"),
    EXTREME_SYNDICATE("Extreme Syndicate"),
    LZ4_IMAGE("Imagen comprimida .lz4"),
    UNKNOWN("Desconocido")
}

data class FirmwareAnalysisItem(
    val fileName: String,
    val firmwareKind: AnalyzedFirmwareKind,
    val parsedModel: String?,
    val parsedBootloaderRevision: String?,
    val parsedBootloaderBit: Int?,
    val androidHint: String,
    val matchesDetectedModel: Boolean,
    val bootloaderCompatible: Boolean,
    val compatibilityVerdict: String,
    val sha256: String
)

data class HeimdallDependencyStatus(
    val isArm64Device: Boolean,
    val supportedAbis: List<String>,
    val usbHostSupported: Boolean,
    val termuxInstalled: Boolean,
    val termuxApiInstalled: Boolean = false,
    val ndkNativeBinaryBundled: Boolean = false,
    val heimdallBinaryFound: Boolean,
    val heimdallBinaryPath: String?,
    val libUsbFound: Boolean,
    val libUsbPath: String?,
    val heimdallExecutionVerified: Boolean = false,
    val heimdallVersionOutput: String = "No ejecutado",
    val heimdallPackDownloaded: Boolean,
    val canFlashDirectlyFromAndroid: Boolean,
    val licenseComplianceNotes: List<String> = emptyList(),
    val blockingReasons: List<String>,
    val readinessSummary: String
)

enum class StageAndroidSupportLevel(val labelEs: String) {
    ANDROID_ONLY("100% en Android"),
    ANDROID_HOST_OTG_EXPERIMENTAL("2.º Android OTG + Termux (experimental) o PC"),
    WINDOWS_BRIDGE_REQUIRED("Requiere PC Windows / Odin"),
    POST_ROOT_ANDROID("En Android tras Combination/Root")
}

data class StageAndroidFeasibility(
    val stageNumber: Int,
    val stageTitle: String,
    val supportLevel: StageAndroidSupportLevel,
    val explanationEs: String
)

data class DeviceReadinessReport(
    val detectedModel: String,
    val firmwareSummary: String,
    val bootloaderSummary: String,
    val usbStatusSummary: String,
    val downloadModeSummary: String,
    val heimdallStatusSummary: String,
    val packageCompatibilitySummary: String,
    val missingFiles: List<String>,
    val availableOperations: List<String>,
    val incompatibleOperations: List<String>,
    val stageAndroidFeasibility: List<StageAndroidFeasibility> = emptyList(),
    val firmwareAnalyses: List<FirmwareAnalysisItem>,
    val usbProbePassed: Boolean,
    val generatedAtMillis: Long = System.currentTimeMillis()
)
