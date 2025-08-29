package ai.kany.labs.usagetracker.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CollectedObject::class],
    version = 2,
    exportSchema = false
)
abstract class ObjectCollectionDatabase : RoomDatabase() {
    
    abstract fun collectedObjectDao(): CollectedObjectDao
    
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
        
        fun getDatabase(context: Context): ObjectCollectionDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ObjectCollectionDatabase::class.java,
                    "object_collection_database"
                ).addMigrations(MIGRATION_1_2).build()
                INSTANCE = instance
                instance
            }
        }
    }
}