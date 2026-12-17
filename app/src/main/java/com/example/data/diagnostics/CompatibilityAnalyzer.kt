package com.example.data.diagnostics

import com.example.domain.model.BootloaderInfo
import com.example.domain.model.CompatibilityClassification
import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.DiagnosticSource
import com.example.domain.model.OriginalSourceReference
import com.example.domain.model.SupportedFamily
import com.example.domain.model.SyndicateArchitectureStep
import com.example.domain.model.SyndicateTechnicalGuidance
import java.util.Locale

object CompatibilityAnalyzer {

    private const val MIN_RECOMMENDED_STORAGE_BYTES = 6L * 1024L * 1024L * 1024L // 6 GB
    private const val MIN_SAFE_BATTERY_PERCENT = 50

    fun documentedRangeFor(family: SupportedFamily): IntRange = when (family) {
        SupportedFamily.S9, SupportedFamily.S9_PLUS -> 1..8
        SupportedFamily.NOTE9 -> 1..5
    }

    fun unverifiedUpperRangeFor(family: SupportedFamily): IntRange = when (family) {
        SupportedFamily.S9, SupportedFamily.S9_PLUS -> 9..9
        SupportedFamily.NOTE9 -> 6..9
    }

    fun parseBootloaderRevision(bootloaderRaw: String?): BootloaderInfo {
        val cleaned = bootloaderRaw?.trim()?.uppercase().orEmpty()
        if (cleaned.isBlank() || cleaned == "UNKNOWN" || cleaned == "DESCONOCIDA") {
            return BootloaderInfo(
                rawRevision = cleaned.ifBlank { "Desconocida" },
                binaryVersion = null,
                firmwareTypeCode = null,
                parseNote = "No se pudo leer ro.bootloader."
            )
        }

        // Standard Samsung S9/S9+/Note9 Snapdragon bootloader string:
        // e.g., G965USQS8FTK4, G960U1UEU7CSK1, N960USQU4DTF1
        val regex = Regex("""^([GN]96[05](?:U1|U|W))[A-Z0-9]{2}([US])([0-9A-Z])[A-Z0-9]{4}$""")
        val match = regex.find(cleaned)
        if (match != null) {
            val typeCode = match.groupValues[2]
            val binChar = match.groupValues[3][0]
            val binary = decodeBootloaderChar(binChar)
            return BootloaderInfo(
                rawRevision = cleaned,
                binaryVersion = binary,
                firmwareTypeCode = typeCode,
                parseNote = "Revisión binaria U$binary ($typeCode$binChar) detectada."
            )
        }

        if (cleaned.length >= 10) {
            val idx = cleaned.length - 5
            val candidate = cleaned[idx]
            val binary = decodeBootloaderChar(candidate)
            if (binary != null) {
                return BootloaderInfo(
                    rawRevision = cleaned,
                    binaryVersion = binary,
                    firmwareTypeCode = cleaned.getOrNull(idx - 1)?.toString(),
                    parseNote = "Revisión binaria estimada U$binary desde $cleaned."
                )
            }
        }

        return BootloaderInfo(
            rawRevision = cleaned,
            binaryVersion = null,
            firmwareTypeCode = null,
            parseNote = "Formato de bootloader no reconocido ($cleaned)."
        )
    }

    private fun decodeBootloaderChar(c: Char): Int? {
        return when {
            c in '0'..'9' -> c - '0'
            c in 'A'..'Z' -> 10 + (c - 'A')
            else -> null
        }
    }

    fun evaluate(raw: DeviceDiagnostics): DeviceDiagnostics {
        if (raw.diagnosticSource == DiagnosticSource.NONE || raw.model == "Desconocido") {
            return raw.copy(
                compatibility = CompatibilityClassification.UNVERIFIED,
                compatibilityReasons = listOf(
                    "Compatibilidad no comprobada: aún no hay lectura real de hardware. Ejecuta 'Detectar dispositivo' o conecta ExtremeRoot Bridge / USB OTG."
                ),
                technicalGuidance = buildTechnicalGuidance(
                    raw = raw,
                    family = null,
                    exactModel = null,
                    blBit = null,
                    supportTier = com.example.domain.model.SupportTier.UNVERIFIED_INPUT
                )
            )
        }

        val normalizedModel = raw.model.trim().uppercase()
        val exactModel = SupportedFamily.exactSupportedModel(normalizedModel)
        val family = SupportedFamily.fromModel(normalizedModel)
        val blInfo = parseBootloaderRevision(raw.bootloaderRevision)
        val reasons = mutableListOf<String>()
        val securityNotes = mutableListOf<String>()

        // 1. Confirmed Hardware / Model Incompatibility
        if (exactModel == null || family == null) {
            reasons.add(
                "Incompatibilidad confirmada: el modelo '$normalizedModel' no pertenece a los perfiles norteamericanos/canadienses Snapdragon (SM-G960U/U1/W, SM-G965U/U1/W, SM-N960U/U1/W)."
            )
            return raw.copy(
                detectedFamily = null,
                bootloaderBinaryBit = blInfo.binaryVersion,
                compatibility = CompatibilityClassification.INCOMPATIBLE,
                compatibilityReasons = reasons,
                securityNotes = listOf(
                    "Bloqueo activo: los archivos Combination, BootSwap y System/Vendor de Extreme Syndicate son exclusivos de variantes Snapdragon U/U1/W."
                ),
                technicalGuidance = buildTechnicalGuidance(
                    raw = raw,
                    family = null,
                    exactModel = null,
                    blBit = blInfo.binaryVersion,
                    supportTier = com.example.domain.model.SupportTier.CONFIRMED_INCOMPATIBLE
                )
            )
        }

        // 2. Confirmed SoC Incompatibility (e.g., Exynos 9810)
        val platformText = "${raw.processor} ${raw.boardPlatform}".lowercase()
        val isSnapdragon845 = platformText.contains("sdm845") ||
            platformText.contains("qcom") ||
            platformText.contains("snapdragon 845") ||
            platformText.contains("qualcomm")

        if (!isSnapdragon845) {
            reasons.add(
                "Incompatibilidad confirmada: el procesador '${raw.processor}' (${raw.boardPlatform}) no es Qualcomm Snapdragon 845 (sdm845)."
            )
            return raw.copy(
                detectedFamily = family,
                bootloaderBinaryBit = blInfo.binaryVersion,
                compatibility = CompatibilityClassification.INCOMPATIBLE,
                compatibilityReasons = reasons,
                securityNotes = listOf(
                    "Extreme Syndicate no aplica a variantes Exynos (SM-G96xF/N) ni a otros chipsets; en Exynos existe desbloqueo OEM/TWRP tradicional, distinto a este método."
                ),
                technicalGuidance = buildTechnicalGuidance(
                    raw = raw,
                    family = family,
                    exactModel = exactModel,
                    blBit = blInfo.binaryVersion,
                    supportTier = com.example.domain.model.SupportTier.CONFIRMED_INCOMPATIBLE
                )
            )
        }

        // 3. Unknown Bootloader -> UNVERIFIED (never declare incompatible or compatible without reading bit)
        val blBit = blInfo.binaryVersion
        if (blBit == null) {
            reasons.add(
                "Compatibilidad no comprobada: no se pudo determinar el bit binario de bootloader (${raw.bootloaderRevision}). Conecta por ADB (Bridge PC o Termux OTG) para leer ro.bootloader."
            )
            return raw.copy(
                detectedFamily = family,
                bootloaderBinaryBit = null,
                compatibility = CompatibilityClassification.UNVERIFIED,
                compatibilityReasons = reasons,
                securityNotes = listOf(
                    "Verificación obligatoria: nunca se permite flashear Combination o BootSwap sin conocer el bit exacto U del bootloader."
                ),
                technicalGuidance = buildTechnicalGuidance(
                    raw = raw,
                    family = family,
                    exactModel = exactModel,
                    blBit = null,
                    supportTier = com.example.domain.model.SupportTier.UNVERIFIED_INPUT
                )
            )
        }

        val documentedRange = documentedRangeFor(family)
        val unverifiedUpperRange = unverifiedUpperRangeFor(family)

        // 4. Bootloader revision classification (NEVER allow downgrades; distinguish Documented vs Experimental vs Confirmed Incompatible)
        if (blBit > unverifiedUpperRange.last) {
            reasons.add(
                "Incompatibilidad confirmada: revisión de bootloader U$blBit (${raw.bootloaderRevision}) supera las revisiones Combination/BootSwap conocidas para ${family.displayName} (máximo conocido U${unverifiedUpperRange.last})."
            )
            reasons.add(
                "Samsung bloquea por hardware (anti-rollback e-fuse) cualquier intento de degradar por debajo del bit U$blBit."
            )
            securityNotes.add("Operación bloqueada: no se intentará degradar el bootloader ni evadir protecciones anti-rollback.")
            return raw.copy(
                detectedFamily = family,
                bootloaderBinaryBit = blBit,
                compatibility = CompatibilityClassification.INCOMPATIBLE,
                compatibilityReasons = reasons,
                securityNotes = securityNotes,
                technicalGuidance = buildTechnicalGuidance(
                    raw = raw,
                    family = family,
                    exactModel = exactModel,
                    blBit = blBit,
                    supportTier = com.example.domain.model.SupportTier.CONFIRMED_INCOMPATIBLE
                )
            )
        }

        if (blBit in unverifiedUpperRange) {
            reasons.add("Hardware compatible confirmado: $exactModel (${family.displayName}) con Qualcomm Snapdragon 845.")
            reasons.add(
                when (family) {
                    SupportedFamily.S9, SupportedFamily.S9_PLUS ->
                        "Compatibilidad experimental / no comprobada para Bit U$blBit (${raw.bootloaderRevision}): aunque existen binarios Combination U9 (ej. G960USQU9AUA1), la disponibilidad de un paquete BootSwap Extreme Syndicate verificado para U9 no está confirmada en todas las compilaciones."
                    SupportedFamily.NOTE9 ->
                        "Compatibilidad experimental / no comprobada para Bit U$blBit (${raw.bootloaderRevision}): la base documentada original de Note9 cubrió hasta U5; revisiones U6–U9 dependen de verificar en XDA ([2022][ROOT] Extreme Syndicate) un Combination + BootSwap exacto del mismo bit U$blBit."
                }
            )
            reasons.add(
                "No se asume compatibilidad ni se inventa soporte: comprueba manualmente el hilo oficial de XDA e importa/verifica SHA-256 del paquete Combination U$blBit y BootSwap U$blBit antes de intentar cualquier flasheo."
            )
            securityNotes.add(
                "Anti-rollback activo: el dispositivo en U$blBit NO puede degradarse a U${documentedRange.last} ni a binarios anteriores (Odin devolverá SW REV CHECK FAIL)."
            )
            return raw.copy(
                detectedFamily = family,
                bootloaderBinaryBit = blBit,
                compatibility = CompatibilityClassification.UNVERIFIED,
                compatibilityReasons = reasons,
                securityNotes = securityNotes,
                technicalGuidance = buildTechnicalGuidance(
                    raw = raw,
                    family = family,
                    exactModel = exactModel,
                    blBit = blBit,
                    supportTier = com.example.domain.model.SupportTier.EXPERIMENTAL
                )
            )
        }

        // 5. Within documented Extreme Syndicate range (S9/S9+: U1..U8 including [2022] U8; Note9: U1..U5)
        reasons.add("Hardware verificado: $exactModel (${family.displayName}) con Qualcomm Snapdragon 845 (sdm845).")
        if ((family == SupportedFamily.S9 || family == SupportedFamily.S9_PLUS) && blBit == 8) {
            reasons.add(
                "Compatibilidad documentada parcial para Bit U8 (${raw.bootloaderRevision}): verificada en la rama [2022][ROOT] Extreme Syndicate (XDA elliwigy / jrkruse). Requiere exactamente COMBINATION_FAC_FA80_${exactModel.removePrefix("SM-")}U8... (ej. G965USQU8ATH1) + BootSwap U8 (boot.img/recovery.img extraídos de ese Combination U8)."
            )
        } else {
            reasons.add(
                "Compatibilidad documentada para Bit U$blBit (${raw.bootloaderRevision}) dentro del rango Extreme Syndicate (U${documentedRange.first}–U${documentedRange.last})."
            )
        }

        val partialConditions = mutableListOf<String>()

        if (!raw.androidVersion.startsWith("8.1")) {
            partialConditions.add(
                "Sistema actual Android ${raw.androidVersion} (One UI): el procedimiento original exige flashear Combination U$blBit + System/Vendor Android 8.1 Oreo de Extreme Syndicate (provoca borrado total de /data; NO degrada el bit de bootloader U$blBit)."
            )
        }

        if (raw.batteryPercent in 0 until MIN_SAFE_BATTERY_PERCENT) {
            partialConditions.add(
                "Batería al ${raw.batteryPercent}%: carga al menos al $MIN_SAFE_BATTERY_PERCENT% antes de iniciar flasheos."
            )
        }

        if (raw.availableStorageBytes in 1 until MIN_RECOMMENDED_STORAGE_BYTES) {
            val freeGb = raw.availableStorageBytes / (1024.0 * 1024.0 * 1024.0)
            partialConditions.add(
                String.format(
                    Locale.US,
                    "Espacio libre %.2f GB: se recomiendan >= 6.0 GB para imágenes System/Vendor Oreo y respaldos.",
                    freeGb
                )
            )
        }

        val hasBridgeOrAdb = raw.adbConnectionState.contains("Conectado", ignoreCase = true) ||
            raw.adbConnectionState.contains("device", ignoreCase = true)
        if (!hasBridgeOrAdb) {
            partialConditions.add(
                "Transporte externo requerido: conecta un PC Windows con Odin 3.13.1+ parcheado y ExtremeRoot Bridge (o un segundo teléfono Android anfitrión por USB OTG + Termux Heimdall ARM64 para pruebas e imágenes sin comprimir)."
            )
        }

        // Architectural / Real-world limitations of Extreme Syndicate always apply
        partialConditions.add(
            "Limitaciones inherentes de Extreme Syndicate: el bootloader sigue bloqueado por hardware, la carga queda limitada al ~80% tras la transición Combination/BootSwap, usa SuperSU (sin Magisk ni Play Integrity) y puede restringir Samsung Pay, Carpeta Segura y biometría."
        )

        securityNotes.add("Anti-rollback e-fuse: solo se aceptará Combination Firmware y BootSwap con bit binario exacto U$blBit para $exactModel. Nunca intentes degradar por debajo de U$blBit.")
        securityNotes.add("El flasheo de Combination y System/Vendor Android 8.1 Oreo borrará la partición /data (copia de seguridad obligatoria previa).")

        // Strictly avoid falsely labeling stock Android 9/10/11 or unbridged devices as full COMPATIBLE
        val hasAllPrerequisites = raw.androidVersion.startsWith("8.1") &&
            hasBridgeOrAdb &&
            (raw.batteryPercent < 0 || raw.batteryPercent >= MIN_SAFE_BATTERY_PERCENT) &&
            (raw.availableStorageBytes == 0L || raw.availableStorageBytes >= MIN_RECOMMENDED_STORAGE_BYTES) &&
            blBit <= 7

        val finalClassification = if (hasAllPrerequisites) {
            CompatibilityClassification.COMPATIBLE
        } else {
            CompatibilityClassification.PARTIAL
        }
        val supportTier = if (hasAllPrerequisites) {
            com.example.domain.model.SupportTier.DOCUMENTED_FULL
        } else {
            com.example.domain.model.SupportTier.DOCUMENTED_PARTIAL
        }

        return raw.copy(
            detectedFamily = family,
            bootloaderBinaryBit = blBit,
            compatibility = finalClassification,
            compatibilityReasons = reasons + partialConditions,
            securityNotes = securityNotes,
            technicalGuidance = buildTechnicalGuidance(raw, family, exactModel, blBit, supportTier)
        )
    }

    fun buildTechnicalGuidance(
        raw: DeviceDiagnostics,
        family: SupportedFamily?,
        exactModel: String?,
        blBit: Int?,
        supportTier: com.example.domain.model.SupportTier = com.example.domain.model.SupportTier.UNVERIFIED_INPUT
    ): SyndicateTechnicalGuidance {
        val modelDisplay = exactModel ?: raw.model
        val modelShort = (exactModel ?: "SM-G965U").removePrefix("SM-")
        val comboPattern = if (blBit != null) {
            "COMBINATION_FAC_FA80_${modelShort}U${blBit}... (ej. G965USQU8ATH1 para S9+ U8)"
        } else {
            "COMBINATION_FAC_FA80_${modelShort}U<bit>..."
        }
        val bootswapPattern = if (blBit != null) {
            "BootSwap U$blBit ($modelShort, boot.img + recovery.img del Combination U$blBit empaquetados en .tar/.tar.md5)"
        } else {
            "BootSwap U<bit> coincidente con $modelShort"
        }

        val blSummary = when {
            family == null ->
                "El método Extreme Syndicate fue creado exclusivamente para Snapdragon 845 (SM-G960U/U1/W, SM-G965U/U1/W, SM-N960U/U1/W)."
            blBit == null ->
                "No se ha leído ro.bootloader todavía; sin ese dato no es posible determinar el bit anti-rollback U."
            family == SupportedFamily.S9_PLUS && blBit == 8 ->
                "Tu $modelDisplay (${raw.androidVersion}, compilación ${raw.buildNumber}) tiene bootloader ${raw.bootloaderRevision} (Bit U8 / Binary 8). Documentación verificada [2022][ROOT] Extreme Syndicate confirma soporte hasta U8 usando Combination Bit 8 ($comboPattern) y BootSwap U8. Se diagnostica como 'Compatibilidad parcial' porque exige migrar de Android ${raw.androidVersion} a Oreo 8.1, aportar ambos paquetes U8 exactos y aceptar las restricciones del exploit."
            blBit in documentedRangeFor(family) ->
                "$modelDisplay con Bit U$blBit está dentro del rango documentado (U${documentedRangeFor(family).first}–U${documentedRangeFor(family).last}) de Extreme Syndicate, sujeto a contar con el Combination y BootSwap exactos U$blBit."
            blBit in unverifiedUpperRangeFor(family) ->
                "$modelDisplay con Bit U$blBit está en la zona EXPERIMENTAL: existen Combination oficiales en algunos modelos, pero el soporte completo BootSwap/Root Extreme Syndicate no está garantizado ni comprobado."
            else ->
                "$modelDisplay con Bit U$blBit excede las revisiones documentadas y está bloqueado contra degradación por e-fuse anti-rollback."
        }

        return SyndicateTechnicalGuidance(
            supportTier = supportTier,
            documentedCombinationPattern = comboPattern,
            documentedBootSwapPattern = bootswapPattern,
            bootloaderDiagnosisSummary = blSummary,
            bootloaderRevisionMatrix = listOf(
                "Compatibilidad documentada — Galaxy S9 (SM-G960U/U1/W) y S9+ (SM-G965U/U1/W): U1–U7 (lanzamiento 2020) y U8 (actualización [2022] con COMBINATION U8 + BootSwap U8).",
                "Compatibilidad documentada — Galaxy Note9 (SM-N960U/U1/W): U1–U5.",
                "Compatibilidad experimental / no comprobada: S9/S9+ U9 y Note9 U6–U9 (requiere comprobación manual en XDA del par exacto Combination + BootSwap del mismo bit).",
                "Incompatibilidad confirmada: Exynos 9810, modelos fuera de lista, revisiones U10+ o cualquier intento de degradar bootloader (< bit U${blBit ?: "actual"}, bloqueado por e-fuse / SW REV CHECK FAIL)."
            ),
            classificationLegend = listOf(
                "Compatibilidad documentada (Parcial): hardware Snapdragon 845 + bit soportado (ej. SM-G965U Bit U8), pero requiere downgrade de OS a Android 8.1 Oreo con Combination U${blBit ?: "<bit>"} + BootSwap U${blBit ?: "<bit>"}, borrado de /data y transporte PC/host.",
                "Compatibilidad experimental / no comprobada: falta lectura de ro.bootloader o el bit U está en zona superior (S9/S9+ U9, Note9 U6–U9) sin verificación completa.",
                "Incompatibilidad confirmada: modelo no soportado, SoC Exynos, degradación de bit o revisión U10+."
            ),
            methodLimitations = listOf(
                "No desbloquea el bootloader por hardware (OEM Unlock sigue bloqueado); explota firmware de fábrica Combination + BootSwap manteniendo Knox intacto.",
                "Límite de batería al ~80%: consecuencia conocida del kernel/entorno Combination utilizado en el intercambio de arranque.",
                "Android 8.1 Oreo obligatorio como entorno de destino (si estás en Android 9 o 10 One UI pierdes funciones recientes y se borra /data).",
                "Usa SuperSU (system-root) y FlashFire en vez de Magisk systemless: falla SafetyNet / Play Integrity, Google Pay, Samsung Pay y Carpeta Segura.",
                "Posibles restricciones en MTP USB, lector de huellas o cámara frontal según versión del BootSwap."
            ),
            heimdallOtgFeasibleParts = listOf(
                "Requiere un SEGUNDO teléfono Android anfitrión (con USB OTG) + cable OTG conectado al SM-G965U apagado en Download Mode (Volumen Abajo + Bixby + USB).",
                "Con Termux + termux-usb + Heimdall ARM64 (ej. Heimdall-Termux-NoRoot) SÍ es posible ejecutar 'heimdall detect', leer la tabla PIT ('print-pit') y probar comunicación no destructiva sobre USB 04E8:685D.",
                "También SÍ es posible usar ADB ARM64 desde Termux por OTG una vez iniciado el Firmware Combination con depuración USB activa.",
                "Teóricamente puede flashear particiones sueltas descomprimidas (boot.img, recovery.img, system.img sin compresión .lz4) mapeando cada partición al PIT exacto."
            ),
            heimdallOtgBlockers = listOf(
                "Imposible autohospedarse: el SM-G965U no puede flashearse a sí mismo mientras está en Android o Download Mode; siempre hace falta un equipo anfitrión (PC o segundo Android).",
                "Heimdall NO acepta archivos Odin .tar.md5 ni imágenes comprimidas .img.lz4 directamente: exige extraer el tar, descomprimir lz4 y asignar particiones PIT una por una.",
                "Heimdall upstream (libusb/protocolo Loke) suele fallar o colgarse en handshakes/transferencias grandes de Snapdragon sdm845 frente a Odin 3.13.1+ parcheado en Windows.",
                "Los scripts Root_Installer.bat y Odin3.exe no se ejecutan en Android; requieren traducción manual de comandos ADB en Termux o usar PC Windows con ExtremeRoot Bridge."
            ),
            architectureSteps = listOf(
                SyndicateArchitectureStep(
                    component = "1. Combination Firmware (FA80 / FA81)",
                    roleEs = "Binario de diagnóstico de fábrica Samsung del mismo modelo y exactamente del mismo bit binario U (ej. COMBINATION_FAC_FA80_G965USQU8ATH1).",
                    limitationEs = "No es un sistema para uso diario; habilita ADB con privilegios de diagnóstico y fija el tope de carga al 80%."
                ),
                SyndicateArchitectureStep(
                    component = "2. Root Installer (ADB / Script)",
                    roleEs = "Conjunto de comandos ADB que empuja binarios temporales y configura entorno de lectura/escritura sobre el Combination en ejecución.",
                    limitationEs = "En paquetes Windows viene como .bat; requiere revisión manual antes de ejecutarse."
                ),
                SyndicateArchitectureStep(
                    component = "3. BootSwap (.tar.md5)",
                    roleEs = "Paquete Odin que intercambia imágenes boot y recovery compatibles manteniendo la firma requerida por el bootloader bloqueado.",
                    limitationEs = "Debe coincidir exactamente con el modelo y bit U; si falta o no corresponde provoca bootloop o SW REV CHECK FAIL."
                ),
                SyndicateArchitectureStep(
                    component = "4. Base Android 8.1 Oreo (System / Vendor / ODM_Root.zip)",
                    roleEs = "Imágenes modificadas de /system, /vendor y parches ODM_Root.zip que reemplazan el Combination por Android 8.1 Oreo con soporte root.",
                    limitationEs = "Obliga a quedarse en Android 8.1 Oreo (no mantiene Android 10 / One UI) y requiere restablecimiento de /data."
                ),
                SyndicateArchitectureStep(
                    component = "5. FlashFire",
                    roleEs = "Herramienta instalada en el teléfono que aplica ZIPs e imágenes /system /vendor dentro del entorno sin necesitar TWRP.",
                    limitationEs = "App legacy dependiente de Android Oreo y acceso root previo."
                ),
                SyndicateArchitectureStep(
                    component = "6. SuperSU",
                    roleEs = "Gestor de permisos su (uid=0) integrado en sistema para conceder privilegios root tras completar el procedimiento.",
                    limitationEs = "Root en partición /system (no systemless como Magisk); rompe apps bancarias y SafetyNet."
                )
            ),
            officialSources = listOf(
                OriginalSourceReference(
                    title = "XDA Forums — [2022][ROOT] [Extreme Syndicate] Galaxy S9/S9+/Note9 (elliwigy / jrkruse)",
                    url = "https://xdaforums.com/c/samsung-galaxy-s9-plus.7635/",
                    descriptionEs = "Hilo principal y sección oficial S9+ para revisiones BootSwap, Combination U7/U8 y avisos de limitaciones."
                ),
                OriginalSourceReference(
                    title = "XDA Forums — Sección Samsung Galaxy S9 (SM-G960U/U1/W)",
                    url = "https://xdaforums.com/c/samsung-galaxy-s9.7634/",
                    descriptionEs = "Documentación Extreme Syndicate específica para S9 Snapdragon."
                ),
                OriginalSourceReference(
                    title = "XDA Forums — Sección Samsung Galaxy Note9 (SM-N960U/U1/W)",
                    url = "https://xdaforums.com/c/samsung-galaxy-note-9.8012/",
                    descriptionEs = "Documentación Extreme Syndicate y estado de revisiones U5–U9 en Note9."
                ),
                OriginalSourceReference(
                    title = "GitHub — Benjamin-Dobell/Heimdall (Protocolo Loke/Odin multiplataforma)",
                    url = "https://github.com/Benjamin-Dobell/Heimdall",
                    descriptionEs = "Código fuente oficial de Heimdall para compilación ARM64 y referencia del protocolo USB 04E8:685D."
                ),
                OriginalSourceReference(
                    title = "GitHub — Heimdall-Termux-NoRoot (Uso USB OTG con termux-usb)",
                    url = "https://github.com/sameenataj427-collab/Heimdall-Termux-NoRoot",
                    descriptionEs = "Wrapper comunitario ARM64 para ejecutar Heimdall desde un Android anfitrión sin root vía descriptor USB OTG."
                ),
                OriginalSourceReference(
                    title = "SamFW — Catálogo de verificación Stock & Combination Samsung",
                    url = "https://samfw.com/",
                    descriptionEs = "Consulta de cadenas de compilación oficiales y verificación del bit binario U antes de descargar."
                )
            )
        )
    }
}
