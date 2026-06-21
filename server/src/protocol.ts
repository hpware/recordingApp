export const MAX_CMD_LENGTH = 50;
export const MAX_PARAM_LENGTH = 200;
export const MAX_ROOM_CODE_LENGTH = 10;
export const MAX_SECRET_LENGTH = 64;

export interface JoinRoomMessage {
  type: "join_room";
  room: string;
  role: "recorder" | "controller";
  secret?: string;
}

export interface CommandMessage {
  type: "command";
  cmd: string;
  label?: string;
  lens?: string;
  resolution?: string;
}

export interface StatusMessage {
  type: "status";
  recording: boolean;
  elapsed: number;
  lens: string;
  resolution: string;
  faceDetected: boolean;
  faceCount: number;
}

export interface PreviewFrameMessage {
  type: "preview_frame";
  data: string;
  timestamp: number;
}

export interface RoomJoinedMessage {
  type: "room_joined";
  room: string;
  role: "recorder" | "controller";
  peers: number;
}

export interface PeerJoinedMessage {
  type: "peer_joined";
  role: "recorder" | "controller";
}

export interface PeerLeftMessage {
  type: "peer_left";
  role: "recorder" | "controller";
}

export interface ErrorMessage {
  type: "error";
  message: string;
}

export interface PingMessage {
  type: "ping";
}

export interface PongMessage {
  type: "pong";
}

export type MessageType =
  | JoinRoomMessage
  | CommandMessage
  | StatusMessage
  | PreviewFrameMessage
  | RoomJoinedMessage
  | PeerJoinedMessage
  | PeerLeftMessage
  | ErrorMessage
  | PingMessage
  | PongMessage;

export function validateMessage(raw: string): MessageType | null {
  try {
    const msg = JSON.parse(raw);
    if (!msg || typeof msg !== "object" || typeof msg.type !== "string") {
      return null;
    }
    switch (msg.type) {
      case "join_room":
        if (typeof msg.room !== "string" || !msg.room.trim()) return null;
        if (msg.room.length > MAX_ROOM_CODE_LENGTH) return null;
        if (!/^[a-zA-Z0-9]{4,10}$/.test(msg.room)) return null;
        if (msg.role !== "recorder" && msg.role !== "controller") return null;
        if (msg.role === "controller") {
          if (typeof msg.secret !== "string" || !msg.secret.trim()) return null;
          if (msg.secret.length > MAX_SECRET_LENGTH) return null;
          if (!/^[0-9a-f]{64}$/.test(msg.secret)) return null;
        }
        return msg as JoinRoomMessage;
      case "command":
        if (typeof msg.cmd !== "string" || !msg.cmd.trim()) return null;
        if (msg.cmd.length > MAX_CMD_LENGTH) return null;
        if (typeof msg.label === "string" && msg.label.length > MAX_PARAM_LENGTH) return null;
        if (typeof msg.lens === "string" && msg.lens.length > MAX_PARAM_LENGTH) return null;
        if (typeof msg.resolution === "string" && msg.resolution.length > MAX_PARAM_LENGTH) return null;
        return msg as CommandMessage;
      case "status":
        if (typeof msg.recording !== "boolean") return null;
        if (typeof msg.elapsed !== "number") return null;
        if (typeof msg.lens !== "string") return null;
        if (msg.lens.length > MAX_PARAM_LENGTH) return null;
        if (typeof msg.resolution !== "string") return null;
        if (msg.resolution.length > MAX_PARAM_LENGTH) return null;
        if (typeof msg.faceDetected !== "boolean") return null;
        if (typeof msg.faceCount !== "number") return null;
        return msg as StatusMessage;
      case "preview_frame":
        if (typeof msg.data !== "string") return null;
        if (typeof msg.timestamp !== "number") return null;
        return msg as PreviewFrameMessage;
      case "ping":
        return msg as PingMessage;
      default:
        return null;
    }
  } catch {
    return null;
  }
}

export function isCommand(msg: MessageType): msg is CommandMessage {
  return msg.type === "command";
}

export function isStatus(msg: MessageType): msg is StatusMessage {
  return msg.type === "status";
}

export function isPreviewFrame(msg: MessageType): msg is PreviewFrameMessage {
  return msg.type === "preview_frame";
}

export function isJoinRoom(msg: MessageType): msg is JoinRoomMessage {
  return msg.type === "join_room";
}
