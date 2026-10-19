# TV 安全区与 ATV Bilibili UI 参考

## 结论

- 安全区属于内容布局契约，不应由应用壳把整个页面内容盒子统一 `Modifier.padding`。
- 全屏背景和其他非交互背景可以铺到窗口边缘；交互控件、卡片和文字通过所属滚动容器的 `contentPadding` 或组件自身 padding 进入安全区。
- `LazyColumn` 负责页面纵向起止安全区，`LazyRow` / `LazyVerticalGrid` 负责自己的横向起止内容安全区。`contentPadding` 会把首尾内容和视口边界分开，并且不会改变滚动容器本身的绘制范围。
- TV 默认焦点定位已经集成到 Compose Foundation 的 `LazyRow` / `LazyColumn`；本项目已有自定义 D-pad 网格滚动，因此只补内容 padding，不引入另一套滚动抽象。

## 一手资料

- [Android TV layouts](https://developer.android.com/design/ui/tv/guides/styles/layouts)：TV 设计参考 16:9 画布和约 5% overscan 安全区；背景可以全屏铺开，重要内容留在安全区内。
- [Compose for TV browse](https://developer.android.com/training/tv/playback/compose/browse)：目录使用纵向 sections，每个 shelf 使用横向 `LazyRow`。
- [Compose for TV lists](https://developer.android.com/training/tv/playback/compose/lists)：Compose Foundation 1.7.0 起标准 lazy 容器支持 TV 焦点定位，旧 TV lazy 容器应迁移到标准 `LazyRow` / `LazyColumn`。
- [JetStream sample](https://github.com/android/tv-samples/blob/main/JetStreamCompose/jetstream/src/main/java/com/google/jetstream/presentation/screens/dashboard/DashboardScreen.kt)：Google TV sample 使用 `ParentPadding`（横向 58dp、纵向 16dp），并在 shelf 自己的 `LazyRow.contentPadding` 中继续保留首尾空间。
- [JetStream shelf](https://github.com/android/tv-samples/blob/main/JetStreamCompose/jetstream/src/main/java/com/google/jetstream/presentation/common/MoviesRow.kt)：标题和 shelf 使用同一套横向内容边界，媒体之间的间距单独由 `horizontalArrangement` 负责。

## ATV Bilibili 视觉参考

- [BBLL](https://github.com/xiaye13579/BBLL)：README 截图展示左侧 rail、顶部搜索/分区入口、紧凑媒体网格和明显的焦点表面。可借鉴的是 rail 后的小内容 gutter、横向 shelf 在右侧自然裁切，以及焦点态比静态卡片更强；不能据此推断其源码内部的安全区实现。
- [BilibiliTv（历史项目，已归档）](https://github.com/peacefulprogram/BilibiliTv)：可作为旧版 Android TV 的目录、搜索和 D-pad 页面组织参考；其历史实现包含独立的焦点搜索拦截器。
- [BiliPai](https://github.com/jay3-yy/BiliPai)：现代 Bilibili Android 客户端和 design-system 参考；本项目只借鉴层级和视觉语言，不把其移动端布局直接搬到 TV。

## 本项目落地边界

1. `TvAppScaffold` 只负责 NavigationDrawer 和全窗口内容承载，不负责内容安全区。
2. `HomeAppBackground` 保持 edge-to-edge；首页 `LazyColumn` 直接承载 section 标题和 shelf，标题与 shelf 使用同一套视觉边界，不再预留 hero 或搜索头空间。
3. TV 视频网格和直播网格把横向安全区、顶部滚动余量和底部继续浏览余量放进各自 lazy 容器的 `contentPadding`。
4. 静态页面头部（例如搜索键盘、设置标题）仅对自身交互内容留安全区，不用再给外层页面盒子套一层全局 padding。
5. 右侧不为“把所有卡片完整塞进屏幕”额外缩窄媒体行；最后一张卡自然裁切，遥控器焦点移动触发 lazy 容器滚动。
