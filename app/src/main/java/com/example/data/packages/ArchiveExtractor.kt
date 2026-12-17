package com.example.data.packages

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.WorkspaceManager
import com.example.domain.model.ImportedPackageRecord
import com.example.domain.model.IntegrityStatus
import com.example.domain.model.SupportedFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipInputStream

data class ImportOutcome(
    val records: List<ImportedPackageRecord>,
    val notes: List<String>
)

class ArchiveExtractor(
    private val context: Context,
    private val workspaceManager: WorkspaceManager
) {
    private val supportedExtensions = setOf("zip", "rar", "tar", "md5", "img", "lz4", "bat", "exe", "dll", "apk")

    suspend fun importFromUri(
        uri: Uri,
        activeDeviceFamily: SupportedFamily?
    ): ImportOutcome = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(uri) ?: "paquete_${System.currentTimeMillis()}.bin"
        val ext = resolveExtension(displayName)
        val notes = mutableListOf<String>()

        if (ext !in supportedExtensions) {
            notes.add("Extensión '.$ext' no soportada por el administrador de paquetes.")
        }

        val stagingDir = workspaceManager.stagingDirFor(UUID.randomUUID().toString().take(8))
        val stagedFile = File(stagingDir, sanitizeFileName(displayName))

        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(stagedFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: throw IllegalStateException("No se pudo abrir el flujo de lectura para $displayName.")

            val records = mutableListOf<ImportedPackageRecord>()

            when {
                ext == "zip" -> {
                    // Register the outer ZIP and also extract inner Extreme Syndicate components
                    records.add(storeAndRecordFile(stagedFile, displayName, activeDeviceFamily, md5Verified = null))
                    val extracted = extractZipSafely(stagedFile, File(stagingDir, "unzipped"))
                    notes.add("ZIP extraído: ${extracted.size} archivo(s) inspeccionados.")
                    extracted.forEach { innerFile ->
                        val innerExt = resolveExtension(innerFile.name)
                        if (innerExt in supportedExtensions || innerFile.name.endsWith(".tar.md5", ignoreCase = true)) {
                            val md5Ok = if (innerFile.name.endsWith(".tar.md5", ignoreCase = true)) {
                                verifyTarMd5Signature(innerFile).also {
                                    if (!it) notes.add("MD5 inválido en ${innerFile.name}")
                                }
                            } else null
                            records.add(storeAndRecordFile(innerFile, innerFile.name, activeDeviceFamily, md5Ok))
                            if (innerExt == "lz4") {
                                tryDecompressLz4AndRecord(innerFile, stagingDir, activeDeviceFamily, records, notes)
                            }
                        }
                    }
                }
                displayName.endsWith(".tar.md5", ignoreCase = true) || ext == "tar" || ext == "md5" -> {
                    val isTarMd5 = displayName.endsWith(".tar.md5", ignoreCase = true)
                    val md5Ok = if (isTarMd5) verifyTarMd5Signature(stagedFile) else null
                    if (md5Ok == false) {
                        notes.add("ADVERTENCIA: La firma MD5 embebida en $displayName no coincide.")
                    } else if (md5Ok == true) {
                        notes.add("Firma MD5 interna verificada correctamente en $displayName.")
                    }
                    records.add(storeAndRecordFile(stagedFile, displayName, activeDeviceFamily, md5Ok))

                    if (md5Ok != false) {
                        val extractedTar = extractTarSafely(stagedFile, File(stagingDir, "untarred"))
                        if (extractedTar.isNotEmpty()) {
                            notes.add("Contenido TAR analizado: ${extractedTar.size} archivo(s).")
                            extractedTar.forEach { inner ->
                                val innerExt = resolveExtension(inner.name)
                                if (innerExt in supportedExtensions) {
                                    records.add(storeAndRecordFile(inner, inner.name, activeDeviceFamily, null))
                                    if (innerExt == "lz4") {
                                        tryDecompressLz4AndRecord(inner, stagingDir, activeDeviceFamily, records, notes)
                                    }
                                }
                            }
                        }
                    }
                }
                ext == "lz4" -> {
                    val headerInfo = Lz4FrameDecoder.inspectHeader(stagedFile)
                    notes.add("${displayName}: ${headerInfo.detail}")
                    records.add(storeAndRecordFile(stagedFile, displayName, activeDeviceFamily, null))
                    if (headerInfo.isValidLz4Frame) {
                        tryDecompressLz4AndRecord(stagedFile, stagingDir, activeDeviceFamily, records, notes)
                    }
                }
                ext == "rar" -> {
                    records.add(storeAndRecordFile(stagedFile, displayName, activeDeviceFamily, null))
                    notes.add("Paquete .RAR registrado y verificado con SHA-256. Para extracción RAR sólida/RAR5, usa ExtremeRoot Bridge en Windows o importa los archivos extraídos.")
                }
                else -> {
                    records.add(storeAndRecordFile(stagedFile, displayName, activeDeviceFamily, null))
                }
            }

            ImportOutcome(records = records, notes = notes)
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    private fun tryDecompressLz4AndRecord(
        lz4File: File,
        stagingDir: File,
        activeDeviceFamily: SupportedFamily?,
        records: MutableList<ImportedPackageRecord>,
        notes: MutableList<String>
    ) {
        val outName = if (lz4File.name.endsWith(".lz4", ignoreCase = true)) {
            lz4File.name.dropLast(4)
        } else {
            "${lz4File.name}.out"
        }
        val outFile = File(File(stagingDir, "lz4_decoded"), outName)
        val result = Lz4FrameDecoder.decompressToFile(lz4File, outFile)
        notes.add("${lz4File.name} -> $outName: ${result.message}")
        if (result.success && result.outputFile != null) {
            records.add(storeAndRecordFile(result.outputFile, outName, activeDeviceFamily, md5Verified = null))
        }
    }

    private fun storeAndRecordFile(
        sourceFile: File,
        originalName: String,
        activeDeviceFamily: SupportedFamily?,
        md5Verified: Boolean?
    ): ImportedPackageRecord {
        val ext = if (originalName.endsWith(".tar.md5", ignoreCase = true)) {
            "tar.md5"
        } else {
            resolveExtension(originalName)
        }
        val header = readHeaderBytes(sourceFile, 64)
        val sha256 = computeSha256(sourceFile)
        val size = sourceFile.length()

        val classification = PackageClassifier.classify(originalName, resolveExtension(originalName), header)
        val effectiveFamily = classification.targetFamily ?: activeDeviceFamily

        val targetDir = workspaceManager.targetFolderFor(effectiveFamily, classification.componentType)
        val safeName = sanitizeFileName(originalName)
        val destination = File(targetDir, safeName)
        sourceFile.copyTo(destination, overwrite = true)

        val (status, detail) = PackageClassifier.integrityFor(
            extension = resolveExtension(originalName),
            headerNote = classification.initialIntegrityNote,
            md5Verified = md5Verified,
            isQuarantined = classification.isExecutableQuarantined,
            sizeBytes = size
        )

        val relativePath = destination.relativeTo(workspaceManager.rootDir).path

        return ImportedPackageRecord(
            fileName = safeName,
            extension = ext,
            sha256 = sha256,
            sizeBytes = size,
            targetFamily = classification.targetFamily,
            modelTag = classification.modelTag,
            detectedBootloaderBit = classification.detectedBootloaderBit,
            componentType = classification.componentType,
            integrityStatus = status,
            integrityDetail = detail,
            localRelativePath = relativePath,
            isExecutableQuarantined = classification.isExecutableQuarantined,
            userApprovedExecution = false,
            importedAtMillis = System.currentTimeMillis()
        )
    }

    private fun extractZipSafely(zipFile: File, destDir: File): List<File> {
        if (!destDir.exists()) destDir.mkdirs()
        val canonicalDest = destDir.canonicalPath
        val extracted = mutableListOf<File>()

        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val outFile = File(destDir, entry.name)
                    if (outFile.canonicalPath.startsWith(canonicalDest + File.separator)) {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos ->
                            zis.copyTo(fos, bufferSize = 32 * 1024)
                        }
                        extracted.add(outFile)
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return extracted
    }

    /**
     * Parses POSIX USTAR 512-byte TAR headers safely with Zip-Slip prevention.
     */
    private fun extractTarSafely(tarFile: File, destDir: File): List<File> {
        if (!destDir.exists()) destDir.mkdirs()
        val canonicalDest = destDir.canonicalPath
        val extracted = mutableListOf<File>()
        val header = ByteArray(512)

        BufferedInputStream(FileInputStream(tarFile)).use { bis ->
            while (true) {
                val read = readFully(bis, header)
                if (read < 512 || header.all { it == 0.toByte() }) break

                val name = parseNullTerminatedAscii(header, 0, 100)
                val sizeOctal = parseNullTerminatedAscii(header, 124, 12).trim()
                val typeFlag = header[156].toInt().toChar()
                val entrySize = sizeOctal.toLongOrNull(8) ?: break

                val padding = ((512 - (entrySize % 512)) % 512)
                if ((typeFlag == '0' || typeFlag == '\u0000') && name.isNotBlank() && entrySize >= 0L) {
                    val outFile = File(destDir, File(name).name)
                    if (outFile.canonicalPath.startsWith(canonicalDest + File.separator)) {
                        FileOutputStream(outFile).use { fos ->
                            copyExactBytes(bis, fos, entrySize)
                        }
                        extracted.add(outFile)
                    } else {
                        skipExactBytes(bis, entrySize)
                    }
                } else {
                    skipExactBytes(bis, entrySize)
                }
                skipExactBytes(bis, padding)
            }
        }
        return extracted
    }

    /**
     * Verifies Samsung .tar.md5 trailing MD5 signature line (<32-hex-md5>  <filename>\n).
     */
    private fun verifyTarMd5Signature(file: File): Boolean {
        if (file.length() < 128) return false
        return runCatching {
            val tailSize = minOf(256L, file.length()).toInt()
            val tailBytes = ByteArray(tailSize)
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(file.length() - tailSize)
                raf.readFully(tailBytes)
            }
            val tailText = String(tailBytes, Charsets.US_ASCII)
            val md5LineMatch = Regex("""([0-9a-fA-F]{32})\s+[^\r\n]+\r?\n?$""").find(tailText)
                ?: return false
            val expectedMd5 = md5LineMatch.groupValues[1].lowercase()
            val footerLength = md5LineMatch.value.toByteArray(Charsets.US_ASCII).size
            val payloadLength = file.length() - footerLength
            if (payloadLength <= 0L) return false

            val digest = MessageDigest.getInstance("MD5")
            val buffer = ByteArray(64 * 1024)
            var remaining = payloadLength
            FileInputStream(file).use { fis ->
                while (remaining > 0L) {
                    val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                    val count = fis.read(buffer, 0, toRead)
                    if (count <= 0) break
                    digest.update(buffer, 0, count)
                    remaining -= count
                }
            }
            val actualMd5 = digest.digest().joinToString("") { "%02x".format(it) }
            actualMd5 == expectedMd5
        }.getOrDefault(false)
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        FileInputStream(file).use { fis ->
            while (true) {
                val read = fis.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun readHeaderBytes(file: File, maxBytes: Int): ByteArray {
        val len = minOf(maxBytes.toLong(), file.length()).toInt()
        if (len <= 0) return ByteArray(0)
        val bytes = ByteArray(len)
        FileInputStream(file).use { it.read(bytes, 0, len) }
        return bytes
    }

    private fun readFully(input: BufferedInputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val count = input.read(buffer, total, buffer.size - total)
            if (count == -1) break
            total += count
        }
        return total
    }

    private fun copyExactBytes(input: BufferedInputStream, output: FileOutputStream, count: Long) {
        val buffer = ByteArray(32 * 1024)
        var remaining = count
        while (remaining > 0L) {
            val toRead = minOf(buffer.size.toLong(), remaining).toInt()
            val read = input.read(buffer, 0, toRead)
            if (read <= 0) break
            output.write(buffer, 0, read)
            remaining -= read
        }
    }

    private fun skipExactBytes(input: BufferedInputStream, count: Long) {
        var remaining = count
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped <= 0L) {
                if (input.read() == -1) break
                remaining--
            } else {
                remaining -= skipped
            }
        }
    }

    private fun parseNullTerminatedAscii(bytes: ByteArray, offset: Int, length: Int): String {
        val end = (offset until (offset + length)).firstOrNull { bytes[it] == 0.toByte() }
            ?: (offset + length)
        return String(bytes, offset, end - offset, Charsets.US_ASCII)
    }

    private fun resolveDisplayName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun resolveExtension(name: String): String {
        return name.substringAfterLast('.', "").lowercase()
    }

    private fun sanitizeFileName(name: String): String {
        return name.replace(Regex("[^A-Za-z0-9._-]"), "_")
    }
}
