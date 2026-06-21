import React from 'react';
import { Text, StyleSheet } from 'react-native';
import { colors, fontSize } from '../theme';

interface Props {
  elapsedMs: number;
  isRecording: boolean;
}

function formatTime(ms: number): string {
  const totalSeconds = Math.floor(ms / 1000);
  const hours = Math.floor(totalSeconds / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  const seconds = totalSeconds % 60;

  const pad = (n: number) => n.toString().padStart(2, '0');

  if (hours > 0) {
    return `${pad(hours)}:${pad(minutes)}:${pad(seconds)}`;
  }
  return `${pad(minutes)}:${pad(seconds)}`;
}

export default function TimerDisplay({ elapsedMs, isRecording }: Props) {
  return (
    <Text style={[styles.timer, isRecording && styles.timerRecording]}>
      {formatTime(elapsedMs)}
    </Text>
  );
}

const styles = StyleSheet.create({
  timer: {
    fontFamily: 'monospace',
    fontSize: fontSize.title,
    fontWeight: '700',
    color: colors.text,
    textAlign: 'center',
    fontVariant: ['tabular-nums'],
  },
  timerRecording: {
    color: colors.primary,
  },
});
