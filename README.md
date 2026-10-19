# BiliTVNative

项目定位是 Android TV 原生客户端，使用 Kotlin、Jetpack Compose、Compose for TV 和 Media3 构建以遥控器为主的大屏观看体验。

生产入口固定走 TV / Remote 交互路径：导航、内容浏览、搜索、播放器和返回恢复都按十英尺观看距离与 D-pad 设计。共享 Repository、ViewModel、播放器和业务模型继续保持清晰边界，但不再把平板或手机 UI 作为当前产品目标。

项目重点不是堆叠装饰，而是在真实大屏设备上平衡播放稳定性、确定性焦点、弹幕性能，以及不同硬件档位下的启动和滚动流畅度。

直播、热门、排行榜、收藏夹和稍后再看已接入真实接口；云视听投屏、直播弹幕、字幕轨道和关注/个人专属内容按后续阶段接入，当前不使用假数据冒充完成。

## UI 与交互

UI / UX 以 [ATV-Bilibili-demo](https://github.com/yichengchen/ATV-Bilibili-demo) 为参考，具体基线见 [design.md](design.md)，实际验收状态见 [DEVELOPMENT_PROGRESS.md](DEVELOPMENT_PROGRESS.md)。

- 左侧导航栏：账号、搜索、推荐、热门、排行榜、关注、历史、我的，底部为设置；聚焦停留后切换，返回键先回到导航栏。
- 深色中性画布、三列 16:9 封面，标题与作者放在封面下；页内子分类统一用胶囊标签；单一强调色只标记进度、直播和当前项；保留三档视觉性能设置。
- 点播卡片先进入详情：真实简介、作者、封面、播放动作、点赞/投币/收藏/关注确认面板、分集和相关推荐；播放返回详情，再返回来源卡片。
- “我的”聚合追番追剧、关注 UP、稍后再看、收藏、每周必看和直播；设置是独立页面。
- 搜索框可打开当前系统输入法，保留 TV 字母键盘、拼音联想候选、历史、排序和分页；输入停顿后自动更新视频/番剧/影视/用户分组，可进入用户投稿和番剧剧集；账户使用二维码登录，退出登录需确认。
- Media3 点播与独立直播播放、原生弹幕、空降助手、播放进度和自动连播复用既有能力。
- 生产入口固定为 Android TV / Remote。播放器 `SurfaceView` 独立渲染，不参与裁切、缩放、采样或共享元素转场。

## 架构与 MVVM

项目采用渐进式 MVVM，而不是为了形式追求“所有状态都必须进入 ViewModel”。当前边界如下：

- `RecommendViewModel`、`RankingViewModel`、`LiveViewModel`、`FavoriteViewModel`、`WatchLaterViewModel`、`SearchViewModel`、`DynamicFeedViewModel`、`HistoryFeedViewModel` 负责页面加载、刷新、分页、筛选和可恢复的业务状态。
- `PlaybackSessionViewModel` 通过 `SavedStateHandle` 保存当前 `PlaybackRequest`，Activity 重建后可以恢复播放会话。
- `AppShellNavigationViewModel` 管理应用级目的地、访问状态和详情返回栈，冷启动仍默认进入推荐主页。
- Repository 负责网络、播放信息、进度、评论和账号数据；DataStore 负责设置、会话、搜索历史和本地播放进度。
- TV 焦点请求、LazyGrid/LazyColumn 滚动、`ExoPlayer`、`PlayerView`、`SurfaceView`、WakeLock 和高频播放位置仍保留在 UI runtime，因为这些状态与 Compose/Android 生命周期和真实控件直接绑定。

这种拆分让数据逻辑可以独立测试并保持业务层清晰，同时避免把高频播放器状态塞进宽 `StateFlow`，导致不必要的大范围重组。

当前工程没有引入 Room、Koin 或 Compose Navigation。现阶段继续使用显式 `AppContainer`、Repository、Flow、DataStore 和轻量 ViewModel；只有出现明确需求时才会评估新增基础设施。

## 播放器体验

播放器使用系统硬解优先的 Media3 ExoPlayer，并保留 SurfaceView 路径以优先保证兼容性和性能。

播放器 UI 包括：

- 底部作者、标题、元数据、进度和时间。
- TV 底部大进度条、控制按钮、画质和弹幕状态，以及独立的播放器遥控器控制层。
- 控制层隐藏时不显示应用自绘时钟或迷你进度条；时间只随控制层出现。
- 右侧播放设置/选集浮层、底部相关视频抽屉和紧凑互动浮层；UP 入口打开完整个人页，返回恢复播放状态；互动提供关注、点赞、收藏。评论侧面板按需加载热门评论，支持全文、图片、回复及返回焦点。
- 画质、弹幕、倍速子面板，长列表使用滚动而不是压缩字号。
- 推荐视频和发布者更多视频使用更宽面板和更大封面，播放数、弹幕数、时长贴近主页卡片展示，避免小时级时长和万级弹幕数挤在一起。
- 播放期间释放浏览与详情 Composable；导航条目保留详情数据，返回复用详情、评论和相关推荐，再逐级回到来源列表。
- 播放器复用已有详情数据，重复打开评论与相关面板不重拉；切画质重新获取播放地址，保存恢复进度不会触发重载。UP、关注 UP、追番追剧和每周必看保留页面列表，在再次显示或回到前台时检查一小时刷新；关系状态仍按需查询。

弹幕层由原生 DanmakuView 承载，弹幕 XML 解码和解析放在后台线程，应用层不使用固定 delay 驱动弹幕重绘。

## 浏览页面

默认顶部导航为推荐、热门、排行榜、关注、历史、我的、搜索；收藏、追番追剧、关注 UP、稍后再看、每周必看、直播可从“我的”进入，也可加入顶部导航。已有自定义导航保留原排列。

视频与番剧共用详情页面，提供作者空间、完整简介、分集/合集、评论及嵌套回复。搜索包含视频、番剧、影视、用户和直播；UP 空间提供投稿排序和关注/封锁操作。推荐与关注统一使用封面网格，选择视频后进入详情页，不自动预览。多账号切换不在当前范围内。

## 设置分组

设置页在“我的”右侧使用单列短行，选项打开选择面板后确认保存；按使用语义分成三组：

- 播放设置：默认画质、解码器、快进预览、空降助手、退出确认、自动连播、自动推荐、播放完成退出、显示时间。
- UI/UX：自定义导航栏、效果档位、切换时自动刷新。
- 系统设置：清理缓存、语言。

关于页为不可点击、不可聚焦的展示面板。TV 主导航可排序，并在导航栏与“我的”之间移动页面；保留 3–8 项且必须包含“我的”。

## 构建

构建环境：

- JDK 17
- Android SDK 36
- Android 6.0（API 23）及以上设备

Debug 构建：

```powershell
.\gradlew.bat :app:assembleDebug
```

同时构建 TV 设备常用的 `armeabi-v7a` 和现代电视设备常用的 `arm64-v8a` Release：

```powershell
.\build-release.bat
```

只构建单个 ABI：

```powershell
.\build-release.bat armeabi-v7a
.\build-release.bat arm64-v8a
```

Release APK 会保存在：

```text
%USERPROFILE%\.gradle\bilitv-native-build\release-apks\
```

对应文件名为 `BiliTVNative-armeabi-v7a-release.apk` 和 `BiliTVNative-arm64-v8a-release.apk`。Release 已启用 R8、资源裁剪、语言资源过滤和保守 Baseline Profile。

## 技术栈

| 名称 | 用途 | 链接 |
| --- | --- | --- |
| Kotlin | 主要开发语言 | https://kotlinlang.org/ |
| Gradle / Android Gradle Plugin | 构建系统 | https://gradle.org/ |
| AndroidX / Jetpack | Activity、Lifecycle、ViewModel、SavedStateHandle、DataStore 等 | https://developer.android.com/jetpack/androidx |
| Jetpack Compose | 声明式 UI | https://developer.android.com/develop/ui/compose |
| Compose for TV | TV UI 和遥控器焦点基础能力 | https://developer.android.com/develop/ui/compose/tv |
| Media3 | ExoPlayer 播放器和 DASH 播放 | https://developer.android.com/media/media3 |
| OkHttp | HTTP、WebSocket、播放数据源请求 | https://square.github.io/okhttp/ |
| Coil | 图片加载 | https://coil-kt.github.io/coil/ |
| Kotlin Coroutines | 异步任务 | https://github.com/Kotlin/kotlinx.coroutines |
| kotlinx.serialization | JSON 解析 | https://github.com/Kotlin/kotlinx.serialization |
| DanmakuRenderEngine | 原生弹幕渲染 | https://github.com/bytedance/DanmakuRenderEngine |
| OpenCC4J | 简繁转换 | https://github.com/houbb/opencc4j |
| ZXing | 二维码生成 | https://github.com/zxing/zxing |

第三方库遵循其各自许可证。

## 开发说明

根目录文档用于保留上下文和约束：

- `AGENTS.md`：开发约束和项目规则。
- `DEVELOPMENT_PLAN.md`：产品、架构和技术路线。
- `DEVELOPMENT_PROGRESS.md`：阶段进度和历史决策。

继续开发时建议按小步修改、编译、安装、实机验证的节奏推进，不要一次性重写大模块。播放器、弹幕、TV 焦点和性能档位尤其需要在真实电视设备上验证。

## 免责声明

本项目不是哔哩哔哩官方项目，也不与哔哩哔哩存在任何官方关联。

项目只作为个人学习、研究和自用客户端实现参考。使用者需要自行承担账号、接口、播放兼容性和后续维护风险。

## License

本项目代码使用 MIT License。详见 [LICENSE](LICENSE)。
