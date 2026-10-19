package com.kirin.bilitv.ui.ranking

import androidx.compose.foundation.focusGroup
import com.kirin.bilitv.ui.focus.BiliChipRow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.*
import com.kirin.bilitv.core.model.RankingCategory
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.theme.*
import com.kirin.bilitv.ui.common.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kirin.bilitv.R
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.ui.common.FeedStatusScreen
import com.kirin.bilitv.ui.common.VideoGridSkeleton
import com.kirin.bilitv.ui.home.AdaptiveVideoGrid
import com.kirin.bilitv.ui.home.VideoCardMode
import com.kirin.bilitv.ui.theme.BiliSizing

@Stable
internal class RankingFocusState {
  var focusedVideoIndex by mutableIntStateOf(0)
  var focusedVideoKey by mutableStateOf("")

  fun clear() {
    focusedVideoIndex = 0
    focusedVideoKey = ""
  }
}

@Composable
internal fun RankingScreen(
  viewModel: RankingViewModel,
  focusState: RankingFocusState,
  autoRefreshOnSwitch: Boolean,
  manualRefreshKey: Int,
  firstItemFocusRequester: FocusRequester,
  restoreFocusRequestKey: Int,
  onRestoreFocusHandled: (Int) -> Unit,
  onMoveLeftToNav: () -> Boolean,
  onVideoSelected: (VideoSummary) -> Unit,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val category by viewModel.category.collectAsStateWithLifecycle()
  val categories = RankingCategory.entries
  val categoryFocus = remember { categories.associateWith { FocusRequester() } }
  val gridFocus = remember { FocusRequester() }
  val colors = LocalHomeColors.current
  // Read once on entry: the key drops to 0 after focus restore, which must not trigger a refresh.
  LaunchedEffect(viewModel, autoRefreshOnSwitch) {
    val returningFromPlayback = restoreFocusRequestKey > 0
    if (autoRefreshOnSwitch && !returningFromPlayback) {
      focusState.clear()
    }
    viewModel.load(forceRefresh = autoRefreshOnSwitch && !returningFromPlayback)
  }
  LaunchedEffect(viewModel, manualRefreshKey) {
    if (viewModel.refreshForManualKey(manualRefreshKey)) {
      focusState.clear()
    }
  }

  val chipFocus = categoryFocus.getValue(category)
  Column(modifier = Modifier.fillMaxSize()) {
    BiliChipRow(
      items = categories,
      selected = category,
      label = { stringResource(it.titleRes) },
      selectedFocusRequester = chipFocus,
      downFocusRequester = gridFocus.takeIf { state is RankingState.Success || state is RankingState.Failed },
      onMoveLeftFromFirst = onMoveLeftToNav,
      onSelect = { entry -> focusState.clear(); viewModel.select(entry) },
      // The rail enters the page on the current category.
      modifier = Modifier.focusRequester(firstItemFocusRequester).focusProperties { onEnter = { chipFocus.requestFocus() } }.focusGroup(),
    )
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
    ) {
      when (val currentState = state) {
        RankingState.Loading -> VideoGridSkeleton(topPadding = BiliSizing.HomeVideoGridTopPadding)
        RankingState.Empty -> FeedStatusScreen(message = stringResource(R.string.ranking_empty))
        is RankingState.Failed -> FeedStatusScreen(
          message = stringResource(R.string.ranking_failed_with_message, currentState.message),
          actionLabel = stringResource(R.string.action_retry),
          onAction = {
            focusState.clear()
            viewModel.retry()
          },
          actionFocusRequester = gridFocus,
        )
        is RankingState.Success -> AdaptiveVideoGrid(
          videos = currentState.videos,
          keyFactory = { _, video -> video.seasonId.takeIf { it > 0 } ?: video.bvid },
          firstItemFocusRequester = gridFocus,
          restoredFocusIndex = currentState.videos.indexOfFirst { video ->
            (if (video.seasonId > 0) "season-${video.seasonId}" else video.bvid) == focusState.focusedVideoKey
          }.takeIf { it >= 0 } ?: focusState.focusedVideoIndex,
          restoreFocusRequestKey = restoreFocusRequestKey,
          onRestoreFocusHandled = onRestoreFocusHandled,
          onFocusedIndexChange = { index, video ->
            focusState.focusedVideoIndex = index
            focusState.focusedVideoKey = if (video.seasonId > 0) "season-${video.seasonId}" else video.bvid
          },
          onLoadMore = {},
          onRefresh = {
            focusState.clear()
            viewModel.load(forceRefresh = true)
          },
          onMoveLeftToNav = onMoveLeftToNav,
          onMoveUpFromFirstRow = { chipFocus.requestFocus() },
          onVideoSelected = onVideoSelected,
          cardMode = VideoCardMode.Standard,
          modifier = Modifier.fillMaxSize(),
          topPadding = BiliSizing.HomeVideoGridTopPadding,
          horizontalPadding = BiliSizing.TvSafeAreaHorizontalPadding,
        )
      }
    }
  }
}
