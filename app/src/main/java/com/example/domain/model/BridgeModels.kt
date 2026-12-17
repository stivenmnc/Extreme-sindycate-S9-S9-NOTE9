package com.example.domain.model

enum class BridgeTransport(val labelEs: String) {
    USB_ADB_REVERSE("USB (adb reverse 127.0.0.1:8765)"),
    LOCAL_WIFI("Wi-Fi local autenticado")
}

data class BridgeConfig(
    val transport: BridgeTransport = BridgeTransport.USB_ADB_REVERSE,
    val host: String = "127.0.0.1",
    val port: Int = 8765,
    val authToken: String = ""
) {
    val effectiveHost: String
        get() = if (transport == BridgeTransport.USB_ADB_REVERSE) "127.0.0.1" else host.trim()

    val baseUrl: String
        get() = "http://$effectiveHost:$port"
}

data class BridgeAdbDevice(
    val serial: String,
    val state: String,
    val model: String,
    val product: String,
    val bootloader: String,
    val androidVersion: String,
    val oneUiVersion: String,
    val buildNumber: String,
    val baseband: String,
    val boardPlatform: String,
    val batteryLevel: Int,
    val availableStorageBytes: Long
)

data class BridgeStatus(
    val isConnected: Boolean = false,
    val bridgeVersion: String = "No conectado",
    val windowsHostName: String = "",
    val adbAvailable: Boolean = false,
    val samsungDriversInstalled: Boolean = false,
    val downloadModeDetected: Boolean = false,
    val downloadModeDevices: List<String> = emptyList(),
    val odinDetected: Boolean = false,
    val odinPath: String = "",
    val workspacePath: String = "",
    val connectedAdbDevices: List<BridgeAdbDevice> = emptyList(),
    val lastError: String? = null,
    val lastCheckedMillis: Long = 0L
)

data class BridgeOperationResult(
    val success: Boolean,
    val message: String,
    val output: String = ""
)

enum class LogSeverity(val labelEs: String) {
    INFO("INFO"),
    WARNING("AVISO"),
    SECURITY("SEGURIDAD"),
    ERROR("ERROR"),
    SUCCESS("OK")
}

data class OperationLogItem(
    val id: Long = 0L,
    val timestampMillis: Long,
    val severity: LogSeverity,
    val category: String,
    val message: String,
    val details: String = ""
)
