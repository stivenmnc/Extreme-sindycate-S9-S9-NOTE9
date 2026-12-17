package com.example.data.diagnostics

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.data.local.WorkspaceManager
import com.example.domain.model.HeimdallDependencyStatus
import java.io.File

class HeimdallDependencyChecker(
    private val context: Context,
    private val workspaceManager: WorkspaceManager
) {
    private val candidateHeimdallPaths = listOf(
        "/data/data/com.termux/files/usr/bin/heimdall",
        "/system/bin/heimdall",
        "/system/xbin/heimdall",
        "/vendor/bin/heimdall"
    )

    private val candidateLibUsbPaths = listOf(
        "/data/data/com.termux/files/usr/lib/libusb-1.0.so",
        "/data/data/com.termux/files/usr/lib/libusb-1.0.so.0",
        "/system/lib64/libusb-1.0.so",
        "/vendor/lib64/libusb-1.0.so"
    )

    fun inspect(): HeimdallDependencyStatus {
        val abis = Build.SUPPORTED_ABIS.toList()
        val isArm64 = abis.any { it.equals("arm64-v8a", ignoreCase = true) }
        val usbHostSupported = context.packageManager.hasSystemFeature(PackageManager.FEATURE_USB_HOST)

        val termuxInstalled = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo("com.termux", PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo("com.termux", 0)
            }
            true
        }.getOrDefault(false)

        val nativeHeimdall = File(context.applicationInfo.nativeLibraryDir, "libheimdall.so")
        val foundBinary = candidateHeimdallPaths.firstOrNull { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        } ?: if (nativeHeimdall.exists()) nativeHeimdall.absolutePath else null

        val foundLibUsb = candidateLibUsbPaths.firstOrNull { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }

        val heimdallDir = File(workspaceManager.rootDir, "Downloads/Heimdall")
        val packDownloaded = heimdallDir.exists() &&
            (heimdallDir.listFiles()?.any { it.isFile } == true)

        val blocking = mutableListOf<String>()
        if (!isArm64) {
            blocking.add("Arquitectura actual (${abis.joinToString()}) no es arm64-v8a.")
        }
        if (!usbHostSupported) {
            blocking.add("El dispositivo anfitrión no declara soporte USB Host (OTG).")
        }
        if (foundBinary == null) {
            blocking.add("Binario 'heimdall' ARM64 no localizado en el entorno local ni en Termux.")
        }
        if (foundLibUsb == null) {
            blocking.add("Librería 'libusb-1.0.so' no localizada (requerida por Heimdall).")
        }
        if (!termuxInstalled) {
            blocking.add("Termux no está instalado (se requiere 'termux-usb' para ceder el descriptor USB sin root).")
        }
        blocking.add("Android bloquea acceso directo a /dev/bus/usb/ sin root o descriptor entregado por UsbManager/termux-usb.")

        val canFlashDirectly = isArm64 && usbHostSupported && foundBinary != null && foundLibUsb != null
        val summary = if (canFlashDirectly) {
            "Dependencias base ARM64 detectadas ($foundBinary); requiere prueba USB OTG y autorización explícita."
        } else {
            "Heimdall ARM64 no listo para flasheo directo desde Android (${blocking.firstOrNull().orEmpty()})."
        }

        return HeimdallDependencyStatus(
            isArm64Device = isArm64,
            supportedAbis = abis,
            usbHostSupported = usbHostSupported,
            termuxInstalled = termuxInstalled,
            heimdallBinaryFound = foundBinary != null,
            heimdallBinaryPath = foundBinary,
            libUsbFound = foundLibUsb != null,
            libUsbPath = foundLibUsb,
            heimdallPackDownloaded = packDownloaded,
            canFlashDirectlyFromAndroid = canFlashDirectly,
            blockingReasons = blocking,
            readinessSummary = summary
        )
    }
}
