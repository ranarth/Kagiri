package ranarth.kagiri.core

object TranslationProviderIds {
    const val GOOGLE = "google"
    const val GOOGLE_ADVANCED = "google_advanced"
    const val GEMINI = "gemini"
    const val OPENAI = "openai"
    const val OPENAI_COMPATIBLE = "openai_compatible"
    const val ANTHROPIC = "anthropic"
    const val DEEPL = "deepl"
    const val YANDEX_CLOUD = "yandex_cloud"
    const val YANDEX_FREE = "yandex_free"
    const val OFF = "off"
}

data class TranslationProviderOption(
    val id: String,
    val label: String,
    val requiresApiKey: Boolean,
    val isLlm: Boolean = false,
)

val TranslationProviderOptions = listOf(
    TranslationProviderOption(
        TranslationProviderIds.GOOGLE,
        "Google Translate",
        requiresApiKey = false,
    ),
    TranslationProviderOption(
        TranslationProviderIds.GOOGLE_ADVANCED,
        "Google Translate Advanced",
        requiresApiKey = false,
    ),
    TranslationProviderOption(
        TranslationProviderIds.GEMINI,
        "Google Gemini API",
        requiresApiKey = true,
        isLlm = true,
    ),
    TranslationProviderOption(
        TranslationProviderIds.OPENAI,
        "OpenAI",
        requiresApiKey = true,
        isLlm = true,
    ),
    TranslationProviderOption(
        TranslationProviderIds.OPENAI_COMPATIBLE,
        "OpenAI-compatible API",
        requiresApiKey = false,
        isLlm = true,
    ),
    TranslationProviderOption(
        TranslationProviderIds.ANTHROPIC,
        "Anthropic API",
        requiresApiKey = true,
        isLlm = true,
    ),
    TranslationProviderOption(
        TranslationProviderIds.DEEPL,
        "DeepL API",
        requiresApiKey = true,
    ),
    TranslationProviderOption(
        TranslationProviderIds.YANDEX_CLOUD,
        "Yandex Cloud Translate",
        requiresApiKey = true,
    ),
    TranslationProviderOption(
        TranslationProviderIds.YANDEX_FREE,
        "Yandex Translate (unofficial)",
        requiresApiKey = false,
    ),
)

fun normalizeTranslationProvider(raw: String?): String =
    when (raw?.trim()?.lowercase()?.replace('-', '_')?.replace(' ', '_')) {
        "google", "google_translate", "google_free", "gtx", "" , null ->
            TranslationProviderIds.GOOGLE
        "cloud", "google_cloud", "google_cloud_translation" ->
            TranslationProviderIds.GOOGLE
        "advance", "advanced", "google_advance", "google_advanced",
        "google_translate_advance", "google_translate_advanced",
        "google_pa", "google_translate_enhanced" ->
            TranslationProviderIds.GOOGLE_ADVANCED
        "gemini", "google_gemini", "google_gemini_api" ->
            TranslationProviderIds.GEMINI
        "openai" -> TranslationProviderIds.OPENAI
        "openai_compatible", "openai_compatible_api", "llm" ->
            TranslationProviderIds.OPENAI_COMPATIBLE
        "anthropic", "claude", "anthropic_api" ->
            TranslationProviderIds.ANTHROPIC
        "deepl", "deepl_api" -> TranslationProviderIds.DEEPL
        "yandex_cloud", "yandex_cloud_translate" ->
            TranslationProviderIds.YANDEX_CLOUD
        "yandex_free", "yandex_translate_unofficial", "yandex" ->
            TranslationProviderIds.YANDEX_FREE
        else -> TranslationProviderIds.GOOGLE
    }

fun normalizeTranslationFallbackProvider(raw: String?): String {
    val normalized = raw?.trim()?.lowercase()?.replace('-', '_')?.replace(' ', '_')
    if (normalized.isNullOrBlank() || normalized == TranslationProviderIds.OFF) {
        return TranslationProviderIds.OFF
    }
    return normalizeTranslationProvider(normalized)
}

fun translationProviderLabel(provider: String?): String {
    val normalized = normalizeTranslationProvider(provider)
    return TranslationProviderOptions.first { it.id == normalized }.label
}

fun deepLTranslateUrl(apiKey: String): String =
    if (apiKey.trim().endsWith(":fx")) {
        "https://api-free.deepl.com/v2/translate"
    } else {
        "https://api.deepl.com/v2/translate"
    }

fun deepLLanguageCode(language: String, target: Boolean): String {
    val normalized = language.trim().replace('_', '-').lowercase()
    return when (normalized) {
        "en" -> if (target) "EN-US" else "EN"
        "pt" -> if (target) "PT-BR" else "PT"
        "zh", "zh-cn", "zh-hans" -> "ZH-HANS"
        "zh-tw", "zh-hant" -> "ZH-HANT"
        "nb", "no" -> "NB"
        else -> normalized.substringBefore('-').uppercase()
    }
}

fun yandexLanguageCode(language: String): String =
    language.trim().replace('_', '-').lowercase().substringBefore('-')
