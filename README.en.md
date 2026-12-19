# Letters Under the Lamp · 灯下回信

[简体中文](README.md) · [繁體中文](README.zh-TW.md) · English · [日本語](README.ja.md) · [Русский](README.ru.md)

On PICO Space Pro, a lamp lights a shelf of envelopes. Open one in a tall reading window or pull up a separate writing desk to leave a letter for your future self. The shelf starts with three Chinese excerpts by Fu Lei, Zhu Shenghao and Lin Juemin.

![The envelope shelf under the desk lamp](store/poster-2560x1440.jpg)

## Read your first letter

1. Choose Simplified Chinese (default) or English on the welcome card. **Start reading** opens the first available letter. You can replay the guide in Settings.
2. Back at the desk, swipe or use the arrows or dots to browse. Look at an envelope for about a second until the ring fills. Look away to cancel. You can also pinch, pull the trigger, select **Open** or press Enter with the button focused.
3. Adjust Noto Serif SC type size (18–34 sp) and line spacing (1.5–2.2×). The arrows below the page skip sealed letters. Reopen a letter to resume where you left off. Back or B/Y closes the top panel or child window first.
4. Tap the season label to cycle through automatic mode and the four seasons. Settings lets you adjust brightness and color temperature (2200–4000 K), reduce transparency and motion, and toggle sound and haptics.

## Write to your future self

Choose **Write** and enter the body. The title and recipient are optional. Save an ordinary letter immediately, or choose **To my future self** and pick tomorrow or later. Shortcuts add a week, a month or three months to today. Select **Seal the envelope** and confirm.

The desk shows a countdown. When you open a due letter, a banner shows when you wrote it, the date you chose and the number of days in between.

> **Sealing controls when the app normally offers a letter to read.** Anyone using the app can select **Details → Preview the unlocked view (temporary)** to read early. This leaves the saved date intact. Restarting the app process restores the lock if the letter is still pending.

## Privacy and export

The app works offline without an account or the `INTERNET` permission. Letters, drafts, reading position and settings stay in private app storage. To keep a copy, export UTF-8 text or PNG from the reader and choose a destination in the system picker. No storage permission is required. You can delete a pending letter individually. Deleting all your letters in Settings requires confirmation and keeps the three excerpts. [Privacy policy](PRIVACY.md)

## Build and verify

The Kotlin app uses PICO Spatial SDK 6.3.4 Spatial Compose and targets `arm64-v8a` only (minimum API 32). Set `JAVA_HOME` to JDK 17 as in CI, or 21 locally. Set `ANDROID_HOME` to an SDK with Android API 35 and Build Tools 35.0.0. Run the build and JVM tests from the repository root. The second command requires adb and a connected headset authorized for debugging.

```sh
./gradlew assembleDebug testDebugUnitTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The first build downloads dependencies. Use `--offline` once they are cached. On the headset, seal a test letter for tomorrow, preview it and restart the process. Check that the countdown returns.

See the [contributing guide](CONTRIBUTING.md) for source and data paths, Python tests, artwork generation and unsigned APK checks. See also the [product spec](docs/SPEC.md), [headset soak test](docs/SOAK_CHECKLIST.md) and [Vibe Lab rules](docs/VIBELAB_RULES.md).

## Gallery

The poster and detail images use Compose screens rendered on the JVM with Roborazzi and Robolectric. They omit the spatial host and backdrop blur. See the [store artwork and headset capture guide](store/README.md).

![Desk and lamp controls](store/detail-1.jpg)

![Reader and export toolbar](store/detail-2.jpg)

![Writing desk and date picker](store/detail-3.jpg)

![Banner on a letter from the past](store/detail-4.jpg)

## License and credits

Code © 2026 Boulea7 under the [MIT License](LICENSE). See [asset credits](ASSET_CREDITS.md) for fonts, chime and icons, and [letter sources](docs/LETTER_SOURCES.md) for editions and the basis for public domain status in China.
