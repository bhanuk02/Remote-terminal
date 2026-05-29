/**
 * Simple Relay/Bridge Server
 *
 * Deploy this on a VPS/cloud server with public IP
 * This server acts as a simple bridge - just relays messages between local terminal and clients
 *
 * Architecture:
 * Local Terminal → WebSocket → Relay Server → WebSocket → Android App
 */

const express = require('express');
const http = require('http');
const WebSocket = require('ws');

const app = express();
const server = http.createServer(app);
const wss = new WebSocket.Server({ server });

const PORT = process.env.PORT || 8080;

// Store connections - no authentication, just relay
const terminals = new Map(); // username -> WebSocket (from local server)
const clients = new Map();   // username -> Set<WebSocket> (from apps/browsers)

wss.on('connection', (ws, req) => {
    console.log('New connection from:', req.socket.remoteAddress);
    
    let username = null;
    let connectionType = null; // 'terminal' or 'client'
    
    ws.on('message', (data) => {
        try {
            const message = JSON.parse(data.toString());
            
            // Handle registration
            if (message.type === 'register') {
                connectionType = message.role; // 'terminal' or 'client'
                username = message.username;
                
                if (!username) {
                    ws.send(JSON.stringify({
                        type: 'error',
                        message: 'Username is required'
                    }));
                    ws.close(1008, 'Username required');
                    return;
                }
                
                if (connectionType === 'terminal') {
                    // Local terminal server connecting - check if username is available
                    if (terminals.has(username)) {
                        ws.send(JSON.stringify({
                            type: 'error',
                            message: 'Username already registered. Please choose another.'
                        }));
                        ws.close(1008, 'Username taken');
                        console.log(`❌ Terminal registration failed: Username '${username}' already taken`);
                        return;
                    }
                    
                    terminals.set(username, ws);
                    
                    if (!clients.has(username)) {
                        clients.set(username, new Set());
                    }
                    
                    ws.send(JSON.stringify({
                        type: 'registered',
                        username: username,
                        role: 'terminal'
                    }));
                    
                    console.log(`✅ Terminal registered: ${username}`);
                    
                } else if (connectionType === 'client') {
                    // Client (app/browser) connecting
                    const terminal = terminals.get(username);
                    
                    if (!terminal) {
                        ws.send(JSON.stringify({
                            type: 'error',
                            message: 'Terminal not found. Please check username.'
                        }));
                        ws.close(1008, 'Terminal not found');
                        console.log(`❌ Client rejected: Terminal '${username}' not found`);
                        return;
                    }
                    
                    // No authentication - just connect
                    if (!clients.has(username)) {
                        clients.set(username, new Set());
                    }
                    
                    clients.get(username).add(ws);
                    
                    ws.send(JSON.stringify({
                        type: 'registered',
                        username: username,
                        role: 'client',
                        connected: true
                    }));
                    
                    console.log(`✅ Client connected to terminal: ${username}`);
                    
                    // Notify terminal about new client
                    if (terminal && terminal.readyState === WebSocket.OPEN) {
                        terminal.send(JSON.stringify({
                            type: 'client_connected',
                            clientCount: clients.get(username).size
                        }));
                    }
                }
                return;
            }
            
            // Forward messages - simple relay, no filtering
            if (connectionType === 'terminal') {
                // Forward terminal output to all clients
                const clientSet = clients.get(username);
                if (clientSet) {
                    clientSet.forEach(client => {
                        if (client.readyState === WebSocket.OPEN) {
                            client.send(data);
                        }
                    });
                }
                
            } else if (connectionType === 'client') {
                // Forward client input to terminal
                const terminal = terminals.get(username);
                if (terminal && terminal.readyState === WebSocket.OPEN) {
                    terminal.send(data);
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
        if (connectionType === 'terminal' && username) {
            console.log(`Terminal disconnected: ${username}`);
            terminals.delete(username);
            
            // Notify all clients
            const clientSet = clients.get(username);
            if (clientSet) {
                clientSet.forEach(client => {
                    if (client.readyState === WebSocket.OPEN) {
                        client.send(JSON.stringify({
                            type: 'terminal_disconnected'
                        }));
                    }
                });
            }
            
        } else if (connectionType === 'client' && username) {
            console.log(`Client disconnected from terminal: ${username}`);
            const clientSet = clients.get(username);
            if (clientSet) {
                clientSet.delete(ws);
                
                // Notify terminal about client count
                const terminal = terminals.get(username);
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
    const terminalList = Array.from(terminals.keys()).map(username => ({
        username,
        clients: clients.get(username)?.size || 0
    }));
    res.json(terminalList);
});

server.listen(PORT, () => {
    console.log(`🌉 Relay Server running on port ${PORT}`);
    console.log(`WebSocket endpoint: ws://YOUR_VPS_IP:${PORT}`);
});
