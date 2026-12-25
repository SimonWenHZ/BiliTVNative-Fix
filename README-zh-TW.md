# BiliTVNative-fix

**語言 / Language:**
[简体中文](README.md) · [繁體中文](README-zh-TW.md) · [English](README-en.md) · [日本語](README-ja.md) · [Español](README-es.md) · [한국어](README-ko.md)

**來源與致謝：**
- **[BiliTVNative](https://github.com/Hyper-Beast/BiliTVNative)** —— 原作者 [Hyper-Beast](https://github.com/Hyper-Beast)（kirin），本專案全部 UI 邏輯與播放器體驗來自該專案。
- **[MyTVB](https://github.com/qianxuntudou-ops/MyTVB)** —— 原作者 [qianxuntudou-ops](https://github.com/qianxuntudou-ops)，接口修復方案（WBI 簽名、TV appkey、playurl 全套檔位、buvid 風控等）取自該專案。
- **[SponsorBlock](https://github.com/ajayyy/SponsorBlock)** —— 空降助手相容其 hashID（K-匿名）跳過片段協議，感謝 Ajay Ramachandran 與社區的片段標注貢獻。
- **[BilibiliSponsorBlock](https://github.com/hanydd/BilibiliSponsorBlock)** —— B 站空降助手片段實例與社區生態參考該專案。

本 fork 在上述基礎上針對長影片選流、播放降級、TV 遙控器適配、介面多語言等問題做了修復與調整，並適配杜比視界及 HDR。平板目前仍可正常使用，影片播放相關改進也同樣適用，但新增的介面與互動（UI/UE）功能不再適配平板。

**安裝要求**：Android 6.0（API 23）及以上裝置。從本專案舊版本覆蓋更新安裝，可保留登入態與播放進度；本包簽名與上游原版不同，若由原版直接覆蓋安裝出現簽名校驗衝突，需先卸載原版。

**安裝包選擇**：
- `armeabi-v7a`（32 位）：老款/常見電視、電視盒子等 32 位裝置。
- `arm64-v8a`（64 位）：現代平板、電視等 64 位裝置；裝置支援 64 位時優先選此包。
- `universal`（通用包）：同時內建 32 位與 64 位 so，無需區分架構直接安裝；包體積大於上述單架構包，不確定裝置架構時選此包。

## 專案說明（源自上游 BiliTVNative）

> 以下內容皆來自上游 [BiliTVNative](https://github.com/Hyper-Beast/BiliTVNative) 專案的說明。

BiliTVNative 是一個面向 Android TV 與 Android 平板的原生 B 站客戶端實驗專案，使用 Kotlin、Jetpack Compose、Compose for TV 和 Media3 建構大螢幕觀看體驗。

專案最初以電視遙控器互動為核心，目前已增加平板觸控介面，並完成一輪漸進式 MVVM 改造。TV 與平板共用 Repository、ViewModel、播放器和業務模型，導覽外殼、影片網格、搜尋入口和播放器控制層則依裝置與輸入方式分別適配，避免兩端互動互相干擾。

專案重點不是做一個極簡外殼，而是在大螢幕裝置上盡量平衡幾個實際問題：播放穩定性、TV 遙控器焦點可控性、平板觸控效率、彈幕效能、首頁視覺質感，以及不同硬體檔位下的流暢度。

直播暫緩，不在目前版本範圍內。

## 截圖

> 目前截圖主要展示 TV / Remote 介面；平板會自動切換為頂部導覽、Touch 網格、系統搜尋輸入和觸控播放器控制層。

<img width="2048" height="1104" alt="image" src="screenshots/screenshot-01.png" />

<img width="2244" height="1216" alt="image" src="screenshots/screenshot-02.png" />

<img width="2238" height="1218" alt="image" src="screenshots/screenshot-03.png" />

<img width="2248" height="1220" alt="image" src="screenshots/screenshot-04.png" />

<img width="2248" height="1212" alt="image" src="screenshots/screenshot-05.png" />

<img width="2242" height="1216" alt="image" src="screenshots/screenshot-06.png" />

<img width="2230" height="1232" alt="image" src="screenshots/screenshot-07.png" />

## 主要功能

- 首頁推薦、熱門、分區與番劇內容流，分區支援向下翻頁繼續載入。
- 關注頁已追蹤 UP 主橫排展示，可進入 UP 主空間頁查看投稿。
- 搜尋：TV 搜尋鍵盤與平板系統輸入框；支援搜尋建議、搜尋歷史、結果排序和分頁。
- 動態、歷史記錄和帳號二維碼登入。
- Media3 點播播放器，支援 DASH 播放、進度保存和返回焦點恢復。
- 預設畫質、解碼器偏好、倍速、彈幕、快進預覽雪碧圖。
- 字節跳動 DanmakuRenderEngine 原生彈幕渲染，避免把高頻彈幕做成 Compose 節點。
- 番劇接入劇集列表與分集播放。
- 空降助手，支援跳過片段提示並在進度條上標出跳過範圍。
- 自動播放下一集、自動播放相關推薦、播放完成後自動退出。
- 播放退出二次確認、應用退出二次確認。
- 應用內更新：設定頁可手動檢查更新，啟動後背景靜默檢查，依裝置架構下載並校驗後安裝。
- Android TV launcher 圖示和 TV 橫幅。

## 多語言

介面支援以下語言，可在 **設定 → 語言** 中切換；未手動選擇時，預設跟隨系統語言：

- 跟隨系統
- 簡體中文
- 繁中（香港）、繁中（台灣）
- English
- 日本語
- Español
- 한국어

切換為簡體、香港繁體或台灣繁體時，會對影片標題、彈幕和 UP 主名稱做簡繁／地區用詞轉換；選擇其他語言時這些內容保持原文顯示。

## TV 與平板支援

應用會綜合裝置型態、TV `uiMode`、觸控螢幕和輸入方式產生 `InteractionProfile`，再選擇 Remote 或 Touch 互動路徑。

TV / Remote 路徑保留：

- 左側電視導覽列、D-pad 確定性焦點移動和跨行捲動。
- 從側欄進入內容區、從播放器返回來源卡片等焦點恢復邏輯。
- TV 專用播放器控制欄、遙控器面板和退出確認。

平板 / Touch 路徑提供：

- 獨立頂部導覽列，不渲染 TV 左側欄。
- 依可用寬度切換 2 / 3 / 4 列的影片網格。
- 觸底分頁、下拉刷新、系統搜尋輸入框和可觸控的歷史／建議／排序介面。
- 播放器單擊顯隱控制、雙擊播放暫停、長按臨時 2 倍速、橫滑快進／後退、左右區域亮度／音量調節、可拖動進度條和觸控側欄面板。

兩端共用同一套資料與業務狀態，不複製推薦、搜尋、動態、歷史或播放請求邏輯；TV 焦點程式碼不會進入 Touch 網格，Touch 手勢和下拉刷新也不會進入 TV 網格。

## 架構與 MVVM

專案採用漸進式 MVVM，而不是為了形式追求「所有狀態都必須進入 ViewModel」。目前邊界如下：

- `RecommendViewModel`、`SearchViewModel`、`DynamicFeedViewModel`、`HistoryFeedViewModel` 負責頁面載入、刷新、分頁、篩選和可恢復的業務狀態。
- `PlaybackSessionViewModel` 透過 `SavedStateHandle` 保存目前 `PlaybackRequest`，Activity 重建後可以恢復播放階段。
- `AppShellNavigationViewModel` 管理應用級目的地、存取狀態和播放來源卡片資訊，冷啟動仍預設進入推薦首頁。
- Repository 負責網路、播放資訊、進度、留言和帳號資料；DataStore 負責設定、階段、搜尋歷史和本地播放進度。
- TV 焦點請求、LazyGrid/LazyColumn 捲動、Touch 手勢、`ExoPlayer`、`PlayerView`、`SurfaceView`、WakeLock 和高頻播放位置仍保留在 UI runtime，因為這些狀態與 Compose/Android 生命週期和真實控制項直接綁定。

這種拆分讓資料邏輯可以獨立測試和跨 TV/平板復用，同時避免把高頻播放器狀態塞進寬 `StateFlow`，導致不必要的大範圍重組。

目前工程沒有引入 Room、Koin 或 Compose Navigation。現階段繼續使用顯式 `AppContainer`、Repository、Flow、DataStore 和輕量 ViewModel；只有出現明確需求時才會評估新增基礎設施。

## UI 與視覺

應用提供 4 種首頁主題：

- 預設粉
- 深黑
- 高級灰
- 藍灰

視覺效能模式分為 3 檔：

- 流暢：面向低設定電視和平板，關閉重動畫、流光、陰影、封面預取和圖片記憶體快取，縮圖使用較低尺寸與 RGB_565。
- 均衡：預設推薦檔，保留主題色、仿玻璃表面、輕縮放、邊框、文字顏色過渡、封面輕提亮和平滑捲動。
- 精緻：手動開啟的高視覺檔，增加更強玻璃氛圍、環境高光、更高質量縮圖、主題色斜向流光、液態玻璃感邊緣、卡片輕微放大和上浮。

Android 13 及以上裝置可以在精緻檔中單獨開啟實驗液態玻璃控制項。開啟後，側邊欄、首頁分區膠囊、影片卡片、設定列和播放器控制面板會使用真實液態玻璃表面；關閉或不支援時自動回落至自繪半透明玻璃、邊框和高光。

首頁主題只作用於首頁、搜尋、動態、歷史、設定、側邊欄和標籤列。播放器繼續使用獨立穩定配色，避免主題化影響播放效能和相容性；播放器控制、面板和彈窗會依視覺效能策略使用液態玻璃或 fallback 表面。

## 播放器體驗

播放器使用系統硬解優先的 Media3 ExoPlayer，並保留 SurfaceView 路徑以優先保證相容性和效能。

播放器 UI 包括：

- 頂部標題、UP、發布時間、播放量、目前時間。
- TV 底部大進度條、控制按鈕、畫質和彈幕狀態，以及平板專用 Touch 控制層。
- 控制層隱藏時的迷你進度條，可在設定中關閉，預設開啟。
- 右側設定、選集、UP 主更多影片、相關推薦面板。
- 畫質、彈幕、倍速子面板，長列表使用捲動而不是壓縮字號。
- 推薦影片和發布者更多影片使用更寬面板和更大封面，播放數、彈幕數、時長貼近首頁卡片展示，避免小時級時長和萬級彈幕數擠在一起。
- 進入播放時由來源卡片封面放大到全螢幕；退出時抓取 `SurfaceView` 目前有效畫面並沿同一 shared key 縮回來源卡片。流暢檔會關閉這組動畫和擷影，直接切換頁面。

彈幕層由原生 DanmakuView 承載，彈幕 XML 解碼和解析放在背景執行緒，應用層不使用固定 delay 驅動彈幕重繪。

## 設定分組

設定頁依使用語義分成三組：

- 播放設定：預設畫質、解碼器、快進預覽、空降助手、退出確認、自動連播、自動推薦、播放完成退出、顯示時間、迷你進度條。
- UI/UX：效果檔位、液態玻璃、首頁主題、切換時自動確認、切換時自動重新整理。
- 系統設定：清理快取、語言、檢查更新。

首頁分區開關獨立顯示在右側，至少保留一個分區。

## 建構

建構環境：

- JDK 17
- Android SDK 36（`compileSdk = 36`，`minSdk = 23`）
- Gradle Wrapper 隨倉庫提供

先設好環境變數：

```powershell
$env:JAVA_HOME = "<JDK 17 路徑>"
$env:ANDROID_HOME = "<Android SDK 路徑>"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
```

Debug 建構：

```powershell
.\gradlew.bat :app:assembleDebug
```

Release 分三檔：單一架構用 `-PtargetAbi` 指定，不指定就是 universal（32 位與 64 位打進同一個包）。

```powershell
# 32 位：TV、老盒子
.\gradlew.bat :app:assembleRelease -PtargetAbi=armeabi-v7a -x lintVitalRelease --console=plain

# 64 位：新電視、平板
.\gradlew.bat :app:assembleRelease -PtargetAbi=arm64-v8a -x lintVitalRelease --console=plain

# universal：不帶 targetAbi
.\gradlew.bat :app:assembleRelease -x lintVitalRelease --console=plain
```

每檔產物都是同一個檔名，打完立刻改名歸檔，否則會被下一檔覆蓋：

```text
%USERPROFILE%\.gradle\bilitv-native-build\app\outputs\apk\release\app-release.apk
```

根目錄可用 `-PbilitvBuildRoot=<目錄>` 改寫。發布命名為 `BiliTVNative-v<版本>-fix-<abi>.apk`，universal 檔寫 `-universal`。

`build-release.bat` 支援上述三檔：不帶參數時依序建構 `armeabi-v7a` 與 `arm64-v8a`，`.\build-release.bat universal` 建構通用包；產物統一複製到 `%USERPROFILE%\.gradle\bilitv-native-build\release-apks\`。

Release 已啟用 R8、資源裁剪、語言資源過濾和保守 Baseline Profile。

## 技術棧

| 名稱 | 用途 | 連結 |
| --- | --- | --- |
| Kotlin | 主要開發語言 | https://kotlinlang.org/ |
| Gradle / Android Gradle Plugin | 建構系統 | https://gradle.org/ |
| AndroidX / Jetpack | Activity、Lifecycle、ViewModel、SavedStateHandle、DataStore 等 | https://developer.android.com/jetpack/androidx |
| Jetpack Compose | 宣告式 UI | https://developer.android.com/develop/ui/compose |
| Compose for TV | TV UI 和遙控器焦點基礎能力 | https://developer.android.com/develop/ui/compose/tv |
| Media3 | ExoPlayer 播放器和 DASH 播放 | https://developer.android.com/media/media3 |
| OkHttp | HTTP、WebSocket、播放資料來源請求 | https://square.github.io/okhttp/ |
| Coil | 圖片載入 | https://coil-kt.github.io/coil/ |
| Kotlin Coroutines | 非同步任務 | https://github.com/Kotlin/kotlinx.coroutines |
| kotlinx.serialization | JSON 解析 | https://github.com/Kotlin/kotlinx.serialization |
| DanmakuRenderEngine | 原生彈幕渲染 | https://github.com/bytedance/DanmakuRenderEngine |
| OpenCC4J | 簡繁轉換 | https://github.com/houbb/opencc4j |
| AndroidLiquidGlass / Backdrop | Android 13+ 實驗液態玻璃控制項 | https://github.com/Kyant0/AndroidLiquidGlass |
| ZXing | 二維碼生成 | https://github.com/zxing/zxing |

第三方庫遵循其各自授權條款。

## 開發說明

本項目全部由 AI 輔助完成。根目錄文件用於保留上下文和約束：

- `AGENTS.md`：開發約束和專案規則。
- `DEVELOPMENT_PLAN.md`：產品、架構和技術路線。
- `DEVELOPMENT_PROGRESS.md`：階段進度和歷史決策。

繼續開發時建議依小步修改、編譯、安裝、實機驗證的節奏推進，不要一次性重寫大模組。播放器、彈幕、TV 焦點、平板 Touch 手勢和液態玻璃開關尤其需要同時考慮效能檔位與雙端隔離。

## 免責聲明

本項目不是嗶哩嗶哩官方項目，也不與嗶哩嗶哩存在任何官方關聯。

項目只作為個人學習、研究和自用客戶端實作參考。使用者需要自行承擔帳號、介面、播放相容性和後續維護風險。

## License

本項目代碼使用 MIT License。詳見 [LICENSE](LICENSE)。
