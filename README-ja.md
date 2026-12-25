# BiliTVNative-fix

**语言 / Language:**
[简体中文](README.md) · [繁體中文](README-zh-TW.md) · [English](README-en.md) · [日本語](README-ja.md) · [Español](README-es.md) · [한국어](README-ko.md)

**出典とクレジット:**
- **[BiliTVNative](https://github.com/Hyper-Beast/BiliTVNative)** — 作者 [Hyper-Beast](https://github.com/Hyper-Beast)（kirin）。本プロジェクトの UI ロジックとプレイヤー体験はすべてこのプロジェクトに由来します。
- **[MyTVB](https://github.com/qianxuntudou-ops/MyTVB)** — 作者 [qianxuntudou-ops](https://github.com/qianxuntudou-ops)。インターフェース修正の方針（WBI 署名、TV appkey、playurl 全档、buvid リスク制御など）をこのプロジェクトから採用しました。
- **[SponsorBlock](https://github.com/ajayyy/SponsorBlock)** — スキップ区間アシスタントはその hashID（k-匿名）スキップ区間プロトコルに互換。Ajay Ramachandran とコミュニティの区間标注に感謝します。
- **[BilibiliSponsorBlock](https://github.com/hanydd/BilibiliSponsorBlock)** — B 站向けスキップ区間インスタンスとコミュニティ生態はこのプロジェクトを参考にしました。

本 fork は上記をもとに、長尺動画のストリーム選択、再生の降段、TV リモコン適応、UI 多言語化などの修正と調整を加え、Dolby Vision と HDR にも対応しました。タブレットでも引き続き利用できます。再生に関する改善はタブレットにも適用されますが、新しく追加される UI/UE（画面と操作性）の機能はタブレットには対応しません。

**動作環境**：Android 6.0（API 23）以上。本プロジェクトの旧バージョンから上書き更新インストールすれば、ログイン状態と再生進捗を保持できます。本パッケージの署名は上流原版と異なるため、原版を上書きして署名検証の衝突がある場合は原版を先にアンインストールしてください。

**インストールパッケージの選択**：
- `armeabi-v7a`（32 ビット）：旧型／一般的なテレビ、TV ボックスなど 32 ビット端末向け。
- `arm64-v8a`（64 ビット）：現代のタブレット、テレビなど 64 ビット端末向け。64 ビット対応ならこちらを優先。
- `universal`（汎用パッケージ）：32 ビットと 64 ビットの so を両方内蔵。アーキテクチャを選ばずそのままインストール可能。上記 ABI 別パッケージよりサイズ大。端末のアーキテクチャが不明な場合に選択。

## プロジェクト説明（上流 BiliTVNative より）

> 以下の内容は上流 [BiliTVNative](https://github.com/Hyper-Beast/BiliTVNative) プロジェクトの説明から引用したものです。

BiliTVNative は Android TV と Android タブレット向けのネイティブな B 站クライアント実験プロジェクトです。Kotlin、Jetpack Compose、Compose for TV、Media3 を使って大画面での視聴体験を構築しています。

もともとテレビリモコン操作を中心に始まり、現在はタブレットのタッチ操作インターフェースを追加し、段階的な MVVM 改造を一通り完了しました。TV とタブレットは Repository、ViewModel、プレイヤー、業務モデルを共有し、ナビゲーションシェル、動画グリッド、検索入口、プレイヤー制御レイヤーはデバイスと入力方式に応じて個別に適応し、両者の操作が干渉しないようにしています。

最小限のシェルを作ることではなく、大画面デバイスで再生安定性、TV リモコンのフォーカス制御、タブレットのタッチ効率、弾幕性能、ホーム画面の質感、ハードウェア構成ごとの滑らかさをバランスよく両立することを重視しています。

ライブ配信は当面見送り、現バージョンの範囲外です。

## スクリーンショット

> スクリーンショットは主に TV / Remote 画面を示しています。タブレットでは自動的にトップナビゲーション、Touch グリッド、システム検索入力、タッチ用プレイヤー制御レイヤーに切り替わります。

<img width="2048" height="1104" alt="image" src="screenshots/screenshot-01.png" />

<img width="2244" height="1216" alt="image" src="screenshots/screenshot-02.png" />

<img width="2238" height="1218" alt="image" src="screenshots/screenshot-03.png" />

<img width="2248" height="1220" alt="image" src="screenshots/screenshot-04.png" />

<img width="2248" height="1212" alt="image" src="screenshots/screenshot-05.png" />

<img width="2242" height="1216" alt="image" src="screenshots/screenshot-06.png" />

<img width="2230" height="1232" alt="image" src="screenshots/screenshot-07.png" />

## 主な機能

- ホームのおすすめ、人気、分区、アニメのコンテンツフィード。分区は下にスクロールして次のページを読み込めます。
- フォローページ：フォロー中の UP 主を横並びで表示し、UP 主のスペースページで投稿を確認できます。
- 検索：TV の画面キーボードとタブレットのシステム入力欄。検索候補、履歴、並べ替え、ページングに対応。
- 動態、再生履歴、アカウント QR コードログイン。
- Media3 オンデマンドプレイヤー。DASH 再生、進捗保存、戻る際のフォーカス復元に対応。
- 既定画質、デコーダ設定、再生速度、弾幕、早送りプレビューのスプライトシート。
- バイトダンス DanmakuRenderEngine によるネイティブ弾幕描画。高頻度の弾幕を Compose ノードにしないようにしています。
- アニメ：エピソードリストと個別エピソード再生に対応。
- スポンサースキップ：スキップ区間の通知と、プログレスバーへの範囲表示。
- 次のエピソード自動再生、関連おすすめの自動再生、再生完了後の自動終了。
- 再生終了・アプリ終了の二重確認。
- アプリ内更新：設定から手動で更新チェック可能。起動後にバックグラウンドで静かにチェックし、アーキテクチャに合ったパッケージをダウンロードし、検証後にインストールします。
- Android TV ランチャーアイコンと TV バナー。

## 多言語

以下の言語に対応しており、**設定 → 言語** で切り替えられます。手動で選択しない場合は、既定でシステム言語に従います。

- システムに従う
- 簡体中文
- 繁中（香港）、繁中（台湾）
- English
- 日本語
- Español
- 한국어

簡体中文・香港繁体・台湾繁体に切り替えた場合、動画タイトル、弾幕、UP 主名を簡体字／繁体字や地域の用語に変換します。その他の言語では元の原文のまま表示します。

## TV とタブレットの対応

アプリはデバイスの形状、TV `uiMode`、タッチスクリーン、入力方式を総合して `InteractionProfile` を生成し、Remote または Touch の操作パスを選択します。

TV / Remote パスには以下を維持しています。

- 左側の TV ナビゲーションバー、D-pad による確定的なフォーカス移動、行をまたぐスクロール。
- サイドバーからコンテンツ領域への移動、プレイヤーから元のカードへ戻る際のフォーカス復元ロジック。
- TV 専用のプレイヤー制御バー、リモコンパネル、終了確認。

タブレット / Touch パスには以下を提供します。

- TV サイドバーを表示しない独立したトップナビゲーションバー。
- 利用可能な幅に応じて 2 / 3 / 4 列に切り替わる動画グリッド。
- 最下部ページング、プルダウン更新、システム検索入力、タッチ可能な履歴／候補／並べ替え画面。
- タップで制御表示切替、ダブルタップで再生／一時停止、長押しで一時 2 倍速、横スワイプでシーク、左右領域で明るさ／音量調整、ドラッグ可能なプログレスバー、タッチサイドパネル。

両者は同じデータと業務状態を共有し、おすすめ・検索・動態・履歴・再生リクエストのロジックを複製しません。TV フォーカスのコードは Touch グリッドに入らず、Touch ジェスチャーとプルダウン更新も TV グリッドに入りません。

## アーキテクチャと MVVM

形式的に「すべての状態を ViewModel に入れる」のではなく、段階的な MVVM を採用しています。現在の境界は以下の通りです。

- `RecommendViewModel`、`SearchViewModel`、`DynamicFeedViewModel`、`HistoryFeedViewModel` がページ読み込み、更新、ページング、絞り込み、復元可能な業務状態を担当します。
- `PlaybackSessionViewModel` は `SavedStateHandle` で現在の `PlaybackRequest` を保存し、Activity 再構築後に再生セッションを復元します。
- `AppShellNavigationViewModel` はアプリ内の目的地、アクセス状態、再生元カード情報を管理し、コールドスタート時はおすすめホームを既定とします。
- Repository はネットワーク、再生情報、進捗、コメント、アカウントデータを担当。DataStore は設定、セッション、検索履歴、ローカル再生進捗を担当します。
- TV フォーカス要求、LazyGrid/LazyColumn スクロール、Touch ジェスチャー、`ExoPlayer`、`PlayerView`、`SurfaceView`、WakeLock、高頻度の再生位置は UI runtime に残します。これらの状態は Compose/Android ライフサイクルと実コントロールに直接結びついているためです。

この分割によりデータロジックを独立してテストし TV/タブレットで再利用できると同時に、高頻度のプレイヤー状態を幅広の `StateFlow` に詰め込んで不要な再構成を招くことを避けています。

現状では Room、Koin、Compose Navigation は導入していません。明示的な `AppContainer`、Repository、Flow、DataStore、軽量 ViewModel を継続使用し、明確な必要性が出てから新しいインフラを検討します。

## UI とビジュアル

ホームテーマは 4 種類です。

- 既定ピンク
- ディープブラック
- プレミアムグレー
- ブルーグレー

ビジュアル性能は 3 段階です。

- スムーズ：低スペックの TV やタブレット向け。重いアニメーション、光沢、影、カバー先読み、画像メモリキャッシュを無効化し、サムネイルは低解像度と RGB_565 を使用。
- バランス：既定の推奨段。テーマカラー、ガラス風表面、軽いスケール、枠線、文字色遷移、カバーの軽い明るさ、滑らかなスクロールを維持。
- リファインド：手動で有効にする高ビジュアル段。より強いガラス雰囲気、環境ハイライト、高品質サムネイル、テーマカラーの斜めの光、リキッドグラス風の縁、カードの軽い拡大と浮き上がりを追加。

Android 13 以上では、リファインド段で実験的なリキッドグラス制御を個別に有効にできます。有効にするとサイドバー、ホーム分区カプセル、動画カード、設定行、プレイヤー制御パネルが実際のリキッドグラス表面を使用。無効時や非対応時は自己描画の半透明ガラス、枠線、ハイライトにフォールバックします。

ホームテーマはホーム、検索、動態、履歴、設定、サイドバー、タブにのみ適用されます。プレイヤーは独自の安定した配色を維持し、テーマ化による再生性能・互換性への影響を避けます。プレイヤー制御、パネル、ダイアログはビジュアル性能段に応じてリキッドグラスまたはフォールバック表面を使用します。

## プレイヤー体験

プレイヤーはシステムのハードウェアデコードを優先する Media3 ExoPlayer を使用し、互換性と性能を優先するため SurfaceView パスも残しています。

プレイヤー UI には以下が含まれます。

- 上部のタイトル、UP 主、投稿日時、再生回数、現在時刻。
- TV 下部の大きなプログレスバー、制御ボタン、画質・弾幕状態、およびタブレット専用の Touch 制御レイヤー。
- 制御レイヤー非表示時のミニプログレスバー。設定でオフにでき、既定はオン。
- 右側の設定、エピソード選択、UP 主の他動画、関連おすすめパネル。
- 画質、弾幕、速度のサブパネル。長いリストはフォントを縮めずスクロールします。
- おすすめ動画と投稿者の他動画は幅広パネルと大きなカバーを使用し、再生回数、弾幕数、再生時間をホームカードに近い形で表示。
- 再生開始時は元のカードカバーから全画面へ拡大。終了時は `SurfaceView` の現在のフレームを取得し、同じ shared key で元のカードへ縮小して戻ります。スムーズ段ではこのアニメーションとフレームキャプチャを無効にし、直接ページを切り替えます。

弾幕レイヤーはネイティブ DanmakuView が担い、弾幕 XML のデコードと解析はバックグラウンドスレッドで行います。アプリ層は固定ディレイで弾幕再描画を駆動しません。

## 設定グループ

設定ページは意味に応じて 3 グループに分かれています。

- 再生設定：既定画質、デコーダ、早送りプレビュー、スポンサースキップ、終了確認、自動連続再生、自動おすすめ、再生完了終了、時刻表示、ミニプログレスバー。
- UI/UX：効果段、リキッドグラス、ホームテーマ、切替時の自動確認、切替時の自動更新。
- システム設定：キャッシュ消去、言語、更新チェック。

ホーム分区の切替は右側に独立して表示され、少なくとも 1 分区は残します。

## ビルド

ビルド環境：

- JDK 17
- Android SDK 36（`compileSdk = 36`、`minSdk = 23`）
- Gradle Wrapper はリポジトリに同梱

先に環境変数を設定します。

```powershell
$env:JAVA_HOME = "<JDK 17 のパス>"
$env:ANDROID_HOME = "<Android SDK のパス>"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
```

Debug ビルド：

```powershell
.\gradlew.bat :app:assembleDebug
```

Release は三通りです。単一 ABI は `-PtargetAbi` で指定し、指定しない場合は universal（32 ビットと 64 ビットを 1 つのパッケージに同梱）になります。

```powershell
# 32 ビット：TV、旧型ボックス
.\gradlew.bat :app:assembleRelease -PtargetAbi=armeabi-v7a -x lintVitalRelease --console=plain

# 64 ビット：新しいテレビ、タブレット
.\gradlew.bat :app:assembleRelease -PtargetAbi=arm64-v8a -x lintVitalRelease --console=plain

# universal：targetAbi なし
.\gradlew.bat :app:assembleRelease -x lintVitalRelease --console=plain
```

どのビルドも出力ファイル名は同じなので、ビルド直後にリネームして退避してください（次のビルドで上書きされます）。

```text
%USERPROFILE%\.gradle\bilitv-native-build\app\outputs\apk\release\app-release.apk
```

ルートディレクトリは `-PbilitvBuildRoot=<ディレクトリ>` で変更できます。公開時のファイル名は `BiliTVNative-v<バージョン>-fix-<abi>.apk`、universal は `-universal` です。

`build-release.bat` は上記 3 種類に対応しています。引数なしでは `armeabi-v7a` → `arm64-v8a` の順にビルドし、`.\build-release.bat universal` で universal パッケージをビルドします。APK はすべて `%USERPROFILE%\.gradle\bilitv-native-build\release-apks\` にコピーされます。

Release では R8、リソース削減、言語リソースフィルタ、控えめな Baseline Profile を有効にしています。

## 技術スタック

| 名称 | 用途 | リンク |
| --- | --- | --- |
| Kotlin | 主要開発言語 | https://kotlinlang.org/ |
| Gradle / Android Gradle Plugin | ビルドシステム | https://gradle.org/ |
| AndroidX / Jetpack | Activity、Lifecycle、ViewModel、SavedStateHandle、DataStore など | https://developer.android.com/jetpack/androidx |
| Jetpack Compose | 宣言的 UI | https://developer.android.com/develop/ui/compose |
| Compose for TV | TV UI とリモコンフォーカスの基礎 | https://developer.android.com/develop/ui/compose/tv |
| Media3 | ExoPlayer と DASH 再生 | https://developer.android.com/media/media3 |
| OkHttp | HTTP、WebSocket、再生データソースリクエスト | https://square.github.io/okhttp/ |
| Coil | 画像読み込み | https://coil-kt.github.io/coil/ |
| Kotlin Coroutines | 非同期タスク | https://github.com/Kotlin/kotlinx.coroutines |
| kotlinx.serialization | JSON 解析 | https://github.com/Kotlin/kotlinx.serialization |
| DanmakuRenderEngine | ネイティブ弾幕描画 | https://github.com/bytedance/DanmakuRenderEngine |
| OpenCC4J | 簡繁変換 | https://github.com/houbb/opencc4j |
| AndroidLiquidGlass / Backdrop | Android 13+ 実験的リキッドグラス制御 | https://github.com/Kyant0/AndroidLiquidGlass |
| ZXing | QR コード生成 | https://github.com/zxing/zxing |

サードパーティライブラリはそれぞれのライセンスに従います。

## 開発メモ

本プロジェクトはすべて AI 支援で作成されています。ルートのドキュメントはコンテキストと制約を保持するためのものです。

- `AGENTS.md`：開発制約とプロジェクトルール。
- `DEVELOPMENT_PLAN.md`：製品、アーキテクチャ、技術ロードマップ。
- `DEVELOPMENT_PROGRESS.md`：段階の進捗と過去の判断。

開発を進める際は、大きなモジュールを一度に書き直さず、小さく修正・ビルド・インストール・実機検証のリズムを推奨します。プレイヤー、弾幕、TV フォーカス、タブレット Touch ジェスチャー、リキッドグラス切替では、性能段と両端の分離を同時に考慮する必要があります。

## 免責事項

本プロジェクトはビリビリ公式のプロジェクトではなく、ビリビリとの公式な関連はありません。

個人の学習、研究、自用クライアント実装の参考としてのみ提供します。アカウント、API、再生互換性、今後の維持管理のリスクは利用者が自身で負うものとします。

## License

本プロジェクトのコードは MIT License で公開されています。詳細は [LICENSE](LICENSE) を参照してください。
