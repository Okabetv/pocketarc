import '@/i18n';

import { PressStart2P_400Regular } from '@expo-google-fonts/press-start-2p';
import { Silkscreen_400Regular, Silkscreen_700Bold } from '@expo-google-fonts/silkscreen';
import { useFonts } from 'expo-font';
import { DarkTheme, ThemeProvider } from 'expo-router';
import { StatusBar } from 'expo-status-bar';

import AppTabs from '@/components/app-tabs';
import { Colors } from '@/constants/theme';
import { LanguageProvider } from '@/i18n/language-context';

const theme = {
  ...DarkTheme,
  colors: {
    ...DarkTheme.colors,
    primary: Colors.primary,
    background: Colors.background,
    card: Colors.surface,
    text: Colors.text,
    border: Colors.border,
  },
};

export default function RootLayout() {
  // If the fonts fail to load the app still works with the system font.
  useFonts({ PressStart2P_400Regular, Silkscreen_400Regular, Silkscreen_700Bold });

  return (
    <LanguageProvider>
      <ThemeProvider value={theme}>
        <StatusBar style="light" />
        <AppTabs />
      </ThemeProvider>
    </LanguageProvider>
  );
}
