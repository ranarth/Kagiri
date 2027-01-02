package ranarth.kagiri.core

import ranarth.kagiri.data.db.GlossaryEntryEntity

fun normalizeGlossaryLanguageCode(code: String, fallback: String = ""): String =
    code.trim().lowercase().ifBlank { fallback }

private fun glossaryLanguageBase(code: String): String =
    normalizeGlossaryLanguageCode(code).substringBefore('-')

fun glossaryTermMatchesPair(
    termSourceLang: String,
    termTargetLang: String,
    translationSourceLang: String,
    translationTargetLang: String,
): Boolean {
    val termTarget = glossaryLanguageBase(termTargetLang).ifBlank { "id" }
    val requestTarget = glossaryLanguageBase(translationTargetLang).ifBlank { "id" }
    if (termTarget != requestTarget) return false
    val termSource = glossaryLanguageBase(termSourceLang)
    val requestSource = glossaryLanguageBase(translationSourceLang)
    if (termSource.isBlank() || termSource == "auto") return true
    if (requestSource.isBlank() || requestSource == "auto") return true
    return termSource == requestSource
}

fun selectEffectiveGlossaryTerms(
    terms: List<GlossaryEntryEntity>,
    translationSourceLang: String,
    translationTargetLang: String,
): List<GlossaryEntryEntity> {
    val requestSource = glossaryLanguageBase(translationSourceLang)
    return terms
        .filter { it.sourceTerm.isNotBlank() }
        .filter {
            glossaryTermMatchesPair(
                it.sourceLang,
                it.targetLang,
                translationSourceLang,
                translationTargetLang,
            )
        }
        .sortedWith(
            compareByDescending<GlossaryEntryEntity> { it.bookId != null }
                .thenByDescending {
                    val termSource = glossaryLanguageBase(it.sourceLang)
                    termSource.isNotBlank() && termSource != "auto" &&
                        termSource == requestSource
                }
                .thenByDescending { it.sourceTerm.length },
        )
        .groupBy { it.sourceTerm.lowercase() to it.caseSensitive }
        .values.map { it.first() }
        .sortedByDescending { it.sourceTerm.length }
}

fun glossaryTermsFingerprint(terms: List<GlossaryEntryEntity>): String =
    terms.joinToString("\u0000") { term ->
        listOf(
            term.sourceTerm,
            term.targetTerm,
            normalizeGlossaryLanguageCode(term.sourceLang, "auto"),
            normalizeGlossaryLanguageCode(term.targetLang, "id"),
            term.caseSensitive.toString(),
            term.bookId?.toString().orEmpty(),
        ).joinToString("\u0001")
    }
