# YNews

A thin, read-only native Android client for [news.ycombinator.com](https://news.ycombinator.com), built with Kotlin and Jetpack Compose (Material 3).

## Features

- **Core HN Feeds**: `Top`, `New`, `Best`, `Ask`, `Show`, and `Jobs` with pull-to-refresh and infinite pagination.
- **Fast Collapsible Comment Threads**: Single-request tree loading via the Algolia HN API (`hn.algolia.com/api/v1/items/{id}`) with automatic fallback to the official HN Firebase API (`hacker-news.firebaseio.com/v0/`).
- **Pure-Kotlin HTML Comment Rendering**: Converts HN's HTML subset (`<p>`, `<a href>`, `<i>`, `<b>`, `<code>`, `<pre><code>`, `>` quotes, named/numeric entities) into Compose `AnnotatedString` with clickable URLs.
- **First-Class Dark Mode**: Instant switching between **System**, **Light** (warm paper), **Dark** (low-glare slate), and **AMOLED** (`#000000` black), synchronized with edge-to-edge system bars and Chrome Custom Tabs.
- **Live Text Resizing**: One-tap **Appearance sheet** (`Aa` button) with `80%`–`160%` slider (`5%` steps), presets (`85%`, `100%`, `120%`, `140%`), and a live preview card. Reading surfaces scale cleanly via `LocalContentTypography` while controls remain anchored.
- **Persisted Preferences**: Theme mode and font scale are saved via Jetpack DataStore (`Preferences`).
- **Chrome Custom Tabs**: External article links and inline comment links open in theme-matched Custom Tabs (with browser fallback).

## Architecture

- **No heavy codegen/DI frameworks**: Manual `AppContainer` on `YNewsApplication`, no Hilt/KSP, no Room, no Retrofit reflection.
- **Layers**:
  - `data/`: Models (`HnModels.kt`), OkHttp + `kotlinx.serialization` API clients (`HnFirebaseApi.kt`, `HnAlgoliaApi.kt`), atomic bounded disk cache (`FileHnCacheStore` in `HnCacheStore.kt`), DataStore (`AppearancePreferences.kt`), and TTL/single-flight repository (`HnRepository.kt`: feeds 3m, threads 5m, stories 15m, 15s refresh cooldown, max 6 concurrent requests, stale-on-error fallback).
  - `domain/`: Pure Kotlin, JVM unit-testable `HnHtmlParser`, `CommentTreeFlattener`, and `TimeFormatter`.
  - `ui/`: Material 3 theme (`Color.kt`, `Type.kt`, `Theme.kt`), shared components (`AppearanceSheet.kt`, `CustomTabsHelper.kt`), `FeedScreen`, `StoryDetailScreen`, and `YNewsNavGraph`.

## Requirements

- **Android Studio**: 2026.2.3+ (supports AGP 9.5.0 & built-in Kotlin)
- **Gradle**: 9.6.0 (wrapper bundled at `./gradlew`)
- **JDK**: 17–25 (bytecode targets Java 17; compiles with Android Studio's bundled JBR)
- **Android SDK**: `compileSdk = 37`, `targetSdk = 35`, `minSdk = 26`

## Building & Testing

### Android Studio
1. Open `/home/anvuong/codes/ynews_client` in Android Studio.
2. Let Gradle sync (uses `local.properties` and the bundled Gradle 9.6.0 wrapper).
3. Run the `app` configuration on an emulator or device (Android 8.0+), or run tests in `app/src/test/`.

### Command Line
```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew lintDebug
```

If `JAVA_HOME` or `ANDROID_HOME` aren't exported globally:

```bash
JAVA_HOME=/opt/android-studio/jbr ANDROID_HOME=/home/anvuong/Android/Sdk ./gradlew testDebugUnitTest assembleDebug lintDebug
```
