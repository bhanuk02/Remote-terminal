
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
            ws.send(JSON.stringify({
                type: 'output',
                data: data
            }));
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
    console.log(`Server running on http://localhost:${PORT}`);
    console.log(`Login: ${ADMIN_USERNAME} / ${ADMIN_PASSWORD}`);
});
