package com.example.mobilereader.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Scale
import coil3.toBitmap
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import kotlin.math.roundToInt

internal enum class EpubSourceStatus { AVAILABLE, MISSING, UNAVAILABLE }

internal interface EpubSources {
    fun persistedReads(): Set<String>
    fun persistRead(sourceUri: String)
    fun releaseRead(sourceUri: String)
    fun probe(sourceUri: String): EpubSourceStatus
    fun open(sourceUri: String): InputStream?
}

internal class AndroidEpubSources(private val resolver: ContentResolver) : EpubSources {
    override fun persistedReads(): Set<String> =
        resolver.persistedUriPermissions.filter { it.isReadPermission }.mapTo(mutableSetOf()) { it.uri.toString() }

    override fun persistRead(sourceUri: String) {
        val uri = Uri.parse(sourceUri)
        require(uri.scheme == ContentResolver.SCHEME_CONTENT && !uri.authority.isNullOrEmpty())
        resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    override fun releaseRead(sourceUri: String) {
        try {
            resolver.releasePersistableUriPermission(Uri.parse(sourceUri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (problem: SecurityException) {
            if (sourceUri in persistedReads()) throw problem
        }
    }

    override fun probe(sourceUri: String): EpubSourceStatus {
        val uri = Uri.parse(sourceUri)
        return try {
            val cursor = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            cursor?.use {
                when {
                    it.moveToFirst() -> EpubSourceStatus.AVAILABLE
                    it.extras.getBoolean(DocumentsContract.EXTRA_LOADING) ||
                        it.extras.containsKey(DocumentsContract.EXTRA_ERROR) -> EpubSourceStatus.UNAVAILABLE
                    else -> EpubSourceStatus.MISSING
                }
            } ?: probeLocalDocument(uri)
        } catch (problem: SecurityException) {
            if (sourceUri in persistedReads()) EpubSourceStatus.UNAVAILABLE else EpubSourceStatus.MISSING
        } catch (_: Exception) {
            EpubSourceStatus.UNAVAILABLE
        }
    }

    private fun probeLocalDocument(uri: Uri): EpubSourceStatus {
        val localDocument = when (uri.authority) {
            "com.android.externalstorage.documents" ->
                DocumentsContract.getDocumentId(uri).startsWith("primary:", ignoreCase = true)
            "com.android.providers.downloads.documents" ->
                DocumentsContract.getDocumentId(uri).startsWith("raw:/storage/emulated/")
            else -> false
        }
        if (!localDocument) return EpubSourceStatus.UNAVAILABLE
        return try {
            resolver.openAssetFileDescriptor(uri, "r").use {
                if (it == null) EpubSourceStatus.UNAVAILABLE else EpubSourceStatus.AVAILABLE
            }
        } catch (_: FileNotFoundException) {
            EpubSourceStatus.MISSING
        }
    }

    override fun open(sourceUri: String): InputStream? = resolver.openInputStream(Uri.parse(sourceUri))
}

internal suspend fun writeCoverThumbnail(context: Context, bytes: ByteArray, file: File): Boolean {
    val maxSide = 256
    val request = ImageRequest.Builder(context)
        .data(bytes)
        .size(maxSide)
        .scale(Scale.FIT)
        .precision(Precision.EXACT)
        .allowHardware(false)
        .memoryCachePolicy(CachePolicy.DISABLED)
        .diskCachePolicy(CachePolicy.DISABLED)
        .build()
    val image = (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image ?: return false
    val scale = (maxSide.toDouble() / maxOf(image.width, image.height)).coerceAtMost(1.0)
    val width = (image.width * scale).roundToInt().coerceAtLeast(1)
    val height = (image.height * scale).roundToInt().coerceAtLeast(1)
    val bitmap = image.toBitmap(width, height)
    return file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 82, it) }
}
