package com.example.data.packages

import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

data class Lz4HeaderInfo(
    val isValidLz4Frame: Boolean,
    val hasContentSize: Boolean,
    val contentSizeBytes: Long?,
    val blockMaxSizeBytes: Int,
    val detail: String
)

data class Lz4DecompressionResult(
    val success: Boolean,
    val outputFile: File?,
    val bytesWritten: Long,
    val message: String
)

/**
 * Pure-Kotlin streaming decoder for the standard LZ4 Frame Format (magic 0x184D2204,
 * little-endian bytes: 04 22 4D 18) used by modern Samsung firmware images (*.img.lz4).
 */
object Lz4FrameDecoder {

    private const val LZ4_FRAME_MAGIC = 0x184D2204
    private const val SKIPPABLE_MAGIC_BASE = 0x184D2A50
    private const val HISTORY_WINDOW_SIZE = 64 * 1024 // LZ4 spec max match offset is 65535 bytes

    fun inspectHeader(file: File): Lz4HeaderInfo {
        if (!file.exists() || file.length() < 7L) {
            return Lz4HeaderInfo(false, false, null, 0, "Archivo demasiado pequeño para cabecera LZ4 Frame.")
        }
        return runCatching {
            FileInputStream(file).use { fis ->
                val magic = readIntLe(fis) ?: return@runCatching Lz4HeaderInfo(false, false, null, 0, "Sin cabecera.")
                if (magic != LZ4_FRAME_MAGIC) {
                    return@runCatching Lz4HeaderInfo(
                        false,
                        false,
                        null,
                        0,
                        "Firma mágica no corresponde a LZ4 Frame (0x${magic.toUInt().toString(16)})."
                    )
                }
                val flg = fis.read()
                val bd = fis.read()
                if (flg < 0 || bd < 0) {
                    return@runCatching Lz4HeaderInfo(false, false, null, 0, "Cabecera LZ4 truncada.")
                }
                val version = (flg ushr 6) and 0x03
                if (version != 1) {
                    return@runCatching Lz4HeaderInfo(false, false, null, 0, "Versión de frame LZ4 no soportada ($version).")
                }
                val hasContentSize = (flg and 0x08) != 0
                val hasDictId = (flg and 0x01) != 0
                val blockMaxSize = decodeBlockMaxSize((bd ushr 4) and 0x07)

                val contentSize = if (hasContentSize) readLongLe(fis) else null
                if (hasDictId) {
                    readIntLe(fis) // skip dict id
                }
                val hc = fis.read()
                if (hc < 0) {
                    return@runCatching Lz4HeaderInfo(false, hasContentSize, contentSize, blockMaxSize, "Falta byte HC en cabecera LZ4.")
                }
                Lz4HeaderInfo(
                    isValidLz4Frame = true,
                    hasContentSize = hasContentSize,
                    contentSizeBytes = contentSize,
                    blockMaxSizeBytes = blockMaxSize,
                    detail = buildString {
                        append("LZ4 Frame válido (máx bloque ${blockMaxSize / 1024} KB")
                        if (contentSize != null) append(", tamaño esperado $contentSize B")
                        append(")")
                    }
                )
            }
        }.getOrElse { err ->
            Lz4HeaderInfo(false, false, null, 0, "Error leyendo cabecera LZ4: ${err.message}")
        }
    }

    fun decompressToFile(inputFile: File, outputFile: File): Lz4DecompressionResult {
        if (!inputFile.exists()) {
            return Lz4DecompressionResult(false, null, 0L, "Archivo fuente LZ4 no encontrado.")
        }
        return runCatching {
            BufferedInputStream(FileInputStream(inputFile), 64 * 1024).use { input ->
                outputFile.parentFile?.mkdirs()
                FileOutputStream(outputFile).use { output ->
                    val written = decompressStream(input, output)
                    output.flush()
                    Lz4DecompressionResult(
                        success = true,
                        outputFile = outputFile,
                        bytesWritten = written,
                        message = "Descomprimido LZ4 correctamente ($written bytes)."
                    )
                }
            }
        }.getOrElse { err ->
            runCatching { outputFile.delete() }
            Lz4DecompressionResult(
                success = false,
                outputFile = null,
                bytesWritten = 0L,
                message = "Error descomprimiendo ${inputFile.name}: ${err.message ?: "formato LZ4 inválido"}"
            )
        }
    }

    fun decompressStream(input: InputStream, output: OutputStream): Long {
        var totalWritten = 0L
        var parsedAnyFrame = false

        while (true) {
            val magic = readIntLe(input) ?: break
            if ((magic and -16) == SKIPPABLE_MAGIC_BASE) {
                val skipLen = readIntLe(input)?.toLong()?.and(0xFFFFFFFFL)
                    ?: throw IllegalStateException("Frame skippable LZ4 truncado.")
                skipFully(input, skipLen)
                continue
            }
            if (magic != LZ4_FRAME_MAGIC) {
                if (!parsedAnyFrame) {
                    throw IllegalArgumentException("Cabecera LZ4 inválida: 0x${magic.toUInt().toString(16)}")
                } else {
                    throw IllegalArgumentException("Datos residuales no válidos tras frame LZ4.")
                }
            }
            parsedAnyFrame = true

            val flg = readByteOrThrow(input)
            val bd = readByteOrThrow(input)

            val version = (flg ushr 6) and 0x03
            require(version == 1) { "Versión LZ4 no soportada: $version" }

            val blockIndep = (flg and 0x20) != 0
            val blockChecksum = (flg and 0x10) != 0
            val hasContentSize = (flg and 0x08) != 0
            val contentChecksum = (flg and 0x04) != 0
            val hasDictId = (flg and 0x01) != 0

            val maxBlockSize = decodeBlockMaxSize((bd ushr 4) and 0x07)
            val expectedContentSize = if (hasContentSize) {
                readLongLe(input) ?: throw IllegalStateException("Content size LZ4 truncado.")
            } else null

            if (hasDictId) {
                readIntLe(input) ?: throw IllegalStateException("Dictionary ID LZ4 truncado.")
            }
            readByteOrThrow(input) // Header checksum byte

            val history = ByteArray(HISTORY_WINDOW_SIZE)
            var historyPos = 0
            var frameWritten = 0L
            val blockBuffer = ByteArray(maxBlockSize)
            val outBlock = ByteArray(maxBlockSize)

            while (true) {
                val rawBlockSize = readIntLe(input)
                    ?: throw IllegalStateException("Fin inesperado antes de EndMark LZ4.")
                if (rawBlockSize == 0) {
                    break // EndMark
                }

                val isUncompressed = (rawBlockSize and Int.MIN_VALUE) != 0
                val payloadSize = rawBlockSize and 0x7FFFFFFF
                require(payloadSize in 1..maxBlockSize) {
                    "Tamaño de bloque LZ4 fuera de rango: $payloadSize (máx $maxBlockSize)"
                }

                readFullyOrThrow(input, blockBuffer, payloadSize)
                if (blockChecksum) {
                    readIntLe(input) ?: throw IllegalStateException("Block checksum LZ4 truncado.")
                }

                val decodedLen: Int
                val targetArray: ByteArray
                if (isUncompressed) {
                    decodedLen = payloadSize
                    targetArray = blockBuffer
                } else {
                    decodedLen = decodeLz4Block(
                        src = blockBuffer,
                        srcLen = payloadSize,
                        dst = outBlock,
                        history = history,
                        historyPos = historyPos,
                        allowHistoryLookback = !blockIndep
                    )
                    targetArray = outBlock
                }

                output.write(targetArray, 0, decodedLen)
                frameWritten += decodedLen
                totalWritten += decodedLen

                if (!blockIndep) {
                    historyPos = appendHistory(history, historyPos, targetArray, decodedLen)
                }
            }

            if (contentChecksum) {
                readIntLe(input) ?: throw IllegalStateException("Content checksum LZ4 truncado.")
            }
            if (expectedContentSize != null && expectedContentSize != frameWritten) {
                throw IllegalStateException(
                    "Tamaño descomprimido ($frameWritten B) no coincide con cabecera LZ4 ($expectedContentSize B)."
                )
            }
        }

        if (!parsedAnyFrame) {
            throw IllegalArgumentException("El flujo no contiene ningún frame LZ4 válido.")
        }
        return totalWritten
    }

    private fun decodeLz4Block(
        src: ByteArray,
        srcLen: Int,
        dst: ByteArray,
        history: ByteArray,
        historyPos: Int,
        allowHistoryLookback: Boolean
    ): Int {
        var sIdx = 0
        var dIdx = 0

        while (sIdx < srcLen) {
            val token = src[sIdx++].toInt() and 0xFF
            var literalLen = token ushr 4
            if (literalLen == 15) {
                while (sIdx < srcLen) {
                    val add = src[sIdx++].toInt() and 0xFF
                    literalLen += add
                    if (add != 255) break
                }
            }

            require(sIdx + literalLen <= srcLen && dIdx + literalLen <= dst.size) {
                "Literales LZ4 exceden el límite del bloque."
            }
            System.arraycopy(src, sIdx, dst, dIdx, literalLen)
            sIdx += literalLen
            dIdx += literalLen

            if (sIdx >= srcLen) break

            require(sIdx + 2 <= srcLen) { "Offset de coincidencia LZ4 truncado." }
            val offset = (src[sIdx].toInt() and 0xFF) or ((src[sIdx + 1].toInt() and 0xFF) shl 8)
            sIdx += 2
            require(offset in 1..65535) { "Offset LZ4 inválido: $offset" }

            var matchLen = (token and 0x0F) + 4
            if ((token and 0x0F) == 15) {
                while (sIdx < srcLen) {
                    val add = src[sIdx++].toInt() and 0xFF
                    matchLen += add
                    if (add != 255) break
                }
            }

            require(dIdx + matchLen <= dst.size) {
                "Coincidencia LZ4 excede tamaño máximo de bloque ($dIdx + $matchLen > ${dst.size})."
            }

            for (i in 0 until matchLen) {
                val byteVal: Byte = if (offset <= dIdx) {
                    dst[dIdx - offset]
                } else {
                    require(allowHistoryLookback) { "Referencia anterior al bloque en modo Block Independence." }
                    val distIntoHistory = offset - dIdx
                    require(distIntoHistory <= HISTORY_WINDOW_SIZE) { "Offset fuera de ventana histórica." }
                    val ringIdx = (historyPos - distIntoHistory + HISTORY_WINDOW_SIZE) % HISTORY_WINDOW_SIZE
                    history[ringIdx]
                }
                dst[dIdx++] = byteVal
            }
        }
        return dIdx
    }

    private fun appendHistory(history: ByteArray, currentPos: Int, data: ByteArray, length: Int): Int {
        if (length >= HISTORY_WINDOW_SIZE) {
            System.arraycopy(data, length - HISTORY_WINDOW_SIZE, history, 0, HISTORY_WINDOW_SIZE)
            return 0
        }
        val firstPart = minOf(length, HISTORY_WINDOW_SIZE - currentPos)
        System.arraycopy(data, 0, history, currentPos, firstPart)
        val remainder = length - firstPart
        if (remainder > 0) {
            System.arraycopy(data, firstPart, history, 0, remainder)
            return remainder
        }
        return (currentPos + firstPart) % HISTORY_WINDOW_SIZE
    }

    private fun decodeBlockMaxSize(id: Int): Int = when (id) {
        4 -> 64 * 1024
        5 -> 256 * 1024
        6 -> 1024 * 1024
        7 -> 4 * 1024 * 1024
        else -> 4 * 1024 * 1024
    }

    private fun readByteOrThrow(input: InputStream): Int {
        val b = input.read()
        if (b < 0) throw IllegalStateException("Fin inesperado leyendo stream LZ4.")
        return b
    }

    private fun readIntLe(input: InputStream): Int? {
        val b0 = input.read()
        if (b0 < 0) return null
        val b1 = input.read()
        val b2 = input.read()
        val b3 = input.read()
        if (b1 < 0 || b2 < 0 || b3 < 0) throw IllegalStateException("Entero de 32 bits LZ4 truncado.")
        return (b0 and 0xFF) or
            ((b1 and 0xFF) shl 8) or
            ((b2 and 0xFF) shl 16) or
            ((b3 and 0xFF) shl 24)
    }

    private fun readLongLe(input: InputStream): Long? {
        var result = 0L
        for (shift in 0 until 64 step 8) {
            val b = input.read()
            if (b < 0) return if (shift == 0) null else throw IllegalStateException("Entero de 64 bits LZ4 truncado.")
            result = result or ((b.toLong() and 0xFFL) shl shift)
        }
        return result
    }

    private fun readFullyOrThrow(input: InputStream, dest: ByteArray, length: Int) {
        var total = 0
        while (total < length) {
            val read = input.read(dest, total, length - total)
            if (read <= 0) throw IllegalStateException("Bloque LZ4 truncado ($total/$length bytes).")
            total += read
        }
    }

    private fun skipFully(input: InputStream, count: Long) {
        var remaining = count
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped <= 0L) {
                if (input.read() < 0) break
                remaining--
            } else {
                remaining -= skipped
            }
        }
    }
}
