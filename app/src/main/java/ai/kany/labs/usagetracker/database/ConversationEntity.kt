package ai.kany.labs.usagetracker.database

import androidx.room.*
import java.util.*

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey
    val id: String,
    val objectName: String?,
    val status: String, // active, completed, expired
    val dataCompleteness: Float = 0f,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
) {
    fun getFormattedCreatedAt(): String {
        return java.text.SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
            .format(Date(createdAt))
    }

    fun getFormattedUpdatedAt(): String {
        return java.text.SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
            .format(Date(updatedAt))
    }
}

@Entity(
    tableName = "conversation_messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["conversationId"])]
)
data class ConversationMessageEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val conversationId: String,
    val content: String,
    val sender: String, // USER, ASSISTANT
    val messageType: String = "TEXT", // TEXT, IMAGE, DOCUMENT
    val timestamp: Long = System.currentTimeMillis(),
    val suggestedQuestionsJson: String? = null, // JSON serialized
    val extractedContentJson: String? = null, // JSON serialized
    val isDelivered: Boolean = true,
    val isProcessing: Boolean = false,
    val imagePath: String? = null,
    val imageUri: String? = null
)

data class ConversationWithMessages(
    @Embedded val conversation: ConversationEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "conversationId"
    )
    val messages: List<ConversationMessageEntity>
)