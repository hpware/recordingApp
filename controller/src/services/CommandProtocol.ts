import type { Command, StatusMessage, LensType } from '../types';

export function encodeCommand(cmd: string, params?: Record<string, string>): string {
  const sanitizedCmd = cmd.replace(/[^a-zA-Z0-9_-]/g, '');
  const sanitizedParams = params
    ? Object.fromEntries(
        Object.entries(params).map(([k, v]) => [
          k.replace(/[^a-zA-Z0-9_]/g, ''),
          String(v).replace(/[^a-zA-Z0-9_.\-:/]/g, ''),
        ]),
      )
    : undefined;
  const command: Command = { type: 'command', cmd: sanitizedCmd, ...sanitizedParams };
  return JSON.stringify(command);
}

export function encodeBleCommand(cmd: string, params?: Record<string, string>): string {
  const sanitizedCmd = cmd.replace(/[^a-zA-Z0-9_-]/g, '');
  if (params && Object.keys(params).length > 0) {
    const paramStr = Object.entries(params)
      .map(([k, v]) => {
        const safeK = k.replace(/[^a-zA-Z0-9_]/g, '');
        const safeV = String(v).replace(/[^a-zA-Z0-9_.\-:/]/g, '');
        return `${safeK}=${safeV}`;
      })
      .join(',');
    return `CMD:${sanitizedCmd}:${paramStr}\n`;
  }
  return `CMD:${sanitizedCmd}\n`;
}

export function decodeStatus(raw: string): StatusMessage | null {
  try {
    const data = JSON.parse(raw);
    if (data.type === 'status') {
      return {
        type: 'status',
        recording: Boolean(data.recording),
        elapsed: Number(data.elapsed) || 0,
        lens: (data.lens as LensType) || 'WIDE',
        resolution: String(data.resolution || '1080p30'),
        faceDetected: Boolean(data.faceDetected),
        faceCount: Number(data.faceCount) || 0,
      };
    }
    return null;
  } catch {
    return null;
  }
}

export function parseBleStatus(raw: string): StatusMessage | null {
  const trimmed = raw.trim();
  if (!trimmed.startsWith('STATUS:')) return null;

  const parts = trimmed.substring(7).split(',');
  const map: Record<string, string> = {};
  for (const part of parts) {
    const [key, value] = part.split('=');
    if (key && value) map[key] = value;
  }

  return {
    type: 'status',
    recording: map.recording === 'true',
    elapsed: Number(map.elapsed) || 0,
    lens: (map.lens as LensType) || 'WIDE',
    resolution: map.resolution || '1080p30',
    faceDetected: map.face === 'true',
    faceCount: Number(map.faceCount) || 0,
  };
}

export const BLE_SERVICE_UUID = 'fa87c0d0-afac-11de-8a39-0800200c9a66';
export const BLE_COMMAND_CHAR_UUID = 'fa87c0d1-afac-11de-8a39-0800200c9a66';
export const BLE_STATUS_CHAR_UUID = 'fa87c0d2-afac-11de-8a39-0800200c9a66';

const ROOM_CODE_RE = /^[a-zA-Z0-9]{4,10}$/;
const WS_URL_RE = /^(ws|wss|http|https):\/\//;

export function validateRoomCode(code: string): boolean {
  return ROOM_CODE_RE.test(code);
}

export function validateServerUrl(url: string): boolean {
  return WS_URL_RE.test(url);
}
