package com.example.mobilereader.data.parser

import java.security.MessageDigest


private val HEX_CHARS = charArrayOf(
    '0', '1', '2', '3', '4', '5', '6', '7',
    '8', '9', 'a', 'b', 'c', 'd', 'e', 'f',
)
private val UNSAFE_CACHE_CHARS = Regex("[^A-Za-z0-9._-]")

internal fun resourceDigest(canonical: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
    val chars = CharArray(32)
    for (index in 0 until 16) {
        val value = bytes[index].toInt() and 0xff
        chars[index * 2] = HEX_CHARS[value ushr 4]
        chars[index * 2 + 1] = HEX_CHARS[value and 0x0f]
    }
    return String(chars)
}

internal fun resourceCacheFileName(
    prefix: String,
    canonical: String,
    displayName: String,
): String {
    val leaf = displayName.substringAfterLast('/')
        .replace(UNSAFE_CACHE_CHARS, "_")
        .trim('_')
        .takeLast(80)
        .ifBlank { "resource" }
    return "${prefix}_${resourceDigest(canonical)}_$leaf"
}
