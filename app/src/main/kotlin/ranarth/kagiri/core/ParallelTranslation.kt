package ranarth.kagiri.core

object ParallelTranslationModes {
    const val OFF = "off"
    const val TRANSLATION_FIRST = "translation_first"
    const val ORIGINAL_FIRST = "original_first"
}

enum class NovelTextKind {
    ORIGINAL,
    TRANSLATION,
}

fun normalizeParallelTranslationMode(raw: String?): String =
    when (raw?.trim()?.lowercase()) {
        ParallelTranslationModes.TRANSLATION_FIRST ->
            ParallelTranslationModes.TRANSLATION_FIRST
        ParallelTranslationModes.ORIGINAL_FIRST,
        "bilingual",
        -> ParallelTranslationModes.ORIGINAL_FIRST
        else -> ParallelTranslationModes.OFF
    }

fun migrateLegacyNovelTranslationMode(
    displayMode: String?,
    parallelMode: String?,
): String {
    val parallelOrder = when (parallelMode?.trim()?.lowercase()) {
        ParallelTranslationModes.TRANSLATION_FIRST ->
            ParallelTranslationModes.TRANSLATION_FIRST
        ParallelTranslationModes.ORIGINAL_FIRST ->
            ParallelTranslationModes.ORIGINAL_FIRST
        else -> null
    }
    return when (displayMode?.trim()?.lowercase()) {
        "bilingual" -> parallelOrder ?: ParallelTranslationModes.ORIGINAL_FIRST
        "replace" -> ParallelTranslationModes.OFF
        "off" -> parallelOrder ?: ParallelTranslationModes.OFF
        else -> normalizeParallelTranslationMode(parallelMode ?: displayMode)
    }
}

fun novelTranslationDisplayOrder(
    translationEnabled: Boolean,
    parallelMode: String?,
    hasTranslation: Boolean,
): List<NovelTextKind> {
    if (!translationEnabled || !hasTranslation) {
        return listOf(NovelTextKind.ORIGINAL)
    }
    return when (normalizeParallelTranslationMode(parallelMode)) {
        ParallelTranslationModes.TRANSLATION_FIRST -> listOf(
            NovelTextKind.TRANSLATION,
            NovelTextKind.ORIGINAL,
        )
        ParallelTranslationModes.ORIGINAL_FIRST -> listOf(
            NovelTextKind.ORIGINAL,
            NovelTextKind.TRANSLATION,
        )
        else -> listOf(NovelTextKind.TRANSLATION)
    }
}
