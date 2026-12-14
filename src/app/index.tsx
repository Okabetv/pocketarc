import { Image } from 'expo-image';
import { router, useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { ActivityIndicator, Alert, StyleSheet, Text, View } from 'react-native';

import {
  extractArchive,
  getGamesDirectory,
  importZip,
  isEngineAvailable,
  launchGame,
  listArchives,
  listGames,
  pickZip,
  type GameArchive,
  type InstalledGame,
} from '../../modules/retrodex-engine';
import { Button } from '@/components/button';
import { Card } from '@/components/card';
import { Screen } from '@/components/screen';
import { Colors, Spacing } from '@/constants/theme';

export default function LibraryScreen() {
  const { t } = useTranslation();
  const [games, setGames] = useState<InstalledGame[]>([]);
  const [archives, setArchives] = useState<GameArchive[]>([]);
  const [extracting, setExtracting] = useState<{
    path: string;
    name?: string;
    done: number;
    total: number;
  } | null>(null);
  const engine = isEngineAvailable();

  const refresh = useCallback(() => {
    setGames(engine ? listGames() : []);
    setArchives(engine ? listArchives() : []);
  }, [engine]);

  const extract = async (archive: GameArchive) => {
    setExtracting({ path: archive.path, done: 0, total: 0 });
    try {
      await extractArchive(archive.path, (done, total) =>
        setExtracting({ path: archive.path, done, total })
      );
    } catch (e) {
      Alert.alert(t('library.extractError', { message: (e as Error).message }));
    } finally {
      setExtracting(null);
      refresh();
    }
  };

  useFocusEffect(refresh);

  const chooseZip = async () => {
    try {
      const zip = await pickZip();
      if (!zip) return;
      setExtracting({ path: zip.uri, name: zip.name, done: 0, total: zip.size });
      await importZip(zip, (done, total) =>
        setExtracting({ path: zip.uri, name: zip.name, done, total })
      );
    } catch (e) {
      Alert.alert(t('library.extractError', { message: (e as Error).message }));
    } finally {
      setExtracting(null);
      refresh();
    }
  };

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
          <Button
            label={t('library.play')}
            disabled={extracting !== null}
            onPress={() => play(game)}
          />
        </Card>
      ))}

      {archives.map((archive) => (
        <Card key={archive.path}>
          <Text style={styles.gameTitle}>{archive.name}</Text>
          <Text style={styles.gameFolder}>
            {extracting?.path === archive.path
              ? t('library.extracting', { percent: percent(extracting) })
              : t('library.archiveSize', { size: (archive.size / 1e9).toFixed(1) })}
          </Text>
          {extracting?.path === archive.path ? (
            <ActivityIndicator color={Colors.accent} />
          ) : (
            <Button
              label={t('library.extract')}
              variant="secondary"
              disabled={extracting !== null}
              onPress={() => extract(archive)}
            />
          )}
        </Card>
      ))}

      {extracting?.name && (
        <Card>
          <Text style={styles.gameTitle}>{extracting.name}</Text>
          <Text style={styles.gameFolder}>
            {t('library.extracting', { percent: percent(extracting) })}
          </Text>
          <ActivityIndicator color={Colors.accent} />
        </Card>
      )}

      {games.length === 0 && archives.length === 0 && !extracting && (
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
          <Button
            label={t('library.chooseZip')}
            disabled={extracting !== null}
            onPress={chooseZip}
          />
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

function percent(p: { done: number; total: number }): number {
  return p.total > 0 ? Math.min(100, Math.floor((p.done / p.total) * 100)) : 0;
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
