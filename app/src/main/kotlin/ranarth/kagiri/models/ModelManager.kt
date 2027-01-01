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
import java.util.zip.ZipInputStream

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

enum class ModelInstallState {
    NOT_INSTALLED,
    INSTALLED,
    UPDATE_AVAILABLE,
    CORRUPT,
}

data class ModelPackageStatus(
    val pkg: ModelPackage,
    val state: ModelInstallState,
    val installedBytes: Long,
)

object ModelManifestParser {
    const val SUPPORTED_SCHEMA_VERSION = 1

    fun parse(jsonText: String): ModelManifest {
        val root = JSONObject(jsonText)
        val schemaVersion = root.optInt("schemaVersion", 1)
        require(schemaVersion in 1..SUPPORTED_SCHEMA_VERSION) {
            "Unsupported model manifest schema version: $schemaVersion"
        }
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
                val pkg = ModelPackage(
                    id = obj.getString("id").trim(),
                    name = obj.optString("name", obj.getString("id")).trim(),
                    kind = kind,
                    languageCode = obj.optString("languageCode").trim().takeIf { it.isNotBlank() },
                    version = obj.getString("version").trim(),
                    sizeBytes = obj.getLong("sizeBytes"),
                    downloadUrl = obj.getString("downloadUrl").trim(),
                    sha256 = obj.getString("sha256").trim().lowercase(),
                    fileName = obj.getString("fileName").trim(),
                )
                validate(pkg)
                add(pkg)
            }
        }
        require(packages.map { it.id }.distinct().size == packages.size) {
            "Model manifest contains duplicate package ids."
        }
        require(packages.map { it.fileName }.distinct().size == packages.size) {
            "Model manifest contains duplicate file names."
        }

        return ModelManifest(
            schemaVersion = schemaVersion,
            updatedAt = updatedAt,
            packages = packages,
        )
    }

    private fun validate(pkg: ModelPackage) {
        require(pkg.id.isNotBlank()) { "Model package id is blank." }
        require(pkg.version.isNotBlank()) { "Model package ${pkg.id} has no version." }
        require(pkg.sizeBytes > 0) { "Model package ${pkg.id} has an invalid size." }
        require(pkg.downloadUrl.startsWith("https://")) {
            "Model package ${pkg.id} download URL must use HTTPS."
        }
        require(pkg.sha256.length == 64 && pkg.sha256.all { it in '0'..'9' || it in 'a'..'f' }) {
            "Model package ${pkg.id} has an invalid SHA-256 checksum."
        }
        require(
            pkg.fileName.isNotBlank() &&
                '/' !in pkg.fileName &&
                '\\' !in pkg.fileName &&
                pkg.fileName != "." &&
                pkg.fileName != ".." &&
                !pkg.fileName.endsWith(".tmp"),
        ) { "Model package ${pkg.id} has an invalid file name." }
        if (pkg.kind == ModelPackageKind.OCR_LANGUAGE) {
            require(!pkg.languageCode.isNullOrBlank()) {
                "OCR model package ${pkg.id} has no language code."
            }
        }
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

class ModelManager(
    private val modelsDir: File,
    private val httpClient: OkHttpClient,
) {
    init {
        if (!modelsDir.exists()) {
            modelsDir.mkdirs()
        }
    }

    fun packageDir(pkg: ModelPackage): File =
        File(modelsDir, pkg.id.replace(Regex("[^A-Za-z0-9._-]"), "_"))

    fun isArchive(pkg: ModelPackage): Boolean =
        pkg.fileName.lowercase().endsWith(".zip")

    fun installedFile(pkg: ModelPackage): File =
        if (isArchive(pkg)) packageDir(pkg) else File(modelsDir, pkg.fileName)

    private fun markerFile(pkg: ModelPackage): File = File(packageDir(pkg), MARKER_FILE_NAME)

    private fun readMarker(pkg: ModelPackage): JSONObject? {
        val marker = markerFile(pkg)
        if (!marker.isFile) return null
        return runCatching { JSONObject(marker.readText()) }.getOrNull()
    }

    fun isInstalled(pkg: ModelPackage): Boolean {
        if (!isArchive(pkg)) {
            val file = installedFile(pkg)
            return file.exists() && file.length() == pkg.sizeBytes
        }
        val marker = readMarker(pkg) ?: return false
        return marker.optString("sha256").equals(pkg.sha256, ignoreCase = true) &&
            marker.optString("version") == pkg.version &&
            packageDir(pkg).walkTopDown().any { it.isFile && it.name != MARKER_FILE_NAME }
    }

    suspend fun isVerified(pkg: ModelPackage): Boolean = withContext(Dispatchers.IO) {
        if (isArchive(pkg)) {
            isInstalled(pkg)
        } else {
            val file = installedFile(pkg)
            file.exists() && file.length() == pkg.sizeBytes && ModelSha256.verify(file, pkg.sha256)
        }
    }

    suspend fun statusOf(pkg: ModelPackage, cachedManifest: ModelManifest? = null): ModelPackageStatus =
        withContext(Dispatchers.IO) {
            if (isArchive(pkg)) {
                val dir = packageDir(pkg)
                if (!dir.exists()) {
                    return@withContext ModelPackageStatus(pkg, ModelInstallState.NOT_INSTALLED, 0L)
                }
                val marker = readMarker(pkg)
                val cachedVersion = cachedManifest?.packages?.firstOrNull { it.id == pkg.id }?.version
                val state = when {
                    marker == null -> ModelInstallState.CORRUPT
                    marker.optString("sha256").equals(pkg.sha256, ignoreCase = true) &&
                        marker.optString("version") == pkg.version -> ModelInstallState.INSTALLED
                    cachedVersion != null && cachedVersion != pkg.version ->
                        ModelInstallState.UPDATE_AVAILABLE
                    marker.optString("version") != pkg.version -> ModelInstallState.UPDATE_AVAILABLE
                    else -> ModelInstallState.CORRUPT
                }
                return@withContext ModelPackageStatus(pkg, state, directoryBytes(dir))
            }
            val file = installedFile(pkg)
            if (!file.exists()) {
                return@withContext ModelPackageStatus(pkg, ModelInstallState.NOT_INSTALLED, 0L)
            }
            val cachedVersion = cachedManifest?.packages?.firstOrNull { it.id == pkg.id }?.version
            val state = when {
                file.length() != pkg.sizeBytes -> ModelInstallState.CORRUPT
                !ModelSha256.verify(file, pkg.sha256) -> {
                    if (cachedVersion != null && cachedVersion != pkg.version) {
                        ModelInstallState.UPDATE_AVAILABLE
                    } else {
                        ModelInstallState.CORRUPT
                    }
                }
                else -> ModelInstallState.INSTALLED
            }
            ModelPackageStatus(pkg, state, file.length())
        }

    suspend fun statuses(manifest: ModelManifest, cachedManifest: ModelManifest? = null): List<ModelPackageStatus> =
        manifest.packages.map { statusOf(it, cachedManifest) }

    suspend fun fetchManifest(manifestUrl: String = DEFAULT_MANIFEST_URL): Result<ModelManifest> =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url(manifestUrl).get().build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException(
                            if (response.code == 404) {
                                "No model manifest is published yet (HTTP 404)."
                            } else {
                                "Failed to fetch model manifest: HTTP ${response.code}"
                            },
                        )
                    }
                    val body = response.body?.string()
                        ?: throw IOException("Empty model manifest response body")
                    val manifest = ModelManifestParser.parse(body)
                    saveManifestCache(body)
                    manifest
                }
            }
        }

    fun loadCachedManifest(): ModelManifest? {
        val cache = File(modelsDir, MANIFEST_CACHE_FILE_NAME)
        if (!cache.exists()) return null
        return runCatching { ModelManifestParser.parse(cache.readText()) }.getOrNull()
    }

    private fun saveManifestCache(jsonText: String) {
        runCatching {
            val target = File(modelsDir, MANIFEST_CACHE_FILE_NAME)
            val temp = File(modelsDir, "$MANIFEST_CACHE_FILE_NAME.tmp")
            temp.writeText(jsonText)
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) temp.delete()
        }
    }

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
                if (downloadedBytes != pkg.sizeBytes) {
                    throw IOException(
                        "Model ${pkg.id} size mismatch: got $downloadedBytes bytes, expected ${pkg.sizeBytes}.",
                    )
                }
            }

            if (!ModelSha256.verify(tempFile, pkg.sha256)) {
                throw SecurityException("SHA-256 mismatch for model package ${pkg.id}")
            }

            if (isArchive(pkg)) {
                installArchive(pkg, tempFile)
                tempFile.delete()
            } else {
                if (finalFile.exists() && !finalFile.delete()) {
                    throw IOException("Could not replace existing model file ${finalFile.name}")
                }
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }
            }

            installedFile(pkg)
        }.onFailure {
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }
    }

    suspend fun delete(pkg: ModelPackage): Boolean = withContext(Dispatchers.IO) {
        val temp = File(modelsDir, "${pkg.fileName}.tmp")
        if (temp.exists()) temp.delete()
        val staging = File(modelsDir, "${packageDir(pkg).name}.staging")
        if (staging.exists()) staging.deleteRecursively()
        val legacyFile = File(modelsDir, pkg.fileName)
        var cleared = true
        if (legacyFile.exists() && legacyFile.isFile && !legacyFile.delete()) cleared = false
        val dir = packageDir(pkg)
        if (dir.exists() && !dir.deleteRecursively()) cleared = false
        cleared
    }

    private fun installArchive(pkg: ModelPackage, archive: File) {
        val targetDir = packageDir(pkg)
        val staging = File(modelsDir, "${targetDir.name}.staging")
        if (staging.exists()) staging.deleteRecursively()
        staging.mkdirs()
        var extractedFiles = 0
        try {
            ZipInputStream(archive.inputStream().buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name.replace('\\', '/')
                    require(!name.startsWith("/") && name.split('/').none { it == ".." }) {
                        "Model package ${pkg.id} contains an unsafe path: $name"
                    }
                    val destination = File(staging, name)
                    require(
                        destination.canonicalPath.startsWith(staging.canonicalPath + File.separator) ||
                            destination.canonicalPath == staging.canonicalPath,
                    ) { "Model package ${pkg.id} contains an unsafe path: $name" }
                    if (entry.isDirectory) {
                        destination.mkdirs()
                    } else {
                        destination.parentFile?.mkdirs()
                        FileOutputStream(destination).use { output -> zip.copyTo(output) }
                        extractedFiles++
                    }
                    zip.closeEntry()
                }
            }
            require(extractedFiles > 0) { "Model package ${pkg.id} archive is empty" }
            val marker = JSONObject()
                .put("id", pkg.id)
                .put("version", pkg.version)
                .put("sha256", pkg.sha256)
                .put("sizeBytes", pkg.sizeBytes)
                .put("fileName", pkg.fileName)
            File(staging, MARKER_FILE_NAME).writeText(marker.toString())
            if (targetDir.exists() && !targetDir.deleteRecursively()) {
                throw IOException("Could not replace existing model package ${pkg.id}")
            }
            if (!staging.renameTo(targetDir)) {
                staging.copyRecursively(targetDir, overwrite = true)
                staging.deleteRecursively()
            }
        } catch (error: Exception) {
            staging.deleteRecursively()
            throw error
        }
    }

    private fun directoryBytes(dir: File): Long =
        if (!dir.exists()) 0L else dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    suspend fun deleteAll(): Boolean = withContext(Dispatchers.IO) {
        var cleared = true
        modelsDir.listFiles()?.forEach { file ->
            if (!file.deleteRecursively()) cleared = false
        }
        cleared
    }

    suspend fun totalInstalledBytes(): Long = withContext(Dispatchers.IO) {
        modelsDir.listFiles()
            ?.filter { it.name != MANIFEST_CACHE_FILE_NAME && !it.name.endsWith(".tmp") }
            ?.sumOf { if (it.isDirectory) directoryBytes(it) else it.length() }
            ?: 0L
    }

    suspend fun listInstalledFiles(): List<File> = withContext(Dispatchers.IO) {
        modelsDir.listFiles()
            ?.filter { !it.name.endsWith(".tmp") && !it.name.endsWith(".staging") && it.name != MANIFEST_CACHE_FILE_NAME }
            ?.sortedBy { it.name }
            .orEmpty()
    }

    companion object {
        const val DEFAULT_MANIFEST_URL =
            "https://github.com/ranarth/Kagiri-Models/releases/latest/download/manifest.json"
        const val MANIFEST_CACHE_FILE_NAME = "manifest-cache.json"
        const val MARKER_FILE_NAME = ".kagiri-package.json"
    }
}
