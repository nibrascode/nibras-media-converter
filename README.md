# Nibras Media Converter

Website: https://nibrascode.com/apps/nibras-media-converter

An offline Android app for compressing, converting and resizing photos and videos, and for turning images into PDFs. It has no ads, no accounts and no network access. All processing happens on the device.

- **Application ID:** `com.nibrascode.mediaconverter` (debug builds use `.debug`)
- **Stack:** Kotlin, Jetpack Compose, Material 3, MVVM with coroutines/StateFlow, AndroidX Media3 Transformer, DataStore
- **SDK:** minSdk 26, targetSdk 37 (compileSdk 37.1)
- **Languages (16):** en, ar, az, tr, ru, fr, de, es, pt, in (Indonesian), ur, fa, hi, zh, ja, ko. Arabic, Urdu and Persian render RTL. You can change the language per app from Settings or from the Android system app-language screen (AppCompat `setApplicationLocales` + `locales_config`).

## Tools

| Tool | What it does |
|---|---|
| Video Compressor | Re-encodes to MP4 (H.264, or H.265 when you enable it and the device supports it) + AAC. Presets: Maximum / High / Balanced / Small / Custom (bitrate). Output resolution: Original, 2160p (only when the encoder supports it), 1080p, 720p, 480p, never upscaled. Shows a size estimate, progress, cancel, before/after preview and size comparison. |
| Image Compressor | One image or up to 50. Presets (quality + max long side) or custom quality/size. Output: same format, JPG, PNG or WebP. Corrects EXIF orientation and warns before transparency would be lost in JPG. |
| Media Converter | Images: JPG ↔ PNG ↔ WebP (HEIC/GIF/BMP are accepted as sources when the device can decode them). Videos: any format the device can decode (MP4, MOV, 3GP, MKV, WebM…) → MP4. |
| Video Resizer | 16:9, 9:16, 1:1, 4:5, 4:3, or a custom width × height (128–3840 px, even numbers). Crop-to-fill or fit with black bars. |
| Image to PDF | Up to 100 images. Reorder, rotate or remove pages. Page size A4 / Letter / image size, portrait or landscape, fit or fill, margins 0–72 pt. Shows a preview of the first page (PdfRenderer). |
| Recent Files | Lists results this app created. Open, share, view details, delete the output file (originals are never touched), and handles files removed outside the app. |

You can also share photos or a video to the app from the gallery or any other app. Videos open in the Video Compressor and images in the Image Compressor.

The home screen shows the tool grid, frequently used tools, free storage and recent results. Settings covers language, theme (system/light/dark), default image and video quality, output folder (the default MediaStore folders or any folder picked through SAF), prefer HEVC, keep screen on, clear temporary files, about and privacy.

## Where files are saved

- **Default:** `Pictures/Nibras Media Converter`, `Movies/Nibras Media Converter` and `Documents/Nibras Media Converter`, written through MediaStore. API 26–28 needs `WRITE_EXTERNAL_STORAGE` (manifest `maxSdkVersion=28`), requested only at save time.
- **Custom folder:** a tree picked with the system folder picker (persisted SAF permission).
- Working files live in the app's private cache and are deleted after each job and at app start.

The app requests no other permissions. Files are picked with the Android Photo Picker or the SAF document picker.

## Supported formats

| Input | Output |
|---|---|
| Images: JPEG, PNG, WebP; HEIC/HEIF, AVIF, GIF (first frame), BMP if the device decoder supports them | JPEG, PNG, WebP (lossy; lossless WebP on API 30+) |
| Video: whatever the device's MediaCodec decoders and Media3 extractors handle (typically MP4/M4V, MOV, 3GP, MKV, WebM with H.264, H.265, VP8, VP9, AV1 where supported) | MP4: H.264 (or H.265) video + AAC audio |
| Images for PDF: same as image input | PDF 1.4 (JPEG pages, 200 dpi, quality 85) |

## Known limitations

- Video processing runs while the app is open. There is no foreground service yet, so leaving the app for a long time during a long export may let Android stop it. The "keep screen on" option helps.
- Output video is always MP4. There is no WebM/MKV/GIF output, and there is no audio-only extraction.
- 4K output is offered only when the device has a 2160p-capable encoder and the source is larger than 2160p. Hardware encoders differ, so a few devices may reject some sizes; the app then shows a clear error.
- Size estimates are approximate; the real size is shown after processing.
- Images are decoded up to 8192 px on the long side to stay within memory limits.
- No HEIC/AVIF output (Android has no stable public encoder for them on all supported versions).
- Batch limits: 50 images per compression/conversion batch and 100 pages per PDF.

## Building

Builds are meant to run on **GitHub Actions** (`.github/workflows/android.yml`):

1. **`build` job:** checks translations, runs unit tests and lint, builds the debug APK, then builds and verifies a signed release AAB. Artifacts: `nibras-media-converter-debug-apk` and `nibras-media-converter-release-aab`.
2. **`emulator` job:** runs the instrumented smoke tests (image, PDF, video, launch/RTL/translations) on an API 34 x86_64 emulator via `reactivecircus/android-emulator-runner`.
3. **`screenshots` job** (push and manual runs only): on a Pixel 7 emulator (1080×2400), it captures the real UI in all 16 languages. Sample media is opened through the share target, and the results screen comes from a real compression. The output is the `store-screenshots` artifact. See `ScreenshotTest` and `tools/ci/screenshots.sh`.

Release signing runs only for `push` and `workflow_dispatch` events on this repository and never for pull requests, so forks never get the secrets. The workflow token is read-only.

Release signing uses four repository secrets:

| Secret | Contents |
|---|---|
| `NMC_KEYSTORE_BASE64` | base64 of the upload keystore (PKCS12) |
| `NMC_KEYSTORE_PASSWORD` | keystore password |
| `NMC_KEY_ALIAS` | key alias |
| `NMC_KEY_PASSWORD` | key password |

The Gradle build reads `NMC_KEYSTORE_PATH`, `NMC_KEYSTORE_PASSWORD`, `NMC_KEY_ALIAS`, `NMC_KEY_PASSWORD` and optionally `NMC_VERSION_CODE` from the environment. Without them the release build is left unsigned. Never commit a keystore; `.gitignore` excludes `*.jks`, `*.keystore` and `*.p12`.

To build locally you need JDK 17+ and an Android SDK with `platforms;android-37.1`:

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug   # checks
./gradlew :app:assembleDebug                      # debug APK
./gradlew :app:connectedDebugAndroidTest          # needs a device/emulator
```

## Translations

UI strings are generated; don't edit `values*/strings.xml` by hand. Edit `tools/i18n/<lang>.txt` (`key = value`; plurals as `key.one`, `key.other`, …) and run:

```bash
python3 tools/i18n/gen.py
```

The generator fails if any language is missing a key or its placeholders don't match English. CI checks that the generated files are up to date. Format names, aspect ratios and units that are not translated live in `values/strings_untranslatable.xml`.

## Project layout

```
app/src/main/java/com/nibrascode/mediaconverter/
  core/          formatters, file naming, DI container
  data/          SettingsRepository (DataStore), RecentFilesRepository (JSON)
  domain/        models, presets, errors
  image/         ImageProcessor (decode, EXIF, resize, encode)
  media/         MediaInspector, EncoderSupport
  pdf/           PdfLayout, PdfWriter (streaming PDF 1.4), PdfGenerator, preview
  video/         VideoPlanner (sizes/bitrates), VideoProcessor (Media3 Transformer)
  storage/       MediaStore/SAF output, temp files, storage info
  localization/  LanguageManager
  navigation/    Compose navigation graph
  settings/      Settings + Privacy screens
  ui/            tool screens, shared components, theme
```

## Privacy

The app has no `INTERNET` permission, no analytics, no ads and no accounts. The merged manifest also contains `ACCESS_NETWORK_STATE` and `WAKE_LOCK`, which the Media3 player library adds for itself. Both are normal install-time permissions; they cannot send data anywhere and nothing prompts the user for them. See the in-app Privacy screen.
