import { Image } from 'expo-image';
import { router, useFocusEffect } from 'expo-router';
import { useCallback, useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { ActivityIndicator, Alert, AppState, Pressable, StyleSheet, Text, View } from 'react-native';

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
import { Badge } from '@/components/badge';
import { Cartridge } from '@/components/cartridge';
import { GameCover } from '@/components/game-cover';
import { Screen } from '@/components/screen';
import { Colors, Fonts, Radius, Spacing } from '@/constants/theme';
import { guessLanguage } from '@/lib/game-language';
import {
  addPlayTime,
  daysAgo,
  loadPlayHistory,
  markPlayed,
  playTime,
  type PlayHistory,
} from '@/lib/play-history';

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
  const [history, setHistory] = useState<PlayHistory>({});
  const engine = isEngineAvailable();

  // Game currently open in the engine. The engine is another Android screen:
  // Retrodex goes to the background while it runs and comes back when the
  // player exits, which is when the session time is added.
  const session = useRef<{ path: string; start: number; left: boolean } | null>(null);

  useEffect(() => {
    loadPlayHistory().then(setHistory);
    const sub = AppState.addEventListener('change', (state) => {
      const current = session.current;
      if (!current) return;
      if (state === 'background') current.left = true;
      else if (state === 'active' && current.left) {
        session.current = null;
        addPlayTime(current.path, current.start).then(setHistory);
      }
    });
    return () => sub.remove();
  }, []);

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
      session.current = startSession(game.path);
      markPlayed(game.path, session.current.start).then(setHistory);
    } catch (e) {
      Alert.alert(t('library.launchError', { message: (e as Error).message }));
    }
  };

  // Most recently played first; games never played keep alphabetical order.
  const sorted = [...games].sort((a, b) => (history[b.path]?.last ?? 0) - (history[a.path]?.last ?? 0));
  const [featured, ...others] = sorted;

  const lastPlayedText = (game: InstalledGame) => {
    const stats = history[game.path];
    if (!stats?.last) return t('library.neverPlayed');
    const days = daysAgo(stats.last);
    const when =
      days <= 0
        ? t('library.playedToday')
        : days === 1
          ? t('library.playedYesterday')
          : t('library.playedDaysAgo', { count: days });
    const time = playTime(stats.totalMs);
    if (!time) return when;
    const total = time.hours
      ? t('library.playTimeHours', time)
      : t('library.playTimeMinutes', time);
    return `${when} · ${total}`;
  };

  const header = (
    <View style={styles.header}>
      <Image
        source={require('@/assets/images/logo-rounded.png')}
        style={styles.headerLogo}
        accessibilityIgnoresInvertColors
      />
      <Text style={styles.headerTitle} accessibilityRole="header">
        {t('library.title')}
      </Text>
      {games.length > 0 && (
        <Text style={styles.counter}>{t('library.gameCount', { count: games.length })}</Text>
      )}
    </View>
  );

  return (
    <Screen title={t('library.title')} header={header}>
      {featured && (
        <Pressable
          accessibilityRole="button"
          accessibilityLabel={`${t('library.continue')} ${featured.title}`}
          disabled={extracting !== null}
          onPress={() => play(featured)}
          style={({ pressed }) => [styles.hero, pressed && styles.heroPressed]}>
          <GameCover uri={featured.cover} seed={featured.title} style={styles.heroCover} />
          <View style={styles.heroShade} pointerEvents="none">
            {SHADE.map((opacity, i) => (
              <View key={i} style={[styles.heroShadeStep, { opacity }]} />
            ))}
          </View>
          <View style={styles.heroText}>
            <Text style={styles.heroKicker}>
              {history[featured.path]?.last ? t('library.lastSession') : t('library.readyToPlay')}
            </Text>
            <Text style={styles.heroTitle} numberOfLines={2}>
              {featured.title}
            </Text>
            <View style={styles.heroMetaRow}>
              <LanguageBadge game={featured} />
              <Text style={styles.heroMeta}>{lastPlayedText(featured)}</Text>
            </View>
            <View style={styles.continueButton}>
              <Text style={styles.continueLabel}>
                ▶ {history[featured.path]?.last ? t('library.continue') : t('library.play').toUpperCase()}
              </Text>
            </View>
          </View>
        </Pressable>
      )}

      {others.length > 0 && <Text style={styles.section}>{t('library.otherGames')}</Text>}
      {others.map((game) => (
        <Cartridge
          key={game.path}
          title={game.title}
          subtitle={lastPlayedText(game)}
          cover={game.cover}
          badge={guessLanguage(game.path, game.title)}
          playLabel={t('library.play')}
          disabled={extracting !== null}
          onPress={() => play(game)}
        />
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

function LanguageBadge({ game }: { game: InstalledGame }) {
  const label = guessLanguage(game.path, game.title);
  return label ? <Badge label={label} /> : null;
}

function startSession(path: string) {
  return { path, start: Date.now(), left: false };
}

/** Opacity of each band of the shade over the featured cover, top to bottom. */
const SHADE = [0.15, 0.3, 0.45, 0.6, 0.72, 0.82, 0.9, 0.94];

function percent(p: { done: number; total: number }): number {
  return p.total > 0 ? Math.min(100, Math.floor((p.done / p.total) * 100)) : 0;
}

const styles = StyleSheet.create({
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: Spacing.sm + 2,
    marginBottom: Spacing.lg,
  },
  headerLogo: { width: 40, height: 40, borderRadius: 10 },
  headerTitle: { color: Colors.text, fontFamily: Fonts.title, fontSize: 18, flexShrink: 1 },
  counter: {
    marginLeft: 'auto',
    color: Colors.textSecondary,
    fontFamily: Fonts.label,
    fontSize: 12,
    backgroundColor: Colors.surface,
    borderColor: Colors.border,
    borderWidth: 1,
    borderRadius: 20,
    paddingHorizontal: 10,
    paddingVertical: 4,
    overflow: 'hidden',
  },
  hero: {
    borderRadius: Radius.lg,
    overflow: 'hidden',
    borderWidth: 1,
    borderColor: Colors.border,
    backgroundColor: Colors.silhouette,
  },
  heroPressed: { opacity: 0.85 },
  heroCover: { width: '100%', aspectRatio: 4 / 3 },
  // Bands of growing opacity: a gradient that works on every Android version.
  heroShade: { ...StyleSheet.absoluteFill, justifyContent: 'flex-end' },
  heroShadeStep: { height: '9%', backgroundColor: Colors.background },
  heroText: { position: 'absolute', left: Spacing.md, right: Spacing.md, bottom: Spacing.md },
  heroKicker: { color: Colors.accent, fontFamily: Fonts.label, fontSize: 12, letterSpacing: 1 },
  heroTitle: { color: Colors.text, fontSize: 26, fontWeight: '800', marginTop: 4 },
  heroMetaRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: Spacing.sm,
    marginTop: 4,
    marginBottom: Spacing.md,
  },
  heroMeta: { color: Colors.textSecondary, fontSize: 13, flexShrink: 1 },
  continueButton: {
    backgroundColor: Colors.accent,
    borderRadius: Radius.md,
    paddingVertical: 14,
    alignItems: 'center',
    borderBottomWidth: 4,
    borderBottomColor: '#3FB98A',
  },
  continueLabel: { color: Colors.silhouette, fontFamily: Fonts.title, fontSize: 13 },
  section: {
    color: Colors.textSecondary,
    fontFamily: Fonts.labelBold,
    fontSize: 13,
    letterSpacing: 1,
    marginTop: Spacing.sm,
  },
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
