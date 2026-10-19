# 播放与 TV 浏览 UI 调查（2026-09-30）

本文记录本轮对视频详情页、遥控器焦点、列表滚动、播放错误和历史入口的源码检查，以及与公开 Android TV 项目的对照。实机结果与静态候选分开记录；没有测量的代码观察不作为性能根因。

## 结论

- 当前 Compose lazy 网格可以继续使用。现有代码已有 D-pad 移动、行滚动和返回焦点恢复路径；在没有证明 Compose 网格是主要瓶颈前，不做 RecyclerView 或焦点引擎重写。
- 详情页“作者焦点时标题被滚出”的记录来自旧 APK 截图，不能作为当前版本缺陷。当前源码的空 `BringIntoViewSpec` 是为了阻止默认 TV pivot 的即时预滚动；本轮设备测试已通过详情作者/评论返回、关注页返回焦点、播放器 UP 页和导航回归，因此暂不提出详情滚动改动。
- 当前最确定的性能证据是 Debug 构建有明显额外开销；同一源码、同一历史序列的 Release UI 工作区间和内存都更低。它证明评估卡顿必须使用 Release 对照，但不能单独解释所有用户感知的卡顿。
- `BV1QKaY6FEsp` 的 H.264 qn80 间歇性 `Invalid NAL length` 已捕获到原始错误字节：分片响应中间跳过了连续 640 KiB，完整重取同一 Range 后可以解码。自动恢复沿用现有整源重载路径，只针对这一解析错误尝试一次，保留 CID、画质和播放位置，重新获取签名地址并优先备用 URL。
- 当前默认顶部七项按用户看到的名称是推荐、热门、排行榜、关注、历史、我的、搜索；源码用 `Settings` destination 渲染“我的”，收藏等页面位于“我的”。历史已经是一级入口，不需要为自定义导航再增加重复入口。

## 本项目当前路径

### 焦点、滚动和返回

- [`TvVideoGrid.kt`](../app/src/main/java/com/kirin/bilitv/ui/home/TvVideoGrid.kt) 用 `LazyColumn` 承载行、行内横向列表，并在 `moveFocus` 中处理上下移动、滚动和最终 `requestFocus`。`FocusScrollDelayMs`、`FocusScrollSettleMs` 以及平滑滚动是可测的 UI 工作候选，不是已确认的根因。
- 同一文件的 `TvGridBringIntoViewSpec` 返回 `0f`，源码注释说明目的是阻止 Compose 默认焦点定位先做一次即时预滚动；随后由本项目自己的行滚动路径处理 D-pad 移动。不要把这个空距离实现解释成详情页标题问题。
- [`FavoriteScreen.kt`](../app/src/main/java/com/kirin/bilitv/ui/favorite/FavoriteScreen.kt) 保存视频 key/索引，并在详情返回时保留既有列表恢复路径。当前设备回归已覆盖关注页返回焦点；没有证据支持再引入第二套焦点状态或更换列表实现。
- [`AppShellFocusState.kt`](../app/src/main/java/com/kirin/bilitv/ui/shell/AppShellFocusState.kt) 和各内容页的 `restoreFocusRequestKey` 是应用壳的返回焦点所有者。数据刷新、列表 key 和焦点恢复应继续沿用现有接口，只有新回归失败时才收窄到具体页面排查。

### 详情页当前行为与证据边界

- [`VideoDetailScreen.kt#L172-L204`](../app/src/main/java/com/kirin/bilitv/ui/detail/VideoDetailScreen.kt#L172-L204) 按 `focusTarget` 先定位详情列表，再请求作者、简介、评论、分集、合集或相关推荐焦点。
- [`VideoDetailScreen.kt#L229-L238`](../app/src/main/java/com/kirin/bilitv/ui/detail/VideoDetailScreen.kt#L229-L238) 为详情列表提供空的 `BringIntoViewSpec`，避免默认 TV pivot 对已经可见的播放操作再次预滚动。旧截图与旧 APK 行为不能覆盖当前设备测试结果。
- 当前设备测试已通过作者/评论返回、关注页返回焦点、播放器 UP 页和导航回归；当前 Release 作者焦点截图也显示标题完整可见、作者卡片获得焦点且保留安全边距。后续若再次出现标题或焦点异常，应先保存当前 APK、操作序列和截图，再针对该复现修改。

### 卡顿相关的静态候选

- [`BiliFocusableSurface.kt`](../app/src/main/java/com/kirin/bilitv/ui/focus/BiliFocusableSurface.kt) 在启用对应性能档位时处理焦点缩放、边框、阴影/elevation、上浮和液态玻璃；这是需要 A/B 的绘制候选。
- [`VideoCard.kt`](../app/src/main/java/com/kirin/bilitv/ui/home/VideoCard.kt) 使用 TV Material `Card` 的焦点缩放，并按性能策略请求有尺寸限制的封面；应把卡片焦点动画与图片请求分开测量。
- [`VideoThumbnailPrefetcher.kt`](../app/src/main/java/com/kirin/bilitv/ui/common/VideoThumbnailPrefetcher.kt) 从焦点附近入队有限数量的缩略图请求，默认窗口为 16，实际数量受性能档位限制。它可能增加快速移动时的网络、解码和内存工作，但没有单独 A/B 前不能判定为根因。

## 本轮实机证据与测量边界

### Debug/Release 对照

两个包来自同一源码，冷启动后进入相同历史内容，执行 warm 24 次和测量 24 次 D-pad 序列（`[right3,left3,down,up]` 重复三次，每次 adb 操作间隔约 0.25 秒）。表中的帧统计取有效尾部 120 帧：

| 构建 | `HandleInputStart → SyncQueued` UI 工作（中位数 / P90） | `HandleInputStart → SwapBuffersCompleted` 区间（中位数 / P90） | PSS |
| --- | ---: | ---: | ---: |
| Debug | 5.89 / 8.93 ms | 29.05 / 31.38 ms | 172584 KiB |
| Release | 2.60 / 3.84 ms | 8.54 / 13.59 ms | 133209 KiB |

这些区间证明当前 Debug 包有可避免的运行时开销，不能当作物理显示帧率或 GPU 帧延迟；本机 `gfxinfo` 的 frame completion/GPU 字段仍出现 `Long.MAX_VALUE`，由此计算的 jank 或约 4950ms 指标无效。后续性能判断应以 Release 为基线，并把 UI 工作、主线程采样、内存和图片请求数量分开报告。

### 播放错误与原始字节证据

- 目标为 `BV1QKaY6FEsp` / CID `42250603634`，H.264 `avc1.640033`、1920×1080、qn80。Debug/Release、带 SurfaceView 和无 SurfaceView 均能复现；HTTP/1.1 也出现同类错误，因此没有添加 R8 keep 规则、换渲染 surface 或禁用 HTTP/2。
- 保持 `DataSource.read` 原始读取边界的临时记录捕获了 244.033–249.033 秒分片：Range `127978591–130742232`，预期 2763642 字节，读取 1812824 字节时抛出 NAL 错误。该次请求是 HTTP 206、Content-Range 正确，失败前没有网络异常、重试或续传。
- 错误响应前 1782689 字节与完整重取结果一致；此后对应完整文件偏移额外增加 655360 字节，即中间缺了 640 KiB。缺口起点绝对文件偏移 `129761280` 位于 64 KiB 边界。sample 90 的 NAL 长度读取为 `0xE5997ADB`，已不是合法长度。
- 同一电视、请求头和 Range 从两条 CDN 重新下载，均得到完整 2763642 字节，SHA-256 均为 `c109e3f8e0d590c97303f2bf5055084e948b91b7aa7671a1b5e3c2ac061d7cb7`。完整分片能被 ffmpeg 解码；捕获到的错误分片不能。这确认了解析器输入字节已经损坏，不能仅凭这些证据确定 CDN 内部或整个传输路径的具体故障实现。
- [`PlayerLoadStateHolder.kt`](../app/src/main/java/com/kirin/bilitv/ui/player/PlayerLoadStateHolder.kt) 复用现有 retryRequest 和 load：只对 `ERROR_CODE_PARSING_CONTAINER_MALFORMED` 且原因链含 `ParserException: Invalid NAL length` 自动重载一次。重新获取 playurl，优先已有备用 URL，保留 CID、当前播放位置和画质；新视频、切集、切画质重置尝试次数。同一播放继续失败时显示现有错误与手动重试，不自动循环。
- 没有备用 URL 时仍可重新取签名地址重载一次；不修改 CDN 主机名或签名参数，不降低画质，不新增周期性探测。普通网络、HTTP、解码及其他解析错误保持原有策略。

### 源错误处理对照

| 项目 | 源码处理方式 | 对本次问题的适用边界 |
| --- | --- | --- |
| ATV-Bilibili-demo | 检测停滞、有限切换 CDN、保留位置重新构建播放；[播放插件](https://github.com/yichengchen/ATV-Bilibili-demo/blob/078cfdef4b0ac1f39881491872f0c4af61491054/BilibiliLive/Component/Video/Plugins/BVideoPlayPlugin.swift#L200-L321) | AVPlayer 的停滞策略不能直接等同于 Media3 分片解析恢复 |
| BiliPai | 区分网络与解码错误；CDN 切换、网络重试、AVC 回退分别限次；[恢复策略](https://github.com/ylorn/bilipai/blob/1e4dbc4ea460b5825ebcf8ad43ef51bda4e86e69/app/src/main/java/com/android/purebilibili/feature/video/state/PlayerErrorRecoveryPolicy.kt#L13-L35) | 本次已经是 H.264，AVC 回退无意义 |
| BBTTVV | DataSource 的 open/read IOException 切备用地址；缓冲停滞另有阈值和冷却；[DataSource](https://github.com/609293964/BBTTVV/blob/a316794f5816d637bc37bacc83a63f3473c67b54/app/src/main/java/com/bbttvv/app/core/player/CdnFailoverDataSource.kt#L99-L139)、[停滞策略](https://github.com/609293964/BBTTVV/blob/a316794f5816d637bc37bacc83a63f3473c67b54/app/src/main/java/com/bbttvv/app/feature/video/viewmodel/PlaybackBufferingRecoveryPolicy.kt#L7-L75) | Extractor 已读到字节后抛出的 ParserException 不一定经过 DataSource 的 IOException 捕获路径 |
| newBV | 自动线路模式逐个尝试 CDN，重播时保留位置；解码回退独立处理；[错误入口](https://github.com/Frost819/newBV/blob/0e3afa92923e2014a343ba3848bd828279b7ebfa/app/src/main/kotlin/dev/frost819/newbv/app/viewmodel/player/PlayerViewModel.kt#L182-L200)、[换线路续播](https://github.com/Frost819/newBV/blob/0e3afa92923e2014a343ba3848bd828279b7ebfa/app/src/main/kotlin/dev/frost819/newbv/app/viewmodel/player/PlayerViewModel.kt#L1379-L1392) | 可以借鉴位置保留，但不能证明换 CDN 能消除当前偶发 NAL 错误 |

Media3 1.10.0 的 [`FragmentedMp4Extractor`](https://github.com/androidx/media/blob/1.10.0/libraries/extractor/src/main/java/androidx/media3/extractor/mp4/FragmentedMp4Extractor.java) 在读到非法 NAL 长度时抛解析错误；[`DefaultLoadErrorHandlingPolicy`](https://github.com/androidx/media/blob/1.10.0/libraries/exoplayer/src/main/java/androidx/media3/exoplayer/upstream/DefaultLoadErrorHandlingPolicy.java) 不将 ParserException 当作普通可重试加载失败。仅添加分片级备用线路策略也不足够：[`ChunkSampleStream`](https://github.com/androidx/media/blob/1.10.0/libraries/exoplayer/src/main/java/androidx/media3/exoplayer/source/chunk/ChunkSampleStream.java) 在失败 chunk 已被消费时不能取消该 chunk，`DefaultDashChunkSource` 因而拒绝 location fallback。本次选择一次整源重载，不保留两层恢复机制。

曾验证部分 NAL 前缀读取中断的续传路径；受控 IOException 可以正确续传，不复现非法 NAL。最终真实坏分片没有重试，故 [Media3 Issue #3416](https://github.com/androidx/media/issues/3416) 所述的续传字节不一致不能解释本次捕获结果。临时字节记录与故障注入只用于验证，交付包不保留诊断日志或后台任务。

## 公开项目对照

### 官方 Compose for TV / Compose Foundation

官方 TV 列表文档说明 TV 浏览依赖焦点驱动滚动；从 Compose Foundation 1.7.0 起，标准 `LazyRow`/`LazyColumn` 已具备焦点定位能力，TV 专用 lazy 布局迁移到标准 Foundation 路径。文档把 `BringIntoViewSpec` 定位为调整焦点项目 pivot 的扩展点。[Android Developers：Compose for TV 列表与焦点滚动](https://developer.android.com/training/tv/playback/compose/lists?hl=en)

官方焦点恢复文档建议：Lazy 列表可作为焦点组使用；普通 `Row`/`Column` 需要组合 `focusGroup()` 与 `focusRestorer()`，恢复失败时可提供 fallback `FocusRequester`。[Android Developers：Focus restoration](https://developer.android.com/develop/ui/compose/touch-input/focus/focus-restoration) AndroidX 实现会保存被聚焦子节点的 composite key，并在重新进入时尝试恢复；见 [`FocusRestorer.kt`](https://github.com/androidx/androidx/blob/androidx-main/compose/ui/ui/src/commonMain/kotlin/androidx/compose/ui/focus/FocusRestorer.kt#L51-L177)。这些是对照原则，不构成当前项目必须补第二套焦点框架的理由。

### Jellyfin Android TV

Jellyfin 的首页 Compose 壳在 rows 区域使用 `focusGroup()`、`focusRequester()` 和 `focusProperties.onExit`，对边界离开行为做显式限制。[`HomeFragment.kt`](https://github.com/jellyfin/jellyfin-androidtv/blob/master/app/src/main/java/org/jellyfin/androidtv/ui/home/HomeFragment.kt#L41-L75)

它用稳定字符串 key 记录当前焦点：[`FocusPersistManager.kt`](https://github.com/jellyfin/jellyfin-androidtv/blob/master/app/src/main/java/org/jellyfin/androidtv/ui/navigation/focus/FocusPersistManager.kt#L7-L49) 负责注册、更新和恢复 requester，导航 entry decorator 在离开/返回时保存并恢复 key。[`FocusRestorationNavEntryDecorator.kt`](https://github.com/jellyfin/jellyfin-androidtv/blob/master/app/src/main/java/org/jellyfin/androidtv/ui/navigation/focus/FocusRestorationNavEntryDecorator.kt#L12-L41) 本项目已有应用壳和内容页恢复 key，不需要因此迁移列表。

Jellyfin 首页 section 类型直接包含 `LATEST_MEDIA`、`RESUME`、`NEXT_UP`，[`HomeSectionType.kt`](https://github.com/jellyfin/jellyfin-androidtv/blob/master/app/src/main/java/org/jellyfin/androidtv/constant/HomeSectionType.kt#L11-L24) 并在 rows 加载时映射为最近添加、继续观看和下一集，[`HomeRowsFragment.kt`](https://github.com/jellyfin/jellyfin-androidtv/blob/master/app/src/main/java/org/jellyfin/androidtv/ui/home/HomeRowsFragment.kt#L90-L147)。这支持把历史/继续观看看作直接任务入口，但不要求本项目复制 Jellyfin 的首页结构。

### DpadRecyclerView

DpadRecyclerView 的公开文档提供显式选中位置、对齐、焦点离开限制、焦点请求去抖和滚动状态保存；其 Compose 集成通过 `ComposeView` item holder 保留 RecyclerView 的 D-pad 控制。[项目 README](https://github.com/rubensousa/DpadRecyclerView#readme)、[`DpadRecyclerView.kt`](https://github.com/rubensousa/DpadRecyclerView/blob/master/dpadrecyclerview/src/main/java/com/rubensousa/dpadrecyclerview/DpadRecyclerView.kt#L44-L59)、[焦点控制文档](https://rubensousa.github.io/DpadRecyclerView/recipes/focus/)、[滚动控制文档](https://rubensousa.github.io/DpadRecyclerView/recipes/scrolling/)、[`DpadScrollState.kt`](https://github.com/rubensousa/DpadRecyclerView/blob/master/dpadrecyclerview/src/main/java/com/rubensousa/dpadrecyclerview/state/DpadScrollState.kt#L27-L115)

它只适合作为后续对照组：迁移会改变列表回收、焦点、Compose item 生命周期和现有恢复边界。只有在 Release trace 证明当前 Compose lazy 网格本身占据主要 UI 时间，且关闭动画、预取和等待后仍重现，才值得做单屏增量试验。

## 推荐顺序

1. **以 Release 为性能基线。** 当前 Debug/Release 对照已显示构建开销差异；后续 UI 体验判断、截图和测量都应注明构建类型。
2. **保持已通过的详情焦点路径。** 不根据旧 APK 截图修改 `scrollToItem(0)` 或空 `BringIntoViewSpec`；如果当前版本重新出现回归，先记录同一操作序列、APK 和截图。
3. **按变量做性能 A/B。** 在 Release 上分别比较焦点动画/玻璃、平滑滚动和缩略图预取，记录有效 UI 工作区间、主线程采样、内存和图片请求数量；每次只切换一个变量。
4. **暂不替换列表。** 只有测量把 Compose lazy 网格确定为主要瓶颈，才用 DpadRecyclerView 做可回退的单页实验。
5. **保持历史一级入口。** 默认导航已提供 History；收藏等个人页面继续放在“我的”，用户自定义导航时尊重其排列，不额外复制入口。


## 本轮 UI 小修

- 历史提升到默认顶栏，收藏移入“我的”；七项顶栏按实际内容宽度收缩并居中，不保留旧八项宽度的空白。已有自定义顺序保持原样。
- 收藏处于“我的”的双侧栏窄区域时改为两列，600dp 常规个人列表仍三列，宽页面仍四列；实际列表与加载骨架共用 tokens 中的列数规则。
- 设置说明由仅无障碍语义可读改为画面可见，最多两行；有说明的行使用 80dp token，无说明的对话框选项仍为 52dp。没有增加焦点面板或新的焦点状态。
- 当前 Release 详情标题、作者焦点及从 UP 页面返回实机正常；动作区布局和跨区焦点没有在缺少复现时重写。

## 最终验证

35 项 JVM 测试、Debug/AndroidTest/armeabi-v7a Release 构建通过；最终 5 项相关设备回归通过。真实偏好存储在测试前后保持一致。电视覆盖安装最终 Release 并核对 APK 哈希，确认非 debuggable。七项顶栏、设置说明、收藏两列和常规个人列表三列均完成实机检查；收藏中上下/左右移动并进入详情，返回恢复原视频焦点。临时分片探针已删除，重建的测试 APK 中也不包含它。

上述 UI 验证属于前一轮交付。本轮 NAL 恢复验证：

- 播放器相关 10 项 JVM 测试、Debug/AndroidTest/armeabi-v7a Release 构建通过。
- 在真实 `PlayerScreen` 中注入此前捕获的 1812824 字节坏响应，并在约 1 MiB 处延迟 3 秒，让失败 chunk 已经播放了一部分。自动恢复分支关闭时，实际 NAL 错误页出现，整源恢复与状态回归两项均按预期失败。
- 启用修复后，相同输入再次触发 `Invalid NAL length`；错误前播放到 `246734ms`，自动重新获取地址后保持该位置、CID 和 qn80，目标 Range 从另一条 CDN 完整重新请求。约 30 秒后 `onPause` 检查点为 `276769ms`，实际前进 30035ms；全程没有手动重试。
- 6 项实机检查通过：4 项请求状态/重试回归、1 项真实坏分片自动恢复、1 项现有 HTTP503 备用线路回归。临时真实视频探针和字节记录已删除，保留无需联网片源的状态回归测试。

最终 clean Release 已覆盖安装，设备与构建产物 SHA-256 一致：`241d486e70857b1e6b5bba03927c16e179978adcee1989d5f9419ff8e9d0e710`，应用非 debuggable。正常播放同一视频时再次自然出现 NAL 错误，随后自动恢复并继续到06:20 后暂停，全程未点击重试。已采集播放期 meminfo/gfxinfo；SurfaceView 的设备截图仍有既存采集伪影，因此不将截图当作视频像素质量验证，只核对可读的播放器进度与错误状态。

恢复只自动尝试一次；若新地址或备用响应仍失败，进入现有错误页并允许手动重试。这不代表上游永不再返回坏分片，也不代表全应用卡顿已经消除。

## 2026-10-01：音画同时反复停住

同一真实视频 `BV1WKao67Ejb`、CID `42326492652`、1080P H.264 的旧会话记录到 12 个完整的 AudioTrack pause→start 区间，累计 181.430 秒，最长 36.944 秒。原逻辑的临时 Release 采样再次复现：475.467–480.467 秒的视频分片（3,396,286 字节）加载 33.38 秒；播放到 483.726 秒时缓冲仅剩 189ms，`playWhenReady=true`、`STATE_BUFFERING`，位置停止超过 15 秒。随后还有 26 秒及 8 秒的停顿，并先后触发两次 NAL 解析错误。

重新请求同一分片可以快速完成。额外 HTTP 计时中，一个较慢响应的总耗时 4428ms，上游 body 读取等待占 4206ms；没有证据把上游慢响应归因到某个具体服务商、电视解码器或 UI 效果。

原播放客户端仅有连接、单次读取和写入超时。持续少量返回字节的响应没有总时限；Media3 默认 BaseURL fallback 仅处理指定 HTTP 状态码，不处理普通读取超时。当前改动在点播专用 `BiliMediaDataSourceFactory` 克隆客户端上设置 15 秒 call timeout，并让包裹 `InterruptedIOException` 的 HTTP 错误进入原生 fallback。直播仍使用原客户端；没有增加播放轮询、后台任务或质量降级。

原策略下，设备测试确认读取超时不会请求备用地址；修改后该项与 HTTP503、请求状态/NAL 恢复共 6 项测试通过，清理后重跑 2 项切线测试通过。Media3 仍只允许取消尚未消费的分片；已经消费部分 sample 的分片沿用原生 Range 续传，NAL 错误沿用既有一次整源恢复。

诊断 Release 从头播放到 577.007 秒结束，未记录到 ≥1.5 秒的位置停顿、加载错误或音频 underrun；保留既有 116.418→166 秒的自动空降。255 次 HTTP 响应最大耗时 1552ms，原先耗时 33.38 秒的分片本次为 447ms。此轮自然播放未触发 15 秒时限，因此超时切线的验证来自设备回归，而非把正常网络下的完整播放当作该分支执行证据。另有 824 帧 dropped-frame 回调计数，本轮结果不表示全部视频掉帧已消除。

移除临时诊断后，Debug、测试 APK 和 Release 均构建通过；最终 clean Release 已覆盖安装，设备与本地产物 SHA-256 一致：`ea483c5f88cae80426668ec5bbbb5e76ee2ddace00832a03d49b7cf885e0f031`，非 debuggable、ABI 为 `armeabi-v7a`，源码与 APK 均不含临时探针。最终包再次从头播放到 09:37 结束，既有自动空降保持开启；原生 MediaCodec 记录覆盖 15775 帧，最长记录间隔为自动空降时的 0.650 秒，无 ≥1.5 秒间隔或播放错误。已采集播放期 meminfo/gfxinfo，PSS 为 251524 KiB，仅作运行快照。SurfaceView 截图仍存在既有采集伪影，截图只用于核对进度和结束状态。
