package ai.kany.labs.usagetracker.network

import ai.kany.labs.usagetracker.network.models.*
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.*

interface VisionApiService {

    @Multipart
    @POST("ai/v1/vision/analyze-image-upload")
    suspend fun analyzeImageUpload(
        @Part file: MultipartBody.Part,
        @Part("user_id") userId: RequestBody,
        @Part("hint_category") hintCategory: RequestBody? = null
    ): Response<AnalyzeImageUploadResponse>

    @POST("ai/v1/conversation/send-message")
    suspend fun sendMessage(
        @Body request: SendMessageRequest
    ): Response<SendMessageResponse>

    @Multipart
    @POST("ai/v1/vision/conversation/{id}/add-image")
    suspend fun addImageToConversation(
        @Path("id") conversationId: String,
        @Part file: MultipartBody.Part,
        @Part("image_type") imageType: RequestBody
    ): Response<AddImageToConversationResponse>

    @Multipart
    @POST("ai/v1/vision/conversation/{id}/add-document")
    suspend fun addDocumentToConversation(
        @Path("id") conversationId: String,
        @Part file: MultipartBody.Part,
        @Part("document_type") documentType: RequestBody? = null,
        @Part("extraction_focus") extractionFocus: RequestBody? = null
    ): Response<AddDocumentToConversationResponse>

    @POST("ai/v1/conversation/{id}/end")
    suspend fun endConversation(
        @Path("id") conversationId: String,
        @Body request: EndConversationRequest
    ): Response<EndConversationResponse>

    @GET("ai/v1/conversation/active-sessions")
    suspend fun getActiveSessions(
        @Query("user_id") userId: String
    ): Response<List<ConversationSession>>

    @GET("ai/v1/vision/health")
    suspend fun getHealthCheck(): Response<Map<String, String>>
}