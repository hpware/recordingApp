import React, { useState, useCallback } from 'react';
import { View, Text, StyleSheet, TouchableOpacity, Switch, Modal, ScrollView } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useAppStore } from '../store/useAppStore';
import { connectionManager } from '../services/ConnectionManager';
import LivePreview from '../components/LivePreview';
import RecordButton from '../components/RecordButton';
import CameraLensSelector from '../components/CameraLensSelector';
import ResolutionPicker from '../components/ResolutionPicker';
import TimerDisplay from '../components/TimerDisplay';
import CommandLog from '../components/CommandLog';
import FaceIndicator from '../components/FaceIndicator';
import StatusIndicator from '../components/StatusIndicator';
import { colors, spacing, fontSize, borderRadius } from '../theme';
import type { LensType } from '../types';

export default function ControlScreen() {
  const {
    connectionMode,
    connectionState,
    recorderState,
    logEntries,
    availableCameras,
    connectedDevices,
    activeDeviceId,
    setActiveDevice,
    updateRecorderState,
    addLogEntry,
    clearLog,
  } = useAppStore();

  const [showLog, setShowLog] = useState(false);
  const [streamUrl, setStreamUrl] = useState<string | undefined>(undefined);

  const isRecording = recorderState.status === 'recording';
  const isConnected = connectionState === 'connected';
  const hasMultipleDevices = connectedDevices.size > 1;

  const handleRecordToggle = useCallback(() => {
    if (!isConnected) return;
    const newCmd = isRecording ? 'STOP_RECORD' : 'START_RECORD';
    if (activeDeviceId) {
      connectionManager.sendCommandToDevice(activeDeviceId, newCmd);
    } else {
      connectionManager.sendCommand(newCmd);
    }
    addLogEntry({ message: `Sent: ${newCmd}`, type: 'sent' });
    updateRecorderState({
      status: isRecording ? 'idle' : 'recording',
      ...(isRecording ? { elapsedMs: 0 } : {}),
    });
  }, [isConnected, isRecording, activeDeviceId, addLogEntry, updateRecorderState]);

  const handlePause = useCallback(() => {
    if (!isConnected || !isRecording) return;
    if (activeDeviceId) {
      connectionManager.sendCommandToDevice(activeDeviceId, 'PAUSE_RECORD');
    } else {
      connectionManager.sendCommand('PAUSE_RECORD');
    }
    addLogEntry({ message: 'Sent: PAUSE_RECORD', type: 'sent' });
    updateRecorderState({ status: 'paused' });
  }, [isConnected, isRecording, activeDeviceId, addLogEntry, updateRecorderState]);

  const handleLensChange = useCallback(
    (lens: LensType) => {
      if (!isConnected) return;
      if (activeDeviceId) {
        connectionManager.sendCommandToDevice(activeDeviceId, 'SET_LENS', { lens });
      } else {
        connectionManager.sendCommand('SET_LENS', { lens });
      }
      addLogEntry({ message: `Sent: SET_LENS ${lens}`, type: 'sent' });
      updateRecorderState({ currentLens: lens });
    },
    [isConnected, activeDeviceId, addLogEntry, updateRecorderState],
  );

  const handleResolutionChange = useCallback(
    (resolution: string) => {
      if (!isConnected) return;
      if (activeDeviceId) {
        connectionManager.sendCommandToDevice(activeDeviceId, 'SET_RESOLUTION', { resolution });
      } else {
        connectionManager.sendCommand('SET_RESOLUTION', { resolution });
      }
      addLogEntry({ message: `Sent: SET_RESOLUTION ${resolution}`, type: 'sent' });
      updateRecorderState({ resolution });
    },
    [isConnected, activeDeviceId, addLogEntry, updateRecorderState],
  );

  const handleSuperSteadyToggle = useCallback(() => {
    if (!isConnected) return;
    const newValue = !recorderState.superSteadyEnabled;
    if (activeDeviceId) {
      connectionManager.sendCommandToDevice(activeDeviceId, 'SET_SUPER_STEADY', { enabled: String(newValue) });
    } else {
      connectionManager.sendCommand('SET_SUPER_STEADY', { enabled: String(newValue) });
    }
    addLogEntry({
      message: `Sent: SUPER_STEADY ${newValue ? 'ON' : 'OFF'}`,
      type: 'sent',
    });
    updateRecorderState({ superSteadyEnabled: newValue });
  }, [isConnected, recorderState.superSteadyEnabled, activeDeviceId, addLogEntry, updateRecorderState]);

  const handleDisconnect = useCallback(() => {
    if (activeDeviceId) {
      connectionManager.disconnectDevice(activeDeviceId);
    } else {
      connectionManager.disconnect();
    }
  }, [activeDeviceId]);

  const previewUrl =
    connectionMode === 'WEBSOCKET'
      ? streamUrl
      : undefined;

  return (
    <SafeAreaView style={styles.container} edges={['top']}>
      <View style={styles.topBar}>
        <StatusIndicator connectionState={connectionState} mode={connectionMode} />
        <TouchableOpacity style={styles.logButton} onPress={() => setShowLog(true)}>
          <Text style={styles.logButtonText}>Log</Text>
        </TouchableOpacity>
      </View>

      {hasMultipleDevices && (
        <View style={styles.deviceSelectorContainer}>
          <ScrollView horizontal showsHorizontalScrollIndicator={false} style={styles.deviceSelector}>
            {Array.from(connectedDevices.values()).map((device) => {
              const isActive = device.id === activeDeviceId;
              const statusColor =
                device.connectionState === 'connected' ? colors.success :
                device.connectionState === 'connecting' || device.connectionState === 'reconnecting' ? colors.warning :
                colors.error;
              return (
                <TouchableOpacity
                  key={device.id}
                  style={[styles.deviceChip, isActive && styles.deviceChipActive]}
                  onPress={() => setActiveDevice(device.id)}
                >
                  <View style={[styles.deviceDot, { backgroundColor: statusColor }]} />
                  <Text style={[styles.deviceChipText, isActive && styles.deviceChipTextActive]} numberOfLines={1}>
                    {device.name}
                  </Text>
                </TouchableOpacity>
              );
            })}
          </ScrollView>
        </View>
      )}

      <View style={styles.previewSection}>
        <LivePreview streamUrl={previewUrl} isConnected={isConnected} />
        {isConnected && (
          <View style={styles.faceOverlay}>
            <FaceIndicator
              faceDetected={recorderState.faceDetected}
              faceCount={recorderState.faceCount}
            />
          </View>
        )}
      </View>

      <View style={styles.controlsSection}>
        <CameraLensSelector
          cameras={availableCameras}
          selectedLens={recorderState.currentLens}
          onLensSelected={handleLensChange}
          disabled={!isConnected}
        />

        <View style={styles.row}>
          <View style={styles.pickerWrapper}>
            <ResolutionPicker
              selected={recorderState.resolution}
              onValueChange={handleResolutionChange}
              disabled={!isConnected}
            />
          </View>
          <View style={styles.steadyContainer}>
            <Text style={styles.steadyLabel}>Super Steady</Text>
            <Switch
              value={recorderState.superSteadyEnabled}
              onValueChange={handleSuperSteadyToggle}
              disabled={!isConnected}
              trackColor={{ false: colors.surface, true: colors.info }}
              thumbColor={recorderState.superSteadyEnabled ? colors.text : colors.textMuted}
            />
          </View>
        </View>

        <View style={styles.timerSection}>
          <TimerDisplay elapsedMs={recorderState.elapsedMs} isRecording={isRecording} />
        </View>

        <View style={styles.recordControls}>
          {isRecording && (
            <TouchableOpacity style={styles.pauseButton} onPress={handlePause}>
              <Text style={styles.pauseButtonText}>
                {recorderState.status === 'paused' ? 'Resume' : 'Pause'}
              </Text>
            </TouchableOpacity>
          )}
          <RecordButton
            isRecording={isRecording}
            onPress={handleRecordToggle}
            disabled={!isConnected}
          />
          {isRecording && <View style={styles.spacer} />}
        </View>

        {connectionState === 'connected' && (
          <TouchableOpacity style={styles.disconnectBtn} onPress={handleDisconnect}>
            <Text style={styles.disconnectText}>
              {hasMultipleDevices && activeDeviceId ? 'Disconnect Device' : 'Disconnect'}
            </Text>
          </TouchableOpacity>
        )}
      </View>

      <Modal visible={showLog} animationType="slide" presentationStyle="pageSheet">
        <CommandLog entries={logEntries} onClear={clearLog} />
        <TouchableOpacity style={styles.closeLog} onPress={() => setShowLog(false)}>
          <Text style={styles.closeLogText}>Close</Text>
        </TouchableOpacity>
      </Modal>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: colors.background,
  },
  topBar: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.sm,
  },
  logButton: {
    backgroundColor: colors.surface,
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.sm,
    borderRadius: borderRadius.md,
  },
  logButtonText: {
    color: colors.text,
    fontSize: fontSize.sm,
    fontWeight: '600',
  },
  previewSection: {
    flex: 1,
    marginHorizontal: spacing.lg,
    marginBottom: spacing.md,
    position: 'relative',
  },
  faceOverlay: {
    position: 'absolute',
    top: spacing.md,
    right: spacing.md,
  },
  controlsSection: {
    paddingHorizontal: spacing.lg,
    paddingBottom: spacing.lg,
    gap: spacing.md,
  },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.md,
  },
  pickerWrapper: {
    flex: 1,
  },
  steadyContainer: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: spacing.sm,
    backgroundColor: colors.surface,
    paddingHorizontal: spacing.md,
    paddingVertical: spacing.sm,
    borderRadius: borderRadius.md,
  },
  steadyLabel: {
    color: colors.textSecondary,
    fontSize: fontSize.sm,
  },
  timerSection: {
    alignItems: 'center',
    paddingVertical: spacing.sm,
  },
  recordControls: {
    flexDirection: 'row',
    justifyContent: 'center',
    alignItems: 'center',
    paddingVertical: spacing.md,
  },
  pauseButton: {
    backgroundColor: colors.warning,
    paddingHorizontal: spacing.xl,
    paddingVertical: spacing.md,
    borderRadius: borderRadius.full,
    marginRight: spacing.lg,
  },
  pauseButtonText: {
    color: colors.text,
    fontSize: fontSize.md,
    fontWeight: '700',
  },
  spacer: {
    width: 80,
  },
  disconnectBtn: {
    alignItems: 'center',
    paddingVertical: spacing.sm,
  },
  disconnectText: {
    color: colors.error,
    fontSize: fontSize.sm,
    fontWeight: '600',
  },
  closeLog: {
    backgroundColor: colors.surface,
    paddingVertical: spacing.lg,
    alignItems: 'center',
    borderTopWidth: 1,
    borderTopColor: colors.border,
  },
  closeLogText: {
    color: colors.text,
    fontSize: fontSize.lg,
    fontWeight: '600',
  },
  deviceSelectorContainer: {
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.sm,
  },
  deviceSelector: {
    flexDirection: 'row',
  },
  deviceChip: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: colors.surface,
    paddingHorizontal: spacing.md,
    paddingVertical: spacing.sm,
    borderRadius: borderRadius.full,
    marginRight: spacing.sm,
    gap: spacing.xs,
  },
  deviceChipActive: {
    backgroundColor: colors.info,
  },
  deviceDot: {
    width: 8,
    height: 8,
    borderRadius: 4,
  },
  deviceChipText: {
    color: colors.textSecondary,
    fontSize: fontSize.sm,
    fontWeight: '600',
    maxWidth: 100,
  },
  deviceChipTextActive: {
    color: colors.text,
  },
});
