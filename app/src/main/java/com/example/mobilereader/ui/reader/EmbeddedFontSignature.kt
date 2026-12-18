package com.example.mobilereader.ui.reader

import com.example.mobilereader.data.model.BookFont
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest


internal fun embeddedFontSignature(fonts: List<BookFont>): String {
    val records = fonts.map { font ->
        EmbeddedFontRecord(
            family = font.family,
            bold = font.bold,
            italic = font.italic,
            fileState = fontFileState(File(font.path)),
        )
    }.sortedWith(
        compareBy<EmbeddedFontRecord>(
            { it.family },
            { it.bold },
            { it.italic },
            { it.fileState },
        ),
    )

    val digest = MessageDigest.getInstance("SHA-256")
    records.forEach { record ->
        digest.updateFramed(record.family)
        digest.update(if (record.bold) 1 else 0)
        digest.update(if (record.italic) 1 else 0)
        digest.updateFramed(record.fileState)
    }
    return digest.digest().toLowerHex()
}

private data class EmbeddedFontRecord(
    val family: String,
    val bold: Boolean,
    val italic: Boolean,
    val fileState: String,
)

private const val FULL_HASH_THRESHOLD_BYTES = 16_384L
private const val FONT_SAMPLE_BYTES = 4_096

private fun fontFileState(file: File): String {
    if (!file.isFile) return "missing"
    return runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        val length = file.length()
        for (shift in 56 downTo 0 step 8) {
            digest.update((length ushr shift).toByte())
        }
        RandomAccessFile(file, "r").use { input ->
            if (length <= FULL_HASH_THRESHOLD_BYTES) {
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (read > 0) digest.update(buffer, 0, read)
                }
            } else {
                val sample = ByteArray(FONT_SAMPLE_BYTES)
                val offsets = longArrayOf(
                    0L,
                    ((length / 2L) - (FONT_SAMPLE_BYTES / 2L)).coerceAtLeast(0L),
                    (length - FONT_SAMPLE_BYTES).coerceAtLeast(0L),
                )
                for (offset in offsets) {
                    input.seek(offset)
                    var remaining = FONT_SAMPLE_BYTES
                    while (remaining > 0) {
                        val read = input.read(sample, 0, remaining)
                        if (read <= 0) break
                        digest.update(sample, 0, read)
                        remaining -= read
                    }
                }
            }
        }
        "bytes:${digest.digest().toLowerHex()}"
    }.getOrElse {
        "unreadable"
    }
}


private fun MessageDigest.updateFramed(value: String) {
    val bytes = value.toByteArray(Charsets.UTF_8)
    update(
        byteArrayOf(
            (bytes.size ushr 24).toByte(),
            (bytes.size ushr 16).toByte(),
            (bytes.size ushr 8).toByte(),
            bytes.size.toByte(),
        )
    )
    update(bytes)
}

private fun ByteArray.toLowerHex(): String {
    val alphabet = "0123456789abcdef"
    return buildString(size * 2) {
        for (byte in this@toLowerHex) {
            val value = byte.toInt() and 0xff
            append(alphabet[value ushr 4])
            append(alphabet[value and 0x0f])
        }
    }
}
