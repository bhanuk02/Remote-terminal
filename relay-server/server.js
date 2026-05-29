/**
 * Relay/Bridge Server
 * 
 * Deploy this on a VPS/cloud server with public IP
 * This server acts as a bridge between your local terminal and remote clients
 * 
 * Architecture:
 * Local Terminal → WebSocket → Relay Server → WebSocket → Android App
 */

const express = require('express');
const http = require('http');
const WebSocket = require('ws');

const app = express();
const server = http.createServer(app);

// Create WebSocket server with noServer option for manual upgrade handling
const wss = new WebSocket.Server({ noServer: true });

const PORT = process.env.PORT || 8080;

// Handle WebSocket upgrade manually
server.on('upgrade', (request, socket, head) => {
    console.log('WebSocket upgrade request received');
    wss.handleUpgrade(request, socket, head, (ws) => {
        wss.emit('connection', ws, request);
    });
});

// Store connections with authentication
const terminals = new Map(); // terminalId -> { ws: WebSocket, secretKey: string }
const clients = new Map();   // terminalId -> Set<WebSocket> (from apps/browsers)

// Generate unique terminal IDs
function generateTerminalId() {
    return Math.random().toString(36).substring(2, 15);
}

// Generate secure random key for terminal registration
function generateSecretKey() {
    return require('crypto').randomBytes(32).toString('hex');
}

wss.on('connection', (ws, req) => {
    console.log('New connection from:', req.socket.remoteAddress);
    
    let terminalId = null;
    let connectionType = null; // 'terminal' or 'client'
    
    ws.on('message', (data) => {
        try {
            const message = JSON.parse(data.toString());
            
            // Handle registration
            if (message.type === 'register') {
                connectionType = message.role; // 'terminal' or 'client'
                
                if (connectionType === 'terminal') {
                    // Local terminal server connecting with secret key
                    terminalId = message.terminalId || generateTerminalId();
                    const secretKey = message.secretKey || generateSecretKey();
                    
                    terminals.set(terminalId, {
                        ws: ws,
                        secretKey: secretKey
                    });
                    
                    if (!clients.has(terminalId)) {
                        clients.set(terminalId, new Set());
                    }
                    
                    ws.send(JSON.stringify({
                        type: 'registered',
                        terminalId: terminalId,
                        secretKey: secretKey,  // Send back to terminal (save this!)
                        role: 'terminal'
                    }));
                    
                    console.log(`✅ Terminal registered: ${terminalId}`);
                    console.log(`🔑 Secret Key: ${secretKey}`);
                    
                } else if (connectionType === 'client') {
                    // Client (app/browser) connecting with secret key
                    terminalId = message.terminalId;
                    const clientKey = message.secretKey;
                    
                    // Verify terminal exists and key matches
                    const terminal = terminals.get(terminalId);
                    
                    if (!terminal) {
                        ws.send(JSON.stringify({
                            type: 'error',
                            message: 'Terminal not found. Please check Terminal ID.'
                        }));
                        ws.close(1008, 'Terminal not found');
                        console.log(`❌ Client rejected: Terminal ${terminalId} not found`);
                        return;
                    }
                    
                    if (terminal.secretKey !== clientKey) {
                        ws.send(JSON.stringify({
                            type: 'error',
                            message: 'Invalid secret key. Access denied.'
                        }));
                        ws.close(1008, 'Invalid secret key');
                        console.log(`❌ Client rejected: Invalid key for terminal ${terminalId}`);
                        return;
                    }
                    
                    // Key verified! Allow connection
                    if (!clients.has(terminalId)) {
                        clients.set(terminalId, new Set());
                    }
                    
                    clients.get(terminalId).add(ws);
                    
                    ws.send(JSON.stringify({
                        type: 'registered',
                        terminalId: terminalId,
                        role: 'client',
                        connected: true
                    }));
                    
                    console.log(`✅ Client authenticated and connected to terminal: ${terminalId}`);
                    
                    // Notify terminal about new client
                    if (terminal.ws && terminal.ws.readyState === WebSocket.OPEN) {
                        terminal.ws.send(JSON.stringify({
                            type: 'client_connected',
                            clientCount: clients.get(terminalId).size
                        }));
                    }
                }
                return;
            }
            
            // Forward messages
            if (connectionType === 'terminal') {
                // Forward terminal output to all clients
                const clientSet = clients.get(terminalId);
                if (clientSet) {
                    clientSet.forEach(client => {
                        if (client.readyState === WebSocket.OPEN) {
                            client.send(data);
                        }
                    });
                }
                
            } else if (connectionType === 'client') {
                // Forward client input to terminal
                const terminal = terminals.get(terminalId);
                if (terminal && terminal.ws && terminal.ws.readyState === WebSocket.OPEN) {
                    terminal.ws.send(data);
                } else {
                    ws.send(JSON.stringify({
                        type: 'error',
                        message: 'Terminal not connected'
                    }));
                }
            }
            
        } catch (error) {
            console.error('Error processing message:', error);
        }
    });
    
    ws.on('close', () => {
        if (connectionType === 'terminal' && terminalId) {
            console.log(`Terminal disconnected: ${terminalId}`);
            terminals.delete(terminalId);
            
            // Notify all clients
            const clientSet = clients.get(terminalId);
            if (clientSet) {
                clientSet.forEach(client => {
                    if (client.readyState === WebSocket.OPEN) {
                        client.send(JSON.stringify({
                            type: 'terminal_disconnected'
                        }));
                    }
                });
            }
            
        } else if (connectionType === 'client' && terminalId) {
            console.log(`Client disconnected from terminal: ${terminalId}`);
            const clientSet = clients.get(terminalId);
            if (clientSet) {
                clientSet.delete(ws);
                
                // Notify terminal about client count
                const terminal = terminals.get(terminalId);
                if (terminal && terminal.readyState === WebSocket.OPEN) {
                    terminal.send(JSON.stringify({
                        type: 'client_disconnected',
                        clientCount: clientSet.size
                    }));
                }
            }
        }
    });
    
    ws.on('error', (error) => {
        console.error('WebSocket error:', error);
    });
});

// Health check endpoint
app.get('/health', (req, res) => {
    res.json({
        status: 'ok',
        terminals: terminals.size,
        clients: Array.from(clients.values()).reduce((sum, set) => sum + set.size, 0)
    });
});

// List active terminals (for debugging)
app.get('/terminals', (req, res) => {
    const terminalList = Array.from(terminals.keys()).map(id => ({
        id,
        clients: clients.get(id)?.size || 0
    }));
    res.json(terminalList);
});

// Web terminal interface
app.get('/', (req, res) => {
    res.send(`
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Remote Terminal - Web Access</title>
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/xterm@5.3.0/css/xterm.css" />
    <style>
        * {
            margin: 0;
            padding: 0;
            box-sizing: border-box;
        }
        body {
            font-family: 'Courier New', monospace;
            background-color: #1e1e1e;
            color: #d4d4d4;
            height: 100vh;
            display: flex;
            flex-direction: column;
        }
        .header {
            padding: 15px 20px;
            background-color: #2d2d2d;
            border-bottom: 1px solid #3e3e3e;
        }
        h1 {
            color: #4ec9b0;
            font-size: 20px;
            margin-bottom: 10px;
        }
        .login-form, .terminal-container {
            display: none;
        }
        .login-form.active, .terminal-container.active {
            display: block;
        }
        .login-form {
            flex: 1;
            display: flex;
            align-items: center;
            justify-content: center;
            padding: 20px;
        }
        .login-box {
            background-color: #2d2d2d;
            padding: 30px;
            border-radius: 8px;
            max-width: 400px;
            width: 100%;
        }
        .form-group {
            margin-bottom: 15px;
        }
        label {
            display: block;
            color: #4ec9b0;
            font-size: 12px;
            margin-bottom: 5px;
        }
        input {
            width: 100%;
            padding: 10px;
            background-color: #1e1e1e;
            border: 1px solid #4ec9b0;
            color: #d4d4d4;
            font-family: 'Courier New', monospace;
            font-size: 14px;
            border-radius: 4px;
        }
        input::placeholder {
            color: #666;
        }
        button {
            width: 100%;
            padding: 12px;
            background-color: #4ec9b0;
            color: #1e1e1e;
            border: none;
            font-size: 16px;
            font-weight: bold;
            cursor: pointer;
            border-radius: 4px;
            margin-top: 10px;
        }
        button:hover {
            background-color: #5fd9c0;
        }
        .status {
            padding: 10px 20px;
            background-color: #2d2d2d;
            border-bottom: 1px solid #3e3e3e;
            display: flex;
            justify-content: space-between;
            align-items: center;
        }
        .status-indicator {
            display: inline-block;
            width: 10px;
            height: 10px;
            border-radius: 50%;
            margin-right: 8px;
        }
        .connected { background-color: #4ec9b0; }
        .disconnected { background-color: #d16969; }
        .terminal-container {
            flex: 1;
            padding: 10px;
            overflow: hidden;
        }
        #terminal {
            width: 100%;
            height: 100%;
        }
        .error {
            color: #d16969;
            font-size: 12px;
            margin-top: 5px;
        }
        .info {
            background-color: #264f78;
            padding: 10px;
            margin-bottom: 15px;
            border-radius: 4px;
            font-size: 12px;
            line-height: 1.5;
        }
    </style>
</head>
<body>
    <div class="header">
        <h1>🌐 Remote Terminal - Web Access</h1>
    </div>

    <!-- Login Form -->
    <div class="login-form active">
        <div class="login-box">
            <div class="info">
                ℹ️ Enter your Terminal ID and Secret Key from relay-client.js output
            </div>
            <form id="loginForm">
                <div class="form-group">
                    <label>Terminal ID</label>
                    <input type="text" id="terminalId" placeholder="terminal-1234567890" required>
                </div>
                <div class="form-group">
                    <label>Secret Key</label>
                    <input type="password" id="secretKey" placeholder="64-character hex string" required>
                </div>
                <div id="errorMessage" class="error"></div>
                <button type="submit">Connect to Terminal</button>
            </form>
        </div>
    </div>

    <!-- Terminal Interface -->
    <div class="terminal-container">
        <div class="status">
            <span>
                <span class="status-indicator" id="statusIndicator"></span>
                <span id="statusText">Connecting...</span>
            </span>
            <button onclick="disconnect()" style="width: auto; padding: 8px 16px; margin: 0;">Disconnect</button>
        </div>
        <div id="terminal"></div>
    </div>

    <script src="https://cdn.jsdelivr.net/npm/xterm@5.3.0/lib/xterm.js"></script>
    <script>
        const { Terminal } = window;
        let ws;
        let term;
        let terminalId;
        let secretKey;

        // Handle login form
        document.getElementById('loginForm').addEventListener('submit', (e) => {
            e.preventDefault();
            terminalId = document.getElementById('terminalId').value.trim();
            secretKey = document.getElementById('secretKey').value.trim();
            
            if (!terminalId || !secretKey) {
                showError('Please enter both Terminal ID and Secret Key');
                return;
            }
            
            if (secretKey.length !== 64) {
                showError('Secret Key must be exactly 64 characters');
                return;
            }
            
            connectToTerminal();
        });

        function showError(message) {
            document.getElementById('errorMessage').textContent = message;
        }

        function connectToTerminal() {
            // Switch to terminal view
            document.querySelector('.login-form').classList.remove('active');
            document.querySelector('.terminal-container').classList.add('active');
            
            // Create terminal
            term = new Terminal({
                cursorBlink: true,
                fontSize: 14,
                fontFamily: 'Menlo, Monaco, "Courier New", monospace',
                theme: {
                    background: '#1e1e1e',
                    foreground: '#d4d4d4',
                    cursor: '#4ec9b0',
                    black: '#000000',
                    red: '#cd3131',
                    green: '#0dbc79',
                    yellow: '#e5e510',
                    blue: '#2472c8',
                    magenta: '#bc3fbc',
                    cyan: '#11a8cd',
                    white: '#e5e5e5',
                    brightBlack: '#666666',
                    brightRed: '#f14c4c',
                    brightGreen: '#23d18b',
                    brightYellow: '#f5f543',
                    brightBlue: '#3b8eea',
                    brightMagenta: '#d670d6',
                    brightCyan: '#29b8db',
                    brightWhite: '#e5e5e5'
                }
            });

            term.open(document.getElementById('terminal'));
            fitTerminal();
            window.addEventListener('resize', fitTerminal);

            // Connect to WebSocket
            const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
            ws = new WebSocket(\`\${protocol}//\${window.location.host}\`);

            ws.onopen = () => {
                updateStatus(true, 'Connected');
                
                // Register as client with Terminal ID and Secret Key
                ws.send(JSON.stringify({
                    type: 'register',
                    role: 'client',
                    terminalId: terminalId,
                    secretKey: secretKey
                }));
            };

            ws.onmessage = (event) => {
                const message = JSON.parse(event.data);
                
                if (message.type === 'registered') {
                    if (message.connected) {
                        updateStatus(true, 'Connected to Terminal');
                        // Send initial terminal size
                        ws.send(JSON.stringify({
                            type: 'resize',
                            cols: term.cols,
                            rows: term.rows
                        }));
                    } else {
                        updateStatus(false, 'Terminal not found');
                    }
                } else if (message.type === 'output') {
                    term.write(message.data);
                } else if (message.type === 'error') {
                    updateStatus(false, 'Error: ' + message.message);
                    term.writeln('\\r\\n\\x1b[31m[Error] ' + message.message + '\\x1b[0m');
                } else if (message.type === 'terminal_disconnected') {
                    updateStatus(false, 'Terminal disconnected');
                    term.writeln('\\r\\n\\x1b[33m[Terminal offline]\\x1b[0m');
                }
            };

            ws.onclose = () => {
                updateStatus(false, 'Disconnected');
                setTimeout(connectToTerminal, 2000);
            };

            ws.onerror = () => {
                updateStatus(false, 'Connection Error');
            };

            // Handle terminal input
            term.onData((data) => {
                if (ws && ws.readyState === WebSocket.OPEN) {
                    ws.send(JSON.stringify({
                        type: 'input',
                        input: data
                    }));
                }
            });
        }

        function fitTerminal() {
            if (!term) return;
            const terminalEl = document.getElementById('terminal');
            const width = terminalEl.offsetWidth;
            const height = terminalEl.offsetHeight;
            const cols = Math.floor(width / 9);
            const rows = Math.floor(height / 17);
            term.resize(cols, rows);
            
            if (ws && ws.readyState === WebSocket.OPEN) {
                ws.send(JSON.stringify({
                    type: 'resize',
                    cols: cols,
                    rows: rows
                }));
            }
        }

        function updateStatus(connected, text) {
            const indicator = document.getElementById('statusIndicator');
            const statusText = document.getElementById('statusText');
            indicator.className = 'status-indicator ' + (connected ? 'connected' : 'disconnected');
            statusText.textContent = text;
        }

        function disconnect() {
            if (ws) {
                ws.close();
            }
            window.location.reload();
        }
    </script>
</body>
</html>
    `);
});

server.listen(PORT, () => {
    console.log(`🌉 Relay Server running on port ${PORT}`);
    console.log(`WebSocket endpoint: ws://YOUR_VPS_IP:${PORT}`);
});
