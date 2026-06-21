import React from 'react';
import { View, Text, TouchableOpacity, StyleSheet, ScrollView } from 'react-native';
import { colors, spacing, fontSize, borderRadius } from '../theme';
import type { LensType, CameraInfo } from '../types';

interface Props {
  cameras: CameraInfo[];
  selectedLens: LensType;
  onLensSelected: (lens: LensType) => void;
  disabled?: boolean;
}

const lensIcons: Record<LensType, string> = {
  ULTRAWIDE: '0.7x',
  WIDE: '1x',
  TELE_2X: '2x',
  TELE_5X: '5x',
};

export default function CameraLensSelector({
  cameras,
  selectedLens,
  onLensSelected,
  disabled = false,
}: Props) {
  return (
    <ScrollView
      horizontal
      showsHorizontalScrollIndicator={false}
      contentContainerStyle={styles.container}
    >
      {cameras.map((camera) => {
        const isSelected = camera.lensType === selectedLens;
        return (
          <TouchableOpacity
            key={camera.id}
            style={[styles.chip, isSelected && styles.chipSelected]}
            onPress={() => onLensSelected(camera.lensType)}
            disabled={disabled}
            activeOpacity={0.7}
          >
            <Text style={[styles.chipText, isSelected && styles.chipTextSelected]}>
              {camera.label || lensIcons[camera.lensType]}
            </Text>
          </TouchableOpacity>
        );
      })}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: {
    gap: spacing.sm,
    paddingHorizontal: spacing.sm,
    paddingVertical: spacing.sm,
  },
  chip: {
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.sm,
    borderRadius: borderRadius.full,
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
    minWidth: 56,
    alignItems: 'center',
  },
  chipSelected: {
    backgroundColor: colors.info,
    borderColor: colors.info,
  },
  chipText: {
    color: colors.textSecondary,
    fontSize: fontSize.md,
    fontWeight: '600',
  },
  chipTextSelected: {
    color: colors.text,
  },
});
