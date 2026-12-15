import { Pressable, StyleSheet, Text, View } from 'react-native';

import { Badge } from '@/components/badge';
import { GameCover } from '@/components/game-cover';
import { Colors, Fonts, Radius, Spacing } from '@/constants/theme';

type Props = {
  title: string;
  subtitle: string;
  cover?: string;
  /** Language label such as "ITA", when known. */
  badge?: string | null;
  playLabel: string;
  disabled?: boolean;
  onPress: () => void;
  /** Opens the game's options (e.g. delete). */
  onLongPress?: () => void;
};

/** A game shown as a pixel-art cartridge: notched shell, ridges, cover label. */
export function Cartridge({
  title,
  subtitle,
  cover,
  badge,
  playLabel,
  disabled,
  onPress,
  onLongPress,
}: Props) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={`${playLabel} ${title}`}
      disabled={disabled}
      onPress={onPress}
      onLongPress={onLongPress}
      style={({ pressed }) => [styles.shell, pressed && styles.pressed, disabled && styles.disabled]}>
      {({ pressed }) => (
        <>
          <View style={styles.ridges}>
            {Array.from({ length: 9 }, (_, i) => (
              <View key={i} style={styles.ridge} />
            ))}
          </View>
          <View style={styles.notch} />
          <View style={styles.label}>
            <GameCover uri={cover} seed={title} style={styles.cover} />
            <View style={styles.text}>
              <Text style={styles.title} numberOfLines={2}>
                {title.toUpperCase()}
              </Text>
              <Text style={styles.subtitle} numberOfLines={2}>
                {subtitle}
              </Text>
              {badge && <Badge label={badge} />}
            </View>
            <View style={[styles.play, pressed && styles.playPressed]}>
              <Text style={styles.playIcon}>▶</Text>
            </View>
          </View>
        </>
      )}
    </Pressable>
  );
}

const NOTCH = 22;

const styles = StyleSheet.create({
  shell: {
    backgroundColor: Colors.surfaceRaised,
    borderRadius: Radius.sm,
    paddingHorizontal: Spacing.sm + 2,
    paddingTop: Spacing.md,
    paddingBottom: Spacing.sm + 2,
    borderBottomWidth: 4,
    borderBottomColor: Colors.silhouette,
  },
  pressed: { backgroundColor: Colors.primaryStrong, transform: [{ translateY: 2 }] },
  disabled: { opacity: 0.5 },
  ridges: {
    position: 'absolute',
    top: 5,
    left: 36,
    flexDirection: 'row',
    gap: 4,
  },
  ridge: { width: 6, height: 3, backgroundColor: 'rgba(0,0,0,0.35)' },
  // Cut corner drawn as a triangle in the page colour.
  notch: {
    position: 'absolute',
    top: 0,
    right: 0,
    width: 0,
    height: 0,
    borderTopWidth: NOTCH,
    borderLeftWidth: NOTCH,
    borderTopColor: Colors.background,
    borderLeftColor: 'transparent',
  },
  label: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: Spacing.sm + 2,
    backgroundColor: Colors.silhouette,
    borderRadius: 6,
    padding: Spacing.sm,
  },
  cover: { width: 96, height: 72, borderRadius: 3 },
  text: { flex: 1, gap: 6 },
  title: { color: Colors.text, fontFamily: Fonts.labelBold, fontSize: 15, lineHeight: 18 },
  subtitle: { color: Colors.textSecondary, fontSize: 12 },
  play: {
    width: 36,
    height: 36,
    borderRadius: 18,
    backgroundColor: Colors.accent,
    alignItems: 'center',
    justifyContent: 'center',
  },
  playPressed: { backgroundColor: Colors.text },
  playIcon: { color: Colors.silhouette, fontSize: 14, marginLeft: 2 },
});
