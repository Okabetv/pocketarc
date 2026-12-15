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
  // Wait for the pixel fonts before the first render: Android measures text
  // once, so text drawn with the fallback font stays cut ("SCE" instead of
  // "SCEGLI FILE"). If loading fails the app goes on with the system font.
  const [loaded, error] = useFonts({
    PressStart2P_400Regular,
    Silkscreen_400Regular,
    Silkscreen_700Bold,
  });
  if (!loaded && !error) return null;

  return (
    <LanguageProvider>
      <ThemeProvider value={theme}>
        <StatusBar style="light" />
        <AppTabs />
      </ThemeProvider>
    </LanguageProvider>
  );
}
