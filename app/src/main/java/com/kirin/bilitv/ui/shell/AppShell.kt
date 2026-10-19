package com.kirin.bilitv.ui.shell

import com.kirin.bilitv.ui.home.LocalVideoCardStrings
import com.kirin.bilitv.ui.home.rememberVideoCardStrings
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.imageLoader
import com.kirin.bilitv.R
import com.kirin.bilitv.core.auth.AuthRepository
import com.kirin.bilitv.core.cache.AppCacheManager
import com.kirin.bilitv.core.home.HomeChannelKind
import com.kirin.bilitv.core.home.HomeChannelLink
import com.kirin.bilitv.core.home.HomeChannels
import com.kirin.bilitv.core.i18n.ChineseTextConverters
import com.kirin.bilitv.core.network.VideoRepository
import com.kirin.bilitv.core.player.CodecCapabilityProbe
import com.kirin.bilitv.core.player.PlaybackCodecPreference
import com.kirin.bilitv.core.player.PlaybackRepository
import com.kirin.bilitv.core.player.PlaybackRequest
import com.kirin.bilitv.core.player.DanmakuSettingsStore
import com.kirin.bilitv.core.model.HomeSection
import com.kirin.bilitv.core.model.LiveRoomSummary
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.model.isWatchCompleted
import com.kirin.bilitv.core.model.shouldAdvanceToNextHistoryEpisode
import com.kirin.bilitv.core.settings.AppPerformancePolicy
import com.kirin.bilitv.core.settings.AppSettings
import com.kirin.bilitv.core.settings.AppSettingsStore
import com.kirin.bilitv.core.storage.SearchHistoryStore
import com.kirin.bilitv.core.storage.SessionStore
import com.kirin.bilitv.core.storage.UserSession
import com.kirin.bilitv.ui.feed.DynamicFeedScreen
import com.kirin.bilitv.ui.feed.DynamicFeedViewModel
import com.kirin.bilitv.ui.feed.HistoryFeedScreen
import com.kirin.bilitv.ui.feed.HistoryFeedViewModel
import com.kirin.bilitv.ui.feed.UserFeedFocusState
import com.kirin.bilitv.ui.home.RecommendFocusState
import com.kirin.bilitv.ui.home.RecommendScreen
import com.kirin.bilitv.ui.home.RecommendViewModel
import com.kirin.bilitv.ui.live.LiveFocusState
import com.kirin.bilitv.ui.live.LiveScreen
import com.kirin.bilitv.ui.live.LivePlayerScreen
import com.kirin.bilitv.ui.live.LiveViewModel
import com.kirin.bilitv.ui.ranking.RankingFocusState
import com.kirin.bilitv.ui.ranking.RankingScreen
import com.kirin.bilitv.ui.ranking.RankingViewModel
import com.kirin.bilitv.ui.watchlater.WatchLaterScreen
import com.kirin.bilitv.ui.watchlater.WatchLaterFocusState
import com.kirin.bilitv.ui.watchlater.WatchLaterViewModel
import com.kirin.bilitv.ui.favorite.FavoriteFocusState
import com.kirin.bilitv.ui.favorite.FavoriteScreen
import com.kirin.bilitv.ui.favorite.FavoriteViewModel
import com.kirin.bilitv.ui.i18n.LocalChineseTextConverter
import com.kirin.bilitv.ui.i18n.localizedContext
import com.kirin.bilitv.ui.input.LocalInteractionMode
import com.kirin.bilitv.ui.input.LocalInteractionProfile
import com.kirin.bilitv.ui.input.TvInteractionProfile
import com.kirin.bilitv.ui.login.AccountScreen
import com.kirin.bilitv.ui.player.PlaybackSessionViewModel
import com.kirin.bilitv.ui.detail.VideoDetailScreen
import com.kirin.bilitv.ui.player.toPlaybackRequest
import com.kirin.bilitv.ui.player.PlayerScreen
import com.kirin.bilitv.ui.search.SearchFocusState
import com.kirin.bilitv.ui.search.SearchScreen
import com.kirin.bilitv.ui.search.SearchViewModel
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.settings.SettingsScreen
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.HomeColors
import com.kirin.bilitv.ui.theme.LocalHomeColors
import java.util.Locale
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

private const val PlaybackFocusRestoreRetryCount = 8
private const val ExitConfirmWindowMs = 3_000L

private fun HomeChannelKind.toAppDestination(): AppDestination {
  return when (this) {
    HomeChannelKind.Recommend -> AppDestination.Recommend
    HomeChannelKind.Popular -> AppDestination.Hot
    HomeChannelKind.Weekly -> AppDestination.Weekly
  }
}

private fun isConstrainedTvUiDevice(): Boolean {
  val buildValues = listOf(
    Build.HARDWARE,
    Build.BOARD,
    Build.DEVICE,
    Build.PRODUCT,
    Build.MODEL,
    Build.MANUFACTURER,
    buildStringField("SOC_MODEL"),
    buildStringField("SOC_MANUFACTURER"),
  )
  val normalizedValues = buildValues.map { value -> value.orEmpty().lowercase(Locale.ROOT) }
  return normalizedValues.any { value -> value.contains("mt9655") } ||
    (normalizedValues.any { value -> value.contains("xiaomi") } &&
      normalizedValues.any { value -> value.contains("mitv-mffu1") })
}

private fun buildStringField(name: String): String {
  return runCatching {
    Build::class.java.getField(name).get(null) as? String
  }.getOrDefault("").orEmpty()
}

@Composable
internal fun BiliTvApp(
  videoRepository: VideoRepository,
  playbackRepository: PlaybackRepository,
  danmakuSettingsStore: DanmakuSettingsStore,
  playbackHttpClient: OkHttpClient,
  codecCapabilityProbe: CodecCapabilityProbe,
  authRepository: AuthRepository,
  appSettingsStore: AppSettingsStore,
  appCacheManager: AppCacheManager,
  searchHistoryStore: SearchHistoryStore,
  sessionStore: SessionStore,
  homeChannelLink: HomeChannelLink? = null,
  onHomeChannelLinkConsumed: () -> Unit = {},
  homeChannels: HomeChannels? = null,
) {
  val settings by appSettingsStore.settings.collectAsState(initial = AppSettings())
  val topTabs = remember(settings.navigationTabs) { navigationTabs(settings.navigationTabs) }
  val personalPages = remember(topTabs, settings.personalPageOrder) { personalDestinations(topTabs, settings.personalPageOrder) }
  // The library chip the user last stood on, so the 我的 rail item reopens it.
  var lastLibraryDestination by rememberSaveable { mutableStateOf<AppDestination?>(null) }
  val context = LocalContext.current
  val windowFocused = LocalWindowInfo.current.isWindowFocused
  val localizedContext = remember(context, settings.chineseTextVariant) {
    context.localizedContext(settings.chineseTextVariant)
  }
  val textConverter = remember(settings.chineseTextVariant) {
    ChineseTextConverters.forVariant(settings.chineseTextVariant)
  }
  val userSession by sessionStore.session.collectAsState(initial = UserSession())
  val interactionProfile = TvInteractionProfile
  val interactionMode = interactionProfile.legacyMode
  val codecCapability = remember(codecCapabilityProbe) { codecCapabilityProbe.probe() }
  val autoConfirmOnFocus = true
  val autoRefreshOnSwitch = settings.autoRefreshOnSwitch
  val constrainedTvUiDevice = remember { isConstrainedTvUiDevice() }
  val performancePolicy = remember(settings.visualPerformanceMode, constrainedTvUiDevice) {
    AppPerformancePolicy.fromSettings(
      settings = settings,
      constrainedTvUi = constrainedTvUiDevice,
    )
  }
  val homeColors = HomeColors
  val effectivePlaybackCodecPreference = if (settings.lowSpecMode) {
    PlaybackCodecPreference.H264
  } else {
    settings.playbackCodecPreference
  }
  val recommendViewModel: RecommendViewModel = viewModel(
    factory = remember(videoRepository) {
      RecommendViewModel.factory(videoRepository)
    },
  )
  val rankingViewModel: RankingViewModel = viewModel(
    factory = remember(videoRepository) {
      RankingViewModel.factory(videoRepository)
    },
  )
  val liveViewModel: LiveViewModel = viewModel(
    factory = remember(videoRepository) {
      LiveViewModel.factory(videoRepository)
    },
  )
  val watchLaterViewModel: WatchLaterViewModel = viewModel(
    factory = remember(videoRepository) {
      WatchLaterViewModel.factory(videoRepository)
    },
  )
  val favoriteViewModel: FavoriteViewModel = viewModel(
    factory = remember(videoRepository) {
      FavoriteViewModel.factory(videoRepository)
    },
  )
  val searchViewModel: SearchViewModel = viewModel(
    factory = remember(videoRepository, searchHistoryStore) {
      SearchViewModel.factory(
        videoRepository = videoRepository,
        searchHistoryStore = searchHistoryStore,
      )
    },
  )
  val dynamicFeedViewModel: DynamicFeedViewModel = viewModel(
    factory = remember(videoRepository) {
      DynamicFeedViewModel.factory(videoRepository)
    },
  )
  val historyFeedViewModel: HistoryFeedViewModel = viewModel(
    factory = remember(videoRepository) {
      HistoryFeedViewModel.factory(videoRepository)
    },
  )
  val playbackSessionViewModel: PlaybackSessionViewModel = viewModel(
    factory = PlaybackSessionViewModel.Factory,
  )
  val playbackRequest by playbackSessionViewModel.activeRequest.collectAsState()
  val navigationViewModel: AppShellNavigationViewModel = viewModel()
  val navigationState by navigationViewModel.state.collectAsState()
  val selectedDestination = navigationState.selectedDestination
  val visitedDestinations = navigationState.visitedDestinations
  val accountSelected = navigationState.accountSelected
  val detailEntry = navigationState.details.lastOrNull()
  if (selectedDestination in personalPages && lastLibraryDestination != selectedDestination) {
    lastLibraryDestination = selectedDestination
  }
  val detailStateHolder = rememberSaveableStateHolder()
  val libraryPageStates = remember(userSession.mid, userSession.isLoggedIn) { mutableMapOf<AppDestination, PersonalLibraryPageState>() }
  val coroutineScope = rememberCoroutineScope()
  val shellFocusState = remember { AppShellFocusState() }
  val personalAccountFocusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
  val recommendFocusState = remember { RecommendFocusState() }
  val rankingFocusState = remember { RankingFocusState() }
  val liveFocusState = remember { LiveFocusState() }
  val dynamicFeedFocusState = remember { UserFeedFocusState() }
  val historyFeedFocusState = remember { UserFeedFocusState() }
  val watchLaterFocusState = remember { WatchLaterFocusState() }
  val favoriteFocusState = remember { FavoriteFocusState() }
  val searchFocusState = remember { SearchFocusState() }
  var initialHomeFocusPending by remember { mutableStateOf(true) }
  var shellEntryFocusPending by remember {
    mutableStateOf(playbackRequest == null)
  }
  var recommendManualRefreshKey by rememberSaveable { mutableStateOf(0) }
  var rankingManualRefreshKey by rememberSaveable { mutableStateOf(0) }
  var liveManualRefreshKey by rememberSaveable { mutableStateOf(0) }
  var dynamicManualRefreshKey by rememberSaveable { mutableStateOf(0) }
  var historyManualRefreshKey by rememberSaveable { mutableStateOf(0) }
  var watchLaterManualRefreshKey by rememberSaveable { mutableStateOf(0) }
  var favoriteManualRefreshKey by rememberSaveable { mutableStateOf(0) }
  var lastAppExitBackPressMs by remember { mutableStateOf(0L) }
  var appExitConfirmToast by remember { mutableStateOf<Toast?>(null) }
  var cacheSizeBytes by remember { mutableStateOf<Long?>(null) }
  var livePlaybackRoom by remember { mutableStateOf<LiveRoomSummary?>(null) }
  // Bumped by each external link: the player reads its request once, so a new link needs a new player.
  var linkPlaybackGeneration by rememberSaveable { mutableStateOf(0) }

  LaunchedEffect(performancePolicy.imageMemoryCacheEnabled) {
    if (!performancePolicy.imageMemoryCacheEnabled) {
      context.imageLoader.memoryCache?.clear()
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      appExitConfirmToast?.cancel()
    }
  }

  fun showAppExitConfirmToast() {
    appExitConfirmToast?.cancel()
    appExitConfirmToast = Toast.makeText(localizedContext, R.string.app_exit_confirm_toast, Toast.LENGTH_SHORT).also { toast ->
      toast.show()
    }
  }

  fun cancelAppExitConfirmToast() {
    appExitConfirmToast?.cancel()
    appExitConfirmToast = null
  }

  fun refreshCacheSize() {
    coroutineScope.launch {
      cacheSizeBytes = appCacheManager.cacheSizeBytes()
    }
  }

  fun requestManualRefresh(destination: AppDestination) {
    when (destination) {
      AppDestination.Recommend,
      AppDestination.Hot -> recommendManualRefreshKey += 1
      AppDestination.Ranking -> rankingManualRefreshKey += 1
      AppDestination.Live -> liveManualRefreshKey += 1
      AppDestination.Dynamic -> dynamicManualRefreshKey += 1
      AppDestination.History -> historyManualRefreshKey += 1
      AppDestination.WatchLater -> watchLaterManualRefreshKey += 1
      AppDestination.Favorite -> favoriteManualRefreshKey += 1
      else -> Unit
    }
  }

  fun selectDestination(destination: AppDestination) {
    if (selectedDestination == AppDestination.Search && destination != AppDestination.Search) {
      searchViewModel.clear()
      searchFocusState.clear()
    }
    val destinationChanged = selectedDestination != destination
    if (!destinationChanged) {
      requestManualRefresh(destination)
    }
    navigationViewModel.selectDestination(destination)
  }

  fun handleHomeChannelLink(link: HomeChannelLink) {
    val destination = link.kind.toAppDestination()
    navigationViewModel.clearDetails()
    livePlaybackRoom = null
    playbackSessionViewModel.clear()
    selectDestination(destination)
    shellEntryFocusPending = true
    val bvid = link.bvid
    if (bvid != null) {
      linkPlaybackGeneration += 1
      playbackSessionViewModel.startOrUpdate(
        PlaybackRequest(
          bvid = bvid,
          cid = 0L,
          title = "",
        ),
      )
    } else {
      shellFocusState.requestContentFocusRestore(destination)
    }
  }


  fun requestSidebarFocus(): Boolean {
    return runCatching {
      when (val selection = railSelectionFor(selectedDestination, accountSelected, topTabs)) {
        RailSelection.Account -> shellFocusState.accountFocusRequester.requestFocus()
        is RailSelection.Item -> shellFocusState.navFocusRequesters.getValue(selection.destination).requestFocus()
      }
    }.getOrDefault(false)
  }


  LaunchedEffect(userSession.isLoggedIn, userSession.face, userSession.uname) {
    if (userSession.isLoggedIn && (userSession.face.isNullOrBlank() || userSession.uname.isNullOrBlank())) {
      runCatching {
        authRepository.refreshUserProfile()
      }
    }
  }

  LaunchedEffect(selectedDestination) {
    if (selectedDestination == AppDestination.Settings) {
      refreshCacheSize()
    }
  }

  CompositionLocalProvider(
    LocalNavigationTabs provides topTabs,
    LocalPersonalPageOrder provides settings.personalPageOrder,
    LocalContext provides localizedContext,
    LocalBiliPerformancePolicy provides performancePolicy,
	    LocalChineseTextConverter provides textConverter,
	    LocalInteractionProfile provides interactionProfile,
	    LocalInteractionMode provides interactionMode,
    LocalHomeColors provides homeColors,
  ) {
  // Resolved inside the localized context so cards follow the chosen Chinese variant.
  CompositionLocalProvider(LocalVideoCardStrings provides rememberVideoCardStrings()) {
    val activePlaybackRequest = playbackRequest
    LaunchedEffect(homeChannelLink) {
      val link = homeChannelLink ?: return@LaunchedEffect
      handleHomeChannelLink(link)
      onHomeChannelLinkConsumed()
    }
    LaunchedEffect(
      shellEntryFocusPending,
      windowFocused,
      activePlaybackRequest,
      selectedDestination,
      accountSelected,
    ) {
      if (!shellEntryFocusPending || !windowFocused || activePlaybackRequest != null || detailEntry != null) {
        return@LaunchedEffect
      }
      // Returning to a page restores focus to its card; parking it on the rail first flashes the rail item.
      if (!accountSelected && (shellFocusState.restoreFocusRequestKeyFor(selectedDestination) != 0 ||
          shellFocusState.pendingContentFocusDestination == selectedDestination)) {
        shellEntryFocusPending = false
        return@LaunchedEffect
      }
      repeat(PlaybackFocusRestoreRetryCount) {
        withFrameNanos { }
        val focused = runCatching {
          requestSidebarFocus()
        }.getOrDefault(false)
        if (focused) {
          shellEntryFocusPending = false
          return@LaunchedEffect
        }
      }
      shellEntryFocusPending = false
    }

    LaunchedEffect(activePlaybackRequest, shellFocusState.pendingContentFocusDestination, selectedDestination, accountSelected) {
      if (activePlaybackRequest != null || detailEntry != null || livePlaybackRoom != null) {
        return@LaunchedEffect
      }
      val destination = shellFocusState.pendingContentFocusDestination ?: return@LaunchedEffect
      if (accountSelected || selectedDestination != destination) {
        return@LaunchedEffect
      }
      repeat(PlaybackFocusRestoreRetryCount) {
        withFrameNanos { }
        if (shellFocusState.requestDestinationFocus(destination)) {
          shellFocusState.clearPendingContentFocusDestination()
          return@LaunchedEffect
        }
      }
    }

    fun startPlaybackFromDetail(video: VideoSummary, forceStartPosition: Boolean) {
      playbackSessionViewModel.startOrUpdate(video.toPlaybackRequest(forceStartPosition))
    }

    when {
      activePlaybackRequest != null -> key(linkPlaybackGeneration) { PlayerScreen(
              request = activePlaybackRequest,
              initialMetadata = detailEntry?.pageState?.metadata?.value,
              initialComments = detailEntry?.takeIf { it.video.bvid == activePlaybackRequest.bvid }?.pageState?.comments?.value,
              initialRelated = detailEntry?.takeIf { it.video.bvid == activePlaybackRequest.bvid }?.pageState?.related?.value,
              videoRepository = videoRepository,
              playbackRepository = playbackRepository,
              danmakuSettingsStore = danmakuSettingsStore,
              playbackHttpClient = playbackHttpClient,
              playbackCodecPreference = effectivePlaybackCodecPreference,
              playbackQualityPreference = settings.playbackQualityPreference,
              seekPreviewSpritesEnabled = settings.seekPreviewSpritesEnabled,
              airJumpAssistantEnabled = settings.airJumpAssistantEnabled,
              confirmPlaybackExit = settings.confirmPlaybackExit,
              autoPlayNextEpisode = settings.autoPlayNextEpisode,
              autoPlayRelatedVideo = settings.autoPlayRelatedVideo,
              autoReturnHomeOnCompletion = settings.autoReturnHomeOnCompletion,
              showClock = settings.showClock,
              isLoggedIn = userSession.isLoggedIn,
              captureExitFrame = false,
              onExitFrameReady = {},
              onPlaybackRequestChanged = playbackSessionViewModel::startOrUpdate,
              onBack = {
                playbackSessionViewModel.clear()
                if (detailEntry == null) {
                  shellEntryFocusPending = true
                  shellFocusState.requestContentFocusRestore(selectedDestination)
                }
              },
            ) }
      livePlaybackRoom != null -> LivePlayerScreen(
          room = livePlaybackRoom!!,
          videoRepository = videoRepository,
          playbackHttpClient = playbackHttpClient,
          onBack = {
            livePlaybackRoom = null
            shellEntryFocusPending = true
            shellFocusState.requestContentFocusRestore(selectedDestination)
          },
        )
      else -> {
        Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
          HomeAppBackground()
        }
        if (detailEntry != null) {
          val detailKey = "${navigationState.details.size}-${detailEntry.video.bvid}-${detailEntry.video.seasonId}"
          detailStateHolder.SaveableStateProvider(detailKey) {
          VideoDetailScreen(
            video = detailEntry.video,
            pageState = detailEntry.pageState,
            request = detailEntry.video.toPlaybackRequest(detailEntry.forceStartPosition),
            playbackRepository = playbackRepository,
            videoRepository = videoRepository,
            isLoggedIn = userSession.isLoggedIn,
            onPlay = { video, forceStart -> startPlaybackFromDetail(video, forceStart) },
            onRelatedSelected = { navigationViewModel.openDetail(it) },
            onBack = {
              navigationViewModel.closeDetail()
              detailStateHolder.removeState(detailKey)
              if (navigationViewModel.state.value.details.isEmpty()) {
                shellEntryFocusPending = true
                shellFocusState.requestContentFocusRestore(selectedDestination)
              }
            },
          )
          }
        } else {
        BackHandler(
          enabled = true,
        ) {
          val now = SystemClock.elapsedRealtime()
          if (now - lastAppExitBackPressMs <= ExitConfirmWindowMs) {
            cancelAppExitConfirmToast()
            context.findActivity()?.finish()
          } else {
            lastAppExitBackPressMs = now
            showAppExitConfirmToast()
          }
        }
        val destinationFocusRequester = if (accountSelected) {
          personalAccountFocusRequester
        } else {
          when (selectedDestination) {
            AppDestination.Recommend,
            AppDestination.Hot,
            AppDestination.Live,
            AppDestination.Ranking -> shellFocusState.contentFocusRequester
            AppDestination.Search -> shellFocusState.searchFocusRequester
            AppDestination.Dynamic -> shellFocusState.dynamicFocusRequester
            AppDestination.History -> shellFocusState.historyFocusRequester
            AppDestination.WatchLater -> shellFocusState.watchLaterFocusRequester
            AppDestination.Favorite -> shellFocusState.favoriteFocusRequester
            AppDestination.Settings -> shellFocusState.settingsFocusRequester
            else -> shellFocusState.contentFocusRequester
          }
        }

        AdaptiveAppScaffold(
          selectedDestination = selectedDestination,
          accountSelected = accountSelected,
          userSession = userSession,
          autoConfirmOnFocus = autoConfirmOnFocus && !shellEntryFocusPending,
          accountFocusRequester = shellFocusState.accountFocusRequester,
          navFocusRequesters = shellFocusState.navFocusRequesters,
          // Library pages enter through their chip row; everything else straight into the page.
          contentFocusRequester = if (!accountSelected && selectedDestination in personalPages) {
            shellFocusState.accountContentFocusRequester
          } else destinationFocusRequester,
          onAccountSelected = { navigationViewModel.selectAccount() },
          onDestinationSelected = { destination ->
            if (destination == AppDestination.Library) {
              if (selectedDestination !in personalPages || accountSelected) {
                selectDestination(lastLibraryDestination.takeIf { it in personalPages } ?: personalPages.first())
              }
            } else {
              selectDestination(destination)
            }
          },
          onBackToRail = { requestSidebarFocus() },
          shouldAutoConfirmDestination = { destination ->
            shouldAutoConfirmDestinationOnFocus(
              autoConfirmOnFocus = autoConfirmOnFocus,
              destinationVisited = destination in visitedDestinations,
              startupFocusPending = shellEntryFocusPending,
            )
          },
        ) {
          val destinationContent: @Composable () -> Unit = {
            detailStateHolder.SaveableStateProvider("destination-${selectedDestination.name}") {
when (selectedDestination) {
                AppDestination.Recommend,
                AppDestination.Hot -> RecommendScreen(
                  viewModel = recommendViewModel,
                  focusState = recommendFocusState,
                  firstItemFocusRequester = shellFocusState.contentFocusRequester,
                  enabledHomeSections = setOf(HomeSection.Recommend, HomeSection.Popular),
                  sectionOverride = if (selectedDestination == AppDestination.Hot) HomeSection.Popular else HomeSection.Recommend,
                  autoConfirmOnFocus = autoConfirmOnFocus,
                  autoRefreshOnSwitch = autoRefreshOnSwitch,
                  manualRefreshKey = recommendManualRefreshKey,
                  restoreFocusRequestKey = shellFocusState.restoreFocusRequestKeyFor(selectedDestination),
                  onRestoreFocusHandled = { key ->
                    shellFocusState.clearFocusRestoreRequest(selectedDestination, key)
                  },
                  requestInitialFocus = initialHomeFocusPending && windowFocused && !shellEntryFocusPending,
                  onInitialFocusRequested = {
                    initialHomeFocusPending = false
                  },
                  onMoveLeftToNav = ::requestSidebarFocus,
                  onVideoSelected = { video ->
                    navigationViewModel.openDetail(video)
                  },
                )
                AppDestination.Live -> LiveScreen(
                  viewModel = liveViewModel,
                  focusState = liveFocusState,
                  autoRefreshOnSwitch = autoRefreshOnSwitch,
                  manualRefreshKey = liveManualRefreshKey,
                  firstItemFocusRequester = shellFocusState.contentFocusRequester,
                  restoreFocusRequestKey = shellFocusState.restoreFocusRequestKeyFor(AppDestination.Live),
                  onRestoreFocusHandled = { key ->
                    shellFocusState.clearFocusRestoreRequest(AppDestination.Live, key)
                  },
                  onMoveLeftToNav = ::requestSidebarFocus,
                  onRoomSelected = { room ->
                    livePlaybackRoom = room
                  },
                )
                AppDestination.Ranking -> RankingScreen(
                  viewModel = rankingViewModel,
                  focusState = rankingFocusState,
                  autoRefreshOnSwitch = autoRefreshOnSwitch,
                  manualRefreshKey = rankingManualRefreshKey,
                  firstItemFocusRequester = shellFocusState.contentFocusRequester,
                  restoreFocusRequestKey = shellFocusState.restoreFocusRequestKeyFor(AppDestination.Ranking),
                  onRestoreFocusHandled = { key ->
                    shellFocusState.clearFocusRestoreRequest(AppDestination.Ranking, key)
                  },
                  onMoveLeftToNav = ::requestSidebarFocus,
                  onVideoSelected = { video ->
                    navigationViewModel.openDetail(video)
                  },
                )
                AppDestination.Search -> SearchScreen(
                  onLiveSelected = { livePlaybackRoom = it },
                  viewModel = searchViewModel,
                  focusState = searchFocusState,
                  firstItemFocusRequester = shellFocusState.searchFocusRequester,
                  restoreFocusRequestKey = shellFocusState.restoreFocusRequestKeyFor(AppDestination.Search),
                  onRestoreFocusHandled = { key ->
                    shellFocusState.clearFocusRestoreRequest(AppDestination.Search, key)
                  },
                  onMoveLeftToNav = ::requestSidebarFocus,
                  onVideoSelected = { video ->
                    navigationViewModel.openDetail(video)
                  },
                )
                AppDestination.History -> HistoryFeedScreen(
                  viewModel = historyFeedViewModel,
                  isLoggedIn = userSession.isLoggedIn,
                  focusState = historyFeedFocusState,
                  autoRefreshOnSwitch = autoRefreshOnSwitch,
                  manualRefreshKey = historyManualRefreshKey,
                  firstItemFocusRequester = shellFocusState.historyFocusRequester,
                  restoreFocusRequestKey = shellFocusState.restoreFocusRequestKeyFor(AppDestination.History),
                  onRestoreFocusHandled = { key ->
                    shellFocusState.clearFocusRestoreRequest(AppDestination.History, key)
                  },
                  onMoveLeftToNav = ::requestSidebarFocus,
                  onVideoSelected = { video ->
                    navigationViewModel.openDetail(video, forceStartPosition = true)
                  },
                )
                AppDestination.WatchLater -> WatchLaterScreen(
                  viewModel = watchLaterViewModel,
                  focusState = watchLaterFocusState,
                  isLoggedIn = userSession.isLoggedIn,
                  autoRefreshOnSwitch = autoRefreshOnSwitch,
                  manualRefreshKey = watchLaterManualRefreshKey,
                  firstItemFocusRequester = shellFocusState.watchLaterFocusRequester,
                  restoreFocusRequestKey = shellFocusState.restoreFocusRequestKeyFor(AppDestination.WatchLater),
                  onRestoreFocusHandled = { key ->
                    shellFocusState.clearFocusRestoreRequest(AppDestination.WatchLater, key)
                  },
                  onMoveLeftToNav = ::requestSidebarFocus,
                  onVideoSelected = { video ->
                    navigationViewModel.openDetail(video, forceStartPosition = true)
                  },
                )
                AppDestination.Favorite -> FavoriteScreen(
                  viewModel = favoriteViewModel,
                  focusState = favoriteFocusState,
                  isLoggedIn = userSession.isLoggedIn,
                  autoConfirmOnFocus = autoConfirmOnFocus,
                  autoRefreshOnSwitch = autoRefreshOnSwitch,
                  manualRefreshKey = favoriteManualRefreshKey,
                  firstItemFocusRequester = shellFocusState.favoriteFocusRequester,
                  restoreFocusRequestKey = shellFocusState.restoreFocusRequestKeyFor(AppDestination.Favorite),
                  onRestoreFocusHandled = { key ->
                    shellFocusState.clearFocusRestoreRequest(AppDestination.Favorite, key)
                  },
                  onMoveLeftToNav = ::requestSidebarFocus,
                  onVideoSelected = { video ->
                    navigationViewModel.openDetail(video)
                  },
                )
                AppDestination.Dynamic -> DynamicFeedScreen(
                  viewModel = dynamicFeedViewModel,
                  isLoggedIn = userSession.isLoggedIn,
                  focusState = dynamicFeedFocusState,
                  autoRefreshOnSwitch = autoRefreshOnSwitch,
                  manualRefreshKey = dynamicManualRefreshKey,
                  firstItemFocusRequester = shellFocusState.dynamicFocusRequester,
                  restoreFocusRequestKey = shellFocusState.restoreFocusRequestKeyFor(AppDestination.Dynamic),
                  onRestoreFocusHandled = { key ->
                    shellFocusState.clearFocusRestoreRequest(AppDestination.Dynamic, key)
                  },
                  onMoveLeftToNav = ::requestSidebarFocus,
                  onVideoSelected = { video ->
                    navigationViewModel.openDetail(video)
                  },
                )
                AppDestination.FollowBangumi, AppDestination.FollowUps, AppDestination.Weekly ->
                  PersonalLibraryScreen(selectedDestination, videoRepository, userSession.isLoggedIn,
                    shellFocusState.contentFocusRequester, ::requestSidebarFocus,
                    onVideoSelected = { navigationViewModel.openDetail(it) },
                    pageState = libraryPageStates.getOrPut(selectedDestination) { PersonalLibraryPageState() })
                // Library is only a rail slot; its pages are resolved before reaching here.
                AppDestination.Library -> Unit
                AppDestination.Settings -> SettingsScreen(
                  settings = settings,
                  cacheSizeText = cacheSizeBytes?.let(::formatCacheSize) ?: stringResource(R.string.settings_clear_cache_calculating),
                  codecCapability = codecCapability,
                  firstItemFocusRequester = shellFocusState.settingsFocusRequester,
                  onMoveLeftToNav = ::requestSidebarFocus,
                  onVisualPerformanceModeChange = { mode ->
                    coroutineScope.launch {
                      appSettingsStore.setVisualPerformanceMode(mode)
                    }
                  },
                  onChineseTextVariantChange = { variant ->
                    coroutineScope.launch {
                      appSettingsStore.setChineseTextVariant(variant)
                    }
                  },
                  onClearCache = {
                    coroutineScope.launch {
                      val result = appCacheManager.clearCache()
                      cacheSizeBytes = appCacheManager.cacheSizeBytes()
                      Toast.makeText(
                        localizedContext,
                        localizedContext.getString(R.string.settings_clear_cache_done, formatCacheSize(result.clearedBytes)),
                        Toast.LENGTH_SHORT,
                      ).show()
                    }
                  },
                  onSeekPreviewSpritesEnabledChange = { enabled ->
                    coroutineScope.launch {
                      appSettingsStore.setSeekPreviewSpritesEnabled(enabled)
                    }
                  },
                  onPlaybackQualityPreferenceChange = { preference ->
                    coroutineScope.launch {
                      appSettingsStore.setPlaybackQualityPreference(preference)
                    }
                  },
                  onPlaybackCodecPreferenceChange = { preference ->
                    coroutineScope.launch {
                      appSettingsStore.setPlaybackCodecPreference(preference)
                    }
                  },
                  onAirJumpAssistantEnabledChange = { enabled ->
                    coroutineScope.launch {
                      appSettingsStore.setAirJumpAssistantEnabled(enabled)
                    }
                  },
                  onConfirmPlaybackExitChange = { enabled ->
                    coroutineScope.launch {
                      appSettingsStore.setConfirmPlaybackExit(enabled)
                    }
                  },
                  onAutoPlayNextEpisodeChange = { enabled ->
                    coroutineScope.launch {
                      appSettingsStore.setAutoPlayNextEpisode(enabled)
                    }
                  },
                  onAutoPlayRelatedVideoChange = { enabled ->
                    coroutineScope.launch {
                      appSettingsStore.setAutoPlayRelatedVideo(enabled)
                    }
                  },
                  onAutoReturnHomeOnCompletionChange = { enabled ->
                    coroutineScope.launch {
                      appSettingsStore.setAutoReturnHomeOnCompletion(enabled)
                    }
                  },
                  onShowClockChange = { enabled ->
                    coroutineScope.launch {
                      appSettingsStore.setShowClock(enabled)
                    }
                  },
                  onNavigationLayoutChange = { tabs, personal ->
                    coroutineScope.launch { appSettingsStore.setNavigationLayout(tabs, personal) }
                  },
                  onAutoRefreshOnSwitchChange = { enabled ->
                    coroutineScope.launch {
                      appSettingsStore.setAutoRefreshOnSwitch(enabled)
                    }
                  },
                  homeChannels = homeChannels,

	                )
              }
            }
          }
          when {
            accountSelected -> AccountScreen(userSession, authRepository, personalAccountFocusRequester)
            selectedDestination in personalPages -> LibraryScreen(
              pages = personalPages,
              selectedDestination = selectedDestination,
              chipFocusRequester = shellFocusState.accountContentFocusRequester,
              contentFocusRequester = destinationFocusRequester,
              railFocusRequester = shellFocusState.navFocusRequesters.getValue(AppDestination.Library),
              onDestinationSelected = ::selectDestination,
              content = destinationContent,
            )
            else -> destinationContent()
          }
        }
        }
        }
      }
    }
  }
  }
}

private tailrec fun Context.findActivity(): Activity? {
  return when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }
}

private fun formatCacheSize(bytes: Long): String {
  val safeBytes = bytes.coerceAtLeast(0L)
  val mb = safeBytes / (1024.0 * 1024.0)
  return if (mb >= 1.0) {
    String.format(Locale.US, "%.1f MB", mb)
  } else {
    String.format(Locale.US, "%.0f KB", safeBytes / 1024.0)
  }
}

// The window background already paints the canvas; drawing it again here costs a full-screen fill per frame.
@Composable
private fun HomeAppBackground() = Unit
