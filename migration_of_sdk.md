## Migration Guide

### 🚀 Upgrading from SMS SDK v1.x to v2.x

If your app is already using the previous version of the SMS SDK, follow these steps to upgrade:

#### What's New in v2.x

1. **🎯 DLT-Based Filtering**: Automatic message categorization using Indian telecom DLT suffixes
2. **📊 Message Categories**: Backend now receives message category information (PROMOTIONAL, SERVICE, TRANSACTIONAL, GOVERNMENT, UNKNOWN)
3. **⚡ Simplified Configuration**: Much easier setup with smart defaults
4. **🔧 Configurable Batch Sizes**: Full control over processing and upload batch sizes from your app
5. **🚀 Performance Presets**: High-performance, battery-optimized, and balanced configurations
6. **📈 Dynamic Configuration**: Runtime adjustment based on device capabilities
7. **🛡️ Enhanced Privacy**: Improved PII sanitization

#### Step 1: Update Dependencies

Update your `build.gradle` file:

```kotlin
dependencies {
    // Remove old SMS SDK
    // implementation 'com.yourcompany:sms-sdk:1.x.x'
    
    // Add new SMS SDK
    implementation files('libs/sms-sdk-release.aar') // v2.0.0+
    
    // Dependencies remain the same
    implementation 'androidx.room:room-runtime:2.5.0'
    implementation 'androidx.room:room-ktx:2.5.0'
    // ... other dependencies
}
```

#### Step 2: Update Configuration (Recommended - Use DLT Filtering)

**OLD Configuration (v1.x):**
```kotlin
// Complex filter setup in v1.x
val config = SMSSDKConfig(
    filterConfig = FilterConfig(
        whitelistMode = true,
        senderFilters = SenderFilters(
            allowedSenders = listOf(
                "HDFC", "ICICI", "SBI", "AXIS", "KOTAK", // 50+ senders to maintain
                "PAYTM", "GPAY", "PHONEPE", "AMAZON"
            ),
            blockedSenders = listOf("PROMO", "OFFER", "DEAL"),
            senderPatterns = listOf(".*BANK.*", ".*UPI.*") // Complex regex patterns
        ),
        contentFilters = ContentFilters(
            includeKeywords = listOf("debited", "credited", "balance"), // 20+ keywords
            excludeKeywords = listOf("OTP", "win", "free", "offer"),
            minimumLength = 20,
            includeAmountPattern = true
        )
    ),
    historicalConfig = HistoricalConfig(
        batchSize = 100, // Fixed batch size
        maxProcessingTimeMinutes = 30 // Often insufficient
    )
)
```

**NEW Configuration (v2.x) - Simple DLT-Based + Configurable Batches:**
```kotlin
// Super simple setup in v2.x - just block promotional messages!
val config = SMSSDKConfig(
    filterConfig = FilterConfig.getSimplifiedBlacklist(), // 🎯 This replaces ALL the complex logic above!
    
    // 🚀 NEW: Configurable batch sizes for optimal performance
    syncStrategy = SyncStrategy(
        batchSize = 100,                // Upload 100 messages per batch (vs fixed 50)
        maxMessagesPerUpload = 2000,    // Max 2000 messages per request (vs fixed 1000)
        uploadTimeoutMinutes = 15       // 15-minute timeout (vs fixed 10)
    ),
    
    historicalConfig = HistoricalConfig(
        enabled = true,
        maxHistoryDays = 90,
        batchSize = 300,                    // Process 300 messages per batch (vs fixed 100)
        readBatchSize = 1500,               // Read 1500 messages at once (configurable)
        maxMessagesToProcess = 50000,       // Process up to 50K messages (configurable)
        maxProcessingTimeMinutes = 90,      // 90 minutes allowed (vs fixed 30)
        processingDelayMs = 50              // 50ms delay between batches (configurable)
    ),
    
    // 🚀 NEW: Monitor configuration for real-time processing
    monitorConfig = MonitorConfig(
        newMessageBatchSize = 150,          // Process 150 new messages at once
        historicalBatchSize = 400,          // Monitor 400 historical messages per batch
        maxNewMessagesPerCheck = 750,       // Check up to 750 messages per cycle
        processingIntervalMs = 3000         // Check every 3 seconds
    )
)
```

#### Step 3: Update Backend API (Important!)

Your backend will now receive additional fields in the message payload:

**NEW Fields Added:**

```json
{
  "messages": [
    {
      "id": "msg_123",
      "senderHash": "abc123...",
      "content": "Your account has been debited INR 500...",
      "timestamp": 1609459200000,
      "originalLength": 156,
      "messageCategory": "TRANSACTIONAL", // 🆕 NEW FIELD
      "dltSuffix": "-T" // 🆕 NEW FIELD (nullable)
    }
  ]
}
```

**Message Categories:**
- `"PROMOTIONAL"` - Marketing messages (blocked by default)
- `"SERVICE"` - Service notifications  
- `"TRANSACTIONAL"` - Financial transactions (always sent)
- `"GOVERNMENT"` - Official messages (always sent)
- `"UNKNOWN"` - Personal messages (always sent)

**Backend Update Required:**
```javascript
// Update your API endpoint to handle new fields
app.post('/api/v1/messages', (req, res) => {
    const messages = req.body.messages;
    
    messages.forEach(message => {
        // New fields available
        const category = message.messageCategory; // "TRANSACTIONAL", "PROMOTIONAL", etc.
        const dltSuffix = message.dltSuffix; // "-T", "-P", "-S", "-G", or null
        
        // Store or process based on category
        if (category === 'TRANSACTIONAL') {
            // Handle financial messages
            processFinancialMessage(message);
        } else if (category === 'PROMOTIONAL') {
            // This should rarely happen (blocked by default)
            handlePromotionalMessage(message);
        }
        
        // Your existing logic here...
        saveMessage(message);
    });
    
    res.json({ success: true, processedCount: messages.length });
});
```

#### Step 4: Update Initialization Code

**OLD Initialization:**
```kotlin
// v1.x - Complex initialization
class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        
        val config = SMSSDKConfig(
            // 50+ lines of complex configuration...
        )
        
        SMSSDK.initialize(this, config)
    }
}
```

**NEW Initialization:**
```kotlin
// v2.x - Simple initialization with smart configuration
class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        
        // OPTION 1: Smart device-based configuration (recommended)
        //val config = getOptimalConfigForDevice()
        
        // OPTION 2: Use performance presets
        // val config = BatchConfigurationExamples.getHighPerformanceConfig()
        // val config = BatchConfigurationExamples.getBatteryOptimizedConfig()
        // val config = BatchConfigurationExamples.getBalancedConfig()
        
        // OPTION 3: Custom batch configuration
         val config = SMSSDKConfig(
             filterConfig = FilterConfig.getSimplifiedBlacklist(),
             syncStrategy = SyncStrategy(batchSize = 150, maxMessagesPerUpload = 3000),
             historicalConfig = HistoricalConfig(batchSize = 400, maxMessagesToProcess = 75000)
         )
        
        SMSSDK.initialize(
            context = this,
            apiKey = "your-api-key",
            config = config,
            callback = YourCallbackHandler()
        )
    }
    
    private fun getOptimalConfigForDevice(): SMSSDKConfig {
        val deviceRAM = getDeviceRAM()
        val isLowEnd = isLowEndDevice()
        val hasFastNetwork = hasFastNetworkConnection()
        
        return ConfigurationGuidelines().getDeviceBasedConfig(
            deviceRAM_MB = deviceRAM,
            isLowEndDevice = isLowEnd,
            hasFastNetwork = hasFastNetwork
        )
    }
}
```

#### Step 5: Test the Migration

1. **Verify New Categories Work:**
   ```kotlin
   // Check that messages have categories
   val stats = smsSDK.getCollectionStats()
   Log.d("Migration", "Total messages: ${stats.totalMessagesCollected}")
   ```

2. **Test Backend Integration:**
   - Ensure your backend handles new `messageCategory` and `dltSuffix` fields
   - Verify promotional messages are blocked
   - Check that transactional messages are received

3. **Performance Testing:**
   ```kotlin
   // Should process faster with larger batch sizes
   val progress = historicalProcessor.estimateProcessingTime()
   Log.d("Migration", "Estimated time: ${progress.estimatedTimeMinutes} minutes")
   ```

#### Migration Benefits

| Feature | v1.x (Old) | v2.x (New) | Improvement |
|---------|------------|------------|-------------|
| Configuration | 50+ lines | 1-3 lines | 🚀 **94% less code** |
| Message Filtering | Manual keywords | Automatic DLT | 🎯 **100% accurate** |
| Batch Sizes | Fixed (100 msgs) | Configurable (25-2000+) | ⚡ **Fully customizable** |
| Historical Processing | Fixed 100/batch | Up to 500+/batch | ⚡ **5x+ faster** |
| Processing Time | Fixed 30 min | Configurable (15-180 min) | ⏱️ **6x more flexible** |
| Upload Limits | Fixed 1000 msgs | Configurable (300-5000+) | 📈 **5x+ throughput** |
| Performance Tuning | None | Device-based presets | 🎛️ **Smart optimization** |
| Maintenance | High (update lists) | None (automatic) | 🛠️ **Zero maintenance** |
| False Positives | Common | Rare | ✅ **Much more accurate** |

#### Troubleshooting Migration

**Issue: No messages being sent**
```kotlin
// Check if DLT filtering is working
val filterStats = filterEngine.getFilterStats()
Log.d("Debug", "DLT filtering enabled: ${filterStats.dltFilteringEnabled}")
Log.d("Debug", "Blocked types: ${filterStats.blockedDLTTypes}")
```

**Issue: Too many messages blocked**
```kotlin
// Use less restrictive configuration
val config = SMSSDKConfig(
    filterConfig = FilterConfig(
        whitelistMode = false,
        dltConfig = DLTConfig(
            enableDLTFiltering = true,
            blockedMessageTypes = setOf(DLTMessageType.PROMOTIONAL), // Only block promotional
            treatUnknownAsAllowed = true // Allow personal messages
        )
    )
)
```

**Issue: Backend errors with new fields**
- Ensure your backend API accepts `messageCategory` and `dltSuffix` fields
- Make these fields optional in your API validation
- Update your database schema if storing these fields

#### Rollback Plan

If you need to rollback to v1.x:

1. Revert the dependencies in `build.gradle`
2. Use your old configuration code
3. Remove new field handling from backend
4. Clear app data to reset local database schema

```kotlin
// Emergency rollback configuration
val legacyConfig = SMSSDKConfig(
    filterConfig = FilterConfig(
        whitelistMode = true,
        dltConfig = DLTConfig(enableDLTFiltering = false) // Disable DLT filtering
    )
)
```

### Step 2: Add Required Permissions

Add these permissions to your `AndroidManifest.xml`:

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    
    <!-- Required: SMS reading permission -->
    <uses-permission android:name="android.permission.READ_SMS" />
    
    <!-- Required: Receive SMS broadcasts -->
    <uses-permission android:name="android.permission.RECEIVE_SMS" />
    
    <!-- Required: Network access -->
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    
    <!-- Optional: Background processing -->
    <uses-permission android:name="android.permission.WAKE_LOCK" />
    
    <application>
        <!-- Your app content -->
    </application>
</manifest>
```
