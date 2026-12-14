import { useTranslation } from 'react-i18next';
import { StyleSheet, Text, View } from 'react-native';

import { Button } from '@/components/button';
import { Card } from '@/components/card';
import { Screen } from '@/components/screen';
import { Colors, Spacing } from '@/constants/theme';

/**
 * Placeholder for the import flow (roadmap phase 4). The file pickers are
 * disabled until the archive extraction is in place.
 */
export default function AddGameScreen() {
  const { t } = useTranslation();

  return (
    <Screen title={t('add.title')}>
      <Text style={styles.intro}>{t('add.intro')}</Text>

      <FileSlot step={1} label={t('add.gameLabel')} hint={t('add.gameHint')} />
      <FileSlot step={2} label={t('add.patchLabel')} hint={t('add.patchHint')} />

      <Button label={t('add.import')} disabled />
      <Text style={styles.comingSoon}>{t('add.comingSoon')}</Text>
      <Text style={styles.notice}>{t('add.notice')}</Text>
    </Screen>
  );
}

function FileSlot({ step, label, hint }: { step: number; label: string; hint: string }) {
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
      <Button label={t('add.choose')} variant="secondary" disabled />
    </Card>
  );
}

const styles = StyleSheet.create({
  intro: { color: Colors.textSecondary, fontSize: 16, lineHeight: 23 },
  slotHeader: { flexDirection: 'row', alignItems: 'center', gap: Spacing.md, marginBottom: Spacing.xs },
  badge: {
    width: 32,
    height: 32,
    borderRadius: 16,
    backgroundColor: Colors.surfaceRaised,
    alignItems: 'center',
    justifyContent: 'center',
  },
  badgeText: { color: Colors.accent, fontWeight: '800', fontSize: 16 },
  slotLabel: { color: Colors.text, fontSize: 17, fontWeight: '700' },
  slotHint: { color: Colors.textMuted, fontSize: 14, marginTop: 2 },
  comingSoon: { color: Colors.accent, fontSize: 14, textAlign: 'center' },
  notice: { color: Colors.textMuted, fontSize: 13, lineHeight: 19, textAlign: 'center' },
});
