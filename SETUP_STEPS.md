
# Setup Steps

## VPS

```bash
scp -r relay-server/ user@YOUR_VPS_IP:/home/user/
ssh user@YOUR_VPS_IP
cd relay-server
npm install express ws
node server.js
```

## Local Machine

```bash
export RELAY_SERVER=ws://YOUR_VPS_IP:8080
export RELAY_USERNAME=admin
node server.js
```

## Android App

URL: ws://YOUR_VPS_IP:8080
Username: admin
Password: secure123
