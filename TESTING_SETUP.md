# Testing the Vision API Integration

## Quick Test with Mock Server

Since you don't have the actual vision API server running, here are options to test the integration:

### Option 1: Simple Python Mock Server

Create a simple mock server to test the integration:

```python
# mock_server.py
from flask import Flask, request, jsonify
import uuid

app = Flask(__name__)

@app.route('/ai/v1/vision/analyze-image-upload', methods=['POST'])
def analyze_image_upload():
    # Mock response matching the expected API format
    response = {
        "success": True,
        "conversation_id": f"conv_{uuid.uuid4().hex[:8]}",
        "conversation_starter": "I can see an object in your image! Let me help you learn more about it. What would you like to know?",
        "suggested_questions": [
            {"question_id": "q1", "question": "What is this object used for?", "category": "functionality"},
            {"question_id": "q2", "question": "Where can I buy this?", "category": "shopping"},
            {"question_id": "q3", "question": "How do I maintain this?", "category": "maintenance"}
        ],
        "data_completeness": 0.2,
        "next_action": "continue_conversation"
    }
    return jsonify(response)

@app.route('/ai/v1/conversation/send-message', methods=['POST'])
def send_message():
    data = request.json
    response = {
        "success": True,
        "ai_response": f"Thanks for your message: '{data.get('message')}'. This is a mock response to test the conversation flow!",
        "suggested_questions": [
            {"question_id": "q4", "question": "Tell me more details", "category": "general"},
            {"question_id": "q5", "question": "How much does this cost?", "category": "pricing"}
        ],
        "data_completeness": 0.4,
        "conversation_complete": False
    }
    return jsonify(response)

@app.route('/ai/v1/conversation/<conversation_id>/end', methods=['POST'])
def end_conversation(conversation_id):
    response = {
        "success": True,
        "message": "Conversation ended successfully!",
        "final_summary": {
            "appliance_profile": {
                "brand": "Unknown",
                "model": "Detected Object",
                "category": "General"
            }
        }
    }
    return jsonify(response)

if __name__ == '__main__':
    print("Starting mock Vision API server on http://localhost:8000")
    print("Endpoints available:")
    print("- POST /ai/v1/vision/analyze-image-upload")
    print("- POST /ai/v1/conversation/send-message")
    print("- POST /ai/v1/conversation/<id>/end")
    app.run(host='0.0.0.0', port=8000, debug=True)
```

**To run:**
```bash
pip install flask
python mock_server.py
```

### Option 2: Update API URL for Production Server

If you have a production/staging server, update the URL in:
`app/src/main/java/ai/kany/labs/usagetracker/config/ApiConfig.kt`

```kotlin
const val BASE_URL = "https://your-actual-api-server.com/"
```

### Option 3: Test with Offline Mode

The app includes fallback logic. If the API fails, it should:
1. Show error message
2. Still save object to local collection
3. Continue working offline

## Testing Checklist

### ✅ **What's Working:**
- Object detection with ML Kit
- Database migrations (saw v2→v3 upgrade in logs)
- Network security config allows localhost
- HTTP client properly configured
- Local collection backup working

### 🧪 **To Test:**
1. **Start mock server** (Option 1 above)
2. **Detect object** in app
3. **Tap detected object**
4. **Verify conversation starts** (should open ConversationActivity)
5. **Send test messages**
6. **Test end conversation**

### 📱 **Expected Flow:**
1. Object tap → API call to analyze-image-upload
2. Success → ConversationActivity opens with starter message
3. User can type messages → API calls to send-message
4. User can end conversation → API call to end conversation

The integration is complete and ready to test! 🚀