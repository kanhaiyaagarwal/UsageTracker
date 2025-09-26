package ai.kany.labs.usagetracker.config

import ai.kany.labs.usagetracker.BuildConfig

object ApiConfig {
    // Using network IP address to connect from mobile device
    const val BASE_URL = "http://192.168.0.116:8000/"

    // API endpoints as defined in the integration guide
    const val ANALYZE_IMAGE_UPLOAD = "ai/v1/vision/analyze-image-upload"
    const val SEND_MESSAGE = "ai/v1/conversation/send-message"
    const val ADD_IMAGE_TO_CONVERSATION = "ai/v1/vision/conversation/{id}/add-image"
    const val ADD_DOCUMENT_TO_CONVERSATION = "ai/v1/vision/conversation/{id}/add-document"
    const val END_CONVERSATION = "ai/v1/conversation/{id}/end"
    const val ACTIVE_SESSIONS = "ai/v1/conversation/active-sessions"
    const val HEALTH_CHECK = "ai/v1/vision/health"

    // API settings
    const val TIMEOUT_SECONDS = 60L // Increased from 30s to 60s for better stability
    const val MAX_FILE_SIZE_BYTES = 50 * 1024 * 1024L // 50MB as per API docs

    // Supported file types
    val SUPPORTED_IMAGE_TYPES = setOf("jpg", "jpeg", "png", "gif", "webp")
    val SUPPORTED_DOCUMENT_TYPES = setOf("pdf", "txt", "doc", "docx")

    // Authentication (implement as needed)
    var authToken: String? = null

    // Conversation trigger configuration - loaded from environment variable
    var enableConversationOnTap: Boolean = BuildConfig.ENABLE_CONVERSATION_ON_TAP

    fun isConfigured(): Boolean {
        return BASE_URL != "https://your-vision-api-endpoint.com/"
    }

    fun setApiKey(apiKey: String) {
        authToken = "Bearer $apiKey"
    }

    fun setConversationTrigger(enabled: Boolean) {
        enableConversationOnTap = enabled
    }
}