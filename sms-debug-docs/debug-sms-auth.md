# SMS Authentication Debug Guide

## Current Issues:
1. "Authentication required for sync" error
2. No API calls reaching the server
3. SMS SDK not properly authenticating

## Debugging Steps:

### 1. Check Server Logs
When you run the app and click "Start SMS Collection", watch the server terminal for any incoming requests. The server now logs all headers and request bodies.

### 2. Test Server Endpoints Manually
```bash
# Test authentication endpoint
curl -X POST http://192.168.18.62:8080/api/v1/auth \
  -H "Content-Type: application/json" \
  -d '{"apiKey": "local-dev-key-123"}'

# Test alternative auth endpoints
curl -X POST http://192.168.18.62:8080/api/v1/authenticate \
  -H "Content-Type: application/json" \
  -d '{"apiKey": "local-dev-key-123"}'

curl -X POST http://192.168.18.62:8080/auth \
  -H "Content-Type: application/json" \
  -d '{"apiKey": "local-dev-key-123"}'
```

### 3. Check Android Logs
Look for these specific log messages:
```
SMSCollectionService: SDK Configuration - Base URL: http://192.168.18.62:8080/api/v1/
SMSCollectionService: SDK Configuration - API Key: local-dev-key-123
SMSCollectionService: Attempting to trigger authentication...
```

### 4. Potential SMS SDK Issues

The SMS SDK might be:
1. **Using different endpoint paths** - The SDK might expect `/authenticate` instead of `/auth`
2. **Using different authentication methods** - Headers vs body parameters
3. **Expecting different response format** - The SDK might expect specific JSON structure
4. **Network configuration issues** - Timeout or SSL issues

### 5. Server Enhancements Added:
- Enhanced logging with headers and request bodies
- Multiple authentication endpoints (`/auth`, `/authenticate`, `/api/v1/auth`)
- Authentication middleware for SMS endpoints
- Support for both body and header authentication

### 6. Next Steps:

1. **Deploy Updated Code**: Build and install the updated app
2. **Monitor Server Logs**: Watch the server terminal when testing
3. **Check Android Logs**: Use `adb logcat | grep -E "(SMSCollectionService|SMSSDK)"` to filter relevant logs
4. **Test Manual Sync**: Try the manual sync button and watch for server requests

### 7. If Still No Requests Reach Server:

The issue might be in the SMS SDK AAR file itself. Possible solutions:
1. **Check SMS SDK Source**: The SDK might have hardcoded endpoints or authentication methods
2. **Network Configuration**: The SDK might not be using the provided base URL correctly
3. **SSL/TLS Issues**: The SDK might require HTTPS endpoints
4. **Authentication Flow**: The SDK might expect a different authentication flow

### 8. Alternative Testing:

If the SMS SDK continues to have issues, we can:
1. Create a mock SMS SDK for testing
2. Modify the existing SMS SDK if source code is available
3. Use network monitoring tools to see what requests the SDK is actually making

## Expected Server Logs:
When the app works correctly, you should see:
```
[timestamp] POST /api/v1/auth
Headers: { ... }
Request Body: { "apiKey": "local-dev-key-123" }
Authentication request received

[timestamp] POST /api/v1/sms/batch
SMS endpoint middleware - checking authentication
SMS batch upload received
