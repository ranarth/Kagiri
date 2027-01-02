package ranarth.kagiri.core

// Obfuscated at rest only: a client-side key is still recoverable at runtime.
// It is not a secret; user-configured keys are tried first and this is the fallback.
private const val ENCODED_GOOGLE_ADVANCED_KEY =
    "0a281d08211011157068535d3d1b3625262d180" +
    "4635251473a512e011759261676785f787e5357"

private val GOOGLE_ADVANCED_KEY_MASK = byteArrayOf(
    0x4B, 0x61, 0x67, 0x69, 0x72, 0x69, 0x50, 0x41, 0x32, 0x30, 0x32, 0x37,
)

internal fun bundledGoogleAdvancedKey(): String {
    val encoded = ByteArray(ENCODED_GOOGLE_ADVANCED_KEY.length / 2)
    for (index in encoded.indices) {
        val high = ENCODED_GOOGLE_ADVANCED_KEY[index * 2].digitToInt(16)
        val low = ENCODED_GOOGLE_ADVANCED_KEY[index * 2 + 1].digitToInt(16)
        encoded[index] = ((high shl 4) or low).toByte()
    }
    return ByteArray(encoded.size) { index ->
        (encoded[index].toInt() xor
            GOOGLE_ADVANCED_KEY_MASK[index % GOOGLE_ADVANCED_KEY_MASK.size].toInt()).toByte()
    }.decodeToString()
}

internal fun googleAdvancedKeys(userKeys: List<String>): List<String> =
    (userKeys.map { it.trim() }.filter { it.isNotEmpty() } + bundledGoogleAdvancedKey())
        .distinct()
