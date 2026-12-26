# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Overview

`Luna_Android` 是 Luna 音乐产品的原生 Android 客户端（Kotlin + Jetpack Compose / Material 3），功能对标 `Luna_iOS`，接口复用 `LunaAPI`。Git remote：`git@github.com:qingcai518/Luna_Android.git`（`main` 分支）。

```bash
./gradlew assembleDebug
./gradlew :app:compileDebugKotlin        # 只编译，最快的检查
./gradlew :app:testDebugUnitTest         # 全部单元测试
```

- `applicationId` = `jp.co.studio.kaka`（和后端 Java 包名一致），`minSdk 24`，`targetSdk 36`。版本统一在 `gradle/libs.versions.toml`。
- 后端地址是 `app/build.gradle.kts` 里的 `API_BASE_URL`（`BuildConfig`），和其他客户端同一个 `/luna/api`。
- 首次构建需要联网拉依赖，离线环境下 Gradle 会失败。
- 模拟器 `Pixel_6_Pro_API_31` 目前启动不了：`~/Library/Android/sdk/system-images` 里没有可用的系统镜像（2026-12-22 核对），要先在 SDK Manager 重新下载。它需要约 7.4 GB 空闲磁盘才能启动（数据分区大小启动时会被设备档案重写，改 `config.ini` 和 `-partition-size` 都没用），空间不够时直接报 `Not enough space to create userdata partition`。

## 分层与依赖方向

`ui`（Screen + ViewModel）→ `domain`（模型 + Repository 接口）← `data`（Repository 实现、Retrofit、Room、DataStore）。`player/` 和 `download/` 是独立模块（Media3 服务、WorkManager 任务），通过 Hilt 注入。

- 每个页面一组文件：`XxxScreen.kt` / `XxxUiState.kt` / `XxxViewModel.kt`，ViewModel 暴露 `StateFlow<XxxUiState>`。
- **Screen 拆成「有状态外壳 + 无状态内容」**：`XxxScreen` 负责 `hiltViewModel()` 和 `collectAsStateWithLifecycle()`，真正画界面的是 `internal fun XxxContent(state, 回调…)`，只吃参数。这样以后写预览或截图 harness 时不用 mock Hilt。新页面照这个写。
- Repository 的返回值统一用 `util/ApiResult`：`Success(data)`、`Error(code, message)`（业务错误或 HTTP 错误）、`NetworkError(throwable)`（IO 失败）。Retrofit 调用用 `safeApiCall` 包一层，它会兼容后端两种 401 响应（`JwtAuthenticationFilter` 返回空 body，`GlobalExceptionHandler` 返回 JSON）。ViewModel 里 `when` 处理三种结果，不要在 UI 层 try/catch 网络异常。
- 依赖注入全部用 Hilt，模块在 `di/`。ViewModel 构造函数改了依赖之后，检查测试里手写的 fake / `newViewModel` 辅助函数。

## 文案与错误信息（UiText）

ViewModel 里**不要**持有 `Context` 或直接拼本地化字符串。错误/提示统一用 `util/UiText`：

- `UiText.Dynamic(value)`：后端返回的 message（已经是服务端文案，不翻译）。
- `UiText.Resource(@StringRes id, args)`：本地文案，比如网络错误 `R.string.error_network`；`args` 填占位符。失败的 `ApiResult` 用 `toUiText()` 转。
- 在 Compose 里调 `.asString()` 才解析成字符串，所以会跟着当前语言走；Toast 用 `.resolve(context)`。
- 一次性提示用 `SharedFlow<UiText>`（如 `RecommendViewModel.events`，界面里 Toast）。**测试里要用 `UnconfinedTestDispatcher(testScheduler)` 起收集协程**，否则 `SharedFlow` 在没有订阅者时会丢弃发射。
- 新增文案要同时加到 `values/`（中文，默认）、`values-en/`、`values-ja/` 三份 `strings.xml`。语言切换在设置页，走 `AppCompatDelegate.setApplicationLocales`，可选语言登记在 `res/xml/locales_config.xml`。

## 主题

共 8 个主题，和 iOS 的 `AppTheme`（`ThemeManager.swift`）名字、配色一一对应：深色 夜空 Night / 极光 Aurora / 落日 Sunset / 曜石 Onyx，浅色 月白 Moonlight / 纸白 Paper / 樱花 Sakura / 薄荷 Mint。

- `domain/model/AppThemeId`（声明顺序 = 设置页显示顺序，前 4 个深色、后 4 个浅色）；配色在 `ui/theme/Palette.kt` 的 `paletteOf(id)`，`toColorScheme()` 生成 Material 的 `ColorScheme`。**改配色时同步改 iOS 的 `ThemeManager.swift`。**
- 用户设置有两项：`ThemeMode`（跟随系统 / 浅色 / 深色）+ 所选主题 `themeId`（DataStore 里的 `theme_id`）。实际生效的主题由 `resolveAppTheme(mode, selected, systemDark)` 算：先由模式（跟随系统时看系统）定深 / 浅，所选主题明暗一致就用它，不一致退回默认的夜空 / 月白。`MainActivity` 算出后传给 `LunaTheme(theme = …)`。
- 设置页选主题（`SettingsViewModel.selectTheme`）：强制了浅 / 深时会把模式改成和所选主题一致，保证点了就能看到变化；跟随系统时不动模式（系统是浅色就用所选的浅色主题）。**先写主题再写模式**，反过来会闪一下默认主题。读当前模式用 `settingsRepository.themeMode.first()`，不要读 `themeMode.value`（`WhileSubscribed` 没人订阅时永远是初始值）。
- **每个主题必须满足 accent 与 background、surface 的对比度 ≥ 4.5:1**：全 App 是「强调色做底 + 页面底色做字」（按钮、播放键），强调色同时当文字色（当前播放的标题）。`PaletteContrastTest` 守着这条，还要求正文对背景 ≥ 7:1、主角卡白字 ≥ 4.5:1、主角卡强调色对 `HeroInk` ≥ 4.5:1。新增主题先算好对比度再加。
- 首页主角卡始终是深色渐变 + 白字，渐变和强调色取自主题（`LocalHeroColors`，由 `LunaTheme` 提供）；强调色上的按钮图标固定用 `HeroInk`。
- `MainActivity` 里用 `SystemBarStyle.auto(...) { theme.isDark }` 让状态栏 / 导航栏图标的深浅跟着**主题**走，不要用默认的 `enableEdgeToEdge()`：手动选了和系统相反的明暗时，默认写法会让时钟和电量图标和背景同色。
- `LunaTheme(dynamicColor = false)` 默认**关闭**动态取色：开着的话 Android 12+ 会用壁纸色覆盖品牌色。想恢复 Material You 传 `true`（只按主题的明暗选深 / 浅）。
- 强调色用 `MaterialTheme.colorScheme.primary`；判断深浅用扩展属性 `ColorScheme.isDark`，不要再读 `isSystemInDarkTheme()`。不随主题变的颜色只有 `Color.kt` 里的 `HeroInk`、`LunaRed`。
- 共用组件在 `ui/components/`：`PageHeader`（页面头部：标签 / 大标题 / 副标题 / 主次按钮，推荐页和已下载页在用；首页用自己的问候语，我的页用头像卡）、`Skeleton`（`shimmer()`、`SongRowSkeleton`）、`Avatar`（`AvatarCircle`，无头像时按名字取色相 + 首字）、`MusicRow`（歌曲行，支持 `reason` / `detail` / `isCurrent` / `isPlaying` / `trailing`）、`PlayingIndicator`（当前歌曲封面上的声波条：播放时跳动、暂停时停住，系统关掉动画时静止；参数与 iOS、小程序一致）。歌曲行都走 `MusicRow`，不要各页自己画。

## 网络与认证

- 两个 OkHttp client：带鉴权的（`AuthInterceptor` 加 `Authorization: Bearer`，`TokenAuthenticator` 在 401 时用 refresh token 换新并重试）用于 API；**不带鉴权**的用于 CDN/OSS 上的封面、音频、`.lrc`——这些是带 1 小时有效期签名的 URL，403 说明签名过期，应该重新拉一次 `MusicVO`/`LyricsVO`，而不是走 401 刷新（见 `NetworkModule` 注释）。
- token 存在 `data/local/datastore/SecureTokenStore`（`EncryptedSharedPreferences`）。登录态的唯一来源是 `domain/SessionManager`；刷新彻底失败时 `TokenAuthenticator` 调 `forceLogout()`，`LunaRoot` 监听后跳登录页。`SessionManager` 不依赖 `player`（避免循环依赖），停止播放由调用方负责。
- `GET /recommendations` 在后端缓存未命中时会同步调 DeepSeek，可能很慢。首页把它单独加载（`HomeViewModel.loadHero()`，`withTimeoutOrNull(6000)`），超时/失败静默隐藏主角卡，**不要**和歌手、分类塞进同一个并发等待里。后端「换一批」在缓存期内会返回同一批，`RecommendViewModel` 检测到 id 完全一致时发 `recommend_no_new` 提示。

## 播放

- `player/PlaybackService`（Media3 `MediaSessionService`）持有 ExoPlayer，系统通知 / 锁屏控制由 Media3 自动生成，不要手写 `NotificationCompat`。UI 通过 `MediaControllerRepository` 拿状态和发命令，`PlayerViewModel` / `FullPlayerViewModel` 只是它的包装。
- `PlayerUiState` 是全局播放状态（队列、当前下标、位置、随机 / 循环）。「正在播放」的高亮统一用 `playerState.currentMusic?.id` 和行的歌曲 id 比较。
- 全屏播放页放在 `MainScaffold` 的 `ModalBottomSheet`（高度 0.92）里，**必须** `skipPartiallyExpanded = true`：默认会先只展开半屏，歌词和控制区都在屏幕外。进度条用自定义 4dp 轨道（默认是 16dp 粗、带缺口和终点圆点）。
- 全屏播放页 `ui/player/FullPlayerScreen.kt`：唱片尺寸由 `BoxWithConstraints` 按可用高度取 140–300dp；歌词区 `weight(1f)` 吃剩余高度，`LyricsView` 按离当前行的距离做透明度衰减。迷你播放条 `MiniPlayerBar` 的进度由 `MainScaffold` 用 `positionMs / durationMs` 传入。
- `AutoSkipHandler`：ExoPlayer 默认不会跳过播放失败的曲目，它记录本次会话里失败过的队列下标，挑下一个没试过的（会绕回队首）；每首都失败过一次后返回 `null`，调用方据此停止，避免死循环。

## 登录页和注册页

外观和 iOS、小程序（只有登录页）是同一套设计：上半部分是深色品牌区（颜色取 `LocalHeroColors`，浅色主题下也是深色），下半部分是表单面板。键盘弹出或横屏时品牌区变矮，先隐藏标志，再隐藏文字。共用部分（骨架、输入框、错误提示、提交按钮）在 `ui/auth/AuthComponents.kt`。状态栏图标固定用浅色，由 `AuthNavHost` 统一设置，登录后恢复成跟随主题。

注册按钮只要求四项都填了；邮箱格式不对、两次密码不一致由 `RegisterViewModel.register()` 在提交时提示，不发请求。

## 歌单与收藏

交互对标 iOS，数据都在服务器上，本地不缓存。

- **收藏状态**只从 `domain/FavoriteManager` 取：先改界面再发请求，失败改回；同一首歌的请求排队发，连点不会乱序。它跟着登录状态自动加载和清空。界面改收藏走 `MusicActionsViewModel.setFavorite`（会顺带上报 LIKE 事件），不要直接调 `FavoriteRepository`。
- **收藏 / 加入歌单的菜单**由 `ui/playlist/MusicActionsHost` 统一画在 `MainScaffold` 最外层（在播放页之后，才能盖在它上面）。新的歌曲列表给 `MusicRow` 传 `onLongClick`，里面调 `LocalMusicActions.current.showMenu(MusicTarget(...))`；页面自己的操作（移出歌单、删除下载）用 `ExtraAction` 带进去。
- 歌单里的歌用 `MusicListScreen`，`MusicListKind` 区分歌手 / 分类 / 自建歌单 / 我喜欢。歌单有改动时 `PlaylistRepository.changes` 会发通知，打开着的页面在后台重新加载。
- 「加入歌单」面板的 ViewModel 跟着主界面一直存在，每次打开先 `reset()`，免得露出上一个账号的歌单。
- **路由里的名字编码两次**（`MainRoutes.musicList`）：Navigation 自己解一次，`MusicListViewModel` 再解一次。只编码一次的话，名字里有 `%` 会崩溃，`+` 会变成空格。

## 离线下载

`download/DownloadWorker`（WorkManager）下载音频 / 封面 / 歌词到应用私有目录：**音频必须成功**（失败则整个任务失败），封面和歌词是尽力而为，失败不影响整体（和 iOS 的「音频 → 封面 → 歌词」链一致；歌词要单独请求 `GET /lyrics`，因为签名的 `lyricUrl` 在音频开始下载时还不知道）。元数据写 Room（`LunaDatabase`，表 `DownloadedMusicEntity`）；`DownloadStateHolder` 汇总每首歌的 `DownloadState` 供 UI 显示。已下载页的文件大小是直接读本地文件长度算出来的，不入库。

## 主屏幕小组件

「正在播放 + 最近播放」，内容和文案对标 iOS 的 `LunaWidget`，代码在 `widget/`。用 RemoteViews 而不是 Glance：内容是静态的，不用加依赖，状态变化时直接推送，进程被杀后系统仍保留最后一次的画面。

- 选择器里有小号（2×2）、中号（4×2）两个入口（`NowPlayingSmallWidget` / `NowPlayingMediumWidget`），只是默认大小不同，画法一样、都能拖动改大小。`WidgetLayout` 按尺寸决定放几行最近播放。
- **数据流**：`MediaControllerRepositoryImpl` 启动时调 `RecentPlayRecorder.attach(uiState)` → 歌曲加载成功后写 `RecentPlayRepository`（DataStore 的 `recent_tracks`，最多 4 首）并让 `WidgetCoverStore` 存一张 240px 封面 → `NowPlayingWidgetUpdater` 监听记录 / 播放状态 / 主题 / 登录状态，有变化就重画。`RecentPlayRecorder` 不能反过来依赖 `MediaControllerRepository`，否则系统每次为小组件唤醒进程都会把播放服务拉起来。
- **「是否正在播放」只放内存，不要落盘**：进程被杀时来不及写「已停止」，落盘会一直显示「正在播放」。进程重启后自然是 false；`updatePeriodMillis`（1 小时）是强杀后的兜底。
- 记录跟着账号走：`UserPreferencesDataStore.clearUser()`（主动登出和强制登出都会走）一起清掉，封面文件随后由 `retainOnly` 删除；没有登录用户时 `addRecentTrack` 不写。记录里不要放 token、带签名的音频 / 封面地址。
- 颜色取自 `paletteOf()`。Android 12+ 用 `setColorInt(浅, 深)` 把两套颜色都交给系统；更早的版本只能取重画那一刻的系统深浅，App 进程不在时切换系统深浅色，要等下次更新才变。
- 布局 XML 里的默认文字和颜色是选择器的预览（`previewLayout`），运行时全部由 `NowPlayingWidgetRenderer` 覆盖；Android 12 之前的预览用 `drawable-nodpi/widget_preview_*.webp`，改布局后要重新截图。
- **RemoteViews 只支持少数几种 View**，`Space`、`View` 都不行，编译不报错、桌面上才显示加载失败；`WidgetLayoutFilesTest` 守着这条。图标着色必须用 `android:tint`（`app:tint` 在小组件里不生效），所以布局里忽略了 lint 的 `UseAppTint`。
- 点击走 `MainActivity.openPlayerIntent()` → `LunaRoot` → `MainScaffold`：有当前歌曲就打开播放页，没有（例如进程被杀后重启）就回首页；未登录停在登录页。

## 测试

单元测试在 `app/src/test/`：ViewModel（`StandardTestDispatcher` + fake Repository）、mapper、`LrcParser`、`AutoSkipHandler`、最近播放记录与小组件状态、网络层（MockWebServer）。没有 UI 测试，`androidTest/` 只有模板文件。

- 改了 ViewModel 的构造函数或 `UiState` 字段后先跑 `:app:testDebugUnitTest`。
- 断言错误信息时比较 `UiText`，不是 `String`：`assertEquals(UiText.Dynamic("…"), state.errorMessage)`。

## 已知限制

- 界面没有自动化 UI 测试。做过一次模拟器截图检查：用临时的 debug Activity 直接渲染各 `xxxContent`（喂假数据，深/浅色主题），检查完已删除。这类 harness 没有 `NavigationSuiteScaffold`，所以看不到底部导航栏和状态栏边距的真实效果——各页真实入口的 `XxxScreen` 已经自己加了 `statusBarsPadding()`。
- 小组件没有在模拟器或真机上添加过：只用临时的 Robolectric 测试（已删除）渲染过各尺寸 / 深浅色 / 8 套主题 / 空状态（Android 14，部分在 Android 9），并走过「播放 → 暂停 → 切歌 → 换主题 → 登出」的更新流程；点击只验证到发出正确的 intent，App 内跳转没有实际点过。
- 歌单功能没有在模拟器或真机上跑过：只用临时的 Robolectric 测试（已删除）渲染过各页面，并验证了长按、歌单名经过真实路由不变。Robolectric 里「对话框 + 输入框」永远等不到静止（最普通的写法也一样），所以新建 / 改名弹窗没有自动点过。
- 还没有做的：微信登录、按自然语言描述推荐（后端有 `POST /recommendations/prompt`）。
