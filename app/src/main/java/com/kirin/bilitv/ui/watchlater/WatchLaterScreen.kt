package com.kirin.bilitv.ui.watchlater

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kirin.bilitv.R
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.model.WatchLaterItem
import com.kirin.bilitv.ui.common.FeedStatusScreen
import com.kirin.bilitv.ui.common.VideoGridSkeleton
import com.kirin.bilitv.ui.home.AdaptiveVideoGrid
import com.kirin.bilitv.ui.home.VideoCardMode
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing

@Stable
internal class WatchLaterFocusState {
  var focusedVideoIndex by mutableIntStateOf(0)
  var focusedVideoKey by mutableStateOf("")

  fun clear() {
    focusedVideoIndex = 0
    focusedVideoKey = ""
  }
}

@Composable
internal fun WatchLaterScreen(
  viewModel: WatchLaterViewModel,
  focusState: WatchLaterFocusState,
  isLoggedIn: Boolean,
  autoRefreshOnSwitch: Boolean,
  manualRefreshKey: Int,
  firstItemFocusRequester: FocusRequester,
  restoreFocusRequestKey: Int,
  onRestoreFocusHandled: (Int) -> Unit,
  onMoveLeftToNav: () -> Boolean,
  onVideoSelected: (VideoSummary) -> Unit,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()

  // Read once on entry: the key drops to 0 after focus restore, which must not trigger a refresh.
  LaunchedEffect(viewModel, isLoggedIn, autoRefreshOnSwitch) {
    val returningFromPlayback = restoreFocusRequestKey > 0
    if (isLoggedIn) {
      if (autoRefreshOnSwitch && !returningFromPlayback) {
        focusState.clear()
      }
      viewModel.load(forceRefresh = autoRefreshOnSwitch && !returningFromPlayback)
    }
  }
  LaunchedEffect(viewModel, manualRefreshKey, isLoggedIn) {
    if (isLoggedIn && viewModel.refreshForManualKey(manualRefreshKey)) {
      focusState.clear()
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(top = BiliSizing.TvSafeAreaVerticalPadding),
  ) {
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
    ) {
      if (!isLoggedIn) {
        FeedStatusScreen(message = stringResource(R.string.watch_later_login_required))
      } else {
        when (val currentState = state) {
          WatchLaterState.Loading -> VideoGridSkeleton(topPadding = BiliSizing.VideoGridHorizontalPadding)
          WatchLaterState.Empty -> FeedStatusScreen(message = stringResource(R.string.watch_later_empty))
          is WatchLaterState.Failed -> FeedStatusScreen(
            message = stringResource(R.string.watch_later_failed_with_message, currentState.message),
            actionLabel = stringResource(R.string.action_retry),
            onAction = {
              focusState.clear()
              viewModel.retry()
            },
            actionFocusRequester = firstItemFocusRequester,
          )
          is WatchLaterState.Success -> WatchLaterContent(
            items = currentState.items,
            deletingAid = currentState.deletingAid,
            focusState = focusState,
            firstItemFocusRequester = firstItemFocusRequester,
            restoreFocusRequestKey = restoreFocusRequestKey,
            onRestoreFocusHandled = onRestoreFocusHandled,
            onMoveLeftToNav = onMoveLeftToNav,
            onVideoSelected = onVideoSelected,
            onDelete = viewModel::delete,
          )
        }
      }
    }
  }
}

@Composable
private fun WatchLaterContent(
  items: List<WatchLaterItem>,
  deletingAid: Long?,
  focusState: WatchLaterFocusState,
  firstItemFocusRequester: FocusRequester,
  restoreFocusRequestKey: Int,
  onRestoreFocusHandled: (Int) -> Unit,
  onMoveLeftToNav: () -> Boolean,
  onVideoSelected: (VideoSummary) -> Unit,
  onDelete: (WatchLaterItem) -> Unit,
) {
  val videos = items.map(WatchLaterItem::video)
  Column(
    modifier = Modifier
      .fillMaxSize()
      .onPreviewKeyEvent { event ->
        if (
          event.type != KeyEventType.KeyDown ||
          event.key != Key.Menu ||
          deletingAid != null
        ) {
          return@onPreviewKeyEvent false
        }
        val focusedIndex = videos.indexOfFirst { video ->
          video.bvid == focusState.focusedVideoKey
        }.takeIf { it >= 0 } ?: focusState.focusedVideoIndex
        val focusedItem = items.getOrNull(focusedIndex) ?: return@onPreviewKeyEvent false
        onDelete(focusedItem)
        true
      },
    verticalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
  ) {
    AdaptiveVideoGrid(
      videos = videos,
      firstItemFocusRequester = firstItemFocusRequester,
      restoredFocusIndex = videos.indexOfFirst { video ->
        video.bvid == focusState.focusedVideoKey
      }.takeIf { it >= 0 } ?: focusState.focusedVideoIndex,
      restoreFocusRequestKey = restoreFocusRequestKey,
      onRestoreFocusHandled = onRestoreFocusHandled,
      onFocusedIndexChange = { index, video ->
        focusState.focusedVideoIndex = index
        focusState.focusedVideoKey = video.bvid
      },
      onLoadMore = {},
      onRefresh = {
        focusState.clear()
      },
      onMoveLeftToNav = onMoveLeftToNav,
      onMoveUpFromFirstRow = onMoveLeftToNav,
      onVideoSelected = onVideoSelected,
      cardMode = VideoCardMode.History,
      modifier = Modifier.weight(1f),
      topPadding = BiliSizing.VideoGridHorizontalPadding,
      horizontalPadding = BiliSizing.TvSafeAreaHorizontalPadding,
    )
  }
}
