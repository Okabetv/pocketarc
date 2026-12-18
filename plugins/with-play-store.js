// Google Play build (RETRODEX_STORE=play, see app.config.js).
//
// Play forbids apps that download and install updates by themselves, and
// only allows REQUEST_INSTALL_PACKAGES to apps whose main purpose is
// installing apps. The Play build therefore drops that permission and the
// FileProvider that hands a downloaded APK to Android's installer (both
// declared by modules/retrodex-engine). Without the permission the app never
// looks for APKs on GitHub (apkUpdatesAllowed()): the Play Store updates it.
// EAS Updates (JS only) keep working as in the GitHub build.
const { withAndroidManifest, AndroidConfig } = require('expo/config-plugins');

const PERMISSION = 'android.permission.REQUEST_INSTALL_PACKAGES';
const PROVIDER = 'io.github.nelloascioneweb.retrodex.engine.UpdateFileProvider';

module.exports = function withPlayStore(config) {
  return withAndroidManifest(config, (cfg) => {
    const manifest = cfg.modResults.manifest;
    manifest.$['xmlns:tools'] = 'http://schemas.android.com/tools';

    manifest['uses-permission'] = (manifest['uses-permission'] ?? []).filter(
      (p) => p.$['android:name'] !== PERMISSION,
    );
    manifest['uses-permission'].push({ $: { 'android:name': PERMISSION, 'tools:node': 'remove' } });

    const app = AndroidConfig.Manifest.getMainApplicationOrThrow(cfg.modResults);
    app.provider = (app.provider ?? []).filter((p) => p.$['android:name'] !== PROVIDER);
    app.provider.push({
      $: {
        'android:name': PROVIDER,
        'android:authorities': '${applicationId}.retrodex.updates',
        'tools:node': 'remove',
      },
    });
    return cfg;
  });
};
