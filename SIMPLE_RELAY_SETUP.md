
# Simple Relay Server Setup Guide

Your server.js now includes built-in relay client functionality! No need to run a separate relay-client.js.

## Quick Setup

### 1. Deploy Relay Server on VPS

```bash
# On your VPS
cd relay-server
npm install express ws
node server.js
```

The relay server runs on port 8080 and just forwards messages - no authentication.

### 2. Run Your Local Server (with Relay)

```bash
# On your local machine
export RELAY_SERVER=ws://YOUR_VPS_IP:8080
export RELAY_USERNAME=admin
node server.js
```

That's it! Your server will:
- Start on localhost:3000 with password authentication
- Automatically connect to the relay server
- Be accessible remotely through the relay

### 3. Connect from Remote Clients

Your Android app or browser connects to:
- **Relay URL**: `ws://YOUR_VPS_IP:8080`
- **Username**: `admin` (same as RELAY_USERNAME)

The relay server just forwards messages. Password authentication happens on your local server.

## Without Relay (Local Only)

```bash
# Just run without the environment variables
node server.js
```

Server will run in local-only mode on localhost:3000.

## Architecture

```
┌─────────────────────────────────────────────────┐
│  Your Local Machine                             │
│  ┌───────────────────────────────────────────┐  │
│  │  server.js (Port 3000)                    │  │
│  │  • PTY Terminal                           │  │
│  │  • Password Auth (admin/secure123)        │  │
│  │  • Built-in Relay Client                  │  │
│  └──────────────┬────────────────────────────┘  │
│                 │                                │
└─────────────────┼────────────────────────────────┘
                  │
                  ↓ Internet
         ┌────────────────────┐
         │  VPS (Port 8080)   │
         │  relay-server.js   │
         │  (Just forwards)   │
         └────────┬───────────┘
                  │
                  ↓
         ┌────────────────────┐
         │  Remote Clients    │
         │  • Android App     │
         │  • Browser         │
         └────────────────────┘
```

## Environment Variables

- `RELAY_SERVER` - Relay server WebSocket URL (e.g., `ws://YOUR_VPS_IP:8080`)
- `RELAY_USERNAME` - Your unique username (default: `admin`)

## Features

✅ **Built-in Relay Client** - No separate process needed
✅ **Simple Username** - Just use a unique username
✅ **No Tokens** - No secret keys or tokens
✅ **Password Auth** - Happens on your local server
✅ **Auto-Reconnect** - Automatically reconnects to relay if disconnected
✅ **Local + Remote** - Works both locally and remotely

## Example: Full Setup

### On VPS:
```bash
cd relay-server
node server.js
# Relay server running on port 8080
```

### On Your Local Machine:
```bash
export RELAY_SERVER=ws://123.45.67.89:8080
export RELAY_USERNAME=admin
node server.js
```

Output:
```
═══════════════════════════════════════════════════════════
🖥️  Terminal Server Started
═══════════════════════════════════════════════════════════

   Local Access: http://localhost:3000
   Username: admin
   Password: secure123

   Remote Access: Enabled via relay server

═══════════════════════════════════════════════════════════

🌉 Connecting to relay server: ws://123.45.67.89:8080
   Username: admin
✅ Connected to relay server

═══════════════════════════════════════════════════════════
✅ Terminal Successfully Registered with Relay Server!
═══════════════════════════════════════════════════════════

📱 Username: admin

   Remote clients can now connect using this username.
   Password verification happens on this local server.

═══════════════════════════════════════════════════════════
```

### From Android App:
Connect to `ws://123.45.67.89:8080` with username `admin`.

All commands are relayed to your local server. Login with `admin/secure123`.

## Security Notes

⚠️ **Important:**
- Relay server only checks username uniqueness
- Password verification happens on YOUR local server
- Anyone with your username can connect to relay
- Consider using WSS (secure WebSocket) in production
- Use a VPN or firewall for additional security

## Troubleshooting

**"Username already taken"**
- Someone else is using that username
- Choose a different one: `export RELAY_USERNAME=myuniquename`

**Connection refused**
- Check VPS firewall allows port 8080
- Verify relay server is running: `curl http://YOUR_VPS_IP:8080/health`

**Can't connect from remote**
- Ensure RELAY_SERVER and RELAY_USERNAME are set
- Check server logs for connection status
- Test relay server: `curl http://YOUR_VPS_IP:8080/terminals`

## Next Steps

1. Update your Android app to connect to the relay server
2. Use the same username in the app
3. Password authentication will happen through your local server
4. All your existing code stays the same!
