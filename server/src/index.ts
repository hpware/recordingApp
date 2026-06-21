import type { ServerWebSocket } from "bun";
import { RoomManager } from "./rooms";
import { StreamRelay } from "./stream-relay";
import { handleMessage, handleClose } from "./relay";
import { readFileSync } from "fs";

const PORT = Number(process.env.PORT) || 3001;
const ADMIN_SECRET = process.env.ADMIN_SECRET;
const roomManager = new RoomManager();
const streamRelay = new StreamRelay(15);

const connectionIds = new WeakMap<ServerWebSocket, string>();
const wsIpMap = new WeakMap<ServerWebSocket, string>();
const ipConnectionCounts = new Map<string, number>();
const MAX_CONNECTIONS_PER_IP = 3;

function generateConnectionId(): string {
  return crypto.getRandomValues(new Uint8Array(8))
    .reduce((acc, b) => acc + b.toString(16).padStart(2, "0"), "");
}

function extractIp(req: Request): string {
  const forwarded = req.headers.get("x-forwarded-for");
  if (forwarded) return forwarded.split(",")[0].trim();
  return "unknown";
}

const HEALTH_HEADERS: Record<string, string> = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type",
};

function jsonResponse(data: object, status = 200, extraHeaders?: Record<string, string>): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json",
      ...extraHeaders,
    },
  });
}

const tlsConfig = (() => {
  const certPath = process.env.TLS_CERT;
  const keyPath = process.env.TLS_KEY;
  if (certPath && keyPath) {
    try {
      return {
        cert: readFileSync(certPath, "utf-8"),
        key: readFileSync(keyPath, "utf-8"),
      };
    } catch (err) {
      console.error("[TLS] Failed to read certificate files:", err);
      process.exit(1);
    }
  }
  console.warn("[SECURITY] Running without TLS — connections are unencrypted");
  return undefined;
})();

let pendingIp: string | null = null;

const server = Bun.serve({
  port: PORT,
  ...(tlsConfig ? { tls: tlsConfig } : {}),
  fetch(req, server) {
    const url = new URL(req.url);

    if (req.method === "OPTIONS") {
      if (url.pathname === "/health" || url.pathname === "/") {
        return new Response(null, { status: 204, headers: HEALTH_HEADERS });
      }
      return new Response(null, { status: 204 });
    }

    if (url.pathname === "/ws") {
      const ip = extractIp(req);
      const count = ipConnectionCounts.get(ip) ?? 0;
      if (count >= MAX_CONNECTIONS_PER_IP) {
        return jsonResponse({ error: "Too many connections" }, 429);
      }
      pendingIp = ip;
      const upgraded = server.upgrade(req);
      if (!upgraded) {
        pendingIp = null;
        return new Response("WebSocket upgrade failed", { status: 400 });
      }
      return undefined;
    }

    if (url.pathname === "/" || url.pathname === "/health") {
      return jsonResponse({ status: "ok", rooms: roomManager.rooms.size }, 200, HEALTH_HEADERS);
    }

    if (url.pathname === "/rooms") {
      if (!ADMIN_SECRET) {
        return jsonResponse({ error: "Not found" }, 404);
      }
      const providedSecret = url.searchParams.get("secret");
      if (!providedSecret || providedSecret !== ADMIN_SECRET) {
        return jsonResponse({ error: "Not found" }, 404);
      }
      const rooms = Array.from(roomManager.rooms.entries()).map(([code, room]) => ({
        code,
        hasRecorder: !!room.recorder,
        hasController: !!room.controller,
        peers: room.peerCount,
      }));
      return jsonResponse({ rooms });
    }

    return jsonResponse({ error: "Not found" }, 404);
  },
  websocket: {
    open(ws: ServerWebSocket) {
      const ip = pendingIp ?? "unknown";
      pendingIp = null;
      wsIpMap.set(ws, ip);
      const count = ipConnectionCounts.get(ip) ?? 0;
      ipConnectionCounts.set(ip, count + 1);

      const connId = generateConnectionId();
      connectionIds.set(ws, connId);
      console.log(`[WS] Client connected (id=${connId})`);
    },
    message(ws: ServerWebSocket, message: string | Buffer) {
      if (typeof message !== "string") return;
      handleMessage(ws, message, roomManager, streamRelay);
    },
    close(ws: ServerWebSocket) {
      const connId = connectionIds.get(ws) ?? "unknown";
      console.log(`[WS] Client disconnected (id=${connId})`);

      const ip = wsIpMap.get(ws);
      if (ip) {
        const count = ipConnectionCounts.get(ip) ?? 1;
        if (count <= 1) {
          ipConnectionCounts.delete(ip);
        } else {
          ipConnectionCounts.set(ip, count - 1);
        }
      }

      handleClose(ws, roomManager, streamRelay);
    },
    maxPayloadSize: 1_048_576,
  } as any,
});

const protocol = tlsConfig ? "https" : "http";
console.log(`Relay server running on ${protocol}://localhost:${PORT}`);

function shutdown() {
  console.log("\nShutting down...");
  server.stop();
  process.exit(0);
}

process.on("SIGINT", shutdown);
process.on("SIGTERM", shutdown);
