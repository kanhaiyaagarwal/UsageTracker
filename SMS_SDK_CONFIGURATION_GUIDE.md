# SMS SDK v2.x Configuration Guide

## Overview
This document provides a comprehensive reference for all SMS SDK v2.x configuration parameters, their purposes, recommended values, and fine-tuning options.

## Configuration Structure

The SMS SDK uses multiple configuration objects:
- **FilterConfig**: Message filtering and content rules
- **SyncStrategy**: Upload timing and batch configurations  
- **HistoricalConfig**: Historical message processing settings
- **MonitorConfig**: Real-time message monitoring
- **NetworkConfig**: Network and API settings
- **PrivacySettings**: Data privacy and sanitization

---

## 1. FilterConfig - Message Filtering

### Purpose
Controls which SMS messages are collected and processed based on content, sender, and DLT classification.

### Configuration Options

#### DLT (Distributed Ledger Technology) Filtering
```kotlin
dltConfig = DLTConfig(
    enableDLTFiltering = true/false,        // Enable DLT-based filtering
    blockedMessageTypes = setOf(            // Message types to block
        DLTMessageType.PROMOTIONAL,         // Marketing messages
        DLTMessageType.SERVICE,             // Service notifications
        DLTMessageType.TRANSACTIONAL,       // Financial transactions
        DLTMessageType.GOVERNMENT           // Official messages
    ),
    treatUnknownAsAllowed = true/false      // Allow messages without DLT classification
)
```

**DLT Message Types:**
- `PROMOTIONAL`: Marketing, offers, advertisements
- `SERVICE`: Service updates, notifications  
- `TRANSACTIONAL`: Bank transactions, payments, OTPs
- `GOVERNMENT`: Official government messages
- `UNKNOWN`: Personal messages, unclassified

#### Content Filtering
```kotlin
contentFilters = ContentFilters(
    excludeKeywords = listOf("spam", "offer", "free"),  // Keywords to exclude
    minimumLength = 10,                                 // Minimum message length
    excludePromotional = false                          // Additional promotional filtering
)
```

#### Whitelist Mode
```kotlin
whitelistMode = false  // false = blacklist mode (block specified), true = whitelist mode (allow only specified)
```

### Recommended Settings

#### For Financial Tracking (Recommended)
```kotlin
FilterConfig(
    whitelistMode = false,
    dltConfig = DLTConfig(
        enableDLTFiltering = true,
        blockedMessageTypes = setOf(DLTMessageType.PROMOTIONAL),
        treatUnknownAsAllowed = true
    ),
    contentFilters = ContentFilters(
        excludeKeywords = emptyList(),
        minimumLength = 1,
        excludePromotional = false
    )
)
```

#### For Testing (Ultra-Permissive)
```kotlin
FilterConfig(
    whitelistMode = false,
    dltConfig = DLTConfig(
        enableDLTFiltering = false,
        blockedMessageTypes = emptySet(),
        treatUnknownAsAllowed = true
    ),
    contentFilters = ContentFilters(
        excludeKeywords = emptyList(),
        minimumLength = 1,
        excludePromotional = false
    )
)
```

---

## 2. SyncStrategy - Upload Configuration

### Purpose
Controls how processed messages are uploaded to your backend server.

### Configuration Options

```kotlin
SyncStrategy(
    mode = SyncMode.ADAPTIVE,               // Upload strategy mode
    batchSize = 100,                        // Messages per upload batch
    uploadIntervalHours = 1,                // Hours between scheduled uploads
    maxMessagesPerUpload = 2000,            // Maximum messages in single request
    uploadTimeoutMinutes = 15               // Upload request timeout
)
```

### Sync Modes
- `SyncMode.ADAPTIVE`: Smart upload timing based on conditions
- `SyncMode.REALTIME`: Upload immediately when messages are available
- `SyncMode.SCHEDULED`: Upload only at specified intervals

### Recommended Settings

#### For High-Volume Apps
```kotlin
SyncStrategy(
    mode = SyncMode.ADAPTIVE,
    batchSize = 100,                // Backend limit: 1-100 messages
    uploadIntervalHours = 1,        // Upload every hour
    maxMessagesPerUpload = 2000,    // Handle large backlogs
    uploadTimeoutMinutes = 15       // Generous timeout
)
```

#### For Real-Time Apps
```kotlin
SyncStrategy(
    mode = SyncMode.REALTIME,
    batchSize = 50,                 // Smaller batches for speed
    uploadIntervalHours = 0.1,      // Upload every 6 minutes
    maxMessagesPerUpload = 500,     // Smaller batches
    uploadTimeoutMinutes = 10       // Faster timeout
)
```

#### For Battery-Optimized Apps
```kotlin
SyncStrategy(
    mode = SyncMode.SCHEDULED,
    batchSize = 200,                // Larger batches
    uploadIntervalHours = 6,        // Upload every 6 hours
    maxMessagesPerUpload = 5000,    // Large batches
    uploadTimeoutMinutes = 30       // Longer timeout
)
```

---

## 3. HistoricalConfig - Historical Processing

### Purpose
Controls how the SDK processes existing SMS messages on the device from previous days/months.

### Configuration Options

```kotlin
HistoricalConfig(
    enabled = true,                         // Enable historical processing
    maxHistoryDays = 90,                    // Days of history to process
    batchSize = 200,                        // Messages processed per batch
    readBatchSize = 1000,                   // Messages read from device per batch
    maxMessagesToProcess = 50000,           // Total message limit
    maxProcessingTimeMinutes = 180,         // Max time per processing session
    processingDelayMs = 500                 // Delay between processing batches
)
```

### Recommended Settings

#### For Large Message Volumes (5000+ messages)
```kotlin
HistoricalConfig(
    enabled = true,
    maxHistoryDays = 90,                    // 3 months of history
    batchSize = 200,                        // Fast processing
    readBatchSize = 1000,                   // Efficient reading
    maxMessagesToProcess = 50000,           // Handle large datasets
    maxProcessingTimeMinutes = 180,         // 3 hours max
    processingDelayMs = 500                 // Balance speed vs performance
)
```

#### For Medium Message Volumes (1000-5000 messages)
```kotlin
HistoricalConfig(
    enabled = true,
    maxHistoryDays = 60,                    // 2 months of history
    batchSize = 150,                        // Moderate processing
    readBatchSize = 500,                    // Moderate reading
    maxMessagesToProcess = 10000,           // Reasonable limit
    maxProcessingTimeMinutes = 120,         // 2 hours max
    processingDelayMs = 300                 // Faster processing
)
```

#### For Small Message Volumes (<1000 messages)
```kotlin
HistoricalConfig(
    enabled = true,
    maxHistoryDays = 30,                    // 1 month of history
    batchSize = 100,                        // Small batches
    readBatchSize = 250,                    // Small reading batches
    maxMessagesToProcess = 5000,            // Small limit
    maxProcessingTimeMinutes = 60,          // 1 hour max
    processingDelayMs = 100                 // Fast processing
)
```

---

## 4. MonitorConfig - Real-Time Monitoring

### Purpose
Controls how the SDK monitors for new incoming SMS messages in real-time.

### Configuration Options

```kotlin
MonitorConfig(
    newMessageBatchSize = 150,              // New messages processed per batch
    historicalBatchSize = 100,              // Historical messages per batch
    maxNewMessagesPerCheck = 750,           // Max messages checked per cycle
    processingIntervalMs = 5000             // Check interval in milliseconds
)
```

### Recommended Settings

#### For High-Frequency Apps
```kotlin
MonitorConfig(
    newMessageBatchSize = 100,              // Smaller batches for speed
    historicalBatchSize = 50,               // Quick historical processing
    maxNewMessagesPerCheck = 500,           // Reasonable check limit
    processingIntervalMs = 1000             // Check every second
)
```

#### For Battery-Optimized Apps
```kotlin
MonitorConfig(
    newMessageBatchSize = 200,              // Larger batches
    historicalBatchSize = 150,              // Efficient processing
    maxNewMessagesPerCheck = 1000,          // Larger check batches
    processingIntervalMs = 10000            // Check every 10 seconds
)
```

---

## 5. NetworkConfig - API and Network Settings

### Purpose
Controls how the SDK communicates with your backend API.

### Configuration Options

```kotlin
NetworkConfig(
    baseUrl = "https://api.yourserver.com/v1/",  // API base URL
    enableLogging = true,                        // Enable network logging
    connectTimeoutSeconds = 30,                  // Connection timeout
    readTimeoutSeconds = 30,                     // Read timeout
    writeTimeoutSeconds = 30                     // Write timeout
)
```

### Recommended Settings

#### For Production
```kotlin
NetworkConfig(
    baseUrl = "https://api.yourserver.com/v1/",
    enableLogging = false,                      // Disable logging in production
    connectTimeoutSeconds = 30,
    readTimeoutSeconds = 30,
    writeTimeoutSeconds = 30
)
```

#### For Development/Testing
```kotlin
NetworkConfig(
    baseUrl = "http://192.168.1.100:8080/api/v1/",  // Local server
    enableLogging = true,                           // Enable detailed logging
    connectTimeoutSeconds = 10,                     // Shorter timeouts for testing
    readTimeoutSeconds = 15,
    writeTimeoutSeconds = 15
)
```

---

## 6. PrivacySettings - Data Privacy

### Purpose
Controls how the SDK handles sensitive information and user privacy.

### Configuration Options

```kotlin
PrivacySettings(
    enablePIISanitization = true,           // Remove personal information
    hashSenderNumbers = true,               // Hash phone numbers
    excludePersonalMessages = true,         // Exclude personal conversations
    dataRetentionDays = 30,                // Local data retention period
    enableEncryption = true                 // Encrypt local storage
)
```

---

## Complete Configuration Examples

### High-Performance Configuration
```kotlin
val highPerformanceConfig = SMSSDKConfig(
    filterConfig = FilterConfig(
        whitelistMode = false,
        dltConfig = DLTConfig(
            enableDLTFiltering = true,
            blockedMessageTypes = setOf(DLTMessageType.PROMOTIONAL),
            treatUnknownAsAllowed = true
        ),
        contentFilters = ContentFilters(
            excludeKeywords = emptyList(),
            minimumLength = 1,
            excludePromotional = false
        )
    ),
    syncStrategy = SyncStrategy(
        mode = SyncMode.ADAPTIVE,
        batchSize = 100,
        uploadIntervalHours = 1,
        maxMessagesPerUpload = 2000,
        uploadTimeoutMinutes = 15
    ),
    historicalConfig = HistoricalConfig(
        enabled = true,
        maxHistoryDays = 90,
        batchSize = 200,
        readBatchSize = 1000,
        maxMessagesToProcess = 50000,
        maxProcessingTimeMinutes = 180,
        processingDelayMs = 500
    ),
    monitorConfig = MonitorConfig(
        newMessageBatchSize = 150,
        historicalBatchSize = 100,
        maxNewMessagesPerCheck = 750,
        processingIntervalMs = 5000
    ),
    networkConfig = NetworkConfig(
        baseUrl = "https://api.yourserver.com/v1/",
        enableLogging = false,
        connectTimeoutSeconds = 30,
        readTimeoutSeconds = 30,
        writeTimeoutSeconds = 30
    ),
    privacySettings = PrivacySettings.getDefault()
)
```

### Battery-Optimized Configuration
```kotlin
val batteryOptimizedConfig = SMSSDKConfig(
    syncStrategy = SyncStrategy(
        mode = SyncMode.SCHEDULED,
        batchSize = 200,
        uploadIntervalHours = 6,
        maxMessagesPerUpload = 5000,
        uploadTimeoutMinutes = 30
    ),
    historicalConfig = HistoricalConfig(
        enabled = true,
        maxHistoryDays = 60,
        batchSize = 300,
        readBatchSize = 1500,
        maxMessagesToProcess = 25000,
        maxProcessingTimeMinutes = 240,
        processingDelayMs = 1000
    ),
    monitorConfig = MonitorConfig(
        newMessageBatchSize = 200,
        historicalBatchSize = 150,
        maxNewMessagesPerCheck = 1000,
        processingIntervalMs = 15000
    )
    // ... other configs
)
```

### Development/Testing Configuration
```kotlin
val testingConfig = SMSSDKConfig(
    filterConfig = FilterConfig(
        whitelistMode = false,
        dltConfig = DLTConfig(
            enableDLTFiltering = false,  // Allow all messages
            blockedMessageTypes = emptySet(),
            treatUnknownAsAllowed = true
        ),
        contentFilters = ContentFilters(
            excludeKeywords = emptyList(),
            minimumLength = 1,
            excludePromotional = false
        )
    ),
    networkConfig = NetworkConfig(
        baseUrl = "http://192.168.1.100:8080/api/v1/",
        enableLogging = true,  // Detailed logging
        connectTimeoutSeconds = 10,
        readTimeoutSeconds = 15,
        writeTimeoutSeconds = 15
    )
    // ... other configs
)
```

---

## Fine-Tuning Guidelines

### Performance Optimization

#### For Fast Message Processing
- Increase `batchSize` in HistoricalConfig (200-300)
- Decrease `processingDelayMs` (100-300ms)
- Increase `readBatchSize` (1000-1500)

#### For Fast Uploads
- Use `SyncMode.ADAPTIVE` or `SyncMode.REALTIME`
- Decrease `uploadIntervalHours` (0.1-1 hour)
- Increase `batchSize` in SyncStrategy (up to 100 for backend compatibility)

### Battery Optimization

#### Reduce Processing Frequency
- Increase `processingIntervalMs` in MonitorConfig (10000-30000ms)
- Use `SyncMode.SCHEDULED` with longer intervals
- Increase `processingDelayMs` in HistoricalConfig

#### Larger Batches, Less Frequent
- Increase batch sizes across all configs
- Increase upload intervals
- Reduce monitoring frequency

### Memory Optimization

#### For Low-Memory Devices
- Decrease `readBatchSize` (250-500)
- Decrease `maxMessagesPerUpload` (500-1000)
- Decrease `maxMessagesToProcess` (5000-10000)

### Network Optimization

#### For Slow Networks
- Increase timeout values (30-60 seconds)
- Decrease batch sizes (50-100 messages)
- Use shorter retry intervals

#### For Fast Networks
- Decrease timeout values (10-20 seconds)
- Increase batch sizes (100-200 messages)
- Use longer retry intervals

---

## Troubleshooting Common Issues

### No Messages Being Processed
1. Check `enableDLTFiltering = false` for testing
2. Set `minimumLength = 1`
3. Use `treatUnknownAsAllowed = true`
4. Enable detailed logging

### Slow Processing
1. Increase `batchSize` values
2. Decrease `processingDelayMs`
3. Increase `readBatchSize`
4. Use `SyncMode.REALTIME`

### Upload Failures
1. Check backend compatibility (1-100 messages per batch)
2. Increase timeout values
3. Enable network logging
4. Verify API endpoint URLs

### Battery Drain
1. Increase `processingIntervalMs`
2. Use `SyncMode.SCHEDULED`
3. Increase upload intervals
4. Reduce monitoring frequency

---

## Version Compatibility Notes

### Current SDK Version Limitations
- `processingIntervalHours` not available in HistoricalConfig
- `uploadIntervalSeconds` not available in HistoricalConfig
- Some advanced filtering options may not be supported

### Migration from v1.x
- Replace complex whitelist configurations with simple DLT filtering
- Update batch size configurations
- Add new MonitorConfig and HistoricalConfig objects
- Update network configuration structure

---

*Last Updated: July 31, 2025*
*SDK Version: v2.x*