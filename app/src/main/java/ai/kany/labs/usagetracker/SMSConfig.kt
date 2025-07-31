package ai.kany.labs.usagetracker

/**
 * Configuration class for SMS SDK v2.x settings
 * Simplified configuration using DLT-based filtering
 */
object SMSConfig {
    
    /**
     * API key for local development - you can use any value for local testing
     */
    const val API_KEY = "local-dev-key-123"
    
    /**
     * Local server URL - change the IP address to match your local server
     * Use localhost (127.0.0.1) if running on the same machine as the emulator
     * Use your machine's IP address (e.g., 192.168.1.100) if testing on a physical device
     */
    const val BASE_URL = "http://192.168.18.62:8080/api/v1/"  // MUST end with / for Retrofit
    
    /**
     * Alternative base URLs for testing different endpoints
     */
    const val AUTH_URL = "http://192.168.18.62:8080/api/v1/auth"
    const val BATCH_URL = "http://192.168.18.62:8080/api/v1/sms/batch"
    
    /**
     * SMS collection settings - v2.x with configurable batch sizes
     */
    object Collection {
        const val BATCH_SIZE = 100  // Reduced to match backend validation limit (1-100)
        const val MAX_MESSAGES_PER_UPLOAD = 2000  // New: max messages per upload request
        const val UPLOAD_TIMEOUT_MINUTES = 15  // New: configurable timeout
        const val UPLOAD_INTERVAL_HOURS = 1  // Upload every 1 hour - with REALTIME_THRESHOLD=1, should trigger faster
        const val REALTIME_THRESHOLD = 1  // Upload immediately when 1+ messages are ready
        const val MAX_RETRY_ATTEMPTS = 3
    }
    
    /**
     * Network settings
     */
    object Network {
        const val CONNECT_TIMEOUT_SECONDS = 30
        const val READ_TIMEOUT_SECONDS = 30
        const val WRITE_TIMEOUT_SECONDS = 30
    }
    
    /**
     * Privacy settings
     */
    object Privacy {
        const val ENABLE_PII_SANITIZATION = true
        const val HASH_SENDER_NUMBERS = true
        const val EXCLUDE_PERSONAL_MESSAGES = true
        const val DATA_RETENTION_DAYS = 30
        const val ENABLE_ENCRYPTION = true
    }
    
    /**
     * Historical data processing - v2.x with configurable batch sizes
     */
    object Historical {
        const val ENABLE_HISTORICAL_SYNC = true
        const val MAX_HISTORICAL_DAYS = 90
        const val HISTORICAL_BATCH_SIZE = 200  // Bigger batches for faster processing (SDK recommendation)
        const val READ_BATCH_SIZE = 1000  // Read 1000 messages at once (SDK recommendation)
        const val MAX_MESSAGES_TO_PROCESS = 50000  // Increased limit for large datasets
        const val MAX_PROCESSING_TIME_MINUTES = 180  // 3 hours max (SDK recommendation)
        const val PROCESSING_DELAY_MS = 500  // Reduce delay for faster processing (SDK recommendation)
        const val UPLOAD_INTERVAL_SECONDS = 10  // NEW: Upload historical batches every 10 seconds!
        const val PROCESSING_INTERVAL_HOURS = 1  // 🚀 Process next batch every 1 hour instead of 24!
    }
    
    /**
     * Monitor configuration for real-time processing - NEW in v2.x
     */
    object Monitor {
        const val NEW_MESSAGE_BATCH_SIZE = 150  // Process 150 new messages at once
        const val HISTORICAL_BATCH_SIZE = 100  // Monitor 100 historical messages per batch (matches upload batch)
        const val MAX_NEW_MESSAGES_PER_CHECK = 750  // Check up to 750 messages per cycle
        const val PROCESSING_INTERVAL_MS = 1000  // Check every 1 second for faster uploads
    }
    
    /**
     * Debug settings
     */
    object Debug {
        const val ENABLE_DETAILED_LOGGING = true  // Set to false for production
        const val LOG_FILTERED_MESSAGES = true   // Set to false for production
        const val LOG_NETWORK_REQUESTS = true    // Set to false for production
    }
    
    /**
     * v2.x simplified DLT-based filtering - replaces complex whitelist logic
     * This is much simpler than the old approach with 100+ manual entries
     */
    object DLTFiltering {
        // No manual configuration needed! The SDK handles this automatically
        // Just specify what to block (promotional messages by default)
        const val BLOCK_PROMOTIONAL = true
        const val BLOCK_SERVICE = false
        const val BLOCK_TRANSACTIONAL = false
        const val BLOCK_GOVERNMENT = false
        const val TREAT_UNKNOWN_AS_ALLOWED = true  // Allow personal messages
    }
}
