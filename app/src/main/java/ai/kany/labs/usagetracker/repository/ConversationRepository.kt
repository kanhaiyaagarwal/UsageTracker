package ai.kany.labs.usagetracker.repository

import android.content.Context
import ai.kany.labs.usagetracker.network.VisionApiClient
import ai.kany.labs.usagetracker.network.models.*
import ai.kany.labs.usagetracker.database.ObjectCollectionDatabase
import ai.kany.labs.usagetracker.database.ConversationEntity
import ai.kany.labs.usagetracker.database.ConversationMessageEntity
import ai.kany.labs.usagetracker.database.ConversationDao
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.io.File

class ConversationRepository(context: Context) {

    private val apiClient = VisionApiClient(context)
    private val context = context
    private val conversationDao: ConversationDao = ObjectCollectionDatabase.getDatabase(context).conversationDao()
    private val gson = Gson()

    // Current conversation state
    private val _currentConversation = MutableStateFlow<String?>(null)
    val currentConversation: StateFlow<String?> = _currentConversation.asStateFlow()

    // Messages for current conversation
    private val _messages = MutableStateFlow<List<ConversationMessage>>(emptyList())
    val messages: StateFlow<List<ConversationMessage>> = _messages.asStateFlow()

    // Data completeness for current conversation
    private val _dataCompleteness = MutableStateFlow(0f)
    val dataCompleteness: StateFlow<Float> = _dataCompleteness.asStateFlow()

    // Suggested questions
    private val _suggestedQuestions = MutableStateFlow<List<SuggestedQuestion>>(emptyList())
    val suggestedQuestions: StateFlow<List<SuggestedQuestion>> = _suggestedQuestions.asStateFlow()

    // Loading state
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // Generate a fixed user ID per app installation
    private fun getUserId(): String {
        val prefs = context.getSharedPreferences("app_user_prefs", Context.MODE_PRIVATE)
        var userId = prefs.getString("fixed_user_id", null)
        if (userId == null) {
            // Generate a unique but fixed user ID for this installation
            userId = "user_${System.currentTimeMillis()}_${(Math.random() * 1000).toInt()}"
            prefs.edit().putString("fixed_user_id", userId).apply()
            android.util.Log.d("ConversationRepository", "Generated fixed user ID for this installation: $userId")
        }
        return userId
    }

    suspend fun startConversationWithImage(
        imageFile: File,
        hintCategory: String? = null
    ): Result<String> {
        return try {
            _isLoading.value = true

            val result = apiClient.analyzeImageUpload(
                imageFile = imageFile,
                userId = getUserId(),
                hintCategory = hintCategory
            )

            result.fold(
                onSuccess = { response ->
                    if (response.success) {
                        _currentConversation.value = response.conversationId

                        // Save conversation to database
                        saveConversationToDatabase(response.conversationId, hintCategory)

                        // Add initial user image message and AI response
                        val messages = mutableListOf<ConversationMessage>()

                        // Add the user's initial image
                        val userMessage = ConversationMessage(
                            conversationId = response.conversationId,
                            content = "📸 Object detected",
                            sender = MessageSender.USER,
                            messageType = MessageType.IMAGE,
                            imagePath = imageFile.absolutePath,
                            imageUri = "file://${imageFile.absolutePath}"
                        )
                        messages.add(userMessage)
                        saveMessageToDatabase(userMessage)

                        // Add initial AI message if present
                        response.conversationStarter?.let { starter ->
                            val aiMessage = ConversationMessage(
                                conversationId = response.conversationId,
                                content = starter,
                                sender = MessageSender.ASSISTANT,
                                suggestedQuestions = response.suggestedQuestions
                            )
                            messages.add(aiMessage)
                            saveMessageToDatabase(aiMessage)
                        }

                        _messages.value = messages

                        _suggestedQuestions.value = response.suggestedQuestions ?: emptyList()
                        _dataCompleteness.value = response.dataCompleteness

                        // Update conversation completeness
                        updateConversationCompleteness(response.conversationId, response.dataCompleteness)

                        Result.success(response.conversationId)
                    } else {
                        Result.failure(Exception("Failed to start conversation"))
                    }
                },
                onFailure = { error ->
                    Result.failure(error)
                }
            )
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun sendMessage(message: String): Result<ConversationMessage> {
        val conversationId = _currentConversation.value
            ?: return Result.failure(Exception("No active conversation"))

        return try {
            _isLoading.value = true

            // Add user message immediately
            val userMessage = ConversationMessage(
                conversationId = conversationId,
                content = message,
                sender = MessageSender.USER
            )
            _messages.value = _messages.value + userMessage

            // Save user message to database
            saveMessageToDatabase(userMessage)

            // Send to API
            val result = apiClient.sendMessage(conversationId, message)

            result.fold(
                onSuccess = { response ->
                    // Add AI response
                    val aiMessage = ConversationMessage(
                        conversationId = conversationId,
                        content = response.aiResponse,
                        sender = MessageSender.ASSISTANT,
                        suggestedQuestions = response.suggestedQuestions
                    )

                    _messages.value = _messages.value + aiMessage
                    _suggestedQuestions.value = response.suggestedQuestions ?: emptyList()
                    _dataCompleteness.value = response.dataCompleteness

                    // Save AI message to database
                    saveMessageToDatabase(aiMessage)

                    Result.success(aiMessage)
                },
                onFailure = { error ->
                    // Mark user message as failed
                    val updatedMessages = _messages.value.map { msg ->
                        if (msg.id == userMessage.id) {
                            msg.copy(isDelivered = false)
                        } else {
                            msg
                        }
                    }
                    _messages.value = updatedMessages
                    Result.failure(error)
                }
            )
        } finally {
            _isLoading.value = false
        }
    }

    // Helper method to convert unsupported image formats to JPEG
    private fun convertImageToSupportedFormat(originalFile: File): File {
        val supportedFormats = listOf("jpg", "jpeg", "png", "webp")
        val extension = originalFile.extension.lowercase()

        // If already supported format, return as-is
        if (extension in supportedFormats) {
            return originalFile
        }

        // Convert unsupported formats (mpo, heic, etc.) to JPEG
        return try {
            val bitmap = android.graphics.BitmapFactory.decodeFile(originalFile.absolutePath)
                ?: throw Exception("Could not decode image file")

            val convertedFile = File(originalFile.parent, "${originalFile.nameWithoutExtension}_converted.jpg")

            convertedFile.outputStream().use { outputStream ->
                bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, outputStream)
            }

            convertedFile
        } catch (e: Exception) {
            // If conversion fails, return original file and let backend handle error
            android.util.Log.w("ConversationRepo", "Failed to convert image format: ${e.message}")
            originalFile
        }
    }

    suspend fun addImageToConversation(
        imageFile: File,
        imageType: String? = null
    ): Result<ConversationMessage> {
        val conversationId = _currentConversation.value
            ?: return Result.failure(Exception("No active conversation"))

        return try {
            _isLoading.value = true

            // Convert image to supported format if needed
            val processedImageFile = convertImageToSupportedFormat(imageFile)

            val result = apiClient.addImageToConversation(conversationId, processedImageFile, imageType)

            result.fold(
                onSuccess = { response ->
                    if (response.success) {
                        // First add the user's image message
                        val userMessage = ConversationMessage(
                            conversationId = conversationId,
                            content = "📸 Image added",
                            sender = MessageSender.USER,
                            messageType = MessageType.IMAGE,
                            imagePath = processedImageFile.absolutePath,
                            imageUri = "file://${processedImageFile.absolutePath}"
                        )

                        val aiMessage = ConversationMessage(
                            conversationId = conversationId,
                            content = response.message,
                            sender = MessageSender.ASSISTANT,
                            messageType = MessageType.TEXT,
                            suggestedQuestions = response.suggestedQuestions
                        )

                        _messages.value = _messages.value + userMessage + aiMessage
                        _suggestedQuestions.value = response.suggestedQuestions ?: emptyList()
                        _dataCompleteness.value = response.dataCompleteness

                        // Save messages to database
                        saveMessageToDatabase(userMessage)
                        saveMessageToDatabase(aiMessage)

                        // Update conversation completeness
                        updateConversationCompleteness(conversationId, response.dataCompleteness)

                        Result.success(aiMessage)
                    } else {
                        Result.failure(Exception("Failed to add image"))
                    }
                },
                onFailure = { error ->
                    Result.failure(error)
                }
            )
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun addDocumentToConversation(
        documentFile: File,
        documentType: String? = null
    ): Result<ConversationMessage> {
        val conversationId = _currentConversation.value
            ?: return Result.failure(Exception("No active conversation"))

        return try {
            _isLoading.value = true

            val result = apiClient.addDocumentToConversation(conversationId, documentFile, documentType)

            result.fold(
                onSuccess = { response ->
                    if (response.success) {
                        val aiMessage = ConversationMessage(
                            conversationId = conversationId,
                            content = response.message,
                            sender = MessageSender.ASSISTANT,
                            messageType = MessageType.DOCUMENT,
                            suggestedQuestions = response.suggestedQuestions,
                            extractedContent = response.extractedContent
                        )

                        _messages.value = _messages.value + aiMessage
                        _suggestedQuestions.value = response.suggestedQuestions ?: emptyList()
                        _dataCompleteness.value = response.dataCompleteness

                        // Save message to database
                        saveMessageToDatabase(aiMessage)

                        // Update conversation completeness
                        updateConversationCompleteness(conversationId, response.dataCompleteness)

                        Result.success(aiMessage)
                    } else {
                        Result.failure(Exception("Failed to add document"))
                    }
                },
                onFailure = { error ->
                    Result.failure(error)
                }
            )
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun endConversation(reason: String = "user_completed"): Result<EndConversationResponse> {
        val conversationId = _currentConversation.value
            ?: return Result.failure(Exception("No active conversation"))

        return try {
            _isLoading.value = true

            val result = apiClient.endConversation(conversationId, reason)

            result.fold(
                onSuccess = { response ->
                    // Clear current conversation state
                    _currentConversation.value = null
                    _messages.value = emptyList()
                    _suggestedQuestions.value = emptyList()
                    _dataCompleteness.value = 0f

                    // Return conversation summary data
                    Result.success(response)
                },
                onFailure = { error ->
                    Result.failure(error)
                }
            )
        } finally {
            _isLoading.value = false
        }
    }

    suspend fun getActiveSessions(): Result<List<ConversationSession>> {
        return try {
            val result = apiClient.getActiveSessions(getUserId())

            result.fold(
                onSuccess = { sessions ->
                    Result.success(sessions)
                },
                onFailure = { error ->
                    Result.failure(error)
                }
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun clearCurrentConversation() {
        _currentConversation.value = null
        _messages.value = emptyList()
        _suggestedQuestions.value = emptyList()
        _dataCompleteness.value = 0f
    }

    suspend fun resumeConversation(conversationId: String) {
        _currentConversation.value = conversationId

        // Load messages from database
        val messages = conversationDao.getMessagesForConversationSync(conversationId)
            .map { entity -> convertEntityToMessage(entity) }

        _messages.value = messages

        // Load conversation details
        val conversation = conversationDao.getConversationById(conversationId)
        conversation?.let {
            _dataCompleteness.value = it.dataCompleteness
        }
    }

    // Database persistence methods
    suspend fun saveConversationToDatabase(conversationId: String, objectName: String?) {
        val entity = ConversationEntity(
            id = conversationId,
            objectName = objectName,
            status = "active",
            dataCompleteness = 0f
        )
        conversationDao.insertConversation(entity)
    }

    suspend fun saveMessageToDatabase(message: ConversationMessage) {
        val entity = convertMessageToEntity(message)
        conversationDao.insertMessage(entity)
    }

    suspend fun updateConversationCompleteness(conversationId: String, completeness: Float) {
        val conversation = conversationDao.getConversationById(conversationId)
        conversation?.let {
            val updated = it.copy(
                dataCompleteness = completeness,
                updatedAt = System.currentTimeMillis()
            )
            conversationDao.updateConversation(updated)
        }
    }

    suspend fun markConversationCompleted(conversationId: String) {
        conversationDao.markConversationCompleted(conversationId)
    }

    // Conversion helper methods
    private fun convertMessageToEntity(message: ConversationMessage): ConversationMessageEntity {
        return ConversationMessageEntity(
            id = message.id,
            conversationId = message.conversationId,
            content = message.content,
            sender = message.sender.name,
            messageType = message.messageType.name,
            timestamp = message.timestamp,
            suggestedQuestionsJson = message.suggestedQuestions?.let { gson.toJson(it) },
            extractedContentJson = message.extractedContent?.let { gson.toJson(it) },
            isDelivered = message.isDelivered,
            isProcessing = message.isProcessing,
            imagePath = message.imagePath,
            imageUri = message.imageUri
        )
    }

    private fun convertEntityToMessage(entity: ConversationMessageEntity): ConversationMessage {
        val suggestedQuestions = entity.suggestedQuestionsJson?.let {
            try {
                gson.fromJson(it, Array<SuggestedQuestion>::class.java).toList()
            } catch (e: Exception) {
                null
            }
        }

        val extractedContent = entity.extractedContentJson?.let {
            try {
                gson.fromJson(it, ExtractedContent::class.java)
            } catch (e: Exception) {
                null
            }
        }

        return ConversationMessage(
            id = entity.id,
            conversationId = entity.conversationId,
            content = entity.content,
            sender = MessageSender.valueOf(entity.sender),
            timestamp = entity.timestamp,
            messageType = MessageType.valueOf(entity.messageType),
            suggestedQuestions = suggestedQuestions,
            extractedContent = extractedContent,
            isDelivered = entity.isDelivered,
            isProcessing = entity.isProcessing,
            imagePath = entity.imagePath,
            imageUri = entity.imageUri
        )
    }
}