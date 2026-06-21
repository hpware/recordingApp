import React, { useState, useCallback } from 'react';
import {
  View,
  Text,
  StyleSheet,
  TouchableOpacity,
  TextInput,
  FlatList,
  ActivityIndicator,
  Alert,
  Modal,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { useAppStore } from '../store/useAppStore';
import { connectionManager } from '../services/ConnectionManager';
import { bleService } from '../services/BleService';
import { oauthService } from '../services/OAuthService';
import { validateRoomCode, validateServerUrl } from '../services/CommandProtocol';
import StatusIndicator from '../components/StatusIndicator';
import QrScanScreen from './QrScanScreen';
import OAuthLoginScreen from './OAuthLoginScreen';
import { colors, spacing, fontSize, borderRadius } from '../theme';
import type { ConnectionMode, BleDevice } from '../types';

type RootStackParamList = {
  Connection: undefined;
  Control: undefined;
  Settings: undefined;
};

type Nav = NativeStackNavigationProp<RootStackParamList, 'Connection'>;

export default function ConnectionScreen() {
  const navigation = useNavigation<Nav>();
  const {
    connectionMode,
    connectionState,
    wsServerUrl,
    wsRoomId,
    wsRoomSecret,
    eventsAuth,
    eventsBaseUrl,
    setConnectionMode,
    setConnectionState,
    setWsConfig,
    setEventsAuth,
    addLogEntry,
  } = useAppStore();

  const [scannedDevices, setScannedDevices] = useState<BleDevice[]>([]);
  const [isScanning, setIsScanning] = useState(false);
  const [localUrl, setLocalUrl] = useState(wsServerUrl);
  const [localRoom, setLocalRoom] = useState(wsRoomId);
  const [localSecret, setLocalSecret] = useState(wsRoomSecret);
  const [isConnecting, setIsConnecting] = useState(false);
  const [showQrScanner, setShowQrScanner] = useState(false);
  const [showOAuthLogin, setShowOAuthLogin] = useState(false);

  const handleOAuthAuthenticated = useCallback(() => {
    setShowOAuthLogin(false);
    Alert.alert('Success', 'Logged in to events platform');
  }, []);

  const handleEventsLogout = useCallback(async () => {
    await oauthService.logout();
    setEventsAuth({ isAuthenticated: false, user: null, token: null });
  }, [setEventsAuth]);

  const handleBleScan = useCallback(async () => {
    setIsScanning(true);
    try {
      const devices = await bleService.scanForDevices(5000);
      setScannedDevices(devices);
      if (devices.length === 0) {
        Alert.alert('No Devices', 'No recorder devices found. Make sure the recorder is advertising.');
      }
    } catch (error) {
      const msg = error instanceof Error ? error.message : 'Scan failed';
      Alert.alert('Scan Error', msg);
    } finally {
      setIsScanning(false);
    }
  }, []);

  const handleBleConnect = useCallback(
    async (device: BleDevice) => {
      setIsConnecting(true);
      setConnectionState('connecting');
      try {
        await bleService.connect(device);
        setConnectionState('connected');
        addLogEntry({ message: `Connected to ${device.name || device.id}`, type: 'info' });
        navigation.navigate('Control');
      } catch (error) {
        const msg = error instanceof Error ? error.message : 'Connection failed';
        setConnectionState('disconnected');
        Alert.alert('Connection Error', msg);
      } finally {
        setIsConnecting(false);
      }
    },
    [navigation, setConnectionState, addLogEntry],
  );

  const handleWsConnect = useCallback(async () => {
    if (!localUrl.trim()) {
      Alert.alert('Error', 'Please enter a server URL');
      return;
    }
    if (!validateServerUrl(localUrl.trim())) {
      Alert.alert('Error', 'Server URL must start with ws://, wss://, http://, or https://');
      return;
    }
    if (localRoom.trim() && !validateRoomCode(localRoom.trim())) {
      Alert.alert('Error', 'Room ID must be 4-10 alphanumeric characters');
      return;
    }
    setIsConnecting(true);
    setWsConfig({ serverUrl: localUrl.trim(), roomId: localRoom.trim(), roomSecret: localSecret.trim() });
    try {
      await connectionManager.connect('WEBSOCKET', {
        serverUrl: localUrl.trim(),
        roomId: localRoom.trim(),
        roomSecret: localSecret.trim(),
      });
      navigation.navigate('Control');
    } catch (error) {
      const msg = error instanceof Error ? error.message : 'Connection failed';
      Alert.alert('Connection Error', msg);
    } finally {
      setIsConnecting(false);
    }
  }, [localUrl, localRoom, localSecret, navigation, setWsConfig]);

  const generateRoomId = () => {
    const id = Math.random().toString(36).substring(2, 10);
    setLocalRoom(id);
  };

  return (
    <SafeAreaView style={styles.container} edges={['top']}>
      <Text style={styles.title}>Recorder Controller</Text>
      <Text style={styles.subtitle}>Connect to your recorder device</Text>

      <StatusIndicator connectionState={connectionState} mode={null} />

      <View style={styles.eventsSection}>
        <Text style={styles.eventsSectionTitle}>Events Platform</Text>
        {eventsAuth.isAuthenticated ? (
          <View style={styles.eventsAuthInfo}>
            <View style={styles.eventsUserInfo}>
              <Text style={styles.eventsUserName}>{eventsAuth.user?.name}</Text>
              <Text style={styles.eventsUserEmail}>{eventsAuth.user?.email}</Text>
            </View>
            <TouchableOpacity
              style={styles.eventsLogoutBtn}
              onPress={handleEventsLogout}
            >
              <Text style={styles.eventsLogoutBtnText}>Logout</Text>
            </TouchableOpacity>
          </View>
        ) : (
          <TouchableOpacity
            style={styles.eventsLoginBtn}
            onPress={() => setShowOAuthLogin(true)}
          >
            <Text style={styles.eventsLoginBtnText}>Login with Events Platform</Text>
          </TouchableOpacity>
        )}
      </View>

      <Modal
        visible={showOAuthLogin}
        animationType="slide"
        presentationStyle="fullScreen"
        onRequestClose={() => setShowOAuthLogin(false)}
      >
        <OAuthLoginScreen
          onAuthenticated={handleOAuthAuthenticated}
          onClose={() => setShowOAuthLogin(false)}
        />
      </Modal>

      <TouchableOpacity
        style={styles.qrButton}
        onPress={() => setShowQrScanner(true)}
      >
        <Text style={styles.qrIcon}>&#9641;</Text>
        <Text style={styles.qrButtonText}>Scan QR Code</Text>
        <Text style={styles.qrButtonDesc}>Point at recorder to auto-connect</Text>
      </TouchableOpacity>

      <Modal
        visible={showQrScanner}
        animationType="slide"
        presentationStyle="fullScreen"
        onRequestClose={() => setShowQrScanner(false)}
      >
        <QrScanScreen onClose={() => setShowQrScanner(false)} />
      </Modal>

      <View style={styles.modeContainer}>
        <TouchableOpacity
          style={[styles.modeButton, connectionMode === 'BLE' && styles.modeButtonActive]}
          onPress={() => setConnectionMode('BLE')}
        >
          <Text style={styles.modeIcon}>&#128246;</Text>
          <Text
            style={[styles.modeButtonText, connectionMode === 'BLE' && styles.modeButtonTextActive]}
          >
            BLE
          </Text>
          <Text style={styles.modeDesc}>Direct Bluetooth</Text>
        </TouchableOpacity>

        <TouchableOpacity
          style={[styles.modeButton, connectionMode === 'WEBSOCKET' && styles.modeButtonActive]}
          onPress={() => setConnectionMode('WEBSOCKET')}
        >
          <Text style={styles.modeIcon}>&#127760;</Text>
          <Text
            style={[
              styles.modeButtonText,
              connectionMode === 'WEBSOCKET' && styles.modeButtonTextActive,
            ]}
          >
            WebSocket
          </Text>
          <Text style={styles.modeDesc}>Network relay</Text>
        </TouchableOpacity>
      </View>

      {connectionMode === 'BLE' ? (
        <View style={styles.configSection}>
          <TouchableOpacity
            style={styles.scanButton}
            onPress={handleBleScan}
            disabled={isScanning}
          >
            {isScanning ? (
              <ActivityIndicator color={colors.text} />
            ) : (
              <Text style={styles.scanButtonText}>Scan for Devices</Text>
            )}
          </TouchableOpacity>

          <FlatList
            data={scannedDevices}
            keyExtractor={(item) => item.id}
            renderItem={({ item }) => (
              <TouchableOpacity
                style={styles.deviceItem}
                onPress={() => handleBleConnect(item)}
                disabled={isConnecting}
              >
                <View style={styles.deviceInfo}>
                  <Text style={styles.deviceName}>{item.name || 'Unknown Device'}</Text>
                  <Text style={styles.deviceId}>{item.id}</Text>
                </View>
                <Text style={styles.deviceRssi}>{item.rssi ?? '?'} dBm</Text>
              </TouchableOpacity>
            )}
            ListEmptyComponent={
              <Text style={styles.emptyText}>
                {isScanning ? 'Scanning...' : 'No devices found. Tap Scan to search.'}
              </Text>
            }
            style={styles.deviceList}
          />
        </View>
      ) : (
        <View style={styles.configSection}>
          <View style={styles.inputGroup}>
            <Text style={styles.inputLabel}>Server URL</Text>
            <TextInput
              style={styles.input}
              value={localUrl}
              onChangeText={setLocalUrl}
              placeholder="ws://localhost:3000"
              placeholderTextColor={colors.textMuted}
              autoCapitalize="none"
              autoCorrect={false}
              keyboardType="url"
            />
          </View>

          <View style={styles.inputGroup}>
            <Text style={styles.inputLabel}>Room ID</Text>
            <View style={styles.roomRow}>
              <TextInput
                style={[styles.input, styles.roomInput]}
                value={localRoom}
                onChangeText={setLocalRoom}
                placeholder="Enter room ID"
                placeholderTextColor={colors.textMuted}
                autoCapitalize="none"
                autoCorrect={false}
              />
              <TouchableOpacity style={styles.generateBtn} onPress={generateRoomId}>
                <Text style={styles.generateBtnText}>Generate</Text>
              </TouchableOpacity>
            </View>
          </View>

          <View style={styles.inputGroup}>
            <Text style={styles.inputLabel}>Room Secret</Text>
            <TextInput
              style={styles.input}
              value={localSecret}
              onChangeText={setLocalSecret}
              placeholder="Enter room secret from recorder"
              placeholderTextColor={colors.textMuted}
              autoCapitalize="none"
              autoCorrect={false}
              secureTextEntry
            />
          </View>

          <TouchableOpacity
            style={[styles.connectButton, isConnecting && styles.connectButtonDisabled]}
            onPress={handleWsConnect}
            disabled={isConnecting}
          >
            {isConnecting ? (
              <ActivityIndicator color={colors.text} />
            ) : (
              <Text style={styles.connectButtonText}>Connect</Text>
            )}
          </TouchableOpacity>
        </View>
      )}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: colors.background,
    padding: spacing.lg,
    gap: spacing.lg,
  },
  title: {
    fontSize: fontSize.title,
    fontWeight: '800',
    color: colors.text,
    textAlign: 'center',
  },
  subtitle: {
    fontSize: fontSize.md,
    color: colors.textSecondary,
    textAlign: 'center',
    marginTop: -spacing.sm,
  },
  qrButton: {
    backgroundColor: colors.info,
    borderRadius: borderRadius.lg,
    padding: spacing.lg,
    alignItems: 'center',
    gap: spacing.xs,
  },
  qrIcon: {
    fontSize: 36,
    color: colors.text,
  },
  qrButtonText: {
    color: colors.text,
    fontSize: fontSize.lg,
    fontWeight: '800',
  },
  qrButtonDesc: {
    color: colors.text + 'CC',
    fontSize: fontSize.xs,
  },
  modeContainer: {
    flexDirection: 'row',
    gap: spacing.md,
  },
  modeButton: {
    flex: 1,
    backgroundColor: colors.surface,
    borderRadius: borderRadius.lg,
    padding: spacing.lg,
    alignItems: 'center',
    borderWidth: 2,
    borderColor: colors.border,
  },
  modeButtonActive: {
    borderColor: colors.info,
    backgroundColor: colors.surfaceLight,
  },
  modeIcon: {
    fontSize: 32,
    marginBottom: spacing.sm,
  },
  modeButtonText: {
    fontSize: fontSize.lg,
    fontWeight: '700',
    color: colors.textSecondary,
  },
  modeButtonTextActive: {
    color: colors.text,
  },
  modeDesc: {
    fontSize: fontSize.xs,
    color: colors.textMuted,
    marginTop: spacing.xs,
  },
  configSection: {
    flex: 1,
    gap: spacing.md,
  },
  scanButton: {
    backgroundColor: colors.info,
    borderRadius: borderRadius.md,
    paddingVertical: spacing.md,
    alignItems: 'center',
  },
  scanButtonText: {
    color: colors.text,
    fontSize: fontSize.lg,
    fontWeight: '700',
  },
  deviceList: {
    flex: 1,
  },
  deviceItem: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    backgroundColor: colors.surface,
    borderRadius: borderRadius.md,
    padding: spacing.md,
    marginBottom: spacing.sm,
  },
  deviceInfo: {
    flex: 1,
  },
  deviceName: {
    color: colors.text,
    fontSize: fontSize.md,
    fontWeight: '600',
  },
  deviceId: {
    color: colors.textMuted,
    fontSize: fontSize.xs,
    marginTop: 2,
  },
  deviceRssi: {
    color: colors.textSecondary,
    fontSize: fontSize.sm,
  },
  emptyText: {
    color: colors.textMuted,
    fontSize: fontSize.sm,
    textAlign: 'center',
    padding: spacing.xl,
  },
  inputGroup: {
    gap: spacing.sm,
  },
  inputLabel: {
    color: colors.textSecondary,
    fontSize: fontSize.sm,
    fontWeight: '600',
  },
  input: {
    backgroundColor: colors.surface,
    borderRadius: borderRadius.md,
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.md,
    color: colors.text,
    fontSize: fontSize.md,
    borderWidth: 1,
    borderColor: colors.border,
  },
  roomRow: {
    flexDirection: 'row',
    gap: spacing.sm,
  },
  roomInput: {
    flex: 1,
  },
  generateBtn: {
    backgroundColor: colors.surface,
    borderRadius: borderRadius.md,
    paddingHorizontal: spacing.lg,
    justifyContent: 'center',
    borderWidth: 1,
    borderColor: colors.border,
  },
  generateBtnText: {
    color: colors.info,
    fontSize: fontSize.sm,
    fontWeight: '600',
  },
  connectButton: {
    backgroundColor: colors.success,
    borderRadius: borderRadius.md,
    paddingVertical: spacing.md,
    alignItems: 'center',
  },
  connectButtonDisabled: {
    opacity: 0.6,
  },
  connectButtonText: {
    color: colors.text,
    fontSize: fontSize.lg,
    fontWeight: '700',
  },
  eventsSection: {
    backgroundColor: colors.surface,
    borderRadius: borderRadius.lg,
    padding: spacing.md,
    borderWidth: 1,
    borderColor: colors.border,
  },
  eventsSectionTitle: {
    color: colors.text,
    fontSize: fontSize.md,
    fontWeight: '700',
    marginBottom: spacing.sm,
  },
  eventsAuthInfo: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  eventsUserInfo: {
    flex: 1,
  },
  eventsUserName: {
    color: colors.text,
    fontSize: fontSize.md,
    fontWeight: '600',
  },
  eventsUserEmail: {
    color: colors.textSecondary,
    fontSize: fontSize.sm,
  },
  eventsLoginBtn: {
    backgroundColor: colors.info,
    borderRadius: borderRadius.md,
    paddingVertical: spacing.md,
    alignItems: 'center',
  },
  eventsLoginBtnText: {
    color: colors.text,
    fontSize: fontSize.md,
    fontWeight: '700',
  },
  eventsLogoutBtn: {
    backgroundColor: colors.error,
    borderRadius: borderRadius.md,
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.sm,
  },
  eventsLogoutBtnText: {
    color: colors.text,
    fontSize: fontSize.sm,
    fontWeight: '600',
  },
});
