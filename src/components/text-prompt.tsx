import { useState } from 'react';
import { KeyboardAvoidingView, Modal, Pressable, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';

import { Button } from '@/components/button';
import { Colors, Fonts, Radius, Spacing } from '@/constants/theme';

type Props = {
  /** Shown when not null. */
  title: string | null;
  hint?: string;
  initial?: string;
  confirmLabel: string;
  cancelLabel: string;
  busy?: boolean;
  onConfirm: (text: string) => void;
  onClose: () => void;
};

/** Small dialog with one text field (Android has no Alert.prompt). Give it a key to reset the text. */
export function TextPrompt({ title, hint, initial, confirmLabel, cancelLabel, busy, onConfirm, onClose }: Props) {
  const [text, setText] = useState(initial ?? '');
  return (
    <Modal visible={title !== null} transparent animationType="fade" onRequestClose={onClose}>
      <KeyboardAvoidingView behavior="padding" style={styles.fill}>
        {/* "handled": a tap on a button works at once, even with the keyboard open. */}
        <ScrollView contentContainerStyle={styles.center} keyboardShouldPersistTaps="handled" scrollEnabled={false}>
          <Pressable
            style={StyleSheet.absoluteFill}
            onPress={busy ? undefined : onClose}
            accessibilityLabel={cancelLabel}
          />
          <View style={styles.box}>
            <Text style={styles.title}>{title}</Text>
            {hint && <Text style={styles.hint}>{hint}</Text>}
            <TextInput
              value={text}
              onChangeText={setText}
              autoFocus
              autoCorrect={false}
              autoCapitalize="none"
              editable={!busy}
              returnKeyType="search"
              onSubmitEditing={() => !busy && onConfirm(text)}
              style={styles.input}
              placeholderTextColor={Colors.textMuted}
              selectionColor={Colors.accent}
            />
            <View style={styles.row}>
              <View style={styles.flex}>
                <Button label={cancelLabel} variant="secondary" disabled={busy} onPress={onClose} />
              </View>
              <View style={styles.flex}>
                <Button label={confirmLabel} disabled={busy || !text.trim()} onPress={() => onConfirm(text)} />
              </View>
            </View>
          </View>
        </ScrollView>
      </KeyboardAvoidingView>
    </Modal>
  );
}

const styles = StyleSheet.create({
  fill: { flex: 1 },
  center: {
    flexGrow: 1,
    justifyContent: 'center',
    padding: Spacing.lg,
    backgroundColor: 'rgba(7,5,26,0.6)',
  },
  box: {
    backgroundColor: Colors.surface,
    borderRadius: Radius.lg,
    borderWidth: 2,
    borderColor: Colors.primary,
    padding: Spacing.lg,
    gap: Spacing.md,
  },
  title: { color: Colors.text, fontFamily: Fonts.labelBold, fontSize: 16 },
  hint: { color: Colors.textSecondary, fontSize: 13, lineHeight: 18 },
  input: {
    color: Colors.text,
    fontSize: 16,
    borderWidth: 1,
    borderColor: Colors.border,
    borderRadius: Radius.md,
    paddingHorizontal: Spacing.md,
    paddingVertical: 10,
    backgroundColor: Colors.background,
  },
  row: { flexDirection: 'row', gap: Spacing.sm },
  flex: { flex: 1 },
});
