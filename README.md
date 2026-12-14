<p align="center">
  <img src="assets/images/logo-rounded.png" width="128" alt="Retrodex logo" />
</p>

<h1 align="center">Retrodex</h1>

<p align="center">
  Open-source mobile player for RPG Maker XP / Essentials fan games (mkxp-z).<br/>
  Import a game and its translation patch in one tap and play it in your language.<br/>
  <b>Android first, iOS planned.</b>
</p>

---

> **Status: early development (v0.1).** The app shell is ready; the game engine and the
> import flow are being built. It cannot run games yet.

## What it will do

1. You download a fan game and, optionally, a fan-made translation patch from their creators' official pages.
2. In Retrodex you pick the two archives (`.zip`, `.rar` or `.7z`).
3. Retrodex extracts them, applies the patch, fixes the known Windows-only bits and adds the game to your library.
4. You tap the game and play, with touch controls or a gamepad.

Retrodex is a generic player, like a video player for movies:
**it does not include, host or link to any game or patch.** You only use files you already have.

## Screenshots

<img src="docs/screenshot-v0.1.png" alt="Library, Add game and Settings screens" width="720" />

## Roadmap

| Phase | Goal | State |
| --- | --- | --- |
| 1 · Foundations | Expo app shell, icon, translations, EAS development build | 🚧 in progress |
| 2 · Engine | [mkxp-z](https://github.com/mkxp-z/mkxp-z) running on Android as a native module | ⏳ |
| 3 · Real-game test | A large Essentials fan game with a translation patch, playable end to end | ⏳ |
| 4 · Automatic import | Pick archives, extract, patch, auto-fix, library card with language badge | ⏳ |
| 5 · Controls | On-screen touch controls, Bluetooth/USB gamepads, key mapping | ⏳ |
| 6 · First public release | Signed APK on GitHub Releases | ⏳ |
| 7 · Website | Landing page and step-by-step guide | ⏳ |
| 8 · Accounts & cloud saves | Optional, via Supabase | ⏳ |

## Tech stack

- [Expo](https://expo.dev) (SDK 58) + React Native + TypeScript, [Expo Router](https://docs.expo.dev/router/introduction/) for navigation
- [i18next](https://www.i18next.com/) for translations (Italian and English today)
- [mkxp-z](https://github.com/mkxp-z/mkxp-z) as the RPG Maker XP engine (coming in phase 2), starting from the Android work in [warmwinter/mkxp-z](https://codeberg.org/warmwinter/mkxp-z)
- [EAS Build](https://docs.expo.dev/build/introduction/) for Android builds

## Development

Requirements: Node.js 20 or newer, an [Expo account](https://expo.dev/signup), an Android phone.
Retrodex uses native code, so it runs in a **development build**, not in Expo Go.

```bash
git clone https://github.com/nelloascioneweb/retrodex.git
cd retrodex
npm install

# Build the development app in the cloud (first time, or after native changes)
npx eas-cli@latest login
npx eas-cli@latest build --profile development --platform android

# Install the APK from the link EAS prints, then start the JS server
npx expo start --dev-client
```

Useful commands:

```bash
npm run typecheck   # TypeScript
npm run lint        # ESLint
npm run web         # quick UI preview in the browser (no engine)
```

Project layout:

```
src/app/          screens (Expo Router: one file = one screen)
src/components/   shared UI
src/constants/    colours and spacing
src/i18n/         translations: locales/it.json, locales/en.json
assets/images/    app icon, adaptive icon layers, splash
```

## Translating the app

All UI text lives in `src/i18n/locales/`. To add a language, copy `en.json` to `<code>.json`
(for example `es.json`), translate the values, then register it in `src/i18n/index.ts`.
The app follows the phone language and falls back to English.

## Legal

Retrodex is an independent hobby project. It is not affiliated with, endorsed by or connected to
Nintendo, Game Freak, The Pokémon Company, Enterbrain/Gotcha Gotcha Games or the authors of any fan game.
All trademarks belong to their owners. Retrodex does not distribute copyrighted games or assets.

## License

[GNU General Public License v3.0](LICENSE). The mkxp-z engine is also GPL-licensed.
