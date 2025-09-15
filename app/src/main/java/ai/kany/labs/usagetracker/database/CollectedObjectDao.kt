package ai.kany.labs.usagetracker.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface CollectedObjectDao {
    
    @Query("SELECT * FROM collected_objects ORDER BY collectedAt DESC")
    fun getAllObjects(): Flow<List<CollectedObject>>

    @Query("SELECT * FROM collected_objects ORDER BY collectedAt DESC")
    suspend fun getAllObjectsList(): List<CollectedObject>
    
    @Query("SELECT * FROM collected_objects WHERE id = :id")
    suspend fun getObjectById(id: String): CollectedObject?
    
    @Query("SELECT * FROM collected_objects WHERE objectName LIKE '%' || :query || '%' ORDER BY collectedAt DESC")
    suspend fun searchObjects(query: String): List<CollectedObject>
    
    @Query("SELECT * FROM collected_objects WHERE category = :category ORDER BY collectedAt DESC")
    suspend fun getObjectsByCategory(category: String): List<CollectedObject>
    
    @Query("SELECT DISTINCT category FROM collected_objects ORDER BY category ASC")
    suspend fun getAllCategories(): List<String>
    
    @Query("SELECT COUNT(*) FROM collected_objects")
    suspend fun getObjectCount(): Int
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertObject(obj: CollectedObject)
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertObjects(objects: List<CollectedObject>)
    
    @Update
    suspend fun updateObject(obj: CollectedObject)
    
    @Delete
    suspend fun deleteObject(obj: CollectedObject)
    
    @Query("DELETE FROM collected_objects WHERE id = :id")
    suspend fun deleteObjectById(id: String)
    
    @Query("DELETE FROM collected_objects")
    suspend fun clearAllObjects()
    
    @Query("SELECT * FROM collected_objects WHERE collectedAt BETWEEN :startTime AND :endTime ORDER BY collectedAt DESC")
    suspend fun getObjectsInTimeRange(startTime: Long, endTime: Long): List<CollectedObject>
}