export type ConnectionMode = 'BLE' | 'WEBSOCKET';

export type ConnectionState = 'disconnected' | 'connecting' | 'connected' | 'reconnecting';

export type RecordingStatus = 'idle' | 'recording' | 'paused' | 'error';

export type LensType = 'ULTRAWIDE' | 'WIDE' | 'TELE_2X' | 'TELE_5X';

export interface CameraInfo {
  id: string;
  lensType: LensType;
  label: string;
}

export interface RecorderState {
  status: RecordingStatus;
  elapsedMs: number;
  currentLens: LensType;
  resolution: string;
  faceDetected: boolean;
  faceCount: number;
  superSteadyEnabled: boolean;
}

export interface Command {
  type: 'command';
  cmd: string;
  label?: string;
  lens?: LensType;
  resolution?: string;
  [key: string]: string | undefined;
}

export interface StatusMessage {
  type: 'status';
  recording: boolean;
  elapsed: number;
  lens: LensType;
  resolution: string;
  faceDetected: boolean;
  faceCount: number;
}

export interface LogEntry {
  id: string;
  timestamp: number;
  message: string;
  type: 'sent' | 'received' | 'info' | 'error';
}

export interface BleDevice {
  id: string;
  name: string | null;
  rssi: number | null;
}

export interface WsConfig {
  serverUrl: string;
  roomId: string;
}

export interface QrData {
  ws: string;
  wsPublic?: string;
  room: string;
  secret: string;
  ble: string;
  type: string;
  name?: string;
}

export interface ConnectedDevice {
  id: string;
  name: string;
  wsUrl: string;
  publicWsUrl?: string;
  room: string;
  secret: string;
  connectionState: ConnectionState;
  lastSeen: number;
}

export interface EventsUser {
  id: string;
  name: string;
  email: string;
  image?: string;
}

export interface EventListItem {
  type?: 'item';
  name: string;
  desName: string;
}

export interface EventSection {
  type: 'section';
  title: string;
}

export type EventEntry = EventListItem | EventSection;

export interface EventUserList {
  id: string;
  eventId: string;
  title: string;
  lock: boolean;
  isPublic: boolean;
  data: EventEntry[];
  expiredAt: string;
  createdAt: string;
}

export interface EventsAuthState {
  isAuthenticated: boolean;
  user: EventsUser | null;
  token: string | null;
}
