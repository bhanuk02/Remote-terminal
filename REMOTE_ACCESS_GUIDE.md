# 🌐 Remote Terminal Access Guide

Your self-hosted terminal server is ready! Here's how to access it remotely.

## 📍 Your Network Configuration

- **Local IP**: `10.100.27.182`
- **Server Port**: `3000`
- **Public IP**: (You obtained this via `curl ifconfig.me`)

## 🚀 Quick Start

### 1. Start the Server
```bash
npm start
```
Server runs on: `http://10.100.27.182:3000`

### 2. Access Methods

#### **A. Web Browser (Easiest - Works on ANY Device)**

**Same Network (Local WiFi):**
```
http://10.100.27.182:3000
Login: admin / secure123
```

- ✅ Works on Android phones/tablets
- ✅ Works on iPhones/iPads  
- ✅ Works on any laptop/computer
- ✅ Mobile arrow key buttons included
- ✅ No app installation needed

**Over Internet:**
```
http://YOUR_PUBLIC_IP:3000
Login: admin / secure123
```

⚠️ **Port Forwarding Required**: Forward port 3000 on your router to `10.100.27.182`

#### **B. Android App (Native)**

Files created for you:
- [`android-app/app/src/main/java/com/terminal/remoteshell/RemoteTerminalClient.kt`](android-app/app/src/main/java/com/terminal/remoteshell/RemoteTerminalClient.kt)
- [`android-app/app/src/main/java/com/terminal/remoteshell/RemoteTerminalActivity.kt`](android-app/app/src/main/java/com/terminal/remoteshell/RemoteTerminalActivity.kt)

**Configuration (already set):**
```kotlin
val terminalClient = RemoteTerminalClient(
    serverUrl = "ws://10.100.27.182:3000"  // Local network
    // or
    // serverUrl = "ws://YOUR_PUBLIC_IP:3000"  // Internet
)
```

**Features:**
- ✅ WebSocket connection with auto-reconnect
- ✅ Full terminal emulation
- ✅ Arrow key buttons (up/down/left/right)
- ✅ Uses your existing OkHttp library
- ✅ Direct connection to your server

**To use:**
1. Open Android Studio
2. Add `RemoteTerminalActivity` to your app
3. Build and run
4. App connects to `ws://10.100.27.182:3000`

## 🔐 Secure Internet Access (Recommended)

### **Option 1: SSH Tunnel (Most Secure)**
```bash
# On your phone (using Termux):
ssh -L 3000:localhost:3000 user@10.100.27.182

# Then access: http://localhost:3000
```

### **Option 2: Cloudflare Tunnel (Free & Easy)**
```bash
# On your server (one command):
npx cloudflared tunnel --url http://localhost:3000

# Outputs: https://random-name.trycloudflare.com
# Access from anywhere, no port forwarding needed!
```

### **Option 3: Tailscale (Private VPN)**
```bash
# Install Tailscale on both devices
curl -fsSL https://tailscale.com/install.sh | sh

# Access via Tailscale IP
```

## 🔒 Security Checklist

Before exposing to internet:

- [ ] Change default credentials in [`server.js`](server.js:24-26)
  ```javascript
  const ADMIN_USERNAME = 'your_username';
  const ADMIN_PASSWORD = 'strong_password_here';
  ```

- [ ] Set up HTTPS (use Cloudflare Tunnel or nginx reverse proxy)

- [ ] Add IP whitelisting if needed

- [ ] Consider using SSH tunnel instead of direct exposure

## 📱 Testing on Mobile

### Android Phone (Same WiFi):
1. Start server: `npm start`
2. Open Chrome: `http://10.100.27.182:3000`
3. Login: `admin` / `secure123`
4. Use mobile arrow key buttons to navigate

### Android App:
1. Build the app with `RemoteTerminalActivity`
2. App auto-connects to `ws://10.100.27.182:3000`
3. Terminal appears with arrow key controls

## ⚡ WebSocket Protocol

Your server uses WebSocket for real-time communication:

**Send to server:**
```json
{"type": "input", "input": "ls -la\r"}
{"type": "resize", "cols": 80, "rows": 30}
```

**Receive from server:**
```json
{"type": "output", "data": "terminal output here"}
```

## 🎯 Example Commands

```bash
# Start server
npm start

# Find your IP (if it changes)
ifconfig | grep "inet "

# Check who's connected
lsof -i :3000

# Test from command line
curl http://10.100.27.182:3000
```

## 🌟 Features Available

✅ **Full PTY emulation** - Real terminal with node-pty
✅ **Interactive programs** - python3, vim, ssh, htop all work
✅ **Mobile-friendly** - Arrow key buttons for touch devices
✅ **Auto-reconnect** - Both web and Android app reconnect automatically
✅ **ANSI colors** - Full color terminal support
✅ **Responsive** - Terminal resizes with window
✅ **Session persistence** - Terminal maintains context

## 📞 Need Help?

Check the files:
- [`server.js`](server.js) - Server configuration
- [`public/index.html`](public/index.html) - Web interface with mobile controls
- [`android-app/REMOTE_SETUP.md`](android-app/REMOTE_SETUP.md) - Detailed Android guide
- [`android-app/app/src/main/java/com/terminal/remoteshell/RemoteTerminalClient.kt`](android-app/app/src/main/java/com/terminal/remoteshell/RemoteTerminalClient.kt) - Android WebSocket client

Your terminal is ready for remote access! 🚀
