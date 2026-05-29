/**
 * Relay Client - Connects your local terminal to the relay server
 * 
 * Run this on your local computer alongside your terminal server
 * It creates a bridge between your local server and the remote relay server
 */

const WebSocket = require('ws');

// Configuration
const RELAY_SERVER_URL = process.env.RELAY_SERVER || 'ws://https://remote-relay-service.vercel.app:8080';
const LOCAL_SERVER_URL = 'ws://localhost:3000';
const TERMINAL_ID = process.env.TERMINAL_ID || `terminal-${Date.now()}`;
const SECRET_KEY = process.env.SECRET_KEY || null; // Optional: use your own key

let relayWs = null;
let localWs = null;
let reconnectAttempts = 0;
const MAX_RECONNECT_ATTEMPTS = 10;
let registeredSecretKey = null; // Store the secret key from server

console.log('🌉 Terminal Relay Client');
console.log('========================');
console.log(`Relay Server: ${RELAY_SERVER_URL}`);
console.log(`Local Server: ${LOCAL_SERVER_URL}`);
console.log(`Terminal ID: ${TERMINAL_ID}`);
if (SECRET_KEY) {
    console.log(`Using custom secret key: ${SECRET_KEY}`);
}
console.log('');

function connectToRelay() {
    console.log(`Connecting to relay server...`);
    
    relayWs = new WebSocket(RELAY_SERVER_URL);
    
    relayWs.on('open', () => {
        console.log('✅ Connected to relay server');
        reconnectAttempts = 0;
        
        // Register as terminal with optional secret key
        const registerMsg = {
            type: 'register',
            role: 'terminal',
            terminalId: TERMINAL_ID
        };
        
        // Include secret key if provided, otherwise server generates one
        if (SECRET_KEY) {
            registerMsg.secretKey = SECRET_KEY;
        }
        
        relayWs.send(JSON.stringify(registerMsg));
    });
    
    relayWs.on('message', (data) => {
        try {
            const message = JSON.parse(data.toString());
            
            if (message.type === 'registered') {
                registeredSecretKey = message.secretKey;
                
                console.log('');
                console.log('═══════════════════════════════════════════════════════════');
                console.log('✅ Terminal Successfully Registered!');
                console.log('═══════════════════════════════════════════════════════════');
                console.log('');
                console.log(`📱 Terminal ID: ${message.terminalId}`);
                console.log(`🔑 Secret Key:  ${registeredSecretKey}`);
                console.log('');
                console.log('⚠️  IMPORTANT: Save both values! Clients need them to connect.');
                console.log('');
                console.log('Share these with your Android app/clients:');
                console.log(`  Terminal ID: ${message.terminalId}`);
                console.log(`  Secret Key:  ${registeredSecretKey}`);
                console.log('');
                console.log('═══════════════════════════════════════════════════════════');
                console.log('');
                
                // Now connect to local terminal server
                connectToLocalServer();
                
            } else if (message.type === 'client_connected') {
                console.log(`📱 Client connected (Total: ${message.clientCount})`);
                
            } else if (message.type === 'client_disconnected') {
                console.log(`📱 Client disconnected (Remaining: ${message.clientCount})`);
                
            } else {
                // Forward message to local terminal server
                if (localWs && localWs.readyState === WebSocket.OPEN) {
                    localWs.send(data);
                }
            }
        } catch (error) {
            // Binary data or non-JSON, forward as-is
            if (localWs && localWs.readyState === WebSocket.OPEN) {
                localWs.send(data);
            }
        }
    });
    
    relayWs.on('close', () => {
        console.log('❌ Disconnected from relay server');
        
        if (reconnectAttempts < MAX_RECONNECT_ATTEMPTS) {
            reconnectAttempts++;
            const delay = Math.min(1000 * reconnectAttempts, 10000);
            console.log(`Reconnecting in ${delay/1000}s... (Attempt ${reconnectAttempts}/${MAX_RECONNECT_ATTEMPTS})`);
            setTimeout(connectToRelay, delay);
        } else {
            console.log('❌ Max reconnection attempts reached. Please restart the client.');
            process.exit(1);
        }
    });
    
    relayWs.on('error', (error) => {
        console.error('Relay server error:', error.message);
    });
}

function connectToLocalServer() {
    console.log('Connecting to local terminal server...');
    
    localWs = new WebSocket(LOCAL_SERVER_URL);
    
    localWs.on('open', () => {
        console.log('✅ Connected to local terminal server');
        console.log('');
        console.log('🚀 Bridge is ready! Clients can now connect remotely.');
        console.log('');
    });
    
    localWs.on('message', (data) => {
        // Forward all messages from local server to relay server
        if (relayWs && relayWs.readyState === WebSocket.OPEN) {
            relayWs.send(data);
        }
    });
    
    localWs.on('close', () => {
        console.log('❌ Disconnected from local terminal server');
        console.log('Waiting for local server to restart...');
        
        // Try to reconnect to local server
        setTimeout(connectToLocalServer, 2000);
    });
    
    localWs.on('error', (error) => {
        console.error('Local server error:', error.message);
    });
}

// Handle graceful shutdown
process.on('SIGINT', () => {
    console.log('\n\nShutting down relay client...');
    
    if (relayWs) {
        relayWs.close();
    }
    
    if (localWs) {
        localWs.close();
    }
    
    process.exit(0);
});

// Start connection
connectToRelay();
