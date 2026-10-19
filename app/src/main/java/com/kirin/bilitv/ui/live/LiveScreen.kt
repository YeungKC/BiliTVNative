package com.kirin.bilitv.ui.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.focus.onFocusChanged
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import com.kirin.bilitv.ui.common.Text
import coil.compose.AsyncImage
import com.kirin.bilitv.R
import com.kirin.bilitv.core.image.buildOwnerAvatarRequest
import com.kirin.bilitv.core.image.buildVideoThumbnailRequest
import com.kirin.bilitv.core.model.LiveRoomSummary
import com.kirin.bilitv.ui.common.FeedStatusScreen
import com.kirin.bilitv.ui.common.VideoGridSkeleton
import com.kirin.bilitv.ui.i18n.convertChineseText
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.LocalHomeColors
import kotlinx.coroutines.flow.distinctUntilChanged

private const val LiveGridRestoreFocusRetryCount = 8
private const val LiveGridLoadMoreThreshold = 8

@Composable
internal fun LiveScreen(
  viewModel: LiveViewModel,
  focusState: LiveFocusState,
  autoRefreshOnSwitch: Boolean,
  manualRefreshKey: Int,
  firstItemFocusRequester: FocusRequester,
  restoreFocusRequestKey: Int,
  onRestoreFocusHandled: (Int) -> Unit,
  onMoveLeftToNav: () -> Boolean,
  onRoomSelected: (LiveRoomSummary) -> Unit,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()

  LaunchedEffect(viewModel, autoRefreshOnSwitch) {
    viewModel.load(forceRefresh = autoRefreshOnSwitch)
  }
  LaunchedEffect(viewModel, manualRefreshKey) {
    if (viewModel.refreshForManualKey(manualRefreshKey)) {
      focusState.reset()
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
      when (val currentState = state) {
        LiveState.Loading -> VideoGridSkeleton()
        LiveState.Empty -> FeedStatusScreen(message = stringResource(R.string.live_empty))
        is LiveState.Failed -> FeedStatusScreen(
          message = stringResource(R.string.live_failed_with_message, currentState.message),
          actionLabel = stringResource(R.string.action_retry),
          onAction = {
            focusState.reset()
            viewModel.retry()
          },
          actionFocusRequester = firstItemFocusRequester,
        )
        is LiveState.Success -> TvLiveGrid(
          rooms = currentState.rooms,
          firstItemFocusRequester = firstItemFocusRequester,
          restoredFocusIndex = focusState.focusedRoomIndex,
          restoreFocusRequestKey = restoreFocusRequestKey,
          onRestoreFocusHandled = onRestoreFocusHandled,
          onFocusedIndexChange = { index, room ->
            focusState.focusedRoomIndex = index
            focusState.focusedRoomId = room.roomId
          },
          onLoadMore = viewModel::loadNextPage,
          onMoveLeftToNav = onMoveLeftToNav,
          onRoomSelected = onRoomSelected,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }
}

@Composable
private fun TvLiveGrid(
  rooms: List<LiveRoomSummary>,
  firstItemFocusRequester: FocusRequester,
  restoredFocusIndex: Int,
  restoreFocusRequestKey: Int,
  onRestoreFocusHandled: (Int) -> Unit,
  onFocusedIndexChange: (Int, LiveRoomSummary) -> Unit,
  onLoadMore: () -> Unit,
  onMoveLeftToNav: () -> Boolean,
  onRoomSelected: (LiveRoomSummary) -> Unit,
  modifier: Modifier = Modifier,
) {
  val topExit = com.kirin.bilitv.ui.focus.LocalContentTopExit.current
  val gridState = rememberLazyGridState()
  val itemFocusRequesters = remember(rooms.map(LiveRoomSummary::roomId)) {
    List(rooms.size) { FocusRequester() }
  }
  val restoredIndex = restoredFocusIndex.coerceIn(0, (rooms.lastIndex).coerceAtLeast(0))

  LaunchedEffect(gridState, rooms.size) {
    snapshotFlow {
      gridState.layoutInfo.visibleItemsInfo.maxOfOrNull { item -> item.index } ?: -1
    }
      .distinctUntilChanged()
      .collect { lastVisibleIndex ->
        if (lastVisibleIndex >= rooms.size - LiveGridLoadMoreThreshold) {
          onLoadMore()
        }
      }
  }

  LaunchedEffect(restoreFocusRequestKey, rooms.size) {
    if (restoreFocusRequestKey <= 0 || rooms.isEmpty()) {
      return@LaunchedEffect
    }
    gridState.scrollToItem(restoredIndex)
    repeat(LiveGridRestoreFocusRetryCount) {
      withFrameNanos { }
      val focused = runCatching {
        itemFocusRequesters[restoredIndex].requestFocus()
      }.getOrDefault(false)
      if (focused) {
        onRestoreFocusHandled(restoreFocusRequestKey)
        return@LaunchedEffect
      }
    }
    onRestoreFocusHandled(restoreFocusRequestKey)
  }

  LazyVerticalGrid(
    columns = GridCells.Fixed(BiliSizing.VideoGridColumns),
    state = gridState,
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(
      start = BiliSizing.TvSafeAreaHorizontalPadding,
      top = BiliSizing.VideoGridHorizontalPadding,
      end = BiliSizing.TvSafeAreaHorizontalPadding,
      bottom = BiliSizing.TvSafeAreaVerticalPadding + BiliSizing.VideoGridBottomPadding,
    ),
    horizontalArrangement = Arrangement.spacedBy(BiliSizing.VideoGridSpacing),
    verticalArrangement = Arrangement.spacedBy(BiliSizing.VideoGridSpacing),
  ) {
    itemsIndexed(
      items = rooms,
      key = { _, room -> room.roomId },
      contentType = { _, _ -> "live-room" },
    ) { index, room ->
      LiveRoomCard(
        room = room,
        modifier = Modifier
          .then(
            if (index == 0) {
              Modifier.focusRequester(firstItemFocusRequester)
            } else {
              Modifier
            },
          )
          .focusRequester(itemFocusRequesters[index])
          .onFocusChanged { focusState ->
            if (focusState.isFocused) {
              onFocusedIndexChange(index, room)
            }
          }
          .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) {
              return@onPreviewKeyEvent false
            }
            when {
              event.key == Key.DirectionLeft && index % BiliSizing.VideoGridColumns == 0 -> {
                onMoveLeftToNav()
              }
              event.key == Key.DirectionUp && index < BiliSizing.VideoGridColumns -> topExit()
              else -> false
            }
          },
        onClick = { onRoomSelected(room) },
      )
    }
  }
}

// The standard card: a live room is a video with the live badge, its area beside the anchor.
@Composable
private fun LiveRoomCard(
  room: LiveRoomSummary,
  modifier: Modifier,
  onClick: () -> Unit,
) {
  val video = remember(room) {
    com.kirin.bilitv.core.model.VideoSummary(
      bvid = "live-${room.roomId}", title = room.title, pic = room.coverUrl,
      ownerName = listOf(room.anchorName, room.areaName).filter(String::isNotBlank).joinToString(" · "),
      ownerFace = room.anchorFace, ownerMid = 0, view = room.online, danmaku = 0, duration = 0, pubdate = 0,
      badge = "", isLive = true,
    )
  }
  com.kirin.bilitv.ui.home.VideoCard(video, modifier, onClick = onClick)
}


internal class LiveFocusState {
  var focusedRoomIndex: Int = 0
  var focusedRoomId: Long = 0L

  fun reset() {
    focusedRoomIndex = 0
    focusedRoomId = 0L
  }
}
