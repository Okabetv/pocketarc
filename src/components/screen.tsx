import type { ReactNode } from 'react';
import { ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { Colors, Spacing } from '@/constants/theme';

type Props = {
  title: string;
  /** Replaces the plain title with a custom header. */
  header?: ReactNode;
  children: ReactNode;
};

/** Common page frame: safe area, dark background, big title. */
export function Screen({ title, header, children }: Props) {
  return (
    <SafeAreaView style={styles.safeArea} edges={['top', 'left', 'right']}>
      <ScrollView contentContainerStyle={styles.content}>
        {header ?? (
          <Text style={styles.title} accessibilityRole="header">
            {title}
          </Text>
        )}
        <View style={styles.body}>{children}</View>
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: Colors.background },
  content: { flexGrow: 1, padding: Spacing.lg, paddingBottom: 120 },
  title: { color: Colors.text, fontSize: 32, fontWeight: '700', marginBottom: Spacing.lg },
  body: { flexGrow: 1, gap: Spacing.md },
});
