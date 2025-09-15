package ai.kany.labs.usagetracker.network

import android.content.Context
import ai.kany.labs.usagetracker.network.models.*
import ai.kany.labs.usagetracker.config.ApiConfig
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

class VisionApiClient(context: Context) {

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(ApiConfig.TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(ApiConfig.TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(ApiConfig.TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val original = chain.request()
            val requestBuilder = original.newBuilder()
                .header("Accept", "application/json")

            // Add authentication headers if configured
            ApiConfig.authToken?.let { token ->
                requestBuilder.header("Authorization", token)
            }

            chain.proceed(requestBuilder.build())
        }
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        })
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(ApiConfig.BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    private val apiService = retrofit.create(VisionApiService::class.java)

    suspend fun analyzeImageUpload(
        imageFile: File,
        userId: String,
        hintCategory: String? = null
    ): Result<AnalyzeImageUploadResponse> {
        return retryWithBackoff(maxRetries = 3) {
            try {
                val imagePart = createImagePart(imageFile, "file")
                val userIdBody = userId.toRequestBody("text/plain".toMediaType())
                val hintCategoryBody = hintCategory?.toRequestBody("text/plain".toMediaType())

                val response = apiService.analyzeImageUpload(
                    file = imagePart,
                    userId = userIdBody,
                    hintCategory = hintCategoryBody
                )

                handleResponse(response)
            } catch (e: Exception) {
                Result.failure(VisionApiException("Failed to analyze image upload", e))
            }
        }
    }

    suspend fun sendMessage(
        conversationId: String,
        message: String,
        messageType: String = "text"
    ): Result<SendMessageResponse> {
        return try {
            val request = SendMessageRequest(
                conversationId = conversationId,
                message = message,
                messageType = messageType
            )

            val response = apiService.sendMessage(request)
            handleResponse(response)
        } catch (e: Exception) {
            Result.failure(VisionApiException("Failed to send message", e))
        }
    }

    suspend fun addImageToConversation(
        conversationId: String,
        imageFile: File,
        imageType: String? = null
    ): Result<AddImageToConversationResponse> {
        return try {
            val imagePart = createImagePart(imageFile, "file")
            val imageTypeBody = (imageType ?: "").toRequestBody("text/plain".toMediaType())

            val response = apiService.addImageToConversation(
                conversationId = conversationId,
                file = imagePart,
                imageType = imageTypeBody
            )

            handleResponse(response)
        } catch (e: Exception) {
            Result.failure(VisionApiException("Failed to add image to conversation", e))
        }
    }

    suspend fun addDocumentToConversation(
        conversationId: String,
        documentFile: File,
        documentType: String? = null,
        extractionFocus: String = "comprehensive"
    ): Result<AddDocumentToConversationResponse> {
        return try {
            val documentPart = createDocumentPart(documentFile, "file")
            val documentTypeBody = documentType?.toRequestBody("text/plain".toMediaType())
            val extractionFocusBody = extractionFocus.toRequestBody("text/plain".toMediaType())

            val response = apiService.addDocumentToConversation(
                conversationId = conversationId,
                file = documentPart,
                documentType = documentTypeBody,
                extractionFocus = extractionFocusBody
            )

            handleResponse(response)
        } catch (e: Exception) {
            Result.failure(VisionApiException("Failed to add document to conversation", e))
        }
    }

    suspend fun endConversation(
        conversationId: String,
        reason: String = "user_completed"
    ): Result<EndConversationResponse> {
        return try {
            val request = EndConversationRequest(reason = reason)
            val response = apiService.endConversation(conversationId, request)
            handleResponse(response)
        } catch (e: Exception) {
            Result.failure(VisionApiException("Failed to end conversation", e))
        }
    }

    suspend fun getActiveSessions(userId: String): Result<List<ConversationSession>> {
        return try {
            val response = apiService.getActiveSessions(userId)
            handleResponse(response)
        } catch (e: Exception) {
            Result.failure(VisionApiException("Failed to get active sessions", e))
        }
    }

    suspend fun checkHealth(): Result<Map<String, String>> {
        return try {
            val response = apiService.getHealthCheck()
            handleResponse(response)
        } catch (e: Exception) {
            Result.failure(VisionApiException("Health check failed", e))
        }
    }

    private fun createImagePart(file: File, partName: String): MultipartBody.Part {
        val mimeType = when (file.extension.lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/*"
        }

        val requestBody = file.asRequestBody(mimeType.toMediaType())
        return MultipartBody.Part.createFormData(partName, file.name, requestBody)
    }

    private fun createDocumentPart(file: File, partName: String): MultipartBody.Part {
        val mimeType = when (file.extension.lowercase()) {
            "pdf" -> "application/pdf"
            "txt" -> "text/plain"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            else -> "application/octet-stream"
        }

        val requestBody = file.asRequestBody(mimeType.toMediaType())
        return MultipartBody.Part.createFormData(partName, file.name, requestBody)
    }

    private fun <T> handleResponse(response: Response<T>): Result<T> {
        return if (response.isSuccessful) {
            val body = response.body()
            if (body != null) {
                Result.success(body)
            } else {
                Result.failure(VisionApiException("Empty response body"))
            }
        } else {
            val errorMessage = response.errorBody()?.string() ?: "Unknown error"
            Result.failure(VisionApiException("API Error ${response.code()}: $errorMessage"))
        }
    }

    private suspend fun <T> retryWithBackoff(
        maxRetries: Int = 3,
        baseDelayMs: Long = 1000L,
        block: suspend () -> Result<T>
    ): Result<T> {
        var lastException: Exception? = null

        repeat(maxRetries) { attempt ->
            try {
                val result = block()

                // If success or non-network error, return immediately
                if (result.isSuccess) {
                    return result
                }

                val exception = result.exceptionOrNull()
                if (exception is VisionApiException && exception.cause != null) {
                    val rootCause = exception.cause
                    // Only retry for network-related exceptions
                    if (rootCause is java.net.SocketTimeoutException ||
                        rootCause is java.net.ConnectException ||
                        rootCause is java.io.IOException) {
                        lastException = exception

                        // Don't wait after the last attempt
                        if (attempt < maxRetries - 1) {
                            val delayMs = baseDelayMs * (1L shl attempt) // Exponential backoff
                            kotlinx.coroutines.delay(delayMs)
                        }
                    } else {
                        // Non-network error, don't retry
                        return result
                    }
                } else {
                    return result
                }
            } catch (e: Exception) {
                lastException = e

                // Only retry for network-related exceptions
                if (e is java.net.SocketTimeoutException ||
                    e is java.net.ConnectException ||
                    e is java.io.IOException) {

                    // Don't wait after the last attempt
                    if (attempt < maxRetries - 1) {
                        val delayMs = baseDelayMs * (1L shl attempt) // Exponential backoff
                        kotlinx.coroutines.delay(delayMs)
                    }
                } else {
                    // Non-network error, don't retry
                    return Result.failure(VisionApiException("API call failed", e))
                }
            }
        }

        return Result.failure(VisionApiException("API call failed after $maxRetries retries", lastException))
    }
}

class VisionApiException(message: String, cause: Throwable? = null) : Exception(message, cause)