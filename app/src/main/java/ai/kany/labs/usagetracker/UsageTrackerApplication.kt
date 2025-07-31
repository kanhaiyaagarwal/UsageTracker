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
    
    // Track total uploaded messages
    private var totalUploadedMessages = 0
    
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
            
            Log.d(TAG, "Creating historical config...")
            val historicalConfig = createHistoricalConfig()
            Log.d(TAG, "Creating monitor config...")
            val monitorConfig = createMonitorConfig()
            Log.d(TAG, "Getting default privacy settings...")
            val privacySettings = PrivacySettings.getDefault()
            Log.d(TAG, "All configs created successfully")
            
            Log.d(TAG, "Creating SMS SDK config...")
            val finalConfig = SMSSDKConfig(
                filterConfig = filterConfig,
                syncStrategy = syncStrategy,
                historicalConfig = historicalConfig,
                monitorConfig = monitorConfig,
                privacySettings = privacySettings,
                networkConfig = networkConfig,
                disableRemoteConfig = true  // Prevent remote config from overriding local settings
            )
            Log.d(TAG, "SMS SDK config created successfully")
            
            // Log the actual configuration being used
            Log.d(TAG, "=== CONFIGURATION VERIFICATION ===")
            Log.d(TAG, "Using sync batch size: ${finalConfig.syncStrategy.batchSize}")
            Log.d(TAG, "Using max messages per upload: ${finalConfig.syncStrategy.maxMessagesPerUpload}")
            Log.d(TAG, "Using upload timeout: ${finalConfig.syncStrategy.uploadTimeoutMinutes} minutes")
            Log.d(TAG, "Using historical batch size: ${finalConfig.historicalConfig.batchSize}")
            Log.d(TAG, "Using monitor new message batch size: ${finalConfig.monitorConfig.newMessageBatchSize}")
            Log.d(TAG, "Using monitor processing interval: ${finalConfig.monitorConfig.processingIntervalMs} ms")
            Log.d(TAG, "DLT filtering enabled: ${finalConfig.filterConfig.dltConfig?.enableDLTFiltering ?: false}")
            Log.d(TAG, "Whitelist mode: ${finalConfig.filterConfig.whitelistMode}")
            Log.d(TAG, "=== END CONFIGURATION ===")
            
            Log.d(TAG, "Calling SMSSDK.initialize()...")
            SMSSDK.initialize(this, SMSConfig.API_KEY, finalConfig, this)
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
        // v2.x: Use simplified DLT-based filtering instead of complex whitelist
        // return FilterConfig.getSimplifiedBlacklist()
        // Alternative: Custom DLT configuration if needed
        
        return FilterConfig(
            whitelistMode = false,
            dltConfig = DLTConfig(
                enableDLTFiltering = false,     // 🚀 DISABLE DLT filtering for testing
                blockedMessageTypes = emptySet(), // Don't block any message types
                treatUnknownAsAllowed = true     // Allow all unknown messages
            ),
            contentFilters = ContentFilters(
                excludeKeywords = emptyList(),  // No keyword-based blacklisting
                minimumLength = 1,              // 🚀 ALLOW very short messages for testing
                excludePromotional = false      // Don't exclude promotional messages
            )
        )
        
    }
    
    private fun createSyncStrategy(): SyncStrategy {
        // v2.x: Only use the new parameters that are guaranteed to work
        Log.d(TAG, "Creating SyncStrategy with v2.x parameters only")
        Log.d(TAG, "batchSize: ${SMSConfig.Collection.BATCH_SIZE}")
        Log.d(TAG, "maxMessagesPerUpload: ${SMSConfig.Collection.MAX_MESSAGES_PER_UPLOAD}")
        Log.d(TAG, "uploadTimeoutMinutes: ${SMSConfig.Collection.UPLOAD_TIMEOUT_MINUTES}")
        
        return SyncStrategy(
            mode = SyncMode.ADAPTIVE,  // Keep ADAPTIVE mode (AGGRESSIVE doesn't exist)
            batchSize = 100,  // Use backend-compatible batch size
            uploadIntervalHours = 1,  // Keep as 1 hour but use manual sync triggers
            maxMessagesPerUpload = SMSConfig.Collection.MAX_MESSAGES_PER_UPLOAD,
            uploadTimeoutMinutes = SMSConfig.Collection.UPLOAD_TIMEOUT_MINUTES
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
    
    private fun createHistoricalConfig(): HistoricalConfig {
        return HistoricalConfig(
            enabled = SMSConfig.Historical.ENABLE_HISTORICAL_SYNC,
            maxHistoryDays = SMSConfig.Historical.MAX_HISTORICAL_DAYS,
            batchSize = SMSConfig.Historical.HISTORICAL_BATCH_SIZE,
            readBatchSize = SMSConfig.Historical.READ_BATCH_SIZE,
            maxMessagesToProcess = SMSConfig.Historical.MAX_MESSAGES_TO_PROCESS,
            maxProcessingTimeMinutes = SMSConfig.Historical.MAX_PROCESSING_TIME_MINUTES,
            processingDelayMs = SMSConfig.Historical.PROCESSING_DELAY_MS.toLong()
            // processingIntervalHours and uploadIntervalSeconds not available in current SDK version
        )
    }
    
    private fun createMonitorConfig(): MonitorConfig {
        return MonitorConfig(
            newMessageBatchSize = SMSConfig.Monitor.NEW_MESSAGE_BATCH_SIZE,
            historicalBatchSize = 100,  // Match sync batch size
            maxNewMessagesPerCheck = SMSConfig.Monitor.MAX_NEW_MESSAGES_PER_CHECK,
            processingIntervalMs = 5000  // 🚀 Check every 5 seconds instead of 1 second (reduce CPU usage)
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
            // Only count ACTUAL new messages uploaded (not duplicates/retries)
            if (result.messagesUploaded > 0) {
                totalUploadedMessages += result.messagesUploaded
            }
            
            Log.d(TAG, "🚀 === UPLOAD COMPLETED ===")
            Log.d(TAG, "This batch: ${result.messagesUploaded} messages uploaded")
            Log.d(TAG, "Total uploaded so far: $totalUploadedMessages messages")
            Log.d(TAG, "Upload successful: ${result.isSuccess}")
            Log.d(TAG, "=== END UPLOAD ===")
            
            // 🚀 CONTINUE UPLOADING if there are more pending messages
            // Only continue if we actually uploaded messages in this batch
            if (result.messagesUploaded > 0) {
                try {
                    val instance = SMSSDK.getInstance()
                    if (instance != null) {
                        // Schedule next upload after a short delay
                        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                            try {
                                Log.d(TAG, "🔄 Triggering next upload batch...")
                                instance.startManualSync()
                            } catch (e: Exception) {
                                Log.e(TAG, "Error triggering next upload: ${e.message}")
                            }
                        }, 2000) // Wait 2 seconds between uploads
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error scheduling next upload: ${e.message}")
                }
            } else {
                // No more messages to upload - stop the chain
                Log.d(TAG, "✅ Upload chain complete - no more pending messages")
                Log.d(TAG, "🎉 FINAL TOTAL: $totalUploadedMessages messages uploaded")
            }
        } else {
            Log.e(TAG, "❌ Upload failed in Application: ${result.error}")
        }
    }
    
    override fun onHistoricalProcessingProgress(progress: HistoricalProcessingProgress) {
        Log.d(TAG, "=== HISTORICAL PROCESSING PROGRESS ===")
        Log.d(TAG, "Processed: ${progress.processedMessages}")
        Log.d(TAG, "Filtered: ${progress.filteredMessages}")  
        Log.d(TAG, "Total: ${progress.totalMessages}")
        Log.d(TAG, "Complete: ${progress.isComplete}")
        Log.d(TAG, "Error: ${progress.error}")
        Log.d(TAG, "Progress: ${progress.processedMessages}/${progress.totalMessages} (${(progress.processedMessages * 100 / progress.totalMessages)}%)")
        Log.d(TAG, "=== END PROGRESS ===")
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
