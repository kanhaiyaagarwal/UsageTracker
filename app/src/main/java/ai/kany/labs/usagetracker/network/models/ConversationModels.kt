package ai.kany.labs.usagetracker.network.models

import com.google.gson.annotations.SerializedName

// API Request Models
data class AnalyzeImageUploadRequest(
    @SerializedName("user_id") val userId: String,
    @SerializedName("hint_category") val hintCategory: String? = null
)

data class SendMessageRequest(
    @SerializedName("conversation_id") val conversationId: String,
    @SerializedName("message") val message: String,
    @SerializedName("message_type") val messageType: String = "text"
)

data class EndConversationRequest(
    @SerializedName("reason") val reason: String = "user_completed"
)

// API Response Models
data class AnalyzeImageUploadResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("conversation_id") val conversationId: String,
    @SerializedName("conversation_starter") val conversationStarter: String?,
    @SerializedName("analysis_summary") val analysisSummary: AnalysisSummary?,
    @SerializedName("suggested_questions") val suggestedQuestions: List<SuggestedQuestion>?,
    @SerializedName("next_action") val nextAction: String?,
    @SerializedName("data_completeness") val dataCompleteness: Float = 0f
)

data class SendMessageResponse(
    @SerializedName("conversation_id") val conversationId: String,
    @SerializedName("response_id") val responseId: String,
    @SerializedName("ai_response") val aiResponse: String,
    @SerializedName("response_type") val responseType: String,
    @SerializedName("suggested_questions") val suggestedQuestions: List<SuggestedQuestion>?,
    @SerializedName("conversation_status") val conversationStatus: String,
    @SerializedName("data_completeness") val dataCompleteness: Float,
    @SerializedName("metadata") val metadata: Map<String, Any>?,
    @SerializedName("timestamp") val timestamp: String
)

data class AddImageToConversationResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("message") val message: String,
    @SerializedName("analysis_update") val analysisUpdate: String?,
    @SerializedName("data_completeness") val dataCompleteness: Float,
    @SerializedName("suggested_questions") val suggestedQuestions: List<SuggestedQuestion>?
)

data class AddDocumentToConversationResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("message") val message: String,
    @SerializedName("extracted_content") val extractedContent: ExtractedContent?,
    @SerializedName("data_completeness") val dataCompleteness: Float,
    @SerializedName("suggested_questions") val suggestedQuestions: List<SuggestedQuestion>?
)

data class EndConversationResponse(
    @SerializedName("conversation_id") val conversationId: String,
    @SerializedName("user_id") val userId: String,
    @SerializedName("status") val status: String,
    @SerializedName("goal") val goal: String,
    @SerializedName("interaction_style") val interactionStyle: String,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("last_activity") val lastActivity: String,
    @SerializedName("duration_minutes") val durationMinutes: Double,
    @SerializedName("messages_count") val messagesCount: Int,
    @SerializedName("data_completeness") val dataCompleteness: Float,
    @SerializedName("completed_topics") val completedTopics: List<String>,
    @SerializedName("collected_data") val collectedData: Map<String, Any>?,
    @SerializedName("extracted_entities") val extractedEntities: Map<String, Any>?,
    @SerializedName("context") val context: Map<String, Any>?,
    @SerializedName("session_metadata") val sessionMetadata: Map<String, Any>?,
    @SerializedName("end_reason") val endReason: String,
    @SerializedName("ended_at") val endedAt: String,
    @SerializedName("final_data_completeness") val finalDataCompleteness: Float,
    @SerializedName("total_messages") val totalMessages: Int,
    @SerializedName("conversation_duration_minutes") val conversationDurationMinutes: Double
)

data class ActiveSessionsResponse(
    @SerializedName("active_sessions") val activeSessions: List<ConversationSession>
)

// Supporting Data Models
data class AnalysisSummary(
    @SerializedName("brand") val brand: String?,
    @SerializedName("model") val model: String?,
    @SerializedName("overall_confidence") val overallConfidence: Float,
    @SerializedName("category") val category: String?,
    @SerializedName("key_features") val keyFeatures: List<String>?
)

data class SuggestedQuestion(
    @SerializedName("question_id") val questionId: String,
    @SerializedName("question") val question: String,
    @SerializedName("category") val category: String?,
    @SerializedName("priority") val priority: Float = 0f
)

data class ExtractedContent(
    @SerializedName("document_type") val documentType: String,
    @SerializedName("entities") val entities: Map<String, String>,
    @SerializedName("confidence") val confidence: Float,
    @SerializedName("extracted_text") val extractedText: String?
)

data class ConversationSession(
    @SerializedName("session_id") val sessionId: String,
    @SerializedName("expires_at") val expiresAt: String?, // Always null per new behavior
    @SerializedName("time_remaining_minutes") val timeRemainingMinutes: Int?, // Always null
    @SerializedName("status") val status: String, // 'active' | 'completed' | 'expired'
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("message_count") val messageCount: Int,
    @SerializedName("data_completeness") val dataCompleteness: Float
)

data class ConversationSummary(
    @SerializedName("appliance_profile") val applianceProfile: ApplianceProfile?,
    @SerializedName("conversation_stats") val conversationStats: ConversationStats?,
    @SerializedName("completion_status") val completionStatus: String
)

data class ApplianceProfile(
    @SerializedName("brand") val brand: String?,
    @SerializedName("model") val model: String?,
    @SerializedName("category") val category: String?,
    @SerializedName("serial_number") val serialNumber: String?,
    @SerializedName("purchase_date") val purchaseDate: String?,
    @SerializedName("warranty_info") val warrantyInfo: String?,
    @SerializedName("maintenance_schedule") val maintenanceSchedule: List<String>?,
    @SerializedName("features") val features: List<String>?
)

data class ConversationStats(
    @SerializedName("total_messages") val totalMessages: Int,
    @SerializedName("images_added") val imagesAdded: Int,
    @SerializedName("documents_added") val documentsAdded: Int,
    @SerializedName("duration_minutes") val durationMinutes: Int
)

// Local UI Models
data class ConversationMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val conversationId: String,
    val content: String,
    val sender: MessageSender,
    val timestamp: Long = System.currentTimeMillis(),
    val messageType: MessageType = MessageType.TEXT,
    val suggestedQuestions: List<SuggestedQuestion>? = null,
    val extractedContent: ExtractedContent? = null,
    val isDelivered: Boolean = true,
    val isProcessing: Boolean = false,
    val imagePath: String? = null,
    val imageUri: String? = null
)

enum class MessageSender {
    USER, ASSISTANT
}

enum class MessageType {
    TEXT, IMAGE, DOCUMENT
}