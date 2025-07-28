package ai.kany.labs.usagetracker

import android.app.Application
import android.util.Log
import com.yourcompany.smssdk.api.*

class UsageTrackerApplication : Application(), SMSSDKCallback {
    
    companion object {
        private const val TAG = "UsageTrackerApp"
        var instance: UsageTrackerApplication? = null
            private set
    }
    
    override fun onCreate() {
        super.onCreate()
        instance = this
        
        // Initialize SMS SDK
        initializeSMSSDK()
    }
    
    private fun initializeSMSSDK() {
        try {
            Log.d(TAG, "Starting SMS SDK initialization...")
            Log.d(TAG, "API Key: ${SMSConfig.API_KEY}")
            Log.d(TAG, "Base URL: ${SMSConfig.BASE_URL}")
            
            // Check if SMS SDK classes are available
            try {
                val smssdkClass = Class.forName("com.yourcompany.smssdk.api.SMSSDK")
                Log.d(TAG, "SMS SDK class found: ${smssdkClass.name}")
            } catch (e: ClassNotFoundException) {
                Log.e(TAG, "SMS SDK class not found! Check if AAR is properly included", e)
                return
            }
            
            // Check if we can create config objects
            Log.d(TAG, "Creating filter config...")
            val filterConfig = createFilterConfig()
            Log.d(TAG, "Filter config created successfully")
            
            Log.d(TAG, "Creating sync strategy...")
            val syncStrategy = createSyncStrategy()
            Log.d(TAG, "Sync strategy created successfully")
            
            Log.d(TAG, "Creating network config...")
            val networkConfig = createNetworkConfig()
            Log.d(TAG, "Network config created successfully")
            
            Log.d(TAG, "Getting default configs...")
            val historicalConfig = HistoricalConfig.getDefault()
            val privacySettings = PrivacySettings.getDefault()
            Log.d(TAG, "Default configs obtained successfully")
            
            Log.d(TAG, "Creating SMS SDK config...")
            val config = SMSSDKConfig(
                filterConfig = filterConfig,
                syncStrategy = syncStrategy,
                historicalConfig = historicalConfig,
                privacySettings = privacySettings,
                networkConfig = networkConfig
            )
            Log.d(TAG, "SMS SDK config created successfully")
            
            Log.d(TAG, "Calling SMSSDK.initialize()...")
            SMSSDK.initialize(this, SMSConfig.API_KEY, config, this)
            Log.d(TAG, "SMS SDK initialize() call completed")
            
            // Check if initialization was successful
            val instance = SMSSDK.getInstance()
            if (instance != null) {
                Log.d(TAG, "SMS SDK instance created successfully: ${instance.javaClass.name}")
            } else {
                Log.e(TAG, "SMS SDK instance is null after initialization!")
            }
            
        } catch (e: NoClassDefFoundError) {
            Log.e(TAG, "SMS SDK classes not found at runtime", e)
        } catch (e: UnsatisfiedLinkError) {
            Log.e(TAG, "SMS SDK native libraries not found", e)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize SMS SDK", e)
            e.printStackTrace()
        }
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
        Log.d(TAG, "Creating network config with base URL: ${SMSConfig.BASE_URL}")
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
        Log.d(TAG, "SMS SDK initialization complete in Application")
    }
    
    override fun onConfigurationUpdated(config: SMSSDKConfig) {
        Log.d(TAG, "SMS SDK configuration updated in Application")
    }
    
    override fun onCollectionStatsUpdated(stats: CollectionStats) {
        Log.d(TAG, "Collection stats updated in Application: ${stats.totalMessagesCollected} total")
    }
    
    override fun onSyncCompleted(result: SyncResult) {
        if (result.isSuccess) {
            Log.d(TAG, "Sync completed in Application: ${result.messagesUploaded} messages uploaded")
        } else {
            Log.e(TAG, "Sync failed in Application: ${result.error}")
        }
    }
    
    override fun onHistoricalProcessingProgress(progress: HistoricalProcessingProgress) {
        Log.d(TAG, "Historical processing in Application: ${progress.processedMessages}/${progress.totalMessages}")
    }
    
    override fun onPermissionRequired(permissions: List<String>) {
        Log.w(TAG, "Permissions required in Application: ${permissions.joinToString(", ")}")
    }
    
    override fun onCollectionPaused() {
        Log.d(TAG, "SMS collection paused in Application")
    }
    
    override fun onCollectionResumed() {
        Log.d(TAG, "SMS collection resumed in Application")
    }
    
    override fun onError(error: SMSSDKError, message: String?) {
        Log.e(TAG, "SMS SDK Error in Application: $error - $message")
    }
    
    override fun onDestroyed() {
        Log.d(TAG, "SMS SDK destroyed in Application")
    }
}
