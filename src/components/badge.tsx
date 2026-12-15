import { StyleSheet, Text, View } from 'react-native';

import { Colors, Fonts } from '@/constants/theme';

/** Small pixel label, e.g. the game's language ("ITA"). Italian in mint, others in white. */
export function Badge({ label }: { label: string }) {
  const main = label === 'ITA';
  return (
    <View style={[styles.badge, !main && styles.other]}>
      <Text style={styles.text}>{label}</Text>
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
  text: { color: Colors.silhouette, fontFamily: Fonts.labelBold, fontSize: 11, letterSpacing: 0.5 },
});
