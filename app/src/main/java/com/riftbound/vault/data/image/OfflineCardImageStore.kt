package com.riftbound.vault.data.image

import android.content.Context
import java.io.File
import java.security.MessageDigest

/**
 * Persistent offline card & emblem image store inside `filesDir/offline_card_images`.
 * Kept separate from Coil's volatile `cacheDir` so user-downloaded offline artworks survive
 * OS cache sweeps and manual image cache purges.
 */
class OfflineCardImageStore(private val rootDir: File) {

    constructor(context: Context) : this(
        context.applicationContext.filesDir.resolve(OFFLINE_DIR_NAME)
    )

    fun fileNameForUrl(rawUrl: String): String = "${sha256Hex(rawUrl.trim())}.webp"

    fun fileForUrl(rawUrl: String): File = File(rootDir, fileNameForUrl(rawUrl))

    fun getExistingFile(rawUrl: String): File? {
        if (rawUrl.isBlank()) return null
        val file = fileForUrl(rawUrl)
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun saveBytes(rawUrl: String, bytes: ByteArray): Boolean {
        if (rawUrl.isBlank() || bytes.isEmpty()) return false
        if (!rootDir.exists() && !rootDir.mkdirs()) return false
        val target = fileForUrl(rawUrl)
        val temp = File(rootDir, "${target.name}.tmp")
        return runCatching {
            temp.writeBytes(bytes)
            if (target.exists()) {
                target.delete()
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            target.exists() && target.length() > 0L
        }.getOrElse {
            temp.delete()
            false
        }
    }

    fun pruneToKeep(activeUrls: Set<String>): Int {
        if (!rootDir.exists()) return 0
        val keepNames = activeUrls
            .asSequence()
            .filter { it.isNotBlank() }
            .map { fileNameForUrl(it) }
            .toHashSet()
        var deleted = 0
        val files = rootDir.listFiles() ?: return 0
        for (file in files) {
            if (file.isFile && (file.name.endsWith(".tmp") || file.name !in keepNames)) {
                if (file.delete()) deleted++
            }
        }
        return deleted
    }

    fun clearAll(): Int {
        if (!rootDir.exists()) return 0
        var deleted = 0
        val files = rootDir.listFiles() ?: return 0
        for (file in files) {
            if (file.isFile && file.delete()) deleted++
        }
        return deleted
    }

    fun measureUsage(): Pair<Long, Int> {
        if (!rootDir.exists()) return 0L to 0
        var totalBytes = 0L
        var count = 0
        val files = rootDir.listFiles() ?: return 0L to 0
        for (file in files) {
            if (file.isFile && file.name.endsWith(".webp")) {
                totalBytes += file.length().coerceAtLeast(0L)
                count++
            }
        }
        return totalBytes to count
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val chars = CharArray(digest.size * 2)
        val hex = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            chars[i * 2] = hex[v ushr 4]
            chars[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(chars)
    }

    companion object {
        const val OFFLINE_DIR_NAME = "offline_card_images"
    }
}
