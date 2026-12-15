import { router } from 'expo-router';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Alert, StyleSheet, Text, View } from 'react-native';

import { importZip, isEngineAvailable, pickZip } from '../../modules/retrodex-engine';

import { Button } from '@/components/button';
import { Card } from '@/components/card';
import { ProgressBar } from '@/components/progress-bar';
import { Screen } from '@/components/screen';
import { Colors, Fonts, Radius, Spacing } from '@/constants/theme';

/**
 * Import flow (roadmap phase 4). First step: the game .zip is extracted right
 * away; the patch slot and the compatibility fixes come next.
 */
export default function AddGameScreen() {
  const { t } = useTranslation();
  const [progress, setProgress] = useState<{ name: string; percent: number } | null>(null);
  const engine = isEngineAvailable();

  const chooseGame = async () => {
    try {
      const zip = await pickZip();
      if (!zip) return;
      setProgress({ name: zip.name, percent: 0 });
      await importZip(zip, (done, total) =>
        setProgress({
          name: zip.name,
          percent: total > 0 ? Math.min(100, Math.floor((done / total) * 100)) : 0,
        })
      );
      router.navigate('/');
    } catch (e) {
      Alert.alert(t('library.extractError', { message: (e as Error).message }));
    } finally {
      setProgress(null);
    }
  };

  return (
    <Screen title={t('add.title')}>
      <Text style={styles.intro}>{t('add.intro')}</Text>

      <FileSlot
        step={1}
        label={t('add.gameLabel')}
        hint={t('add.gameZipHint')}
        onChoose={engine && !progress ? chooseGame : undefined}
      />
      {progress && (
        <View style={styles.progress}>
          <Text style={styles.progressText} numberOfLines={1}>
            {progress.name} · {t('library.extracting', { percent: progress.percent })}
          </Text>
          <ProgressBar percent={progress.percent} />
        </View>
      )}
      <FileSlot step={2} label={t('add.patchLabel')} hint={t('add.patchHint')} />

      <Text style={styles.comingSoon}>{t('add.patchSoon')}</Text>
      <Text style={styles.notice}>{t('add.notice')}</Text>
    </Screen>
  );
}

function FileSlot({
  step,
  label,
  hint,
  onChoose,
}: {
  step: number;
  label: string;
  hint: string;
  onChoose?: () => void;
}) {
  const { t } = useTranslation();
  return (
    <Card>
      <View style={styles.slotHeader}>
        <View style={styles.badge}>
          <Text style={styles.badgeText}>{step}</Text>
        </View>
        <View style={{ flex: 1 }}>
          <Text style={styles.slotLabel}>{label}</Text>
          <Text style={styles.slotHint}>{hint}</Text>
        </View>
      </View>
      <Button
        label={t('add.choose')}
        variant={step === 1 ? 'primary' : 'secondary'}
        disabled={!onChoose}
        onPress={onChoose}
      />
    </Card>
  );
}

const styles = StyleSheet.create({
  intro: { color: Colors.textSecondary, fontSize: 16, lineHeight: 23 },
  slotHeader: { flexDirection: 'row', alignItems: 'center', gap: Spacing.md, marginBottom: Spacing.xs },
  badge: {
    width: 36,
    height: 36,
    borderRadius: Radius.sm,
    backgroundColor: Colors.silhouette,
    borderWidth: 2,
    borderColor: Colors.accent,
    alignItems: 'center',
    justifyContent: 'center',
  },
  badgeText: { color: Colors.accent, fontFamily: Fonts.title, fontSize: 14, marginLeft: 2 },
  slotLabel: { color: Colors.text, fontSize: 17, fontWeight: '700' },
  slotHint: { color: Colors.textMuted, fontSize: 14, marginTop: 2 },
  progress: { gap: Spacing.sm },
  progressText: { color: Colors.textSecondary, fontSize: 14 },
  comingSoon: { color: Colors.accent, fontSize: 14, lineHeight: 20, textAlign: 'center' },
  notice: { color: Colors.textMuted, fontSize: 13, lineHeight: 19, textAlign: 'center' },
});
