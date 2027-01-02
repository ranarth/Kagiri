package ranarth.kagiri.sources

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

internal data class DecodedHttpBody(
    val text: String,
    val charsetName: String,
)

private const val META_SNIFF_LIMIT = 4096

private val HEADER_CHARSET = Regex(
    """(?i)charset\s*=\s*"?([^";\s]+)"?""",
)
private val META_CHARSET = Regex(
    """(?is)<meta\b[^>]*?\bcharset\s*=\s*["']?\s*([A-Za-z0-9._:+-]+)""",
)
private val XML_ENCODING = Regex(
    """(?is)<\?xml\b[^>]*?\bencoding\s*=\s*["']([A-Za-z0-9._:+-]+)["']""",
)

/**
 * Resolves a charset label as sites declare it. Legacy CJK labels map to
 * the superset decoder browsers use (GB2312 to GBK, Shift_JIS to
 * windows-31j, EUC-KR to windows-949), so characters outside the strict
 * original set still decode. Returns null for unknown or unsupported
 * labels instead of throwing.
 */
internal fun resolveCharsetLabel(label: String?): Charset? {
    val normalized = label?.trim()?.trim('"', '\'')?.lowercase().orEmpty()
    if (normalized.isEmpty()) return null
    val candidates = when (normalized) {
        "gbk", "x-gbk", "gb2312", "gb-2312", "gb_2312", "gb_2312-80",
        "iso-ir-58", "chinese", "csiso58gb231280", "csgb2312",
        -> listOf("GBK")
        "gb18030" -> listOf("GB18030", "GBK")
        "big5", "big5-hkscs", "cn-big5", "x-x-big5", "csbig5",
        -> listOf("Big5")
        "shift_jis", "shift-jis", "sjis", "s_jis", "x-sjis", "ms932",
        "windows-31j", "csshiftjis", "ms_kanji",
        -> listOf("windows-31j", "Shift_JIS")
        "euc-jp", "x-euc-jp", "cseucpkdfmtjapanese" -> listOf("EUC-JP")
        "euc-kr", "ks_c_5601-1987", "ks_c_5601", "ksc5601", "korean",
        "windows-949", "x-windows-949", "iso-ir-149", "csksc56011987",
        -> listOf("windows-949", "x-windows-949", "EUC-KR")
        "iso-8859-1", "iso8859-1", "iso88591", "latin1", "us-ascii",
        "ascii", "ansi_x3.4-1968", "iso-ir-6",
        -> listOf("windows-1252", "ISO-8859-1")
        "utf8", "unicode-1-1-utf-8" -> listOf("UTF-8")
        else -> listOf(normalized)
    }
    for (candidate in candidates) {
        val charset = runCatching { Charset.forName(candidate) }.getOrNull()
        if (charset != null) return charset
    }
    return null
}

/** Charset label declared by a `<meta>` tag or XML prolog, if any. */
internal fun sniffDeclaredCharset(bytes: ByteArray): String? {
    if (bytes.isEmpty()) return null
    val head = String(
        bytes,
        0,
        minOf(bytes.size, META_SNIFF_LIMIT),
        Charsets.ISO_8859_1,
    )
    return META_CHARSET.find(head)?.groupValues?.get(1)
        ?: XML_ENCODING.find(head)?.groupValues?.get(1)
}

private fun bomCharset(bytes: ByteArray): Charset? = when {
    bytes.size >= 3 &&
        bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() &&
        bytes[2] == 0xBF.toByte() -> Charsets.UTF_8
    bytes.size >= 2 &&
        bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
        resolveCharsetLabel("UTF-16LE")
    bytes.size >= 2 &&
        bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
        resolveCharsetLabel("UTF-16BE")
    else -> null
}

private fun isSniffableContentType(contentType: String?): Boolean {
    val type = contentType?.substringBefore(';')?.trim()?.lowercase()
    return type.isNullOrEmpty() ||
        type.contains("html") || type.contains("xml") ||
        type.startsWith("text/")
}

/**
 * Decodes a response body to a UTF-8-ready string for plugins.
 * Precedence: explicit Content-Type charset, then BOM, then a `<meta>`
 * charset / XML encoding declaration in the first bytes, then the
 * caller-supplied fallback (per-call or plugin-declared), then UTF-8.
 * Unknown labels fall through to the next source; malformed byte
 * sequences decode to U+FFFD instead of throwing.
 */
internal fun decodeHttpBody(
    bytes: ByteArray,
    contentType: String?,
    fallbackCharsetLabel: String? = null,
): DecodedHttpBody {
    if (bytes.isEmpty()) return DecodedHttpBody("", Charsets.UTF_8.name())
    val headerLabel = contentType?.let { HEADER_CHARSET.find(it)?.groupValues?.get(1) }
    val charset = resolveCharsetLabel(headerLabel)
        ?: bomCharset(bytes)
        ?: if (isSniffableContentType(contentType)) {
            resolveCharsetLabel(sniffDeclaredCharset(bytes))
        } else {
            null
        }
        ?: resolveCharsetLabel(fallbackCharsetLabel)
        ?: Charsets.UTF_8
    val text = charset.newDecoder()
        .onMalformedInput(CodingErrorAction.REPLACE)
        .onUnmappableCharacter(CodingErrorAction.REPLACE)
        .decode(ByteBuffer.wrap(bytes))
        .toString()
        .removePrefix("\uFEFF")
    return DecodedHttpBody(text, charset.name())
}

/**
 * Percent-encodes [text] from its bytes in [charsetLabel] (UTF-8 when
 * absent or unknown), for sites whose search expects e.g. GBK bytes.
 */
internal fun formUrlEncode(text: String, charsetLabel: String? = null): String {
    val charset = resolveCharsetLabel(charsetLabel) ?: Charsets.UTF_8
    return URLEncoder.encode(text, charset.name()).replace("+", "%20")
}

internal fun formUrlDecode(text: String, charsetLabel: String? = null): String {
    val charset = resolveCharsetLabel(charsetLabel) ?: Charsets.UTF_8
    return runCatching { URLDecoder.decode(text, charset.name()) }
        .getOrDefault(text)
}
