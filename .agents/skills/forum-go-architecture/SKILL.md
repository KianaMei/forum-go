---
name: forum-go-architecture
description: >-
  Complete architectural reference, module map, isolation contracts, navigation routes,
  recent Git history, and build/install runbook for the Forum Go (sxsy等手机版) Android
  multi-module workspace. Use when modifying forum-hub (:app, :core-hub, :site-sxsy,
  :site-chunman), adding a new site module, debugging multi-account isolation, shield/captcha,
  cross-site search, history/tag stores, or building and silently installing APKs.
---

# Forum Go (`sxsy等手机版`) Architecture & Workflows

This skill provides the complete architecture, module boundaries, isolation invariants, and runbooks for the `d:\D-code\sxsy等手机版` Android Kotlin + Jetpack Compose workspace.

For the full file-by-file inventory, NavHost route tables, subsystem details, and Git commit timeline, read [references/architecture-and-modules.md](./references/architecture-and-modules.md).

## Workspace Layout

| Directory | Package / Role | Status |
| :--- | :--- | :--- |
| `forum-hub/` | `com.forumhub.nativeapp` (`2.0.0`, `versionCode 1`, multi-module shell, 73 kt / 49.6k LOC + 1 JS asset) | **Primary target** (default for all changes & installs) |
| `sxsy-native/` | `com.sxsy.nativeapp` (`1.2.0`, `versionCode 4`, standalone 尚香书苑, 31 kt / 22.4k LOC) | Legacy standalone (only modify if user explicitly names it) |
| `chunman-native/` | `com.chunman.nativeapp` (`1.0.0`, `versionCode 1`, standalone 春满四合院, 30 kt / 19.8k LOC) | Legacy standalone (only modify if user explicitly names it) |

### `forum-hub/` Modules
1. `:core-hub` (`com.forumhub.core`, 5 kt / 904 LOC) — Plugin interface `SiteModule`, `AccountVault` / `AccountIdentity` (with legacy JSON null-field normalization), `IsolatedNetworkFactory`, `UserAgentPresets`, `WebViewProfileBridge`, `HubMediaRouter`, `HubDeepLink`, `HubSearchItem`, `consumer-rules.pro`.
2. `:site-sxsy` (`com.sxsy.nativeapp`, 31 kt / 24,073 LOC) — 尚香书苑 library module (`SxsySiteModule`, `SxsyApp` / `SxsyContainer`, `SxsyHttpClient`, `SxsyRepository`, `SxsyHtmlParser`, 5 main tabs: 首页 / 版块 / 淘帖 / 动态 / 我的, 12 screen files, 18 NavHost routes).
3. `:site-chunman` (`com.chunman.nativeapp`, 31 kt / 22,321 LOC + `assets/chunman_sign_panel.js`) — 春满四合院 library module (`ChunmanSiteModule`, `ChunmanApp` / `ChunmanContainer`, `ForumHttpClient`, `ForumRepository`, `DiscuzHtmlParser`, 5 main tabs: 首页 / 板块 / 圈子 / 关注 / 我的, 5 component files incl. `SignInWebPanel`, 11 screen files, 13 NavHost routes).
4. `:app` (`com.forumhub.nativeapp`, 6 kt / 2,331 LOC) — Host shell (`HubApplication` with `filesDir/last_crash.txt` crash recorder, `MainActivity`, `SiteRegistry`, `HubShortcuts`, `HubSearchScreen`, `SiteAccountSwitcherSheet`).

## Key Architectural Workflows

### 1. Adding a New Site Module (`:site-<name>`)
1. Create `forum-hub/site-<name>/` as an Android Library (`compileSdk 35`, `minSdk 26`, JDK 17, `implementation(project(":core-hub"))`) and register it in `forum-hub/settings.gradle.kts` and `forum-hub/app/build.gradle.kts`.
2. Implement a per-account container class (mirroring `SxsyContainer` / `ChunmanContainer`) that scopes all storage with `AccountIdentity.prefsName(...)` and `AccountIdentity.snapshotFileName(...)`, binds WebViews with `WebViewProfileBridge.attachProfile(...)`, and applies `IsolatedNetworkFactory.applyIsolatedTls(...)` to OkHttp builders.
3. Implement `SiteModule` (`initSite`, `ownsHost`, `domainUrlsFor`, `activeAccountId`, `activeMediaClient`, `accountSummary`, `activateAccount`, `onAccountSwitchingAway`, `onAccountDeleted`, `evictActiveConnections`, `flushAllInitializedSnapshots`, `searchOnline`, `searchLocal`, `refreshSignInStatus`, `isActiveThemeDark`, `SiteRootContent`).
4. Register the new `SiteModule` object in `SiteRegistry.modules`. `HubShortcuts.refreshDynamicShortcuts` automatically publishes dynamic shortcuts for any site ID outside `STATIC_SHORTCUT_SITE_IDS` (`sxsy`, `chunman`).
5. Add Gson keep rules for any new serialized models in the module's `proguard-rules.pro` (`consumerProguardFiles`).

### 2. Multi-Account & Cross-Site Isolation Checklist
Before modifying networking, storage, WebView, Coil, or ViewModel code in `forum-hub`, verify:
- Never call global `CookieManager.getInstance().removeAllCookies(null)` or `WebStorage.getInstance().deleteAllData()`. Always route through `WebViewProfileBridge`.
- Never cache Clash Fake-IP (`198.18.0.0/15`) in `ResilientDns`.
- Never persist `mobile` or `*_mobile` Discuz template cookies in `CookieStore`.
- Capture the account container inside `MainTabViewModel` at construction time so background coroutines never write into another account after a switch.
- Probe multiple accounts' sign-in status strictly sequentially (`SiteAccountSwitcherSheet.refreshAllLoggedInSignIn`), never concurrently on the same site.
- Normalize newly added non-null `String` fields on Gson load (e.g., `AccountVault.loadState()` uses `.orEmpty()`) because Gson bypasses Kotlin default values when deserializing older persisted JSON.
- In `:site-chunman`, keep `SignInWebPanel` bound to the account's `WebViewProfileBridge` profile and keep `ChunmanSiteModule.navigateToShieldVerify` suppressing shield redirects for the `signin` route's sign-in URL.
- Check `:app`'s `HubSearchScreen.kt` before changing `com.chunman.nativeapp.ui.components.PaginationBar` in `:site-chunman`, and check `HubShortcuts.kt` before changing `SxsySiteModule.SITE_ID` (`:app` imports both directly outside `SiteRegistry`).
- Keep `android.overridePathCheck=true` in `forum-hub/gradle.properties` (required for Windows non-ASCII path `sxsy等手机版`), and check `filesDir/last_crash.txt` on-device when diagnosing unexpected crashes.

### 3. Build & KernelSU Root Silent Install Runbook
Always use KernelSU root silent install (`pm install -r -d`) and **never** use bare `adb install` or `am start`:

```powershell
# Check connected devices first if multiple ADB transports exist
adb devices

# Build & silently install forum-hub (add -s <serial> to all adb commands if multiple devices exist)
Set-Location -LiteralPath 'd:\D-code\sxsy等手机版\forum-hub'
.\gradlew.bat :app:assembleRelease --console=plain && `
  adb push 'app\build\outputs\apk\release\app-release.apk' /data/local/tmp/forumhub-release.apk && `
  adb shell "su -c 'pm install -r -d /data/local/tmp/forumhub-release.apk && rm -f /data/local/tmp/forumhub-release.apk'" && `
  adb shell "dumpsys package com.forumhub.nativeapp | grep -E 'versionName|versionCode|lastUpdateTime'"
```

Validation criteria:
- Gradle prints `BUILD SUCCESSFUL`.
- `pm install -r -d` prints `Success` with zero on-device popups.
- `dumpsys package` shows an updated `lastUpdateTime`.
- Do not run `am start` after installing.
