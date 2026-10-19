package com.kirin.bilitv.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.kirin.bilitv.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kirin.bilitv.R
import com.kirin.bilitv.core.model.HomeSection
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.ui.common.FeedStatusScreen
import com.kirin.bilitv.ui.common.VideoGridSkeleton
import com.kirin.bilitv.ui.input.InteractionMode
import com.kirin.bilitv.ui.input.LocalInteractionMode
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.BiliMotion
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.LocalHomeColors

@Stable
internal class RecommendFocusState {
  var focusedVideoIndex by mutableIntStateOf(0)
  var focusedVideoKey by mutableStateOf("")
  var focusedSectionKey by mutableStateOf(HomeSection.Recommend.key)
  private val sectionFocusedVideoIndices = mutableStateMapOf<String, Int>()
  private val sectionFocusedVideoKeys = mutableStateMapOf<String, String>()

  fun focusedIndexFor(sectionKey: String): Int {
    return sectionFocusedVideoIndices[sectionKey] ?: 0
  }
  fun focusedKeyFor(sectionKey: String): String {
    return sectionFocusedVideoKeys[sectionKey].orEmpty()
  }

  fun recordFocusedVideo(section: HomeSection, index: Int, video: VideoSummary) {
    focusedSectionKey = section.key
    focusedVideoIndex = index
    focusedVideoKey = video.focusRestoreKey()
    sectionFocusedVideoIndices[section.key] = index
    sectionFocusedVideoKeys[section.key] = video.focusRestoreKey()
  }

  fun reset() {
    focusedVideoIndex = 0
    focusedVideoKey = ""
    focusedSectionKey = HomeSection.Recommend.key
    sectionFocusedVideoIndices.clear()
    sectionFocusedVideoKeys.clear()
  }
}

@Composable
internal fun RecommendScreen(
  viewModel: RecommendViewModel,
  focusState: RecommendFocusState,
  firstItemFocusRequester: FocusRequester,
  enabledHomeSections: Set<HomeSection>,
  sectionOverride: HomeSection? = null,
  autoConfirmOnFocus: Boolean,
  autoRefreshOnSwitch: Boolean,
  manualRefreshKey: Int,
  restoreFocusRequestKey: Int,
  onRestoreFocusHandled: (Int) -> Unit,
  requestInitialFocus: Boolean,
  onInitialFocusRequested: () -> Unit,
  onMoveLeftToNav: () -> Boolean,
  onVideoSelected: (VideoSummary) -> Unit,
) {
  val viewState by viewModel.viewState.collectAsStateWithLifecycle()
  val sections = viewState.sections
  val forcedSection = sectionOverride?.takeIf { section -> section in sections }
  val selectedSectionKey = forcedSection?.key
    ?: viewState.selectedSectionKey.takeIf { key -> sections.any { section -> section.key == key } }
    ?: sections.first().key
  val activeSectionKey = forcedSection?.key
    ?: viewState.activeSectionKey.takeIf { key -> sections.any { section -> section.key == key } }
    ?: selectedSectionKey
  val selectedSection = sections.firstOrNull { section -> section.key == selectedSectionKey } ?: sections.first()
  val activeSection = sections.firstOrNull { section -> section.key == activeSectionKey } ?: selectedSection
  val selectedSectionFocusRequester = remember { FocusRequester() }
  val state = viewState.sectionStates[activeSection.key] ?: RecommendState.Loading

  fun resetFocusAndSelectSection(section: HomeSection, forceRefresh: Boolean) {
    focusState.reset()
    viewModel.selectSection(section = section, forceRefresh = forceRefresh)
  }

  LaunchedEffect(enabledHomeSections) {
    viewModel.setEnabledHomeSections(enabledHomeSections)
  }
  LaunchedEffect(sectionOverride, sections) {
    val section = sectionOverride?.takeIf { candidate -> candidate in sections }
    if (section != null && viewState.activeSectionKey != section.key) {
      viewModel.selectSection(section = section, forceRefresh = false)
    }
  }

  LaunchedEffect(viewModel, manualRefreshKey) {
    if (viewModel.refreshForManualKey(manualRefreshKey)) {
      focusState.reset()
    }
  }

  if (LocalInteractionMode.current == InteractionMode.Tv) {
    TvBrowseHome(
      sections = sections,
      activeSectionKey = activeSection.key,
      showSectionTitle = sectionOverride == null && activeSection != HomeSection.Recommend,
      sectionStates = viewState.sectionStates,
      focusState = focusState,
      firstItemFocusRequester = firstItemFocusRequester,
      restoreFocusRequestKey = restoreFocusRequestKey,
      onRestoreFocusHandled = onRestoreFocusHandled,
      requestInitialFocus = requestInitialFocus,
      onInitialFocusRequested = onInitialFocusRequested,
      onMoveLeftToNav = onMoveLeftToNav,
      sectionFocusRequester = if (sectionOverride == null && sections.size > 1) {
        selectedSectionFocusRequester
      } else {
        null
      },
      headerContent = if (sectionOverride == null && sections.size > 1) {
        {
          RecommendHeader(
            sections = sections,
            selectedSection = selectedSection,
            autoConfirmOnFocus = autoConfirmOnFocus,
            shouldAutoRefreshOnFocus = autoRefreshOnSwitch,
            isSectionLoaded = { section -> section.key in viewState.loadedSectionKeys },
            selectedSectionFocusRequester = selectedSectionFocusRequester,
            onMoveLeftToNav = onMoveLeftToNav,
            onMoveUpToNav = onMoveLeftToNav,
            onSectionSelected = { section ->
              resetFocusAndSelectSection(section = section, forceRefresh = true)
            },
            onSectionFocused = { section ->
              viewModel.previewSection(section)
              val sectionLoaded = section.key in viewState.loadedSectionKeys
              val shouldLoad = autoRefreshOnSwitch || !sectionLoaded
              if (shouldLoad) {
                resetFocusAndSelectSection(
                  section = section,
                  forceRefresh = autoRefreshOnSwitch && sectionLoaded,
                )
              } else if (autoConfirmOnFocus) {
                focusState.reset()
                viewModel.activateSection(section)
              }
            },
          )
        }
      } else {
        null
      },
      onSectionComposed = viewModel::loadSectionIfNeeded,
      onSectionFocused = { section ->
        val current = viewModel.viewState.value
        val sectionLoaded = section.key in current.loadedSectionKeys
        val sectionChanged = current.activeSectionKey != section.key
        viewModel.previewSection(section)
        if (!sectionLoaded) {
          viewModel.selectSection(section = section, forceRefresh = false)
        } else if (sectionChanged && autoRefreshOnSwitch) {
          viewModel.selectSection(section = section, forceRefresh = true)
        } else if (sectionChanged) {
          viewModel.activateSection(section)
        }
      },
      onSectionRetry = { section ->
        viewModel.selectSection(section = section, forceRefresh = true)
      },
      onFocusedIndexChange = { section, index, video ->
        focusState.recordFocusedVideo(section = section, index = index, video = video)
      },
      onLoadMore = viewModel::loadNextPage,
      onVideoSelected = onVideoSelected,
    )
  } else {
    Column(
      modifier = Modifier.fillMaxSize(),
    ) {
      RecommendHeader(
        sections = sections,
        selectedSection = selectedSection,
        autoConfirmOnFocus = autoConfirmOnFocus,
        shouldAutoRefreshOnFocus = autoRefreshOnSwitch,
        isSectionLoaded = { section -> section.key in viewState.loadedSectionKeys },
        selectedSectionFocusRequester = selectedSectionFocusRequester,
        onMoveLeftToNav = onMoveLeftToNav,
        onMoveUpToNav = onMoveLeftToNav,
        onSectionSelected = { section ->
          resetFocusAndSelectSection(section = section, forceRefresh = true)
        },
        onSectionFocused = { section ->
          viewModel.previewSection(section)
          val sectionLoaded = section.key in viewState.loadedSectionKeys
          val shouldLoad = autoRefreshOnSwitch || !sectionLoaded
          if (shouldLoad) {
            resetFocusAndSelectSection(
              section = section,
              forceRefresh = autoRefreshOnSwitch && sectionLoaded,
            )
          } else if (autoConfirmOnFocus) {
            focusState.reset()
            viewModel.activateSection(section)
          }
        },
      )
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(top = BiliSpacing.Xs),
      ) {
        when (val currentState = state) {
          RecommendState.Loading -> VideoGridSkeleton()
          RecommendState.Empty -> FeedStatusScreen(message = stringResource(R.string.recommend_empty))
          is RecommendState.Failed -> FeedStatusScreen(
            message = stringResource(R.string.recommend_failed_with_message, currentState.message),
            actionLabel = stringResource(R.string.action_retry),
            onAction = {
              resetFocusAndSelectSection(section = activeSection, forceRefresh = true)
            },
          )
          is RecommendState.Success -> {
            val restoredFocusIndex = currentState.videos.resolveFocusIndex(
              focusKey = focusState.focusedVideoKey,
              fallbackIndex = focusState.focusedVideoIndex,
            )
            RecommendGrid(
              videos = currentState.videos,
              firstItemFocusRequester = firstItemFocusRequester,
              selectedSectionFocusRequester = selectedSectionFocusRequester,
              restoredFocusIndex = restoredFocusIndex,
              restoreFocusRequestKey = restoreFocusRequestKey,
              onRestoreFocusHandled = onRestoreFocusHandled,
              requestInitialFocus = requestInitialFocus,
              onInitialFocusRequested = onInitialFocusRequested,
              onFocusedIndexChange = { index, video ->
                focusState.focusedVideoIndex = index
                focusState.focusedVideoKey = video.focusRestoreKey()
              },
              onLoadMore = {
                viewModel.loadNextPage(activeSection)
              },
              onRefresh = {
                focusState.reset()
                viewModel.refreshActiveSection()
              },
              onMoveLeftToNav = onMoveLeftToNav,
              onVideoSelected = onVideoSelected,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RecommendHeader(
  sections: List<HomeSection>,
  selectedSection: HomeSection,
  autoConfirmOnFocus: Boolean,
  shouldAutoRefreshOnFocus: Boolean,
  isSectionLoaded: (HomeSection) -> Boolean,
  selectedSectionFocusRequester: FocusRequester,
  onMoveLeftToNav: () -> Boolean,
  onMoveUpToNav: () -> Boolean,
  onSectionSelected: (HomeSection) -> Unit,
  onSectionFocused: (HomeSection) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState())
      .padding(
        horizontal = BiliSizing.TvSafeAreaHorizontalPadding,
        vertical = BiliSizing.HomeSectionTabVerticalPadding,
      ),
    horizontalArrangement = Arrangement.spacedBy(BiliSizing.TopNavigationItemGap),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    sections.forEachIndexed { index, section ->
      HomeSectionTab(
        section = section,
        selected = section == selectedSection,
        autoConfirmOnFocus = autoConfirmOnFocus || !isSectionLoaded(section),
        modifier = if (section == selectedSection) {
          Modifier.focusRequester(selectedSectionFocusRequester)
        } else {
          Modifier
        },
        onMoveLeftToNav = if (index == 0) onMoveLeftToNav else null,
        onMoveUpToNav = onMoveUpToNav,
        onClick = {
          onSectionSelected(section)
        },
        onFocused = {
          if (autoConfirmOnFocus || shouldAutoRefreshOnFocus || !isSectionLoaded(section)) {
            onSectionFocused(section)
          }
        },
      )
    }
  }
}

@Composable
private fun HomeSectionTab(
  section: HomeSection,
  selected: Boolean,
  autoConfirmOnFocus: Boolean,
  modifier: Modifier = Modifier,
  onMoveLeftToNav: (() -> Boolean)?,
  onMoveUpToNav: (() -> Boolean)?,
  onClick: () -> Unit,
  onFocused: () -> Unit,
) {
  var focused by remember { mutableStateOf(false) }
  val performancePolicy = LocalBiliPerformancePolicy.current
  val homeColors = LocalHomeColors.current
  val shape = RoundedCornerShape(BiliRadius.Pill)
  val targetBorderColor = if (focused) homeColors.accent else BiliColors.Transparent
  val targetTextColor = when {
    selected -> homeColors.accent
    focused -> homeColors.textPrimary
    else -> homeColors.textSecondary
  }
  val borderWidth = if (performancePolicy.motionEnabled) {
    animateDpAsState(
      targetValue = if (focused) BiliFocus.TopNavigationFocusedBorderWidth else BiliFocus.NoBorderWidth,
      animationSpec = androidx.compose.animation.core.tween(BiliMotion.FocusMs, easing = BiliMotion.FocusEasing),
      label = "homeSectionBorderWidth",
    ).value
  } else {
    if (focused) BiliFocus.TopNavigationFocusedBorderWidth else BiliFocus.NoBorderWidth
  }
  val borderColor = if (performancePolicy.motionEnabled) {
    animateColorAsState(
      targetValue = targetBorderColor,
      animationSpec = androidx.compose.animation.core.tween(BiliMotion.FocusMs, easing = BiliMotion.FocusEasing),
      label = "homeSectionBorder",
    ).value
  } else {
    targetBorderColor
  }
  val textColor = if (performancePolicy.motionEnabled) {
    animateColorAsState(
      targetValue = targetTextColor,
      animationSpec = androidx.compose.animation.core.tween(BiliMotion.FocusMs, easing = BiliMotion.FocusEasing),
      label = "homeSectionText",
    ).value
  } else {
    targetTextColor
  }
  val interactionSource = remember { MutableInteractionSource() }

  Box(
    modifier = modifier
      .height(BiliSizing.HomeSectionTabHeight)
      .widthIn(min = BiliSizing.HomeSectionTabCompactMinWidth)
      .clip(shape)
      .background(
        if (focused) {
          homeColors.accent.copy(alpha = BiliFocus.TopNavigationFocusedSurfaceAlpha)
        } else {
          BiliColors.Transparent
        },
      )
      .border(BorderStroke(borderWidth, borderColor), shape)
      .onFocusChanged { focusState ->
        focused = focusState.isFocused
        if (focusState.isFocused && autoConfirmOnFocus && !selected) {
          onFocused()
        }
      }
      .onPreviewKeyEvent { event ->
        when {
          event.type == KeyEventType.KeyDown &&
            event.key == Key.DirectionUp &&
            onMoveUpToNav != null -> onMoveUpToNav()
          event.type == KeyEventType.KeyDown &&
            event.key == Key.DirectionLeft &&
            onMoveLeftToNav != null -> onMoveLeftToNav()
          event.type == KeyEventType.KeyUp && event.key.isConfirmKey() -> {
            onClick()
            true
          }
          else -> false
        }
      }
      .focusable(interactionSource = interactionSource)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick,
      )
      .padding(horizontal = BiliSizing.HomeSectionTabHorizontalPadding),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = stringResource(section.titleRes()),
        color = textColor,
        fontSize = BiliTypography.HomeSectionTab,
        lineHeight = BiliTypography.HomeSectionTabLineHeight,
        fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
        textAlign = TextAlign.Center,
        maxLines = 1,
        style = TextStyle(
          platformStyle = PlatformTextStyle(includeFontPadding = false),
        ),
      )
      androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(BiliSpacing.Xs))
      Box(
        modifier = Modifier
          .width(BiliSizing.TopNavigationIndicatorWidth)
          .height(BiliSizing.TopNavigationIndicatorHeight)
          .background(if (selected) homeColors.accent else BiliColors.Transparent),
      )
    }
  }
}

@Composable
private fun RecommendGrid(
  videos: List<VideoSummary>,
  firstItemFocusRequester: FocusRequester,
  selectedSectionFocusRequester: FocusRequester,
  restoredFocusIndex: Int,
  restoreFocusRequestKey: Int,
  onRestoreFocusHandled: (Int) -> Unit,
  requestInitialFocus: Boolean,
  onInitialFocusRequested: () -> Unit,
  onFocusedIndexChange: (Int, VideoSummary) -> Unit,
  onLoadMore: () -> Unit,
  onRefresh: () -> Unit,
  onMoveLeftToNav: () -> Boolean,
  onVideoSelected: (VideoSummary) -> Unit,
) {
  AdaptiveVideoGrid(
    videos = videos,
    firstItemFocusRequester = firstItemFocusRequester,
    restoredFocusIndex = restoredFocusIndex,
    restoreFocusRequestKey = restoreFocusRequestKey,
    onRestoreFocusHandled = onRestoreFocusHandled,
    requestInitialFocus = requestInitialFocus,
    onInitialFocusRequested = onInitialFocusRequested,
    onFocusedIndexChange = onFocusedIndexChange,
    onLoadMore = onLoadMore,
    onRefresh = onRefresh,
    onMoveLeftToNav = onMoveLeftToNav,
    onMoveUpFromFirstRow = {
      runCatching {
        selectedSectionFocusRequester.requestFocus()
      }.getOrDefault(false)
    },
    topPadding = BiliSizing.HomeVideoGridTopPadding + BiliSizing.HomeVideoGridTopBleed,
    topBleed = BiliSizing.HomeVideoGridTopBleed,
    onVideoSelected = onVideoSelected,
  )
}


private fun Key.isConfirmKey(): Boolean {
  return this == Key.Enter || this == Key.NumPadEnter || this == Key.DirectionCenter
}

private fun List<VideoSummary>.resolveFocusIndex(focusKey: String, fallbackIndex: Int): Int {
  val keyIndex = focusKey
    .takeIf { key -> key.isNotBlank() }
    ?.let { key -> indexOfFirst { video -> video.focusRestoreKey() == key } }
    ?.takeIf { index -> index >= 0 }
  return keyIndex ?: fallbackIndex.coerceIn(0, lastIndex)
}

private fun VideoSummary.focusRestoreKey(): String {
  return bvid.ifBlank {
    when {
      cid > 0L -> "cid-$cid"
      historyPage > 0 -> "p-$historyPage"
      else -> ""
    }
  }
}
