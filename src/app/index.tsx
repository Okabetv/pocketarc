import { Image } from 'expo-image';
import { router, useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Alert, StyleSheet, Text, View } from 'react-native';

import {
  getGamesDirectory,
  isEngineAvailable,
  launchGame,
  listGames,
  type InstalledGame,
} from '../../modules/retrodex-engine';
import { Button } from '@/components/button';
import { Card } from '@/components/card';
import { Screen } from '@/components/screen';
import { Colors, Spacing } from '@/constants/theme';

export default function LibraryScreen() {
  const { t } = useTranslation();
  const [games, setGames] = useState<InstalledGame[]>([]);
  const engine = isEngineAvailable();

  const refresh = useCallback(() => {
    setGames(engine ? listGames() : []);
  }, [engine]);

  useFocusEffect(refresh);

  const play = (game: InstalledGame) => {
    try {
      launchGame(game.path);
    } catch (e) {
      Alert.alert(t('library.launchError', { message: (e as Error).message }));
    }
  };

  return (
    <Screen title={t('library.title')}>
      {games.map((game) => (
        <Card key={game.path}>
          <Text style={styles.gameTitle}>{game.title}</Text>
          <Text style={styles.gameFolder}>{game.folder}</Text>
          <Button label={t('library.play')} onPress={() => play(game)} />
        </Card>
      ))}

      {games.length === 0 && (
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
      )}

      {/* Temporary (roadmap phases 2-3): games copied by hand until the import flow exists. */}
      {engine && (
        <Card>
          <Text style={styles.testTitle}>{t('library.testTitle')}</Text>
          <Text style={styles.testBody}>{t('library.testBody')}</Text>
          <Text style={styles.path} selectable>
            {getGamesDirectory()}
          </Text>
          <Button label={t('library.refresh')} variant="secondary" onPress={refresh} />
        </Card>
      )}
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
  gameTitle: { color: Colors.text, fontSize: 20, fontWeight: '700' },
  gameFolder: { color: Colors.textMuted, fontSize: 13 },
  testTitle: { color: Colors.accent, fontSize: 16, fontWeight: '700' },
  testBody: { color: Colors.textSecondary, fontSize: 14, lineHeight: 20 },
  path: { color: Colors.text, fontSize: 13, fontFamily: 'monospace' },
});
