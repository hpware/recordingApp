export const colors = {
  background: '#000000',
  surface: '#1a1a2e',
  surfaceLight: '#252542',
  primary: '#e74c3c',
  primaryDark: '#c0392b',
  success: '#2ecc71',
  successDark: '#27ae60',
  info: '#3498db',
  infoDark: '#2980b9',
  warning: '#f39c12',
  warningDark: '#e67e22',
  error: '#e74c3c',
  text: '#ffffff',
  textSecondary: '#a0a0b0',
  textMuted: '#6c6c7e',
  border: '#2a2a3e',
  overlay: 'rgba(0,0,0,0.6)',
} as const;

export const spacing = {
  xs: 4,
  sm: 8,
  md: 12,
  lg: 16,
  xl: 24,
  xxl: 32,
} as const;

export const borderRadius = {
  sm: 4,
  md: 8,
  lg: 12,
  xl: 16,
  full: 9999,
} as const;

export const fontSize = {
  xs: 10,
  sm: 12,
  md: 14,
  lg: 16,
  xl: 20,
  xxl: 28,
  title: 34,
} as const;

export const theme = {
  colors,
  spacing,
  borderRadius,
  fontSize,
} as const;

export type Theme = typeof theme;
