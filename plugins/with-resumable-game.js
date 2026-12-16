// Keeps a running game when the player leaves Retrodex and comes back.
//
// Expo's template declares the app's MainActivity with launchMode
// "singleTask". The game (com.mkxpz.MainActivity) runs on top of it in the
// same task, so tapping the Retrodex icon to come back (after a call, a
// WhatsApp message...) re-launches the singleTask root, Android clears every
// activity above it, the game's onDestroy ends the engine process and the
// unsaved progress is lost.
//
// With "singleTop" Android just brings the existing task back to the front,
// game included, as for any normal app. Retrodex has no deep links that need
// singleTask.
const { withAndroidManifest, AndroidConfig } = require('expo/config-plugins');

module.exports = function withResumableGame(config) {
  return withAndroidManifest(config, (cfg) => {
    const main = AndroidConfig.Manifest.getMainActivityOrThrow(cfg.modResults);
    main.$['android:launchMode'] = 'singleTop';
    return cfg;
  });
};
