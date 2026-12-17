package com.example.domain.model

enum class SyndicateComponentType(
    val displayName: String,
    val descriptionEs: String,
    val isRequiredForFlow: Boolean = true
) {
    COMBINATION_FIRMWARE(
        displayName = "Firmware Combination",
        descriptionEs = "Firmware de fábrica Combination con mismo bit de bootloader del modelo."
    ),
    ROOT_INSTALLER(
        displayName = "Root Installer",
        descriptionEs = "Instalador inicial del entorno Extreme Syndicate."
    ),
    BOOTSWAP(
        displayName = "BootSwap",
        descriptionEs = "Paquete BootSwap para transición controlada de arranque."
    ),
    SYSTEM_IMAGE(
        displayName = "System Image",
        descriptionEs = "Imagen de sistema compatible Android 8.1 Oreo Extreme Syndicate."
    ),
    VENDOR_IMAGE(
        displayName = "Vendor Image",
        descriptionEs = "Imagen /vendor compatible con la compilación Oreo objetivo."
    ),
    ODM_ROOT(
        displayName = "ODM_Root.zip",
        descriptionEs = "Archivo ODM_Root.zip para parches y montaje ODM."
    ),
    SUPERSU(
        displayName = "SuperSU",
        descriptionEs = "Binario y gestor de privilegios SuperSU del procedimiento original."
    ),
    FLASHFIRE(
        displayName = "FlashFire",
        descriptionEs = "Aplicación FlashFire para aplicación de paquetes en dispositivo."
    ),
    ODIN_TOOLS(
        displayName = "Herramientas Odin",
        descriptionEs = "Odin3 compatible (parcheado) y librerías DLL de flasheo."
    ),
    DRIVER_PACKAGE(
        displayName = "Controladores USB Samsung",
        descriptionEs = "Instalador oficial de drivers USB para ADB y Modo Download.",
        isRequiredForFlow = false
    ),
    AUXILIARY_FILE(
        displayName = "Archivo auxiliar / script",
        descriptionEs = "Archivo complementario detectado en paquete importado.",
        isRequiredForFlow = false
    )
}

enum class IntegrityStatus(val labelEs: String) {
    VERIFIED("Integridad verificada"),
    WARNING("Verificación parcial"),
    CORRUPTED("Archivo corrupto o inválido"),
    QUARANTINED("Ejecutable bloqueado (requiere revisión)")
}

data class ImportedPackageRecord(
    val id: Long = 0L,
    val fileName: String,
    val extension: String,
    val sha256: String,
    val sizeBytes: Long,
    val targetFamily: SupportedFamily?,
    val modelTag: String?,
    val detectedBootloaderBit: Int?,
    val componentType: SyndicateComponentType,
    val integrityStatus: IntegrityStatus,
    val integrityDetail: String,
    val localRelativePath: String,
    val isExecutableQuarantined: Boolean,
    val userApprovedExecution: Boolean,
    val importedAtMillis: Long
)

data class ComponentChecklistItem(
    val componentType: SyndicateComponentType,
    val matchedFiles: List<ImportedPackageRecord>,
    val isPresent: Boolean,
    val isRevisionCompatible: Boolean,
    val statusDetail: String
)

data class PackageVerificationReport(
    val activeFamily: SupportedFamily?,
    val activeBootloaderBit: Int?,
    val checklist: List<ComponentChecklistItem>,
    val missingRequiredComponents: List<SyndicateComponentType>,
    val incompatibleModelFiles: List<ImportedPackageRecord>,
    val revisionMismatches: List<ImportedPackageRecord>,
    val quarantinedExecutables: List<ImportedPackageRecord>,
    val isReadyForProcedure: Boolean
)
