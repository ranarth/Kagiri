package ranarth.kagiri.visionapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import ranarth.kagiri.KagiriApplication
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.MangaOcrLanguageCodes
import ranarth.kagiri.core.MangaVisionSource
import ranarth.kagiri.core.mangaVisionSourceLanguage
import ranarth.kagiri.data.KagiriRepository
import ranarth.kagiri.network.KagiriHttpClient
import ranarth.kagiri.vision.KagiriVision
import ranarth.kagiri.vision.PageTranslator
import ranarth.kagiri.vision.ReadingDirection
import ranarth.kagiri.vision.RenderedPageCache
import ranarth.kagiri.vision.VisionPageOptions
import ranarth.kagiri.vision.createPipeline

object VisionPageTranslator {
    suspend fun translateCurrentPage(
        context: Context,
        pageUrl: String,
        settingsStore: KagiriSettingsStore,
        forceRetranslate: Boolean,
        bookId: Long? = null,
        chapterId: Long? = null,
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val appContext = context.applicationContext
            val modelsDir = File(appContext.filesDir, "models")
            val override = settingsStore.novelTranslationOverride(bookId)
            val configuredSource = override.sourceLang.ifBlank {
                settingsStore.translationSourceLang
            }.trim().lowercase()
            val enabledOcr = settingsStore.mangaOcrLanguages
            val readyOcr = MangaOcrLanguageCodes.filter { language ->
                KagiriVision.availability(modelsDir, language).isReady
            }.toSet()
            val sourceLanguage = when (
                val source = mangaVisionSourceLanguage(
                    configuredSource = configuredSource,
                    enabledOcrLanguages = enabledOcr,
                    readyOcrLanguages = readyOcr,
                )
            ) {
                is MangaVisionSource.Ready -> source.languageCode
                is MangaVisionSource.OcrLanguageDisabled ->
                    return@withContext Result.failure(
                        IllegalStateException(
                            "OCR for ${source.languageCode} is turned off. " +
                                "Enable it in Translation > Manga Translation > " +
                                "OCR models, or change the source language.",
                        ),
                    )
                MangaVisionSource.NoOcrLanguageEnabled ->
                    return@withContext Result.failure(
                        IllegalStateException(
                            "No OCR language is enabled. Enable one in " +
                                "Translation > Manga Translation > OCR models.",
                        ),
                    )
            }
            val targetLanguage = override.targetLang.ifBlank {
                settingsStore.translationTargetLang
            }.trim().ifBlank { "id" }
            val effectiveProvider = override.provider.ifBlank {
                settingsStore.translationProvider
            }
            val database = (appContext as? KagiriApplication)?.database
                ?: return@withContext Result.failure(
                    IllegalStateException("Translation is not ready yet. Try again in a moment."),
                )
            val glossaryTerms = runCatching {
                if (bookId != null) {
                    database.glossaryDao().getEffectiveForBook(bookId)
                } else {
                    database.glossaryDao().getEffectiveForBook(0L)
                        .filter { it.bookId == null }
                }
            }.getOrDefault(emptyList())
            val glossaryFingerprint = glossaryTerms
                .sortedWith(
                    compareByDescending<ranarth.kagiri.data.db.GlossaryEntryEntity> {
                        it.bookId != null
                    }.thenBy { it.sourceTerm },
                )
                .joinToString("\u0000") { term ->
                    listOf(term.sourceTerm, term.targetTerm, term.caseSensitive.toString())
                        .joinToString("\u0001")
                }
                .hashCode()
                .toString()
            val cache = RenderedPageCache(File(appContext.cacheDir, KagiriVision.RENDERED_CACHE_DIR_NAME))
            val cacheKey = listOf(
                pageUrl,
                sourceLanguage,
                targetLanguage,
                effectiveProvider,
                bookId?.toString() ?: "global",
                glossaryFingerprint,
            ).joinToString("|")
            if (!forceRetranslate) {
                cache.get(cacheKey)?.let { return@withContext Result.success(it) }
            }
            val availability = KagiriVision.availability(modelsDir, sourceLanguage)
            if (!availability.isReady) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Kagiri Vision models are not downloaded yet: missing " +
                            availability.missing.joinToString() +
                            ". Download them in Settings > Translation > Manga.",
                    ),
                )
            }
            val repository = KagiriRepository(appContext, settingsStore, database)
            val page = loadPageBitmap(appContext, pageUrl, settingsStore)
            val translator = object : PageTranslator {
                override suspend fun translate(
                    texts: List<String>,
                    sourceLanguageCode: String,
                    targetLanguageCode: String,
                ): List<String> = texts.mapIndexed { index, text ->
                    repository.translate(
                        text = text,
                        bookId = bookId,
                        chapterId = chapterId,
                        unitKey = "vision:${pageUrl.hashCode()}:$index",
                        forceRetranslate = forceRetranslate,
                        providerOverride = override.provider,
                        sourceLangOverride = sourceLanguage,
                        targetLangOverride = targetLanguage,
                    ).getOrThrow()
                }
            }
            val pipeline = KagiriVision.createPipeline(
                modelsDir = modelsDir,
                translator = translator,
                renderedCache = cache,
                assetManager = appContext.assets,
            )
            val result = pipeline.process(
                page = page,
                options = VisionPageOptions(
                    sourceLanguageCode = sourceLanguage,
                    targetLanguageCode = targetLanguage,
                    readingDirection = if (sourceLanguage in setOf("ja", "zh", "ko")) {
                        ReadingDirection.RIGHT_TO_LEFT
                    } else {
                        ReadingDirection.LEFT_TO_RIGHT
                    },
                ),
                cacheKey = cacheKey,
            )
            result.map { visionResult ->
                visionResult.renderedPage
                    ?: throw IllegalStateException("Kagiri Vision produced no rendered page.")
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    suspend fun deleteRenderedPages(
        context: Context,
        pageUrls: List<String>,
        settingsStore: KagiriSettingsStore,
        bookId: Long? = null,
    ): Int = withContext(Dispatchers.IO) {
        if (pageUrls.isEmpty()) return@withContext 0
        val appContext = context.applicationContext
        val database = (appContext as? KagiriApplication)?.database
        val glossaryTerms = runCatching {
            if (bookId != null) {
                database?.glossaryDao()?.getEffectiveForBook(bookId)
            } else {
                database?.glossaryDao()?.getEffectiveForBook(0L)
                    ?.filter { it.bookId == null }
            }
        }.getOrNull().orEmpty()
        val glossaryFingerprint = glossaryTerms
            .sortedWith(
                compareByDescending<ranarth.kagiri.data.db.GlossaryEntryEntity> {
                    it.bookId != null
                }.thenBy { it.sourceTerm },
            )
            .joinToString("\u0000") { term ->
                listOf(term.sourceTerm, term.targetTerm, term.caseSensitive.toString())
                    .joinToString("\u0001")
            }
            .hashCode()
            .toString()
        val override = settingsStore.novelTranslationOverride(bookId)
        val configuredSource = override.sourceLang.ifBlank {
            settingsStore.translationSourceLang
        }.trim().lowercase()
        val sourceLanguages = (
            listOf(configuredSource) + MangaOcrLanguageCodes + listOf("id")
                .filter { it.isNotBlank() && it != "auto" }
            ).distinct()
        val targetLanguage = override.targetLang.ifBlank {
            settingsStore.translationTargetLang
        }.trim().ifBlank { "id" }
        val effectiveProvider = override.provider.ifBlank {
            settingsStore.translationProvider
        }
        val cache = RenderedPageCache(
            File(appContext.cacheDir, KagiriVision.RENDERED_CACHE_DIR_NAME),
        )
        var deleted = 0
        pageUrls.distinct().forEach { pageUrl ->
            sourceLanguages.forEach { sourceLanguage ->
                val cacheKey = listOf(
                    pageUrl,
                    sourceLanguage,
                    targetLanguage,
                    effectiveProvider,
                    bookId?.toString() ?: "global",
                    glossaryFingerprint,
                ).joinToString("|")
                if (cache.delete(cacheKey)) deleted++
            }
        }
        deleted
    }

    private fun loadPageBitmap(
        context: Context,
        pageUrl: String,
        settingsStore: KagiriSettingsStore,
    ): Bitmap {
        val bitmap = when {
            pageUrl.startsWith("http://") || pageUrl.startsWith("https://") -> {
                val request = Request.Builder().url(pageUrl).get().build()
                KagiriHttpClient.fromSettings(settingsStore).newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Could not download page image: HTTP ${response.code}")
                    }
                    val bytes = response.body?.bytes()
                        ?: throw IOException("Page image response was empty.")
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }
            pageUrl.startsWith("content://") || pageUrl.startsWith("file://") -> {
                context.contentResolver.openInputStream(Uri.parse(pageUrl))?.use { input ->
                    BitmapFactory.decodeStream(input)
                }
            }
            else -> BitmapFactory.decodeFile(pageUrl)
        }
        return bitmap ?: throw IOException("Could not decode the current page image.")
    }
}
