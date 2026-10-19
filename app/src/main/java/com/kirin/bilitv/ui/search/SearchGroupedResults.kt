package com.kirin.bilitv.ui.search

import com.kirin.bilitv.ui.common.CreatorTile
import com.kirin.bilitv.ui.common.bleedHorizontally
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import com.kirin.bilitv.core.image.buildOwnerAvatarRequest
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.kirin.bilitv.ui.common.Text
import coil.compose.AsyncImage
import com.kirin.bilitv.R
import com.kirin.bilitv.core.image.buildVideoThumbnailRequest
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.ui.common.FeedStatusScreen
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.home.VideoCard
import com.kirin.bilitv.ui.i18n.convertChineseText
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
internal fun SearchGroupedResults(
  query: String,
  state: SearchResultState,
  viewModel: SearchViewModel,
  focusState: SearchFocusState,
  firstFocusRequester: FocusRequester,
  onMoveUp: () -> Boolean,
  onMoveLeft: () -> Boolean,
  onVideoSelected: (VideoSummary) -> Unit,
  onBeforeOpenCollection: () -> Unit,
  onLiveSelected: (com.kirin.bilitv.core.model.LiveRoomSummary) -> Unit,
  horizontalPadding: Dp = BiliSizing.TvSafeAreaHorizontalPadding,
  restoreFocus: Boolean = false,
  onRestored: () -> Unit = {},
) {
  when (state) {
    SearchResultState.Loading -> Column(
      Modifier.fillMaxSize().padding(horizontal = horizontalPadding, vertical = BiliSpacing.Lg),
      verticalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
    ) {
      com.kirin.bilitv.ui.common.SkeletonLine(BiliSkeleton.MetaWidthFraction)
      Row(horizontalArrangement = Arrangement.spacedBy(BiliSizing.VideoGridSpacing)) {
        repeat(BiliSizing.VideoGridColumns) {
          com.kirin.bilitv.ui.common.SkeletonVideoCard(Modifier.width(BiliSizing.SearchResultCardWidth))
        }
      }
    }
    SearchResultState.Empty -> FeedStatusScreen(stringResource(R.string.search_empty))
    is SearchResultState.Failed -> FeedStatusScreen(
      stringResource(R.string.search_failed_with_message, state.message),
      stringResource(R.string.action_retry), viewModel::retry, firstFocusRequester,
    )
    is SearchResultState.Success -> {
      val groups = buildList {
        if (state.videos.isNotEmpty()) add(SearchGroup(R.string.search_group_videos, state.videos.map { video ->
          SearchCardItem("video-${video.bvid}", video.title, video.pic, video.ownerName, video) {
            focusState.focusedResultKey = "video-${video.bvid}"
            onVideoSelected(video)
          }
        }))
        fun addSeasons(title: Int, entries: List<com.kirin.bilitv.core.model.SearchSeason>) {
          if (entries.isNotEmpty()) add(SearchGroup(title, entries.map { season ->
            SearchCardItem("season-${season.seasonId}", season.title, season.cover, season.subtitle) {
              focusState.focusedResultKey = "season-${season.seasonId}"
              onVideoSelected(VideoSummary("", season.title, season.cover, "", "", 0, 0, 0, 0, 0, "", seasonId = season.seasonId))
            }
          }))
        }
        addSeasons(R.string.search_group_bangumi, state.sections.bangumi)
        addSeasons(R.string.search_group_movies, state.sections.movies)
        if (state.sections.users.isNotEmpty()) add(SearchGroup(R.string.search_group_users, state.sections.users.map { user ->
          SearchCardItem("user-${user.mid}", user.name, user.face, user.signature) {
            focusState.focusedResultKey = "user-${user.mid}"
            onBeforeOpenCollection()
            viewModel.openUser(user)
          }
        }))
        if (state.sections.liveRooms.isNotEmpty()) add(SearchGroup(R.string.nav_live, state.sections.liveRooms.map { room ->
          SearchCardItem("live-${room.roomId}", room.title, room.coverUrl, room.anchorName) {
            focusState.focusedResultKey = "live-${room.roomId}"
            onLiveSelected(room)
          }
        }))
      }
      val scope = rememberCoroutineScope()
      var focusJob by remember { mutableStateOf<Job?>(null) }
      val listState = rememberLazyListState()
      val rowStates = groups.map { rememberLazyListState() }
      val requesters = remember(query) { mutableMapOf<String, FocusRequester>() }
      groups.flatMap { it.items }.forEach { requesters.getOrPut(it.key) { FocusRequester() } }
      val colors = LocalHomeColors.current
      LazyColumn(
        state = listState, modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = BiliSpacing.Lg),
        verticalArrangement = Arrangement.spacedBy(BiliSpacing.Xl),
      ) {
        itemsIndexed(groups, key = { _, group -> group.title }) { groupIndex, group ->
          Column(verticalArrangement = Arrangement.spacedBy(BiliSpacing.Md)) {
            Text(stringResource(group.title), color = colors.textPrimary,
              fontSize = BiliTypography.SectionTitle, fontWeight = FontWeight.SemiBold)
            LazyRow(state = rowStates[groupIndex], horizontalArrangement = Arrangement.spacedBy(BiliSizing.VideoGridSpacing),
              modifier = Modifier.bleedHorizontally(horizontalPadding),
              contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = BiliSpacing.Md)) {
              itemsIndexed(group.items, key = { _, item -> item.key }) { column, item ->
                val isUser = group.title == R.string.search_group_users
                val modifier = Modifier.width(if (isUser) BiliSizing.CreatorTileWidth else BiliSizing.RowCardWidth)
                  .focusRequester(requesters.getValue(item.key))
                  .then(if (groupIndex == 0 && column == 0) Modifier.focusRequester(firstFocusRequester) else Modifier)
                  .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                      Key.DirectionLeft -> if (column == 0) onMoveLeft() else false
                      Key.DirectionUp, Key.DirectionDown -> {
                        val next = groupIndex + if (event.key == Key.DirectionUp) -1 else 1
                        if (next < 0) onMoveUp()
                        else if (next >= groups.size) true
                        else {
                          if (focusJob?.isActive != true) {
                            focusJob = scope.launch {
                              val targetColumn = column.coerceAtMost(groups[next].items.lastIndex)
                              listState.scrollToItem(next)
                              rowStates[next].scrollToItem(targetColumn)
                              withFrameNanos { }
                              requesters.getValue(groups[next].items[targetColumn].key).requestFocus()
                            }
                          }
                          true
                        }
                      }
                      else -> false
                    }
                  }
                val focused = {
                  focusState.focusedResultKey = item.key
                  if (item.video != null && column >= group.items.size - 4) viewModel.loadNextPage()
                }
                // Every result is the app's standard card; only creators get the round-avatar tile.
                when {
                  item.video != null -> VideoCard(item.video, modifier, onFocused = focused, onClick = item.onClick)
                  isUser -> CreatorTile(item.title, item.subtitle, item.pic, modifier, focused, item.onClick)
                  else -> VideoCard(item.asCardSummary(), modifier, onFocused = focused, onClick = item.onClick)
                }
              }
              if (group.title == R.string.search_group_videos && state.loadMoreError.isNotBlank()) item {
                BiliFocusableSurface(onClick = viewModel::loadNextPage) {
                  Text(stringResource(R.string.action_retry), color = LocalHomeColors.current.textPrimary,
                    modifier = Modifier.padding(BiliSpacing.Lg))
                }
              }
            }
          }
        }
      }
      LaunchedEffect(restoreFocus, query) {
        if (!restoreFocus || groups.isEmpty()) return@LaunchedEffect
        val groupIndex = groups.indexOfFirst { group -> group.items.any { it.key == focusState.focusedResultKey } }
          .coerceAtLeast(0)
        val column = groups[groupIndex].items.indexOfFirst { it.key == focusState.focusedResultKey }.coerceAtLeast(0)
        listState.scrollToItem(groupIndex)
        rowStates[groupIndex].scrollToItem(column)
        withFrameNanos { }
        requesters.getValue(groups[groupIndex].items[column].key).requestFocus()
        onRestored()
      }
    }
  }
}

private fun SearchCardItem.asCardSummary() = VideoSummary(
  bvid = key, title = title, pic = pic, ownerName = subtitle, ownerFace = "", ownerMid = 0,
  view = 0, danmaku = 0, duration = 0, pubdate = 0, badge = "",
)

private data class SearchGroup(val title: Int, val items: List<SearchCardItem>)
private data class SearchCardItem(
  val key: String, val title: String, val pic: String, val subtitle: String,
  val video: VideoSummary? = null, val onClick: () -> Unit,
)
