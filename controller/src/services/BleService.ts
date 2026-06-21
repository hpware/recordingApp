import { BleManager, Device, Subscription } from 'react-native-ble-plx';
import { Buffer } from 'buffer';
import {
  BLE_SERVICE_UUID,
  BLE_COMMAND_CHAR_UUID,
  BLE_STATUS_CHAR_UUID,
} from './CommandProtocol';
import { parseBleStatus } from './CommandProtocol';
import type { BleDevice, ConnectionState } from '../types';

export type BleConnectionStateCallback = (state: ConnectionState) => void;
export type BleStatusCallback = (raw: string) => void;
export type BleLogCallback = (message: string, type: 'sent' | 'received' | 'info' | 'error') => void;

class BleService {
  private manager: BleManager | null = null;
  private connectedDevice: Device | null = null;
  private statusSubscription: Subscription | null = null;
  private connectionStateCallback: BleConnectionStateCallback | null = null;
  private statusCallback: BleStatusCallback | null = null;
  private logCallback: BleLogCallback | null = null;

  private ensureManager(): BleManager {
    if (!this.manager) {
      this.manager = new BleManager();
    }
    return this.manager;
  }

  onConnectionStateChange(callback: BleConnectionStateCallback): void {
    this.connectionStateCallback = callback;
  }

  onStatusUpdate(callback: BleStatusCallback): void {
    this.statusCallback = callback;
  }

  onLog(callback: BleLogCallback): void {
    this.logCallback = callback;
  }

  private emitConnectionState(state: ConnectionState): void {
    this.connectionStateCallback?.(state);
  }

  private log(message: string, type: 'sent' | 'received' | 'info' | 'error'): void {
    this.logCallback?.(message, type);
  }

  async scanForDevices(timeoutMs: number = 5000): Promise<BleDevice[]> {
    const manager = this.ensureManager();
    const devices: Map<string, BleDevice> = new Map();

    return new Promise((resolve, reject) => {
      this.log('Scanning for BLE devices...', 'info');
      this.emitConnectionState('connecting');

      const timeout = setTimeout(() => {
        manager.stopDeviceScan();
        this.emitConnectionState('disconnected');
        resolve(Array.from(devices.values()));
      }, timeoutMs);

      manager.startDeviceScan([BLE_SERVICE_UUID], null, (error, device) => {
        if (error) {
          clearTimeout(timeout);
          manager.stopDeviceScan();
          this.emitConnectionState('disconnected');
          this.log(`Scan error: ${error.message}`, 'error');
          reject(error);
          return;
        }

        if (device && !devices.has(device.id)) {
          devices.set(device.id, {
            id: device.id,
            name: device.name,
            rssi: device.rssi,
          });
          this.log(`Found device: ${device.name || device.id}`, 'info');
        }
      });
    });
  }

  async connect(device: BleDevice): Promise<void> {
    const manager = this.ensureManager();
    this.emitConnectionState('connecting');
    this.log(`Connecting to ${device.name || device.id}...`, 'info');

    try {
      const connected = await manager.connectToDevice(device.id);
      this.connectedDevice = connected;

      await connected.discoverAllServicesAndCharacteristics();
      this.log('Services discovered', 'info');

      this.subscribeToStatus();
      this.emitConnectionState('connected');
      this.log('Connected via BLE', 'info');
    } catch (error) {
      this.emitConnectionState('disconnected');
      const msg = error instanceof Error ? error.message : 'Connection failed';
      this.log(`Connection error: ${msg}`, 'error');
      throw error;
    }
  }

  private subscribeToStatus(): void {
    if (!this.connectedDevice) return;

    this.statusSubscription = this.connectedDevice.monitorCharacteristicForService(
      BLE_SERVICE_UUID,
      BLE_STATUS_CHAR_UUID,
      (error, characteristic) => {
        if (error) {
          this.log(`Status monitor error: ${error.message}`, 'error');
          return;
        }

        if (characteristic?.value) {
          const raw = Buffer.from(characteristic.value, 'base64').toString('utf-8');
          this.log(`Status: ${raw.substring(0, 80)}`, 'received');
          this.statusCallback?.(raw);
        }
      },
    );
  }

  async sendCommand(command: string): Promise<void> {
    if (!this.connectedDevice) {
      this.log('Cannot send: not connected', 'error');
      return;
    }

    try {
      const encoded = Buffer.from(command, 'utf-8').toString('base64');
      await this.connectedDevice.writeCharacteristicWithResponseForService(
        BLE_SERVICE_UUID,
        BLE_COMMAND_CHAR_UUID,
        encoded,
      );
      this.log(`Sent: ${command.trim()}`, 'sent');
    } catch (error) {
      const msg = error instanceof Error ? error.message : 'Send failed';
      this.log(`Send error: ${msg}`, 'error');
    }
  }

  disconnect(): void {
    this.statusSubscription?.remove();
    this.statusSubscription = null;

    if (this.connectedDevice) {
      this.connectedDevice.cancelConnection().catch(() => {});
      this.connectedDevice = null;
    }

    this.emitConnectionState('disconnected');
    this.log('Disconnected', 'info');
  }

  isConnected(): boolean {
    return this.connectedDevice !== null;
  }

  destroy(): void {
    this.disconnect();
    this.manager?.destroy();
    this.manager = null;
  }
}

export const bleService = new BleService();
export default BleService;
