# SMS SDK Integration - Usage Tracker App

This document describes the SMS SDK integration that has been added to your Usage Tracker app for collecting and syncing SMS messages to your backend.

## Overview

The SMS SDK has been successfully integrated into your Usage Tracker app with the following features:

- **Automatic SMS Collection**: Collects SMS messages from financial institutions, payment apps, and other configured senders
- **Smart Filtering**: Filters messages based on sender whitelist and content keywords
- **Background Sync**: Automatically syncs collected messages to your backend server
- **Privacy Protection**: Includes PII sanitization and encryption features
- **User-Friendly UI**: Added SMS collection controls to your main activity

## Files Added/Modified

### New Files Created:
1. **`UsageTrackerApplication.kt`** - Application class for SMS SDK initialization
2. **`SMSCollectionService.kt`** - Service class handling SMS collection operations
3. **`SMSConfig.kt`** - Configuration file for easy customization of SMS settings

### Modified Files:
1. **`build.gradle.kts`** - Added SMS SDK dependencies
2. **`AndroidManifest.xml`** - Added SMS permissions and Application class registration
3. **`MainActivity.kt`** - Added SMS collection UI and permission handling

## Configuration

### 1. API Configuration
Edit `SMSConfig.kt` to configure your backend:

```kotlin
object SMSConfig {
    // Replace with your actual API key
    const val API_KEY = "your-api-key-here"
    
    // Replace with your actual backend URL
    const val BASE_URL = "https://your-api-server.com/api/v1/"
}
```

### 2. SMS Filters
The SDK is pre-configured to collect SMS from:

- **Banks**: HDFC, ICICI, SBI, AXIS, KOTAK, etc.
- **Payment Apps**: PAYTM, GPAY, PHONEPE, AMAZON, etc.
- **Credit Cards**: AMEX, VISA, MASTER, RUPAY
- **Investment Apps**: ZERODHA, UPSTOX, GROWW, etc.
- **Utilities**: AIRTEL, JIO, VODAFONE, etc.
- **E-commerce**: MYNTRA, ZOMATO, SWIGGY, etc.

You can customize these lists in `SMSConfig.kt`.

### 3. Collection Settings
Adjust collection behavior in `SMSConfig.kt`:

```kotlin
object Collection {
    const val BATCH_SIZE = 15                    // Messages per batch
    const val UPLOAD_INTERVAL_HOURS = 2         // Auto-sync interval
    const val REALTIME_THRESHOLD = 8            // Immediate sync threshold
    const val MAX_RETRY_ATTEMPTS = 3            // Retry failed uploads
}
```

## Permissions

The following permissions have been added to your app:

- `READ_SMS` - Read existing SMS messages
- `RECEIVE_SMS` - Receive new SMS messages
- `INTERNET` - Network access for syncing
- `ACCESS_NETWORK_STATE` - Check network connectivity
- `WAKE_LOCK` - Background processing

## User Interface

The SMS collection feature has been integrated into your main activity with:

1. **SMS Collection Section**: Shows current status and controls
2. **Start/Stop Button**: Toggle SMS collection on/off
3. **Manual Sync Button**: Force immediate sync of pending messages
4. **Status Display**: Real-time updates on collection and sync status

## Usage

### For Users:
1. Launch the app and grant usage access permission (existing flow)
2. The SMS collection section will appear below the usage tracking
3. Tap "Start SMS Collection" to begin
4. Grant SMS permissions when prompted
5. The app will automatically collect and sync relevant SMS messages

### For Developers:
1. Update `SMSConfig.API_KEY` with your backend API key
2. Update `SMSConfig.BASE_URL` with your backend server URL
3. Customize sender filters and keywords as needed
4. Build and test the app

## Backend Requirements

Your backend server must implement the SMS collection API as specified in the SMS SDK documentation. Key endpoints needed:

- `POST /auth` - Authentication endpoint
- `POST /sms/batch` - Batch SMS upload endpoint
- `GET /config` - Remote configuration endpoint (optional)

## Testing

### Test the Integration:
1. **Build the app**: `./gradlew assembleDebug`
2. **Install on device**: `adb install app/build/outputs/apk/debug/app-debug.apk`
3. **Grant permissions**: Usage access + SMS permissions
4. **Start SMS collection**: Tap the start button
5. **Check logs**: Look for "UsageTrackerApp" and "SMSCollectionService" tags

### Debug Logs:
Enable detailed logging by setting `BuildConfig.DEBUG = true`. Look for these log tags:
- `UsageTrackerApp` - SDK initialization
- `SMSCollectionService` - Collection operations
- `SMSSDK` - SDK internal operations

## Security & Privacy

The SMS SDK includes several privacy protection features:

- **PII Sanitization**: Removes personal information from messages
- **Number Hashing**: Hashes phone numbers before upload
- **Encryption**: Encrypts data in transit
- **Selective Collection**: Only collects from whitelisted senders
- **Content Filtering**: Filters based on financial keywords

## Troubleshooting

### Common Issues:

1. **Authentication Failed**
   - Check API key in `SMSConfig.kt`
   - Verify backend server is running
   - Check network connectivity

2. **No Messages Collected**
   - Verify SMS permissions are granted
   - Check if device has relevant SMS messages
   - Review filter configuration in `SMSConfig.kt`

3. **Sync Failures**
   - Check network connectivity
   - Verify backend API endpoints
   - Check server logs for errors

### Debug Steps:
1. Enable debug logging in `SMSConfig.kt`
2. Check Android logs: `adb logcat | grep -E "(UsageTracker|SMS)"`
3. Verify permissions: Settings > Apps > Usage Tracker > Permissions
4. Test with manual sync button

## Customization

### Adding New Senders:
Edit `SMSConfig.kt` and add to appropriate lists:

```kotlin
val ALLOWED_BANKS = listOf(
    "HDFC", "ICICI", "SBI",
    "YOURNEWBANK"  // Add here
)
```

### Modifying Keywords:
Update financial keywords in `SMSConfig.kt`:

```kotlin
val FINANCIAL_KEYWORDS = listOf(
    "debited", "credited", "balance",
    "yournewkeyword"  // Add here
)
```

### Changing Sync Behavior:
Adjust collection settings:

```kotlin
object Collection {
    const val BATCH_SIZE = 20              // Increase batch size
    const val UPLOAD_INTERVAL_HOURS = 1    // More frequent sync
}
```

## Production Checklist

Before releasing to production:

- [ ] Update `SMSConfig.API_KEY` with production API key
- [ ] Update `SMSConfig.BASE_URL` with production server URL
- [ ] Test on multiple Android versions (API 24+)
- [ ] Test with real SMS messages
- [ ] Verify backend API integration
- [ ] Test permission flows
- [ ] Check battery optimization settings
- [ ] Verify data privacy compliance
- [ ] Performance test with large SMS datasets

## Support

For technical support:
1. Check the SMS SDK documentation in `/Users/kanhaiyaagarwal/workspace/sms-sdk/docs/`
2. Review integration guide: `SMS-SDK-Integration-Guide.md`
3. Check backend API specification: `Backend-API-Specification.md`

## Version Information

- **SMS SDK Version**: Latest (from AAR file)
- **Integration Date**: January 28, 2025
- **Minimum Android Version**: API 24 (Android 7.0)
- **Target Android Version**: API 36

---

**Note**: Remember to replace placeholder values in `SMSConfig.kt` with your actual API credentials and server URLs before deploying to production.
