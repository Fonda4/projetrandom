package com.riftbound.vault.data.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

/**
 * Bounded, encoding-aware SAF JSON file helper that runs on [Dispatchers.IO] and transparently
 * handles UTF-8, UTF-8 BOM (PowerShell Set-Content), UTF-16LE (PowerShell `>`), and UTF-16BE.
 */
object SafeJsonFileReader {
    const val MAX_IMPORT_BYTES: Int = 5 * 1024 * 1024 // 5 MiB

    suspend fun readTextFromUri(
        context: Context,
        uri: Uri,
        maxBytes: Int = MAX_IMPORT_BYTES
    ): String = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        queryReportedSize(context, uri)?.let { reportedSize ->
            if (reportedSize > maxBytes) {
                throw IllegalArgumentException(
                    "Fichier trop volumineux (${reportedSize / (1024 * 1024)} Mo, limite ${maxBytes / (1024 * 1024)} Mo)."
                )
            }
        }

        val input = resolver.openInputStream(uri)
            ?: throw IOException("Impossible d'ouvrir le fichier sélectionné.")

        val bytes = input.use { stream ->
            val buffer = ByteArray(16 * 1024)
            val out = ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    throw IllegalArgumentException(
                        "Fichier trop volumineux (limite ${maxBytes / (1024 * 1024)} Mo)."
                    )
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }

        decodeJsonBytes(bytes, maxBytes)
    }

    suspend fun writeUtf8ToUri(
        context: Context,
        uri: Uri,
        content: String
    ) = withContext(Dispatchers.IO) {
        val output = context.contentResolver.openOutputStream(uri)
            ?: throw IOException("Impossible d'écrire dans le fichier sélectionné.")
        output.use { stream ->
            stream.write(content.toByteArray(StandardCharsets.UTF_8))
            stream.flush()
        }
    }

    fun decodeJsonBytes(bytes: ByteArray, maxBytes: Int = MAX_IMPORT_BYTES): String {
        if (bytes.size > maxBytes) {
            throw IllegalArgumentException(
                "Fichier trop volumineux (limite ${maxBytes / (1024 * 1024)} Mo)."
            )
        }
        if (bytes.isEmpty()) return ""

        val (charset, offset) = detectEncoding(bytes)
        val decoded = String(bytes, offset, bytes.size - offset, charset)
        return decoded.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
    }

    private fun detectEncoding(bytes: ByteArray): Pair<Charset, Int> {
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) {
            return StandardCharsets.UTF_8 to 3
        }
        if (bytes.size >= 2 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xFE.toByte()
        ) {
            return StandardCharsets.UTF_16LE to 2
        }
        if (bytes.size >= 2 &&
            bytes[0] == 0xFE.toByte() &&
            bytes[1] == 0xFF.toByte()
        ) {
            return StandardCharsets.UTF_16BE to 2
        }
        // Heuristic for BOM-less UTF-16 JSON (first ASCII char paired with NUL byte)
        if (bytes.size >= 4) {
            if (bytes[0] != 0.toByte() && bytes[1] == 0.toByte() && bytes[3] == 0.toByte()) {
                return StandardCharsets.UTF_16LE to 0
            }
            if (bytes[0] == 0.toByte() && bytes[1] != 0.toByte() && bytes[2] == 0.toByte()) {
                return StandardCharsets.UTF_16BE to 0
            }
        }
        return StandardCharsets.UTF_8 to 0
    }

    private fun queryReportedSize(context: Context, uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (sizeIndex >= 0 && cursor.moveToFirst() && !cursor.isNull(sizeIndex)) {
                cursor.getLong(sizeIndex)
            } else {
                null
            }
        }
    }.getOrNull()
}
