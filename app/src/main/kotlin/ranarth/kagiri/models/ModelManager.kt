package ranarth.kagiri.models

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

enum class ModelPackageKind {
    CORE_ENGINE,
    OCR_LANGUAGE,
}

data class ModelPackage(
    val id: String,
    val name: String,
    val kind: ModelPackageKind,
    val languageCode: String? = null,
    val version: String,
    val sizeBytes: Long,
    val downloadUrl: String,
    val sha256: String,
    val fileName: String,
)

data class ModelManifest(
    val schemaVersion: Int,
    val updatedAt: String,
    val packages: List<ModelPackage>,
)

object ModelManifestParser {
    fun parse(jsonText: String): ModelManifest {
        val root = JSONObject(jsonText)
        val schemaVersion = root.optInt("schemaVersion", 1)
        val updatedAt = root.optString("updatedAt", "")
        val packagesArray = root.getJSONArray("packages")

        val packages = buildList {
            for (i in 0 until packagesArray.length()) {
                val obj = packagesArray.getJSONObject(i)
                val kind = when (obj.getString("kind").uppercase()) {
                    "CORE_ENGINE", "CORE" -> ModelPackageKind.CORE_ENGINE
                    "OCR_LANGUAGE", "OCR" -> ModelPackageKind.OCR_LANGUAGE
                    else -> throw IllegalArgumentException("Unknown model package kind: ${obj.getString("kind")}")
                }
                add(
                    ModelPackage(
                        id = obj.getString("id"),
                        name = obj.optString("name", obj.getString("id")),
                        kind = kind,
                        languageCode = obj.optString("languageCode").takeIf { it.isNotBlank() },
                        version = obj.getString("version"),
                        sizeBytes = obj.getLong("sizeBytes"),
                        downloadUrl = obj.getString("downloadUrl"),
                        sha256 = obj.getString("sha256").lowercase(),
                        fileName = obj.getString("fileName"),
                    ),
                )
            }
        }

        return ModelManifest(
            schemaVersion = schemaVersion,
            updatedAt = updatedAt,
            packages = packages,
        )
    }
}

object ModelSha256 {
    fun compute(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    fun verify(file: File, expectedSha256: String): Boolean {
        val expected = expectedSha256.trim().lowercase()
        if (expected.length != 64 || !file.exists()) return false
        return compute(file) == expected
    }
}

/**
 * Manages runtime download, SHA-256 verification, activation, and deletion of
 * packages defined by `ranarth/Kagiri-Models` release manifests.
 */
class ModelManager(
    private val modelsDir: File,
    private val httpClient: OkHttpClient,
) {
    init {
        if (!modelsDir.exists()) {
            modelsDir.mkdirs()
        }
    }

    fun installedFile(pkg: ModelPackage): File = File(modelsDir, pkg.fileName)

    fun isInstalled(pkg: ModelPackage): Boolean = installedFile(pkg).exists()

    suspend fun fetchManifest(manifestUrl: String): Result<ModelManifest> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(manifestUrl).get().build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Failed to fetch manifest: HTTP ${response.code}")
                }
                val body = response.body?.string()
                    ?: throw IOException("Empty manifest response body")
                ModelManifestParser.parse(body)
            }
        }
    }

    /**
     * Downloads a package to a temporary file, verifies its SHA-256 checksum, and only
     * activates it by moving it to the final destination after verification succeeds.
     */
    suspend fun downloadAndVerify(
        pkg: ModelPackage,
        onProgress: ((downloadedBytes: Long, totalBytes: Long) -> Unit)? = null,
    ): Result<File> = withContext(Dispatchers.IO) {
        val finalFile = installedFile(pkg)
        val tempFile = File(modelsDir, "${pkg.fileName}.tmp")

        runCatching {
            val request = Request.Builder().url(pkg.downloadUrl).get().build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Failed to download model ${pkg.id}: HTTP ${response.code}")
                }
                val body = response.body ?: throw IOException("Empty body for model ${pkg.id}")
                val totalBytes = body.contentLength().takeIf { it > 0 } ?: pkg.sizeBytes
                var downloadedBytes = 0L

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            onProgress?.invoke(downloadedBytes, totalBytes)
                        }
                        output.fd.sync()
                    }
                }
            }

            if (!ModelSha256.verify(tempFile, pkg.sha256)) {
                tempFile.delete()
                throw SecurityException("SHA-256 mismatch for model package ${pkg.id}")
            }

            if (finalFile.exists() && !finalFile.delete()) {
                tempFile.delete()
                throw IOException("Could not replace existing model file ${finalFile.name}")
            }

            if (!tempFile.renameTo(finalFile)) {
                tempFile.delete()
                throw IOException("Could not activate model file ${finalFile.name}")
            }

            finalFile
        }.onFailure {
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }
    }

    suspend fun delete(pkg: ModelPackage): Boolean = withContext(Dispatchers.IO) {
        val target = installedFile(pkg)
        val temp = File(modelsDir, "${pkg.fileName}.tmp")
        if (temp.exists()) temp.delete()
        !target.exists() || target.delete()
    }

    suspend fun listInstalledFiles(): List<File> = withContext(Dispatchers.IO) {
        modelsDir.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".tmp") }
            ?.sortedBy { it.name }
            .orEmpty()
    }

    companion object {
        const val DEFAULT_MANIFEST_URL =
            "https://github.com/ranarth/Kagiri-Models/releases/latest/download/manifest.json"
    }
}
