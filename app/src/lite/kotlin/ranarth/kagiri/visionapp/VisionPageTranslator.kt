package ranarth.kagiri.visionapp

import android.content.Context
import android.graphics.Bitmap
import ranarth.kagiri.core.KagiriSettingsStore

object VisionPageTranslator {
    suspend fun translateCurrentPage(
        context: Context,
        pageUrl: String,
        settingsStore: KagiriSettingsStore,
        forceRetranslate: Boolean,
        bookId: Long? = null,
        chapterId: Long? = null,
    ): Result<Bitmap> = Result.failure(
        IllegalStateException("Kagiri Vision is not included in the Lite build."),
    )

    suspend fun deleteRenderedPages(
        context: Context,
        pageUrls: List<String>,
        settingsStore: KagiriSettingsStore,
        bookId: Long? = null,
    ): Int = 0
}
