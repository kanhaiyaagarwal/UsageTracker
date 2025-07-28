# SMS SDK Local Server Configuration

Your SMS SDK has been successfully configured to push data to a locally hosted server instead of the remote backend. Here's what has been set up:

## What Was Changed

### 1. Android App Configuration (`SMSConfig.kt`)
- **API Key**: Changed to `local-dev-key-123` for local testing
- **Base URL**: Updated to `http://10.0.2.2:8080/api/v1/` (Android emulator localhost mapping)
- **Alternative URL**: Commented option for physical device testing

### 2. Local Server Created (`local-sms-server/`)
A complete Node.js server that implements all the endpoints your SMS SDK expects:

**Files Created:**
- `server.js` - Main server implementation
- `package.json` - Node.js dependencies and scripts
- `README.md` - Detailed setup and usage instructions
- `test-server.js` - Test script to verify server functionality

**Setup Script:**
- `setup-local-server.sh` - Automated setup script

## Quick Start Guide

### 1. Set Up the Local Server

```bash
# Run the automated setup
./setup-local-server.sh
```

Or manually:
```bash
cd local-sms-server
npm install
npm start
```

### 2. Test the Server

```bash
cd local-sms-server
npm test
```

### 3. Configure for Your Device Type

**For Android Emulator (Default):**
- No changes needed
- Uses `http://10.0.2.2:8080/api/v1/`

**For Physical Android Device:**
1. Find your computer's IP address
2. Update `SMSConfig.kt`:
   ```kotlin
   const val BASE_URL = "http://192.168.1.100:8080/api/v1/"  // Replace with your IP
   ```

### 4. Build and Test Your App

```bash
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

## How It Works

### Data Flow
1. **SMS Collection**: Your Android app collects SMS messages based on configured filters
2. **Local Processing**: Messages are processed and batched according to your settings
3. **Local Upload**: Instead of sending to a remote server, data is sent to your local server
4. **Data Storage**: The local server saves all SMS data as JSON files in the `data/` directory

### API Endpoints Implemented
- `POST /api/v1/auth` - Authentication (accepts any API key for local testing)
- `POST /api/v1/sms/batch` - Receives SMS data batches from your app
- `GET /api/v1/config` - Returns configuration settings
- `GET /api/v1/health` - Server health check
- `GET /api/v1/batches` - Lists all saved SMS batches
- `GET /api/v1/batches/:filename` - Retrieves specific batch data

### Data Storage Format
SMS data is saved as JSON files in `local-sms-server/data/`:
```
data/
├── sms-batch-2025-01-28T16-30-45-123Z.json
├── sms-batch-2025-01-28T16-32-15-456Z.json
└── ...
```

Each file contains:
```json
{
  "timestamp": "2025-01-28T16:30:45.123Z",
  "messageCount": 15,
  "metadata": {},
  "messages": [
    {
      "sender": "HDFC",
      "content": "Your account has been debited...",
      "timestamp": "2025-01-28T16:30:00.000Z"
    }
  ]
}
```

## Testing Your Setup

### 1. Start the Local Server
```bash
cd local-sms-server
npm start
```

You should see:
```
🚀 SMS Local Server running on http://localhost:8080
📱 For Android emulator, use: http://10.0.2.2:8080
🌐 For physical device, use: http://[YOUR_IP]:8080
📁 SMS data will be saved to: ./data
```

### 2. Test Server Endpoints
```bash
cd local-sms-server
npm test
```

### 3. Test with Your Android App
1. Install the app on your device/emulator
2. Grant SMS and Usage Access permissions
3. Start SMS collection in the app
4. Check server console for incoming requests
5. Verify data files are created in `local-sms-server/data/`

## Monitoring and Debugging

### Server Logs
The server logs all incoming requests and SMS data:
```
[2025-01-28T16:30:45.123Z] POST /api/v1/auth
Authentication request received
[2025-01-28T16:30:46.456Z] POST /api/v1/sms/batch
SMS batch upload received
Saved 15 SMS messages to sms-batch-2025-01-28T16-30-46-456Z.json
```

### Android App Logs
Check Android logs for SMS SDK activity:
```bash
adb logcat | grep -E "(UsageTracker|SMS)"
```

### Data Inspection
- Browse to `http://localhost:8080/api/v1/batches` to see all saved batches
- Check individual files in `local-sms-server/data/` directory
- Use the test script to verify server functionality

## Network Configuration

### Android Emulator
- Uses `10.0.2.2` to access host machine's localhost
- No additional network configuration needed

### Physical Device
- Device and computer must be on the same WiFi network
- Use your computer's actual IP address in the configuration
- Ensure firewall allows connections on port 8080

### Finding Your IP Address
**macOS/Linux:**
```bash
ifconfig | grep "inet " | grep -v 127.0.0.1
```

**Windows:**
```cmd
ipconfig | findstr "IPv4"
```

## Security Notes

⚠️ **This setup is for local development only:**
- Accepts any API key for authentication
- Logs sensitive SMS data to console
- No encryption or security measures
- Should NOT be used in production

## Troubleshooting

### Common Issues

1. **Server won't start**
   - Check if port 8080 is already in use
   - Ensure Node.js is installed
   - Run `npm install` in the local-sms-server directory

2. **App can't connect to server**
   - Verify the BASE_URL in SMSConfig.kt
   - Check that server is running
   - For physical devices, ensure same WiFi network

3. **No SMS data received**
   - Check SMS permissions in the app
   - Verify SMS filters match your message senders
   - Check server logs for incoming requests

4. **Authentication failures**
   - Server accepts any API key for local testing
   - Check server logs for authentication requests

### Getting Help
- Check `local-sms-server/README.md` for detailed instructions
- Review server logs for error messages
- Use the test script to verify server functionality
- Check Android logs for SMS SDK activity

## Reverting to Remote Server

To switch back to a remote server:
1. Update `SMSConfig.kt`:
   ```kotlin
   const val API_KEY = "your-production-api-key"
   const val BASE_URL = "https://your-api-server.com/api/v1/"
   ```
2. Rebuild and reinstall the app

---

Your SMS SDK is now configured to work with a local server for development and testing. The local server will capture and store all SMS data, allowing you to inspect and analyze the data your app collects.
