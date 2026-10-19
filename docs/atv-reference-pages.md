# ATV 参考页面与面板清单

本文以 `yichengchen/ATV-Bilibili-demo` 的 `main`（检查时 commit [`706aa63aee68571700f4c09132b99c691427b93a`](https://github.com/yichengchen/ATV-Bilibili-demo/tree/706aa63aee68571700f4c09132b99c691427b93a)）为唯一行为参考，沿着实际 `present`、TabBar 构造和子控制器切换调用整理页面边界。

## 当前实现

已按本次核查实施除多账号切换外的缺口，按最新决定已移除沉浸式浏览及其 TV 推荐入口，当前保留 13 个业务导航槽位；这不表示已在 Apple TV 与 Android TV 上完成逐像素对照。实施前快照保留在下节，供理解变更来源。

| 范围 | 当前行为 | 验证边界 |
| --- | --- | --- |
| 13 个导航槽位 | 新增追番追剧、关注 UP、每周必看；导航栏与“我的”支持各自排序和跨区移动，保留 3–8 项及“我的” | 排序和跨区移动有设备回归；登录态页面仍需真实账号验收 |
| 排行榜、收藏、搜索 | 18 类榜单、订阅收藏及内容分页；搜索直播分组；番剧/影视统一进入详情 | 真实番剧榜、搜索直播、每周必看已返回数据；普通排行榜偶发 -352，保留明确失败与重试状态 |
| 视频/番剧详情 | 作者入口、相邻关注、完整统计/日期/BVID/时长、简介全文、分集/合集、评论详情 | 真实视频详情可达；作者/简介/嵌套评论返回有设备回归，番剧实播受接口权限与地区结果影响 |
| UP 空间 | 详情、搜索、关注 UP、播放器共用头像/签名、关注/封锁、投稿排序与分页页面 | 播放器入口已实机读取真实资料和投稿；未向真实账号提交关注或封锁操作 |
| 评论详情 | 全文、图片、引用视频、嵌套回复及返回焦点；B23 链接按点击解析 | 限定 Bilibili 视频地址与 B23 单次跳转，外部地址不跟随；有边界检查 |
| 普通播放器 | 紧凑播放设置/互动浮层、相关内容抽屉及评论侧面板；UP 入口进入完整个人页；固定中性配色，控制层收起后无应用自绘常驻时钟/迷你条 | 保留 Media3 SurfaceView；互动使用隔离账号与拦截器验证请求契约 |
| 明确保留的项目差异 | 历史默认置于顶栏、收藏和直播移入“我的”，保留已有自定义排列；设置三组、关于不可交互、不做多账号/应用内更新/插件系统 | 投屏、字幕和直播弹幕不在本轮扩展范围 |

构建、设备回归与最终安装状态以 [DEVELOPMENT_PROGRESS.md](../DEVELOPMENT_PROGRESS.md) 的最新阶段记录为准。

## 实施前核查快照（2026-09-08）

**当前不能认定 UI/UX 或页面数量与 ATV 对齐。** 默认顶部 8 项名称一致，但 ATV 的 14 个业务导航槽位只覆盖了 10 个；此外详情、UP 空间、评论详情和播放器面板还有入口与交互差异。下文对参考源码的分析不等于在 Apple TV 上逐页运行验证；当前项目的播放器设置、时钟和底部细条已在 Android TV 截图确认，其他条目以实时工作区调用路径为依据。此次产出是核查清单，未修改播放或导航行为。

### 同口径的 14 个导航槽位

| ATV 槽位 | 当前项目 | UI/UX 差异或验证边界 |
| --- | --- | --- |
| 直播 | 有 | 有列表和实际可达的直播播放器；与当前项目规则“直播播放暂缓”存在范围不一致，未在本轮扩展或重验直播 |
| 推荐 | 有，部分对齐 | 普通网格；没有 ATV 的沉浸式预览/刷视频模式 |
| 热门 | 有 | 普通网格与详情路径存在；布局效果不因入口同名就视作完全一致 |
| 排行榜 | 有，部分对齐 | 当前请求固定 `rid=0`，没有 ATV 的 18 个分类及番剧/国创分类分流 |
| 关注 | 有，部分对齐 | 当前动态视频网格；没有 ATV 的关注刷视频模式 |
| 收藏 | 有，部分对齐 | 左侧收藏夹/右侧视频可达；当前只读自建收藏夹，未覆盖参考中的订阅收藏夹和番剧条目分流 |
| 我的 | 有，部分对齐 | 当前为账号、设置、历史、稍后再看的工作区；缺少参考的其余个人页面和多账号管理 |
| 搜索 | 有，部分对齐 | 视频/番剧/影视/用户分组；没有直播分组；用户只进入投稿网格，番剧进入集数网格，而非参考的统一空间/详情路径 |
| 追番追剧 | 缺失 | 没有番剧/影视追番列表入口 |
| 关注 UP | 缺失 | 关注视频流不能替代已关注 UP 列表 |
| 稍后再看 | 有 | 列表、详情和删除路径存在 |
| 历史记录 | 有 | 列表、详情和续播路径存在 |
| 每周必看 | 缺失 | 没有专题页入口 |
| TV 推荐 | 缺失 | 没有对应的沉浸式页面 |

计数是 **ATV 14 / 当前覆盖 10 / 缺少 4**，不是比较 Swift/Kotlin 文件数。默认导航栏两边都是 8 项；设置、登录和详情等补充页面不混入这 14 个槽位。

当前入口证据：[AppDestination.kt](../app/src/main/java/com/kirin/bilitv/ui/shell/AppDestination.kt)、[AppShell.kt](../app/src/main/java/com/kirin/bilitv/ui/shell/AppShell.kt)、[PersonalScreen.kt](../app/src/main/java/com/kirin/bilitv/ui/shell/PersonalScreen.kt)、[SearchGroupedResults.kt](../app/src/main/java/com/kirin/bilitv/ui/search/SearchGroupedResults.kt)、[RankingScreen.kt](../app/src/main/java/com/kirin/bilitv/ui/ranking/RankingScreen.kt)、[HomeVideoRepository.kt](../app/src/main/java/com/kirin/bilitv/core/network/HomeVideoRepository.kt)、[FavoriteRepository.kt](../app/src/main/java/com/kirin/bilitv/core/network/FavoriteRepository.kt)。

### 补充页面、入口与面板

| 功能 | ATV | 当前实现及差异 |
| --- | --- | --- |
| 视频/番剧详情 | 同一个详情职责，承载作者入口、数据、简介、分 P/合集、评论与推荐 | 当前有视频详情、分 P 和相关推荐；缺少详情评论、完整简介入口、合集数据与完整统计展示。番剧搜索先进入集数网格，相关实播仍存在未通过的验证项 |
| UP 空间 | 详情 UP、搜索用户、关注 UP 统一进入；头像、签名、关注/拉黑、排序和投稿 | 当前详情作者是普通 `Row`，没有点击回调或 FocusRequester；播放按钮 `up=Cancel`。搜索投稿网格和播放器 UP 面板不是完整 UP 空间，也没有统一入口/返回链 |
| 完整简介 | 详情简介可聚焦，确认进入全文 | 当前固定最多 4 行，无法展开 |
| 评论详情 | 全文、图片、引用视频、嵌套回复 | 当前缺失；播放器评论只展示截断文本，确认不进入详情 |
| 详情动作 | 图标、数量与相邻的作者关注操作 | 当前播放/稍后再看使用图标，点赞/投币/收藏/关注是文字按钮，关注位置不同；元数据模型未提供点赞/投币/收藏/粉丝计数 |
| 普通播放器设置 | AVKit transport bar 原生菜单，速度、画质、弹幕由插件提供 | 当前是满高暗色侧栏、粉色标题线和大行，仍是旧样式；不仅颜色不同，菜单层级和尺寸也不同 |
| 播放器内容区域 | 博主视频、相关视频、互动 | 当前为 UP、相关、评论、稍后再看；缺少对应互动页，评论放错对齐位置。上一轮横向卡片仅修正了布局，没有完成信息架构对齐 |
| 控制层隐藏时 | 源码没有应用自绘常驻时钟/迷你进度条；原生 AVKit 外观受 tvOS 版本影响 | 当前 `PlayerTvChrome` 隐藏分支仍调用 `PlayerPassiveStatusChrome`，默认开启时钟和粉色迷你条，内容面板打开时也出现。建议移除这两个常驻叠加；不能据源码断言所有 tvOS 版本原生控件绝不显示时间 |
| 登录/账号 | 扫码登录、账号管理与切换 | 当前是单账号登录/资料与退出；没有多账号切换 |
| 应用设置 | 8 个参考分组，可调整导航栏 | 当前固定播放/UI-UX/系统 3 组，这是现有项目的明确约束；不应为了数量一致擅自改成 8 组 |
| 导航栏自定义 | 独立配置页，可排序和跨导航/我的移动 | 当前缺失，导航固定 |
| 关于 | 参考没有相同的项目展示面板契约 | 当前右侧纯展示、不可聚焦/点击，这是明确项目约束，保留 |
| feed-flow 播放器 | 推荐/关注/TV 推荐可进入，双击上下切片 | 当前缺失，普通播放器不等于该流程 |

当前补充路径证据：[VideoDetailScreen.kt](../app/src/main/java/com/kirin/bilitv/ui/detail/VideoDetailScreen.kt)、[VideoDetailActions.kt](../app/src/main/java/com/kirin/bilitv/ui/detail/VideoDetailActions.kt)、[PlaybackModels.kt](../app/src/main/java/com/kirin/bilitv/core/player/PlaybackModels.kt)、[SearchViewModel.kt](../app/src/main/java/com/kirin/bilitv/ui/search/SearchViewModel.kt)、[PlayerOverlay.kt](../app/src/main/java/com/kirin/bilitv/ui/player/PlayerOverlay.kt)、[PlayerScreen.kt](../app/src/main/java/com/kirin/bilitv/ui/player/PlayerScreen.kt)、[AppSettingsStore.kt](../app/src/main/java/com/kirin/bilitv/core/settings/AppSettingsStore.kt)、[AccountScreen.kt](../app/src/main/java/com/kirin/bilitv/ui/login/AccountScreen.kt)。

### 后续实现边界

1. 当前核心路径：播放器紧凑菜单/常驻叠加、详情作者可达性、统一 UP 空间、详情简介与评论/评论详情，应按完整入口与返回链实现和验收。
2. 新增功能页：追番追剧、关注 UP、每周必看、TV 推荐、多账号、导航自定义和沉浸式播放需要明确排期及范围；不能用一个投稿网格替代完整 UP 空间后称为对齐。
3. 既定项目差异：设置三分组、不可交互关于面板、不做应用内更新/插件系统、直播播放暂缓等约束继续生效。参考中的 Debug、地区解析、投屏等功能不因这次 UI 审核自动获得实施授权。

## 统计口径

- 未登录时根页面是扫码登录；登录成功后替换为 `BLTabBarViewController`。[AppDelegate.swift#L17-L39](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/AppDelegate.swift#L17-L39) [LoginViewController.swift#L132-L181](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/LoginViewController.swift#L132-L181)
- `TabBarPage` 定义了 14 个逻辑页面槽位：直播、推荐、热门、排行榜、关注、收藏、我的、搜索、追番追剧、关注 UP、稍后再看、历史记录、每周必看、TV 推荐。[TabBarPage.swift#L9-L24](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Tabbar/TabBarPage.swift#L9-L24)
- 默认导航栏是前 8 个：直播、推荐、热门、排行榜、关注、收藏、我的、搜索；其余页面默认放在“我的”。导航栏最多 8 个、至少 3 个，“我的”固定在导航栏。[TabBarPage.swift#L58-L76](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Tabbar/TabBarPage.swift#L58-L76) [Settings+TabBar.swift#L30-L65](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Tabbar/Settings%2BTabBar.swift#L30-L65) [TabBarCustomizationViewController.swift#L140-L188](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/TabBarCustomizationViewController.swift#L140-L188)
- 页面槽位通过同一个工厂映射为实际控制器；`TV 推荐`使用全屏沉浸式浏览器，`搜索`使用 `UISearchContainerViewController`。[TabBarPageFactory.swift#L10-L59](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Tabbar/TabBarPageFactory.swift#L10-L59)
- 这里把可由用户导航或操作到达的控制器、系统播放器面板和弹出的操作面板列入清单；列表单元格、侧边分类和同一页面的布局模式作为页面的子状态记录，不重复计数。仅定义但没有调用路径的 `ContentDetailViewController.createReply` 不列为可达页面；当前唯一调用的是 `createDesp`。[VideoDetailViewController.swift#L134-L138](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/VideoDetailViewController.swift#L134-L138) [VideoDetailViewController.swift#L882-L898](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/VideoDetailViewController.swift#L882-L898)

## 根页面与 14 个导航页面

| 页面槽位 | 实际页面与可见子状态 | 从页面继续可达的页面 |
| --- | --- | --- |
| 登录 | `LoginViewController`：二维码、重新生成二维码、扫码状态轮询。 | 登录成功回到导航根页面；账号管理中的“添加账号”也回到这里。[LoginViewController.swift#L17-L71](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/LoginViewController.swift#L17-L71) [AccountSwitcherViewController.swift#L126-L130](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/AccountSwitcherViewController.swift#L126-L130) |
| 直播 | `LiveViewController` 侧边分类：关注、推荐、人气、娱乐、虚拟主播、网游、手游、单机、生活、电台、知识、赛事。 | 选择直播间 -> `LivePlayerViewController`。[LiveViewController.swift#L12-L26](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Live/LiveViewController.swift#L12-L26) [LiveViewController.swift#L70-L83](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Live/LiveViewController.swift#L70-L83) |
| 推荐 | `RecommendViewController` 根据设置切换普通 `FeedViewController` 网格，或 `FeaturedBrowserViewController` 沉浸式短视频流。 | 普通网格进入视频详情；沉浸式流停留会预览，确认后进入 feed-flow 播放器。[RecommendViewController.swift#L3-L43](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/ViewController/RecommendViewController.swift#L3-L43) [FeedFlowBrowserViewController.swift#L675-L700](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/ViewController/FeedFlowBrowserViewController.swift#L675-L700) |
| TV 推荐 | `TVRecommendBrowserViewController`，全屏 TV 推荐视频流；同样有停留预览和确认进入播放流。[TVRecommendBrowserViewController.swift#L38-L68](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/ViewController/TVRecommendBrowserViewController.swift#L38-L68) | feed-flow 播放器。 |
| 热门 | `HotViewController` 标准视频网格，使用热门接口分页。[HotViewController.swift#L10-L24](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/ViewController/HotViewController.swift#L10-L24) | 选择视频 -> 视频详情。 |
| 排行榜 | `RankingViewController` 侧边分类共 18 项：全站、动画、番剧、国创、音乐、舞蹈、游戏、知识、科技、运动、汽车、生活、美食、动物、鬼畜、时尚、娱乐、影视。番剧和国创使用番剧列表，其余使用视频列表。[RankingViewController.swift#L11-L48](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/ViewController/RankingViewController.swift#L11-L48) | 视频或番剧 -> 视频详情（番剧使用 `seasonId`）。[RankingViewController.swift#L50-L105](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/ViewController/RankingViewController.swift#L50-L105) |
| 关注 | `FollowsViewController` 在网格和“关注刷视频” feed-flow 两种模式间切换；设置变化时替换子控制器。[FollowsViewController.swift#L13-L88](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/ViewController/FollowsViewController.swift#L13-L88) | 网格选择 -> 视频详情；feed-flow 确认 -> feed-flow 播放器。[FollowsViewController.swift#L91-L137](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/ViewController/FollowsViewController.swift#L91-L137) |
| 收藏 | `FavoriteViewController` 异步加载用户创建的收藏夹和收藏的订阅，每个收藏夹成为一个侧边分类。[FavoriteViewController.swift#L10-L39](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/ViewController/FavoriteViewController.swift#L10-L39) | 视频收藏 -> 视频详情；番剧收藏 -> 番剧详情（同一个 `VideoDetailViewController`）。[FavoriteViewController.swift#L41-L73](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/ViewController/FavoriteViewController.swift#L41-L73) |
| 我的 | `PersonalViewController` 左侧项目列表固定包含设置、账号切换、已配置的个人页面和登出；个人页面中的收藏、搜索、追番追剧、TV 推荐以模态方式展示，其余嵌入右侧内容区。[PersonalViewController.swift#L100-L133](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/PersonalViewController.swift#L100-L133) | 设置、账号管理、个人页面、登出确认。 |
| 搜索 | `UISearchContainerViewController` + `SearchResultViewController`；输入时显示历史、热搜和联想词，结果按视频、番剧、影视、用户、直播分组。[SearchResultViewController.swift#L12-L29](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/SearchResultViewController.swift#L12-L29) [SearchResultViewController.swift#L75-L108](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/SearchResultViewController.swift#L75-L108) | 视频/番剧/影视 -> 视频详情；用户 -> UP 主空间；直播 -> 直播播放器。[SearchResultViewController.swift#L205-L232](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/SearchResultViewController.swift#L205-L232) |
| 追番追剧 | `FollowBangumiViewController` 分段为“番剧”和“影视”，列表中的条目是番剧详情。[FollowBangumiViewController.swift#L11-L49](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/FollowBangumiViewController.swift#L11-L49) | 番剧或影视 -> 视频详情。 |
| 关注 UP | `FollowUpsViewController` 三列 UP 主网格，显示头像、名称和签名。 | 选择 UP 主 -> UP 主空间。[FollowUpsViewController.swift#L13-L43](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/FollowUpsViewController.swift#L13-L43) [FollowUpsViewController.swift#L88-L94](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/FollowUpsViewController.swift#L88-L94) |
| 稍后再看 | `ToViewViewController` 视频列表。长按条目显示删除确认。[ToViewViewController.swift#L12-L49](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/ToViewViewController.swift#L12-L49) | 选择 -> 视频详情；确认删除 -> 刷新稍后再看列表。 |
| 历史记录 | `HistoryViewController` 视频列表，页面出现时重新请求历史。[HistoryViewController.swift#L12-L39](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/HistoryViewController.swift#L12-L39) | 选择 -> 视频详情。 |
| 每周必看 | `WeeklyWatchViewController` 当前周专题标题 + 视频列表；只加载当前专题。[WeeklyWatchViewController.swift#L10-L49](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/WeeklyWatchViewController.swift#L10-L49) | 选择 -> 视频详情。 |

`CategoryViewController` 的通用行为是左侧 500pt 分类栏切换右侧子控制器；焦点自动切换由设置控制。[CategoryViewController.swift#L11-L69](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/CategoryViewController.swift#L11-L69) `FollowBangumi` 使用同一职责的顶部 `UISegmentedControl`。[SegmentViewController.swift#L12-L99](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/SegmentViewController.swift#L12-L99)

## 从列表进入的完整页面

### 视频/番剧详情

`VideoDetailViewController` 同时承载普通视频、番剧、电影等详情；通过 `create(aid:cid:)`、`create(epid:)` 或 `create(seasonId:)` 创建。页面更新标题、UP 主、关注状态、播放/弹幕/粉丝/时间/BVID、点赞、投币、收藏、播放时长、简介、分 P 和合集。[VideoDetailViewController.swift#L28-L121](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/VideoDetailViewController.swift#L28-L121) [VideoDetailViewController.swift#L398-L475](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/VideoDetailViewController.swift#L398-L475)

可达动作如下：

- UP 主按钮 -> `UpSpaceViewController`；播放按钮 -> 普通播放器。[VideoDetailViewController.swift#L477-L505](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/VideoDetailViewController.swift#L477-L505)
- 分 P 和番剧集数 -> 普通播放器并携带序列；评论条目 -> `ReplyDetailViewController`。[VideoDetailViewController.swift#L588-L607](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/VideoDetailViewController.swift#L588-L607)
- 合集或相关推荐：设置为“页面刷新”时复用当前详情；否则打开新的视频详情。[VideoDetailViewController.swift#L608-L627](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/VideoDetailViewController.swift#L608-L627)
- 简介是可聚焦 `NoteDetailView`，确认后打开 `ContentDetailViewController` 的“简介”页。[VideoDetailViewController.swift#L134-L138](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/VideoDetailViewController.swift#L134-L138) [VideoDetailViewController.swift#L828-L890](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/VideoDetailViewController.swift#L828-L890)

详情上的投币操作弹出“投币个数”操作表（1 或 2）；收藏操作先请求收藏夹，再弹出收藏夹选择。[VideoDetailViewController.swift#L523-L578](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/VideoDetailViewController.swift#L523-L578)

### UP 主空间

`UpSpaceViewController` 是一个带头部的标准视频列表。头部展示头像、名称、签名，并提供关注、拉黑和按播放量/最新发布排序；被拉黑时显示“无法查看空间内容”状态。它由详情 UP 按钮、搜索用户结果和关注 UP 网格共同进入。[UpSpaceViewController.swift#L13-L94](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/ViewController/UpSpaceViewController.swift#L13-L94) [UpSpaceTitleSupplementaryView.swift#L11-L139](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/View/UpSpaceTitleSupplementaryView.swift#L11-L139)

### 评论详情

`ReplyDetailViewController` 展示单条评论全文、评论图片、评论引用的视频跳转按钮和嵌套回复网格。引用链接跳转到视频详情；选择嵌套回复再打开一个评论详情页。[ReplyDetailViewController.swift#L9-L69](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/ReplyDetailViewController.swift#L9-L69) [ReplyDetailViewController.swift#L180-L203](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/ReplyDetailViewController.swift#L180-L203)

### 账号管理

`AccountSwitcherViewController` 是从“我的”弹出的半透明模态面板：账号卡片、添加账号和关闭按钮。选择其他账号后重建 TabBar；添加账号回到扫码登录。[AccountSwitcherViewController.swift#L4-L43](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/AccountSwitcherViewController.swift#L4-L43) [AccountSwitcherViewController.swift#L118-L185](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/AccountSwitcherViewController.swift#L118-L185)

### 导航栏自定义

`TabBarCustomizationViewController` 是从设置弹出的两段横向页面面板：导航栏和我的页面。选择项目后按播放键/确认键开始排序，左右同区排序、上下跨区移动；跨入导航栏的上限为 8，导航栏至少保留 3 项，“我的”不能移出导航栏。[TabBarCustomizationViewController.swift#L89-L118](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/TabBarCustomizationViewController.swift#L89-L118) [TabBarCustomizationViewController.swift#L140-L188](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/TabBarCustomizationViewController.swift#L140-L188)

## 设置页面与可见操作面板

`SettingsViewController` 是“我的”内嵌的设置页面，分为以下 8 组：

- 通用：启用投屏、热门个性化推荐。
- 界面：自定义 Tab 栏、每行视频数、侧边栏自动切换、不显示详情直接播放、相关推荐加载模式。
- 推荐：沉浸式浏览、沉浸式视频时长上限、沉浸式推荐内容安全过滤。
- 关注页面：关注刷视频模式。
- 音视频：最高画质、默认播放速度、Avc 优先、无损音频和杜比全景声、匹配视频内容、仅 HDR 匹配视频内容。
- 进度控制：继续播放、自动跳过片头片尾、连续播放、空降助手广告屏蔽。
- 弹幕：用户自定义屏蔽、移除重复、大小、显示区域、智能防挡、按需本地运算、透明度、描边宽度、描边透明度。
- 港澳台解锁：解锁限制、解析服务器地址。

这些分组和行的实际创建位置见 [SettingsViewController.swift#L114-L271](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/SettingsViewController.swift#L114-L271)。设置页的通用 `Actions` 行弹出 action sheet，`TextField` 行弹出带输入框的 alert；开启自定义弹幕屏蔽后还会显示同步结果 alert。[SettingsViewController.swift#L212-L264](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/SettingsViewController.swift#L212-L264) [SettingsViewController.swift#L276-L337](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Personal/SettingsViewController.swift#L276-L337)

## 播放器页面与面板

普通视频、预览和 feed-flow 播放都由 `VideoPlayerViewController` 继承的 `CommonPlayerViewController` 承载；底层是 `AVPlayerViewController`，自定义插件挂到播放器 overlay、transport bar 菜单、info panel 或 contextual actions。[CommonPlayerViewController.swift#L11-L38](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Player/CommonPlayerViewController.swift#L11-L38) [CommonPlayerViewController.swift#L61-L115](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Player/CommonPlayerViewController.swift#L61-L115)

### 普通视频 / feed-flow 播放器

普通播放加载的插件集合包括弹幕、投屏、调试、播放列表、画质、可选片段跳过、空降助手；普通视频还有播放器 info tabs。预览模式只加载播放插件并隐藏原生播放控制。[VideoPlayerViewModel.swift#L286-L359](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/VideoPlayerViewModel.swift#L286-L359) [VideoPlayerViewController.swift#L191-L213](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/VideoPlayerViewController.swift#L191-L213)

可见面板和动作：

- 播放设置菜单：播放速度 0.5X、0.75X、1X、1.25X、1.5X、1.75X、2X；视频播放还把 CDN 测速和 Debug 项并入这个菜单。[SpeedChangerPlugin.swift#L77-L111](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Player/Plugins/SpeedChangerPlugin.swift#L77-L111) [BVideoPlayPlugin.swift#L102-L117](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/Plugins/BVideoPlayPlugin.swift#L102-L117) [DebugPlugin.swift#L29-L53](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Player/Plugins/DebugPlugin.swift#L29-L53)
- 画质菜单：按画质分组，每个画质下可以选择具体编码/码率流。[BVideoQualityPlugin.swift#L86-L160](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/Plugins/BVideoQualityPlugin.swift#L86-L160)
- 弹幕菜单：Show Danmu、弹幕设置；弹幕设置包含展示时长 4/6/8 秒和屏蔽等级 1–10。[DanmuViewPlugin.swift#L123-L140](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Player/Plugins/DanmuViewPlugin.swift#L123-L140)
- 播放列表菜单：循环播放、查看详情；原生 info action 还会加入下一条。选择查看详情回到视频详情。[VideoPlayListPlugin.swift#L23-L81](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/Plugins/VideoPlayListPlugin.swift#L23-L81)
- 播放器 info panel：普通视频加入“博主视频”“相关视频”“互动”三个自定义页；前两个显示最多 6 张视频卡，“互动”提供关注博主、点赞视频、收藏视频。[VideoPlayerInfoTabsPlugin.swift#L11-L23](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/Plugins/VideoPlayerInfoTabsPlugin.swift#L11-L23) [VideoPlayerInfoTabsPlugin.swift#L145-L165](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/Plugins/VideoPlayerInfoTabsPlugin.swift#L145-L165) [VideoPlayerActionInfoViewController.swift#L109-L209](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/Plugins/VideoPlayerActionInfoViewController.swift#L109-L209)
- 片段上下文动作：可选片段在播放到时间点时显示其跳过动作；空降助手根据设置显示“跳过广告”或“取消跳过广告”。[BVideoClipsPlugin.swift#L20-L57](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/Plugins/BVideoClipsPlugin.swift#L20-L57) [SponsorSkipPlugin.swift#L41-L105](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Player/Plugins/SponsorSkipPlugin.swift#L41-L105)
- feed-flow 支持双击上/下方向键切换前后视频。[VideoPlayerViewController.swift#L254-L276](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/VideoPlayerViewController.swift#L254-L276) [VideoPlayerViewController.swift#L392-L408](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Video/VideoPlayerViewController.swift#L392-L408)

### 直播播放器

`LivePlayerViewController` 也继承同一个 `AVPlayerViewController` 容器。它装载直播 URL、Debug、弹幕和直播线路插件，并在有直播信息时写入播放器信息；直播播放器设置线性播放，不能按进度拖动。[LivePlayerViewController.swift#L14-L37](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Live/LivePlayerViewController.swift#L14-L37) [LivePlayerViewModel.swift#L32-L67](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Live/LivePlayerViewModel.swift#L32-L67) [URLPlayPlugin.swift#L38-L45](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Player/Plugins/URLPlayPlugin.swift#L38-L45)

直播播放器的专有菜单是“画面线路”，按 `#序号、格式、编码` 选择候选线路；弹幕菜单和 Debug 仍来自公共插件。[LineCandidatePlugin.swift#L21-L47](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Component/Player/Plugins/LineCandidatePlugin.swift#L21-L47) [LivePlayerViewModel.swift#L173-L184](https://github.com/yichengchen/ATV-Bilibili-demo/blob/706aa63aee68571700f4c09132b99c691427b93a/BilibiliLive/Module/Live/LivePlayerViewModel.swift#L173-L184)

源代码没有应用自绘的时钟或迷你进度条；播放器正文和控制层交给 `AVPlayerViewController`，因此原生 tvOS 控制条是否在目标设备显示系统时间/进度需要运行时确认，不能从这些源码行推断为应用自有页面。
