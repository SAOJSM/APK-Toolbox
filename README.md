<div align="center">

# APK Toolbox

[English](README_en.md) · **繁體中文**

在手機上直接追蹤、克隆、安裝與合併 Android 應用程式——無需 Root 權限。

作者 / 維護者：**[SAOJSM](https://github.com/SAOJSM)** · 套件名稱 (`applicationId`)：`io.github.saojsm.apkcloner`

[![GitHub Repo](https://img.shields.io/badge/GitHub-SAOJSM%2FAPK--Toolbox-blue?style=for-the-badge)](https://github.com/SAOJSM/APK-Toolbox)
[![Releases](https://img.shields.io/github/v/release/SAOJSM/APK-Toolbox?style=for-the-badge&label=Latest%20Release)](https://github.com/SAOJSM/APK-Toolbox/releases/latest)
[![Issues](https://img.shields.io/github/issues/SAOJSM/APK-Toolbox?style=for-the-badge)](https://github.com/SAOJSM/APK-Toolbox/issues)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-green.svg?style=for-the-badge)](LICENSE)

</div>

## 簡介

**APK Toolbox (SAOJSM 版)** 是一款獨立的 Android 應用程式（`io.github.saojsm.apkcloner`），專為免 Root 在本機追蹤來源、製作 App 分身、安裝多分割 APK 與合併單一 APK 而設計。擁有獨立的套件名稱與圖示設計，可與其他版本或原版 App 並存安裝。

### 主要功能

- **來源追蹤 (Sources)** — 支援追蹤 GitHub、GitLab、Codeberg、F-Droid、APKPure、Aptoide、Uptodown、RuStore、Telegram 頻道與直鏈 APK，並可自動檢查與安裝更新。
- **應用分身 (Cloning)** — 為任何 App 建立獨立分身，支援自訂包名、名稱、圖示標記點、權限移除與 DEX 補丁，並可保留資料無縫更新分身。
- **強化分身相容性修復**：
  - **通知與 `Mimicry` 保護**：自動改寫推播 Receiver 的 `<category>` 與 `<meta-data>`；在開啟 `Mimicry` 時保護 `Intent.setPackage`、`Intent.setComponent`、`Resources.getIdentifier`、`Icon.createWithResource`，並保留真實 `Context.getOpPackageName()`（避免影音播放／`AppOps`／`AttributionSource` UID 檢查閃退），確保通知、`PendingIntent` 與影音播放穩定留在分身內。
  - **`AccountManager` 帳號隔離**：自動掃描 `res/xml/` 內的 `<account-authenticator>` 與 `<sync-adapter>`（含 `@string/...` 資源引用解析），同步改寫 `res/xml/`、`resources.arsc` 字串資源與僅限 `Account` / `ContentResolver` 相關方法的 DEX `const-string`（避免網域型 `accountType` 誤改網路或影音程式碼），讓 X (Twitter) 等 App 分身無需額外 DEX 補丁即可穩定保持登入狀態且不與原版衝突。
  - **不搶佔原版通知連結**：移除分身 Manifest 中的 `BROWSABLE` Deep Link `<intent-filter>`，點擊原版 App 通知時直接開啟原版，不再跳出系統選擇器。
  - **瀏覽器連結相容 (`<queries>`)**：自動加入 `ACTION_VIEW` 與 `CustomTabsService` 的 `<queries>` 宣告，在沒有分身瀏覽器的情況下點擊連結也能正常呼叫系統瀏覽器而不閃退。
- **SAI 分割安裝與匯出** — 支援安裝 `APKS`、`XAPK`、`APKM`、`ZIP` 等分割封裝檔，並可將已安裝的 App 匯出為 `.apks`。
- **AntiSplit 合併** — 將多分割 APK 合併為單一標準 APK 檔案。

### 實測推薦 Patch 搭配

- **X (Twitter)**：無需開啟任何 Patches 即可保持登入狀態。
- **Instagram（含 Reels／影片播放）**：建議開啟 **`Package-name alias`** + **`Signature substitution`**（無需開啟 `Mimicry`）。
- **一般 App**：建議先以預設全關測試，若有閃退或元件綁定問題再依序開啟 `Signature substitution`、`Package-name alias` 或 `Exit suppression`。

## 系統需求

- Android 8.0 (API 26) 或以上版本（Android 12+ 支援系統安裝器免確認更新；較舊版本可搭配 [Shizuku](https://shizuku.rikka.app/)）。
- 不需要 Root 權限。
- 內建多國語言介面（繁體/簡體中文、English、日本語、한국어、Русский 等）。

## 編譯與打包

```bash
./gradlew assembleRelease
```

Release 建置已啟用 **R8**（`isMinifyEnabled = true`、`isShrinkResources = true`）進行程式碼混淆與資源壓縮：

- 產出路徑：`app/build/outputs/apk/release/`
- 簽章設定：可在專案根目錄建立 `keystore.properties`（包含 `storeFile`、`storePassword`、`keyAlias`、`keyPassword`）自動簽章，或使用 `apksigner` 手動簽章。
- Telegram 頻道支援（選用）：將 `telegram.properties.example` 複製為 `telegram.properties` 並填入向 [my.telegram.org](https://my.telegram.org) 申請的 `apiId` 與 `apiHash`。

## 驗證資訊

- 套件名稱 (`applicationId`)：`io.github.saojsm.apkcloner`
- 作者 / 維護者：**SAOJSM**（`https://github.com/SAOJSM/APK-Toolbox`）

## 致謝

本專案站在眾多優秀開源專案的基礎上開發：

- [Obtainium](https://github.com/ImranR98/Obtainium) by ImranR98
- [AntiSplit-M](https://github.com/AbdurazaaqMohammed/AntiSplit-M) by AbdurazaaqMohammed
- [APKEditor](https://github.com/REAndroid/APKEditor) 與 [ARSCLib](https://github.com/REAndroid/ARSCLib) by REAndroid
- [SAI](https://github.com/Aefyr/SAI) by Aefyr
- [Shizuku](https://github.com/RikkaApps/Shizuku) by RikkaApps
- [TDLib](https://github.com/tdlib/td) / [tdlibx](https://github.com/tdlibx/td)、[ZXing](https://github.com/zxing/zxing)、[apksig](https://android.googlesource.com/platform/tools/apksig/)、[dexlib2](https://github.com/JesusFreke/smali)
- 原始 APK-Toolbox 程式碼基礎：[bl3xand/APK-Toolbox](https://github.com/bl3xand/APK-Toolbox)

## 授權條款

採用 [GPL-3.0](LICENSE) 開源授權條款。
