import React, { useState, useCallback, useRef } from 'react';
import {
  View,
  Text,
  StyleSheet,
  TouchableOpacity,
  Alert,
  ActivityIndicator,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { Camera, CameraType } from 'react-native-camera-kit';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { useAppStore } from '../store/useAppStore';
import { connectionManager } from '../services/ConnectionManager';
import { colors, spacing, fontSize, borderRadius } from '../theme';
import type { QrData } from '../types';

type RootStackParamList = {
  Connection: undefined;
  Control: undefined;
  Settings: undefined;
};

type Nav = NativeStackNavigationProp<RootStackParamList, 'Connection'>;

interface Props {
  onClose: () => void;
}

export default function QrScanScreen({ onClose }: Props) {
  const navigation = useNavigation<Nav>();
  const { addLogEntry, setConnectionMode, setWsConfig, connectedDevices } = useAppStore();
  const [scanned, setScanned] = useState(false);
  const [connecting, setConnecting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [lastDeviceName, setLastDeviceName] = useState<string | null>(null);

  const parseQrData = useCallback((raw: string): QrData | null => {
    try {
      const data = JSON.parse(raw);
      if (typeof data === 'object' && data !== null) {
        return {
          ws: String(data.ws || ''),
          wsPublic: data.wsPublic ? String(data.wsPublic) : undefined,
          room: String(data.room || ''),
          secret: String(data.secret || ''),
          ble: String(data.ble || ''),
          type: String(data.type || ''),
          name: data.name ? String(data.name) : undefined,
        };
      }
      return null;
    } catch {
      return null;
    }
  }, []);

  const handleConnect = useCallback(
    async (qrData: QrData) => {
      setConnecting(true);
      setError(null);
      try {
        const deviceId = await connectionManager.connectFromQrData(qrData);
        const deviceName = qrData.name || 'Recorder';
        setLastDeviceName(deviceName);
        addLogEntry({ message: `Connected to ${deviceName} via QR code`, type: 'info' });
        setScanned(false);
        setConnecting(false);
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Connection failed';
        setError(msg);
        setScanned(false);
        setConnecting(false);
      }
    },
    [addLogEntry],
  );

  const onReadCode = useCallback(
    (event: { nativeEvent: { codeStringValue: string } }) => {
      if (scanned || connecting) return;

      const raw = event.nativeEvent.codeStringValue;
      const qrData = parseQrData(raw);

      if (!qrData) {
        setError('Invalid QR code. Expected recorder connection data.');
        setTimeout(() => setError(null), 3000);
        return;
      }

      if (!qrData.ws && !qrData.ble) {
        setError('QR code missing connection info (ws or ble).');
        setTimeout(() => setError(null), 3000);
        return;
      }

      setScanned(true);
      handleConnect(qrData);
    },
    [scanned, connecting, parseQrData, handleConnect],
  );

  const handleDone = useCallback(() => {
    if (connectedDevices.size > 0) {
      navigation.navigate('Control');
    }
    onClose();
  }, [connectedDevices.size, navigation, onClose]);

  return (
    <SafeAreaView style={styles.container} edges={['top']}>
      <View style={styles.header}>
        <TouchableOpacity onPress={handleDone} style={styles.closeBtn}>
          <Text style={styles.closeBtnText}>✕</Text>
        </TouchableOpacity>
        <Text style={styles.title}>Scan QR Code</Text>
        <View style={styles.closeBtn} />
      </View>

      <View style={styles.cameraContainer}>
        <Camera
          style={styles.camera}
          cameraType={CameraType.Back}
          scanBarcode={true}
          onReadCode={onReadCode}
          showFrame={true}
          laserColor={colors.info}
          frameColor={colors.info}
        />
        <View style={styles.frameOverlay}>
          <View style={styles.corner} />
        </View>
      </View>

      <View style={styles.bottomSection}>
        {connecting ? (
          <View style={styles.statusBox}>
            <ActivityIndicator color={colors.info} size="large" />
            <Text style={styles.statusText}>Connecting...</Text>
          </View>
        ) : error ? (
          <View style={[styles.statusBox, styles.errorBox]}>
            <Text style={styles.errorText}>{error}</Text>
            <TouchableOpacity
              style={styles.retryBtn}
              onPress={() => {
                setError(null);
                setScanned(false);
              }}
            >
              <Text style={styles.retryBtnText}>Try Again</Text>
            </TouchableOpacity>
          </View>
        ) : lastDeviceName ? (
          <View style={styles.statusBox}>
            <Text style={styles.successText}>Connected to {lastDeviceName}</Text>
            <Text style={styles.connectedCount}>
              {connectedDevices.size} device{connectedDevices.size !== 1 ? 's' : ''} connected
            </Text>
            <View style={styles.actionRow}>
              <TouchableOpacity
                style={styles.scanAnotherBtn}
                onPress={() => {
                  setLastDeviceName(null);
                  setScanned(false);
                }}
              >
                <Text style={styles.scanAnotherBtnText}>Scan Another</Text>
              </TouchableOpacity>
              <TouchableOpacity
                style={styles.doneBtn}
                onPress={handleDone}
              >
                <Text style={styles.doneBtnText}>Done</Text>
              </TouchableOpacity>
            </View>
          </View>
        ) : (
          <Text style={styles.instruction}>
            Point camera at the recorder's QR code to auto-connect
          </Text>
        )}
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: colors.background,
  },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.md,
  },
  closeBtn: {
    width: 36,
    height: 36,
    borderRadius: 18,
    backgroundColor: colors.surface,
    alignItems: 'center',
    justifyContent: 'center',
  },
  closeBtnText: {
    color: colors.text,
    fontSize: fontSize.lg,
    fontWeight: '600',
  },
  title: {
    color: colors.text,
    fontSize: fontSize.lg,
    fontWeight: '700',
  },
  cameraContainer: {
    flex: 1,
    margin: spacing.lg,
    borderRadius: borderRadius.lg,
    overflow: 'hidden',
    backgroundColor: colors.surface,
  },
  camera: {
    flex: 1,
  },
  frameOverlay: {
    ...StyleSheet.absoluteFillObject,
    alignItems: 'center',
    justifyContent: 'center',
  },
  corner: {
    width: 200,
    height: 200,
    borderWidth: 2,
    borderColor: 'transparent',
  },
  bottomSection: {
    padding: spacing.lg,
    minHeight: 80,
    justifyContent: 'center',
  },
  statusBox: {
    alignItems: 'center',
    gap: spacing.sm,
    padding: spacing.md,
    borderRadius: borderRadius.md,
    backgroundColor: colors.surface,
  },
  errorBox: {
    backgroundColor: colors.error + '20',
  },
  statusText: {
    color: colors.text,
    fontSize: fontSize.md,
    fontWeight: '600',
  },
  errorText: {
    color: colors.error,
    fontSize: fontSize.md,
    textAlign: 'center',
  },
  retryBtn: {
    marginTop: spacing.sm,
    backgroundColor: colors.info,
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.sm,
    borderRadius: borderRadius.md,
  },
  retryBtnText: {
    color: colors.text,
    fontSize: fontSize.sm,
    fontWeight: '600',
  },
  instruction: {
    color: colors.textSecondary,
    fontSize: fontSize.md,
    textAlign: 'center',
  },
  successText: {
    color: colors.success,
    fontSize: fontSize.md,
    fontWeight: '600',
  },
  connectedCount: {
    color: colors.textSecondary,
    fontSize: fontSize.sm,
  },
  actionRow: {
    flexDirection: 'row',
    gap: spacing.md,
    marginTop: spacing.sm,
  },
  scanAnotherBtn: {
    backgroundColor: colors.surface,
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.sm,
    borderRadius: borderRadius.md,
    borderWidth: 1,
    borderColor: colors.info,
  },
  scanAnotherBtnText: {
    color: colors.info,
    fontSize: fontSize.sm,
    fontWeight: '600',
  },
  doneBtn: {
    backgroundColor: colors.info,
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.sm,
    borderRadius: borderRadius.md,
  },
  doneBtnText: {
    color: colors.text,
    fontSize: fontSize.sm,
    fontWeight: '600',
  },
});
