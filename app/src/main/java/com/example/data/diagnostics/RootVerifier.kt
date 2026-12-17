package com.example.data.diagnostics

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.domain.model.RootStatus
import com.example.domain.model.RootVerificationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

class RootVerifier(private val context: Context) {

    private val candidateSuPaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/su/bin/su",
        "/vendor/bin/su",
        "/system/sd/xbin/su",
        "/data/local/su",
        "/data/local/bin/su",
        "/data/local/xbin/su"
    )

    suspend fun verifyLocal(): RootVerificationResult = withContext(Dispatchers.IO) {
        val foundSuPaths = candidateSuPaths.filter { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }

        val superSuInfo = checkSuperSuPackage()
        val (uidZero, privOutput) = executeSuPrivilegeCheck()
        val mounts = readPartitionMountStates()
        val verifiedBoot = readSysProp("ro.boot.verifiedbootstate").ifBlank { "Desconocido" }
        val flashLocked = readSysProp("ro.boot.flash.locked").ifBlank { "Desconocido" }

        val status = when {
            uidZero -> RootStatus.ROOT_VERIFIED
            foundSuPaths.isNotEmpty() || superSuInfo.first -> RootStatus.PARTIAL_OR_UNGRANTED
            else -> RootStatus.NOT_ROOTED
        }

        RootVerificationResult(
            status = status,
            suBinaryFound = foundSuPaths.isNotEmpty(),
            suBinaryPaths = foundSuPaths,
            superSuInstalled = superSuInfo.first,
            superSuVersion = superSuInfo.second,
            privilegeCheckOutput = privOutput,
            uidZeroConfirmed = uidZero,
            systemMountState = mounts["/system"] ?: "No montado / no visible",
            vendorMountState = mounts["/vendor"] ?: "No montado / no visible",
            odmMountState = mounts["/odm"] ?: "No montado / no visible",
            verifiedBootState = verifiedBoot,
            flashLockState = flashLocked,
            checkedViaBridgeAdb = false,
            timestampMillis = System.currentTimeMillis()
        )
    }

    private fun checkSuperSuPackage(): Pair<Boolean, String?> {
        val pm = context.packageManager
        val packages = listOf("eu.chainfire.supersu", "eu.chainfire.supersu.pro")
        for (pkg in packages) {
            val info = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
            }.getOrNull()
            if (info != null) {
                return true to (info.versionName ?: "Instalado")
            }
        }
        return false to null
    }

    private fun executeSuPrivilegeCheck(): Pair<Boolean, String> {
        return runCatching {
            val process = ProcessBuilder("su", "-c", "id")
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(3, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return false to "Tiempo de espera agotado ejecutando 'su -c id'"
            }
            val output = process.inputStream.bufferedReader().readText().trim()
            val exitCode = process.exitValue()
            val isRoot = exitCode == 0 && output.contains("uid=0")
            val summary = if (output.isNotBlank()) {
                "exit=$exitCode · $output"
            } else {
                "exit=$exitCode (sin salida estándar)"
            }
            isRoot to summary
        }.getOrElse { error ->
            false to "Binario su no ejecutable (${error.message ?: "no encontrado"})"
        }
    }

    private fun readPartitionMountStates(): Map<String, String> {
        val targets = setOf("/", "/system", "/system_root", "/vendor", "/odm")
        val result = mutableMapOf<String, String>()
        runCatching {
            File("/proc/mounts").forEachLine { line ->
                val parts = line.split(" ")
                if (parts.size >= 4) {
                    val mountPoint = parts[1]
                    val fsType = parts[2]
                    val options = parts[3]
                    if (mountPoint in targets) {
                        val rwMode = if (options.split(",").contains("rw")) "rw" else "ro"
                        val key = if (mountPoint == "/system_root") "/system" else mountPoint
                        result[key] = "$fsType ($rwMode)"
                    }
                }
            }
        }
        return result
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
