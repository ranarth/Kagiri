package ranarth.kagiri

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ranarth.kagiri.models.ModelInstallState
import ranarth.kagiri.models.ModelManager
import ranarth.kagiri.models.ModelManifest
import ranarth.kagiri.models.ModelPackage
import ranarth.kagiri.models.ModelPackageKind
import ranarth.kagiri.models.hasVerifiedInstalledPackage
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
class ModelManagerTest {
    private fun pkg(id: String) = ModelPackage(
        id = id,
        name = id,
        kind = ModelPackageKind.CORE_ENGINE,
        version = "1.0.0",
        sizeBytes = 123L,
        downloadUrl = "https://example.invalid/$id.zip",
        sha256 = "a".repeat(64),
        fileName = "$id.zip",
    )

    private fun writeMarker(dir: File, pkg: ModelPackage) {
        val packageDir = File(dir, pkg.id).apply { mkdirs() }
        File(packageDir, ModelManager.MARKER_FILE_NAME).writeText(
            """{"id":"${pkg.id}","version":"${pkg.version}","sha256":"${pkg.sha256}",""" +
                """"sizeBytes":${pkg.sizeBytes},"fileName":"${pkg.fileName}"}""",
        )
    }

    private fun writePayload(dir: File, pkg: ModelPackage) {
        val packageDir = File(dir, pkg.id).apply { mkdirs() }
        File(packageDir, "model.onnx").writeBytes(byteArrayOf(1, 2, 3))
    }

    @Test
    fun deleteVisibilityNeedsVerifiedPayloadOnDisk() = runBlocking {
        val dir = Files.createTempDirectory("kagiri-model-manager").toFile()
        try {
            val core = pkg("kagiri-vision-core")
            val ocr = pkg("ocr-ko")
            val manifest = ModelManifest(1, "", listOf(core, ocr))
            val manager = ModelManager(dir, OkHttpClient())

            // A cached manifest alone is not an installation.
            File(dir, ModelManager.MANIFEST_CACHE_FILE_NAME).writeText("{}")
            var statuses = manager.statuses(manifest, manifest)
            assertTrue(statuses.all { it.state == ModelInstallState.NOT_INSTALLED })
            assertFalse(statuses.hasVerifiedInstalledPackage())

            // Neither is an empty package directory with a stale matching marker.
            writeMarker(dir, core)
            statuses = manager.statuses(manifest, manifest)
            assertEquals(ModelInstallState.NOT_INSTALLED, statuses[0].state)
            assertFalse(statuses.hasVerifiedInstalledPackage())

            // One verified package is enough for Delete (partial install).
            writePayload(dir, core)
            statuses = manager.statuses(manifest, manifest)
            assertEquals(ModelInstallState.INSTALLED, statuses[0].state)
            assertEquals(ModelInstallState.NOT_INSTALLED, statuses[1].state)
            assertTrue(statuses.hasVerifiedInstalledPackage())

            // All packages verified.
            writeMarker(dir, ocr)
            writePayload(dir, ocr)
            statuses = manager.statuses(manifest, manifest)
            assertTrue(statuses.all { it.state == ModelInstallState.INSTALLED })
            assertTrue(statuses.hasVerifiedInstalledPackage())
        } finally {
            dir.deleteRecursively()
        }
    }
}
