const WebSocket = require("ws");
const http = require("http");

// --- Configuration ---
const REMOTE_SERVER = process.env.REMOTE_SERVER || "wss://your-app.onrender.com";
const TUNNEL_KEY = process.env.TUNNEL_KEY || "my-secret-key-change-me";
const LOCAL_PORT = process.env.LOCAL_PORT || 3000;
const LOCAL_HOST = process.env.LOCAL_HOST || "127.0.0.1";

let ws;
let reconnectTimer;

function connect() {
  const url = `${REMOTE_SERVER}/tunnel?key=${TUNNEL_KEY}`;
  console.log(`[tunnel] Connecting to ${REMOTE_SERVER}...`);

  ws = new WebSocket(url);

  ws.on("open", () => {
    console.log("[tunnel] Connected! Your local server is now accessible remotely.");
    console.log(`[tunnel] Remote URL: ${REMOTE_SERVER.replace("wss://", "https://").replace("ws://", "http://")}/proxy/${TUNNEL_KEY}/`);
  });

  ws.on("message", (data) => {
    try {
      const msg = JSON.parse(data);
      // msg = { requestId, method, path, headers, body }
      forwardToLocal(msg);
    } catch (err) {
      console.error("[tunnel] Bad message:", err.message);
    }
  });

  ws.on("close", () => {
    console.log("[tunnel] Disconnected. Reconnecting in 3s...");
    scheduleReconnect();
  });

  ws.on("error", (err) => {
    console.error("[tunnel] Error:", err.message);
    ws.close();
  });
}

function scheduleReconnect() {
  if (reconnectTimer) clearTimeout(reconnectTimer);
  reconnectTimer = setTimeout(connect, 3000);
}

function forwardToLocal(msg) {
  const { requestId, method, path, headers, body } = msg;

  // Build request options for local server
  const options = {
    hostname: LOCAL_HOST,
    port: LOCAL_PORT,
    path: path || "/",
    method: method || "GET",
    headers: {},
  };

  // Forward relevant headers (skip host, connection, etc.)
  if (headers) {
    const skip = new Set(["host", "connection", "upgrade", "content-length"]);
    Object.entries(headers).forEach(([k, v]) => {
      if (!skip.has(k.toLowerCase())) {
        options.headers[k] = v;
      }
    });
  }

  // Decode body if present
  let bodyBuffer = null;
  if (body) {
    bodyBuffer = Buffer.from(body, "base64");
    options.headers["content-length"] = bodyBuffer.length;
  }

  const localReq = http.request(options, (localRes) => {
    const chunks = [];
    localRes.on("data", (chunk) => chunks.push(chunk));
    localRes.on("end", () => {
      const responseBody = Buffer.concat(chunks).toString();
      const response = {
        requestId,
        statusCode: localRes.statusCode,
        headers: localRes.headers,
        body: responseBody,
      };

      try {
        if (ws.readyState === WebSocket.OPEN) {
          ws.send(JSON.stringify(response));
        }
      } catch (err) {
        console.error("[tunnel] Failed to send response:", err.message);
      }
    });
  });

  localReq.on("error", (err) => {
    console.error(`[tunnel] Local request failed: ${err.message}`);
    const response = {
      requestId,
      statusCode: 502,
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ error: "Local server error", details: err.message }),
    };
    try {
      if (ws.readyState === WebSocket.OPEN) {
        ws.send(JSON.stringify(response));
      }
    } catch (e) {
      // ignore
    }
  });

  if (bodyBuffer) {
    localReq.write(bodyBuffer);
  }
  localReq.end();
}

// Start
connect();

// Graceful shutdown
process.on("SIGINT", () => {
  console.log("\n[tunnel] Shutting down...");
  if (ws) ws.close();
  process.exit(0);
});
