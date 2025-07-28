const express = require('express');
const cors = require('cors');
const fs = require('fs');
const path = require('path');

const app = express();
const PORT = 8080;

// Middleware
app.use(cors());
app.use(express.json({ limit: '10mb' }));
app.use(express.urlencoded({ extended: true }));

// Create data directory if it doesn't exist
const dataDir = path.join(__dirname, 'data');
if (!fs.existsSync(dataDir)) {
    fs.mkdirSync(dataDir);
}

// Logging middleware
app.use((req, res, next) => {
    const timestamp = new Date().toISOString();
    console.log(`[${timestamp}] ${req.method} ${req.path}`);
    console.log('Headers:', JSON.stringify(req.headers, null, 2));
    if (req.body && Object.keys(req.body).length > 0) {
        console.log('Request Body:', JSON.stringify(req.body, null, 2));
    }
    next();
});

// Authentication endpoint
app.post('/api/v1/auth', (req, res) => {
    console.log('Authentication request received at /api/v1/auth');
    
    // For local development, accept any API key
    const { apiKey } = req.body;
    
    if (apiKey) {
        res.json({
            success: true,
            token: 'local-dev-token-' + Date.now(),
            message: 'Authentication successful',
            expiresIn: 3600
        });
    } else {
        res.status(400).json({
            success: false,
            error: 'API key required'
        });
    }
});

// SMS SDK specific authentication endpoint
app.post('/api/v1/auth/authenticate', (req, res) => {
    console.log('SMS SDK authentication request received at /api/v1/auth/authenticate');
    
    // For local development, accept any API key
    const { apiKey } = req.body;
    
    if (apiKey) {
        res.json({
            success: true,
            token: 'local-dev-token-' + Date.now(),
            message: 'Authentication successful',
            expiresIn: 3600
        });
    } else {
        res.status(400).json({
            success: false,
            error: 'API key required'
        });
    }
});

// Alternative authentication endpoints that SMS SDK might use
app.post('/api/v1/authenticate', (req, res) => {
    console.log('Alternative authentication endpoint called');
    const { apiKey, api_key } = req.body;
    const key = apiKey || api_key;
    
    if (key) {
        res.json({
            success: true,
            token: 'local-dev-token-' + Date.now(),
            message: 'Authentication successful',
            expiresIn: 3600
        });
    } else {
        res.status(400).json({
            success: false,
            error: 'API key required'
        });
    }
});

app.post('/auth', (req, res) => {
    console.log('Root auth endpoint called');
    const { apiKey, api_key } = req.body;
    const key = apiKey || api_key;
    
    if (key) {
        res.json({
            success: true,
            token: 'local-dev-token-' + Date.now(),
            message: 'Authentication successful',
            expiresIn: 3600
        });
    } else {
        res.status(400).json({
            success: false,
            error: 'API key required'
        });
    }
});

// Handle authentication with headers
app.use('/api/v1/sms', (req, res, next) => {
    console.log('SMS endpoint middleware - checking authentication');
    const authHeader = req.headers.authorization;
    const apiKey = req.headers['x-api-key'] || req.body.apiKey;
    
    console.log('Auth header:', authHeader);
    console.log('API Key:', apiKey);
    
    // For local development, accept any authentication
    next();
});

// SMS batch upload endpoint
app.post('/api/v1/sms/batch', (req, res) => {
    console.log('SMS batch upload received');
    
    try {
        const { messages, metadata } = req.body;
        
        if (!messages || !Array.isArray(messages)) {
            return res.status(400).json({
                success: false,
                error: 'Messages array is required'
            });
        }
        
        // Save the SMS data to a file
        const timestamp = new Date().toISOString().replace(/[:.]/g, '-');
        const filename = `sms-batch-${timestamp}.json`;
        const filepath = path.join(dataDir, filename);
        
        const batchData = {
            timestamp: new Date().toISOString(),
            messageCount: messages.length,
            metadata: metadata || {},
            messages: messages
        };
        
        fs.writeFileSync(filepath, JSON.stringify(batchData, null, 2));
        
        console.log(`Saved ${messages.length} SMS messages to ${filename}`);
        
        // Log some sample messages for debugging
        messages.slice(0, 3).forEach((msg, index) => {
            console.log(`Sample Message ${index + 1}:`, {
                sender: msg.sender,
                content: msg.content?.substring(0, 100) + '...',
                timestamp: msg.timestamp
            });
        });
        
        res.json({
            success: true,
            processed: messages.length,
            batchId: timestamp,
            message: `Successfully processed ${messages.length} SMS messages`
        });
        
    } catch (error) {
        console.error('Error processing SMS batch:', error);
        res.status(500).json({
            success: false,
            error: 'Internal server error',
            details: error.message
        });
    }
});

// Configuration endpoint (optional)
app.get('/api/v1/config', (req, res) => {
    console.log('Configuration request received');
    
    res.json({
        success: true,
        filterConfig: {
            whitelistMode: true,
            senderFilters: {
                allowedSenders: ["HDFC", "ICICI", "SBI", "AXIS", "KOTAK", "PAYTM", "GPAY", "PHONEPE"],
                blockedSenders: ["PROMO", "OFFER", "DEAL"],
                includeFinancialSenders: true,
                senderPatterns: ["^[A-Z]{2}-[A-Z]{4,6}$", "^[A-Z]{3,6}BANK$"]
            },
            contentFilters: {
                includeKeywords: ["debited", "credited", "balance", "transaction", "payment"],
                excludeKeywords: ["OTP", "verification", "verify", "code"],
                minimumLength: 20,
                includeAmountPattern: true,
                excludePromotional: true
            }
        },
        syncStrategy: {
            mode: "ADAPTIVE",
            batchSize: 15,
            uploadIntervalHours: 2,
            realtimeThreshold: 8,
            maxRetryAttempts: 3
        },
        historicalConfig: {
            enableHistoricalSync: true,
            maxHistoricalDays: 90,
            historicalBatchSize: 50,
            processingIntervalHours: 24
        },
        privacySettings: {
            enablePiiSanitization: true,
            hashSenderNumbers: true,
            excludePersonalMessages: true,
            dataRetentionDays: 30,
            enableEncryption: true
        },
        networkConfig: {
            baseUrl: "http://192.168.18.62:8080/api/v1/",
            enableLogging: true,
            connectTimeoutSeconds: 30,
            readTimeoutSeconds: 30,
            writeTimeoutSeconds: 30
        }
    });
});

// Health check endpoint
app.get('/api/v1/health', (req, res) => {
    res.json({
        success: true,
        status: 'healthy',
        timestamp: new Date().toISOString(),
        uptime: process.uptime()
    });
});

// List saved SMS batches
app.get('/api/v1/batches', (req, res) => {
    try {
        const files = fs.readdirSync(dataDir)
            .filter(file => file.startsWith('sms-batch-') && file.endsWith('.json'))
            .map(file => {
                const filepath = path.join(dataDir, file);
                const stats = fs.statSync(filepath);
                const data = JSON.parse(fs.readFileSync(filepath, 'utf8'));
                
                return {
                    filename: file,
                    timestamp: data.timestamp,
                    messageCount: data.messageCount,
                    size: stats.size,
                    created: stats.birthtime
                };
            })
            .sort((a, b) => new Date(b.created) - new Date(a.created));
        
        res.json({
            success: true,
            batches: files,
            totalBatches: files.length
        });
    } catch (error) {
        res.status(500).json({
            success: false,
            error: error.message
        });
    }
});

// Get specific batch data
app.get('/api/v1/batches/:filename', (req, res) => {
    try {
        const filename = req.params.filename;
        const filepath = path.join(dataDir, filename);
        
        if (!fs.existsSync(filepath)) {
            return res.status(404).json({
                success: false,
                error: 'Batch not found'
            });
        }
        
        const data = JSON.parse(fs.readFileSync(filepath, 'utf8'));
        res.json({
            success: true,
            data: data
        });
    } catch (error) {
        res.status(500).json({
            success: false,
            error: error.message
        });
    }
});

// Error handling middleware
app.use((error, req, res, next) => {
    console.error('Server error:', error);
    res.status(500).json({
        success: false,
        error: 'Internal server error',
        details: error.message
    });
});


// Catch-all endpoint to log any unhandled requests
app.use('*', (req, res) => {
    console.log(`🔍 UNHANDLED REQUEST: ${req.method} ${req.originalUrl}`);
    console.log('Headers:', JSON.stringify(req.headers, null, 2));
    if (req.body && Object.keys(req.body).length > 0) {
        console.log('Body:', JSON.stringify(req.body, null, 2));
    }
    
    // Try to respond with a generic success for any POST request
    if (req.method === 'POST') {
        res.json({
            success: true,
            message: 'Request received',
            endpoint: req.originalUrl,
            method: req.method
        });
    } else {
        res.status(404).json({
            success: false,
            error: 'Endpoint not found',
            path: req.originalUrl,
            method: req.method
        });
    }
});

// Start server
app.listen(PORT, '0.0.0.0', () => {
    console.log(`🚀 SMS Local Server running on http://localhost:${PORT}`);
    console.log(`📱 For Android emulator, use: http://10.0.2.2:${PORT}`);
    console.log(`🌐 For physical device, use: http://[YOUR_IP]:${PORT}`);
    console.log(`📁 SMS data will be saved to: ${dataDir}`);
    console.log('\nAvailable endpoints:');
    console.log(`  POST /api/v1/auth - Authentication`);
    console.log(`  POST /api/v1/sms/batch - SMS batch upload`);
    console.log(`  GET  /api/v1/config - Configuration`);
    console.log(`  GET  /api/v1/health - Health check`);
    console.log(`  GET  /api/v1/batches - List saved batches`);
    console.log(`  GET  /api/v1/batches/:filename - Get specific batch`);
    console.log(`  * - Catch-all for debugging unknown endpoints`);
});
