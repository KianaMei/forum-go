# Forum Go (`sxsy等手机版`) — Full Architecture, Module & Git Reference

## 1. Repository Structure & Module Inventory

```text
d:\D-code\sxsy等手机版\
├── AGENTS.md                           # Always-on workspace guardrails (gitignored local rules)
├── README.md                           # Project overview & build commands
├── .gitignore                          # Ignores build outputs, local.properties, AGENTS.md, personal icons & imagegen assets
├── .agents/skills/forum-go-architecture/
│   ├── SKILL.md                        # On-demand architecture & runbook skill
│   └── references/architecture-and-modules.md
├── forum-hub/                          # Primary multi-module shell (com.forumhub.nativeapp, v2.0.0 / vc 1, 73 kt / 49,629 LOC + 1 JS asset)
│   ├── settings.gradle.kts             # rootProject.name = "ForumGo"; includes :core-hub, :site-sxsy, :site-chunman, :app
│   ├── build.gradle.kts                # AGP 8.7.3, Kotlin 2.0.21, Compose plugin 2.0.21 (Gradle 8.13, Coroutines 1.9.0)
│   ├── gradle.properties               # -Xmx3072m, android.nonTransitiveRClass=true, android.overridePathCheck=true
│   ├── app/                            # Host application module (6 kt / 2,331 LOC)
│   │   ├── build.gradle.kts            # compileSdk/targetSdk 35, minSdk 26, hasLocalIcons -> src/defaultIcon/res fallback
│   │   ├── proguard-rules.pro          # -dontobfuscate + Gson model/snapshot keep rules
│   │   └── src/
│   │       ├── defaultIcon/res/        # Vector fallback adaptive launcher icons (ic_launcher.xml, ic_launcher_round.xml)
│   │       └── main/
│   │           ├── AndroidManifest.xml # singleTask MainActivity, allowBackup=false, configChanges, res/xml/shortcuts.xml, usesCleartextTraffic=true
│   │           ├── res/xml/shortcuts.xml # Static shortcuts: site_sxsy, site_chunman, hub_search
│   │           └── java/com/forumhub/nativeapp/
│   │               ├── HubApplication.kt            # Crash recorder (filesDir/last_crash.txt), AccountVault init, SiteRegistry init, Coil ImageLoaderFactory + AccountScoped*Keyer
│   │               ├── MainActivity.kt              # Edge-to-edge, highest refresh rate, network recovery callback, LRU SessionSlot (max 8), onPause/onStop snapshot flush, HubOverlayTheme
│   │               ├── SiteRegistry.kt              # Single list of SiteModule plugins [SxsySiteModule, ChunmanSiteModule]
│   │               ├── HubShortcuts.kt              # Static/dynamic & pinned desktop shortcut helper
│   │               └── ui/
│   │                   ├── HubSearchScreen.kt       # Cross-site online interleaved search (with PaginationBar) + offline local search
│   │                   └── SiteAccountSwitcherSheet.kt # Site & account switcher, daily sign-in badges, UA/profile editor, sequential sign-in probe
│   ├── core-hub/                       # Shared isolation & plugin contract library (com.forumhub.core, 5 kt / 904 LOC)
│   │   ├── consumer-rules.pro          # Keeps AccountIdentity, HubVaultState, HubSearchItem
│   │   └── src/main/java/com/forumhub/core/
│   │       ├── HubContracts.kt         # HubAppInfo, HubDeepLink, HubSearchItem, HubOnlineSearchSiteOutcome, SiteAccountSummary, SiteModule, HubMediaRouter
│   │       ├── AccountVault.kt         # hub_accounts_vault_v1 SharedPreferences, AccountIdentity, DailySignInState, legacy JSON null normalization, storage naming & cascade deletion
│   │       ├── IsolatedNetworkFactory.kt # Per-account isolated SSLContext/BoringSSL ClientSessionContext
│   │       ├── UserAgentPresets.kt     # 8 realistic Android Mobile Chrome UA presets + distinct picker
│   │       └── WebViewProfileBridge.kt # androidx.webkit MULTI_PROFILE isolation + legacy domain-scoped fallback
│   ├── site-sxsy/                      # 尚香书苑 plugin module (com.sxsy.nativeapp, 31 kt / 24,073 LOC)
│   │   └── src/main/java/com/sxsy/nativeapp/
│   │       ├── SxsyApp.kt              # SxsyContainer (per-account DI) + SxsyApp multi-container host
│   │       ├── SxsySiteModule.kt       # SiteModule impl + 5-tab SxsyNavRoot (adaptive NavigationBar/Rail) + 18 NavHost routes
│   │       ├── core/                   # AppConfig, CookieStore, HistoryStore (539L), SettingsStore, ShieldCoordinator, SxsyHttpClient, TabStateSnapshotStore
│   │       ├── data/                   # Models (679L), SxsyHtmlParser (2353L), SxsyRepository (2051L)
│   │       └── ui/                     # components (4 files: CommonComponents, ReplyComposerSheet, SectionTabComponents, WebViewScreen), screens (12 files; ThreadDetailScreen 3526L, NativeExtrasScreens 1606L, TagScreen 1040L), state/MainTabViewModel (1146L), theme (AdaptiveLayout, Theme)
│   └── site-chunman/                   # 春满四合院 plugin module (com.chunman.nativeapp, 31 kt / 22,321 LOC + 1 JS asset)
│       └── src/main/
│           ├── assets/chunman_sign_panel.js # Injected DOM inspector/focuser & safe submit helper for inline sign-in verification (112L)
│           └── java/com/chunman/nativeapp/
│               ├── ChunmanApp.kt           # ChunmanContainer (per-account DI) + ChunmanApp multi-container host
│               ├── ChunmanSiteModule.kt    # SiteModule impl + 5-tab ChunmanNavRoot (adaptive NavigationBar/Rail) + 13 NavHost routes
│               ├── core/                   # AppConfig, CookieStore, ForumHttpClient, HistoryStore (417L), SettingsStore, ShieldCoordinator, TabStateSnapshotStore
│               ├── data/                   # Models (590L), DiscuzHtmlParser (2069L), ForumRepository (1244L)
│               └── ui/                     # components (5 files: CommonComponents, SectionTabComponents, SignInWebPanel 371L, TnCodeCaptchaDialog, WebViewScreen), screens (11 files; ThreadDetailScreen 3205L, NativeExtrasScreens 2637L), state/MainTabViewModel (1503L), theme (AdaptiveLayout, Theme)
├── sxsy-native/                        # Standalone 尚香书苑 app (com.sxsy.nativeapp, v1.2.0 / vc 4, 31 kt / 22,446 LOC)
└── chunman-native/                     # Standalone 春满四合院 app (com.chunman.nativeapp, v1.0.0 / vc 1, 30 kt / 19,807 LOC)
```

---

## 2. Core Isolation & Host Architecture (`:core-hub` & `:app`)

### 2.1 Storage & Identity Isolation (`AccountVault`)
- Stored in `hub_accounts_vault_v1` (`HubVaultState` serialized via Gson).
- Default account (`accountId == "default"`, label `"主账号"`) preserves legacy preference and snapshot filenames (`sxsy_settings`, `sxsy_cookies`, `sxsy_history`, `sxsy_tab_snapshot_v1.json`; `chunman_settings`, `chunman_cookies`, `chunman_history`, `chunman_tab_snapshot_v1.json`).
- Additional accounts get `acc_<8-hex>` IDs and suffixed files (`<base>__<accountId>` and `<stem>__<accountId>.json`), plus a distinct UA preset from `UserAgentPresets` and a dedicated Chromium profile `hub_<siteId>_<accountId>`.
- `AccountVault.deleteAccount` refuses to delete the sole remaining account on a site; otherwise deletes all isolated SharedPreferences, snapshot JSON + `.tmp`, and the WebView profile directory.
- Tracks daily sign-in state per account (`lastSignedDate`, `signInCheckedDate`, `signInHint` -> `SIGNED_TODAY` / `NOT_SIGNED_TODAY` / `UNKNOWN`).
- On load (`AccountVault.loadState`), normalizes `webViewProfileName`, `lastSignedDate`, `signInCheckedDate`, and `signInHint` with `.orEmpty()` so Gson deserialization of legacy vault JSON never injects `null` into Kotlin non-null `String` fields.

### 2.2 Network, TLS, WebView & Coil Isolation
- **TLS isolation (`IsolatedNetworkFactory`)**: Every `SxsyHttpClient` / `ForumHttpClient` builds its own `SSLContext` + `ConnectionPool` (`apiPool` + `mediaPool`) so BoringSSL session tickets/PSKs never leak across accounts.
- **Connection eviction**: Switching accounts/sites (`performSwitch`) flushes outgoing tab snapshots and evicts outgoing TCP/TLS connections; `MainActivity.onResume` and `ConnectivityManager.NetworkCallback.onAvailable` evict stale connections and bump `networkRecoveryTick`.
- **WebView Multi-Profile (`WebViewProfileBridge`)**: Uses `WebViewFeature.MULTI_PROFILE` (`ProfileStore` + `WebViewCompat.setProfile`) when supported; falls back to strict domain-scoped cookie expiration & `WebStorage.deleteOrigin(origin)`.
- **Coil Media Routing (`HubMediaRouter` + `HubApplication`)**: Routes HTTP calls by request host (`SiteModule.ownsHost`) to the owning site's active `mediaClient`, and prefixes Coil cache keys with `siteId:accountId|url` via `AccountScopedUrlKeyer`, `AccountScopedUriKeyer`, and `AccountScopedHttpUrlKeyer` (320 MiB disk cache `coil_hub_image_cache`, 28% memory cache, RGB565, GIF via `ImageDecoderDecoder` / `GifDecoder`).

### 2.3 Session Preservation (`MainActivity`)
- Maintains an LRU `LinkedHashMap<String, SessionSlot>` keyed by `"$siteId::$accountId"` (`MAX_LIVE_SESSIONS = 8`).
- Each `SessionSlot` is a `ViewModelStoreOwner` holding an isolated `ViewModelStore` and `savedNavState: Bundle?`, combined with `rememberSaveableStateHolder().SaveableStateProvider(currentSessionKey)` so switching sites/accounts restores exact back stack, tabs, and scroll offsets.
- Deep links (`HubDeepLink`: `OpenThread`, `OpenCollection`, `OpenBoard`, `OpenSignIn`) are queued per session key and consumed inside each site's `NavRoot`.
- `onPause` flushes all initialized tab snapshots asynchronously (`blocking = false`); `onStop` flushes synchronously (`blocking = true`).
- Requests highest display refresh rate on create/resume/focus/config change (`requestHighestRefreshRate`).

### 2.4 Cross-Site Search (`HubSearchScreen`) & Shortcuts (`HubShortcuts`)
- **Mode 0 (跨站在线聚合)**: Parallel `async` calls to `SiteModule.searchOnline(query, page)` across selected sites, interleaves results across sites, deduplicates by `HubSearchItem.stableKey`, and supports explicit pagination (`PaginationBar`, currently imported directly from `com.chunman.nativeapp.ui.components` in `:site-chunman`) plus load-more.
- **Mode 1 (本地离线秒搜)**: Runs on `Dispatchers.IO` over `SiteModule.searchLocal(query, includeAllAccounts)` searching local browsing history, purchase history, collections, and cached snapshots.
- **Shortcuts**: Static XML shortcuts (`res/xml/shortcuts.xml`) cover `site_sxsy`, `site_chunman`, and `hub_search`; `HubShortcuts.refreshDynamicShortcuts` only publishes sites outside `{"sxsy", "chunman"}` to avoid launcher duplicates. Also supports `pinSiteShortcut`.

---

## 3. Site Module Specifics

### 3.1 `:site-sxsy` (尚香书苑)
- **Domains**: Primary `https://sxsy33.com`, Backup `https://sxsy31.com` (automatic GET failover when `customBaseUrl` is blank).
- **Auth & Shield**: `_auth` cookie indicates login; `main` gates access behind `LoginGateView` (with `CookieImportDialog`) when `!isLoggedIn`; `SxsyHttpClient` detects Cloudflare (`cf-mitigated`, 403/429/503/52x, short HTML challenge) via `ShieldDetector` and routes to `cloudflare` WebView route.
- **Themes & Adaptive UI**: 8 `AppThemeMode` palettes (`system`, `ocean`, `emerald`, `lavender`, `rose`, `sunset`, `sepia`, `night`); adaptive `NavigationBar` / `NavigationRail` via `rememberAdaptiveWindowInfo`.
- **5 Main Tabs**: `HOME` (首页), `BOARDS` (版块), `COLLECTION` (淘帖), `FEED` (动态), `PROFILE` (我的).
- **NavHost Routes (18 total)**:
  - `main`
  - `board/{fid}?name={name}`
  - `collection/{ctid}?name={name}`
  - `thread/{tid}?pid={pid}`
  - `user/{uid}?name={name}`
  - `pm_chat/{uid}?name={name}`
  - `friends`
  - `tags` (`TagHubScreen`) & `tag?id={id}&name={name}&name2={name2}` (`TagDetailScreen`, supports dual-tag filtering, reverse sort & local reading progress/anchor persistence)
  - `signin`, `messages`, `tasks`, `creditlog`, `announcements`
  - `newthread/{fid}?name={name}`
  - `search`, `settings`, `cloudflare?url={url}&reason={reason}`
- **Local History (`HistoryStore`)**: Stores thread views (`KEY_VIEWS`), collection views, combined history (`HistoryEntry.ThreadItem` / `CollectionItem`), purchase history (`KEY_PURCHASES`), favorite tags, and tag browsing progress (`LocalTagRecord` with page, serverPage, sort order, scroll index/offset, anchor tid/title).
- **Tab Snapshot (`TabStateSnapshotStore`)**: `sxsy_tab_snapshot_v1.json` (`SCHEMA_VERSION = 1`), atomic `.tmp` rename on single-thread IO executor.
- **Attachment Flow**: `fetchAttachPayPreview` -> `purchaseAttachment` (full hidden form fields, no auto-redirect) -> `bypassCache=true` refresh (including `cachedMainPost`) -> `downloadAttachment` streaming to `Downloads/Sxsy/` with HTML/Cloudflare/auth error guard.

### 3.2 `:site-chunman` (春满四合院)
- **Domains**: International `https://chunman4.com`, Default anti-block `https://chunman-app.uiyrewgf8734g932.com` (automatic GET failover when `customBaseUrl` is blank); update check domains in `AppConfig.UPDATE_DOMAINS`.
- **Anti-Hijack & Shield**: Adds `nowtime` header on forum GETs and verifies response `check-key == md5(nowtime + SECURITY_KEY)` when `securityCheckEnabled` is on (`HijackDetectedException`); detects Cloudflare/WAF shield (`ShieldChallengeException`) and routes to `shield_verify`.
- **APIs**: Hybrid `/app/vue/api.php` (home feed, personal lists, recommend feedback) + Discuz HTML (`DiscuzHtmlParser`: boards, threads, circles, follows, user space, favorites, notices, PMs, tags, search).
- **Captcha & Native Daily Sign-In**:
  - Native slider captcha (`TnCodeCaptchaDialog`) via `fetchTnCodeSpriteBytes()` & `verifyTnCode()` for PM/protected actions.
  - Daily sign-in (`SignInScreen` in `NativeExtrasScreens.kt` + `SignInWebPanel.kt` + `assets/chunman_sign_panel.js`): keeps sign-in summary & site stats native via `ForumRepository.fetchSignInDetail()` (with strict `DiscuzHtmlParser.parseSignInDetail` status verification; direct GET `performDailySignIn` removed) while embedding an account-isolated inline WebView (`SignInWebPanel`) restricted to trusted forum origins and `plugin.php?id=k_misign:sign&mobile=2`. `chunman_sign_panel.js` inspects/focuses Turnstile, reCAPTCHA, hCaptcha, or TnCode widgets in a 150dp compact pane, supports one-tap submit or 460dp full-page expand, and pulls cookies back via `cookieStore.pullFromWebView(pageUrl)` on refresh. `ChunmanSiteModule.navigateToShieldVerify` skips auto-redirecting to `shield_verify` when already on `signin` for the sign-in URL.
- **Themes & Adaptive UI**: 4 `AppThemeMode` palettes (`system`, `light`, `dark`, `sepia`); allows browsing `main` without mandatory login gate (uses `login_verify` route on demand) and adapts `NavigationBar` / `NavigationRail` via `rememberAdaptiveWindowInfo`.
- **5 Main Tabs**: `HOME` (首页), `BOARDS` (板块), `CIRCLE` (圈子), `FOLLOW` (关注), `PROFILE` (我的).
- **NavHost Routes (13 total)**:
  - `main`
  - `board/{fid}?name={name}`
  - `thread/{tid}?pid={pid}`
  - `user/{uid}?name={name}`
  - `pm_chat/{uid}?name={name}`
  - `follow_users?uid={uid}&tab={tab}&name={name}`
  - `signin`, `messages`, `tag?url={url}&name={name}`
  - `search`, `settings`, `login_verify`, `shield_verify?url={url}&reason={reason}`
- **Local History (`HistoryStore`)**: Stores thread views (compensates for upstream `/app/vue/api.php?action=list&type=view` returning empty), purchases, `ThreadMeta` LRU cache, favorite tags, and `LocalTagRecord` reading progress/anchors.
- **Tab Snapshot (`TabStateSnapshotStore`)**: `chunman_tab_snapshot_v1.json` (`SCHEMA_VERSION = 2`, accepts legacy versions `1..2` on read), auto-cleared on startup if `CookieStore.purgedPoisonedTemplateCookieOnStart` triggered.

---

## 4. Recent Git History & Current Working-Tree State

| Commit | Date | Summary |
| :--- | :--- | :--- |
| `978f85e` | 2026-12-27 | `chore: initial commit for forum-go` — Imported standalone `sxsy-native` and `chunman-native` apps (105 files, ~43.1k LOC). |
| `30547e5` | 2026-12-27 | `feat(thread): add double-tap scroll-to-top and open-in-browser button` — Added double-tap scroll-to-top and external browser jump in both `ThreadDetailScreen.kt`. |
| `fd0d221` | 2026-12-27 | `feat(hub): add multi-module forum-hub shell with isolated multi-account, daily sign-in badges, shortcuts, and cross-site search` — Created `forum-hub/` (`:app`, `:core-hub`, `:site-sxsy`, `:site-chunman`; 105 files, ~47.5k LOC). |
| `9517cca` | 2026-12-27 | `feat(forum-hub): sync history stores, tag screens, extra features and search pagination across both sites` — Added `LocalTagRecord` / tag favorite & reading-anchor sync in both `HistoryStore`s, upgraded `TagScreen` & `NativeExtrasScreens`, synchronized `SectionTabComponents`, and added pagination to `HubSearchScreen` / site search (28 files, +3536 / -842). |
| `eb5f8a6`, `6b58f97`, `c0cd339` | 2026-12-27 | Iterative launcher icon updates for `forum-hub`. |
| `7a5e185` | 2026-12-28 | `chore(auto-sync): nightly learn & sync 2026-12-28 00:37` — Added `.agents/skills/forum-go-architecture/`, untracked personal launcher PNGs via `.gitignore`, added `forum-hub/app/src/defaultIcon/res/mipmap-anydpi-v26/ic_launcher*.xml`, and wired `hasLocalIcons` fallback in `forum-hub/app/build.gradle.kts` (16 files, +252). |
| `57cb6d1` | 2026-12-29 | `chore(auto-sync): nightly learn & sync 2026-12-29 00:39` — Refreshed `.agents/skills/forum-go-architecture/SKILL.md` and `references/architecture-and-modules.md` with verified LOC/module counts, crash recorder, adaptive layouts, and ProGuard keep audit (2 files, +36 / -31). |
| `4340eee` | 2026-12-29 | `fix(core-hub): normalize missing sign-in fields when loading legacy accounts` — Normalized `webViewProfileName`, `lastSignedDate`, `signInCheckedDate`, and `signInHint` with `.orEmpty()` in `AccountVault.loadState()` to guard against Gson `null` values on legacy vault JSON (1 file, +8 / -3). |
| `0da4286` | 2026-12-29 | `feat(site-chunman): keep daily sign-in native with inline manual verification` — Added `SignInWebPanel.kt` (371L) and `assets/chunman_sign_panel.js` (112L), removed direct HTTP `performDailySignIn` / `SignInDetail.formHash`, tightened `DiscuzHtmlParser.parseSignInDetail`, refactored `SignInScreen` to native summary + inline verification WebView, and suppressed `shield_verify` redirect for `signin` URLs in `ChunmanSiteModule` (7 files, +651 / -172). |
| `52fcdb1` | 2026-12-30 | `chore(auto-sync): nightly learn & sync 2026-12-30 00:39` — Documented `:app` -> `:site-chunman` `PaginationBar` cross-module import coupling in `SKILL.md` and `references/architecture-and-modules.md` (2 files, +6 / -3). |
| `6bb3e86` | 2026-12-30 | `Merge branch 'main' of https://github.com/KianaMei/forum-go` — Merged `52fcdb1` with `4340eee` and `0da4286` on `main`. |
| `79f9348` | 2026-12-31 | `chore(auto-sync): nightly learn & sync 2026-12-31 00:37` — Synced `SKILL.md` and `references/architecture-and-modules.md` with `4340eee` (`AccountVault` legacy normalization) and `0da4286` (`:site-chunman` native sign-in + inline `SignInWebPanel` / `chunman_sign_panel.js`) (2 files, +27 / -16). |
| `2923feb` | 2027-01-01 | `chore(auto-sync): nightly learn & sync 2027-01-01 00:40` — Audited `main` at `79f9348` and updated `:app` -> `:site-sxsy` `HubShortcuts` cross-module coupling plus `-dontobfuscate` consumer ProGuard export notes (2 files, +8 / -5). |

### Notable Maintenance Observations
- Working tree baseline at audit time (`2027-01-02`): `main` synced with `origin/main` at `2923feb` (15 commits total, clean tracked tree); latest feature changes remain `4340eee` (`AccountVault` legacy JSON normalization) and `0da4286` (`:site-chunman` native sign-in with inline `SignInWebPanel` + `chunman_sign_panel.js`).
- Test coverage status: `forum-hub/` currently has no `test/` or `androidTest/` source sets; regression verification relies on `:app:assembleRelease` compilation/R8 shrinking plus KernelSU silent-install device checks.
- `forum-hub/site-sxsy` and `forum-hub/site-chunman` have diverged ahead of standalone `sxsy-native` and `chunman-native` since commits `9517cca` and `0da4286` (tag history/anchors, search pagination, multi-account containerization, inline manual verification sign-in). Treat `forum-hub/` as the canonical source of truth.
- Cross-module coupling in `:app` outside `SiteRegistry.kt`:
  - `forum-hub/app/src/main/java/com/forumhub/nativeapp/ui/HubSearchScreen.kt` imports `PaginationBar` directly from `:site-chunman` (`com.chunman.nativeapp.ui.components.PaginationBar`). Refactoring/renaming it in `:site-chunman` will break `:app` unless extracted into `:core-hub` or `:app`.
  - `forum-hub/app/src/main/java/com/forumhub/nativeapp/HubShortcuts.kt` imports `com.sxsy.nativeapp.SxsySiteModule` (`SxsySiteModule.SITE_ID`) to map the custom shortcut icon `R.drawable.ic_shortcut_sxsy`.
- ProGuard / R8 keep status: `forum-hub/app/proguard-rules.pro` and `forum-hub/site-sxsy/proguard-rules.pro` (exported via `consumerProguardFiles("proguard-rules.pro")`) both declare `-dontobfuscate`, whereas `site-chunman/proguard-rules.pro` omits it; `LocalHistoryRecord`, `LocalCollectionHistoryRecord`, and `com.*.nativeapp.data.**` (including `ThreadMeta`) are kept explicitly (`core-hub/consumer-rules.pro` keeps `AccountIdentity`, `HubVaultState`, `HubSearchItem`), while `LocalTagRecord` (added in `9517cca`) currently relies on `-dontobfuscate` — if R8 obfuscation is ever enabled, remove `-dontobfuscate` from both `:app` and `:site-sxsy` and add `-keep class com.*.nativeapp.core.LocalTagRecord { *; }`.
