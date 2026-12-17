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

        val termuxInstalled = isPackageInstalled("com.termux")
        val termuxApiInstalled = isPackageInstalled("com.termux.api")

        val nativeHeimdall = File(context.applicationInfo.nativeLibraryDir, "libheimdall.so")
        val nativeLibUsb = File(context.applicationInfo.nativeLibraryDir, "libusb-1.0.so")
        val ndkNativeBundled = nativeHeimdall.exists() && nativeLibUsb.exists()

        val foundBinary = candidateHeimdallPaths.firstOrNull { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        } ?: if (nativeHeimdall.exists()) nativeHeimdall.absolutePath else null

        val foundLibUsb = candidateLibUsbPaths.firstOrNull { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        } ?: if (nativeLibUsb.exists()) nativeLibUsb.absolutePath else null

        val heimdallDir = File(workspaceManager.rootDir, "Downloads/Heimdall")
        val packDownloaded = heimdallDir.exists() &&
            (heimdallDir.listFiles()?.any { it.isFile } == true)

        // Never declare Heimdall integrated unless an actual ARM64 binary executes and returns version/help output
        val (execVerified, versionOutput) = if (isArm64 && foundBinary != null && File(foundBinary).canExecute()) {
            probeHeimdallBinaryExecution(foundBinary)
        } else {
            false to "No ejecutado (binario ARM64 ejecutable no presente en el sandbox de la app)."
        }

        val licenseNotes = listOf(
            "Heimdall upstream (Benjamin-Dobell/Heimdall): licencia MIT.",
            "Dependencia libusb-1.0: licencia LGPL-2.1+ (requiere enlace dinámico compatible o compilación separada en Termux).",
            "Compresión zlib: licencia zlib.",
            "Estado APK: compilado sin Android NDK/libheimdall.so embebido; no se declara integrado sin binario ARM64 ejecutado y verificado."
        )

        val blocking = mutableListOf<String>()
        if (!isArm64) {
            blocking.add("Arquitectura actual (${abis.joinToString()}) no es arm64-v8a.")
        }
        if (!usbHostSupported) {
            blocking.add("El dispositivo anfitrión no declara soporte USB Host (OTG).")
        }
        if (!ndkNativeBundled) {
            blocking.add("La APK no incluye libheimdall.so ni libusb-1.0.so compilados con NDK (sin toolchain NDK/CMake en compilación).")
        }
        if (foundBinary == null) {
            blocking.add("Binario 'heimdall' ARM64 no localizado en el entorno local ni en Termux.")
        } else if (!execVerified) {
            blocking.add("Binario encontrado en $foundBinary, pero falló o no pudo demostrarse su ejecución en ARM64 ($versionOutput).")
        }
        if (foundLibUsb == null) {
            blocking.add("Librería 'libusb-1.0.so' no localizada (requerida por Heimdall / LGPL-2.1).")
        }
        if (!termuxInstalled || !termuxApiInstalled) {
            blocking.add("Para operar vía OTG sin root en Android se requiere Termux + Termux:API ('termux-usb').")
        }
        blocking.add("Android restringe acceso directo a /dev/bus/usb/ sin root o descriptor entregado por UsbManager/termux-usb.")

        val canFlashDirectly = isArm64 && usbHostSupported && foundBinary != null && foundLibUsb != null && execVerified
        val summary = if (canFlashDirectly) {
            "Heimdall ARM64 verificado en ejecución ($versionOutput); sujeto a descriptor USB OTG y compatibilidad de protocolo."
        } else {
            "Heimdall ARM64 NO integrado como ejecutable en la APK (${blocking.firstOrNull().orEmpty()})."
        }

        return HeimdallDependencyStatus(
            isArm64Device = isArm64,
            supportedAbis = abis,
            usbHostSupported = usbHostSupported,
            termuxInstalled = termuxInstalled,
            termuxApiInstalled = termuxApiInstalled,
            ndkNativeBinaryBundled = ndkNativeBundled,
            heimdallBinaryFound = foundBinary != null,
            heimdallBinaryPath = foundBinary,
            libUsbFound = foundLibUsb != null,
            libUsbPath = foundLibUsb,
            heimdallExecutionVerified = execVerified,
            heimdallVersionOutput = versionOutput,
            heimdallPackDownloaded = packDownloaded,
            canFlashDirectlyFromAndroid = canFlashDirectly,
            licenseComplianceNotes = licenseNotes,
            blockingReasons = blocking,
            readinessSummary = summary
        )
    }

    private fun isPackageInstalled(packageName: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    private fun probeHeimdallBinaryExecution(binaryPath: String): Pair<Boolean, String> {
        return runCatching {
            val process = ProcessBuilder(binaryPath, "version")
                .redirectErrorStream(true)
                .start()
            val out = process.inputStream.bufferedReader().readText().trim().lineSequence().firstOrNull().orEmpty()
            val code = process.waitFor()
            val ok = code == 0 && out.isNotBlank()
            ok to (if (out.isNotBlank()) "exit=$code: $out" else "exit=$code (sin salida)")
        }.getOrElse { err ->
            false to "Bloqueado por sandbox/SELinux o error de ejecución: ${err.message}"
        }
    }
}
