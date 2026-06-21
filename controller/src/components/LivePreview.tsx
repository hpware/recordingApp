import React from 'react';
import { View, Image, StyleSheet, Text } from 'react-native';
import { colors, spacing, fontSize, borderRadius } from '../theme';

interface Props {
  streamUrl?: string;
  isConnected: boolean;
}

export default function LivePreview({ streamUrl, isConnected }: Props) {
  if (!isConnected) {
    return (
      <View style={[styles.container, styles.placeholder]}>
        <Text style={styles.placeholderIcon}>&#127909;</Text>
        <Text style={styles.placeholderText}>Not Connected</Text>
        <Text style={styles.placeholderSubtext}>Connect to a recorder to see preview</Text>
      </View>
    );
  }

  if (!streamUrl) {
    return (
      <View style={[styles.container, styles.placeholder]}>
        <Text style={styles.placeholderIcon}>&#128247;</Text>
        <Text style={styles.placeholderText}>No Preview</Text>
        <Text style={styles.placeholderSubtext}>Preview not available in this mode</Text>
      </View>
    );
  }

  return (
    <View style={styles.container}>
      <Image
        source={{ uri: streamUrl }}
        style={styles.stream}
        resizeMode="contain"
        onError={() => {}}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: colors.surface,
    borderRadius: borderRadius.lg,
    overflow: 'hidden',
  },
  placeholder: {
    justifyContent: 'center',
    alignItems: 'center',
    gap: spacing.sm,
  },
  placeholderIcon: {
    fontSize: 48,
  },
  placeholderText: {
    color: colors.textSecondary,
    fontSize: fontSize.lg,
    fontWeight: '600',
  },
  placeholderSubtext: {
    color: colors.textMuted,
    fontSize: fontSize.sm,
  },
  stream: {
    flex: 1,
    width: '100%',
    height: '100%',
  },
});
