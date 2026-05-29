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

server.listen(PORT, () => {
    console.log(`🌉 Relay Server running on port ${PORT}`);
    console.log(`WebSocket endpoint: ws://YOUR_VPS_IP:${PORT}`);
});
