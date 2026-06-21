import React from 'react';
import { View, Text, StyleSheet } from 'react-native';
import Svg, { Circle } from 'react-native-svg';
import { colors, spacing, fontSize, borderRadius } from '../theme';
import type { ConnectionState, ConnectionMode } from '../types';

interface Props {
  connectionState: ConnectionState;
  mode: ConnectionMode | null;
}

const stateColors: Record<ConnectionState, string> = {
  connected: colors.success,
  connecting: colors.warning,
  reconnecting: colors.warning,
  disconnected: colors.error,
};

const stateLabels: Record<ConnectionState, string> = {
  connected: 'Connected',
  connecting: 'Connecting...',
  reconnecting: 'Reconnecting...',
  disconnected: 'Disconnected',
};

export default function StatusIndicator({ connectionState, mode }: Props) {
  const dotColor = stateColors[connectionState];
  const isPulsing = connectionState === 'connecting' || connectionState === 'reconnecting';

  return (
    <View style={styles.container}>
      <View style={styles.dotContainer}>
        <Svg width={14} height={14} viewBox="0 0 14 14">
          <Circle cx={7} cy={7} r={7} fill={dotColor} opacity={isPulsing ? 0.5 : 1} />
          <Circle cx={7} cy={7} r={4} fill={dotColor} />
        </Svg>
      </View>
      <Text style={[styles.label, { color: dotColor }]}>{stateLabels[connectionState]}</Text>
      {mode && (
        <View style={styles.modeBadge}>
          <Text style={styles.modeText}>{mode === 'BLE' ? 'BLE' : 'WS'}</Text>
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: spacing.md,
    paddingVertical: spacing.sm,
    backgroundColor: colors.surface,
    borderRadius: borderRadius.md,
    gap: spacing.sm,
  },
  dotContainer: {
    width: 14,
    height: 14,
  },
  label: {
    fontSize: fontSize.sm,
    fontWeight: '600',
  },
  modeBadge: {
    backgroundColor: colors.info,
    paddingHorizontal: spacing.sm,
    paddingVertical: 2,
    borderRadius: borderRadius.sm,
    marginLeft: spacing.xs,
  },
  modeText: {
    color: colors.text,
    fontSize: fontSize.xs,
    fontWeight: '700',
  },
});
