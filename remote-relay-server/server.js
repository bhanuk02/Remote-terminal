const express = require("express");
const http = require("http");
const { WebSocketServer } = require("ws");
const crypto = require("crypto");

const app = express();
const server = http.createServer(app);
const wss = new WebSocketServer({ server, path: "/tunnel" });

// Store registered local servers by secret key
const tunnels = new Map(); // key -> { ws, pending: Map<requestId, {res, timer}> }

const TIMEOUT_MS = 30000;

// --- WebSocket: local server registers here ---
wss.on("connection", (ws, req) => {
  const key = new URL(req.url, "http://localhost").searchParams.get("key");
  if (!key) {
    ws.close(4001, "Missing ?key= parameter");
    return;
  }

  console.log(`[tunnel] Local server registered with key: ${key.slice(0, 8)}...`);
  tunnels.set(key, { ws, pending: new Map() });

  ws.on("message", (data) => {
    try {
      const msg = JSON.parse(data);
      // msg = { requestId, statusCode, headers, body }
      const tunnel = tunnels.get(key);
      if (!tunnel) return;

      const pending = tunnel.pending.get(msg.requestId);
      if (!pending) return;

      clearTimeout(pending.timer);
      tunnel.pending.delete(msg.requestId);

      pending.res.status(msg.statusCode || 200);
      if (msg.headers) {
        Object.entries(msg.headers).forEach(([k, v]) => {
          if (k.toLowerCase() !== "transfer-encoding") {
            pending.res.set(k, v);
          }
        });
      }
      pending.res.send(msg.body || "");
    } catch (err) {
      console.error("[tunnel] Bad message from local server:", err.message);
    }
  });

  ws.on("close", () => {
    console.log(`[tunnel] Local server disconnected: ${key.slice(0, 8)}...`);
    const tunnel = tunnels.get(key);
    if (tunnel) {
      // Reject all pending requests
      for (const [, p] of tunnel.pending) {
        clearTimeout(p.timer);
        p.res.status(502).json({ error: "Local server disconnected" });
      }
      tunnels.delete(key);
    }
  });

  ws.on("error", (err) => {
    console.error("[tunnel] WebSocket error:", err.message);
  });
});

// --- Health check ---
app.get("/health", (req, res) => {
  res.json({
    status: "ok",
    tunnels: tunnels.size,
  });
});

// --- Proxy: app calls this, gets forwarded to local server ---
// Route: /proxy/:key/*
app.all("/proxy/:key/*", express.raw({ type: "*/*", limit: "10mb" }), (req, res) => {
  const { key } = req.params;
  const tunnel = tunnels.get(key);

  if (!tunnel || tunnel.ws.readyState !== 1) {
    return res.status(502).json({ error: "Local server not connected" });
  }

  const requestId = crypto.randomUUID();
  // Strip /proxy/:key from the path
  const forwardPath = req.originalUrl.replace(`/proxy/${key}`, "") || "/";

  const payload = {
    requestId,
    method: req.method,
    path: forwardPath,
    headers: req.headers,
    body: req.body ? req.body.toString("base64") : null,
  };

  // Set timeout
  const timer = setTimeout(() => {
    tunnel.pending.delete(requestId);
    res.status(504).json({ error: "Local server timeout" });
  }, TIMEOUT_MS);

  tunnel.pending.set(requestId, { res, timer });

  try {
    tunnel.ws.send(JSON.stringify(payload));
  } catch (err) {
    clearTimeout(timer);
    tunnel.pending.delete(requestId);
    res.status(502).json({ error: "Failed to forward request" });
  }
});

// Also handle /proxy/:key (no trailing path)
app.all("/proxy/:key", express.raw({ type: "*/*", limit: "10mb" }), (req, res) => {
  const { key } = req.params;
  const tunnel = tunnels.get(key);

  if (!tunnel || tunnel.ws.readyState !== 1) {
    return res.status(502).json({ error: "Local server not connected" });
  }

  const requestId = crypto.randomUUID();

  const payload = {
    requestId,
    method: req.method,
    path: "/",
    headers: req.headers,
    body: req.body ? req.body.toString("base64") : null,
  };

  const timer = setTimeout(() => {
    tunnel.pending.delete(requestId);
    res.status(504).json({ error: "Local server timeout" });
  }, TIMEOUT_MS);

  tunnel.pending.set(requestId, { res, timer });

  try {
    tunnel.ws.send(JSON.stringify(payload));
  } catch (err) {
    clearTimeout(timer);
    tunnel.pending.delete(requestId);
    res.status(502).json({ error: "Failed to forward request" });
  }
});

const PORT = process.env.PORT || 8080;
server.listen(PORT, () => {
  console.log(`Remote relay server listening on port ${PORT}`);
});
