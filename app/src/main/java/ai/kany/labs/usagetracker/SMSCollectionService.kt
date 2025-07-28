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
            
            // Get or initialize the SDK instance
            smsSDK = SMSSDK.getInstance() ?: run {
                // SDK should already be initialized in Application class
                Log.w(TAG, "SDK not initialized, attempting to initialize...")
                val config = SMSSDKConfig(
                    filterConfig = createFilterConfig(),
                    syncStrategy = createSyncStrategy(),
                    historicalConfig = HistoricalConfig.getDefault(),
                    privacySettings = PrivacySettings.getDefault(),
                    networkConfig = createNetworkConfig()
                )
                SMSSDK.initialize(context, SMSConfig.API_KEY, config, this)
            }
            
            // Resume collection if it was paused
            smsSDK?.resumeCollection()
            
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
            onStatusUpdate?.invoke("Starting manual sync...")
            smsSDK?.startManualSync()
        } catch (e: Exception) {
            val errorMsg = "Manual sync error: ${e.message}"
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
        // Combine all allowed senders from config
        val allAllowedSenders = SMSConfig.Filters.ALLOWED_BANKS +
                SMSConfig.Filters.ALLOWED_PAYMENT_APPS +
                SMSConfig.Filters.ALLOWED_CREDIT_CARDS +
                SMSConfig.Filters.ALLOWED_INVESTMENT_APPS +
                SMSConfig.Filters.ALLOWED_UTILITIES +
                SMSConfig.Filters.ALLOWED_ECOMMERCE
        
        return FilterConfig(
            whitelistMode = true,
            senderFilters = SenderFilters(
                allowedSenders = allAllowedSenders,
                blockedSenders = SMSConfig.Filters.BLOCKED_SENDERS,
                includeFinancialSenders = true,
                senderPatterns = SMSConfig.Filters.SENDER_PATTERNS
            ),
            contentFilters = ContentFilters(
                includeKeywords = SMSConfig.Filters.FINANCIAL_KEYWORDS,
                excludeKeywords = SMSConfig.Filters.EXCLUDED_KEYWORDS,
                minimumLength = SMSConfig.Filters.MIN_MESSAGE_LENGTH,
                includeAmountPattern = true,
                excludePromotional = true
            )
        )
    }
    
    private fun createSyncStrategy(): SyncStrategy {
        return SyncStrategy(
            mode = SyncMode.ADAPTIVE,
            batchSize = SMSConfig.Collection.BATCH_SIZE,
            uploadIntervalHours = SMSConfig.Collection.UPLOAD_INTERVAL_HOURS,
            realtimeThreshold = SMSConfig.Collection.REALTIME_THRESHOLD,
            maxRetryAttempts = SMSConfig.Collection.MAX_RETRY_ATTEMPTS
        )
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
