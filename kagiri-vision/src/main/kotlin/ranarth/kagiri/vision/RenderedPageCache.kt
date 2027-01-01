package ranarth.kagiri.vision

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

class RenderedPageCache(
    private val cacheDir: File,
    private val maxBytes: Long = KagiriVision.RENDERED_CACHE_MAX_BYTES,
    private val maxAgeMs: Long = KagiriVision.RENDERED_CACHE_MAX_AGE_MS,
) {
    init {
        if (!cacheDir.exists()) cacheDir.mkdirs()
    }

    fun fileNameFor(key: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte) } + ".webp"
    }

    fun get(key: String): Bitmap? {
        val file = File(cacheDir, fileNameFor(key))
        if (!file.exists()) return null
        if (System.currentTimeMillis() - file.lastModified() > maxAgeMs) {
            file.delete()
            return null
        }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath)
        if (bitmap == null) {
            file.delete()
            return null
        }
        file.setLastModified(System.currentTimeMillis())
        return bitmap
    }

    fun delete(key: String): Boolean = File(cacheDir, fileNameFor(key)).delete()

    fun put(key: String, bitmap: Bitmap): File? {
        val target = File(cacheDir, fileNameFor(key))
        val temp = File(cacheDir, target.name + ".tmp")
        val written = runCatching {
            FileOutputStream(temp).use { output ->
                @Suppress("DEPRECATION")
                bitmap.compress(Bitmap.CompressFormat.WEBP, 90, output)
            }
        }.isSuccess
        if (!written || !temp.exists() || temp.length() == 0L) {
            temp.delete()
            return null
        }
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.delete()
            return null
        }
        trim()
        return target
    }

    fun sizeBytes(): Long = cacheFiles().sumOf { it.length() }

    fun clear(): Boolean {
        var cleared = true
        cacheDir.listFiles()?.forEach { file ->
            if (!file.deleteRecursively()) cleared = false
        }
        return cleared
    }

    fun trim() {
        val now = System.currentTimeMillis()
        cacheFiles()
            .filter { now - it.lastModified() > maxAgeMs }
            .forEach { it.delete() }
        var total = sizeBytes()
        if (total <= maxBytes) return
        for (file in cacheFiles().sortedBy { it.lastModified() }) {
            if (total <= maxBytes) break
            val length = file.length()
            if (file.delete()) total -= length
        }
    }

    private fun cacheFiles(): List<File> =
        cacheDir.listFiles()?.filter { it.isFile && it.name.endsWith(".webp") }.orEmpty()
}
