# Deploy Relay Server to Render.com

## 🔧 Updated Server

The relay server has been updated to properly handle WebSocket upgrades on Render.com.

## 📤 How to Redeploy to Render.com

### Method 1: GitHub Auto-Deploy (Recommended)

1. **Push changes to GitHub:**
   ```bash
   cd /Users/bhanu.kandregula@grofers.com/Downloads/pp
   git add relay-server/
   git commit -m "Fix WebSocket upgrade handling for Render"
   git push
   ```

2. **Render will auto-deploy:**
   - Go to https://dashboard.render.com
   - Find your service: `relay-service-x0uz`
   - It should auto-deploy the changes
   - Wait for "Live" status

### Method 2: Manual Upload

1. **Go to Render Dashboard:**
   - https://dashboard.render.com

2. **Select your service:**
   - Click on `relay-service-x0uz`

3. **Manual Deploy:**
   - Click "Manual Deploy" → "Deploy latest commit"
   - Or upload the `relay-server` folder directly

### Method 3: Render CLI

```bash
# Install Render CLI
npm install -g @render/cli

# Login
render login

# Deploy
cd relay-server
render deploy
```

## ✅ Verify Deployment

After deployment completes:

```bash
# Test health endpoint
curl https://relay-service-x0uz.onrender.com/health

# Should return:
# {"status":"ok","terminals":0,"clients":0}
```

## 🚀 Test WebSocket Connection

```bash
cd /Users/bhanu.kandregula@grofers.com/Downloads/pp
RELAY_SERVER=wss://relay-service-x0uz.onrender.com node relay-client.js
```

Should now connect successfully! ✅

## 🔍 What Was Fixed

**Before:**
```javascript
const wss = new WebSocket.Server({ server });
```
- WebSocket server attached directly to HTTP server
- Render.com had issues with automatic upgrade handling

**After:**
```javascript
const wss = new WebSocket.Server({ noServer: true });
server.on('upgrade', (request, socket, head) => {
    wss.handleUpgrade(request, socket, head, (ws) => {
        wss.emit('connection', ws, request);
    });
});
```
- Manual WebSocket upgrade handling
- Works better with Render.com's routing
