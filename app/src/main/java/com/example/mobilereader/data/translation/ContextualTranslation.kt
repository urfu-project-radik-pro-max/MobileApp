package com.example.mobilereader.data.translation

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Serializable
data class ContextualTranslationRequest(
    val selectedText: String,
    val surroundingParagraph: String,
    val context: String,
    val sourceLanguage: String?,
    val targetLanguage: String,
    val instruction: String,
)

@Serializable
data class ContextualTranslationResponse(
    val translation: String,
    val explanation: String,
    val nuance: String? = null,
)

sealed interface ContextualTranslationResult {
    data object Demonstration : ContextualTranslationResult
    data class Complete(val response: ContextualTranslationResponse) : ContextualTranslationResult
}

enum class ContextualTranslationProblem {
    EMPTY_BOOK,
    INVALID_SELECTION,
    EMPTY_SELECTION,
    SELECTED_TEXT_TOO_LONG,
    PARAGRAPH_TOO_LONG,
    INVALID_SERVER_ADDRESS,
    UNENCRYPTED_CONNECTION,
    SERVER_RESPONSE,
    INVALID_RESPONSE,
    NETWORK,
}

class ContextualTranslationException(
    val problem: ContextualTranslationProblem,
    val statusCode: Int? = null,
) : Exception()

class ContextualTranslationGateway(
    private val allowUnencryptedConnection: Boolean,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun translate(
        request: ContextualTranslationRequest,
        serverAddress: String,
    ): ContextualTranslationResult {
        if (serverAddress.isBlank()) {
            return ContextualTranslationResult.Demonstration
        }

        val address = try {
            URL(serverAddress.trim())
        } catch (error: Exception) {
            throw ContextualTranslationException(ContextualTranslationProblem.INVALID_SERVER_ADDRESS)
        }
        if (address.protocol != "https" && address.protocol != "http") {
            throw ContextualTranslationException(ContextualTranslationProblem.INVALID_SERVER_ADDRESS)
        }
        if (address.protocol == "http" && !allowUnencryptedConnection) {
            throw ContextualTranslationException(ContextualTranslationProblem.UNENCRYPTED_CONNECTION)
        }

        val ioExecutor = Dispatchers.IO.asExecutor()
        return suspendCancellableCoroutine { continuation ->
            val activeConnection = AtomicReference<HttpURLConnection?>(null)
            continuation.invokeOnCancellation {
                ioExecutor.execute {
                    activeConnection.get()?.let { connection ->
                        runCatching { connection.disconnect() }
                    }
                }
            }
            ioExecutor.execute {
                if (!continuation.isActive) return@execute
                val connection = try {
                    address.openConnection() as HttpURLConnection
                } catch (error: Exception) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(
                            ContextualTranslationException(ContextualTranslationProblem.NETWORK),
                        )
                    }
                    return@execute
                }
                activeConnection.set(connection)
                if (!continuation.isActive) {
                    runCatching { connection.disconnect() }
                    return@execute
                }
                try {
                    connection.requestMethod = "POST"
                    connection.connectTimeout = 10_000
                    connection.readTimeout = 90_000
                    connection.doOutput = true
                    connection.instanceFollowRedirects = false
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    connection.setRequestProperty("Accept", "application/json")
                    connection.outputStream.use { output ->
                        output.write(json.encodeToString(request).toByteArray(Charsets.UTF_8))
                    }
                    if (!continuation.isActive) return@execute
                    if (connection.responseCode !in 200..299) {
                        throw ContextualTranslationException(
                            ContextualTranslationProblem.SERVER_RESPONSE,
                            connection.responseCode,
                        )
                    }
                    val contentLength = connection.contentLengthLong
                    if (contentLength > MAX_RESPONSE_BYTES) {
                        throw ContextualTranslationException(ContextualTranslationProblem.INVALID_RESPONSE)
                    }
                    val responseBody = connection.inputStream.use { input ->
                        val buffer = ByteArray(8 * 1024)
                        val output = ByteArrayOutputStream()
                        var total = 0
                        while (true) {
                            if (!continuation.isActive) return@execute
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            if (total > MAX_RESPONSE_BYTES) {
                                throw ContextualTranslationException(
                                    ContextualTranslationProblem.INVALID_RESPONSE,
                                )
                            }
                            output.write(buffer, 0, read)
                        }
                        output.toString(Charsets.UTF_8.name())
                    }
                    val response = try {
                        json.decodeFromString<ContextualTranslationResponse>(responseBody)
                    } catch (error: Exception) {
                        throw ContextualTranslationException(ContextualTranslationProblem.INVALID_RESPONSE)
                    }
                    if (response.translation.isBlank() && response.explanation.isBlank()) {
                        throw ContextualTranslationException(ContextualTranslationProblem.INVALID_RESPONSE)
                    }
                    if (continuation.isActive) {
                        continuation.resume(ContextualTranslationResult.Complete(response))
                    }
                } catch (error: CancellationException) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                } catch (error: ContextualTranslationException) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                } catch (error: Exception) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(
                            ContextualTranslationException(ContextualTranslationProblem.NETWORK),
                        )
                    }
                } finally {
                    runCatching { connection.disconnect() }
                }
            }
        }
    }

    private companion object {
        const val MAX_RESPONSE_BYTES = 1 * 1024 * 1024
    }
}
