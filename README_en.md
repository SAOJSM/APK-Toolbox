<div align="center">

# APK Toolbox

**English** · [繁體中文](README.md)

Track, clone, install and merge Android apps — right on the phone, no root.

Maintained by **[SAOJSM](https://github.com/SAOJSM)** · Package ID: `io.github.saojsm.apkcloner`

[![GitHub Repo](https://img.shields.io/badge/GitHub-SAOJSM%2FAPK--Toolbox-blue?style=for-the-badge)](https://github.com/SAOJSM/APK-Toolbox)
[![Releases](https://img.shields.io/github/v/release/SAOJSM/APK-Toolbox?style=for-the-badge&label=Latest%20Release)](https://github.com/SAOJSM/APK-Toolbox/releases/latest)
[![Issues](https://img.shields.io/github/issues/SAOJSM/APK-Toolbox?style=for-the-badge)](https://github.com/SAOJSM/APK-Toolbox/issues)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-green.svg?style=for-the-badge)](LICENSE)

</div>

## About

**APK Toolbox (SAOJSM Edition)** is an independent Android app (`io.github.saojsm.apkcloner`) for tracking, cloning, installing, and merging APKs directly on-device without root. It can be installed side-by-side with other editions or original apps without conflict.

### Key Features

- **Sources** — Track apps from GitHub, GitLab, Codeberg, F-Droid, APKPure, Aptoide, Uptodown, RuStore, Telegram channels, and direct APK links, and install updates straight from the source.
- **Cloning** — Create independent side-by-side copies of apps with custom package names, app labels, colored icon badges, permission stripping, and optional DEX patches.
- **Enhanced Clone Compatibility**:
  - **Notification & Mimicry Protection**: Renames push receiver `<category>` / `<meta-data>` entries and protects `Intent.setPackage`, `Intent.setComponent`, `Resources.getIdentifier`, `Icon.createWithResource`, and `Context.getOpPackageName()` (`AppOps` / `AttributionSource` / media playback) under `Mimicry` so notifications, `PendingIntent`s, and video/audio playback stay stable inside the clone.
  - **AccountManager Isolation**: Automatically detects `<account-authenticator>` and `<sync-adapter>` XMLs (`res/xml/`), resolves `@string/...` resource references, and renames `accountType` / `contentAuthority` across `res/xml/`, `resources.arsc`, and `Account` / `ContentResolver`-scoped DEX `const-string`s (preventing domain-style `accountType` values from affecting networking or media playback) so clones (such as X / Twitter) stay logged in without needing extra DEX patches.
  - **No Deep-Link Hijacking**: Strips `BROWSABLE` `<intent-filter>`s from clones so clicking notifications in the original app opens the original app directly instead of popping up a chooser.
  - **Browser Visibility (`<queries>`)**: Declares `ACTION_VIEW` and `CustomTabsService` in `<queries>` so opening external links inside a clone works via the system browser without crashing.
- **SAI** — Install split APKs (`APKS`, `XAPK`, `APKM`, `ZIP`) and export installed apps as `.apks` archives.
- **AntiSplit** — Merge split APKs into a single regular APK.

### Tested Patch Combinations

- **X (Twitter)**: Works and stays logged in with all patches OFF.
- **Instagram (including Reels / video playback)**: Enable **`Package-name alias`** + **`Signature substitution`** (keep `Mimicry` OFF).
- **General Apps**: Start with all patches OFF; if an app crashes or fails service binding, enable `Signature substitution`, `Package-name alias`, or `Exit suppression` as needed.

## Requirements

- Android 8.0 (API 26) or newer. Silent updates via the system installer require Android 12+; earlier versions can use [Shizuku](https://shizuku.rikka.app/).
- No root required.
- Multi-language UI (English, 繁體/簡體中文, 日本語, 한국어, Русский, Deutsch, Français, Español, Português, and more).

## Building

```bash
./gradlew assembleRelease
```

Release builds use **R8** (`isMinifyEnabled = true`, `isShrinkResources = true`) to shrink and obfuscate the APK.

- Output path: `app/build/outputs/apk/release/`
- Signing: Configure `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) in the project root to sign release builds automatically, or sign the unsigned APK with `apksigner`.
- Telegram channels (optional): Copy `telegram.properties.example` to `telegram.properties` and fill in your `apiId` and `apiHash` from [my.telegram.org](https://my.telegram.org).

## Verification

- Package name: `io.github.saojsm.apkcloner`
- Author / Maintainer: **SAOJSM** (`https://github.com/SAOJSM/APK-Toolbox`)

## Credits & Acknowledgments

This project builds upon open-source work with respect for all original authors:

- [Obtainium](https://github.com/ImranR98/Obtainium) by ImranR98
- [AntiSplit-M](https://github.com/AbdurazaaqMohammed/AntiSplit-M) by AbdurazaaqMohammed
- [APKEditor](https://github.com/REAndroid/APKEditor) & [ARSCLib](https://github.com/REAndroid/ARSCLib) by REAndroid
- [SAI](https://github.com/Aefyr/SAI) by Aefyr
- [Shizuku](https://github.com/RikkaApps/Shizuku) by RikkaApps
- [TDLib](https://github.com/tdlib/td) / [tdlibx](https://github.com/tdlibx/td), [ZXing](https://github.com/zxing/zxing), [apksig](https://android.googlesource.com/platform/tools/apksig/), [dexlib2](https://github.com/JesusFreke/smali)
- Original APK-Toolbox codebase by [bl3xand](https://github.com/bl3xand/APK-Toolbox)

## License

Licensed under [GPL-3.0](LICENSE).
