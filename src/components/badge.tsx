import { StyleSheet, Text, View } from 'react-native';

import { Colors, Fonts } from '@/constants/theme';

type Tone = 'main' | 'other' | 'muted';

/**
 * Small pixel label, e.g. the game's language ("ITA") or console ("GBA").
 * Without a tone, Italian is mint and other languages white.
 */
export function Badge({ label, tone }: { label: string; tone?: Tone }) {
  const kind = tone ?? (label === 'ITA' ? 'main' : 'other');
  return (
    <View style={[styles.badge, kind === 'other' && styles.other, kind === 'muted' && styles.muted]}>
      <Text style={[styles.text, kind === 'muted' && styles.mutedText]}>{label}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  badge: {
    alignSelf: 'flex-start',
    backgroundColor: Colors.accent,
    borderRadius: 4,
    paddingHorizontal: 6,
    paddingVertical: 1,
  },
  other: { backgroundColor: Colors.text },
  muted: { backgroundColor: Colors.border },
  text: { color: Colors.silhouette, fontFamily: Fonts.labelBold, fontSize: 11, letterSpacing: 0.5 },
  mutedText: { color: Colors.textSecondary },
});
