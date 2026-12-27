# 神秘论坛手机原生版 (Forum Go)

Android 原生客户端合集（Kotlin + Jetpack Compose + Material 3）。

## 子工程目录

- `sxsy-native/` — 尚香书苑原生客户端 (`com.sxsy.nativeapp`)
- `chunman-native/` — 春满四合院原生客户端 (`com.chunman.nativeapp`)

## 构建方式

需要 JDK 17 与 Android SDK（API 35），在对应子目录中配置 `local.properties`（`sdk.dir=...`）后执行：

```bash
# 尚香书苑
cd sxsy-native
./gradlew assembleRelease

# 春满四合院
cd chunman-native
./gradlew assembleRelease
```
