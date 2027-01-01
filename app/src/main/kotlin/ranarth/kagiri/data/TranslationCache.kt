package ranarth.kagiri.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import ranarth.kagiri.data.db.KagiriDatabase
import ranarth.kagiri.data.db.TranslationFinalCacheEntity
import ranarth.kagiri.data.db.TranslationLogEntity
import ranarth.kagiri.data.db.TranslationPartialCacheEntity
import java.security.MessageDigest
import java.time.Instant

data class TranslationUnit(
    val bookId: Long? = null,
    val chapterId: Long? = null,
    val unitKey: String = "",
    val provider: String,
    val sourceLang: String,
    val targetLang: String,
    val sourceText: String,
    val glossaryFingerprint: String = "",
)

class TranslationCacheStore(
    context: Context,
    private val database: KagiriDatabase,
) {
    private val prefs =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var partialTtlMs: Long
        get() = prefs.getLong(KEY_PARTIAL_TTL_MS, DEFAULT_PARTIAL_TTL_MS)
            .coerceIn(MIN_PARTIAL_TTL_MS, MAX_PARTIAL_TTL_MS)
        set(value) = prefs.edit()
            .putLong(KEY_PARTIAL_TTL_MS, value.coerceIn(MIN_PARTIAL_TTL_MS, MAX_PARTIAL_TTL_MS))
            .apply()

    val partialCount: Flow<Int> = database.translationCacheDao().observePartialCount()
    val finalCount: Flow<Int> = database.translationCacheDao().observeFinalCount()

    fun sourceHash(text: String): String = sha256Hex(text)

    fun cacheKey(unit: TranslationUnit, chunkIndex: Int = -1): String = sha256Hex(
        listOf(
            unit.bookId?.toString().orEmpty(),
            unit.chapterId?.toString().orEmpty(),
            unit.unitKey,
            chunkIndex.toString(),
            unit.provider.trim().lowercase(),
            unit.sourceLang.trim().lowercase(),
            unit.targetLang.trim().lowercase(),
            unit.glossaryFingerprint,
            sha256Hex(unit.sourceText),
        ).joinToString("\u0000"),
    )

    suspend fun getFinal(unit: TranslationUnit): String? =
        database.translationCacheDao().getFinal(cacheKey(unit))?.translatedText

    suspend fun putFinal(unit: TranslationUnit, translatedText: String) {
        if (translatedText.isBlank()) return
        val now = System.currentTimeMillis()
        val dao = database.translationCacheDao()
        val key = cacheKey(unit)
        val existing = dao.getFinal(key)
        dao.upsertFinal(
            TranslationFinalCacheEntity(
                id = existing?.id ?: 0L,
                cacheKey = key,
                bookId = unit.bookId,
                chapterId = unit.chapterId,
                unitKey = unit.unitKey,
                provider = unit.provider,
                sourceLang = unit.sourceLang,
                targetLang = unit.targetLang,
                sourceHash = sha256Hex(unit.sourceText),
                translatedText = translatedText,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            ),
        )
        dao.deletePartialsForUnit(unit.bookId, unit.chapterId, unit.unitKey)
    }

    suspend fun deleteFinal(unit: TranslationUnit): Boolean =
        database.translationCacheDao().deleteFinal(cacheKey(unit)) > 0

    suspend fun deleteFinalsForUnit(bookId: Long?, chapterId: Long?, unitKey: String): Int =
        database.translationCacheDao().deleteFinalsForUnit(bookId, chapterId, unitKey)

    suspend fun deleteFinalsForBook(bookId: Long): Int =
        database.translationCacheDao().deleteFinalsForBook(bookId)

    suspend fun deleteForChapters(bookId: Long, chapterIds: List<Long>): Int {
        if (chapterIds.isEmpty()) return 0
        val dao = database.translationCacheDao()
        return dao.deleteFinalsForChapters(bookId, chapterIds) +
            dao.deletePartialsForChapters(bookId, chapterIds)
    }

    suspend fun clearAllFinals(): Int = database.translationCacheDao().clearAllFinals()

    suspend fun getPartial(unit: TranslationUnit, chunkIndex: Int): String? {
        val dao = database.translationCacheDao()
        val key = cacheKey(unit, chunkIndex)
        val entry = dao.getPartial(key) ?: return null
        if (entry.expiresAt <= System.currentTimeMillis()) {
            dao.deletePartial(key)
            return null
        }
        return entry.translatedText
    }

    suspend fun putPartial(
        unit: TranslationUnit,
        chunkIndex: Int,
        chunkCount: Int,
        translatedText: String,
    ) {
        if (translatedText.isBlank()) return
        val now = System.currentTimeMillis()
        val dao = database.translationCacheDao()
        val key = cacheKey(unit, chunkIndex)
        val existing = dao.getPartial(key)
        dao.upsertPartial(
            TranslationPartialCacheEntity(
                id = existing?.id ?: 0L,
                cacheKey = key,
                bookId = unit.bookId,
                chapterId = unit.chapterId,
                unitKey = unit.unitKey,
                chunkIndex = chunkIndex,
                chunkCount = chunkCount,
                provider = unit.provider,
                sourceLang = unit.sourceLang,
                targetLang = unit.targetLang,
                sourceHash = sha256Hex(unit.sourceText),
                translatedText = translatedText,
                createdAt = existing?.createdAt ?: now,
                expiresAt = now + partialTtlMs,
            ),
        )
    }

    suspend fun getPartialsForUnit(
        bookId: Long?,
        chapterId: Long?,
        unitKey: String,
    ): Map<Int, String> {
        val now = System.currentTimeMillis()
        val dao = database.translationCacheDao()
        val entries = dao.getPartialsForUnit(bookId, chapterId, unitKey)
        val live = entries.filter { it.expiresAt > now }
        entries.filter { it.expiresAt <= now }.forEach { dao.deletePartial(it.cacheKey) }
        return live.associate { it.chunkIndex to it.translatedText }
    }

    suspend fun clearPartialsForUnit(bookId: Long?, chapterId: Long?, unitKey: String): Int =
        database.translationCacheDao().deletePartialsForUnit(bookId, chapterId, unitKey)

    suspend fun clearAllPartials(): Int = database.translationCacheDao().clearAllPartials()

    suspend fun pruneExpiredPartials(): Int =
        database.translationCacheDao().deleteExpiredPartials(System.currentTimeMillis())

    companion object {
        const val MIN_PARTIAL_TTL_MS = 20L * 60L * 1000L
        const val MAX_PARTIAL_TTL_MS = 3L * 24L * 60L * 60L * 1000L
        const val DEFAULT_PARTIAL_TTL_MS = 24L * 60L * 60L * 1000L

        private const val PREFS_NAME = "kagiri_translation_cache"
        private const val KEY_PARTIAL_TTL_MS = "partial_ttl_ms"
    }
}

class TranslationLogStore(private val database: KagiriDatabase) {
    val recent: Flow<List<TranslationLogEntity>> =
        database.translationLogDao().observeRecent()
    val count: Flow<Int> = database.translationLogDao().observeCount()

    suspend fun record(
        provider: String,
        sourceLang: String,
        targetLang: String,
        bookId: Long?,
        chapterId: Long?,
        sourceText: String,
        translatedText: String,
        durationMs: Long,
        success: Boolean,
        fromCache: Boolean = false,
        errorMessage: String? = null,
    ) {
        val dao = database.translationLogDao()
        dao.insert(
            TranslationLogEntity(
                provider = provider,
                sourceLang = sourceLang,
                targetLang = targetLang,
                bookId = bookId,
                chapterId = chapterId,
                sourcePreview = sourceText.take(PREVIEW_CHARS),
                translatedPreview = translatedText.take(PREVIEW_CHARS),
                sourceChars = sourceText.length,
                translatedChars = translatedText.length,
                durationMs = durationMs.coerceAtLeast(0L),
                success = success,
                fromCache = fromCache,
                errorMessage = errorMessage?.take(PREVIEW_CHARS),
                createdAt = System.currentTimeMillis(),
            ),
        )
        dao.deleteOlderThan(System.currentTimeMillis() - RETENTION_MS)
        dao.trimToLatest(MAX_ENTRIES)
    }

    suspend fun getRecent(limit: Int = 200): List<TranslationLogEntity> =
        database.translationLogDao().getRecent(limit)

    suspend fun clearAll() = database.translationLogDao().clearAll()

    suspend fun exportText(appVersion: String): String? {
        val entries = getRecent(MAX_ENTRIES)
        if (entries.isEmpty()) return null
        return formatTranslationLogExport(appVersion, entries)
    }

    companion object {
        const val MAX_ENTRIES = 500
        const val RETENTION_MS = 30L * 24L * 60L * 60L * 1000L
        private const val PREVIEW_CHARS = 2000
    }
}

internal fun sha256Hex(value: String): String =
    MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

internal fun formatTranslationLogExport(
    appVersion: String,
    entries: List<TranslationLogEntity>,
): String = buildString {
    appendLine("Kagiri logs")
    appendLine("Version: $appVersion")
    appendLine("Exported: ${Instant.now()}")
    appendLine("Entries: ${entries.size}")
    appendLine("Book text previews are omitted.")
    entries.forEach { entry ->
        appendLine()
        appendLine("[${Instant.ofEpochMilli(entry.createdAt)}] " +
            if (entry.success) "SUCCESS" else "FAILED")
        appendLine("provider=${entry.provider} ${entry.sourceLang}->${entry.targetLang} " +
            "durationMs=${entry.durationMs} fromCache=${entry.fromCache}")
        appendLine("bookId=${entry.bookId ?: "-"} chapterId=${entry.chapterId ?: "-"} " +
            "sourceChars=${entry.sourceChars} translatedChars=${entry.translatedChars}")
        entry.errorMessage?.takeIf { it.isNotBlank() }?.let {
            appendLine("error=$it")
        }
    }
}
