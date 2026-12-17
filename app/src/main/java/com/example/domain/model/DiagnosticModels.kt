package com.example.domain.model

enum class CompatibilityClassification(val labelEs: String) {
    COMPATIBLE("Compatible"),
    PARTIAL("Compatibilidad parcial"),
    UNVERIFIED("Compatibilidad no comprobada"),
    INCOMPATIBLE("Incompatibilidad confirmada")
}

enum class SupportTier(val labelEs: String) {
    DOCUMENTED_FULL("Compatibilidad documentada (requisitos completos)"),
    DOCUMENTED_PARTIAL("Compatibilidad documentada parcial"),
    EXPERIMENTAL("Compatibilidad experimental / no comprobada"),
    CONFIRMED_INCOMPATIBLE("Incompatibilidad confirmada"),
    UNVERIFIED_INPUT("Sin lectura de hardware suficiente")
}

enum class ConnectionMode(val labelEs: String) {
    LOCAL_DEVICE("Dispositivo local"),
    ADB_BRIDGE("ADB vía Bridge PC"),
    DOWNLOAD_MODE("Modo Download (Odin)"),
    DISCONNECTED("Sin conexión")
}

enum class DiagnosticSource(val labelEs: String) {
    LOCAL("Lectura local del sistema"),
    ADB_BRIDGE("ADB remoto (ExtremeRoot Bridge)"),
    NONE("Sin datos")
}

data class SyndicateArchitectureStep(
    val component: String,
    val roleEs: String,
    val limitationEs: String
)

data class OriginalSourceReference(
    val title: String,
    val url: String,
    val descriptionEs: String
)

data class SyndicateTechnicalGuidance(
    val supportTier: SupportTier = SupportTier.UNVERIFIED_INPUT,
    val documentedCombinationPattern: String = "",
    val documentedBootSwapPattern: String = "",
    val bootloaderDiagnosisSummary: String = "",
    val bootloaderRevisionMatrix: List<String> = emptyList(),
    val classificationLegend: List<String> = emptyList(),
    val methodLimitations: List<String> = emptyList(),
    val heimdallOtgFeasibleParts: List<String> = emptyList(),
    val heimdallOtgBlockers: List<String> = emptyList(),
    val architectureSteps: List<SyndicateArchitectureStep> = emptyList(),
    val officialSources: List<OriginalSourceReference> = emptyList()
)

data class DeviceDiagnostics(
    val model: String = "Desconocido",
    val marketingName: String = "Samsung Galaxy",
    val manufacturer: String = "Desconocido",
    val processor: String = "Desconocido",
    val boardPlatform: String = "Desconocido",
    val hardwareAbis: String = "Desconocido",
    val androidVersion: String = "Desconocido",
    val sdkInt: Int = 0,
    val oneUiVersion: String = "No detectada",
    val buildNumber: String = "Desconocido",
    val baseband: String = "Desconocida",
    val bootloaderRevision: String = "Desconocida",
    val bootloaderBinaryBit: Int? = null,
    val adbConnectionState: String = "No conectado",
    val downloadModeState: String = "No detectado",
    val availableStorageBytes: Long = 0L,
    val totalStorageBytes: Long = 0L,
    val batteryPercent: Int = -1,
    val isCharging: Boolean = false,
    val diagnosticSource: DiagnosticSource = DiagnosticSource.NONE,
    val connectionMode: ConnectionMode = ConnectionMode.DISCONNECTED,
    val detectedFamily: SupportedFamily? = null,
    val compatibility: CompatibilityClassification = CompatibilityClassification.UNVERIFIED,
    val compatibilityReasons: List<String> = listOf("Esperando diagnóstico del dispositivo."),
    val securityNotes: List<String> = emptyList(),
    val technicalGuidance: SyndicateTechnicalGuidance = SyndicateTechnicalGuidance(),
    val timestampMillis: Long = System.currentTimeMillis()
) {
    val isCompatibleForAutomation: Boolean
        get() = compatibility == CompatibilityClassification.COMPATIBLE ||
            compatibility == CompatibilityClassification.PARTIAL
}
