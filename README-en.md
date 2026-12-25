# BiliTVNative-fix

**语言 / Language:**
[简体中文](README.md) · [繁體中文](README-zh-TW.md) · [English](README-en.md) · [日本語](README-ja.md) · [Español](README-es.md) · [한국어](README-ko.md)

**Origin & Credits:**
- **[BiliTVNative](https://github.com/Hyper-Beast/BiliTVNative)** — original author [Hyper-Beast](https://github.com/Hyper-Beast) (kirin); all UI logic and playback experience in this project come from it.
- **[MyTVB](https://github.com/qianxuntudou-ops/MyTVB)** — original author [qianxuntudou-ops](https://github.com/qianxuntudou-ops); the interface fix approach (WBI signing, TV appkey, full playurl tiers, buvid risk control, etc.) comes from it.
- **[SponsorBlock](https://github.com/ajayyy/SponsorBlock)** — the SponsorSkip follows its hashID (k-anonymity) skip-segment protocol; thanks to Ajay Ramachandran and the community for segment contributions.
- **[BilibiliSponsorBlock](https://github.com/hanydd/BilibiliSponsorBlock)** — the Bilibili skip-segment instance and community ecosystem reference this project.

This fork applies fixes and tweaks around long-video stream selection, playback downgrade, TV remote adaptation, and UI multi-language localization on top of the upstream work, and adds Dolby Vision and HDR support. Tablets still work today; playback-related improvements apply to them as well, but newly added interface and interaction (UI/UE) features no longer fit tablets.

**Requirements:** Android 6.0 (API 23) or above. Updating in place over an older version of this project keeps your login state and playback progress; this package is signed with a different certificate than the upstream original, so if installing over the original causes a signature conflict, uninstall the original first.

**Package choice:**
- `armeabi-v7a` (32-bit): older/common TVs, TV boxes, and other 32-bit devices.
- `arm64-v8a` (64-bit): modern tablets, TVs, and other 64-bit devices; prefer this if your device supports 64-bit.
- `universal` (universal): bundles both 32-bit and 64-bit so; install directly without picking an ABI. Larger than the per-ABI packages; choose this when you are unsure of the device architecture.

## Project Overview (from upstream BiliTVNative)

> The following content is taken from the upstream [BiliTVNative](https://github.com/Hyper-Beast/BiliTVNative) project README.

BiliTVNative is an experimental native Bilibili client for Android TV and Android tablets, built with Kotlin, Jetpack Compose, Compose for TV, and Media3 to deliver a large-screen viewing experience.

The project started around TV remote-control interaction and has since added a tablet touch interface and a progressive MVVM refactor. TV and tablets share the same Repository, ViewModel, player, and business models; the navigation shell, video grid, search entry, and player control layer are adapted separately per device and input method so the two interaction styles do not interfere with each other.

The goal is not a minimal shell but to balance real-world concerns on large screens: playback stability, TV remote focus control, tablet touch efficiency, danmaku performance, home-page visual quality, and smoothness across hardware tiers.

Live streaming is deferred and out of scope for the current version.

## Screenshots

> Screenshots mainly show the TV / Remote interface; tablets automatically switch to a top navigation bar, Touch grid, system search input, and a touch player control layer.

<img width="2048" height="1104" alt="image" src="screenshots/screenshot-01.png" />

<img width="2244" height="1216" alt="image" src="screenshots/screenshot-02.png" />

<img width="2238" height="1218" alt="image" src="screenshots/screenshot-03.png" />

<img width="2248" height="1220" alt="image" src="screenshots/screenshot-04.png" />

<img width="2248" height="1212" alt="image" src="screenshots/screenshot-05.png" />

<img width="2242" height="1216" alt="image" src="screenshots/screenshot-06.png" />

<img width="2230" height="1232" alt="image" src="screenshots/screenshot-07.png" />

## Features

- Home feed: recommendations, trending, categories, and anime (PGC) streams; categories support scrolling down to load more pages.
- Following page: followed creators shown in a horizontal row; open their space page to view their uploads.
- Search: TV on-screen keyboard and tablet system input; search suggestions, history, result sorting, and pagination.
- Dynamic feed, history, and account QR-code login.
- Media3 on-demand player with DASH playback, progress saving, and focus recovery on return.
- Default quality, decoder preference, playback speed, danmaku, and fast-forward preview sprite strips.
- Native danmaku rendering via ByteDance DanmakuRenderEngine, avoiding high-frequency danmaku as Compose nodes.
- Anime: episode list and per-episode playback.
- SponsorSkip: skip-segment prompts with skip ranges marked on the progress bar.
- Auto-play next episode, auto-play related recommendations, and auto-exit after playback completes.
- Secondary confirmation on playback exit and app exit.
- In-app update: manual check from settings, silent background check after launch; downloads the correct architecture package and installs after verification.
- Android TV launcher icon and TV banner.

## Languages

The interface supports the following languages, switchable in **Settings → Language**; by default (without a manual choice) it follows the system language:

- Follow system
- Simplified Chinese
- Traditional Chinese (Hong Kong), Traditional Chinese (Taiwan)
- English
- 日本語
- Español
- 한국어

When set to Simplified Chinese, Traditional Chinese (HK), or Traditional Chinese (TW), video titles, danmaku, and creator names are converted between simplified/traditional and regional wording; other languages keep this content in its original form.

## TV and Tablet Support

The app combines device form factor, TV `uiMode`, touchscreen, and input method to build an `InteractionProfile`, then selects the Remote or Touch interaction path.

The TV / Remote path keeps:

- Left TV navigation bar, deterministic D-pad focus movement, and cross-row scrolling.
- Focus recovery when entering content from the side bar and returning from the player to the source card.
- TV-specific player control bar, remote panel, and exit confirmation.

The tablet / Touch path provides:

- A standalone top navigation bar without the TV side bar.
- A 2 / 3 / 4-column video grid that adapts to available width.
- Bottom pagination, pull-to-refresh, system search input, and touchable history/suggestion/sorting views.
- Tap to toggle controls, double-tap to play/pause, long-press for temporary 2× speed, horizontal swipe to seek, left/right areas for brightness/volume, draggable progress bar, and a touch side panel.

Both ends share the same data and business state; recommendation, search, dynamic, history, and playback request logic is not duplicated. TV focus code never enters the Touch grid, and Touch gestures and pull-to-refresh never enter the TV grid.

## Architecture and MVVM

The project uses progressive MVVM rather than forcing "all state into the ViewModel". Current boundaries:

- `RecommendViewModel`, `SearchViewModel`, `DynamicFeedViewModel`, `HistoryFeedViewModel` handle page loading, refresh, pagination, filtering, and recoverable business state.
- `PlaybackSessionViewModel` stores the current `PlaybackRequest` via `SavedStateHandle` to restore the playback session after Activity recreation.
- `AppShellNavigationViewModel` manages app-level destinations, visit state, and source-card info; cold start still defaults to the recommendation home page.
- Repositories handle network, playback info, progress, comments, and account data; DataStore handles settings, session, search history, and local playback progress.
- TV focus requests, LazyGrid/LazyColumn scrolling, Touch gestures, `ExoPlayer`, `PlayerView`, `SurfaceView`, WakeLock, and high-frequency playback position stay in the UI runtime, as this state is bound directly to the Compose/Android lifecycle and real controls.

This split lets data logic be tested independently and reused across TV/tablet, while avoiding stuffing high-frequency player state into a wide `StateFlow` that would cause unnecessary recomposition.

The project does not currently use Room, Koin, or Compose Navigation. It continues with an explicit `AppContainer`, Repository, Flow, DataStore, and lightweight ViewModels; new infrastructure is only evaluated when a clear need appears.

## UI and Visual

Four home themes are available:

- Default pink
- Deep black
- Premium gray
- Blue-gray

Visual performance has three tiers:

- Smooth: for low-end TVs and tablets; heavy animations, glow, shadows, cover prefetch, and image memory cache are disabled; thumbnails use lower sizes and RGB_565.
- Balanced: default recommended tier, keeping theme color, glass-like surfaces, light scaling, borders, text color transitions, light cover brightening, and smooth scrolling.
- Refined: manual high visual tier with stronger glass atmosphere, ambient highlights, higher-quality thumbnails, diagonal theme-color glow, liquid-glass edges, and slight card scale-up and lift.

On Android 13+, the experimental liquid-glass control can be enabled separately in the Refined tier. When on, the side bar, home category pills, video cards, settings rows, and player control panel use real liquid-glass surfaces; when off or unsupported, it falls back to self-drawn translucent glass, borders, and highlights.

The home theme applies only to home, search, dynamic, history, settings, side bar, and tabs. The player keeps its own stable colors to avoid affecting playback performance and compatibility; player controls, panels, and dialogs use liquid glass or fallback surfaces per the visual performance tier.

## Player Experience

The player uses Media3 ExoPlayer with system hardware decoding prioritized, and keeps the SurfaceView path for compatibility and performance.

Player UI includes:

- Top title, creator, publish time, view count, and current time.
- TV bottom progress bar, control buttons, quality and danmaku status, plus a tablet-specific Touch control layer.
- A mini progress bar shown when controls are hidden, closable in settings and on by default.
- Right-side panels for settings, episodes, creator videos, and related recommendations.
- Quality, danmaku, and speed sub-panels; long lists scroll instead of shrinking font size.
- Recommendations and creator videos use wider panels and larger covers, with view counts, danmaku counts, and duration shown close to home cards.
- On entry, the source card cover zooms into fullscreen; on exit, the current `SurfaceView` frame shrinks back to the source card along the same shared key. The Smooth tier disables this animation and frame capture and switches pages directly.

The danmaku layer is hosted by the native DanmakuView; XML decoding and parsing run on a background thread, and the app layer does not drive danmaku redraw with a fixed delay.

## Settings Groups

Settings are split into three semantic groups:

- Playback: default quality, decoder, fast-forward preview, SponsorSkip, exit confirmation, auto-continue, auto-recommend, exit on completion, time display, mini progress bar.
- UI/UX: effect tier, liquid glass, home theme, auto-confirm on switch, auto-refresh on switch.
- System: clear cache, language, check for updates.

Home category toggles appear on the right; at least one category is kept.

## Build

Build environment:

- JDK 17
- Android SDK 36 (`compileSdk = 36`, `minSdk = 23`)
- Gradle Wrapper included in the repository

Set the environment variables first:

```powershell
$env:JAVA_HOME = "<JDK 17 path>"
$env:ANDROID_HOME = "<Android SDK path>"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
```

Debug build:

```powershell
.\gradlew.bat :app:assembleDebug
```

The Release comes in three variants: pick a single ABI with `-PtargetAbi`, or leave it out for universal (32-bit and 64-bit in one package).

```powershell
# 32-bit: TVs, older boxes
.\gradlew.bat :app:assembleRelease -PtargetAbi=armeabi-v7a -x lintVitalRelease --console=plain

# 64-bit: modern TVs, tablets
.\gradlew.bat :app:assembleRelease -PtargetAbi=arm64-v8a -x lintVitalRelease --console=plain

# universal: no targetAbi
.\gradlew.bat :app:assembleRelease -x lintVitalRelease --console=plain
```

Every variant produces the same file name, so rename and archive it right after each build or the next variant overwrites it:

```text
%USERPROFILE%\.gradle\bilitv-native-build\app\outputs\apk\release\app-release.apk
```

The root directory can be overridden with `-PbilitvBuildRoot=<dir>`. Release assets are named `BiliTVNative-v<version>-fix-<abi>.apk`, with `-universal` for the universal variant.

`build-release.bat` covers all three variants: with no argument it builds `armeabi-v7a` then `arm64-v8a`, and `.\build-release.bat universal` builds the universal package; every APK is copied to `%USERPROFILE%\.gradle\bilitv-native-build\release-apks\`.

Release enables R8, resource shrinking, language resource filtering, and a conservative Baseline Profile.

## Tech Stack

| Name | Purpose | Link |
| --- | --- | --- |
| Kotlin | Main development language | https://kotlinlang.org/ |
| Gradle / Android Gradle Plugin | Build system | https://gradle.org/ |
| AndroidX / Jetpack | Activity, Lifecycle, ViewModel, SavedStateHandle, DataStore, etc. | https://developer.android.com/jetpack/androidx |
| Jetpack Compose | Declarative UI | https://developer.android.com/develop/ui/compose |
| Compose for TV | TV UI and remote focus basics | https://developer.android.com/develop/ui/compose/tv |
| Media3 | ExoPlayer and DASH playback | https://developer.android.com/media/media3 |
| OkHttp | HTTP, WebSocket, playback data-source requests | https://square.github.io/okhttp/ |
| Coil | Image loading | https://coil-kt.github.io/coil/ |
| Kotlin Coroutines | Async tasks | https://github.com/Kotlin/kotlinx.coroutines |
| kotlinx.serialization | JSON parsing | https://github.com/Kotlin/kotlinx.serialization |
| DanmakuRenderEngine | Native danmaku rendering | https://github.com/bytedance/DanmakuRenderEngine |
| OpenCC4J | Simplified/traditional conversion | https://github.com/houbb/opencc4j |
| AndroidLiquidGlass / Backdrop | Android 13+ experimental liquid-glass controls | https://github.com/Kyant0/AndroidLiquidGlass |
| ZXing | QR code generation | https://github.com/zxing/zxing |

Third-party libraries follow their own licenses.

## Development Notes

This project is fully AI-assisted. Root-level docs preserve context and constraints:

- `AGENTS.md`: development constraints and project rules.
- `DEVELOPMENT_PLAN.md`: product, architecture, and technical roadmap.
- `DEVELOPMENT_PROGRESS.md`: stage progress and historical decisions.

Continue in small steps: edit, build, install, verify on device; do not rewrite large modules at once. Player, danmaku, TV focus, tablet Touch gestures, and liquid-glass switches especially need to consider performance tiers and dual-end isolation together.

## Disclaimer

This is not an official Bilibili project and is not officially affiliated with Bilibili.

It is provided only as a reference for personal study, research, and a self-use client implementation. Users bear the risks of account, API, playback compatibility, and ongoing maintenance themselves.

## License

This project code is released under the MIT License. See [LICENSE](LICENSE).
