import { bleService } from './BleService';
import { webSocketService, WebSocketService, createWebSocketService } from './WebSocketService';
import { encodeBleCommand, encodeCommand } from './CommandProtocol';
import type { ConnectionMode, ConnectionState, RecorderState, LogEntry, QrData, ConnectedDevice } from '../types';
import { useAppStore } from '../store/useAppStore';

export interface ConnectionConfig {
  serverUrl?: string;
  roomId?: string;
  roomSecret?: string;
  publicServerUrl?: string;
  deviceName?: string;
}

type StatusCallback = (state: Partial<RecorderState>) => void;
type ConnectionStateCallback = (state: ConnectionState) => void;
type LogCallback = (entry: Omit<LogEntry, 'id' | 'timestamp'>) => void;

interface DeviceConnection {
  ws: WebSocketService;
  config: ConnectionConfig;
  cleanupCallbacks: (() => void)[];
}

class ConnectionManager {
  private activeMode: ConnectionMode | null = null;
  private statusCallbacks: StatusCallback[] = [];
  private connectionCallbacks: ConnectionStateCallback[] = [];
  private logCallbacks: LogCallback[] = [];
  private deviceConnections: Map<string, DeviceConnection> = new Map();

  constructor() {
    this.setupBleListeners();
    this.setupWsListeners();
  }

  private setupBleListeners(): void {
    bleService.onConnectionStateChange((state) => {
      this.emitConnectionState(state);
    });

    bleService.onStatusUpdate((raw) => {
      try {
        const { parseBleStatus } = require('./CommandProtocol');
        const status = parseBleStatus(raw);
        if (status) {
          this.emitStatus({
            status: status.recording ? 'recording' : 'idle',
            elapsedMs: status.elapsed,
            currentLens: status.lens,
            resolution: status.resolution,
            faceDetected: status.faceDetected,
            faceCount: status.faceCount,
          });
        }
      } catch {}
    });

    bleService.onLog((message, type) => {
      this.emitLog({ message, type });
    });
  }

  private setupWsListeners(): void {
    webSocketService.onConnectionStateChange((state) => {
      this.emitConnectionState(state);
    });

    webSocketService.onStatusUpdate((raw) => {
      try {
        const { decodeStatus } = require('./CommandProtocol');
        const status = decodeStatus(raw);
        if (status) {
          this.emitStatus({
            status: status.recording ? 'recording' : 'idle',
            elapsedMs: status.elapsed,
            currentLens: status.lens,
            resolution: status.resolution,
            faceDetected: status.faceDetected,
            faceCount: status.faceCount,
          });
        }
      } catch {}
    });

    webSocketService.onLog((message, type) => {
      this.emitLog({ message, type });
    });
  }

  private emitStatus(partial: Partial<RecorderState>): void {
    useAppStore.getState().updateRecorderState(partial);
    this.statusCallbacks.forEach((cb) => cb(partial));
  }

  private emitConnectionState(state: ConnectionState): void {
    useAppStore.getState().setConnectionState(state);
    this.connectionCallbacks.forEach((cb) => cb(state));
  }

  private emitLog(entry: Omit<LogEntry, 'id' | 'timestamp'>): void {
    useAppStore.getState().addLogEntry(entry);
    this.logCallbacks.forEach((cb) => cb(entry));
  }

  async connectToDevice(deviceId: string, config: ConnectionConfig): Promise<void> {
    const existing = this.deviceConnections.get(deviceId);
    if (existing) {
      existing.ws.disconnect();
    }

    const ws = createWebSocketService();
    const cleanupCallbacks: (() => void)[] = [];

    ws.onConnectionStateChange((state) => {
      useAppStore.getState().updateDeviceState(deviceId, state);
    });

    ws.onStatusUpdate((raw) => {
      try {
        const { decodeStatus } = require('./CommandProtocol');
        const status = decodeStatus(raw);
        if (status) {
          const store = useAppStore.getState();
          if (store.activeDeviceId === deviceId) {
            this.emitStatus({
              status: status.recording ? 'recording' : 'idle',
              elapsedMs: status.elapsed,
              currentLens: status.lens,
              resolution: status.resolution,
              faceDetected: status.faceDetected,
              faceCount: status.faceCount,
            });
          }
        }
      } catch {}
    });

    ws.onLog((message, type) => {
      this.emitLog({ message, type });
    });

    this.deviceConnections.set(deviceId, { ws, config, cleanupCallbacks });

    const url = config.serverUrl || useAppStore.getState().wsServerUrl;
    const room = config.roomId || useAppStore.getState().wsRoomId;
    const secret = config.roomSecret || useAppStore.getState().wsRoomSecret;
    const publicUrl = config.publicServerUrl;

    // Try local URL first
    await ws.connect(url, room, secret);

    // If local URL fails and we have a public URL, try that
    if (publicUrl && ws.getConnectionState() === 'disconnected') {
      this.emitLog({ message: `Local connection failed, trying public URL...`, type: 'info' });
      await ws.connect(publicUrl, room, secret);
    }
  }

  disconnectDevice(deviceId: string): void {
    const conn = this.deviceConnections.get(deviceId);
    if (conn) {
      conn.cleanupCallbacks.forEach((cb) => cb());
      conn.ws.disconnect();
      this.deviceConnections.delete(deviceId);
    }
    useAppStore.getState().removeDevice(deviceId);
  }

  disconnectAll(): void {
    for (const [id, conn] of this.deviceConnections) {
      conn.cleanupCallbacks.forEach((cb) => cb());
      conn.ws.disconnect();
    }
    this.deviceConnections.clear();
  }

  sendCommandToDevice(deviceId: string, cmd: string, params?: Record<string, string>): void {
    const conn = this.deviceConnections.get(deviceId);
    if (conn) {
      conn.ws.sendCommand(cmd, params);
    }
  }

  broadcastCommand(cmd: string, params?: Record<string, string>): void {
    for (const [, conn] of this.deviceConnections) {
      conn.ws.sendCommand(cmd, params);
    }
  }

  async connect(mode: ConnectionMode, config?: ConnectionConfig): Promise<void> {
    this.activeMode = mode;

    if (mode === 'BLE') {
      const devices = await bleService.scanForDevices(5000);
      if (devices.length === 0) {
        throw new Error('No BLE devices found');
      }
      await bleService.connect(devices[0]);
    } else {
      const url = config?.serverUrl || useAppStore.getState().wsServerUrl;
      const room = config?.roomId || useAppStore.getState().wsRoomId;
      const secret = config?.roomSecret || useAppStore.getState().wsRoomSecret;
      await webSocketService.connect(url, room, secret);
    }
  }

  disconnect(): void {
    if (this.activeMode === 'BLE') {
      bleService.disconnect();
    } else {
      webSocketService.disconnect();
    }
    this.activeMode = null;
  }

  sendCommand(cmd: string, params?: Record<string, string>): void {
    const store = useAppStore.getState();
    const activeDeviceId = store.activeDeviceId;

    if (activeDeviceId && this.deviceConnections.has(activeDeviceId)) {
      this.sendCommandToDevice(activeDeviceId, cmd, params);
    } else if (this.activeMode === 'BLE') {
      const bleCmd = encodeBleCommand(cmd, params);
      bleService.sendCommand(bleCmd);
    } else {
      webSocketService.sendCommand(cmd, params);
    }
  }

  onStatusUpdate(callback: StatusCallback): () => void {
    this.statusCallbacks.push(callback);
    return () => {
      this.statusCallbacks = this.statusCallbacks.filter((cb) => cb !== callback);
    };
  }

  onConnectionStateChange(callback: ConnectionStateCallback): () => void {
    this.connectionCallbacks.push(callback);
    return () => {
      this.connectionCallbacks = this.connectionCallbacks.filter((cb) => cb !== callback);
    };
  }

  onLog(callback: LogCallback): () => void {
    this.logCallbacks.push(callback);
    return () => {
      this.logCallbacks = this.logCallbacks.filter((cb) => cb !== callback);
    };
  }

  isConnected(): boolean {
    const store = useAppStore.getState();
    const activeDeviceId = store.activeDeviceId;
    if (activeDeviceId && this.deviceConnections.has(activeDeviceId)) {
      return this.deviceConnections.get(activeDeviceId)!.ws.isConnected();
    }
    if (this.activeMode === 'BLE') return bleService.isConnected();
    if (this.activeMode === 'WEBSOCKET') return webSocketService.isConnected();
    return false;
  }

  getActiveMode(): ConnectionMode | null {
    return this.activeMode;
  }

  async connectFromQrData(qrData: QrData): Promise<string> {
    const store = useAppStore.getState();
    store.setLastQrData(qrData);

    const deviceId = `device-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
    const deviceName = qrData.name || 'Recorder';

    if (qrData.ws) {
      store.setConnectionMode('WEBSOCKET');

      const device: ConnectedDevice = {
        id: deviceId,
        name: deviceName,
        wsUrl: qrData.ws,
        publicWsUrl: qrData.wsPublic,
        room: qrData.room,
        secret: qrData.secret,
        connectionState: 'connecting',
        lastSeen: Date.now(),
      };
      store.addDevice(device);

      store.setWsConfig({
        serverUrl: qrData.ws,
        roomId: qrData.room,
        roomSecret: qrData.secret,
      });

      await this.connectToDevice(deviceId, {
        serverUrl: qrData.ws,
        roomId: qrData.room,
        roomSecret: qrData.secret,
        publicServerUrl: qrData.wsPublic,
        deviceName,
      });

      return deviceId;
    } else if (qrData.ble) {
      store.setConnectionMode('BLE');
      await this.connect('BLE');
      return deviceId;
    } else {
      throw new Error('QR code does not contain connection info (ws or ble)');
    }
  }
}

export const connectionManager = new ConnectionManager();
export default ConnectionManager;
