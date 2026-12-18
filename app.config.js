// Everything is in app.json. This file only adds the Google Play changes when
// the app is built with RETRODEX_STORE=play (see plugins/with-play-store.js):
//   PowerShell:  $env:RETRODEX_STORE="play"; npx expo prebuild --platform android --clean
module.exports = ({ config }) => {
  if (process.env.RETRODEX_STORE !== 'play') return config;
  return {
    ...config,
    android: {
      ...config.android,
      // Only used by the development menu; not needed by the app.
      blockedPermissions: [...(config.android?.blockedPermissions ?? []), 'android.permission.SYSTEM_ALERT_WINDOW'],
    },
    plugins: [...(config.plugins ?? []), './plugins/with-play-store'],
  };
};
