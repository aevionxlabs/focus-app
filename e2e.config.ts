import type { E2EConfig } from 'e2e';
import { mobile } from '@e2e-dev/mobile';

const android = mobile({
  platform: 'android',
});

export default {
  targets: [
    {
      name: 'android-focus-app',
      engine: android,
      app: {
        bundleId: 'com.focus.app',
        appPath: './FOCUS-release.apk',
      },
    },
  ],
  workers: 1,
} satisfies E2EConfig;
