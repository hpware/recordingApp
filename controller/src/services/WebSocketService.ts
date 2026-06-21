import { encodeCommand } from './CommandProtocol';
import { decodeStatus } from './CommandProtocol';
import type { ConnectionState } from '../types';

export type WsConnectionStateCallback = (state: ConnectionState) => void;
export type WsStatusCallback = (raw: string) => void;
export type WsLogCallback = (message: string, type: 'sent' | 'received' | 'info' | 'error') => void;

export class WebSocketService {
  private ws: WebSocket | null = null;
  private connectionState: ConnectionState = 'disconnected';
  private connectionStateCallback: WsConnectionStateCallback | null = null;
  private statusCallback: WsStatusCallback | null = null;
  private logCallback: WsLogCallback | null = null;
  private heartbeatInterval: ReturnType<typeof setInterval> | null = null;
  private reconnectAttempts = 0;
  private maxReconnectAttempts = 5;
  private reconnectTimeout: ReturnType<typeof setTimeout> | null = null;
  private serverUrl = '';
  private roomId = '';
  private roomSecret = '';

  getConnectionState(): ConnectionState {
    return this.connectionState;
  }
  private isManualDisconnect = false;

  onConnectionStateChange(callback: WsConnectionStateCallback): void {
    this.connectionStateCallback = callback;
  }

  onStatusUpdate(callback: WsStatusCallback): void {
    this.statusCallback = callback;
  }

  onLog(callback: WsLogCallback): void {
    this.logCallback = callback;
  }

  private emitConnectionState(state: ConnectionState): void {
    this.connectionState = state;
    this.connectionStateCallback?.(state);
  }

  private log(message: string, type: 'sent' | 'received' | 'info' | 'error'): void {
    this.logCallback?.(message, type);
  }

  async connect(serverUrl: string, roomId: string, roomSecret?: string): Promise<void> {
    this.serverUrl = serverUrl;
    this.roomId = roomId;
    this.roomSecret = roomSecret || '';
    this.isManualDisconnect = false;
    this.reconnectAttempts = 0;

    return this.doConnect();
  }

  private doConnect(): Promise<void> {
    return new Promise((resolve, reject) => {
      const wsUrl = `${this.serverUrl}/ws`;
      this.log(`Connecting to ${wsUrl}...`, 'info');
      this.emitConnectionState('connecting');

      try {
        this.ws = new WebSocket(wsUrl);
      } catch (error) {
        this.emitConnectionState('disconnected');
        const msg = error instanceof Error ? error.message : 'Invalid URL';
        this.log(`Connection error: ${msg}`, 'error');
        reject(error);
        return;
      }

      const connectTimeout = setTimeout(() => {
        this.ws?.close();
        this.emitConnectionState('disconnected');
        this.log('Connection timeout', 'error');
        reject(new Error('Connection timeout'));
      }, 10000);

      this.ws.onopen = () => {
        clearTimeout(connectTimeout);
        this.reconnectAttempts = 0;
        this.emitConnectionState('connected');
        this.log('Connected via WebSocket', 'info');
        this.startHeartbeat();

        if (this.roomId) {
          if (this.roomSecret) {
            this.sendJoinRoomWithSecret(this.roomId, this.roomSecret);
          } else {
            this.sendJoinRoom(this.roomId);
          }
        }
        resolve();
      };

      this.ws.onmessage = (event) => {
        this.handleMessage(event.data);
      };

      this.ws.onerror = (event) => {
        clearTimeout(connectTimeout);
        this.log(`WebSocket error: ${event.message || 'unknown'}`, 'error');
      };

      this.ws.onclose = (event) => {
        clearTimeout(connectTimeout);
        this.stopHeartbeat();

        if (!this.isManualDisconnect) {
          this.log(`Disconnected (code: ${event.code})`, 'info');
          this.emitConnectionState('disconnected');
          this.tryReconnect();
        } else {
          this.emitConnectionState('disconnected');
        }
      };
    });
  }

  private handleMessage(data: string): void {
    const status = decodeStatus(data);
    if (status) {
      this.log(`Status update received`, 'received');
      this.statusCallback?.(data);
      return;
    }

    try {
      const msg = JSON.parse(data);
      if (msg.type === 'room_joined') {
        this.log(`Joined room: ${msg.roomId || this.roomId}`, 'info');
      } else if (msg.type === 'room_left') {
        this.log(`Left room`, 'info');
      } else if (msg.type === 'peer_joined') {
        this.log(`Recorder joined`, 'info');
      } else if (msg.type === 'peer_left') {
        this.log(`Recorder disconnected`, 'info');
      } else if (msg.type === 'pong') {
        // heartbeat response
      } else {
        this.log(`Received: ${data.substring(0, 100)}`, 'received');
      }
    } catch {
      this.log(`Raw: ${data.substring(0, 100)}`, 'received');
    }
  }

  private startHeartbeat(): void {
    this.stopHeartbeat();
    this.heartbeatInterval = setInterval(() => {
      if (this.ws?.readyState === WebSocket.OPEN) {
        this.ws.send(JSON.stringify({ type: 'ping' }));
      }
    }, 15000);
  }

  private stopHeartbeat(): void {
    if (this.heartbeatInterval) {
      clearInterval(this.heartbeatInterval);
      this.heartbeatInterval = null;
    }
  }

  private tryReconnect(): void {
    if (this.isManualDisconnect) return;
    if (this.reconnectAttempts >= this.maxReconnectAttempts) {
      this.log('Max reconnect attempts reached', 'error');
      return;
    }

    this.reconnectAttempts++;
    const delay = Math.min(1000 * Math.pow(2, this.reconnectAttempts), 30000);
    this.log(`Reconnecting in ${delay / 1000}s (attempt ${this.reconnectAttempts})...`, 'info');
    this.emitConnectionState('reconnecting');

    this.reconnectTimeout = setTimeout(() => {
      this.doConnect().catch(() => {});
    }, delay);
  }

  sendCommand(cmd: string, params?: Record<string, string>): void {
    if (this.ws?.readyState !== WebSocket.OPEN) {
      this.log('Cannot send: not connected', 'error');
      return;
    }

    const message = encodeCommand(cmd, params);
    this.ws.send(message);
    this.log(`Sent: ${cmd}`, 'sent');
  }

  sendJoinRoom(roomId: string): void {
    if (this.ws?.readyState !== WebSocket.OPEN) return;
    const msg = JSON.stringify({ type: 'join_room', room: roomId });
    this.ws.send(msg);
    this.log(`Joining room: ${roomId}`, 'info');
  }

  sendJoinRoomWithSecret(roomId: string, secret: string): void {
    if (this.ws?.readyState !== WebSocket.OPEN) return;
    const msg = JSON.stringify({ type: 'join_room', room: roomId, role: 'controller', secret });
    this.ws.send(msg);
    this.log(`Joining room: ${roomId} (authenticated)`, 'info');
  }

  disconnect(): void {
    this.isManualDisconnect = true;
    this.stopHeartbeat();

    if (this.reconnectTimeout) {
      clearTimeout(this.reconnectTimeout);
      this.reconnectTimeout = null;
    }

    this.ws?.close();
    this.ws = null;
    this.emitConnectionState('disconnected');
    this.log('Disconnected', 'info');
  }

  isConnected(): boolean {
    return this.ws?.readyState === WebSocket.OPEN;
  }
}

export function createWebSocketService(): WebSocketService {
  return new WebSocketService();
}

export const webSocketService = new WebSocketService();
export default WebSocketService;
