package com.example.data.downloads

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import com.example.data.local.WorkspaceManager
import com.example.domain.model.DownloadCatalogItem
import com.example.domain.model.DownloadTransferStatus
import com.example.domain.model.DownloadVerificationState
import com.example.domain.model.ExactSamsungModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class DownloadCompletionResult(
    val updatedItem: DownloadCatalogItem,
    val message: String
)

class ResumableDownloader(
    private val context: Context,
    private val workspaceManager: WorkspaceManager
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun getAvailableWorkspaceBytes(): Long {
        val statFs = StatFs(workspaceManager.rootDir.path)
        return statFs.availableBytes
    }

    suspend fun downloadOrResume(
        item: DownloadCatalogItem,
        selectedModel: ExactSamsungModel?,
        isCancelledOrPaused: () -> Boolean,
        isPauseRequested: () -> Boolean,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): DownloadCompletionResult = withContext(Dispatchers.IO) {
        val url = item.directDownloadUrl
            ?: return@withContext DownloadCompletionResult(
                item.copy(transferStatus = DownloadTransferStatus.FAILED),
                "Este recurso solo tiene referencia documental; añade un enlace directo verificado en Source Manager o importa desde USB OTG."
            )

        val targetModel = selectedModel ?: item.compatibleModels.firstOrNull()
        val destDir = workspaceManager.downloadTargetDir(
            category = item.category,
            exactModel = targetModel,
            quarantined = item.isUnknownExecutable,
            verified = false
        )
        val fileName = sanitizeFileName(
            url.substringAfterLast('/').substringBefore('?').ifBlank { "${item.id}.bin" }
        )
        val partFile = File(destDir, "$fileName.part")
        val finalFile = File(destDir, fileName)

        // Pre-flight storage check
        val freeBytes = getAvailableWorkspaceBytes()
        val safetyReserve = 128L * 1024L * 1024L
        if (item.sizeBytes > 0L && freeBytes < item.sizeBytes + safetyReserve) {
            return@withContext DownloadCompletionResult(
                item.copy(transferStatus = DownloadTransferStatus.FAILED),
                "Espacio insuficiente en dispositivo para descargar ${fileName}."
            )
        }

        val existingBytes = if (partFile.exists()) partFile.length() else 0L
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", "ExtremeRootManager-Downloader/2.0")
        if (existingBytes > 0L) {
            reqBuilder.header("Range", "bytes=$existingBytes-")
        }

        try {
            client.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful && response.code != 206) {
                    return@withContext DownloadCompletionResult(
                        item.copy(transferStatus = DownloadTransferStatus.FAILED),
                        "Servidor respondió HTTP ${response.code} para $fileName."
                    )
                }

                val isResumed = response.code == 206
                val contentLength = response.body?.contentLength() ?: -1L
                val totalExpected = when {
                    isResumed && contentLength > 0L -> existingBytes + contentLength
                    contentLength > 0L -> contentLength
                    item.sizeBytes > 0L -> item.sizeBytes
                    else -> 0L
                }

                if (totalExpected > 0L && freeBytes < (totalExpected - existingBytes) + safetyReserve) {
                    return@withContext DownloadCompletionResult(
                        item.copy(transferStatus = DownloadTransferStatus.FAILED),
                        "Espacio disponible insuficiente para completar la descarga."
                    )
                }

                if (!isResumed && partFile.exists()) {
                    partFile.delete()
                }

                var downloaded = if (isResumed) existingBytes else 0L
                onProgress(downloaded, totalExpected)

                val bodyStream = response.body?.byteStream()
                    ?: return@withContext DownloadCompletionResult(
                        item.copy(transferStatus = DownloadTransferStatus.FAILED),
                        "Flujo de descarga vacío."
                    )

                FileOutputStream(partFile, isResumed).use { fos ->
                    val buffer = ByteArray(32 * 1024)
                    var lastEmit = System.currentTimeMillis()
                    while (true) {
                        if (isCancelledOrPaused()) {
                            fos.flush()
                            val paused = isPauseRequested()
                            if (!paused) {
                                partFile.delete()
                            }
                            return@withContext DownloadCompletionResult(
                                item.copy(
                                    transferStatus = if (paused) DownloadTransferStatus.PAUSED else DownloadTransferStatus.CANCELLED,
                                    downloadedBytes = if (paused) downloaded else 0L,
                                    totalBytes = totalExpected
                                ),
                                if (paused) "Descarga pausada en $downloaded bytes." else "Descarga cancelada."
                            )
                        }
                        val read = bodyStream.read(buffer)
                        if (read == -1) break
                        fos.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 200L) {
                            onProgress(downloaded, totalExpected)
                            lastEmit = now
                        }
                    }
                    fos.flush()
                }

                // Verify byte count if expected size was known
                if (totalExpected > 0L && downloaded != totalExpected) {
                    return@withContext DownloadCompletionResult(
                        item.copy(
                            transferStatus = DownloadTransferStatus.FAILED,
                            verificationState = DownloadVerificationState.CORRUPTED,
                            downloadedBytes = downloaded,
                            totalBytes = totalExpected
                        ),
                        "Archivo incompleto o corrupto ($downloaded / $totalExpected bytes)."
                    )
                }

                if (finalFile.exists()) finalFile.delete()
                partFile.renameTo(finalFile)

                return@withContext finalizeAndVerifyFile(item, finalFile, targetModel)
            }
        } catch (ce: CancellationException) {
            val paused = isPauseRequested()
            if (!paused) partFile.delete()
            return@withContext DownloadCompletionResult(
                item.copy(
                    transferStatus = if (paused) DownloadTransferStatus.PAUSED else DownloadTransferStatus.CANCELLED,
                    downloadedBytes = if (paused && partFile.exists()) partFile.length() else 0L
                ),
                if (paused) "Descarga pausada." else "Descarga cancelada."
            )
        } catch (e: Exception) {
            return@withContext DownloadCompletionResult(
                item.copy(
                    transferStatus = DownloadTransferStatus.FAILED,
                    downloadedBytes = if (partFile.exists()) partFile.length() else item.downloadedBytes
                ),
                "Error de red durante descarga: ${e.message ?: "fallo desconocido"}"
            )
        }
    }

    suspend fun importFromUsbOtgOrUri(
        uri: Uri,
        targetItem: DownloadCatalogItem,
        selectedModel: ExactSamsungModel?
    ): DownloadCompletionResult = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(uri) ?: "${targetItem.id}.bin"
        val targetModel = selectedModel ?: targetItem.compatibleModels.firstOrNull()
        val isExec = displayName.lowercase().let { it.endsWith(".exe") || it.endsWith(".bat") || it.endsWith(".sh") }
        val destDir = workspaceManager.downloadTargetDir(
            category = targetItem.category,
            exactModel = targetModel,
            quarantined = isExec,
            verified = false
        )
        val destFile = File(destDir, sanitizeFileName(displayName))
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        } ?: return@withContext DownloadCompletionResult(
            targetItem,
            "No se pudo leer el archivo seleccionado desde USB OTG / almacenamiento."
        )

        finalizeAndVerifyFile(
            targetItem.copy(isUnknownExecutable = isExec),
            destFile,
            targetModel
        )
    }

    fun verifyExistingFile(item: DownloadCatalogItem): DownloadCompletionResult {
        val path = item.localFilePath ?: return DownloadCompletionResult(
            item,
            "El archivo aún no ha sido descargado o importado localmente."
        )
        val file = File(path)
        if (!file.exists()) {
            return DownloadCompletionResult(
                item.copy(
                    transferStatus = DownloadTransferStatus.NOT_DOWNLOADED,
                    localFilePath = null,
                    verificationState = DownloadVerificationState.UNVERIFIED
                ),
                "El archivo local ya no existe en disco."
            )
        }
        return finalizeAndVerifyFile(item, file, item.compatibleModels.firstOrNull())
    }

    private fun finalizeAndVerifyFile(
        item: DownloadCatalogItem,
        file: File,
        targetModel: ExactSamsungModel?
    ): DownloadCompletionResult {
        val actualSize = file.length()
        if (actualSize <= 0L || looksLikeHtmlErrorPage(file)) {
            return DownloadCompletionResult(
                item.copy(
                    transferStatus = DownloadTransferStatus.FAILED,
                    verificationState = DownloadVerificationState.CORRUPTED,
                    localFilePath = file.absolutePath,
                    downloadedBytes = actualSize,
                    totalBytes = actualSize
                ),
                "Archivo corrupto o respuesta HTML inesperada en lugar de binario (${file.name})."
            )
        }

        val sha256 = computeSha256(file)
        val expected = item.publishedSha256?.trim()?.lowercase()
        val isExec = item.isUnknownExecutable ||
            file.name.lowercase().let { it.endsWith(".exe") || it.endsWith(".bat") || it.endsWith(".sh") }

        val (verificationState, finalDestination, message) = when {
            expected != null && sha256 != expected -> Triple(
                DownloadVerificationState.CORRUPTED,
                file,
                "Fallo SHA-256 en ${file.name}: esperado ${expected.take(12)}..., obtenido ${sha256.take(12)}..."
            )
            isExec -> {
                val quarantineDir = workspaceManager.downloadTargetDir(item.category, targetModel, quarantined = true)
                val qFile = File(quarantineDir, file.name)
                if (file.canonicalPath != qFile.canonicalPath) {
                    file.copyTo(qFile, overwrite = true)
                    file.delete()
                }
                Triple(
                    DownloadVerificationState.QUARANTINED,
                    qFile,
                    "Archivo ejecutable movido a Quarantine/ (${qFile.name}). SHA-256: ${sha256.take(16)}..."
                )
            }
            expected != null && sha256 == expected -> {
                val verifiedDir = workspaceManager.downloadTargetDir(item.category, targetModel, verified = true)
                val vFile = File(verifiedDir, file.name)
                if (file.canonicalPath != vFile.canonicalPath) {
                    file.copyTo(vFile, overwrite = true)
                    file.delete()
                }
                Triple(
                    DownloadVerificationState.VERIFIED,
                    vFile,
                    "SHA-256 verificado contra fuente oficial y movido a Verified/."
                )
            }
            else -> Triple(
                DownloadVerificationState.UNVERIFIED,
                file,
                "Descargado en ${file.parentFile?.name}/${file.name} · SHA-256 calculado: ${sha256.take(16)}... (sin hash oficial publicado)."
            )
        }

        return DownloadCompletionResult(
            updatedItem = item.copy(
                transferStatus = DownloadTransferStatus.COMPLETED,
                verificationState = verificationState,
                computedSha256 = sha256,
                downloadedBytes = actualSize,
                totalBytes = actualSize,
                sizeBytes = actualSize,
                localFilePath = finalDestination.absolutePath,
                isUnknownExecutable = isExec
            ),
            message = message
        )
    }

    private fun looksLikeHtmlErrorPage(file: File): Boolean {
        val sample = ByteArray(minOf(256L, file.length()).toInt())
        FileInputStream(file).use { it.read(sample) }
        val text = String(sample, Charsets.UTF_8).trimStart().lowercase()
        return text.startsWith("<!doctype html") || text.startsWith("<html")
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        FileInputStream(file).use { fis ->
            while (true) {
                val count = fis.read(buffer)
                if (count <= 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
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

    private fun sanitizeFileName(name: String): String {
        return name.replace(Regex("[^A-Za-z0-9._-]"), "_")
    }
}
