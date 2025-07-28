#!/bin/bash

echo "🚀 Setting up SMS Local Server for Usage Tracker App"
echo "=================================================="

# Check if Node.js is installed
if ! command -v node &> /dev/null; then
    echo "❌ Node.js is not installed. Please install Node.js first:"
    echo "   Visit: https://nodejs.org/"
    exit 1
fi

echo "✅ Node.js found: $(node --version)"

# Navigate to local server directory
cd local-sms-server

# Install dependencies
echo ""
echo "📦 Installing dependencies..."
npm install

if [ $? -eq 0 ]; then
    echo "✅ Dependencies installed successfully"
else
    echo "❌ Failed to install dependencies"
    exit 1
fi

# Get local IP address
echo ""
echo "🌐 Network Configuration:"
echo "========================"

# For macOS/Linux
if command -v ifconfig &> /dev/null; then
    LOCAL_IP=$(ifconfig | grep -Eo 'inet (addr:)?([0-9]*\.){3}[0-9]*' | grep -Eo '([0-9]*\.){3}[0-9]*' | grep -v '127.0.0.1' | head -1)
    if [ ! -z "$LOCAL_IP" ]; then
        echo "📱 Your local IP address: $LOCAL_IP"
        echo "   For physical device testing, use: http://$LOCAL_IP:8080/api/v1/"
    fi
fi

echo "🖥️  For Android emulator, use: http://10.0.2.2:8080/api/v1/"
echo "🏠 For localhost testing, use: http://localhost:8080/api/v1/"

echo ""
echo "🎯 Next Steps:"
echo "=============="
echo "1. Start the server:"
echo "   cd local-sms-server"
echo "   npm start"
echo ""
echo "2. Test the server (in another terminal):"
echo "   cd local-sms-server"
echo "   npm test"
echo ""
echo "3. Update your Android app configuration if needed:"
echo "   Edit: app/src/main/java/ai/kany/labs/usagetracker/SMSConfig.kt"
echo "   Change BASE_URL to match your setup"
echo ""
echo "4. Build and test your Android app:"
echo "   ./gradlew assembleDebug"
echo "   adb install app/build/outputs/apk/debug/app-debug.apk"
echo ""
echo "📚 For detailed instructions, see: local-sms-server/README.md"
echo ""
echo "🎉 Setup complete! Happy coding!"
