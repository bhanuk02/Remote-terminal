# 🔐 Secure Relay Server Setup Guide

A secure relay/bridge server with key-based authentication. Your local IP stays hidden and only authorized clients with the secret key can connect.

## 🏗️ Architecture

```
Your Computer (10.100.27.182)          VPS/Cloud Server               Your Phone
┌─────────────────────────┐      ┌──────────────────────┐      ┌──────────────┐
│  Terminal Server        │      │   Relay/Bridge       │      │ Android App  │
│  localhost:3000         │◄────►│   YOUR_VPS_IP:8080   │◄────►│ (Anywhere)   │
│  + relay-client.js      │  WS  │   + Key Verification │  WS  │ + Secret Key │
│  + Secret Key 🔑        │      │                      │      │              │
└─────────────────────────┘      └──────────────────────┘      └──────────────┘
    (Private Network)              (Public Internet)           (Public Internet)
         Hidden                    Authenticates Access         Needs Key to Access
```

## 🔒 Security Model

### **Key-Based Authentication**

1. **Terminal Registration**: 
   - Your local computer registers with relay server
   - Server generates a unique **Secret Key** (64-character hex string)
   - This key is shown only once - **SAVE IT!**

2. **Client Connection**:
   - Clients (Android app) must provide **both** Terminal ID and Secret Key
   - Server verifies the key matches before allowing connection
   - Wrong key = Connection rejected ❌

3. **Benefits**:
   - ✅ Your local IP `10.100.27.182` stays hidden
   - ✅ No one can access without the secret key
   - ✅ You control who has access by sharing (or not sharing) the key
   - ✅ Multiple clients can use the same key
   - ✅ Revoke access by restarting relay-client.js (generates new key)

## 🚀 Quick Start

### Step 1: Deploy Relay Server to VPS/Cloud

Choose one hosting option:

#### **Option A: Railway.app (Free)**
```bash
cd relay-server
npm install

# Install Railway CLI
npm install -g @railway/cli

# Deploy
railway login
railway init
railway up

# Note the URL: e.g., your-app.railway.app
```

#### **Option B: Your Own VPS**
```bash
# SSH into VPS
ssh root@YOUR_VPS_IP

# Install Node.js
curl -fsSL https://deb.nodesource.com/setup_18.x | sudo -E bash -
sudo apt-get install -y nodejs

# Upload relay-server folder, then:
cd relay-server
npm install

# Run with PM2 (keeps it running)
npm install -g pm2
pm2 start server.js --name relay-server
pm2 save
pm2 startup
```

### Step 2: Start Your Local Terminal Server
```bash
# Terminal 1: Start terminal server
npm start
# Runs on localhost:3000
```

### Step 3: Connect to Relay Server
```bash
# Terminal 2: Start relay client
RELAY_SERVER=ws://YOUR_VPS_IP:8080 node relay-client.js

# Or for Railway/Render (use wss:// for HTTPS):
RELAY_SERVER=wss://your-app.railway.app node relay-client.js
```

**You'll see output like this:**
```
🌉 Terminal Relay Client
========================
Relay Server: ws://YOUR_VPS_IP:8080
Local Server: ws://localhost:3000
Terminal ID: terminal-1234567890

Connecting to relay server...
✅ Connected to relay server

═══════════════════════════════════════════════════════════
✅ Terminal Successfully Registered!
═══════════════════════════════════════════════════════════

📱 Terminal ID: terminal-1234567890
🔑 Secret Key:  a1b2c3d4e5f6...64chars...9876543210abcdef

⚠️  IMPORTANT: Save both values! Clients need them to connect.

Share these with your Android app/clients:
  Terminal ID: terminal-1234567890
  Secret Key:  a1b2c3d4e5f6...64chars...9876543210abcdef

═══════════════════════════════════════════════════════════

Connecting to local terminal server...
✅ Connected to local terminal server

🚀 Bridge is ready! Clients can now connect remotely.
```

**⚠️ SAVE BOTH VALUES!** You need them for the Android app.

### Step 4: Connect Android App with Secret Key

Update your Android app:

```kotlin
// In your Activity:
val client = RelayTerminalClient(
    relayServerUrl = "ws://YOUR_VPS_IP:8080",  // Your relay server
    terminalId = "terminal-1234567890",        // From relay-client.js
    secretKey = "a1b2c3d4e5f6...64chars...9876543210abcdef"  // From relay-client.js
)

client.onOutputReceived = { data ->
    runOnUiThread {
        terminalView.appendData(data)
    }
}

client.onConnectionStateChanged = { connected ->
    runOnUiThread {
        if (connected) {
            statusText.text = "✅ Authenticated & Connected"
        } else {
            statusText.text = "❌ Disconnected"
        }
    }
}

client.connect()
```

**What happens:**
1. App connects to relay server
2. Sends Terminal ID + Secret Key
3. Relay server verifies key matches
4. ✅ If valid: Connection allowed
5. ❌ If invalid: Connection rejected with error

## 🔐 Security Features

### **What's Protected:**

✅ **Your Local Network**
- Local IP `10.100.27.182` never exposed
- No port forwarding needed
- Router firewall stays intact

✅ **Terminal Access**
- Only clients with secret key can connect
- Server verifies key on every connection attempt
- Invalid key = instant rejection

✅ **Multiple Clients**
- Same key works for multiple devices
- Share key with trusted devices only
- Revoke access by restarting relay-client (new key generated)

### **Access Control:**

**To Grant Access:**
```bash
# Share both values with trusted person:
Terminal ID: terminal-xyz123
Secret Key: a1b2c3d4...
```

**To Revoke Access:**
```bash
# Simply restart relay-client.js
# This generates a NEW secret key
# Old key becomes invalid immediately
RELAY_SERVER=ws://YOUR_VPS:8080 node relay-client.js
# Share the NEW secret key only with authorized users
```

## 🎯 Complete Usage Flow

### **First Time Setup:**

1. Deploy relay server to VPS
2. Start local terminal: `npm start`
3. Start relay client: `RELAY_SERVER=ws://YOUR_VPS:8080 node relay-client.js`
4. **SAVE** the Terminal ID and Secret Key shown
5. Add both to your Android app
6. Connect from anywhere!

### **Daily Use:**

```bash
# On your computer:
npm start  # Terminal 1
RELAY_SERVER=ws://YOUR_VPS:8080 node relay-client.js  # Terminal 2

# On your phone:
# Open app (already has Terminal ID + Secret Key)
# Connects automatically
```

### **Security Management:**

**Scenario 1: Add New Device**
- Share Terminal ID + Secret Key with new device
- Device can now connect

**Scenario 2: Revoke All Access**
```bash
# Kill relay-client.js (Ctrl+C)
# Restart it - new key generated
RELAY_SERVER=ws://YOUR_VPS:8080 node relay-client.js
# Old keys no longer work
# Share NEW key only with authorized devices
```

**Scenario 3: Use Custom Key**
```bash
# Generate your own key
MY_KEY=$(openssl rand -hex 32)
echo "My Key: $MY_KEY"

# Use it when starting relay-client
SECRET_KEY=$MY_KEY RELAY_SERVER=ws://YOUR_VPS:8080 node relay-client.js

# Server will use YOUR key instead of generating one
```

## 🆓 Free Hosting Options

### Railway.app
- ✅ Free tier: 500 hours/month
- ✅ Automatic HTTPS (use `wss://`)
- ✅ WebSocket support
- URL: `wss://your-app.railway.app`

### Render.com
- ✅ Free tier available
- ✅ Automatic HTTPS (use `wss://`)
- ✅ WebSocket support
- URL: `wss://your-app.onrender.com`

### Fly.io
- ✅ Free tier: 3 VMs
- ✅ Global deployment
- ✅ WebSocket support
- URL: `wss://your-app.fly.dev`

## 🧪 Testing the Security

### **Test 1: Valid Key**
```kotlin
// Android app with correct key
val client = RelayTerminalClient(
    "ws://YOUR_VPS:8080",
    "terminal-123",
    "correct-secret-key-here"
)
client.connect()
// ✅ Should connect successfully
```

### **Test 2: Invalid Key**
```kotlin
// Android app with wrong key
val client = RelayTerminalClient(
    "ws://YOUR_VPS:8080",
    "terminal-123",
    "wrong-key"
)
client.connect()
// ❌ Should receive error: "Invalid secret key. Access denied."
// Connection immediately closed
```

### **Test 3: Non-existent Terminal**
```kotlin
// Android app with non-existent terminal ID
val client = RelayTerminalClient(
    "ws://YOUR_VPS:8080",
    "terminal-nonexistent",
    "any-key"
)
client.connect()
// ❌ Should receive error: "Terminal not found."
```

## 📊 Relay Server Monitoring

The relay server provides endpoints:

```bash
# Check health
curl http://YOUR_VPS_IP:8080/health
# Response: {"status":"ok","terminals":1,"clients":2}

# List active terminals (shows how many clients per terminal)
curl http://YOUR_VPS_IP:8080/terminals
# Response: [{"id":"terminal-123","clients":2}]
```

## 🔧 Troubleshooting

### **Client can't connect - "Invalid secret key"**
- ✅ Check secret key matches exactly (copy-paste, no typos)
- ✅ Verify Terminal ID is correct
- ✅ Ensure relay-client.js is running

### **Client can't connect - "Terminal not found"**
- ✅ Check Terminal ID matches relay-client.js output
- ✅ Ensure relay-client.js is connected to relay server
- ✅ Verify relay server is running

### **"Terminal not connected" errors**
- ✅ Check local terminal server is running (`npm start`)
- ✅ Verify relay-client.js shows "Connected to local terminal server"
- ✅ Check WebSocket connection between relay-client and local server

## 🎓 Key Concepts

**Terminal ID**: Unique identifier for your terminal session
- Format: `terminal-1234567890`
- Generated when relay-client starts
- Public (safe to share)

**Secret Key**: Authentication token
- Format: 64-character hexadecimal string
- Generated by relay server (or you provide custom one)
- **Private** (keep secret, only share with trusted devices)

**Relay Server**: Public bridge server
- Has public IP
- Authenticates all connections
- Forwards data between terminal and clients

**Your Computer**: Hidden terminal
- Private IP never exposed
- Connects TO relay server (outbound connection)
- No incoming connections from internet

## ✅ Advantages

| Feature | Secure Relay | Port Forwarding | VPN |
|---------|--------------|-----------------|-----|
| Local IP hidden | ✅ Yes | ❌ No | ✅ Yes |
| No router config | ✅ Yes | ❌ No | ⚠️ Some |
| Access control | ✅ Key-based | ⚠️ Password | ✅ Yes |
| Multiple clients | ✅ Yes | ✅ Yes | ✅ Yes |
| Free hosting | ✅ Yes | ✅ Yes | ⚠️ Limited |
| Revoke access | ✅ Instant (new key) | ⚠️ Change password | ✅ Yes |

Your secure relay solution provides the best of all worlds! 🎉
