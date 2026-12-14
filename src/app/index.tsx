import { Image } from 'expo-image';
import { router } from 'expo-router';
import { useTranslation } from 'react-i18next';
import { StyleSheet, Text, View } from 'react-native';

import { Button } from '@/components/button';
import { Screen } from '@/components/screen';
import { Colors, Spacing } from '@/constants/theme';

export default function LibraryScreen() {
  const { t } = useTranslation();

  // The game list arrives with the import flow (roadmap phase 4).
  return (
    <Screen title={t('library.title')}>
      <View style={styles.empty}>
        <Image
          source={require('@/assets/images/logo-rounded.png')}
          style={styles.logo}
          accessibilityIgnoresInvertColors
        />
        <Text style={styles.emptyTitle}>{t('library.emptyTitle')}</Text>
        <Text style={styles.emptyBody}>{t('library.emptyBody')}</Text>
        <Button label={t('library.addFirst')} onPress={() => router.navigate('/add')} />
      </View>
    </Screen>
  );
}

const styles = StyleSheet.create({
  empty: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    gap: Spacing.md,
    paddingHorizontal: Spacing.md,
  },
  logo: { width: 132, height: 132, marginBottom: Spacing.sm },
  emptyTitle: { color: Colors.text, fontSize: 22, fontWeight: '700', textAlign: 'center' },
  emptyBody: {
    color: Colors.textSecondary,
    fontSize: 16,
    lineHeight: 23,
    textAlign: 'center',
    marginBottom: Spacing.sm,
  },
});
