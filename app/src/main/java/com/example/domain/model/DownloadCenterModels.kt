package com.example.domain.model

enum class ExactSamsungModel(
    val modelCode: String,
    val family: SupportedFamily,
    val regionLabel: String,
    val defaultCsc: String
) {
    G960U("SM-G960U", SupportedFamily.S9, "USA Carrier", "VZW / TMB / ATT / SPR"),
    G960U1("SM-G960U1", SupportedFamily.S9, "USA Unlocked", "XAA"),
    G960W("SM-G960W", SupportedFamily.S9, "Canada", "XAC / RWC / BMC"),
    G965U("SM-G965U", SupportedFamily.S9_PLUS, "USA Carrier", "VZW / TMB / ATT / SPR"),
    G965U1("SM-G965U1", SupportedFamily.S9_PLUS, "USA Unlocked", "XAA"),
    G965W("SM-G965W", SupportedFamily.S9_PLUS, "Canada", "XAC / RWC / BMC"),
    N960U("SM-N960U", SupportedFamily.NOTE9, "USA Carrier", "VZW / TMB / ATT / SPR"),
    N960U1("SM-N960U1", SupportedFamily.NOTE9, "USA Unlocked", "XAA"),
    N960W("SM-N960W", SupportedFamily.NOTE9, "Canada", "XAC / RWC / BMC");

    val shortFolder: String
        get() = modelCode.removePrefix("SM-")

    companion object {
        fun fromModelCode(raw: String?): ExactSamsungModel? {
            if (raw.isNullOrBlank()) return null
            val norm = raw.trim().uppercase()
            return entries.firstOrNull { norm == it.modelCode || norm == it.shortFolder }
        }

        fun forFamily(family: SupportedFamily): List<ExactSamsungModel> {
            return entries.filter { it.family == family }
        }
    }
}

enum class DownloadCategory(val labelEs: String, val folderName: String) {
    COMBINATION_FIRMWARE("Firmware Combination", "Combination"),
    STOCK_FIRMWARE("Firmware Stock", "Firmware"),
    OREO_FIRMWARE("Firmware Oreo compatible", "Firmware"),
    EXTREME_SYNDICATE("Paquetes Extreme Syndicate", "ExtremeSyndicate"),
    BOOTSWAP("BootSwap", "BootSwap"),
    ROOT_INSTALLER("Root Installer", "RootInstaller"),
    SUPERSU("SuperSU", "SuperSU"),
    FLASHFIRE("FlashFire", "FlashFire"),
    SYSTEM_VENDOR_ODM("System / Vendor / ODM", "ExtremeSyndicate"),
    HEIMDALL_ARM64("Heimdall ARM64", "Heimdall"),
    TOOLS_AND_DRIVERS("Herramientas ADB / Drivers", "Downloads")
}

enum class ArtifactOriginKind(val labelEs: String) {
    ORIGINAL("Archivo original"),
    MODIFIED("Archivo modificado"),
    DOCUMENTATION("Referencia / Documentación")
}

enum class DownloadVerificationState(val labelEs: String) {
    VERIFIED("Archivo verificado"),
    UNVERIFIED("Archivo sin verificar"),
    LINK_CHECKED("Enlace verificado (sin hash)"),
    REFERENCE_ONLY("Solo referencia oficial"),
    CORRUPTED("Archivo corrupto"),
    INCOMPATIBLE("Archivo incompatible"),
    QUARANTINED("En cuarentena (ejecutable)")
}

enum class DownloadTransferStatus(val labelEs: String) {
    NOT_DOWNLOADED("Disponible en fuente"),
    QUEUED("En cola"),
    DOWNLOADING("Descargando"),
    PAUSED("Pausado"),
    COMPLETED("Descargado"),
    CANCELLED("Cancelado"),
    FAILED("Error de descarga")
}

enum class LinkHealthStatus(val labelEs: String) {
    UNCHECKED("Sin comprobar"),
    ONLINE("Enlace activo"),
    REDIRECT("Redirección / Portal"),
    BROKEN("Enlace roto / inaccesible")
}

data class DownloadCatalogItem(
    val id: String,
    val name: String,
    val compatibleModels: List<ExactSamsungModel>,
    val category: DownloadCategory,
    val version: String,
    val androidVersion: String,
    val bootloaderRequirement: String,
    val requiredBootloaderBit: Int? = null,
    val cscInfo: String = "Todos los CSC compatibles",
    val sizeBytes: Long = 0L,
    val sourceName: String,
    val sourceUrl: String,
    val directDownloadUrl: String? = null,
    val releaseDate: String = "No publicada",
    val publishedSha256: String? = null,
    val computedSha256: String? = null,
    val originKind: ArtifactOriginKind = ArtifactOriginKind.ORIGINAL,
    val verificationState: DownloadVerificationState = DownloadVerificationState.REFERENCE_ONLY,
    val transferStatus: DownloadTransferStatus = DownloadTransferStatus.NOT_DOWNLOADED,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val localFilePath: String? = null,
    val linkHealth: LinkHealthStatus = LinkHealthStatus.UNCHECKED,
    val stageNumberHint: Int? = null,
    val compatibilityWarning: String? = null,
    val isUnknownExecutable: Boolean = false
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

enum class SourceType(val labelEs: String) {
    OFFICIAL_PORTAL("Portal oficial"),
    GITHUB_REPO("Repositorio GitHub"),
    DOCUMENTATION("Documentación técnica"),
    USER_MIRROR("Fuente añadida por usuario")
}

data class SourceEntry(
    val id: String,
    val title: String,
    val url: String,
    val sourceType: SourceType,
    val priorityRank: Int,
    val linkHealth: LinkHealthStatus = LinkHealthStatus.UNCHECKED,
    val httpStatusCode: Int? = null,
    val lastCheckedMillis: Long = 0L,
    val provenanceNote: String = "",
    val isBuiltIn: Boolean = false
)

enum class DownloadCenterFilter(val labelEs: String) {
    GALAXY_S9("GALAXY S9"),
    GALAXY_S9_PLUS("GALAXY S9 PLUS"),
    GALAXY_NOTE9("GALAXY NOTE9"),
    EXTREME_SYNDICATE("EXTREME SYNDICATE"),
    COMBINATION_FIRMWARE("COMBINATION FIRMWARE"),
    STOCK_FIRMWARE("STOCK FIRMWARE"),
    ANDROID_OREO("ANDROID OREO"),
    HEIMDALL_ARM64("HEIMDALL ARM64"),
    DESCARGAS("DESCARGAS"),
    VERIFICAR_ARCHIVOS("VERIFICAR ARCHIVOS")
}

data class DownloadCompatibilityCheck(
    val isAllowedToSelect: Boolean,
    val isCompatible: Boolean,
    val reasons: List<String>,
    val blockReason: String? = null
)

data class SyndicateStageRequirement(
    val stageNumber: Int,
    val stageTitle: String,
    val requiredCategory: DownloadCategory,
    val artifactDescription: String,
    val expectedOriginKind: ArtifactOriginKind,
    val matchedLocalCount: Int,
    val verifiedCount: Int,
    val incompatibleCount: Int
)
