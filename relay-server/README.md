
# Simple Relay Server Setup

This is a simplified relay server that just forwards messages between your local terminal and remote clients. No tokens, no authentication on the relay - just a unique username.

## How It Works

1. **Your Local Server** (`server.js`) - Runs on your machine with password authentication
2. **Relay Client** (`relay-client.js`) - Bridges your local server to the relay server
3. **Relay Server** (`relay-server/server.js`) - Deployed on VPS, just relays messages
4. **Remote Clients** - Connect through the relay to access your terminal

```
[Your Local Server:3000] ←→ [Relay Client] ←→ [Relay Server (VPS)] ←→ [Remote Clients]
     ↑                                                                         ↑
Password Auth                                                          Password Auth
happens here                                                           happens here
```

## Setup Instructions

### 1. Deploy Relay Server (on VPS)

```bash
# On your VPS
cd relay-server
npm install express ws

# Start the relay server
node server.js
```

The relay server will run on port 8080 by default.

### 2. Run Your Local Terminal Server (with built-in relay client)

```bash
# On your local machine
export RELAY_SERVER=ws://YOUR_VPS_IP:8080
export RELAY_USERNAME=admin
node server.js
```

Your server will:
- Start on localhost:3000 with password authentication (admin/secure123)
- Automatically connect to the relay server
- Register with username "admin"

**Important:** The username must be unique! If "admin" is taken, use a different one.

**Note:** The relay client is now built into server.js - no need to run it separately!

### 4. Connect Remote Clients

From your Android app or browser:

```javascript
const ws = new WebSocket('ws://YOUR_VPS_IP:8080');

ws.onopen = () => {
    // Register with the relay server
    ws.send(JSON.stringify({
        type: 'register',
        role: 'client',
        username: 'admin'  // Same username as relay-client
    }));
};

ws.onmessage = (event) => {
    const data = JSON.parse(event.data);
    
    if (data.type === 'registered') {
        console.log('Connected!');
        // Now you can send commands
    } else if (data.type === 'output') {
        console.log(data.data); // Terminal output
    }
};

// Send a command
ws.send(JSON.stringify({
    type: 'command',
    command: 'ls -la'
}));
```

## Security Notes

⚠️ **Important Security Information:**

- **Username Only:** The relay server only checks for unique usernames
- **No Relay Authentication:** Anyone who knows your username can connect
- **Local Authentication:** Password verification happens on YOUR local server
- **Use HTTPS/WSS:** In production, use SSL/TLS for the relay server
- **Firewall:** Restrict relay server access to known IPs if possible
- **VPN:** Consider using a VPN for additional security

## Environment Variables

### Relay Client

- `RELAY_SERVER` - URL of relay server (default: `ws://YOUR_VPS_IP:8080`)
- `USERNAME` - Your unique username (default: `admin`)

### Relay Server

- `PORT` - Server port (default: `8080`)

## Testing

1. **Test with HTML Client:**
   Open `client-example.html` in your browser and connect

2. **Check Status:**
   ```bash
   curl http://YOUR_VPS_IP:8080/health
   curl http://YOUR_VPS_IP:8080/terminals
   ```

## Troubleshooting

**Username taken error:**
- Someone else (or you in another session) is using that username
- Choose a different unique username

**Terminal not found:**
- Make sure relay-client.js is running
- Check that you're using the correct username

**Connection refused:**
- Check VPS firewall allows port 8080
- Verify relay server is running: `curl http://YOUR_VPS_IP:8080/health`

## Architecture

```
┌───────────────────────────────────────┐
│  Your Computer                        │
├───────────────────────────────────────┤
│  server.js (Port 3000)                │
│  • PTY Terminal                       │
│  • Password auth (admin/secure123)    │
│  • Built-in relay client              │ ← Registers with username "admin"
└────────┬──────────────────────────────┘
         │
         ↓ Internet
┌─────────────────┐
│   VPS Server    │
├─────────────────┤
│ relay-server.js │ ← Just relays messages (no auth)
│  (Port 8080)    │
└────────┬────────┘
         │
         ↓
┌─────────────────┐
│  Android App    │ ← Connects with username "admin"
│  / Browser      │    Password verification forwarded to your local server
└─────────────────┘
```

## Simple Flow

1. You run `server.js` locally with relay enabled (RELAY_SERVER env var set)
2. Server starts with password protection AND connects to relay server as "admin"
3. Relay server stores: `terminals["admin"] = your_websocket`
4. Remote client connects to relay with username "admin"
5. Relay server forwards all messages between client and your local server
6. Your local server handles password verification through the relayed connection

**That's it! One process, simple setup.**

## Next Steps

- Update your Android app to connect to `ws://YOUR_VPS_IP:8080`
- Use the same username ("admin") in the app
- The app will then communicate with your local server through the relay
- All authentication happens on your local server (keeps your code unchanged!)
