const axios = require('axios');

const BASE_URL = 'http://localhost:8080/api/v1';

// Test data
const testSMSData = {
    messages: [
        {
            sender: "HDFC",
            content: "Your account XXXXXX1234 has been debited with Rs.500.00 on 28-Jan-25. Available balance: Rs.15,000.00",
            timestamp: new Date().toISOString(),
            messageId: "test-msg-1"
        },
        {
            sender: "PAYTM",
            content: "Rs.200 credited to your Paytm Wallet. Transaction ID: T123456789. Balance: Rs.1,200",
            timestamp: new Date().toISOString(),
            messageId: "test-msg-2"
        },
        {
            sender: "GPAY",
            content: "You paid Rs.150 to Zomato using Google Pay. UPI Ref: 123456789012",
            timestamp: new Date().toISOString(),
            messageId: "test-msg-3"
        }
    ],
    metadata: {
        deviceId: "test-device",
        appVersion: "1.0.0",
        batchId: "test-batch-" + Date.now()
    }
};

async function testServer() {
    console.log('🧪 Testing SMS Local Server...\n');

    try {
        // Test 1: Health Check
        console.log('1. Testing health check...');
        const healthResponse = await axios.get(`${BASE_URL}/health`);
        console.log('✅ Health check passed:', healthResponse.data.status);

        // Test 2: Authentication
        console.log('\n2. Testing authentication...');
        const authResponse = await axios.post(`${BASE_URL}/auth`, {
            apiKey: 'local-dev-key-123'
        });
        console.log('✅ Authentication passed:', authResponse.data.message);

        // Test 3: SMS Batch Upload
        console.log('\n3. Testing SMS batch upload...');
        const smsResponse = await axios.post(`${BASE_URL}/sms/batch`, testSMSData);
        console.log('✅ SMS batch upload passed:', smsResponse.data.message);
        console.log('   Processed messages:', smsResponse.data.processed);

        // Test 4: Configuration
        console.log('\n4. Testing configuration endpoint...');
        const configResponse = await axios.get(`${BASE_URL}/config`);
        console.log('✅ Configuration passed:', configResponse.data.config);

        // Test 5: List Batches
        console.log('\n5. Testing batch listing...');
        const batchesResponse = await axios.get(`${BASE_URL}/batches`);
        console.log('✅ Batch listing passed. Total batches:', batchesResponse.data.totalBatches);

        console.log('\n🎉 All tests passed! Your local server is working correctly.');
        console.log('\n📁 Check the data/ directory for saved SMS files.');

    } catch (error) {
        console.error('❌ Test failed:', error.message);
        if (error.response) {
            console.error('   Status:', error.response.status);
            console.error('   Data:', error.response.data);
        }
        console.log('\n💡 Make sure the server is running: npm start');
    }
}

// Run tests
testServer();
