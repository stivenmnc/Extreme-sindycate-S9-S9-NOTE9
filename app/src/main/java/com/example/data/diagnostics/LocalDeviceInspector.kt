package com.example.data.diagnostics

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import com.example.domain.model.BridgeAdbDevice
import com.example.domain.model.BridgeStatus
import com.example.domain.model.ConnectionMode
import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.DiagnosticSource
import com.example.domain.model.SupportedFamily

class LocalDeviceInspector(private val context: Context) {

    fun inspectLocalDevice(): DeviceDiagnostics {
        val model = Build.MODEL.orEmpty().ifBlank { "Desconocido" }
        val manufacturer = Build.MANUFACTURER.orEmpty().ifBlank { "Desconocido" }
        val boardPlatform = readSysProp("ro.board.platform")
            .ifBlank { readSysProp("ro.hardware") }
            .ifBlank { Build.BOARD.orEmpty() }
            .ifBlank { "Desconocido" }

        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.orEmpty()
        } else {
            ""
        }

        val processor = formatProcessorName(boardPlatform, socModel, Build.HARDWARE.orEmpty())
        val oneUi = parseOneUiVersion(
            oneUiProp = readSysProp("ro.build.version.oneui"),
            semProp = readSysProp("ro.build.version.sem"),
            sdkInt = Build.VERSION.SDK_INT
        )
        val buildNumber = readSysProp("ro.build.PDA")
            .ifBlank { Build.DISPLAY.orEmpty() }
            .ifBlank { "Desconocido" }

        val baseband = readSysProp("gsm.version.baseband")
            .ifBlank { Build.getRadioVersion().orEmpty() }
            .ifBlank { "Desconocida" }

        val bootloader = readSysProp("ro.bootloader")
            .ifBlank { Build.BOOTLOADER.orEmpty() }
            .ifBlank { "Desconocida" }

        val statFs = StatFs(Environment.getDataDirectory().path)
        val availableBytes = statFs.availableBytes
        val totalBytes = statFs.totalBytes

        val (batteryPercent, isCharging) = readBatteryState()

        val family = SupportedFamily.fromModel(model)
        val marketingName = when {
            family != null -> family.displayName
            manufacturer.equals("samsung", ignoreCase = true) -> "Samsung $model"
            else -> "$manufacturer $model".trim()
        }

        val raw = DeviceDiagnostics(
            model = model,
            marketingName = marketingName,
            manufacturer = manufacturer,
            processor = processor,
            boardPlatform = boardPlatform,
            hardwareAbis = Build.SUPPORTED_ABIS.joinToString(", "),
            androidVersion = Build.VERSION.RELEASE.orEmpty().ifBlank { "Desconocido" },
            sdkInt = Build.VERSION.SDK_INT,
            oneUiVersion = oneUi,
            buildNumber = buildNumber,
            baseband = baseband,
            bootloaderRevision = bootloader,
            adbConnectionState = "Lectura local (sin sesión ADB PC)",
            downloadModeState = "Requiere ExtremeRoot Bridge PC",
            availableStorageBytes = availableBytes,
            totalStorageBytes = totalBytes,
            batteryPercent = batteryPercent,
            isCharging = isCharging,
            diagnosticSource = DiagnosticSource.LOCAL,
            connectionMode = ConnectionMode.LOCAL_DEVICE
        )
        return CompatibilityAnalyzer.evaluate(raw)
    }

    fun buildFromBridgeAdb(
        adbDevice: BridgeAdbDevice,
        bridgeStatus: BridgeStatus
    ): DeviceDiagnostics {
        val family = SupportedFamily.fromModel(adbDevice.model)
        val marketingName = family?.displayName ?: "Samsung ${adbDevice.model}"
        val processor = formatProcessorName(adbDevice.boardPlatform, "", adbDevice.boardPlatform)
        val downloadModeText = when {
            bridgeStatus.downloadModeDetected ->
                "Detectado (${bridgeStatus.downloadModeDevices.joinToString(", ")})"
            bridgeStatus.isConnected -> "No detectado"
            else -> "Bridge desconectado"
        }

        val raw = DeviceDiagnostics(
            model = adbDevice.model.ifBlank { "Desconocido" },
            marketingName = marketingName,
            manufacturer = "Samsung",
            processor = processor,
            boardPlatform = adbDevice.boardPlatform.ifBlank { "Desconocido" },
            hardwareAbis = "arm64-v8a",
            androidVersion = adbDevice.androidVersion.ifBlank { "Desconocido" },
            sdkInt = 0,
            oneUiVersion = parseOneUiVersion(adbDevice.oneUiVersion, "", 0),
            buildNumber = adbDevice.buildNumber.ifBlank { "Desconocido" },
            baseband = adbDevice.baseband.ifBlank { "Desconocida" },
            bootloaderRevision = adbDevice.bootloader.ifBlank { "Desconocida" },
            adbConnectionState = "Conectado (${adbDevice.serial} · ${adbDevice.state})",
            downloadModeState = downloadModeText,
            availableStorageBytes = adbDevice.availableStorageBytes,
            totalStorageBytes = 0L,
            batteryPercent = adbDevice.batteryLevel,
            isCharging = false,
            diagnosticSource = DiagnosticSource.ADB_BRIDGE,
            connectionMode = if (bridgeStatus.downloadModeDetected) {
                ConnectionMode.DOWNLOAD_MODE
            } else {
                ConnectionMode.ADB_BRIDGE
            }
        )
        return CompatibilityAnalyzer.evaluate(raw)
    }

    private fun formatProcessorName(platform: String, socModel: String, hardware: String): String {
        val combined = "$platform $socModel $hardware".lowercase()
        return when {
            combined.contains("sdm845") || combined.contains("msm8998") ->
                "Qualcomm Snapdragon 845 (${platform.ifBlank { "sdm845" }})"
            combined.contains("exynos") || combined.contains("universal9810") ->
                "Samsung Exynos (${platform.ifBlank { hardware }})"
            combined.contains("qcom") ->
                "Qualcomm Snapdragon ($platform)"
            platform.isNotBlank() && platform != "Desconocido" -> platform
            else -> hardware.ifBlank { "Desconocido" }
        }
    }

    private fun parseOneUiVersion(oneUiProp: String, semProp: String, sdkInt: Int): String {
        val numeric = oneUiProp.trim().toIntOrNull()
        if (numeric != null && numeric >= 10000) {
            val major = numeric / 10000
            val minor = (numeric % 10000) / 100
            val patch = numeric % 100
            return if (patch > 0) "$major.$minor.$patch" else "$major.$minor"
        }
        if (oneUiProp.isNotBlank()) return oneUiProp
        val semNumeric = semProp.trim().toIntOrNull()
        if (semNumeric != null) {
            return when {
                semNumeric >= 2901 -> "2.0 / 2.1 (SEM $semNumeric)"
                semNumeric >= 2801 -> "1.0 / 1.1 (SEM $semNumeric)"
                else -> "Samsung Experience (SEM $semNumeric)"
            }
        }
        return if (sdkInt == 27) "Samsung Experience 9.5 (Oreo 8.1)" else "No detectada"
    }

    private fun readBatteryState(): Pair<Int, Boolean> {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val computed = if (level >= 0 && scale > 0) (level * 100) / scale else {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        }
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return computed to charging
    }

    @SuppressLint("PrivateApi")
    private fun readSysProp(key: String): String {
        return runCatching {
            val clazz = Class.forName("android.os.SystemProperties")
            val method = clazz.getMethod("get", String::class.java, String::class.java)
            (method.invoke(null, key, "") as? String).orEmpty().trim()
        }.getOrDefault("")
    }
}
