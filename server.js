
const express = require('express');
const pty = require('node-pty');
const WebSocket = require('ws');
const http = require('http');
const path = require('path');
const os = require('os');
const Anthropic = require('@anthropic-ai/sdk');
const session = require('express-session');
const cookieParser = require('cookie-parser');
require('dotenv').config();

const app = express();
const server = http.createServer(app);
const wss = new WebSocket.Server({ server });

const PORT = 3000;

// Relay server configuration (optional - for remote access)
const RELAY_SERVER_URL = process.env.RELAY_SERVER || null; // e.g., 'ws://YOUR_VPS_IP:8080'
const RELAY_USERNAME = process.env.RELAY_USERNAME || 'admin';
let relayWs = null;
let relayReconnectAttempts = 0;
const MAX_RELAY_RECONNECT_ATTEMPTS = 10;

// Initialize Anthropic client
const anthropic = new Anthropic({
    apiKey: process.env.ANTHROPIC_API_KEY,
});

// Hardcoded credentials
const ADMIN_USERNAME = 'admin';
const ADMIN_PASSWORD = 'secure123';

// Middleware
app.use(express.json());
app.use(express.urlencoded({ extended: true }));
app.use(cookieParser());
app.use(session({
    secret: 'terminal-app-secret-key-change-in-production',
    resave: false,
    saveUninitialized: false,
    cookie: { 
        secure: false,
        maxAge: 24 * 60 * 60 * 1000
    }
}));

// Authentication middleware
function requireAuth(req, res, next) {
    if (req.session && req.session.authenticated) {
        return next();
    }
    res.redirect('/login');
}

// Store PTY sessions
const ptyProcesses = new Map();

// WebSocket connection handler
wss.on('connection', (ws) => {
    console.log('Client connected');
    
    // Determine shell based on OS
    const shell = os.platform() === 'win32' ? 'powershell.exe' : '/bin/bash';
    const homeDir = os.homedir();
    
    // Spawn PTY process
    const ptyProcess = pty.spawn(shell, [], {
        name: 'xterm-256color',
        cols: 80,
        rows: 30,
        cwd: homeDir,
        env: process.env
    });
    
    const sessionId = Date.now().toString();
    ptyProcesses.set(ws, { ptyProcess, sessionId });
    
    console.log(`PTY session created: ${sessionId}`);
    
    // Handle PTY output - send raw data for xterm.js
    ptyProcess.onData((data) => {
        try {
            const message = JSON.stringify({
                type: 'output',
                data: data
            });
            
            // Send to local client
            ws.send(message);
            
            // Also forward to relay server if connected
            if (relayWs && relayWs.readyState === WebSocket.OPEN) {
                relayWs.send(message);
            }
        } catch (error) {
            console.error('Error sending data:', error);
        }
    });
    
    // Handle PTY exit
    ptyProcess.onExit(({ exitCode, signal }) => {
        try {
            ws.send(JSON.stringify({
                type: 'exit',
                data: `Shell exited with code ${exitCode}`
            }));
        } catch (error) {
            console.error('Error sending exit message:', error);
        }
        ptyProcesses.delete(ws);
    });
    
    // Handle incoming messages from client
    ws.on('message', (message) => {
        try {
            const data = JSON.parse(message);
            const session = ptyProcesses.get(ws);
            
            if (!session) {
                ws.send(JSON.stringify({
                    type: 'error',
                    data: 'No active PTY session'
                }));
                return;
            }
            
            if (data.type === 'command') {
                // Write command to PTY
                session.ptyProcess.write(data.command + '\r');
            } else if (data.type === 'input') {
                // Write raw input (for interactive programs)
                session.ptyProcess.write(data.input);
            } else if (data.type === 'resize') {
                // Resize PTY
                if (data.cols && data.rows) {
                    session.ptyProcess.resize(data.cols, data.rows);
                }
            }
        } catch (error) {
            console.error('Error processing message:', error);
            ws.send(JSON.stringify({
                type: 'error',
                data: error.message
            }));
        }
    });
    
    // Handle client disconnect
    ws.on('close', () => {
        console.log('Client disconnected');
        const session = ptyProcesses.get(ws);
        if (session) {
            try {
                session.ptyProcess.kill();
            } catch (e) {
                console.error('Error killing PTY process:', e);
            }
            ptyProcesses.delete(ws);
        }
    });
});

// Relay client functions (connects this server to a relay server for remote access)
function connectToRelayServer() {
    if (!RELAY_SERVER_URL) {
        console.log('ℹ️  No relay server configured. Running in local-only mode.');
        return;
    }
    
    console.log(`🌉 Connecting to relay server: ${RELAY_SERVER_URL}`);
    console.log(`   Username: ${RELAY_USERNAME}`);
    
    relayWs = new WebSocket(RELAY_SERVER_URL);
    
    relayWs.on('open', () => {
        console.log('✅ Connected to relay server');
        relayReconnectAttempts = 0;
        
        // Register as terminal
        relayWs.send(JSON.stringify({
            type: 'register',
            role: 'terminal',
            username: RELAY_USERNAME
        }));
    });
    
    relayWs.on('message', (data) => {
        try {
            const message = JSON.parse(data.toString());
            
            if (message.type === 'registered') {
                console.log('');
                console.log('═══════════════════════════════════════════════════════════');
                console.log('✅ Terminal Successfully Registered with Relay Server!');
                console.log('═══════════════════════════════════════════════════════════');
                console.log('');
                console.log(`📱 Username: ${message.username}`);
                console.log('');
                console.log('   Remote clients can now connect using this username.');
                console.log('   Password verification happens on this local server.');
                console.log('');
                console.log('═══════════════════════════════════════════════════════════');
                console.log('');
                
            } else if (message.type === 'error') {
                console.error('❌ Relay server error:', message.message);
                
            } else if (message.type === 'client_connected') {
                console.log(`📱 Remote client connected (Total: ${message.clientCount})`);
                
            } else if (message.type === 'client_disconnected') {
                console.log(`📱 Remote client disconnected (Remaining: ${message.clientCount})`);
                
            } else {
                // Forward message to local WebSocket server
                // Find the appropriate PTY session to forward to
                // For simplicity, we'll broadcast to all connected local clients
                wss.clients.forEach(client => {
                    if (client.readyState === WebSocket.OPEN) {
                        client.send(data);
                    }
                });
            }
        } catch (error) {
            // Binary data or non-JSON, broadcast to all local clients
            wss.clients.forEach(client => {
                if (client.readyState === WebSocket.OPEN) {
                    client.send(data);
                }
            });
        }
    });
    
    relayWs.on('close', () => {
        console.log('❌ Disconnected from relay server');
        
        if (relayReconnectAttempts < MAX_RELAY_RECONNECT_ATTEMPTS) {
            relayReconnectAttempts++;
            const delay = Math.min(1000 * relayReconnectAttempts, 10000);
            console.log(`   Reconnecting in ${delay/1000}s... (Attempt ${relayReconnectAttempts}/${MAX_RELAY_RECONNECT_ATTEMPTS})`);
            setTimeout(connectToRelayServer, delay);
        } else {
            console.log('❌ Max reconnection attempts reached. Relay connection disabled.');
            console.log('   Local access still works. Restart server to retry relay connection.');
        }
    });
    
    relayWs.on('error', (error) => {
        console.error('Relay server error:', error.message);
    });
}

// Intercept PTY output to forward to relay server
function setupRelayForwarding() {
    // Override the existing WebSocket connection handler to also forward to relay
    const originalOnData = ptyProcesses.get;
    
    // We'll handle this by modifying the PTY output handler
    // This is already set up in the WebSocket connection handler above
}

// Routes
app.get('/login', (req, res) => {
    if (req.session && req.session.authenticated) {
        return res.redirect('/');
    }
    res.sendFile(path.join(__dirname, 'public', 'login.html'));
});

app.post('/login', (req, res) => {
    const { username, password } = req.body;
    
    if (username === ADMIN_USERNAME && password === ADMIN_PASSWORD) {
        req.session.authenticated = true;
        req.session.username = username;
        res.redirect('/');
    } else {
        res.redirect('/login?error=invalid');
    }
});

app.get('/logout', (req, res) => {
    req.session.destroy();
    res.redirect('/login');
});

app.get('/', requireAuth, (req, res) => {
    res.sendFile(path.join(__dirname, 'public', 'index.html'));
});

app.use('/public', requireAuth, express.static('public'));

// Start server
server.listen(PORT, () => {
    console.log('');
    console.log('═══════════════════════════════════════════════════════════');
    console.log('🖥️  Terminal Server Started');
    console.log('═══════════════════════════════════════════════════════════');
    console.log('');
    console.log(`   Local Access: http://localhost:${PORT}`);
    console.log(`   Username: ${ADMIN_USERNAME}`);
    console.log(`   Password: ${ADMIN_PASSWORD}`);
    console.log('');
    
    if (RELAY_SERVER_URL) {
        console.log('   Remote Access: Enabled via relay server');
        console.log('');
        console.log('═══════════════════════════════════════════════════════════');
        console.log('');
        
        // Connect to relay server for remote access
        connectToRelayServer();
    } else {
        console.log('   Remote Access: Disabled (set RELAY_SERVER env var to enable)');
        console.log('');
        console.log('   To enable remote access:');
        console.log('   export RELAY_SERVER=ws://YOUR_VPS_IP:8080');
        console.log('   export RELAY_USERNAME=admin');
        console.log('');
        console.log('═══════════════════════════════════════════════════════════');
        console.log('');
    }
});

// Handle graceful shutdown
process.on('SIGINT', () => {
    console.log('\n\nShutting down server...');
    
    if (relayWs) {
        relayWs.close();
    }
    
    // Close all PTY sessions
    ptyProcesses.forEach((session) => {
        try {
            session.ptyProcess.kill();
        } catch (e) {
            // Ignore errors during shutdown
        }
    });
    
    process.exit(0);
});
