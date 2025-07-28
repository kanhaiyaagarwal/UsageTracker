package ai.kany.labs.usagetracker

import android.app.Application
import android.util.Log
import com.yourcompany.smssdk.api.*

class UsageTrackerApplication : Application() {
    
    companion object {
        private const val TAG = "UsageTrackerApp"
    }
    
    override fun onCreate() {
        super.onCreate()
        
        // Initialize SMS SDK
        initializeSMSSDK()
    }
    
    private fun initializeSMSSDK() {
        try {
            val config = SMSSDKConfig(
                filterConfig = createFilterConfig(),
                syncStrategy = createSyncStrategy(),
                historicalConfig = HistoricalConfig.getDefault(),
                privacySettings = PrivacySettings.getDefault(),
                networkConfig = createNetworkConfig()
            )
            
            SMSSDK.initialize(this, SMSConfig.API_KEY, config)
            Log.d(TAG, "SMS SDK initialized successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize SMS SDK", e)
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
        return NetworkConfig(
            baseUrl = SMSConfig.BASE_URL,
            enableLogging = SMSConfig.Debug.ENABLE_DETAILED_LOGGING,
            connectTimeoutSeconds = SMSConfig.Network.CONNECT_TIMEOUT_SECONDS,
            readTimeoutSeconds = SMSConfig.Network.READ_TIMEOUT_SECONDS,
            writeTimeoutSeconds = SMSConfig.Network.WRITE_TIMEOUT_SECONDS
        )
    }
}
