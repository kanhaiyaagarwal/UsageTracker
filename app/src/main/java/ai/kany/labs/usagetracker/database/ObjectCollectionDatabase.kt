package ai.kany.labs.usagetracker.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CollectedObject::class,
        ConversationEntity::class,
        ConversationMessageEntity::class
    ],
    version = 5, // Added conversationId field to CollectedObject
    exportSchema = false
)
abstract class ObjectCollectionDatabase : RoomDatabase() {

    abstract fun collectedObjectDao(): CollectedObjectDao
    abstract fun conversationDao(): ConversationDao
    
    companion object {
        @Volatile
        private var INSTANCE: ObjectCollectionDatabase? = null
        
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Add new columns with default values
                database.execSQL("ALTER TABLE collected_objects ADD COLUMN objectType TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE collected_objects ADD COLUMN objectUse TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE collected_objects ADD COLUMN details TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE collected_objects ADD COLUMN purchaseDate INTEGER")
                database.execSQL("ALTER TABLE collected_objects ADD COLUMN warrantyDate INTEGER")
                database.execSQL("ALTER TABLE collected_objects ADD COLUMN reminderText TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE collected_objects ADD COLUMN reminderDate INTEGER")
                database.execSQL("ALTER TABLE collected_objects ADD COLUMN isReminderActive INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Create conversations table
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS conversations (
                        id TEXT PRIMARY KEY NOT NULL,
                        objectName TEXT,
                        status TEXT NOT NULL,
                        dataCompleteness REAL NOT NULL DEFAULT 0.0,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        completedAt INTEGER
                    )
                """)

                // Create conversation_messages table
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS conversation_messages (
                        id TEXT PRIMARY KEY NOT NULL,
                        conversationId TEXT NOT NULL,
                        content TEXT NOT NULL,
                        sender TEXT NOT NULL,
                        messageType TEXT NOT NULL DEFAULT 'TEXT',
                        timestamp INTEGER NOT NULL,
                        suggestedQuestionsJson TEXT,
                        extractedContentJson TEXT,
                        isDelivered INTEGER NOT NULL DEFAULT 1,
                        isProcessing INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(conversationId) REFERENCES conversations(id) ON DELETE CASCADE
                    )
                """)

                // Create indices for performance
                database.execSQL("CREATE INDEX IF NOT EXISTS index_conversation_messages_conversationId ON conversation_messages(conversationId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_conversations_status ON conversations(status)")
            }
        }
        
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                // Add conversationId column to collected_objects table
                database.execSQL("ALTER TABLE collected_objects ADD COLUMN conversationId TEXT")
            }
        }

        fun getDatabase(context: Context): ObjectCollectionDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ObjectCollectionDatabase::class.java,
                    "object_collection_database"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_4_5)
                .fallbackToDestructiveMigration() // For development - allows clearing DB on schema conflicts
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}