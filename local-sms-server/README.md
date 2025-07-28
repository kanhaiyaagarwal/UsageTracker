# SMS Local Server

A local development server to receive SMS data from your Usage Tracker Android app.

## Setup Instructions

### 1. Install Dependencies

```bash
cd local-sms-server
npm install
```

### 2. Start the Server

```bash
npm start
```

Or for development with auto-restart:

```bash
npm run dev
```

The server will start on port 8080 and display:
```
🚀 SMS Local Server running on http://localhost:8080
📱 For Android emulator, use: http://10.0.2.2:8080
🌐 For physical device, use: http://[YOUR_IP]:8080
📁 SMS data will be saved to: ./data
```

### 3. Configure Your Android App

Your Android app is already configured to use the local server. The configuration in `SMSConfig.kt` has been updated to:

- **API Key**: `local-dev-key-123` (for local testing)
- **Base URL**: `http://10.0.2.2:8080/api/v1/` (for Android emulator)

### 4. For Physical Device Testing

If you're testing on a physical Android device instead of an emulator:

1. Find your computer's IP address:
   - **Windows**: `ipconfig` (look for IPv4 Address)
   - **Mac/Linux**: `ifconfig` or `ip addr show` (look for your network interface)

2. Update the `BASE_URL` in `app/src/main/java/ai/kany/labs/usagetracker/SMSConfig.kt`:
   ```kotlin
   const val BASE_URL = "http://192.168.1.100:8080/api/v1/"  // Replace with your IP
   ```

3. Make sure your phone and computer are on the same WiFi network.

## API Endpoints

The server implements the following endpoints that your SMS SDK expects:

### Authentication
- **POST** `/api/v1/auth`
- Accepts any API key for local development
- Returns a mock authentication token

### SMS Batch Upload
- **POST** `/api/v1/sms/batch`
- Receives SMS messages from your app
- Saves data to JSON files in the `data/` directory

### Configuration (Optional)
- **GET** `/api/v1/config`
- Returns configuration settings for the SMS SDK

### Health Check
- **GET** `/api/v1/health`
- Returns server status and uptime

### Data Management
- **GET** `/api/v1/batches` - List all saved SMS batches
- **GET** `/api/v1/batches/:filename` - Get specific batch data

## Data Storage

SMS data is saved as JSON files in the `data/` directory with the format:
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

## Testing the Setup

1. **Start the local server**:
   ```bash
   npm start
   ```

2. **Build and install your Android app**:
   ```bash
   cd ..  # Go back to the main project directory
   ./gradlew assembleDebug
   adb install app/build/outputs/apk/debug/app-debug.apk
   ```

3. **Test the connection**:
   - Open the Usage Tracker app
   - Grant necessary permissions (Usage Access + SMS permissions)
   - Tap "Start SMS Collection"
   - Check the server console for incoming requests

4. **Verify data reception**:
   - Check the `data/` directory for saved SMS batch files
   - Visit `http://localhost:8080/api/v1/batches` to see all batches
   - Monitor server logs for real-time activity

## Troubleshooting

### Connection Issues

1. **Emulator can't connect**:
   - Ensure you're using `10.0.2.2` instead of `localhost` or `127.0.0.1`
   - Check that the server is running on port 8080

2. **Physical device can't connect**:
   - Verify your computer's IP address
   - Ensure both devices are on the same WiFi network
   - Check firewall settings (port 8080 should be accessible)

3. **Authentication failures**:
   - The server accepts any API key for local development
   - Check the server logs for authentication requests

### No SMS Data Received

1. **Check app permissions**:
   - SMS permissions must be granted
   - Usage access permission must be granted

2. **Verify SMS filters**:
   - The app only collects SMS from whitelisted senders
   - Check `SMSConfig.kt` filters match your SMS senders

3. **Check server logs**:
   - Look for incoming POST requests to `/api/v1/sms/batch`
   - Verify the request body contains SMS data

### Server Issues

1. **Port already in use**:
   ```bash
   # Kill process using port 8080
   lsof -ti:8080 | xargs kill -9
   ```

2. **Dependencies not installed**:
   ```bash
   rm -rf node_modules package-lock.json
   npm install
   ```

## Development Notes

- The server logs all incoming requests and SMS data for debugging
- SMS data is automatically saved to JSON files for inspection
- CORS is enabled for cross-origin requests
- The server accepts requests from any origin for local development

## Security Note

This server is designed for local development only. It:
- Accepts any API key
- Has no authentication beyond basic API key check
- Logs sensitive data to console
- Should NOT be used in production environments
