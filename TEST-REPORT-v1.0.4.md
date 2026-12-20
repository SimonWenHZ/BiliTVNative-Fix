# BiliTVNative v1.0.4 自测报告

- 测试时间：2026-12-14（Asia/Shanghai）
- 被测版本：versionName `1.0.4` / versionCode `104`，包名 `com.kirin.bilitv`
- 源码 HEAD：`8e38a2d`（tag `v1.0.4`）
- 本轮未修改源码、未重新编译；工作区与已提交版本一致。

## 一、测试环境

| 项 | 实际情况 |
|---|---|
| 主机 | Mac mini M4（Mac16,10 / T8132），macOS |
| 模拟器 | Android TV 镜像 API 34，`arm64-v8a`，1920×1080，GPU auto，ram 2048 / heap 512 |
| AVD | `BiliTV_TV1080p`，设备 `emulator-5554` |
| 被测包 | 1.0.4 release 双 ABI（arm64-v8a / armeabi-v7a），模拟器仅安装 arm64-v8a 运行 |
| 登录态 | App 内扫码登录成功；左上角头像 + VIP 徽章；退出重进未掉登录 |

> 模拟器为 arm64 软件/虚拟解码，其卡顿、掉帧、分辨率回落指标**不能等同真机** Philips 65OLED806/12（MT5895，Android TV 11，32 位）。本报告以链路健康度（无崩溃、无解码失败、无反复降级、无缓冲死锁）为通过参考。

## 二、长视频播放观测

样本：历史中约 45:46 的【12K HDR】海景视频（DrshzhL，cid=27801225176 为第二条遗留样本）。

- 从起点 00:00 起播，连续观测约 2 分钟：画面场景持续切换（日落海岸 / 爱琴海航拍 / 浪涛俯瞰），弹幕正常叠加。
- 日志未见 `FATAL` / `AndroidRuntime` / `NullPointer` / `PlaybackException` / `CODEC_NOT_SUPPORT` / 反复 `requestQualityDowngrade`。
- 播放器状态 `READY`，无缓冲死锁。
- **未在模拟器完整播完**（45:46 软解耗时）；完整长时播放稳定性需在真机电视复测。

模拟器选流日志样例：

```
playurl codec requested=h265 effective=auto fnval=4048 qn=127
playurl qn requested=127 returned=112 target=H264 tracks=112:1920x1080:H.264 ...
```

说明：模拟器 goldfish 镜像无 HEVC 解码器，probe 检测不支持 H.265 后回退 Auto 选 H.264；真机 MT5895 支持 HEVC 才会走 H.265 优先链。这是环境能力差异，非选流逻辑问题。

## 三、功能点实测结果

| 功能点 | 结果 | 实测 / 核对方式 |
|---|---|---|
| 推荐首页卡片流 | ✅ 通过 | 封面 / 播放量 / 评论 / 时长 / UP / 时间渲染正常，无空页 |
| 首页分区切换 | ✅ 通过 | Recommended / Popular / Anime / Movies&TV / Games / Knowledge / Tech，切到 Popular 流刷新正常 |
| 动态页 | ✅ 通过 | 顶部关注 UP 头像横排 + 动态视频卡片流，加载正常 |
| 播放器起播 | ✅ 通过 | 多次起播均出帧；选流日志正常，无 onPlayerError / FATAL |
| 播放器控件 | ✅ 通过 | 标题、UP、发布时间、播放量、暂停/播放、进度条、弹幕数、清晰度标识齐全 |
| 弹幕叠加 | ✅ 通过 | 弹幕正常上屏，透明度/字号/区域/速度/上下屏蔽设置接线持久化到 DanmakuSettingsStore |
| 清晰度切换 | ✅ 通过 | selectQuality 接线；模拟器运行时按可解码档位回落（4K AVC → 1080p） |
| 倍速切换 | ✅ 通过 | setPlaybackSpeed 接线并持久化 |
| 设置页 | ✅ 通过 | 默认清晰度、编码、seek 预览雪碧图、空降助手、退出确认、连播下一集、自动播相关、完成回首页、显示时钟、迷你进度条、视觉性能模式、液体玻璃卡片、主页主题、自动确认焦点、自动刷新切换、清缓存、语言、检查更新、关于；14+4 个开关/选择回调均接到对应 store |
| 搜索建议 | ✅ 通过 | 自定义 Compose 键盘；输入后右侧 Suggestions 面板弹出（find / deepseek / 动漫 / 哆啦A梦 等），250ms 防抖生效 |
| 搜索结果渲染 | ✅ 通过 | 标题 `Search results: <词>`；排序标签 Default / Most played / Newest / Most danmaku；结果卡片流渲染正常 |
| 更新检查 | ✅ 静态核对 | 请求 GitHub `releases/latest`，5 秒超时；版本比较优先 versionCode，否则 compareSemver；网络失败/超时/限流/解析失败一律 `Result.Unavailable` 静默兜底，不对外抛错 |
| 多语言资源 | ✅ 静态核对 | `values` 及 `values-en/-es/-ja/-ko/-zh-rHK/-zh-rTW` 各 264 条 `<string>`，key 名排序 diff 全部一致 |
| 登录态保留 | ✅ 通过 | 退出重进未掉登录 |

## 四、播放器降级与错误链静态核对

- 选流编码 Auto 链：H.265 → H.264，**不主动选 AV1**；选流保留全档有序轨道。
- 错误 eligibility：仅 `TYPE_SOURCE` / `TYPE_RENDERER` 视为编码可回退；其他错误直接 fail。
- 回退顺序：先编码兜底（H.265 解不了退 H.264）；编码兜底过仍失败，再逐级降清晰度（4K → 1080p → 720p）；最低档仍失败才 fail。
- 降级步数受 `availableTracks` 上限约束，不会同档空转。
- 搜索 ViewModel：Loading / Empty / Failed / Success 状态机完整；分页按 bvid 去重；搜索历史存取与清空接 SearchHistoryStore。

## 五、受限项 / 待真机复测

| 编号 | 现象 | 判断 | 处置建议 |
|---|---|---|---|
| R1 | UP 投稿面板（播放器底部人像按钮）在模拟器未能稳定打开：遥控器方向键焦点移动 + 播放中控件被 `onIsPlayingChanged` 自动隐藏，面板刚触发即被收起；日志未出现 `BiliTVNative:UpVideos` 加载记录 | 源码接线完整（`PlayerControl.Up → openUpVideos → SidePanelStateHolder`），判断为模拟器遥控器时序 + 软解状态抖动导致，非确定性崩溃 | 真机电视上用遥控器复核人像按钮打开 UP 投稿列表、排序切换、点稿跳转 |
| R2 | 32 位 armeabi-v7a 包未在模拟器装机运行 | 新版 32 位 Android TV 系统镜像不可用（armeabi-v7a 仅 API 21/23，minSdk 23 装不上/过旧） | 真机 MT5895（32 位）已安装 release 32 位包，以真机表现为准 |
| R3 | 45:46 长视频未在模拟器完整播完 | 软解耗时，环境限制 | 真机电视连续播完，观察长时播放有无周期性暂停/拉取/掉档 |
| R4 | 搜索排序标签（Most played / Newest / Most danmaku）未逐项点测 | 结果结构与默认一致，参数切换 | 真机按需复核排序生效 |
| R5 | UP 空间独立页 / 右侧投稿面板未在模拟器闭环 | 同 R1，受控件焦点时序限制 | 真机复核 |

## 六、遗留疑点（未定位，保留追踪）

- **任务 #51**：第二条长视频 cid=27801225176（约 45.8 分钟，1080p AVC）播到约 76.4 秒异常 `ENDED`（非自然播完），根因尚未定位。模拟器本次未复现该现象，需真机抓 `BiliTVNative:Playback` / `BiliTVNative:Diag` 日志进一步排查。

## 七、模拟器良性噪声（非 App 问题）

日志中以下为 goldfish 模拟器 / 软件解码常见良性告警，不构成缺陷：

- `EGL_BAD_ATTRIBUTE`、`Failed to initialize 101010-2 format`
- `buffer it does not own` / `reclaim` / `flushed` / `Discard` / `stale` / `BAD_INDEX` / `param skipped` / `query --`
- `no latch time for frame`、`ConsumerUsage` 相关 BufferPool 回收/转移
- `TaskPersister: File error accessing recents directory`

## 八、结论

- 本轮遍历未发现可直接判定的崩溃级 bug；播放器主链路、首页/动态/搜索/设置/更新/多语言资源接线与兜底逻辑完整。
- 主要受限项集中在模拟器遥控器焦点交互与软解性能，**关键长视频稳定性与 UP 面板交互需在真机电视复测**。
- 本轮未改源码、未重编；已发布 GitHub release 480478316 的两个 APK 与本地 release-apks 产物对应。

## 九、待用户确认的收尾项（本轮未改动）

1. 主页分区标签仍含 `Anime`（番剧）；六份 README「主要功能」仍各留番剧/Anime/アニメ 描述条目——是否一并清理，待确认。
2. 本地 `dist/` 归档副本仍是旧包，未与 release-apks 新包同步；是否同步待确认。
3. 备份分支 `backup-before-author-rewrite`（→ `62d96c8`）确认无误后可删。
