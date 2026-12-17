package com.example.data.diagnostics

import com.example.domain.model.AnalyzedFirmwareKind
import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.DownloadCatalogItem
import com.example.domain.model.DownloadCategory
import com.example.domain.model.ExactSamsungModel
import com.example.domain.model.FirmwareAnalysisItem
import com.example.domain.model.ImportedPackageRecord
import com.example.domain.model.SupportedFamily
import com.example.domain.model.SyndicateComponentType

object FirmwarePackageAnalyzer {

    private val modelRegex = Regex("""(?:SM-)?([GN]96[05](?:U1|U|W))""")
    private val blRegex = Regex("""([GN]96[05](?:U1|U|W)[A-Z0-9]{2}[US][0-9A-Z][A-Z0-9]{4})""")

    fun analyzeAll(
        activeDevice: DeviceDiagnostics,
        importedPackages: List<ImportedPackageRecord>,
        downloadedItems: List<DownloadCatalogItem>
    ): List<FirmwareAnalysisItem> {
        val results = mutableListOf<FirmwareAnalysisItem>()

        importedPackages
            .filter {
                it.componentType in setOf(
                    SyndicateComponentType.COMBINATION_FIRMWARE,
                    SyndicateComponentType.SYSTEM_IMAGE,
                    SyndicateComponentType.VENDOR_IMAGE,
                    SyndicateComponentType.BOOTSWAP,
                    SyndicateComponentType.ROOT_INSTALLER,
                    SyndicateComponentType.ODM_ROOT,
                    SyndicateComponentType.AUXILIARY_FILE
                ) || it.extension in setOf("tar", "tar.md5", "zip", "img", "lz4")
            }
            .forEach { pkg ->
                results.add(
                    analyzeEntry(
                        fileName = pkg.fileName,
                        sha256 = pkg.sha256,
                        explicitModel = pkg.modelTag,
                        explicitKindHint = when {
                            pkg.extension == "lz4" -> AnalyzedFirmwareKind.LZ4_IMAGE
                            pkg.componentType == SyndicateComponentType.COMBINATION_FIRMWARE -> AnalyzedFirmwareKind.COMBINATION
                            pkg.componentType == SyndicateComponentType.BOOTSWAP ||
                                pkg.componentType == SyndicateComponentType.ROOT_INSTALLER ||
                                pkg.componentType == SyndicateComponentType.ODM_ROOT -> AnalyzedFirmwareKind.EXTREME_SYNDICATE
                            else -> null
                        },
                        activeDevice = activeDevice
                    )
                )
            }

        downloadedItems
            .filter {
                it.localFilePath != null && it.category in setOf(
                    DownloadCategory.COMBINATION_FIRMWARE,
                    DownloadCategory.STOCK_FIRMWARE,
                    DownloadCategory.OREO_FIRMWARE,
                    DownloadCategory.EXTREME_SYNDICATE,
                    DownloadCategory.BOOTSWAP,
                    DownloadCategory.SYSTEM_VENDOR_ODM
                )
            }
            .forEach { item ->
                val fileName = item.localFilePath?.substringAfterLast('/') ?: item.name
                if (results.none { it.fileName == fileName }) {
                    results.add(
                        analyzeEntry(
                            fileName = fileName,
                            sha256 = item.computedSha256 ?: item.publishedSha256.orEmpty(),
                            explicitModel = item.compatibleModels.firstOrNull()?.modelCode,
                            explicitKindHint = when {
                                fileName.endsWith(".lz4", ignoreCase = true) -> AnalyzedFirmwareKind.LZ4_IMAGE
                                item.category == DownloadCategory.COMBINATION_FIRMWARE -> AnalyzedFirmwareKind.COMBINATION
                                item.category == DownloadCategory.STOCK_FIRMWARE ||
                                    item.category == DownloadCategory.OREO_FIRMWARE -> AnalyzedFirmwareKind.STOCK_ARCHIVE
                                else -> AnalyzedFirmwareKind.EXTREME_SYNDICATE
                            },
                            activeDevice = activeDevice
                        )
                    )
                }
            }

        return results
    }

    fun analyzeEntry(
        fileName: String,
        sha256: String,
        explicitModel: String?,
        explicitKindHint: AnalyzedFirmwareKind?,
        activeDevice: DeviceDiagnostics
    ): FirmwareAnalysisItem {
        val upper = fileName.uppercase()
        val parsedModel = explicitModel?.uppercase()
            ?: modelRegex.find(upper)?.groupValues?.get(1)?.let { "SM-$it" }
        val parsedBlRev = blRegex.find(upper)?.groupValues?.get(1)
        val parsedBlInfo = parsedBlRev?.let { CompatibilityAnalyzer.parseBootloaderRevision(it) }
        val parsedBit = parsedBlInfo?.binaryVersion

        val kind = explicitKindHint ?: when {
            upper.endsWith(".LZ4") -> AnalyzedFirmwareKind.LZ4_IMAGE
            upper.contains("COMBINATION") -> AnalyzedFirmwareKind.COMBINATION
            upper.startsWith("BL_") || upper.contains("_BL_") -> AnalyzedFirmwareKind.STOCK_BL
            upper.startsWith("AP_") || upper.contains("_AP_") -> AnalyzedFirmwareKind.STOCK_AP
            upper.startsWith("CP_") || upper.contains("_CP_") -> AnalyzedFirmwareKind.STOCK_CP
            upper.startsWith("CSC_") || upper.startsWith("HOME_CSC_") -> AnalyzedFirmwareKind.STOCK_CSC
            upper.contains("BOOTSWAP") || upper.contains("ODM_ROOT") || upper.contains("SYNDICATE") ->
                AnalyzedFirmwareKind.EXTREME_SYNDICATE
            upper.contains("SM-G96") || upper.contains("SM-N96") -> AnalyzedFirmwareKind.STOCK_ARCHIVE
            else -> AnalyzedFirmwareKind.UNKNOWN
        }

        val androidHint = when {
            upper.contains("FA80") -> "8.0 Oreo (Factory)"
            upper.contains("FA81") || upper.contains("OREO") -> "8.1 Oreo"
            else -> "No especificado en nombre"
        }

        val deviceExact = ExactSamsungModel.fromModelCode(activeDevice.model)
        val packageExact = ExactSamsungModel.fromModelCode(parsedModel)
        val matchesModel = when {
            deviceExact == null || packageExact == null ->
                SupportedFamily.fromModel(activeDevice.model) == SupportedFamily.fromModel(parsedModel)
            else -> deviceExact == packageExact
        }

        val deviceBit = activeDevice.bootloaderBinaryBit
        val targetFam = SupportedFamily.fromModel(parsedModel ?: activeDevice.model)
        val documentedMaxBit = targetFam?.let { CompatibilityAnalyzer.documentedRangeFor(it).last } ?: 8
        val unverifiedMaxBit = targetFam?.let { CompatibilityAnalyzer.unverifiedUpperRangeFor(it).last } ?: 9

        val (blCompatible, verdict) = when {
            !matchesModel && parsedModel != null && deviceExact != null ->
                false to "Incompatibilidad confirmada: archivo de $parsedModel no corresponde a ${deviceExact.modelCode}."
            deviceBit != null && parsedBit != null && kind == AnalyzedFirmwareKind.COMBINATION && parsedBit != deviceBit ->
                false to "Bootloader incompatible: Combination U$parsedBit distinto al dispositivo U$deviceBit (anti-rollback / sin coincidencia exacta)."
            deviceBit != null && parsedBit != null && parsedBit < deviceBit ->
                false to "Degradación bloqueada (anti-rollback): el dispositivo está en U$deviceBit y el firmware es U$parsedBit."
            parsedBit != null && parsedBit > unverifiedMaxBit ->
                false to "Incompatibilidad confirmada: bootloader U$parsedBit supera las revisiones conocidas (<= U$unverifiedMaxBit)."
            parsedBit != null && parsedBit > documentedMaxBit ->
                false to "Compatibilidad no comprobada para Bit U$parsedBit: supera el rango documentado U$documentedMaxBit; verifica soporte exacto BootSwap en XDA."
            matchesModel && parsedBit != null ->
                true to "Compatible con ${parsedModel ?: activeDevice.model} (Bootloader U$parsedBit dentro de U1–U$documentedMaxBit)."
            matchesModel ->
                true to "Coincide con modelo; verifica el bit de bootloader antes de flashear."
            else ->
                false to "No se puede confirmar compatibilidad sin modelo exacto."
        }

        return FirmwareAnalysisItem(
            fileName = fileName,
            firmwareKind = kind,
            parsedModel = parsedModel,
            parsedBootloaderRevision = parsedBlRev,
            parsedBootloaderBit = parsedBit,
            androidHint = androidHint,
            matchesDetectedModel = matchesModel,
            bootloaderCompatible = blCompatible,
            compatibilityVerdict = verdict,
            sha256 = sha256
        )
    }
}
