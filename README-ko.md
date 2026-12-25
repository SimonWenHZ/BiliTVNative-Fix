# BiliTVNative-fix

**语言 / Language:**
[简体中文](README.md) · [繁體中文](README-zh-TW.md) · [English](README-en.md) · [日本語](README-ja.md) · [Español](README-es.md) · [한국어](README-ko.md)

**출처 및 크레딧:**
- **[BiliTVNative](https://github.com/Hyper-Beast/BiliTVNative)** — 원작자 [Hyper-Beast](https://github.com/Hyper-Beast) (kirin). 본 프로젝트의 UI 로직과 플레이어 경험은 모두 이 프로젝트에서 비롯되었습니다.
- **[MyTVB](https://github.com/qianxuntudou-ops/MyTVB)** — 원작자 [qianxuntudou-ops](https://github.com/qianxuntudou-ops). 인터페이스 수정 방안(WBI 서명, TV appkey, playurl 전체 등급, buvid 위험 제어 등)은 이 프로젝트에서 가져왔습니다.
- **[SponsorBlock](https://github.com/ajayyy/SponsorBlock)** — 스킵 구간 어시스턴트는 그 hashID(k-익명) 구간 스킵 프로토콜을 호환합니다. Ajay Ramachandran과 커뮤니티의 구간 표 기여에 감사드립니다.
- **[BilibiliSponsorBlock](https://github.com/hanydd/BilibiliSponsorBlock)** — Bilibili 스킵 구간 인스턴스와 커뮤니티 생태는 이 프로젝트를 참고했습니다.

이 포크는 위를 바탕으로 긴 영상 스트림 선택, 재생 다운그레이드, TV 리모컨 적응, UI 다국어 등의 수정과 조정을 더했으며, Dolby Vision과 HDR도 지원합니다. 태블릿에서도 계속 사용할 수 있으며, 재생 관련 개선 사항도 그대로 적용됩니다. 다만 새로 추가되는 UI/UE(화면과 조작) 기능은 태블릿에 더 이상 맞지 않습니다.

**설치 요구 사항:** Android 6.0(API 23) 이상. 이 프로젝트의 이전 버전 위에 덮어쓰기 업데이트 설치 시 로그인 상태와 재생 진행률이 유지됩니다. 이 패키지는 업스트림 원본과 서명이 다르므로 원본 위에 설치하여 서명 충돌이 발생하면 원본을 먼저 삭제해 주세요.

**설치 패키지 선택:**
- `armeabi-v7a`(32비트): 구형/일반 TV, TV 박스 등 32비트 기기용.
- `arm64-v8a`(64비트): 최신 태블릿, TV 등 64비트 기기용. 64비트를 지원하면 이 패키지를 우선 선택하세요.
- `universal`(범용 패키지): 32비트와 64비트 so를 모두 내장하여 아키텍처 구분 없이 바로 설치 가능. 위 ABI별 패키지보다 용량이 크며, 기기 아키텍처를 모를 때 선택하세요.

## 프로젝트 설명(업스트림 BiliTVNative에서)

> 다음 내용은 업스트림 [BiliTVNative](https://github.com/Hyper-Beast/BiliTVNative) 프로젝트의 설명을 옮겨 왔습니다.

BiliTVNative은 Android TV와 Android 태블릿을 위한 네이티브 Bilibili 클라이언트 실험 프로젝트로, Kotlin, Jetpack Compose, Compose for TV, Media3로 대화면 시청 환경을 구축합니다.

처음에는 TV 리모컨 조작을 중심으로 시작했으며, 현재는 태블릿 터치 인터페이스를 추가하고 점진적 MVVM 리팩터링을 한 차례 마쳤습니다. TV와 태블릿은 Repository, ViewModel, 플레이어, 비즈니스 모델을 공유하며, 내비게이션 셸, 영상 그리드, 검색 진입점, 플레이어 제어 계층은 기기와 입력 방식에 따라 따로 적용되어 두 상호작용 방식이 서로 간섭하지 않도록 합니다.

단순한 껍데기를 만드는 것이 아니라, 대화면 기기에서 재생 안정성, TV 리모컨 포커스 제어, 태블릿 터치 효율, danmaku 성능, 홈 화면 시각적 품질, 하드웨어 단계별 부드러움을 균형 있게 맞추는 데 중점을 둡니다.

라이브 방송은 보류하며 현재 버전 범위 밖입니다.

## 스크린샷

> 스크린샷은 주로 TV / Remote 인터페이스를 보여줍니다. 태블릿에서는 상단 내비게이션, Touch 그리드, 시스템 검색 입력, 터치 플레이어 제어 계층으로 자동 전환됩니다.

<img width="2048" height="1104" alt="image" src="screenshots/screenshot-01.png" />

<img width="2244" height="1216" alt="image" src="screenshots/screenshot-02.png" />

<img width="2238" height="1218" alt="image" src="screenshots/screenshot-03.png" />

<img width="2248" height="1220" alt="image" src="screenshots/screenshot-04.png" />

<img width="2248" height="1212" alt="image" src="screenshots/screenshot-05.png" />

<img width="2242" height="1216" alt="image" src="screenshots/screenshot-06.png" />

<img width="2230" height="1232" alt="image" src="screenshots/screenshot-07.png" />

## 주요 기능

- 홈 추천, 인기, 분야, 애니메이션 콘텐츠 피드. 분야는 아래로 스크롤해 다음 페이지를 계속 불러올 수 있습니다.
- 팔로우 페이지: 팔로우한 UP 크리에이터를 가로로 나열하며, 크리에이터 공간 페이지에 들어가 업로드를 확인할 수 있습니다.
- 검색: TV 화면 키보드와 태블릿 시스템 입력창. 검색 제안, 기록, 결과 정렬, 페이지네이션을 지원합니다.
- 동적, 시청 기록, 계정 QR 코드 로그인.
- Media3 온디맨드 플레이어. DASH 재생, 진행률 저장, 돌아올 때 포커스 복원을 지원합니다.
- 기본 화질, 디코더 설정, 재생 속도, danmaku, 빨리감기 미리보기 스프라이트 시트.
- 바이트댄스 DanmakuRenderEngine 기본 danmaku 렌더링. 고빈도 danmaku를 Compose 노드로 만들지 않도록 합니다.
- 애니메이션: 회차 목록과 에피소드별 재생을 지원합니다.
- 스폰서 스킵: 건너뛸 구간 알림과 진행 표시줄에 구간 범위 표시.
- 다음 에피소드 자동 재생, 관련 추천 자동 재생, 재생 완료 후 자동 종료.
- 재생 종료 및 앱 종료 이중 확인.
- 앱 내 업데이트: 설정에서 수동으로 업데이트 확인 가능. 시작 후 백그라운드에서 조용히 확인하며, 기기 아키텍처에 맞는 패키지를 내려받아 검증 후 설치합니다.
- Android TV 런처 아이콘과 TV 배너.

## 다국어

다음 언어를 지원하며 **설정 → 언어**에서 전환할 수 있습니다. 수동으로 선택하지 않은 경우 기본적으로 시스템 언어를 따릅니다.

- 시스템 따르기
- 简体中文
- 繁中（香港）、繁中（台湾）
- English
- 日本語
- Español
- 한국어

간체 중문, 홍콩 번체, 대만 번체로 전환하면 영상 제목, danmaku, 크리에이터 이름을 간체/번체 및 지역 표현으로 변환합니다. 다른 언어로 선택하면 해당 콘텐츠를 원문 그대로 표시합니다.

## TV와 태블릿 지원

앱은 기기 형태, TV `uiMode`, 터치스크린, 입력 방식을 종합해 `InteractionProfile`을 만든 뒤 Remote 또는 Touch 상호작용 경로를 선택합니다.

TV / Remote 경로에는 다음을 유지합니다.

- 좌측 TV 내비게이션 바, D-pad 기반 확정적 포커스 이동, 행을 넘는 스크롤.
- 사이드바에서 콘텐츠 영역 진입, 플레이어에서 원래 카드로 돌아올 때 포커스 복원 로직.
- TV 전용 플레이어 제어 바, 리모컨 패널, 종료 확인.

태블릿 / Touch 경로는 다음을 제공합니다.

- TV 사이드바를 렌더링하지 않는 독립 상단 내비게이션 바.
- 사용 가능한 너비에 따라 2 / 3 / 4 열로 전환되는 영상 그리드.
- 하단 페이지네이션, 당겨서 새로고침, 시스템 검색 입력, 터치 가능한 기록/제안/정렬 화면.
- 탭으로 제어 표시 전환, 더블탭 재생/일시정지, 길게 눌러 임시 2배속, 가로 스와이프 탐색, 좌우 영역 밝기/음량 조절, 드래그 가능한 진행 표시줄, 터치 사이드 패널.

양쪽은 동일한 데이터와 비즈니스 상태를 공유하며 추천, 검색, 동적, 기록, 재생 요청 로직을 중복하지 않습니다. TV 포커스 코드는 Touch 그리드에 들어가지 않고, Touch 제스처와 당겨서 새로고침도 TV 그리드에 들어가지 않습니다.

## 아키텍처와 MVVM

형식적으로 "모든 상태를 ViewModel에 넣는" 방식이 아니라 점진적 MVVM을 사용합니다. 현재 경계는 다음과 같습니다.

- `RecommendViewModel`, `SearchViewModel`, `DynamicFeedViewModel`, `HistoryFeedViewModel`가 페이지 로딩, 새로고침, 페이지네이션, 필터링, 복원 가능한 비즈니스 상태를 담당합니다.
- `PlaybackSessionViewModel`은 `SavedStateHandle`로 현재 `PlaybackRequest`를 저장해 Activity 재생성 후 재생 세션을 복원합니다.
- `AppShellNavigationViewModel`은 앱 내 목적지, 방문 상태, 재생 출처 카드 정보를 관리하며, 콜드 스타트 시 추천 홈을 기본으로 합니다.
- Repository는 네트워크, 재생 정보, 진행률, 댓글, 계정 데이터를 담당하고, DataStore는 설정, 세션, 검색 기록, 로컬 재생 진행률을 담당합니다.
- TV 포커스 요청, LazyGrid/LazyColumn 스크롤, Touch 제스처, `ExoPlayer`, `PlayerView`, `SurfaceView`, WakeLock, 고빈도 재생 위치는 UI runtime에 유지합니다. 해당 상태가 Compose/Android 생명주기와 실제 컨트롤에 직접 묶여 있기 때문입니다.

이 분리로 데이터 로직을 독립 테스트하고 TV/태블릿에서 재사용할 수 있으며, 고빈도 플레이어 상태를 넓은 `StateFlow`에 넣어 불필요한 재구성을 일으키는 일을 피합니다.

현재 Room, Koin, Compose Navigation은 도입하지 않았습니다. 명시적 `AppContainer`, Repository, Flow, DataStore, 경량 ViewModel을 계속 사용하며, 명확한 필요가 생긴 뒤에 새 인프라를 검토합니다.

## UI와 비주얼

홈 테마는 4가지입니다.

- 기본 핑크
- 딥 블랙
- 프리미엄 그레이
- 블루 그레이

시각 성능은 3단계입니다.

- 스무스: 저사양 TV와 태블릿용. 무거운 애니메이션, 글로우, 그림자, 표지 선불러오기, 이미지 메모리 캐시를 끄고 썸네일은 낮은 해상도와 RGB_565를 사용합니다.
- 밸런스: 기본 권장 단계. 테마 컬러, 유리 질감 표면, 가벼운 스케일, 테두리, 글자색 전환, 표지 밝기, 부드러운 스크롤을 유지합니다.
- 리파인드: 수동으로 켜는 고시각 단계. 더 강한 유리 분위기, 환경 하이라이트, 고품질 썸네일, 테마 컬러 사선 글로우, 리퀴드 글래스 가장자리, 카드의 약한 확대와 부상을 추가합니다.

Android 13 이상에서는 리파인드 단계에서 실험용 리퀴드 글래스 컨트롤을 따로 켤 수 있습니다. 켜면 사이드바, 홈 분야 캡슐, 영상 카드, 설정 행, 플레이어 제어 패널이 실제 리퀴드 글래스 표면을 사용하고, 끄거나 지원하지 않으면 자체 그린 반투명 유리, 테두리, 하이라이트로 폴백합니다.

홈 테마는 홈, 검색, 동적, 기록, 설정, 사이드바, 탭에만 적용됩니다. 플레이어는 독립적인 안정 색상을 유지해 테마 적용이 재생 성능과 호환성에 영향을 주지 않도록 합니다. 플레이어 제어, 패널, 다이얼로그는 시각 성능 단계에 따라 리퀴드 글래스 또는 폴백 표면을 사용합니다.

## 플레이어 경험

플레이어는 시스템 하드웨어 디코딩을 우선하는 Media3 ExoPlayer를 사용하며, 호환성과 성능을 위해 SurfaceView 경로도 유지합니다.

플레이어 UI는 다음을 포함합니다.

- 상단 제목, UP 크리에이터, 게시 시간, 조회수, 현재 시간.
- TV 하단 큰 진행 표시줄, 제어 버튼, 화질·danmaku 상태, 그리고 태블릿 전용 Touch 제어 계층.
- 제어 계층 숨김 상태의 미니 진행 표시줄. 설정에서 끌 수 있으며 기본은 켜짐.
- 우측 설정, 회차 선택, UP 크리에이터 더보기 영상, 관련 추천 패널.
- 화질, danmaku, 속도 하위 패널. 긴 목록은 글꼴을 줄이지 않고 스크롤합니다.
- 추천 영상과 크리에이터 더보기 영상은 넓은 패널과 큰 표지를 사용하며, 조회수, danmaku 수, 재생 시간을 홈 카드와 비슷하게 보여줍니다.
- 재생 진입 시 원래 카드 표지에서 전체화면으로 확대하고, 종료 시 `SurfaceView`의 현재 프레임을 가져와 같은 shared key로 원래 카드로 축소합니다. 스무스 단계에서는 이 애니메이션과 프레임 캡처를 끄고 바로 페이지를 전환합니다.

danmaku 레이어는 기본 DanmakuView가 담당하며, danmaku XML 디코딩과 파싱은 백그라운드 스레드에서 처리합니다. 앱 계층은 고정 딜레이로 danmaku 재그리기를 구동하지 않습니다.

## 설정 그룹

설정 페이지는 사용 의미에 따라 세 그룹으로 나뉩니다.

- 재생 설정: 기본 화질, 디코더, 빨리감기 미리보기, 스폰서 스킵, 종료 확인, 자동 연속 재생, 자동 추천, 재생 완료 종료, 시간 표시, 미니 진행 표시줄.
- UI/UX: 효과 단계, 리퀴드 글래스, 홈 테마, 전환 시 자동 확인, 전환 시 자동 새로고침.
- 시스템 설정: 캐시 삭제, 언어, 업데이트 확인.

홈 분야 전환은 우측에 독립해 표시하며, 최소 한 분야는 유지합니다.

## 빌드

빌드 환경:

- JDK 17
- Android SDK 36 (`compileSdk = 36`, `minSdk = 23`)
- Gradle Wrapper는 저장소에 포함

먼저 환경 변수를 설정합니다.

```powershell
$env:JAVA_HOME = "<JDK 17 경로>"
$env:ANDROID_HOME = "<Android SDK 경로>"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
```

Debug 빌드:

```powershell
.\gradlew.bat :app:assembleDebug
```

Release는 세 가지입니다. 단일 ABI는 `-PtargetAbi`로 지정하고, 지정하지 않으면 universal(32비트와 64비트를 한 패키지에 포함)입니다.

```powershell
# 32비트: TV, 구형 박스
.\gradlew.bat :app:assembleRelease -PtargetAbi=armeabi-v7a -x lintVitalRelease --console=plain

# 64비트: 최신 TV, 태블릿
.\gradlew.bat :app:assembleRelease -PtargetAbi=arm64-v8a -x lintVitalRelease --console=plain

# universal: targetAbi 없음
.\gradlew.bat :app:assembleRelease -x lintVitalRelease --console=plain
```

모든 빌드의 출력 파일명이 같으므로, 빌드 직후 이름을 바꿔 보관해야 합니다(다음 빌드가 덮어씁니다).

```text
%USERPROFILE%\.gradle\bilitv-native-build\app\outputs\apk\release\app-release.apk
```

루트 디렉터리는 `-PbilitvBuildRoot=<디렉터리>`로 바꿀 수 있습니다. 배포 파일명은 `BiliTVNative-v<버전>-fix-<abi>.apk`이며, universal은 `-universal`을 붙입니다.

`build-release.bat`은 위 세 가지를 모두 지원합니다. 인수가 없으면 `armeabi-v7a` → `arm64-v8a` 순서로 빌드하고, `.\build-release.bat universal`은 universal 패키지를 빌드합니다. APK는 모두 `%USERPROFILE%\.gradle\bilitv-native-build\release-apks\`로 복사됩니다.

Release에서는 R8, 리소스 축소, 언어 리소스 필터, 보수적인 Baseline Profile을 활성화합니다.

## 기술 스택

| 이름 | 용도 | 링크 |
| --- | --- | --- |
| Kotlin | 주요 개발 언어 | https://kotlinlang.org/ |
| Gradle / Android Gradle Plugin | 빌드 시스템 | https://gradle.org/ |
| AndroidX / Jetpack | Activity, Lifecycle, ViewModel, SavedStateHandle, DataStore 등 | https://developer.android.com/jetpack/androidx |
| Jetpack Compose | 선언형 UI | https://developer.android.com/develop/ui/compose |
| Compose for TV | TV UI와 리모컨 포커스 기초 | https://developer.android.com/develop/ui/compose/tv |
| Media3 | ExoPlayer와 DASH 재생 | https://developer.android.com/media/media3 |
| OkHttp | HTTP, WebSocket, 재생 데이터 소스 요청 | https://square.github.io/okhttp/ |
| Coil | 이미지 로딩 | https://coil-kt.github.io/coil/ |
| Kotlin Coroutines | 비동기 작업 | https://github.com/Kotlin/kotlinx.coroutines |
| kotlinx.serialization | JSON 파싱 | https://github.com/Kotlin/kotlinx.serialization |
| DanmakuRenderEngine | 기본 danmaku 렌더링 | https://github.com/bytedance/DanmakuRenderEngine |
| OpenCC4J | 간체/번체 변환 | https://github.com/houbb/opencc4j |
| AndroidLiquidGlass / Backdrop | Android 13+ 실험용 리퀴드 글래스 컨트롤 | https://github.com/Kyant0/AndroidLiquidGlass |
| ZXing | QR 코드 생성 | https://github.com/zxing/zxing |

서드파티 라이브러리는 각 라이선스를 따릅니다.

## 개발 메모

이 프로젝트는 전부 AI 보조로 완성되었습니다. 루트 문서는 문맥과 제약을 보관하기 위한 것입니다.

- `AGENTS.md`: 개발 제약과 프로젝트 규칙.
- `DEVELOPMENT_PLAN.md`: 제품, 아키텍처, 기술 로드맵.
- `DEVELOPMENT_PROGRESS.md`: 단계별 진행과 과거 판단.

개발은 큰 모듈을 한 번에 다시 쓰지 말고 작게 수정·빌드·설치·실기 검증의 리듬으로 진행하는 것을 권장합니다. 플레이어, danmaku, TV 포커스, 태블릿 Touch 제스처, 리퀴드 글래스 전환은 성능 단계와 양단 격리를 함께 고려해야 합니다.

## 면책 조항

이 프로젝트는 Bilibili 공식 프로젝트가 아니며, Bilibili와 공식적으로 관련되지 않았습니다.

개인 학습, 연구, 자가 사용 클라이언트 구현 참고용으로만 제공합니다. 계정, API, 재생 호환성, 이후 유지보수 위험은 사용자 본인이 부담합니다.

## License

이 프로젝트 코드는 MIT License로 공개됩니다. 자세한 내용은 [LICENSE](LICENSE)를 참고하세요.
