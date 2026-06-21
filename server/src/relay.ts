import type { ServerWebSocket } from "bun";
import {
  validateMessage,
  isCommand,
  isStatus,
  isPreviewFrame,
  isJoinRoom,
  type RoomJoinedMessage,
  type PeerJoinedMessage,
  type PeerLeftMessage,
  type ErrorMessage,
  type PongMessage,
} from "./protocol";
import type { RoomManager } from "./rooms";
import type { StreamRelay } from "./stream-relay";

const MAX_MESSAGES_PER_SECOND = 20;
const MAX_PREVIEW_FRAME_BYTES = 500 * 1024;

const rateLimitMap = new WeakMap<ServerWebSocket, number[]>();

function checkRateLimit(ws: ServerWebSocket): boolean {
  const now = Date.now();
  let timestamps = rateLimitMap.get(ws);
  if (!timestamps) {
    timestamps = [];
    rateLimitMap.set(ws, timestamps);
  }
  const cutoff = now - 1000;
  while (timestamps.length > 0 && timestamps[0] <= cutoff) {
    timestamps.shift();
  }
  if (timestamps.length >= MAX_MESSAGES_PER_SECOND) {
    return false;
  }
  timestamps.push(now);
  return true;
}

function send(ws: ServerWebSocket, data: object): void {
  try {
    ws.send(JSON.stringify(data));
  } catch (err) {
    console.error("[Relay] Failed to send message:", err);
  }
}

function sendError(ws: ServerWebSocket, message: string): void {
  send(ws, { type: "error", message } satisfies ErrorMessage);
}

export function handleMessage(
  ws: ServerWebSocket,
  raw: string,
  roomManager: RoomManager,
  streamRelay: StreamRelay
): void {
  if (!checkRateLimit(ws)) {
    sendError(ws, "Rate limit exceeded");
    ws.close(1008, "Rate limit exceeded");
    return;
  }

  const msg = validateMessage(raw);
  if (!msg) {
    sendError(ws, "Invalid message format");
    return;
  }

  switch (msg.type) {
    case "join_room": {
      const result = roomManager.joinRoom(msg.room, msg.role, ws, msg.secret);
      if (!result) {
        if (msg.role === "controller") {
          sendError(ws, "Invalid room or secret");
        } else {
          sendError(ws, "Room full or role already taken");
        }
        return;
      }

      const { room, roomSecret } = result;
      const joinedMsg: RoomJoinedMessage = {
        type: "room_joined",
        room: room.code,
        role: msg.role,
        peers: room.peerCount,
      };
      if (msg.role === "recorder") {
        (joinedMsg as any).roomSecret = roomSecret;
      }
      send(ws, joinedMsg);

      const other = room.getOther(ws);
      if (other) {
        const peerMsg: PeerJoinedMessage = {
          type: "peer_joined",
          role: msg.role,
        };
        send(other, peerMsg);
      }
      break;
    }

    case "command": {
      if (!isCommand(msg)) break;
      const room = roomManager.getRoomForWs(ws);
      if (!room) {
        sendError(ws, "Not in a room");
        return;
      }
      if (room.controller !== ws) {
        sendError(ws, "Only controller can send commands");
        return;
      }
      if (room.recorder) {
        send(room.recorder, msg);
      } else {
        sendError(ws, "Recorder not connected");
      }
      break;
    }

    case "status": {
      if (!isStatus(msg)) break;
      const room = roomManager.getRoomForWs(ws);
      if (!room) return;
      if (room.recorder !== ws) return;
      if (room.controller) {
        send(room.controller, msg);
      }
      break;
    }

    case "preview_frame": {
      if (!isPreviewFrame(msg)) break;
      if (msg.data.length > MAX_PREVIEW_FRAME_BYTES) {
        sendError(ws, "Preview frame data too large");
        return;
      }
      const room = roomManager.getRoomForWs(ws);
      if (!room) return;
      if (room.recorder !== ws) return;
      streamRelay.pushFrame(room, msg.data, msg.timestamp);
      break;
    }

    case "ping": {
      const pong: PongMessage = { type: "pong" };
      send(ws, pong);
      break;
    }

    default:
      sendError(ws, "Unknown message type");
  }
}

export function handleClose(
  ws: ServerWebSocket,
  roomManager: RoomManager,
  streamRelay: StreamRelay
): void {
  rateLimitMap.delete(ws);
  const roomSet = new Set(roomManager.getRoomMemberships(ws));

  for (const code of roomSet) {
    const room = roomManager.getRoom(code);
    if (!room) continue;

    const role = room.getRole(ws);
    const other = room.getOther(ws);

    roomManager.leaveRoom(code, ws);
    streamRelay.removeRoom(code);

    if (other && role) {
      const leftMsg: PeerLeftMessage = {
        type: "peer_left",
        role,
      };
      send(other, leftMsg);
    }
  }
}
