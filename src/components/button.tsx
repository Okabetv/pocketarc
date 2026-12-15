import { Pressable, StyleSheet, Text } from 'react-native';

import { Colors, Fonts, Radius, Spacing } from '@/constants/theme';

type Props = {
  label: string;
  onPress?: () => void;
  variant?: 'primary' | 'secondary';
  disabled?: boolean;
};

export function Button({ label, onPress, variant = 'primary', disabled }: Props) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityState={{ disabled }}
      disabled={disabled}
      onPress={onPress}
      style={({ pressed }) => [
        styles.base,
        variant === 'primary' ? styles.primary : styles.secondary,
        disabled && styles.disabled,
        pressed && styles.pressed,
      ]}>
      <Text
        style={[styles.label, variant === 'secondary' && styles.labelSecondary]}
        numberOfLines={1}
        adjustsFontSizeToFit
        minimumFontScale={0.75}>
        {label}
      </Text>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  base: {
    borderRadius: Radius.md,
    paddingVertical: Spacing.md - 2,
    paddingHorizontal: Spacing.md,
    alignItems: 'center',
    justifyContent: 'center',
  },
  // Raised "game button": a darker bottom edge that disappears when pressed.
  primary: {
    backgroundColor: Colors.accent,
    borderBottomWidth: 4,
    borderBottomColor: Colors.accentShadow,
  },
  secondary: {
    backgroundColor: Colors.surfaceRaised,
    borderWidth: 1,
    borderColor: Colors.primary,
    borderBottomWidth: 4,
  },
  disabled: { opacity: 0.4 },
  pressed: { borderBottomWidth: 1, marginTop: 3 },
  label: { color: Colors.silhouette, fontFamily: Fonts.labelBold, fontSize: 16 },
  labelSecondary: { color: Colors.text },
});
