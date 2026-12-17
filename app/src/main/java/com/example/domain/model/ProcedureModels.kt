package com.example.domain.model

enum class ProcedureStage(
    val stageNumber: Int,
    val titleEs: String,
    val descriptionEs: String,
    val requiresFlashConfirmation: Boolean = false,
    val requiredComponent: SyndicateComponentType? = null
) {
    STAGE_1_DIAGNOSTIC(
        stageNumber = 1,
        titleEs = "ETAPA 1: Preparación y diagnóstico",
        descriptionEs = "Verifica modelo exacto, procesador Snapdragon, revisión de bootloader, batería y almacenamiento."
    ),
    STAGE_2_PACKAGE_CHECK(
        stageNumber = 2,
        titleEs = "ETAPA 2: Comprobación del paquete Extreme Syndicate",
        descriptionEs = "Valida integridad SHA-256, asociación por modelo y compatibilidad de revisión de los 9 componentes."
    ),
    STAGE_3_BACKUP(
        stageNumber = 3,
        titleEs = "ETAPA 3: Copia de seguridad",
        descriptionEs = "Genera respaldo de propiedades del dispositivo, lista de paquetes, estado de particiones y metadatos en ExtremeRoot/Backups/."
    ),
    STAGE_4_FLASH_TOOLS(
        stageNumber = 4,
        titleEs = "ETAPA 4: Preparación de las herramientas de flasheo",
        descriptionEs = "Comprueba conexión con ExtremeRoot Bridge, drivers USB Samsung y binario Odin compatible.",
        requiredComponent = SyndicateComponentType.ODIN_TOOLS
    ),
    STAGE_5_COMBINATION(
        stageNumber = 5,
        titleEs = "ETAPA 5: Preparación del firmware Combination",
        descriptionEs = "Prepara y valida el firmware Combination del mismo modelo y bit de bootloader antes de flashear por Odin.",
        requiresFlashConfirmation = true,
        requiredComponent = SyndicateComponentType.COMBINATION_FIRMWARE
    ),
    STAGE_6_ROOT_INSTALLER(
        stageNumber = 6,
        titleEs = "ETAPA 6: Gestión del procedimiento Root Installer",
        descriptionEs = "Verifica e inyecta los recursos de Root Installer sobre entorno Combination mediante ADB verificado.",
        requiresFlashConfirmation = true,
        requiredComponent = SyndicateComponentType.ROOT_INSTALLER
    ),
    STAGE_7_BOOTSWAP(
        stageNumber = 7,
        titleEs = "ETAPA 7: Gestión del paquete BootSwap",
        descriptionEs = "Prepara y verifica la transición BootSwap para el modelo detectado sin degradar bootloader.",
        requiresFlashConfirmation = true,
        requiredComponent = SyndicateComponentType.BOOTSWAP
    ),
    STAGE_8_OREO_COMPONENTS(
        stageNumber = 8,
        titleEs = "ETAPA 8: Preparación de los componentes Android 8.1 Oreo",
        descriptionEs = "Prepara SuperSU y FlashFire junto con los binarios base de Android 8.1 Oreo.",
        requiredComponent = SyndicateComponentType.SUPERSU
    ),
    STAGE_9_SYSTEM_VENDOR_ODM(
        stageNumber = 9,
        titleEs = "ETAPA 9: Gestión de System Image, Vendor Image y ODM_Root",
        descriptionEs = "Prepara e instruye la aplicación controlada de System Image, Vendor Image y ODM_Root.zip.",
        requiresFlashConfirmation = true,
        requiredComponent = SyndicateComponentType.SYSTEM_IMAGE
    ),
    STAGE_10_VERIFICATION(
        stageNumber = 10,
        titleEs = "ETAPA 10: Comprobación del resultado",
        descriptionEs = "Ejecuta pruebas reales de acceso su, detección de SuperSU, privilegios uid=0 y estado de particiones."
    )
}

enum class StageStatus(val labelEs: String) {
    PENDING("Pendiente"),
    READY("Listo para ejecutar"),
    RUNNING("En progreso"),
    AWAITING_CONFIRMATION("Esperando confirmación explícita"),
    COMPLETED("Completado"),
    BLOCKED("Bloqueado por seguridad"),
    FAILED("Error")
}

data class StageState(
    val stage: ProcedureStage,
    val status: StageStatus = StageStatus.PENDING,
    val detailMessage: String = "",
    val lastUpdatedMillis: Long = 0L
)

data class FlashConfirmationRequest(
    val stage: ProcedureStage,
    val targetModel: String,
    val bootloaderRevision: String,
    val filesToProcess: List<ImportedPackageRecord>,
    val warningMessage: String
)

enum class RootStatus(val labelEs: String) {
    ROOT_VERIFIED("Acceso root confirmado (SuperSU / uid=0)"),
    PARTIAL_OR_UNGRANTED("Binarios detectados sin privilegio activo"),
    NOT_ROOTED("Sin acceso root detectado")
}

data class RootVerificationResult(
    val status: RootStatus = RootStatus.NOT_ROOTED,
    val suBinaryFound: Boolean = false,
    val suBinaryPaths: List<String> = emptyList(),
    val superSuInstalled: Boolean = false,
    val superSuVersion: String? = null,
    val privilegeCheckOutput: String = "No ejecutado",
    val uidZeroConfirmed: Boolean = false,
    val systemMountState: String = "Desconocido",
    val vendorMountState: String = "Desconocido",
    val odmMountState: String = "Desconocido",
    val verifiedBootState: String = "Desconocido",
    val flashLockState: String = "Desconocido",
    val checkedViaBridgeAdb: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)
