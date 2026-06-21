import type { ServerWebSocket } from "bun";
import type { Room } from "./rooms";

export class StreamRelay {
  private lastFrameTime = new Map<string, number>();
  private readonly minIntervalMs: number;

  constructor(maxFps: number = 15) {
    this.minIntervalMs = 1000 / maxFps;
  }

  pushFrame(room: Room, frameData: string, timestamp: number): void {
    const controller = room.controller;
    if (!controller) return;

    const now = Date.now();
    const lastTime = this.lastFrameTime.get(room.code) ?? 0;
    if (now - lastTime < this.minIntervalMs) return;

    this.lastFrameTime.set(room.code, now);

    try {
      controller.send(
        JSON.stringify({
          type: "preview_frame",
          data: frameData,
          timestamp,
        })
      );
    } catch (err) {
      console.error(`[StreamRelay] Failed to send frame to room ${room.code}:`, err);
    }
  }

  removeRoom(code: string): void {
    this.lastFrameTime.delete(code);
  }
}
