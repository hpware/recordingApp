import React from 'react';
import { View, Text, StyleSheet } from 'react-native';
import Svg, { Circle } from 'react-native-svg';
import { colors, spacing, fontSize, borderRadius } from '../theme';

interface Props {
  faceDetected: boolean;
  faceCount: number;
}

export default function FaceIndicator({ faceDetected, faceCount }: Props) {
  const dotColor = faceDetected ? colors.success : colors.textMuted;

  return (
    <View style={styles.container}>
      <Svg width={10} height={10} viewBox="0 0 10 10">
        <Circle cx={5} cy={5} r={5} fill={dotColor} />
      </Svg>
      <Text style={[styles.label, { color: faceDetected ? colors.success : colors.textMuted }]}>
        {faceDetected ? `${faceCount} face${faceCount !== 1 ? 's' : ''}` : 'No face'}
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: 'rgba(0,0,0,0.6)',
    paddingHorizontal: spacing.sm,
    paddingVertical: spacing.xs,
    borderRadius: borderRadius.sm,
    gap: spacing.xs,
  },
  label: {
    fontSize: fontSize.xs,
    fontWeight: '600',
  },
});
