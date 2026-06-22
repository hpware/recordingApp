import { create } from 'zustand';
import type {
  ConnectionMode,
  ConnectionState,
  RecorderState,
  LogEntry,
  CameraInfo,
  LensType,
  QrData,
  ConnectedDevice,
  EventsUser,
  EventsAuthState,
  EventUserList,
} from '../types';

interface AppState {
  connectionMode: ConnectionMode;
  connectionState: ConnectionState;
  recorderState: RecorderState;
  wsServerUrl: string;
  wsRoomId: string;
  wsRoomSecret: string;
  logEntries: LogEntry[];
  availableCameras: CameraInfo[];
  lastQrData: QrData | null;

  connectedDevices: Map<string, ConnectedDevice>;
  activeDeviceId: string | null;

  eventsAuth: EventsAuthState;
  events: EventUserList[];
  selectedEventId: string | null;
  presenterMode: boolean;
  eventsBaseUrl: string;

  setConnectionMode: (mode: ConnectionMode) => void;
  setConnectionState: (state: ConnectionState) => void;
  updateRecorderState: (partial: Partial<RecorderState>) => void;
  addLogEntry: (entry: Omit<LogEntry, 'id' | 'timestamp'>) => void;
  clearLog: () => void;
  setWsConfig: (config: { serverUrl?: string; roomId?: string; roomSecret?: string }) => void;
  setAvailableCameras: (cameras: CameraInfo[]) => void;
  setLastQrData: (data: QrData | null) => void;
  addDevice: (device: ConnectedDevice) => void;
  removeDevice: (id: string) => void;
  setActiveDevice: (id: string) => void;
  updateDeviceState: (id: string, state: ConnectionState) => void;
  reset: () => void;

  setEventsAuth: (auth: EventsAuthState) => void;
  setEvents: (events: EventUserList[]) => void;
  setSelectedEvent: (id: string | null) => void;
  setPresenterMode: (enabled: boolean) => void;
  setEventsBaseUrl: (url: string) => void;
}

const defaultRecorderState: RecorderState = {
  status: 'idle',
  elapsedMs: 0,
  currentLens: 'WIDE',
  resolution: '1080p30',
  faceDetected: false,
  faceCount: 0,
  superSteadyEnabled: false,
};

let logCounter = 0;

export const useAppStore = create<AppState>((set) => ({
  connectionMode: 'WEBSOCKET',
  connectionState: 'disconnected',
  recorderState: { ...defaultRecorderState },
  wsServerUrl: 'ws://localhost:3000',
  wsRoomId: '',
  wsRoomSecret: '',
  logEntries: [],
  availableCameras: [
    { id: 'ultra', lensType: 'ULTRAWIDE', label: '0.7x' },
    { id: 'wide', lensType: 'WIDE', label: '1x' },
    { id: 'tele2', lensType: 'TELE_2X', label: '2x' },
    { id: 'tele5', lensType: 'TELE_5X', label: '5x' },
  ],
  lastQrData: null,

  connectedDevices: new Map(),
  activeDeviceId: null,

  eventsAuth: { isAuthenticated: false, user: null, token: null },
  events: [],
  selectedEventId: null,
  presenterMode: false,
  eventsBaseUrl: 'https://events.lovemusic.asia',

  setConnectionMode: (mode) => set({ connectionMode: mode }),

  setConnectionState: (state) => set({ connectionState: state }),

  updateRecorderState: (partial) =>
    set((s) => ({ recorderState: { ...s.recorderState, ...partial } })),

  addLogEntry: (entry) =>
    set((s) => ({
      logEntries: [
        ...s.logEntries,
        {
          ...entry,
          id: `log-${++logCounter}`,
          timestamp: Date.now(),
        },
      ],
    })),

  clearLog: () => set({ logEntries: [] }),

  setWsConfig: (config) =>
    set((s) => ({
      wsServerUrl: config.serverUrl ?? s.wsServerUrl,
      wsRoomId: config.roomId ?? s.wsRoomId,
      wsRoomSecret: config.roomSecret ?? s.wsRoomSecret,
    })),

  setAvailableCameras: (cameras) => set({ availableCameras: cameras }),

  setLastQrData: (data) => set({ lastQrData: data }),

  addDevice: (device) =>
    set((s) => {
      const newMap = new Map(s.connectedDevices);
      newMap.set(device.id, device);
      return { connectedDevices: newMap, activeDeviceId: s.activeDeviceId ?? device.id };
    }),

  removeDevice: (id) =>
    set((s) => {
      const newMap = new Map(s.connectedDevices);
      newMap.delete(id);
      const newActiveId = s.activeDeviceId === id
        ? (newMap.size > 0 ? newMap.keys().next().value : null)
        : s.activeDeviceId;
      return { connectedDevices: newMap, activeDeviceId: newActiveId };
    }),

  setActiveDevice: (id) => set({ activeDeviceId: id }),

  updateDeviceState: (id, state) =>
    set((s) => {
      const newMap = new Map(s.connectedDevices);
      const device = newMap.get(id);
      if (device) {
        newMap.set(id, { ...device, connectionState: state, lastSeen: Date.now() });
      }
      return { connectedDevices: newMap };
    }),

  setEventsAuth: (auth) => set({ eventsAuth: auth }),

  setEvents: (events) => set({ events }),

  setSelectedEvent: (id) => set({ selectedEventId: id }),

  setPresenterMode: (enabled) => set({ presenterMode: enabled }),

  setEventsBaseUrl: (url) => set({ eventsBaseUrl: url }),

  reset: () =>
    set({
      connectionState: 'disconnected',
      recorderState: { ...defaultRecorderState },
      logEntries: [],
      connectedDevices: new Map(),
      activeDeviceId: null,
    }),
}));
