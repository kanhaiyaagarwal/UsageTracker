# SMS SDK Fixes Required

## Critical Database Issue (HIGH PRIORITY)

### Problem:
```
SQLiteConstraintException: NOT NULL constraint failed: sync_status.syncInProgress
```

### Root Cause:
The SMS SDK's database schema has a NOT NULL constraint on `syncInProgress` column, but the SDK code is inserting NULL values.

### Fix Options:

#### Option 1: Make Column Nullable (Recommended)
```sql
-- In database schema creation/migration:
CREATE TABLE sync_status (
    id INTEGER PRIMARY KEY,
    syncInProgress BOOLEAN DEFAULT FALSE,  -- Add DEFAULT value
    -- other columns...
);
```

#### Option 2: Fix Insertion Code
```kotlin
// In SMS SDK database insertion methods:
// Ensure syncInProgress is always set to a boolean value
fun updateSyncStatus(messageId: Long, inProgress: Boolean = false) {
    val values = ContentValues().apply {
        put("syncInProgress", inProgress)  // Always provide boolean value
        // other values...
    }
    database.insert("sync_status", null, values)
}
```

## Authentication Endpoint Issue (MEDIUM PRIORITY)

### Problem:
SDK hardcodes `/auth/authenticate` endpoint, but REST standard is `/auth`

### Fix:
```kotlin
// In SMS SDK network configuration:
class NetworkConfig {
    companion object {
        private const val AUTH_ENDPOINT = "/auth"  // Change from "/auth/authenticate"
    }
}
```

## Configuration Error Handling (MEDIUM PRIORITY)

### Problem:
SDK throws NullPointerException when server config is incomplete

### Fix:
```kotlin
// In SMS SDK configuration parsing:
data class SMSSDKConfig(
    val filterConfig: FilterConfig? = null,
    val syncStrategy: SyncStrategy? = null,
    val historicalConfig: HistoricalConfig? = null,
    val privacySettings: PrivacySettings? = null,
    val networkConfig: NetworkConfig? = null
) {
    companion object {
        fun fromServerResponse(response: Map<String, Any>): SMSSDKConfig {
            return SMSSDKConfig(
                filterConfig = response["filterConfig"]?.let { 
                    FilterConfig.fromMap(it as Map<String, Any>) 
                } ?: FilterConfig.getDefault(),
                syncStrategy = response["syncStrategy"]?.let {
                    SyncStrategy.fromMap(it as Map<String, Any>)
                } ?: SyncStrategy.getDefault(),
                // ... other fields with null safety
            )
        }
    }
}
```

## Database Migration (if needed)

If the database already exists with the wrong schema:

```kotlin
// In SMS SDK database helper:
override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
    if (oldVersion < 2) {  // Assuming version 2 fixes the schema
        // Add default value to existing column
        db.execSQL("UPDATE sync_status SET syncInProgress = 0 WHERE syncInProgress IS NULL")
        // Or recreate table with proper schema
    }
}
```

## Testing the Fixes:

After implementing these fixes in the SMS SDK:

1. **Database Issue**: The SQLite constraint errors should disappear
2. **Authentication**: SDK should work with standard `/api/v1/auth` endpoint
3. **Configuration**: SDK should handle missing/incomplete server config gracefully

## Priority:
1. **HIGH**: Database schema fix (blocks all functionality)
2. **MEDIUM**: Authentication endpoint standardization
3. **MEDIUM**: Configuration error handling

The database issue is the most critical as it's preventing the SMS collection from working properly.
