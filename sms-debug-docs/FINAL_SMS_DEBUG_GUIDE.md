# Final SMS Authentication Debug Guide

## Current Status: ✅ READY FOR TESTING

The app has been updated with comprehensive debugging and authentication fixes. Here's what's been implemented:

## Key Issues Identified:
1. **SMS SDK Authentication Failure**: SDK shows "No auth token available" and "Authentication required for sync"
2. **No Network Requests**: No requests are reaching the server from the SMS SDK
3. **SQLite Constraint Error**: Database error when updating sync status

## Fixes Implemented:

### 1. Server Enhancements (`local-sms-server/server.js`):
- **Comprehensive Logging**: All requests now log headers, body, and path
- **Multiple Auth Endpoints**: Added `/auth`, `/authenticate`, `/api/v1/auth`
- **Catch-All Handler**: Logs any unhandled requests to identify what the SDK is trying to access
- **Flexible Authentication**: Accepts API keys in body or headers

### 2. Android App Fixes:

#### SMSConfig.kt:
- **URL Format Fix**: Removed trailing slash from BASE_URL (now `http://192.168.18.62:8080/api/v1`)
- **Alternative URLs**: Added comments with different URL formats to try

#### SMSCollectionService.kt:
- **Enhanced Debugging**: Added detailed logging for all operations
- **Force Authentication Method**: New `forceAuthentication()` method to manually trigger auth
- **Improved Manual Sync**: Better error handling and logging
- **Network Connectivity**: Modern Android API for network checks

#### MainActivity.kt:
- **Force Auth Button**: New purple button to manually trigger authentication
- **Better Error Display**: Enhanced status updates and error messages

#### UsageTrackerApplication.kt:
- **Network Config Logging**: Logs the base URL being used during initialization

## Testing Instructions:

### 1. Deploy Updated App:
```bash
./gradlew :app:assembleDebug
# Install the APK on your device
```

### 2. Monitor Server Terminal:
Watch for these logs when testing:
```
🔍 UNHANDLED REQUEST: [METHOD] [PATH]
Headers: { ... }
Body: { ... }
```

### 3. Test Sequence:
1. **Start SMS Collection**: Click the green "Start SMS Collection" button
2. **Force Authentication**: Click the purple "Force Auth" button
3. **Manual Sync**: Click the orange "Manual Sync" button
4. **Check Logs**: Monitor both server terminal and Android logs

### 4. Android Logs to Watch:
```bash
adb logcat | grep -E "(SMSCollectionService|UsageTrackerApp|SMSSDK)"
```

Look for:
- `Creating network config with base URL: http://192.168.18.62:8080/api/v1`
- `Force authentication requested`
- `Manual sync requested`
- Any SMSSDK network-related logs

### 5. Expected Server Behavior:
If the SMS SDK is working correctly, you should see requests like:
```
[timestamp] POST /api/v1/auth
Headers: { "content-type": "application/json", ... }
Request Body: { "apiKey": "local-dev-key-123" }
```

## Debugging Scenarios:

### Scenario A: Still No Server Requests
**Cause**: SMS SDK internal issue or network configuration problem
**Next Steps**:
1. Try different BASE_URL formats in SMSConfig.kt
2. Check if SMS SDK requires HTTPS instead of HTTP
3. Examine SMS SDK source code (if available)

### Scenario B: Server Receives Unknown Endpoints
**Cause**: SMS SDK using different endpoint paths
**Solution**: The catch-all handler will log these, then add specific endpoints

### Scenario C: Authentication Requests Reach Server But Fail
**Cause**: SMS SDK expects different response format
**Solution**: Modify server response format based on SDK requirements

## Alternative URL Formats to Try:

If current format doesn't work, try these in SMSConfig.kt:
```kotlin
// Current (no trailing slash)
const val BASE_URL = "http://192.168.18.62:8080/api/v1"

// With trailing slash
const val BASE_URL = "http://192.168.18.62:8080/api/v1/"

// Root with trailing slash
const val BASE_URL = "http://192.168.18.62:8080/"

// Root without trailing slash
const val BASE_URL = "http://192.168.18.62:8080"
```

## Server Status: ✅ RUNNING
- Health check: `curl http://192.168.18.62:8080/api/v1/health`
- Auth test: `curl -X POST http://192.168.18.62:8080/api/v1/auth -H "Content-Type: application/json" -d '{"apiKey": "local-dev-key-123"}'`

## Next Steps:
1. Install updated app
2. Test all three buttons (Start Collection, Force Auth, Manual Sync)
3. Monitor server terminal for any incoming requests
4. Share server logs and Android logs for further debugging

The comprehensive logging will help us identify exactly what the SMS SDK is trying to do and why authentication is failing.
