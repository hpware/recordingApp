import React, { useState } from 'react';
import { View, Text, TouchableOpacity, StyleSheet, Modal, FlatList } from 'react-native';
import { colors, spacing, fontSize, borderRadius } from '../theme';

interface Props {
  selected: string;
  onValueChange: (value: string) => void;
  disabled?: boolean;
}

const RESOLUTIONS = ['1080p30', '1080p60', '4K30', '4K60'];

export default function ResolutionPicker({ selected, onValueChange, disabled = false }: Props) {
  const [visible, setVisible] = useState(false);

  return (
    <View>
      <TouchableOpacity
        style={[styles.picker, disabled && styles.disabled]}
        onPress={() => !disabled && setVisible(true)}
        activeOpacity={0.7}
      >
        <Text style={styles.label}>Resolution</Text>
        <Text style={styles.value}>{selected}</Text>
      </TouchableOpacity>

      <Modal visible={visible} transparent animationType="fade">
        <TouchableOpacity
          style={styles.overlay}
          activeOpacity={1}
          onPress={() => setVisible(false)}
        >
          <View style={styles.modal}>
            <Text style={styles.modalTitle}>Select Resolution</Text>
            <FlatList
              data={RESOLUTIONS}
              keyExtractor={(item) => item}
              renderItem={({ item }) => (
                <TouchableOpacity
                  style={[styles.option, item === selected && styles.optionSelected]}
                  onPress={() => {
                    onValueChange(item);
                    setVisible(false);
                  }}
                >
                  <Text
                    style={[styles.optionText, item === selected && styles.optionTextSelected]}
                  >
                    {item}
                  </Text>
                </TouchableOpacity>
              )}
            />
          </View>
        </TouchableOpacity>
      </Modal>
    </View>
  );
}

const styles = StyleSheet.create({
  picker: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    backgroundColor: colors.surface,
    paddingHorizontal: spacing.lg,
    paddingVertical: spacing.md,
    borderRadius: borderRadius.md,
    borderWidth: 1,
    borderColor: colors.border,
  },
  disabled: {
    opacity: 0.5,
  },
  label: {
    color: colors.textSecondary,
    fontSize: fontSize.md,
  },
  value: {
    color: colors.text,
    fontSize: fontSize.md,
    fontWeight: '600',
  },
  overlay: {
    flex: 1,
    backgroundColor: colors.overlay,
    justifyContent: 'center',
    alignItems: 'center',
  },
  modal: {
    backgroundColor: colors.surface,
    borderRadius: borderRadius.lg,
    padding: spacing.lg,
    width: '80%',
    maxHeight: '60%',
  },
  modalTitle: {
    color: colors.text,
    fontSize: fontSize.lg,
    fontWeight: '700',
    marginBottom: spacing.md,
    textAlign: 'center',
  },
  option: {
    paddingVertical: spacing.md,
    paddingHorizontal: spacing.lg,
    borderRadius: borderRadius.md,
  },
  optionSelected: {
    backgroundColor: colors.info,
  },
  optionText: {
    color: colors.text,
    fontSize: fontSize.md,
    textAlign: 'center',
  },
  optionTextSelected: {
    fontWeight: '700',
  },
});
