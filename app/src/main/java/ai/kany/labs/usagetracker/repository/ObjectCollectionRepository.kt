package ai.kany.labs.usagetracker.repository

import android.content.Context
import ai.kany.labs.usagetracker.database.CollectedObject
import ai.kany.labs.usagetracker.database.CollectedObjectDao
import ai.kany.labs.usagetracker.database.ObjectCollectionDatabase
import ai.kany.labs.usagetracker.DetectedObject
import ai.kany.labs.usagetracker.BoundingBox
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow

class ObjectCollectionRepository(context: Context) {
    
    private val dao: CollectedObjectDao = ObjectCollectionDatabase.getDatabase(context).collectedObjectDao()
    private val gson = Gson()
    
    fun getAllObjects(): Flow<List<CollectedObject>> = dao.getAllObjects()
    
    suspend fun getObjectById(id: String): CollectedObject? = dao.getObjectById(id)
    
    suspend fun searchObjects(query: String): List<CollectedObject> = dao.searchObjects(query)
    
    suspend fun getObjectsByCategory(category: String): List<CollectedObject> = 
        dao.getObjectsByCategory(category)
    
    suspend fun getAllCategories(): List<String> = dao.getAllCategories()
    
    suspend fun getObjectCount(): Int = dao.getObjectCount()
    
    suspend fun addDetectedObjectToCollection(detectedObject: DetectedObject, imagePath: String? = null): Result<CollectedObject> {
        return try {
            // Check for duplicate within last 5 seconds
            val fiveSecondsAgo = System.currentTimeMillis() - 5000
            val recentObjects = dao.getObjectsInTimeRange(fiveSecondsAgo, System.currentTimeMillis())
            
            val isDuplicate = recentObjects.any { 
                it.objectName.equals(detectedObject.name, ignoreCase = true) 
            }
            
            if (isDuplicate) {
                return Result.failure(Exception("Duplicate object detected within 5 seconds"))
            }
            
            val collectedObject = CollectedObject(
                id = detectedObject.id,
                objectName = detectedObject.name,
                confidence = detectedObject.confidence,
                imagePath = imagePath, // Add the captured image path
                boundingBoxJson = gson.toJson(detectedObject.boundingBox),
                category = detectedObject.category?.displayName ?: "Other"
            )
            
            dao.insertObject(collectedObject)
            Result.success(collectedObject)
            
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun deleteObject(collectedObject: CollectedObject) = dao.deleteObject(collectedObject)
    
    suspend fun deleteObjectById(id: String) = dao.deleteObjectById(id)
    
    suspend fun clearAllObjects() = dao.clearAllObjects()
    
    suspend fun updateObject(collectedObject: CollectedObject) = dao.updateObject(collectedObject)
    
    suspend fun getObjectsInTimeRange(startTime: Long, endTime: Long): List<CollectedObject> = 
        dao.getObjectsInTimeRange(startTime, endTime)
    
    // Helper method to convert CollectedObject back to BoundingBox
    fun getBoundingBoxFromJson(json: String): BoundingBox? {
        return try {
            gson.fromJson(json, BoundingBox::class.java)
        } catch (e: Exception) {
            null
        }
    }
    
    // Export collection to JSON
    suspend fun exportCollectionToJson(): String {
        val allObjects = dao.getAllObjects()
        return gson.toJson(allObjects)
    }
    
    // Import collection from JSON
    suspend fun importCollectionFromJson(json: String): Result<Int> {
        return try {
            val objects = gson.fromJson(json, Array<CollectedObject>::class.java).toList()
            dao.insertObjects(objects)
            Result.success(objects.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}