package com.example.data.packages

import com.example.data.diagnostics.CompatibilityAnalyzer
import com.example.domain.model.IntegrityStatus
import com.example.domain.model.SupportedFamily
import com.example.domain.model.SyndicateComponentType
import java.io.File

object PackageClassifier {

    data class ClassificationResult(
        val componentType: SyndicateComponentType,
        val targetFamily: SupportedFamily?,
        val modelTag: String?,
        val detectedBootloaderBit: Int?,
        val isExecutableQuarantined: Boolean,
        val initialIntegrityNote: String
    )

    fun classify(fileName: String, extension: String, headerBytes: ByteArray): ClassificationResult {
        val lower = fileName.lowercase()
        val upper = fileName.uppercase()

        val family = when {
            upper.contains("G960") || upper.contains("STARQLTE") -> SupportedFamily.S9
            upper.contains("G965") || upper.contains("STAR2QLTE") -> SupportedFamily.S9_PLUS
            upper.contains("N960") || upper.contains("CROWNQLTE") -> SupportedFamily.NOTE9
            else -> null
        }

        val modelRegex = Regex("""SM-[GN]96[05](?:U1|U|W)|[GN]96[05](?:U1|U|W)""")
        val modelTag = modelRegex.find(upper)?.value?.let {
            if (it.startsWith("SM-")) it else "SM-$it"
        }

        val blMatch = Regex("""([GN]96[05](?:U1|U|W)[A-Z0-9]{2}[US][0-9A-Z][A-Z0-9]{4})""").find(upper)
        val blBit = blMatch?.value?.let { CompatibilityAnalyzer.parseBootloaderRevision(it).binaryVersion }

        val componentType = when {
            lower.contains("combination") -> SyndicateComponentType.COMBINATION_FIRMWARE
            lower.contains("root_installer") || lower.contains("rootinstaller") || lower.contains("root_install") ->
                SyndicateComponentType.ROOT_INSTALLER
            lower.contains("bootswap") || lower.contains("boot_swap") ->
                SyndicateComponentType.BOOTSWAP
            lower.contains("odm_root") || lower.contains("odmroot") ->
                SyndicateComponentType.ODM_ROOT
            lower.contains("supersu") || lower.contains("eu.chainfire.supersu") ->
                SyndicateComponentType.SUPERSU
            lower.contains("flashfire") ->
                SyndicateComponentType.FLASHFIRE
            lower.contains("odin") || extension == "dll" ->
                SyndicateComponentType.ODIN_TOOLS
            lower.contains("driver") || lower.contains("samsung_usb") ->
                SyndicateComponentType.DRIVER_PACKAGE
            lower.startsWith("system") && (extension == "img" || extension == "tar" || extension == "md5" || extension == "lz4") ->
                SyndicateComponentType.SYSTEM_IMAGE
            lower.startsWith("vendor") && (extension == "img" || extension == "tar" || extension == "md5" || extension == "lz4") ->
                SyndicateComponentType.VENDOR_IMAGE
            lower.contains("system.img") -> SyndicateComponentType.SYSTEM_IMAGE
            lower.contains("vendor.img") -> SyndicateComponentType.VENDOR_IMAGE
            else -> SyndicateComponentType.AUXILIARY_FILE
        }

        val isExec = extension == "bat" || extension == "exe"
        val headerNote = inspectMagicHeader(extension, headerBytes)

        return ClassificationResult(
            componentType = componentType,
            targetFamily = family,
            modelTag = modelTag,
            detectedBootloaderBit = blBit,
            isExecutableQuarantined = isExec,
            initialIntegrityNote = headerNote
        )
    }

    private fun inspectMagicHeader(extension: String, header: ByteArray): String {
        if (header.isEmpty()) return "Archivo vacío"
        return when (extension) {
            "zip", "apk" -> {
                val isZip = header.size >= 4 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
                if (isZip) "Cabecera ZIP/APK válida (PK)" else "Cabecera ZIP no estándar"
            }
            "rar" -> {
                val isRar = header.size >= 4 && header[0] == 0x52.toByte() &&
                    header[1] == 0x61.toByte() && header[2] == 0x72.toByte() && header[3] == 0x21.toByte()
                if (isRar) "Cabecera RAR válida (Rar!)" else "Cabecera RAR inválida"
            }
            "lz4" -> {
                val isLz4 = header.size >= 4 &&
                    header[0] == 0x04.toByte() && header[1] == 0x22.toByte() &&
                    header[2] == 0x4D.toByte() && header[3] == 0x18.toByte()
                if (isLz4) "Cabecera LZ4 Frame válida (Samsung .lz4)" else "Cabecera LZ4 Frame inválida"
            }
            "img" -> {
                val isSparse = header.size >= 4 &&
                    header[0] == 0x3A.toByte() && header[1] == 0xFF.toByte() &&
                    header[2] == 0x26.toByte() && header[3] == 0xED.toByte()
                if (isSparse) "Imagen Android Sparse válida" else "Imagen binaria raw/ext4"
            }
            "exe", "dll" -> {
                val isPe = header.size >= 2 && header[0] == 0x4D.toByte() && header[1] == 0x5A.toByte()
                if (isPe) "Binario Windows PE válido (MZ)" else "Cabecera PE no detectada"
            }
            "bat" -> "Script batch Windows en cuarentena preventiva"
            "tar", "md5" -> "Archivo TAR / TAR.MD5 Samsung"
            else -> "Formato .$extension"
        }
    }

    fun integrityFor(
        extension: String,
        headerNote: String,
        md5Verified: Boolean?,
        isQuarantined: Boolean,
        sizeBytes: Long
    ): Pair<IntegrityStatus, String> {
        if (sizeBytes <= 0L) {
            return IntegrityStatus.CORRUPTED to "El archivo tiene 0 bytes."
        }
        if (isQuarantined) {
            return IntegrityStatus.QUARANTINED to "$headerNote. Bloqueado: no se ejecutará automáticamente."
        }
        if (md5Verified == false) {
            return IntegrityStatus.CORRUPTED to "Fallo en suma MD5 embebida de TAR.MD5."
        }
        if (headerNote.contains("inválida", ignoreCase = true) ||
            headerNote.contains("vacío", ignoreCase = true)
        ) {
            return IntegrityStatus.CORRUPTED to headerNote
        }
        val detail = if (md5Verified == true) {
            "$headerNote · MD5 interno verificado"
        } else {
            headerNote
        }
        return IntegrityStatus.VERIFIED to detail
    }
}
