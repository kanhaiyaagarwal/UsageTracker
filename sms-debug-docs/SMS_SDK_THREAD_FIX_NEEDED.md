# SMS SDK Thread Issue Fix Required

## New Issue After Database Schema Fix

### Problem:
```
java.lang.IllegalStateException: Cannot access database on the main thread since it may potentially lock the UI for a long period of time.
at androidx.room.RoomDatabase.assertNotMainThread(RoomDatabase.kt:435)
at com.yourcompany.smssdk.data.local.SyncStatusDao_Impl.updateSyncInProgress
```

### Root Cause:
The SMS SDK is calling Room database operations on the main/UI thread, which Room prevents by default to avoid blocking the UI.

### Fix Required in SMS SDK:

#### Option 1: Use Coroutines (Recommended)
```kotlin
// In SMS SDK's SyncStatusDao or repository class:
class SyncStatusRepository {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    
    fun updateSyncInProgress(messageId: Long, inProgress: Boolean) {
        scope.launch {
            syncStatusDao.updateSyncInProgress(messageId, inProgress)
        }
    }
    
    suspend fun updateSyncInProgressSuspend(messageId: Long, inProgress: Boolean) {
        withContext(Dispatchers.IO) {
            syncStatusDao.updateSyncInProgress(messageId, inProgress)
        }
    }
}
```

#### Option 2: Use Background Thread
```kotlin
// In SMS SDK's database operations:
fun updateSyncInProgress(messageId: Long, inProgress: Boolean) {
    Thread {
        syncStatusDao.updateSyncInProgress(messageId, inProgress)
    }.start()
}

// Or using ExecutorService:
private val executor = Executors.newSingleThreadExecutor()

fun updateSyncInProgress(messageId: Long, inProgress: Boolean) {
    executor.execute {
        syncStatusDao.updateSyncInProgress(messageId, inProgress)
    }
}
```

#### Option 3: Allow Main Thread Access (Not Recommended)
```kotlin
// In SMS SDK's Room database builder (only if absolutely necessary):
Room.databaseBuilder(context, SMSDatabase::class.java, "sms_database")
    .allowMainThreadQueries()  // Not recommended for production
    .build()
```

### Recommended Solution:

**Use Option 1 (Coroutines)** as it's the modern Android approach:

1. **Make DAO methods suspend functions:**
```kotlin
@Dao
interface SyncStatusDao {
    @Query("UPDATE sync_status SET syncInProgress = :inProgress WHERE messageId = :messageId")
    suspend fun updateSyncInProgress(messageId: Long, inProgress: Boolean)
    
    @Query("SELECT * FROM sync_status WHERE syncInProgress = 1")
    suspend fun getPendingMessages(): List<SyncStatus>
}
```

2. **Use coroutines in repository/service classes:**
```kotlin
class SMSCollectionService {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    
    fun startCollection() {
        scope.launch {
            // Database operations here
            syncStatusDao.updateSyncInProgress(messageId, true)
        }
    }
}
```

3. **For immediate operations, use runBlocking sparingly:**
```kotlin
// Only when you need synchronous behavior
fun updateSyncStatusSync(messageId: Long, inProgress: Boolean) {
    runBlocking {
        syncStatusDao.updateSyncInProgress(messageId, inProgress)
    }
}
```

### Files to Modify in SMS SDK:

1. **SyncStatusDao.kt** - Make methods suspend functions
2. **SMSRepository.kt** - Add coroutine scope and use suspend functions
3. **SyncManager.kt** - Use coroutines for database operations
4. **SMSCollectionService.kt** - Launch coroutines for async operations

### Testing:
After implementing this fix, the "Cannot access database on the main thread" error should disappear, and database operations will run smoothly in the background.

### Priority: HIGH
This is blocking SMS collection functionality and should be fixed immediately in the SMS SDK.
