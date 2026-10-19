package com.kirin.bilitv.ui.home

import com.kirin.bilitv.ui.common.SkeletonVideoCard
import com.kirin.bilitv.ui.theme.LocalHomeColors
import com.kirin.bilitv.ui.common.buildScrimBitmap
import com.kirin.bilitv.ui.common.ScrimStop
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.lazy.layout.NestedPrefetchScope
import androidx.compose.foundation.lazy.layout.LazyLayoutPrefetchState
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.LazyListPrefetchScope
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.ui.common.VideoThumbnailPrefetcher
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.BiliMotion
import com.kirin.bilitv.ui.theme.BiliSizing
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TvGridRestoreFocusRetryCount = 8

internal class TvGridFocusRestoreTargetTracker {
  private var trackedRequestKey: Int? = null
  private var trackedIndex: Int = 0

  fun targetIndex(requestKey: Int, currentIndex: Int): Int {
    if (trackedRequestKey != requestKey) {
      trackedRequestKey = requestKey
      trackedIndex = currentIndex
    }
    return trackedIndex
  }
}

internal data class TvGridVisibleRow(
  val index: Int,
  val offset: Int,
  val size: Int,
)

internal fun resolveTvGridNavigationEntryRow(
  viewportStartOffset: Int,
  viewportEndOffset: Int,
  visibleRows: List<TvGridVisibleRow>,
): Int? {
  val rowsInViewport = visibleRows.filter { row ->
    row.size > 0 && row.offset < viewportEndOffset && row.offset + row.size > viewportStartOffset
  }
  val firstFullyVisibleRow = rowsInViewport.firstOrNull { row ->
    row.offset >= viewportStartOffset && row.offset + row.size <= viewportEndOffset
  }
  return firstFullyVisibleRow?.index ?: rowsInViewport.maxByOrNull { row ->
    minOf(row.offset + row.size, viewportEndOffset) - maxOf(row.offset, viewportStartOffset)
  }?.index
}

private val TvGridBringIntoViewSpec = object : BringIntoViewSpec {
  override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
    // D-pad row scrolling is handled below. Returning 0 prevents Compose's
    // default focus relocation from doing an instant pre-scroll first.
    return 0f
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TvVideoGrid(
  videos: List<VideoSummary>,
  firstItemFocusRequester: FocusRequester,
  restoredFocusIndex: Int,
  restoreFocusRequestKey: Int,
  onRestoreFocusHandled: (Int) -> Unit,
  onFocusedIndexChange: (Int, VideoSummary) -> Unit,
  onLoadMore: () -> Unit,
  onMoveLeftToNav: () -> Boolean,
  onVideoSelected: (VideoSummary) -> Unit,
  modifier: Modifier = Modifier,
  cardMode: VideoCardMode = VideoCardMode.Standard,
  requestInitialFocus: Boolean = false,
  onInitialFocusRequested: () -> Unit = {},
  onMoveUpFromFirstRow: () -> Boolean = com.kirin.bilitv.ui.focus.LocalContentTopExit.current,
  onBackKey: (() -> Boolean)? = null,
  horizontalPadding: Dp = BiliSizing.TvSafeAreaHorizontalPadding,
  topPadding: Dp = BiliFocus.ScrollInset,
  headerContent: (@Composable () -> Unit)? = null,
  topBleed: Dp = 0.dp,
  keyFactory: (Int, VideoSummary) -> Any = { _, video -> video.bvid },
) {
  BoxWithConstraints(modifier = modifier) {
  // Every grid keeps room above the first row for the focused card's scale, lift and ring; callers that
  // pass a smaller bleed get it topped up, with the same amount added to padding so content stays put.
  val gridTopBleed = maxOf(topBleed, BiliFocus.GridFocusBleed)
  val canvasColor = LocalHomeColors.current.backgroundTop
  val topFade = remember(canvasColor) {
    buildScrimBitmap(canvasColor, horizontal = emptyList(), vertical = listOf(ScrimStop(0f, 1f), ScrimStop(0.4f, 1f), ScrimStop(1f, 0f)))
  }
  // Bleed is only applied without a header (see topBleedPx), so only then does padding need the top-up.
  val gridTopPadding = if (headerContent == null) topPadding + (gridTopBleed - topBleed) else topPadding
  val columns = BiliSizing.videoGridColumnsForWidth(maxWidth)
  val rowCount = (videos.size + columns - 1) / columns
  val headerItemCount = if (headerContent == null) 0 else 1
  // Callers rebuild these lambdas on every recomposition (e.g. each focus step). Capturing the holders keeps
  // the LazyColumn content lambda identical, so the list and its rows skip instead of all recomposing.
  val currentHeaderContent = rememberUpdatedState(headerContent)
  val currentKeyFactory = rememberUpdatedState(keyFactory)
  val tvStartPadding = horizontalPadding
  val tvEndPadding = horizontalPadding
  val restoreTargetTracker = remember { TvGridFocusRestoreTargetTracker() }
  val frozenRestoreTargetIndex = restoreTargetTracker.targetIndex(
    requestKey = restoreFocusRequestKey,
    currentIndex = restoredFocusIndex,
  )
  val restoreTargetIndex = frozenRestoreTargetIndex.coerceIn(0, (videos.size - 1).coerceAtLeast(0))
  val restoreTargetRow = if (videos.isEmpty()) {
    0
  } else {
    restoreTargetIndex / columns
  }
  val initialFirstVisibleItemIndex = when {
    videos.isEmpty() || (headerItemCount > 0 && restoreFocusRequestKey <= 0) -> 0
    else -> restoreTargetRow + headerItemCount
  }
  // A fresh grid (page switch, return from detail) builds one visible row per frame: composing a whole
  // screen of cards at once is a 50 ms+ frame on the target TV. Rows appear top-down within ~4 frames.
  val revealStartRow = remember { (initialFirstVisibleItemIndex - headerItemCount).coerceAtLeast(0) }
  var revealedRows by remember { mutableIntStateOf(1) }
  LaunchedEffect(Unit) {
    while (revealedRows < TvGridRevealRows) {
      withFrameNanos { }
      revealedRows++
    }
  }
  val listState = rememberLazyListState(
    initialFirstVisibleItemIndex = initialFirstVisibleItemIndex,
    prefetchStrategy = remember { TvGridPrefetchStrategy(TvGridPrefetchRows) },
  )
  val coroutineScope = rememberCoroutineScope()
  val performancePolicy = LocalBiliPerformancePolicy.current
  val density = LocalDensity.current
  val topBleedPx = if (headerItemCount == 0) {
    with(density) { gridTopBleed.roundToPx() }
  } else {
    0
  }
  val focusScrollInsetPx = with(density) { gridTopPadding.roundToPx() }
  // A scrolled focused row sits below the (clipped) bleed and the top fade, plus room for its focus overflow.
  val focusedRowTopPaddingPx = topBleedPx + with(density) { (BiliSizing.ContentTopFadeHeight + BiliFocus.FocusedRowTopPadding).roundToPx() }
  val videoCardFallbackHeightPx = with(density) { BiliSizing.VideoCardMinHeight.roundToPx() }
  // Grows with the list instead of being rebuilt, so loading more pages keeps every card's requester stable.
  val itemFocusRequesters = remember { ArrayList<FocusRequester>() }
  while (itemFocusRequesters.size < videos.size) itemFocusRequesters += FocusRequester()
  var focusScrollJob by remember { mutableStateOf<Job?>(null) }
  var focusedIndex by remember { mutableIntStateOf(-1) }
  var navigationEntryTargetIndex by remember { mutableIntStateOf(0) }
  var rowScrollActive by remember { mutableStateOf(false) }
  var rowScrollGeneration by remember { mutableIntStateOf(0) }
  val focusScale = when {
    !performancePolicy.motionEnabled -> 1f
    performancePolicy.cinematicVisualEffectsEnabled -> BiliFocus.CinematicCardScale
    else -> BiliFocus.CardScale
  }

  PrecomputeCardTexts(videos, cardMode)
  VideoThumbnailPrefetcher(
    videos = videos,
    focusedIndex = { if (focusedIndex >= 0) focusedIndex else restoredFocusIndex },
    enabled = { !rowScrollActive },
  )

  // The entry card only matters when focus comes back from the navigation bar, so it is frozen while the grid
  // holds focus; otherwise every scrolled row would flip it and recompose two rows per D-pad step.
  var gridFocused by remember { mutableStateOf(false) }
  LaunchedEffect(listState, videos.size, topBleedPx, headerItemCount) {
    snapshotFlow {
      if (gridFocused) null else listState.navigationEntryRow(
        topBleedPx = topBleedPx,
        headerItemCount = headerItemCount,
      )
    }
      .distinctUntilChanged()
      .collect { row ->
        if (row != null && videos.isNotEmpty()) {
          navigationEntryTargetIndex = (row * columns).coerceIn(0, videos.lastIndex)
        }
      }
  }

  suspend fun scrollRow(row: Int, smoothScroll: Boolean) {
    listState.scrollRowIntoStablePosition(
      itemIndex = row + headerItemCount,
      totalItems = rowCount + headerItemCount,
      fallbackItemHeightPx = videoCardFallbackHeightPx,
      scrollInsetPx = focusScrollInsetPx,
      focusedRowTopPaddingPx = focusedRowTopPaddingPx,
      focusScale = focusScale,
      smoothScroll = smoothScroll,
    )
  }

  suspend fun scrollHeaderIntoView(smoothScroll: Boolean) {
    if (headerItemCount == 0) {
      return
    }
    if (smoothScroll) {
      listState.animateScrollToItem(0)
    } else {
      listState.scrollToItem(0)
    }
    withFrameNanos { }
  }

  LaunchedEffect(restoreFocusRequestKey, videos.size) {
    if (restoreFocusRequestKey <= 0 || videos.isEmpty()) {
      return@LaunchedEffect
    }
    val targetIndex = restoreTargetIndex
    scrollRow(targetIndex / columns, smoothScroll = false)
    repeat(TvGridRestoreFocusRetryCount) {
      withFrameNanos { }
      val focused = runCatching {
        itemFocusRequesters[targetIndex].requestFocus()
      }.getOrDefault(false)
      if (focused) {
        onRestoreFocusHandled(restoreFocusRequestKey)
        return@LaunchedEffect
      }
    }
    onRestoreFocusHandled(restoreFocusRequestKey)
  }

  LaunchedEffect(videos.size, headerItemCount, requestInitialFocus) {
    if (requestInitialFocus && videos.isNotEmpty()) {
      withFrameNanos { }
      val focused = runCatching {
        firstItemFocusRequester.requestFocus()
      }.getOrDefault(false)
      if (focused) {
        onInitialFocusRequested()
      }
    }
  }

  fun focusItem(index: Int): Boolean {
    return runCatching {
      itemFocusRequesters[index].requestFocus()
    }.getOrDefault(false)
  }

  fun commitFocusedItem(index: Int) {
    videos.getOrNull(index)?.let { video ->
      onFocusedIndexChange(index, video)
    }
  }

  fun scrollThenFocusItem(index: Int, row: Int) {
    focusScrollJob?.cancel()
    val scrollGeneration = ++rowScrollGeneration
    rowScrollActive = true
    focusScrollJob = coroutineScope.launch {
      val smoothScroll = performancePolicy.smoothScrollingEnabled
      try {
        if (smoothScroll) {
          val scrollJob = launch {
            scrollRow(row, smoothScroll = true)
          }
          delay(BiliMotion.FocusScrollDelayMs)
          focusItem(index)
          scrollJob.join()
          delay(BiliMotion.FocusScrollSettleMs)
        } else {
          scrollRow(row, smoothScroll = false)
          withFrameNanos { }
          focusItem(index)
        }
      } finally {
        if (rowScrollGeneration == scrollGeneration) {
          rowScrollActive = false
        }
      }
    }
  }

  fun scrollThenMoveUpFromFirstRow(): Boolean {
    if (headerItemCount == 0) {
      return onMoveUpFromFirstRow()
    }
    focusScrollJob?.cancel()
    val scrollGeneration = ++rowScrollGeneration
    rowScrollActive = true
    focusScrollJob = coroutineScope.launch {
      try {
        scrollHeaderIntoView(smoothScroll = performancePolicy.smoothScrollingEnabled)
        onMoveUpFromFirstRow()
      } finally {
        if (rowScrollGeneration == scrollGeneration) {
          rowScrollActive = false
        }
      }
    }
    return true
  }

  fun moveFocus(fromIndex: Int, direction: Key): Boolean {
    val currentRow = fromIndex / columns
    val currentColumn = fromIndex % columns
    val lastIndex = videos.lastIndex
    val lastRow = lastIndex / columns

    if (direction == Key.DirectionUp && currentRow == 0) {
      commitFocusedItem(fromIndex)
      return scrollThenMoveUpFromFirstRow()
    }
    if (direction == Key.DirectionLeft && currentColumn == 0) {
      commitFocusedItem(fromIndex)
      return onMoveLeftToNav()
    }

    val targetIndex = when (direction) {
      Key.DirectionUp -> ((currentRow - 1) * columns + currentColumn).coerceAtMost(lastIndex).takeIf { currentRow > 0 }
      Key.DirectionDown -> ((currentRow + 1) * columns + currentColumn).coerceAtMost(lastIndex).takeIf { currentRow < lastRow }
      Key.DirectionLeft -> (fromIndex - 1).takeIf { currentColumn > 0 }
      Key.DirectionRight -> (fromIndex + 1).takeIf { currentColumn < columns - 1 && it <= lastIndex && it / columns == currentRow }
      else -> null
    } ?: return direction == Key.DirectionDown || direction == Key.DirectionRight

    if (direction == Key.DirectionLeft || direction == Key.DirectionRight) {
      return focusItem(targetIndex)
    }

    scrollThenFocusItem(targetIndex, targetIndex / columns)
    return true
  }

  // Card callbacks read the newest logic through these holders; the per-index lambdas never change,
  // so a page append does not recompose every visible card.
  val latestCardKey = rememberUpdatedState<(Int, androidx.compose.ui.input.key.KeyEvent) -> Boolean> { index, event ->
    if (event.type != KeyEventType.KeyDown) {
      false
    } else {
      when (event.key) {
        Key.Back -> onBackKey?.invoke() ?: false
        Key.DirectionUp,
        Key.DirectionDown,
        Key.DirectionLeft,
        Key.DirectionRight -> moveFocus(index, event.key)
        else -> false
      }
    }
  }
  val latestCardFocused = rememberUpdatedState<(Int) -> Unit> { index ->
    focusedIndex = index
    commitFocusedItem(index)
    if (index.shouldLoadMore(totalItems = videos.size, threshold = performancePolicy.loadMoreFocusThreshold)) {
      onLoadMore()
    }
  }
  val latestCardClick = rememberUpdatedState<(Int) -> Unit> { index ->
    commitFocusedItem(index)
    videos.getOrNull(index)?.let(onVideoSelected)
  }


  CompositionLocalProvider(LocalBringIntoViewSpec provides TvGridBringIntoViewSpec) {
    LazyColumn(
      state = listState,
      modifier = Modifier
        .fillMaxSize()
        .onFocusChanged { gridFocused = it.hasFocus }
        // The bleed above the first row is only for the focused card's overflow at rest; once scrolled,
        // clip it so the previous row never peeks out above the grid.
        .drawWithContent {
          val scrolled = listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
          if (scrolled && topBleedPx > 0) {
            // This modifier sits outside the bleed layout, so the bleed area is everything above y = 0 here.
            clipRect(top = 0f) { this@drawWithContent.drawContent() }
          } else {
            drawContent()
          }
          // Fade the row that scrolls past the top edge instead of showing half-cut text (every grid page).
          if (scrolled) {
            drawImage(
              image = topFade,
              dstSize = IntSize(size.width.roundToInt(), BiliSizing.ContentTopFadeHeight.roundToPx()),
              filterQuality = FilterQuality.Low,
            )
          }
        }
        .layout { measurable, constraints ->
          if (topBleedPx <= 0) {
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) {
              placeable.place(0, 0)
            }
          } else {
            val expandedMaxHeight = if (constraints.maxHeight == Constraints.Infinity) {
              Constraints.Infinity
            } else {
              constraints.maxHeight + topBleedPx
            }
            val placeable = measurable.measure(
              constraints.copy(maxHeight = expandedMaxHeight),
            )
            val layoutHeight = if (constraints.maxHeight == Constraints.Infinity) {
              placeable.height
            } else {
              constraints.maxHeight
            }
            layout(placeable.width, layoutHeight) {
              placeable.place(0, -topBleedPx)
            }
          }
        },
      contentPadding = PaddingValues(
        start = tvStartPadding,
        top = gridTopPadding,
        end = tvEndPadding,
        bottom = BiliSizing.TvSafeAreaVerticalPadding + BiliSizing.VideoGridBottomPadding,
      ),
      verticalArrangement = Arrangement.spacedBy(BiliSizing.VideoGridSpacing),
    ) {
      if (headerItemCount > 0) {
        item(
          key = "header",
          contentType = "header",
        ) {
          currentHeaderContent.value?.invoke()
        }
      }

      items(
        count = rowCount,
        key = { row ->
          val firstIndex = row * columns
          "row-$row-${currentKeyFactory.value(firstIndex, videos[firstIndex])}"
        },
        contentType = { "video-row" },
      ) { row ->
        if (revealedRows < TvGridRevealRows && row >= revealStartRow + revealedRows) {
          Row(horizontalArrangement = Arrangement.spacedBy(BiliSizing.VideoGridSpacing)) {
            repeat(columns) { SkeletonVideoCard(Modifier.weight(1f), fill = LocalHomeColors.current.placeholder, showText = false) }
          }
          return@items
        }
        // Per-row derived flags: a focus step recomposes only the rows whose flag flips, not every visible row.
        val entryIndex by remember(row, columns, videos.size) {
          derivedStateOf {
            navigationEntryTargetIndex.coerceIn(0, (videos.size - 1).coerceAtLeast(0)).takeIf { it / columns == row } ?: -1
          }
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            // Read in placement: moving focus to another row only re-places, it never recomposes rows.
            .layout { measurable, constraints ->
              val placeable = measurable.measure(constraints)
              layout(placeable.width, placeable.height) {
                val focusedRow = focusedIndex >= 0 && focusedIndex / columns == row
                placeable.place(0, 0, zIndex = if (focusedRow) BiliFocus.FocusedZIndex else 0f)
              }
            }
            // Own RenderNode per row: scrolling only moves the node instead of re-recording every card.
            .graphicsLayer(),
          horizontalArrangement = Arrangement.spacedBy(BiliSizing.VideoGridSpacing),
        ) {
          repeat(columns) { column ->
            val index = row * columns + column
            if (index < videos.size) {
              val video = videos[index]
              VideoCard(
                video = video,
                mode = cardMode,
                modifier = Modifier
                  .weight(1f)
                  .then(
                    if (index == entryIndex) {
                      Modifier.focusRequester(firstItemFocusRequester)
                    } else {
                      Modifier
                    },
                  )
                  .focusRequester(itemFocusRequesters[index])
                  .onPreviewKeyEvent(remember(index) { { event -> latestCardKey.value(index, event) } }),
                onFocused = remember(index) { { latestCardFocused.value(index) } },
                onClick = remember(index) { { latestCardClick.value(index) } },
              )
            } else {
              Spacer(modifier = Modifier.weight(1f))
            }
          }
        }
      }
    }
  }
  }
}

private fun LazyListState.navigationEntryRow(
  topBleedPx: Int,
  headerItemCount: Int,
): Int? {
  val layout = layoutInfo
  return resolveTvGridNavigationEntryRow(
    viewportStartOffset = layout.viewportStartOffset + topBleedPx,
    viewportEndOffset = layout.viewportEndOffset,
    visibleRows = layout.visibleItemsInfo.mapNotNull { item ->
      val row = item.index - headerItemCount
      if (row < 0) {
        null
      } else {
        TvGridVisibleRow(
          index = row,
          offset = item.offset,
          size = item.size,
        )
      }
    },
  )
}

private suspend fun LazyListState.scrollRowIntoStablePosition(
  itemIndex: Int,
  totalItems: Int,
  fallbackItemHeightPx: Int,
  scrollInsetPx: Int,
  focusedRowTopPaddingPx: Int,
  focusScale: Float,
  smoothScroll: Boolean,
) {
  val safeItemIndex = itemIndex.coerceIn(0, (totalItems - 1).coerceAtLeast(0))
  val layout = layoutInfo
  val viewportTop = layout.viewportStartOffset
  val viewportBottom = layout.viewportEndOffset
  val itemHeightPx = layout.visibleItemsInfo.firstOrNull { item -> item.index == safeItemIndex }?.size
    ?: layout.visibleItemsInfo.firstOrNull()?.size
    ?: fallbackItemHeightPx
  val focusOverflowPx = ((itemHeightPx * (focusScale - 1f)) / 2f).roundToInt()
  val edgeInsetPx = scrollInsetPx + focusOverflowPx
  val focusedRow = layout.visibleItemsInfo.firstOrNull { item -> item.index == safeItemIndex }

  if (focusedRow != null) {
    val targetTop = (viewportTop + focusedRowTopPaddingPx.coerceAtLeast(edgeInsetPx))
      .coerceAtMost(viewportBottom - edgeInsetPx - focusedRow.size)
      .coerceAtLeast(viewportTop + edgeInsetPx)
    val scrollDelta = focusedRow.offset - targetTop
    if (abs(scrollDelta) <= BiliMotion.FocusScrollMinDeltaPx) {
      return
    }
    if (smoothScroll) {
      animateScrollBy(
        value = scrollDelta.toFloat(),
        animationSpec = tween(
          durationMillis = BiliMotion.FocusScrollMs,
          easing = BiliMotion.FocusScrollEasing,
        ),
      )
    } else {
      scroll {
        scrollBy(scrollDelta.toFloat())
      }
    }
    return
  }

  if (smoothScroll) {
    animateScrollToItem(safeItemIndex, scrollOffset = -focusedRowTopPaddingPx)
  } else {
    scrollToItem(safeItemIndex, scrollOffset = -focusedRowTopPaddingPx)
  }
}

private fun Int.shouldLoadMore(totalItems: Int, threshold: Int): Boolean {
  return this >= totalItems - threshold
}

private const val TvGridPrefetchRows = 3
private const val TvGridRevealRows = 4

/**
 * A row of cards takes 10+ ms to compose on the target TV CPU, more than the idle time of one frame,
 * so the default one-item scroll prefetch ends up composing during measure. Precompose three rows on
 * each side after every layout instead, while the list is idle.
 */
@OptIn(ExperimentalFoundationApi::class)
private class TvGridPrefetchStrategy(private val rows: Int) : LazyListPrefetchStrategy {
  private val handles = mutableMapOf<Int, LazyLayoutPrefetchState.PrefetchHandle>()

  override fun LazyListPrefetchScope.onScroll(delta: Float, layoutInfo: LazyListLayoutInfo) = Unit

  override fun LazyListPrefetchScope.onVisibleItemsUpdated(layoutInfo: LazyListLayoutInfo) {
    val visible = layoutInfo.visibleItemsInfo
    if (visible.isEmpty()) return
    val first = visible.first().index
    val last = visible.last().index
    // Visible rows are owned by the layout now; their handles must not be cancelled.
    handles.keys.filter { it in first..last }.forEach(handles::remove)
    val targets = (((first - rows) until first) + ((last + 1)..(last + rows)))
      .filter { it in 0 until layoutInfo.totalItemsCount }
      .toSet()
    handles.keys.filter { it !in targets }.forEach { handles.remove(it)?.cancel() }
    targets.forEach { index -> if (index !in handles) handles[index] = schedulePrefetch(index) }
  }

  override fun NestedPrefetchScope.onNestedPrefetch(firstVisibleItemIndex: Int) = Unit
}
