# 神秘论坛手机原生版 (Forum Go)

Android 原生客户端合集（Kotlin + Jetpack Compose + Material 3）。

## 子工程目录

- `forum-hub/` — **Forum Go 统一多模块合并壳** (`com.forumhub.nativeapp`)
  - `:app` — 宿主壳（左上角站点与账号切换器、桌面长按 App Shortcuts、跨站在线聚合搜索 + 全站本地离线秒搜、多会话现场保留）
  - `:core-hub` — 站点插件契约、多账号身份注册表、独立 UA 池、独立 TLS 会话上下文与 Chromium WebView Multi-Profile 强隔离层
  - `:site-sxsy` — 尚香书苑站点模块
  - `:site-chunman` — 春满四合院站点模块
- `sxsy-native/` — 尚香书苑独立原生客户端 (`com.sxsy.nativeapp`)
- `chunman-native/` — 春满四合院独立原生客户端 (`com.chunman.nativeapp`)

## 构建方式

需要 JDK 17 与 Android SDK（API 35），在对应子目录中配置 `local.properties`（`sdk.dir=...`）后执行：

```bash
# 统一合并壳 (Forum Go)
cd forum-hub
./gradlew :app:assembleRelease

# 尚香书苑独立版
cd sxsy-native
./gradlew assembleRelease

# 春满四合院独立版
cd chunman-native
./gradlew assembleRelease
```
