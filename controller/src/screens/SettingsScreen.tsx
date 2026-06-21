import React, { useState } from 'react';
import { View, Text, StyleSheet, TextInput, TouchableOpacity, Alert } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useAppStore } from '../store/useAppStore';
import { colors, spacing, fontSize, borderRadius } from '../theme';

export default function SettingsScreen() {
  const { wsServerUrl, wsRoomId, setWsConfig } = useAppStore();
  const [localUrl, setLocalUrl] = useState(wsServerUrl);
  const [localRoom, setLocalRoom] = useState(wsRoomId);

  const handleSave = () => {
    setWsConfig({ serverUrl: localUrl.trim(), roomId: localRoom.trim() });
    Alert.alert('Saved', 'Settings have been updated.');
  };

  return (
    <SafeAreaView style={styles.container} edges={['top']}>
      <Text style={styles.title}>Settings</Text>

      <View style={styles.section}>
        <Text style={styles.sectionTitle}>WebSocket Defaults</Text>

        <View style={styles.inputGroup}>
          <Text style={styles.label}>Default Server URL</Text>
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
          <Text style={styles.label}>Default Room ID</Text>
          <TextInput
            style={styles.input}
            value={localRoom}
            onChangeText={setLocalRoom}
            placeholder="Enter default room ID"
            placeholderTextColor={colors.textMuted}
            autoCapitalize="none"
            autoCorrect={false}
          />
        </View>

        <TouchableOpacity style={styles.saveButton} onPress={handleSave}>
          <Text style={styles.saveButtonText}>Save Defaults</Text>
        </TouchableOpacity>
      </View>

      <View style={styles.section}>
        <Text style={styles.sectionTitle}>About</Text>
        <View style={styles.aboutRow}>
          <Text style={styles.aboutLabel}>App</Text>
          <Text style={styles.aboutValue}>Recorder Controller</Text>
        </View>
        <View style={styles.aboutRow}>
          <Text style={styles.aboutLabel}>Version</Text>
          <Text style={styles.aboutValue}>1.0.0</Text>
        </View>
        <View style={styles.aboutRow}>
          <Text style={styles.aboutLabel}>React Native</Text>
          <Text style={styles.aboutValue}>0.76.5 (New Arch)</Text>
        </View>
      </View>

      <View style={styles.section}>
        <Text style={styles.sectionTitle}>BLE UUIDs</Text>
        <View style={styles.uuidRow}>
          <Text style={styles.uuidLabel}>Service</Text>
          <Text style={styles.uuidValue} selectable>
            fa87c0d0-afac-11de-8a39-0800200c9a66
          </Text>
        </View>
        <View style={styles.uuidRow}>
          <Text style={styles.uuidLabel}>Command</Text>
          <Text style={styles.uuidValue} selectable>
            fa87c0d1-afac-11de-8a39-0800200c9a66
          </Text>
        </View>
        <View style={styles.uuidRow}>
          <Text style={styles.uuidLabel}>Status</Text>
          <Text style={styles.uuidValue} selectable>
            fa87c0d2-afac-11de-8a39-0800200c9a66
          </Text>
        </View>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: colors.background,
    padding: spacing.lg,
    gap: spacing.xl,
  },
  title: {
    fontSize: fontSize.title,
    fontWeight: '800',
    color: colors.text,
  },
  section: {
    gap: spacing.md,
  },
  sectionTitle: {
    fontSize: fontSize.lg,
    fontWeight: '700',
    color: colors.text,
    marginBottom: spacing.sm,
  },
  inputGroup: {
    gap: spacing.sm,
  },
  label: {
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
  saveButton: {
    backgroundColor: colors.info,
    borderRadius: borderRadius.md,
    paddingVertical: spacing.md,
    alignItems: 'center',
    marginTop: spacing.sm,
  },
  saveButtonText: {
    color: colors.text,
    fontSize: fontSize.md,
    fontWeight: '700',
  },
  aboutRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    paddingVertical: spacing.sm,
    borderBottomWidth: 1,
    borderBottomColor: colors.border,
  },
  aboutLabel: {
    color: colors.textSecondary,
    fontSize: fontSize.md,
  },
  aboutValue: {
    color: colors.text,
    fontSize: fontSize.md,
    fontWeight: '500',
  },
  uuidRow: {
    gap: 2,
    marginBottom: spacing.sm,
  },
  uuidLabel: {
    color: colors.textSecondary,
    fontSize: fontSize.xs,
    fontWeight: '600',
    textTransform: 'uppercase',
  },
  uuidValue: {
    color: colors.textMuted,
    fontSize: fontSize.xs,
    fontFamily: 'monospace',
  },
});
