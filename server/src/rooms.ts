import type { ServerWebSocket } from "bun";

export interface RoomMember {
  ws: ServerWebSocket;
  role: "recorder" | "controller";
}

export class Room {
  readonly code: string;
  readonly roomSecret: string;
  recorder: ServerWebSocket | null = null;
  controller: ServerWebSocket | null = null;

  constructor(code: string, roomSecret: string) {
    this.code = code;
    this.roomSecret = roomSecret;
  }

  get peerCount(): number {
    let count = 0;
    if (this.recorder) count++;
    if (this.controller) count++;
    return count;
  }

  isEmpty(): boolean {
    return this.peerCount === 0;
  }

  getOther(ws: ServerWebSocket): ServerWebSocket | null {
    if (this.recorder === ws) return this.controller;
    if (this.controller === ws) return this.recorder;
    return null;
  }

  getRole(ws: ServerWebSocket): "recorder" | "controller" | null {
    if (this.recorder === ws) return "recorder";
    if (this.controller === ws) return "controller";
    return null;
  }

  remove(ws: ServerWebSocket): "recorder" | "controller" | null {
    if (this.recorder === ws) {
      this.recorder = null;
      return "recorder";
    }
    if (this.controller === ws) {
      this.controller = null;
      return "controller";
    }
    return null;
  }
}

export class RoomManager {
  rooms = new Map<string, Room>();
  private wsToRooms = new Map<ServerWebSocket, Set<string>>();

  createRoom(code: string): { room: Room; roomSecret: string } {
    const roomSecret = crypto.getRandomValues(new Uint8Array(32))
      .reduce((acc, b) => acc + b.toString(16).padStart(2, "0"), "");
    const room = new Room(code, roomSecret);
    this.rooms.set(code, room);
    return { room, roomSecret };
  }

  joinRoom(
    code: string,
    role: "recorder" | "controller",
    ws: ServerWebSocket,
    secret?: string
  ): { room: Room; roomSecret: string } | null {
    let room = this.rooms.get(code);
    let roomSecret: string;

    if (!room) {
      if (role !== "recorder") return null;
      const created = this.createRoom(code);
      room = created.room;
      roomSecret = created.roomSecret;
    } else {
      roomSecret = room.roomSecret;
      if (role === "controller") {
        if (!secret || secret !== room.roomSecret) return null;
      }
    }

    if (role === "recorder") {
      if (room.recorder) return null;
      room.recorder = ws;
    } else {
      if (room.controller) return null;
      room.controller = ws;
    }

    let roomSet = this.wsToRooms.get(ws);
    if (!roomSet) {
      roomSet = new Set();
      this.wsToRooms.set(ws, roomSet);
    }
    roomSet.add(code);

    return { room, roomSecret };
  }

  leaveRoom(code: string, ws: ServerWebSocket): void {
    const room = this.rooms.get(code);
    if (!room) return;

    room.remove(ws);

    const roomSet = this.wsToRooms.get(ws);
    if (roomSet) {
      roomSet.delete(code);
      if (roomSet.size === 0) {
        this.wsToRooms.delete(ws);
      }
    }

    if (room.isEmpty()) {
      this.rooms.delete(code);
    }
  }

  leaveAll(ws: ServerWebSocket): string[] {
    const roomSet = this.wsToRooms.get(ws);
    if (!roomSet) return [];

    const leftRooms: string[] = [];
    for (const code of roomSet) {
      const room = this.rooms.get(code);
      if (room) {
        room.remove(ws);
        if (room.isEmpty()) {
          this.rooms.delete(code);
        }
        leftRooms.push(code);
      }
    }
    this.wsToRooms.delete(ws);
    return leftRooms;
  }

  getRoom(code: string): Room | undefined {
    return this.rooms.get(code);
  }

  getRoomMemberships(ws: ServerWebSocket): Set<string> {
    return this.wsToRooms.get(ws) ?? new Set();
  }

  getRoomForWs(ws: ServerWebSocket): Room | undefined {
    const roomSet = this.wsToRooms.get(ws);
    if (!roomSet || roomSet.size === 0) return undefined;
    const firstCode = roomSet.values().next().value;
    return firstCode ? this.rooms.get(firstCode) : undefined;
  }

  generateRoomCode(): string {
    const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    let code: string;
    do {
      code = "";
      for (let i = 0; i < 6; i++) {
        code += chars[Math.floor(Math.random() * chars.length)];
      }
    } while (this.rooms.has(code));
    return code;
  }
}
