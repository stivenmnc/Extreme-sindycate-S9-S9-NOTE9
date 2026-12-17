package com.example.data.diagnostics

import com.example.domain.model.BootloaderInfo
import com.example.domain.model.CompatibilityClassification
import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.DiagnosticSource
import com.example.domain.model.SupportedFamily

object CompatibilityAnalyzer {

    private const val MIN_RECOMMENDED_STORAGE_BYTES = 6L * 1024L * 1024L * 1024L // 6 GB
    private const val MIN_SAFE_BATTERY_PERCENT = 50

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

        // Typical Samsung S9/S9+/Note9 Snapdragon bootloader string:
        // e.g., G965USQS9FVA1, G960U1UEU7CSK1, N960USQU4DTF1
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

        // Fallback for slightly non-standard 12-14 char Samsung PDA/BL formats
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
                compatibility = CompatibilityClassification.UNDETERMINED,
                compatibilityReasons = listOf(
                    "No hay lectura de hardware disponible. Ejecuta 'Detectar dispositivo' o conecta por ExtremeRoot Bridge."
                )
            )
        }

        val normalizedModel = raw.model.trim().uppercase()
        val exactModel = SupportedFamily.exactSupportedModel(normalizedModel)
        val family = SupportedFamily.fromModel(normalizedModel)
        val blInfo = parseBootloaderRevision(raw.bootloaderRevision)
        val reasons = mutableListOf<String>()
        val securityNotes = mutableListOf<String>()

        // 1. Check strict model whitelist
        if (exactModel == null || family == null) {
            reasons.add(
                "Modelo '$normalizedModel' no pertenece a los perfiles soportados (SM-G960U/U1/W, SM-G965U/U1/W, SM-N960U/U1/W)."
            )
            return raw.copy(
                detectedFamily = null,
                bootloaderBinaryBit = blInfo.binaryVersion,
                compatibility = CompatibilityClassification.INCOMPATIBLE,
                compatibilityReasons = reasons,
                securityNotes = listOf("Bloqueo activo: Extreme Syndicate solo opera en variantes Snapdragon norteamericanas/canadienses específicas.")
            )
        }

        // 2. Check Snapdragon 845 SoC (never declare compatible solely from Snapdragon!)
        val platformText = "${raw.processor} ${raw.boardPlatform}".lowercase()
        val isSnapdragon845 = platformText.contains("sdm845") ||
            platformText.contains("qcom") ||
            platformText.contains("snapdragon 845") ||
            platformText.contains("qualcomm")

        if (!isSnapdragon845) {
            reasons.add(
                "Procesador '${raw.processor}' (${raw.boardPlatform}) no corresponde a Qualcomm Snapdragon 845 (sdm845). Posible variante Exynos."
            )
            return raw.copy(
                detectedFamily = family,
                bootloaderBinaryBit = blInfo.binaryVersion,
                compatibility = CompatibilityClassification.INCOMPATIBLE,
                compatibilityReasons = reasons,
                securityNotes = listOf("Los archivos Extreme Syndicate no son compatibles con placas Exynos o desconocidas.")
            )
        }

        // 3. Bootloader binary revision verification (anti-rollback protection)
        val blBit = blInfo.binaryVersion
        if (blBit == null) {
            reasons.add(
                "No se pudo determinar la revisión binaria del bootloader (${raw.bootloaderRevision}). Conecta el teléfono por ADB mediante ExtremeRoot Bridge para leer ro.bootloader."
            )
            return raw.copy(
                detectedFamily = family,
                bootloaderBinaryBit = null,
                compatibility = CompatibilityClassification.UNDETERMINED,
                compatibilityReasons = reasons,
                securityNotes = listOf("Nunca se debe asumir compatibilidad sin conocer la revisión exacta del bootloader.")
            )
        }

        val maxSupportedBit = when (family) {
            SupportedFamily.S9, SupportedFamily.S9_PLUS -> 7
            SupportedFamily.NOTE9 -> 5
        }

        if (blBit > maxSupportedBit) {
            reasons.add(
                "Revisión de bootloader U$blBit (${raw.bootloaderRevision}) supera el máximo soportado para ${family.displayName} (máximo U$maxSupportedBit)."
            )
            reasons.add(
                "Samsung bloquea por hardware (anti-rollback e-fuse) la degradación a binarios anteriores."
            )
            securityNotes.add("Operación bloqueada: no se intentará degradar el bootloader ni evadir protecciones de seguridad.")
            return raw.copy(
                detectedFamily = family,
                bootloaderBinaryBit = blBit,
                compatibility = CompatibilityClassification.INCOMPATIBLE,
                compatibilityReasons = reasons,
                securityNotes = securityNotes
            )
        }

        // 4. Evaluate extra requirements even when model + SoC + Bootloader bit are valid
        val requirements = mutableListOf<String>()
        reasons.add("Modelo verificado: $exactModel (${family.displayName}) con Snapdragon 845.")
        reasons.add("Revisión de bootloader U$blBit (${raw.bootloaderRevision}) dentro del rango Extreme Syndicate (<= U$maxSupportedBit).")

        if (!raw.androidVersion.startsWith("8.1")) {
            requirements.add(
                "Android actual ${raw.androidVersion}: el método requiere firmware Combination U$blBit y base Android 8.1 Oreo de Extreme Syndicate (con borrado completo de datos)."
            )
        }

        if (raw.batteryPercent in 0 until MIN_SAFE_BATTERY_PERCENT) {
            requirements.add(
                "Batería al ${raw.batteryPercent}%: se requiere al menos $MIN_SAFE_BATTERY_PERCENT% antes de flashear."
            )
        }

        if (raw.availableStorageBytes in 1 until MIN_RECOMMENDED_STORAGE_BYTES) {
            val freeGb = raw.availableStorageBytes / (1024.0 * 1024.0 * 1024.0)
            requirements.add(
                String.format("Espacio libre %.2f GB: se recomiendan al menos 6.0 GB para paquetes y copias de seguridad.", freeGb)
            )
        }

        if (!raw.adbConnectionState.contains("Conectado", ignoreCase = true) &&
            !raw.adbConnectionState.contains("device", ignoreCase = true)
        ) {
            requirements.add(
                "Conectar el dispositivo por USB a ExtremeRoot Bridge (PC Windows) con Depuración USB autorizada para habilitar flasheo Odin/ADB."
            )
        }

        securityNotes.add("El flasheo con Combination y System/Vendor Oreo borrará la partición /data (restablecimiento de fábrica).")
        securityNotes.add("Solo se aceptará Firmware Combination con bit binario exacto U$blBit para $exactModel.")

        val finalClassification = if (requirements.isEmpty()) {
            CompatibilityClassification.COMPATIBLE
        } else {
            CompatibilityClassification.COMPATIBLE_WITH_REQUIREMENTS
        }

        return raw.copy(
            detectedFamily = family,
            bootloaderBinaryBit = blBit,
            compatibility = finalClassification,
            compatibilityReasons = reasons + requirements,
            securityNotes = securityNotes
        )
    }
}
