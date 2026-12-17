package com.example.data.local

import android.content.Context
import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.DownloadCategory
import com.example.domain.model.ExactSamsungModel
import com.example.domain.model.LogSeverity
import com.example.domain.model.OperationLogItem
import com.example.domain.model.SupportedFamily
import com.example.domain.model.SyndicateComponentType
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WorkspaceDirectorySummary(
    val rootPath: String,
    val folderFileCounts: Map<String, Int>,
    val totalBytes: Long
)

class WorkspaceManager(private val context: Context) {

    val rootDir: File by lazy {
        File(context.filesDir, "ExtremeRoot").also { ensureDirectoryStructure(it) }
    }

    private val coreFolders = listOf(
        "S9",
        "S9_PLUS",
        "NOTE9",
        "Drivers",
        "Odin",
        "Backups",
        "Logs"
    )

    private val downloadCenterFolders = listOf(
        "Downloads",
        "Downloads/Firmware",
        "Downloads/Firmware/G960U",
        "Downloads/Firmware/G960U1",
        "Downloads/Firmware/G960W",
        "Downloads/Firmware/G965U",
        "Downloads/Firmware/G965U1",
        "Downloads/Firmware/G965W",
        "Downloads/Firmware/N960U",
        "Downloads/Firmware/N960U1",
        "Downloads/Firmware/N960W",
        "Downloads/Combination",
        "Downloads/ExtremeSyndicate",
        "Downloads/BootSwap",
        "Downloads/RootInstaller",
        "Downloads/SuperSU",
        "Downloads/FlashFire",
        "Downloads/Heimdall",
        "Downloads/Verified",
        "Downloads/Quarantine"
    )

    fun ensureDirectoryStructure(base: File = rootDir) {
        if (!base.exists()) base.mkdirs()
        (coreFolders + downloadCenterFolders).forEach { folder ->
            val dir = File(base, folder)
            if (!dir.exists()) dir.mkdirs()
        }
    }

    fun targetFolderFor(
        family: SupportedFamily?,
        componentType: SyndicateComponentType
    ): File {
        ensureDirectoryStructure()
        val folderName = when {
            componentType == SyndicateComponentType.ODIN_TOOLS -> "Odin"
            componentType == SyndicateComponentType.DRIVER_PACKAGE -> "Drivers"
            family != null -> family.folderName
            else -> "Logs"
        }
        return File(rootDir, folderName).also { if (!it.exists()) it.mkdirs() }
    }

    fun downloadTargetDir(
        category: DownloadCategory,
        exactModel: ExactSamsungModel? = null,
        quarantined: Boolean = false,
        verified: Boolean = false
    ): File {
        ensureDirectoryStructure()
        val rel = when {
            quarantined -> "Downloads/Quarantine"
            verified -> "Downloads/Verified"
            (category == DownloadCategory.STOCK_FIRMWARE || category == DownloadCategory.OREO_FIRMWARE) && exactModel != null ->
                "Downloads/Firmware/${exactModel.shortFolder}"
            category == DownloadCategory.STOCK_FIRMWARE || category == DownloadCategory.OREO_FIRMWARE ->
                "Downloads/Firmware"
            category == DownloadCategory.COMBINATION_FIRMWARE -> "Downloads/Combination"
            category == DownloadCategory.EXTREME_SYNDICATE || category == DownloadCategory.SYSTEM_VENDOR_ODM ->
                "Downloads/ExtremeSyndicate"
            category == DownloadCategory.BOOTSWAP -> "Downloads/BootSwap"
            category == DownloadCategory.ROOT_INSTALLER -> "Downloads/RootInstaller"
            category == DownloadCategory.SUPERSU -> "Downloads/SuperSU"
            category == DownloadCategory.FLASHFIRE -> "Downloads/FlashFire"
            category == DownloadCategory.HEIMDALL_ARM64 -> "Downloads/Heimdall"
            else -> "Downloads"
        }
        return File(rootDir, rel).also { if (!it.exists()) it.mkdirs() }
    }

    fun stagingDirFor(importId: String): File {
        ensureDirectoryStructure()
        return File(rootDir, "staging_$importId").also { if (!it.exists()) it.mkdirs() }
    }

    fun getSummary(): WorkspaceDirectorySummary {
        ensureDirectoryStructure()
        val counts = linkedMapOf<String, Int>()
        var totalSize = 0L
        val summaryRoots = coreFolders + listOf(
            "Downloads/Firmware",
            "Downloads/Combination",
            "Downloads/ExtremeSyndicate",
            "Downloads/BootSwap",
            "Downloads/RootInstaller",
            "Downloads/SuperSU",
            "Downloads/FlashFire",
            "Downloads/Heimdall",
            "Downloads/Verified",
            "Downloads/Quarantine"
        )
        summaryRoots.forEach { folder ->
            val dir = File(rootDir, folder)
            val files = dir.walkTopDown().filter { it.isFile }.toList()
            counts[folder] = files.size
            totalSize += files.sumOf { it.length() }
        }
        return WorkspaceDirectorySummary(
            rootPath = rootDir.absolutePath,
            folderFileCounts = counts,
            totalBytes = totalSize
        )
    }

    fun appendLogLine(item: OperationLogItem) {
        ensureDirectoryStructure()
        val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(item.timestampMillis))
        val timeStamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date(item.timestampMillis))
        val logFile = File(File(rootDir, "Logs"), "extremeroot_$dateStamp.log")
        val line = buildString {
            append("[$timeStamp] [${item.severity.labelEs}] [${item.category}] ${item.message}")
            if (item.details.isNotBlank()) {
                append(" | ${item.details.replace("\n", " ")}")
            }
            appendLine()
        }
        runCatching { logFile.appendText(line) }
    }

    fun createDiagnosticBackup(
        diagnostics: DeviceDiagnostics,
        extraBridgeProps: String = ""
    ): File {
        ensureDirectoryStructure()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeModel = diagnostics.model.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val backupFile = File(File(rootDir, "Backups"), "backup_${safeModel}_$stamp.txt")
        val content = buildString {
            appendLine("=== EXTREME ROOT MANAGER - RESPALDO PREVIO ===")
            appendLine("Fecha: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
            appendLine("Modelo: ${diagnostics.model} (${diagnostics.marketingName})")
            appendLine("Procesador: ${diagnostics.processor} (${diagnostics.boardPlatform})")
            appendLine("Android: ${diagnostics.androidVersion} (SDK ${diagnostics.sdkInt})")
            appendLine("One UI: ${diagnostics.oneUiVersion}")
            appendLine("Compilacion: ${diagnostics.buildNumber}")
            appendLine("Banda base: ${diagnostics.baseband}")
            appendLine("Bootloader: ${diagnostics.bootloaderRevision} (Bit: ${diagnostics.bootloaderBinaryBit ?: "N/A"})")
            appendLine("Clasificacion: ${diagnostics.compatibility.labelEs}")
            appendLine("Razones:")
            diagnostics.compatibilityReasons.forEach { appendLine("  - $it") }
            if (extraBridgeProps.isNotBlank()) {
                appendLine()
                appendLine("=== PROPIEDADES ADB / PARTICIONES ===")
                appendLine(extraBridgeProps)
            }
        }
        backupFile.writeText(content)
        return backupFile
    }

    fun formatLogsForExport(logs: List<OperationLogItem>): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        return buildString {
            appendLine("=== EXTREME ROOT MANAGER - REGISTRO DE AUDITORIA ===")
            appendLine("Exportado: ${formatter.format(Date())}")
            appendLine("Total de entradas: ${logs.size}")
            appendLine("------------------------------------------------------------")
            logs.forEach { item ->
                appendLine("[${formatter.format(Date(item.timestampMillis))}] [${item.severity.labelEs}] [${item.category}] ${item.message}")
                if (item.details.isNotBlank()) {
                    appendLine("    Detalle: ${item.details}")
                }
            }
        }
    }

    fun deleteFileIfInsideWorkspace(relativePath: String) {
        val target = File(rootDir, relativePath)
        val canonicalRoot = rootDir.canonicalPath
        if (target.exists() && target.canonicalPath.startsWith(canonicalRoot)) {
            target.delete()
        }
    }

    fun resolveWorkspaceFile(relativePath: String): File? {
        val target = File(rootDir, relativePath)
        val canonicalRoot = rootDir.canonicalPath
        return if (target.exists() && target.canonicalPath.startsWith(canonicalRoot)) target else null
    }
}
