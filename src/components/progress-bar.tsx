import { StyleSheet, View } from 'react-native';

import { Colors } from '@/constants/theme';

const SEGMENTS = 20;

/** Segmented pixel progress bar (0-100). */
export function ProgressBar({ percent }: { percent: number }) {
  const filled = Math.round((Math.max(0, Math.min(100, percent)) / 100) * SEGMENTS);
  return (
    <View
      style={styles.bar}
      accessibilityRole="progressbar"
      accessibilityValue={{ min: 0, max: 100, now: percent }}>
      {Array.from({ length: SEGMENTS }, (_, i) => (
        <View key={i} style={[styles.segment, i < filled && styles.filled]} />
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  bar: {
    flexDirection: 'row',
    gap: 2,
    padding: 3,
    borderWidth: 2,
    borderColor: Colors.border,
    borderRadius: 4,
    backgroundColor: Colors.silhouette,
  },
  segment: { flex: 1, height: 12, backgroundColor: Colors.surfaceRaised },
  filled: { backgroundColor: Colors.accent },
});
