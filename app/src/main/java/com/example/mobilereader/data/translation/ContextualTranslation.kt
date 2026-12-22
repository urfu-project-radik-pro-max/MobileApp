package com.example.mobilereader.data.translation

import com.example.mobilereader.data.parser.ResourceLimitException
import com.example.mobilereader.data.parser.readBytesBounded
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URI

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
    private companion object {
        const val MAX_RESPONSE_BYTES = 256L * 1024L
        val json = Json { ignoreUnknownKeys = true }
    }

    suspend fun translate(
        request: ContextualTranslationRequest,
        serverAddress: String,
    ): ContextualTranslationResult {
        if (serverAddress.isBlank()) {
            return ContextualTranslationResult.Demonstration
        }

        return withContext(Dispatchers.IO) {
            val address = try {
                URI(serverAddress.trim()).toURL()
            } catch (_: Exception) {
                throw ContextualTranslationException(ContextualTranslationProblem.INVALID_SERVER_ADDRESS)
            }
            if ((address.protocol != "https" && address.protocol != "http") || address.host.isNullOrBlank()) {
                throw ContextualTranslationException(ContextualTranslationProblem.INVALID_SERVER_ADDRESS)
            }
            if (address.protocol == "http" && !allowUnencryptedConnection) {
                throw ContextualTranslationException(ContextualTranslationProblem.UNENCRYPTED_CONNECTION)
            }
            val connection = try {
                address.openConnection() as HttpURLConnection
            } catch (_: Exception) {
                throw ContextualTranslationException(ContextualTranslationProblem.NETWORK)
            }
            val cancellationHandle = coroutineContext.job.invokeOnCompletion {
                if (it is CancellationException) connection.disconnect()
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
                if (connection.responseCode !in 200..299) {
                    throw ContextualTranslationException(
                        ContextualTranslationProblem.SERVER_RESPONSE,
                        connection.responseCode,
                    )
                }
                if (connection.contentLengthLong > MAX_RESPONSE_BYTES) {
                    throw ContextualTranslationException(ContextualTranslationProblem.INVALID_RESPONSE)
                }
                val responseBytes = try {
                    connection.inputStream.readBytesBounded(
                        MAX_RESPONSE_BYTES,
                        "Contextual translation response",
                    )
                } catch (_: ResourceLimitException) {
                    throw ContextualTranslationException(ContextualTranslationProblem.INVALID_RESPONSE)
                }
                val responseBody = responseBytes.toString(Charsets.UTF_8)
                val response = try {
                    json.decodeFromString<ContextualTranslationResponse>(responseBody)
                } catch (_: Exception) {
                    throw ContextualTranslationException(ContextualTranslationProblem.INVALID_RESPONSE)
                }
                if (response.translation.isBlank() && response.explanation.isBlank()) {
                    throw ContextualTranslationException(ContextualTranslationProblem.INVALID_RESPONSE)
                }
                ContextualTranslationResult.Complete(response)
            } catch (error: CancellationException) {
                throw error
            } catch (error: ContextualTranslationException) {
                throw error
            } catch (_: Exception) {
                coroutineContext.ensureActive()
                throw ContextualTranslationException(ContextualTranslationProblem.NETWORK)
            } finally {
                cancellationHandle.dispose()
                connection.disconnect()
            }
        }
    }
}
