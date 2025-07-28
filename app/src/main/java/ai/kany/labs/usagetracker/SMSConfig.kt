package ai.kany.labs.usagetracker

/**
 * Configuration class for SMS SDK settings
 * Modify these values according to your requirements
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
     * SMS collection settings
     */
    object Collection {
        const val BATCH_SIZE = 15
        const val UPLOAD_INTERVAL_HOURS = 2
        const val REALTIME_THRESHOLD = 8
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
     * Filter settings - customize which SMS messages to collect
     */
    object Filters {
        
        /**
         * Banks and financial institutions
         */
        val ALLOWED_BANKS = listOf(
            "HDFC", "ICICI", "SBI", "AXIS", "KOTAK", "CANARA", "BOB", "PNB",
            "UNIONBK", "IDFCFB", "YESBANK", "INDUSIND", "FEDERAL", "KARUR",
            "HDFCBANK", "ICICIBK", "SBICARD", "AXISBANK", "KOTAKBK"
        )
        
        /**
         * Payment apps and services
         */
        val ALLOWED_PAYMENT_APPS = listOf(
            "PAYTM", "GPAY", "PHONEPE", "AMAZON", "FLIPKART", "MOBIKW",
            "FREECHARGE", "PAYPAL", "RAZORPAY", "CASHFREE", "PAYTMBANK"
        )
        
        /**
         * Credit card companies
         */
        val ALLOWED_CREDIT_CARDS = listOf(
            "AMEX", "VISA", "MASTER", "RUPAY", "AMEXIN", "VISAIN"
        )
        
        /**
         * Investment and finance apps
         */
        val ALLOWED_INVESTMENT_APPS = listOf(
            "ZERODHA", "UPSTOX", "GROWW", "KUVERA", "ETMONEY", "PAYTMMF",
            "ANGELONE", "5PAISA", "ICICIDIRECT", "HDFCSEC"
        )
        
        /**
         * Utility services
         */
        val ALLOWED_UTILITIES = listOf(
            "BSNL", "AIRTEL", "JIO", "VODAFONE", "IDEA", "TATASKY", "DISHTV",
            "ADANIGAS", "MAHANAGAR", "BESCOM", "MSEDCL"
        )
        
        /**
         * E-commerce platforms
         */
        val ALLOWED_ECOMMERCE = listOf(
            "MYNTRA", "NYKAA", "ZOMATO", "SWIGGY", "BIGBASKET", "GROFERS",
            "BLINKIT", "DUNZO", "UBER", "OLA"
        )
        
        /**
         * Senders to block (promotional messages)
         */
        val BLOCKED_SENDERS = listOf(
            "PROMO", "OFFER", "DEAL", "DISCOUNT", "SALE", "WINNER", "PRIZE",
            "CONGRATULATIONS", "LUCKY", "CASHBACK", "REWARD", "LOTTERY",
            "CONTEST", "GIFT", "FREE", "WIN", "BONUS"
        )
        
        /**
         * Keywords that indicate financial transactions
         */
        val FINANCIAL_KEYWORDS = listOf(
            "debited", "credited", "balance", "transaction", "payment",
            "transfer", "withdrawn", "deposited", "spent", "received",
            "charged", "refund", "cashback", "reward", "points",
            "bill", "due", "overdue", "statement", "limit", "amount",
            "rupees", "rs", "inr", "account", "card", "upi"
        )
        
        /**
         * Keywords to exclude (OTP, verification codes, etc.)
         */
        val EXCLUDED_KEYWORDS = listOf(
            "OTP", "verification", "verify", "code", "pin", "password",
            "congratulations", "winner", "prize", "lucky", "offer",
            "deal", "discount", "sale", "promo", "advertisement"
        )
        
        /**
         * Regex patterns for sender identification
         */
        val SENDER_PATTERNS = listOf(
            "^[A-Z]{2}-[A-Z]{4,6}$",  // Pattern like "HD-BANK"
            "^[A-Z]{3,6}BANK$",       // Pattern like "HDFCBANK"
            "^[A-Z]{2,4}PAY$",        // Pattern like "GPAY", "PAYTM"
            "^[A-Z]{2,6}CARD$"        // Pattern like "SBICARD"
        )
        
        /**
         * Message length constraints
         */
        const val MIN_MESSAGE_LENGTH = 20
        const val MAX_MESSAGE_LENGTH = 500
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
     * Historical data processing
     */
    object Historical {
        const val ENABLE_HISTORICAL_SYNC = true
        const val MAX_HISTORICAL_DAYS = 90
        const val HISTORICAL_BATCH_SIZE = 50
        const val PROCESSING_INTERVAL_HOURS = 24
    }
    
    /**
     * Debug settings
     */
    object Debug {
        const val ENABLE_DETAILED_LOGGING = true  // Set to false for production
        const val LOG_FILTERED_MESSAGES = true   // Set to false for production
        const val LOG_NETWORK_REQUESTS = true    // Set to false for production
    }
}
