package ai.kany.labs.usagetracker

import android.content.Context
import android.util.Log
import com.yourcompany.smssdk.api.*

class SMSCollectionService(private val context: Context) : SMSSDKCallback {
    
    companion object {
        private const val TAG = "SMSCollectionService"
    }
    
    private var smsSDK: SMSSDK? = null
    private var onStatusUpdate: ((String) -> Unit)? = null
    private var onError: ((String) -> Unit)? = null
    
    fun setStatusCallback(onStatus: (String) -> Unit) {
        this.onStatusUpdate = onStatus
    }
    
    fun setErrorCallback(onError: (String) -> Unit) {
        this.onError = onError
    }
    
    fun startCollection() {
        try {
            Log.d(TAG, "Starting SMS collection...")
            onStatusUpdate?.invoke("Initializing SMS collection...")
            
            // Check network connectivity first
            if (!isNetworkAvailable()) {
                val errorMsg = "No network connection available"
                Log.e(TAG, errorMsg)
                onError?.invoke(errorMsg)
                return
            }
            
            // Test server connectivity
            testServerConnectivity()
            
            // Get the SDK instance that should be initialized in Application class
            smsSDK = SMSSDK.getInstance()
            
            if (smsSDK == null) {
                Log.e(TAG, "SMS SDK not initialized. Check Application class initialization.")
                onError?.invoke("SMS SDK not initialized. Please restart the app.")
                return
            }
            
            Log.d(TAG, "SMS SDK instance obtained, starting collection...")
            Log.d(TAG, "SDK Configuration - Base URL: ${SMSConfig.BASE_URL}")
            Log.d(TAG, "SDK Configuration - API Key: ${SMSConfig.API_KEY}")
            onStatusUpdate?.invoke("Starting SMS collection...")
            
            // Start collection
            smsSDK?.resumeCollection()
            Log.d(TAG, "SMS collection resume called")
            
            // Try to trigger authentication manually if needed
            try {
                Log.d(TAG, "Attempting to trigger authentication...")
                smsSDK?.startManualSync()
            } catch (e: Exception) {
                Log.w(TAG, "Manual sync trigger failed: ${e.message}")
            }
            
        } catch (e: Exception) {
            val errorMsg = "Failed to start SMS collection: ${e.message}"
            Log.e(TAG, errorMsg, e)
            onError?.invoke(errorMsg)
        }
    }
    
    fun stopCollection() {
        try {
            smsSDK?.pauseCollection()
            onStatusUpdate?.invoke("SMS collection stopped")
            Log.d(TAG, "SMS collection stopped")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to stop SMS collection", e)
            onError?.invoke("Failed to stop SMS collection: ${e.message}")
        }
    }
    
    fun performManualSync() {
        try {
            Log.d(TAG, "Manual sync requested")
            onStatusUpdate?.invoke("Starting manual sync...")
            
            if (smsSDK == null) {
                Log.e(TAG, "SMS SDK not available for manual sync")
                onError?.invoke("SMS SDK not initialized")
                return
            }
            
            Log.d(TAG, "Calling SMS SDK startManualSync()")
            smsSDK?.startManualSync()
            Log.d(TAG, "Manual sync call completed")
            
        } catch (e: Exception) {
            val errorMsg = "Manual sync error: ${e.message}"
            Log.e(TAG, errorMsg, e)
            onError?.invoke(errorMsg)
        }
    }
    
    fun forceAuthentication() {
        try {
            Log.d(TAG, "Force authentication requested")
            onStatusUpdate?.invoke("Forcing authentication...")
            
            if (smsSDK == null) {
                Log.e(TAG, "SMS SDK not available for authentication")
                onError?.invoke("SMS SDK not initialized")
                return
            }
            
            // Try different methods to trigger authentication
            try {
                Log.d(TAG, "Attempting to force authentication via SDK methods")
                // If the SDK has an authenticate method, call it
                // smsSDK?.authenticate() // Uncomment if this method exists
                
                // Try to get collection stats which might trigger auth
                val stats = smsSDK?.getCollectionStats()
                Log.d(TAG, "Collection stats: $stats")
                
            } catch (e: Exception) {
                Log.w(TAG, "Force authentication failed: ${e.message}")
            }
            
        } catch (e: Exception) {
            val errorMsg = "Force authentication error: ${e.message}"
            Log.e(TAG, errorMsg, e)
            onError?.invoke(errorMsg)
        }
    }
    
    fun resetDatabase() {
        try {
            Log.d(TAG, "Resetting SMS SDK database...")
            onStatusUpdate?.invoke("Resetting database...")
            
            // Clear SMS SDK database files
            val dbFiles = listOf(
                "sms_sdk.db",
                "sms_sdk.db-shm",
                "sms_sdk.db-wal",
                "sms_collection.db",
                "sms_collection.db-shm", 
                "sms_collection.db-wal"
            )
            
            dbFiles.forEach { filename ->
                try {
                    val file = context.getDatabasePath(filename)
                    if (file.exists()) {
                        val deleted = file.delete()
                        Log.d(TAG, "Database file $filename deleted: $deleted")
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to delete database file $filename: ${e.message}")
                }
            }
            
            onStatusUpdate?.invoke("Database reset complete. Please restart the app.")
            
        } catch (e: Exception) {
            val errorMsg = "Database reset error: ${e.message}"
            Log.e(TAG, errorMsg, e)
            onError?.invoke(errorMsg)
        }
    }
    
    fun getCollectionStats(): CollectionStats? {
        return try {
            smsSDK?.getCollectionStats()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get collection stats", e)
            null
        }
    }
    
    fun isCollectionActive(): Boolean {
        return smsSDK != null
    }
    
    private fun createFilterConfig(): FilterConfig {
        // v2.x: Use custom DLT-based filtering with empty excludeKeywords
        return FilterConfig(
            whitelistMode = false,
            dltConfig = DLTConfig(
                enableDLTFiltering = true,
                blockedMessageTypes = setOf(
                    if (SMSConfig.DLTFiltering.BLOCK_PROMOTIONAL) DLTMessageType.PROMOTIONAL else null
                ).filterNotNull().toSet(),
                treatUnknownAsAllowed = SMSConfig.DLTFiltering.TREAT_UNKNOWN_AS_ALLOWED
            ),
            contentFilters = ContentFilters(
                excludeKeywords = emptyList(),  // 🚀 No keyword-based blacklisting
                minimumLength = 10,             // Keep minimum length check
                excludePromotional = false      // Disable promotional content filtering
            )
        )
    }
    
    private fun createSyncStrategy(): SyncStrategy {
        val syncStrategy = SyncStrategy(
            batchSize = SMSConfig.Collection.BATCH_SIZE,
            maxMessagesPerUpload = SMSConfig.Collection.MAX_MESSAGES_PER_UPLOAD,
            uploadTimeoutMinutes = SMSConfig.Collection.UPLOAD_TIMEOUT_MINUTES
        )
        
        // Log the configuration being used in SMSCollectionService
        Log.d("SMSCollectionService", "=== SMSCollectionService SYNC STRATEGY ===")
        Log.d("SMSCollectionService", "Batch size: ${syncStrategy.batchSize}")
        Log.d("SMSCollectionService", "Max messages per upload: ${syncStrategy.maxMessagesPerUpload}")
        Log.d("SMSCollectionService", "Upload timeout: ${syncStrategy.uploadTimeoutMinutes} minutes")
        Log.d("SMSCollectionService", "=== END SMSCollectionService CONFIG ===")
        
        return syncStrategy
    }
    
    private fun createNetworkConfig(): NetworkConfig {
        return NetworkConfig(
            baseUrl = SMSConfig.BASE_URL,
            enableLogging = SMSConfig.Debug.ENABLE_DETAILED_LOGGING,
            connectTimeoutSeconds = SMSConfig.Network.CONNECT_TIMEOUT_SECONDS,
            readTimeoutSeconds = SMSConfig.Network.READ_TIMEOUT_SECONDS,
            writeTimeoutSeconds = SMSConfig.Network.WRITE_TIMEOUT_SECONDS
        )
    }
    
    private fun isNetworkAvailable(): Boolean {
        return try {
            val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                val network = connectivityManager.activeNetwork
                val networkCapabilities = connectivityManager.getNetworkCapabilities(network)
                networkCapabilities != null && 
                (networkCapabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ||
                 networkCapabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR))
            } else {
                @Suppress("DEPRECATION")
                val activeNetwork = connectivityManager.activeNetworkInfo
                @Suppress("DEPRECATION")
                activeNetwork?.isConnectedOrConnecting == true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking network connectivity", e)
            false
        }
    }
    
    private fun testServerConnectivity() {
        try {
            Log.d(TAG, "Testing server connectivity to: ${SMSConfig.BASE_URL}")
            onStatusUpdate?.invoke("Testing server connection...")
            // This is just for logging - the actual network test will be done by the SDK
        } catch (e: Exception) {
            Log.e(TAG, "Error testing server connectivity", e)
        }
    }
    
    // SMSSDKCallback implementations
    override fun onInitializationComplete() {
        Log.d(TAG, "SMS SDK initialization complete")
        onStatusUpdate?.invoke("SMS collection initialized successfully")
    }
    
    override fun onConfigurationUpdated(config: SMSSDKConfig) {
        Log.d(TAG, "SMS SDK configuration updated")
        onStatusUpdate?.invoke("Configuration updated")
    }
    
    override fun onCollectionStatsUpdated(stats: CollectionStats) {
        Log.d(TAG, "Collection stats updated: ${stats.totalMessagesCollected} total, ${stats.messagesPending} pending")
        onStatusUpdate?.invoke("Stats: ${stats.totalMessagesCollected} collected, ${stats.messagesPending} pending")
    }
    
    override fun onSyncCompleted(result: SyncResult) {
        if (result.isSuccess) {
            val message = "Sync completed: ${result.messagesUploaded} messages uploaded"
            Log.d(TAG, message)
            onStatusUpdate?.invoke(message)
        } else {
            val errorMsg = "Sync failed: ${result.error}"
            Log.e(TAG, errorMsg)
            onError?.invoke(errorMsg)
        }
    }
    
    override fun onHistoricalProcessingProgress(progress: HistoricalProcessingProgress) {
        val message = "Historical processing: ${progress.processedMessages}/${progress.totalMessages}"
        Log.d(TAG, message)
        onStatusUpdate?.invoke(message)
    }
    
    override fun onPermissionRequired(permissions: List<String>) {
        val message = "Permissions required: ${permissions.joinToString(", ")}"
        Log.w(TAG, message)
        onError?.invoke(message)
    }
    
    override fun onCollectionPaused() {
        Log.d(TAG, "SMS collection paused")
        onStatusUpdate?.invoke("SMS collection paused")
    }
    
    override fun onCollectionResumed() {
        Log.d(TAG, "SMS collection resumed")
        onStatusUpdate?.invoke("SMS collection active")
    }
    
    override fun onError(error: SMSSDKError, message: String?) {
        val errorMsg = "SMS SDK Error: $error - $message"
        Log.e(TAG, errorMsg)
        onError?.invoke(errorMsg)
    }
    
    override fun onDestroyed() {
        Log.d(TAG, "SMS SDK destroyed")
        onStatusUpdate?.invoke("SMS collection stopped")
    }
}
