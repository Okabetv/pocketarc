import Constants from 'expo-constants';
import * as Linking from 'expo-linking';
import * as Updates from 'expo-updates';
import { useTranslation } from 'react-i18next';
import { useEffect, useState } from 'react';
import { Pressable, StyleSheet, Switch, Text, View } from 'react-native';

import { canReportErrors, getGamesDirectory, isEngineAvailable } from '../../modules/retrodex-engine';

import { Card } from '@/components/card';
import { Screen } from '@/components/screen';
import { Colors, Fonts, Spacing } from '@/constants/theme';
import { LANGUAGES, type LanguagePreference } from '@/i18n';
import { useLanguage } from '@/i18n/language-context';
import { isReportingEnabled, setReportingEnabled } from '@/lib/error-report';

const SOURCE_URL = 'https://github.com/nelloascioneweb/retrodex';

export default function SettingsScreen() {
  const { t } = useTranslation();
  const { preference, setPreference } = useLanguage();
  const [reports, setReports] = useState<boolean | null>(null);

  useEffect(() => {
    isReportingEnabled().then(setReports);
  }, []);

  const toggleReports = (value: boolean) => {
    setReports(value);
    void setReportingEnabled(value);
  };

  const options: { value: LanguagePreference; name: string }[] = [
    { value: 'system', name: t('settings.languageSystem') },
    ...LANGUAGES.map((l) => ({ value: l.code, name: l.name })),
  ];

  return (
    <Screen title={t('settings.title')}>
      <Text style={styles.section}>{t('settings.language')}</Text>
      <Card style={styles.list}>
        {options.map((option, i) => {
          const selected = option.value === preference;
          return (
            <Pressable
              key={option.value}
              accessibilityRole="radio"
              accessibilityState={{ checked: selected }}
              onPress={() => setPreference(option.value)}
              style={[styles.row, i > 0 && styles.rowDivider]}>
              <Text style={styles.rowLabel}>{option.name}</Text>
              <View style={[styles.radio, selected && styles.radioSelected]}>
                {selected && <View style={styles.radioDot} />}
              </View>
            </Pressable>
          );
        })}
      </Card>

      {isEngineAvailable() && (
        <>
          <Text style={styles.section}>{t('settings.gamesFolder')}</Text>
          <Card>
            <Text style={styles.folderBody}>{t('settings.gamesFolderBody')}</Text>
            <Text style={styles.folderPath} selectable>
              {getGamesDirectory()}
            </Text>
          </Card>
        </>
      )}

      {canReportErrors() && reports !== null && (
        <>
          <Text style={styles.section}>{t('settings.reports')}</Text>
          <Card>
            <View style={styles.switchRow}>
              <Text style={styles.rowLabel}>{t('settings.reportsSend')}</Text>
              <Switch
                value={reports}
                onValueChange={toggleReports}
                trackColor={{ true: Colors.accent, false: Colors.border }}
                thumbColor={Colors.text}
              />
            </View>
            <Text style={styles.folderBody}>{t('settings.reportsBody')}</Text>
          </Card>
        </>
      )}

      <Text style={styles.section}>{t('settings.about')}</Text>
      <Card style={styles.list}>
        <InfoRow label={t('settings.version')} value={Constants.expoConfig?.version ?? '-'} />
        <InfoRow label={t('settings.update')} value={updateLabel(t('settings.updateEmbedded'))} divider />
        <InfoRow label={t('settings.license')} value="GPL v3" divider />
        <Pressable onPress={() => Linking.openURL(SOURCE_URL)} accessibilityRole="link">
          <InfoRow label={t('settings.sourceCode')} value="GitHub ↗" divider link />
        </Pressable>
      </Card>
      <Text style={styles.disclaimer}>{t('settings.disclaimer')}</Text>
    </Screen>
  );
}

/** Which JS bundle is running: the one inside the APK or an EAS Update. */
function updateLabel(embedded: string): string {
  if (Updates.isEmbeddedLaunch || !Updates.updateId) return embedded;
  const date = Updates.createdAt;
  const when = date
    ? `${date.getDate()}/${date.getMonth() + 1} ${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`
    : '';
  return `${when} · ${Updates.updateId.slice(0, 8)}`.trim();
}

function InfoRow(props: { label: string; value: string; divider?: boolean; link?: boolean }) {
  return (
    <View style={[styles.row, props.divider && styles.rowDivider]}>
      <Text style={styles.rowLabel}>{props.label}</Text>
      <Text style={[styles.rowValue, props.link && styles.link]}>{props.value}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  section: {
    color: Colors.textSecondary,
    fontFamily: Fonts.labelBold,
    fontSize: 13,
    textTransform: 'uppercase',
    letterSpacing: 1,
    marginTop: Spacing.sm,
  },
  list: { paddingVertical: 0, gap: 0 },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingVertical: Spacing.md,
    minHeight: 52,
  },
  rowDivider: { borderTopWidth: 1, borderTopColor: Colors.border },
  rowLabel: { color: Colors.text, fontSize: 16 },
  rowValue: { color: Colors.textSecondary, fontSize: 16 },
  link: { color: Colors.accent },
  radio: {
    width: 22,
    height: 22,
    borderRadius: 4,
    borderWidth: 2,
    borderColor: Colors.textMuted,
    alignItems: 'center',
    justifyContent: 'center',
  },
  radioSelected: { borderColor: Colors.accent },
  radioDot: { width: 10, height: 10, backgroundColor: Colors.accent },
  switchRow: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  folderBody: { color: Colors.textSecondary, fontSize: 14, lineHeight: 20 },
  folderPath: { color: Colors.text, fontSize: 13, fontFamily: 'monospace' },
  disclaimer: { color: Colors.textMuted, fontSize: 13, lineHeight: 19, marginTop: Spacing.sm },
});
