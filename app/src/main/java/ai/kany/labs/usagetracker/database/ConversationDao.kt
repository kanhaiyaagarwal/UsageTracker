package ai.kany.labs.usagetracker.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {

    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    fun getAllConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE status = 'active' ORDER BY updatedAt DESC")
    fun getActiveConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id")
    suspend fun getConversationById(id: String): ConversationEntity?

    @Transaction
    @Query("SELECT * FROM conversations WHERE id = :id")
    suspend fun getConversationWithMessages(id: String): ConversationWithMessages?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conversation: ConversationEntity)

    @Update
    suspend fun updateConversation(conversation: ConversationEntity)

    @Delete
    suspend fun deleteConversation(conversation: ConversationEntity)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversationById(id: String)

    @Query("UPDATE conversations SET status = 'completed', completedAt = :completedAt WHERE id = :id")
    suspend fun markConversationCompleted(id: String, completedAt: Long = System.currentTimeMillis())

    // Message operations
    @Query("SELECT * FROM conversation_messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    fun getMessagesForConversation(conversationId: String): Flow<List<ConversationMessageEntity>>

    @Query("SELECT * FROM conversation_messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    suspend fun getMessagesForConversationSync(conversationId: String): List<ConversationMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ConversationMessageEntity)

    @Update
    suspend fun updateMessage(message: ConversationMessageEntity)

    @Delete
    suspend fun deleteMessage(message: ConversationMessageEntity)

    @Query("DELETE FROM conversation_messages WHERE conversationId = :conversationId")
    suspend fun deleteMessagesForConversation(conversationId: String)

    @Query("SELECT COUNT(*) FROM conversation_messages WHERE conversationId = :conversationId")
    suspend fun getMessageCount(conversationId: String): Int

    // Statistics
    @Query("SELECT COUNT(*) FROM conversations")
    suspend fun getTotalConversationCount(): Int

    @Query("SELECT COUNT(*) FROM conversations WHERE status = 'active'")
    suspend fun getActiveConversationCount(): Int

    @Query("SELECT COUNT(*) FROM conversations WHERE status = 'completed'")
    suspend fun getCompletedConversationCount(): Int

    @Query("SELECT AVG(dataCompleteness) FROM conversations WHERE status = 'completed'")
    suspend fun getAverageCompleteness(): Float?
}