package com.example.domain.model

enum class CompatibilityClassification(val labelEs: String) {
    COMPATIBLE("Compatible"),
    COMPATIBLE_WITH_REQUIREMENTS("Compatible con requisitos adicionales"),
    INCOMPATIBLE("Incompatible"),
    UNDETERMINED("No se puede determinar")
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
    val compatibility: CompatibilityClassification = CompatibilityClassification.UNDETERMINED,
    val compatibilityReasons: List<String> = listOf("Esperando diagnóstico del dispositivo."),
    val securityNotes: List<String> = emptyList(),
    val timestampMillis: Long = System.currentTimeMillis()
) {
    val isCompatibleForAutomation: Boolean
        get() = compatibility == CompatibilityClassification.COMPATIBLE ||
            compatibility == CompatibilityClassification.COMPATIBLE_WITH_REQUIREMENTS
}
