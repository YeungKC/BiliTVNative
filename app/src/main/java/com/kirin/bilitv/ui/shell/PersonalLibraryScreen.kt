package com.kirin.bilitv.ui.shell

import com.kirin.bilitv.ui.focus.inkOnFocus
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.*
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.kirin.bilitv.ui.common.Text
import com.kirin.bilitv.R
import com.kirin.bilitv.core.model.SearchUser
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.network.VideoRepository
import com.kirin.bilitv.ui.common.FeedStatusScreen
import com.kirin.bilitv.ui.common.VideoGridSkeleton
import com.kirin.bilitv.ui.detail.DetailAction
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.home.AdaptiveVideoGrid
import com.kirin.bilitv.ui.space.UpSpaceScreen
import com.kirin.bilitv.ui.theme.*
import kotlinx.coroutines.CancellationException

internal class PersonalLibraryPageState {
  var type by mutableIntStateOf(1)
  var videos by mutableStateOf<List<VideoSummary>>(emptyList())
  var users by mutableStateOf<List<SearchUser>>(emptyList())
  var title by mutableStateOf("")
  var end by mutableStateOf(false)
  var loadedPage = 0
  var lastLoadedAt = 0L
  fun needsRefresh(nowMs: Long = android.os.SystemClock.elapsedRealtime()): Boolean =
    lastLoadedAt > 0 && nowMs - lastLoadedAt >= 60 * 60 * 1000L
  var upSpace: com.kirin.bilitv.ui.space.UpSpacePageState? = null
}

@Composable
internal fun PersonalLibraryScreen(
  destination: AppDestination,
  repository: VideoRepository,
  isLoggedIn: Boolean,
  firstFocus: FocusRequester,
  onMoveLeft: () -> Boolean,
  onVideoSelected: (VideoSummary) -> Unit,
  pageState: PersonalLibraryPageState = remember(destination, isLoggedIn) { PersonalLibraryPageState() },
) {
    var selectedMid by rememberSaveable { mutableLongStateOf(0) }
    var type by pageState::type
    val expiredOnEntry = remember(pageState) {
      pageState.needsRefresh()
    }
    var page by remember(pageState, type) { mutableIntStateOf(if (expiredOnEntry) 1 else pageState.loadedPage.coerceAtLeast(1)) }
    var retry by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(pageState.loadedPage == 0) }
    var failed by remember { mutableStateOf(false) }
    var end by pageState::end
    var videos by pageState::videos
    var users by pageState::users
    var title by pageState::title
    var focused by rememberSaveable { mutableIntStateOf(0) }
    var returnFocus by rememberSaveable { mutableStateOf(false) }
    var returnFromVideo by rememberSaveable { mutableStateOf(false) }
    val columns = 3
    val colors = LocalHomeColors.current
    val gridFocus = remember { FocusRequester() }
    val typeFocus = remember { FocusRequester() }
    val userFocus = remember { FocusRequester() }
    val userListState = rememberLazyListState()
    val creatorTextShaper = com.kirin.bilitv.ui.common.rememberCreatorTextShaper()
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, pageState) {
      var firstResume = true
      val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
        if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
          if (!firstResume && selectedMid == 0L && pageState.needsRefresh()) {
            page = 1
            retry++
          }
          firstResume = false
        }
      }
      lifecycleOwner.lifecycle.addObserver(observer)
      onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val requiresLogin = destination == AppDestination.FollowUps || destination == AppDestination.FollowBangumi
    LaunchedEffect(destination, type, page, retry, isLoggedIn) {
      if (requiresLogin && !isLoggedIn) { loading = false; return@LaunchedEffect }
      if (pageState.loadedPage == page && retry == 0 && !expiredOnEntry) return@LaunchedEffect
      loading = true
      failed = false
      try {
        when (destination) {
          AppDestination.FollowUps -> {
            val next = repository.getFollowingUsers(page)
            creatorTextShaper.shape(next.map { it.name to it.signature })
            val before = if (page == 1) emptyList() else users
            users = (before + next).distinctBy { it.mid }
            end = next.isEmpty() || before.size == users.size
          }
          AppDestination.Weekly -> {
            val result = repository.getWeeklyVideos()
            title = result.first
            videos = result.second
            end = true
          }
          else -> {
            val next = if (destination == AppDestination.FollowBangumi) repository.getFollowedSeasons(type, page)
              else repository.getRecommendVideos(page)
            val before = if (page == 1) emptyList() else videos
            videos = (before + next).distinctBy { if (it.seasonId > 0) "season-${it.seasonId}" else it.bvid }
            end = next.isEmpty() || before.size == videos.size
          }
        }
        pageState.loadedPage = page
        if (page == 1) pageState.lastLoadedAt = android.os.SystemClock.elapsedRealtime()
      } catch (cancelled: CancellationException) { throw cancelled
      } catch (_: Exception) { failed = true
      } finally { loading = false }
    }
    if (selectedMid > 0) {
      UpSpaceScreen(users.find { it.mid == selectedMid } ?: SearchUser(selectedMid, "", "", ""), repository,
        onVideoSelected, { selectedMid = 0; pageState.upSpace = null; returnFocus = true },
        pageState = pageState.upSpace?.takeIf { it.mid == selectedMid }
          ?: com.kirin.bilitv.ui.space.UpSpacePageState(selectedMid).also { pageState.upSpace = it })
      return
    }
    LaunchedEffect(returnFocus, users.size) {
      if (returnFocus && users.isNotEmpty()) {
        focused = focused.coerceIn(0, users.lastIndex)
        userListState.scrollToItem(focused / columns)
        withFrameNanos { }
        userFocus.requestFocus()
        returnFocus = false
      }
    }
    val topExit = com.kirin.bilitv.ui.focus.LocalContentTopExit.current
    Column(Modifier.fillMaxSize().padding(top = BiliSpacing.Lg)) {
      if (destination == AppDestination.FollowBangumi) {
        // Second-level filter: same chip as the page chips, one row lower.
        Row(Modifier.padding(horizontal = BiliSizing.TvSafeAreaHorizontalPadding), horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md)) {
          listOf(1 to R.string.rank_bangumi, 2 to R.string.rank_film).forEach { (value, label) ->
            com.kirin.bilitv.ui.focus.BiliChip(stringResource(label), selected = value == type,
              modifier = Modifier.then(if (value == type) Modifier.focusRequester(firstFocus).focusRequester(typeFocus) else Modifier)
                .focusProperties { down = if (loading && videos.isEmpty()) FocusRequester.Cancel else gridFocus }
                .onPreviewKeyEvent { event ->
                  if (event.type != KeyEventType.KeyDown) false
                  else if (event.key == Key.DirectionUp) topExit()
                  else if (value == 1 && event.key == Key.DirectionLeft) onMoveLeft() else false
                },
              onFocused = {
                if (type != value) {
                  pageState.loadedPage = 0
                  videos = emptyList()
                  end = false
                  type = value
                  focused = 0
                }
              },
              onClick = { runCatching { gridFocus.requestFocus() } })
          }
        }
      } else if (title.isNotBlank()) {
        // Only page-specific titles (e.g. the weekly issue); the chip above already names the page.
        Text(title, color = colors.textPrimary, fontSize = BiliTypography.SectionTitle, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = BiliSizing.TvSafeAreaHorizontalPadding), maxLines = 1)
      }
      Box(Modifier.weight(1f).fillMaxWidth()) {
        when {
          requiresLogin && !isLoggedIn -> FeedStatusScreen(stringResource(R.string.detail_sign_in_required),
            stringResource(R.string.player_control_back), { onMoveLeft() }, if (destination == AppDestination.FollowBangumi) gridFocus else firstFocus)
          loading && users.isEmpty() && videos.isEmpty() -> VideoGridSkeleton()
          users.isEmpty() && videos.isEmpty() -> FeedStatusScreen(
            stringResource(if (failed) R.string.feed_load_failed else R.string.search_empty),
            stringResource(R.string.action_retry), { retry++ }, if (destination == AppDestination.FollowBangumi) gridFocus else firstFocus)
          destination == AppDestination.FollowUps -> {
            val rows = users.chunked(columns)
            val requesters = remember(users) { users.associate { it.mid to FocusRequester() } }
            LazyColumn(state = userListState, modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(horizontal = BiliSizing.TvSafeAreaHorizontalPadding, vertical = BiliSpacing.Lg),
              verticalArrangement = Arrangement.spacedBy(BiliSpacing.Lg)) {
              itemsIndexed(rows) { rowIndex, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Lg)) {
                  row.forEachIndexed { column, user ->
                    val index = rowIndex * columns + column
                    com.kirin.bilitv.ui.common.CreatorTile(user.name, user.signature, user.face, Modifier.weight(1f)
                      .focusRequester(requesters.getValue(user.mid))
                      .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                      .then(if (index == focused) Modifier.focusRequester(userFocus) else Modifier)
                      .focusProperties {
                        if (column > 0) left = requesters.getValue(row[column - 1].mid)
                        if (column < row.lastIndex) right = requesters.getValue(row[column + 1].mid) else right = FocusRequester.Cancel
                        if (rowIndex > 0) up = requesters.getValue(users[index - columns].mid)
                        if (rowIndex < rows.lastIndex) down = requesters.getValue(users[(index + columns).coerceAtMost(users.lastIndex)].mid)
                        else down = FocusRequester.Cancel
                      }.onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) false
                        else if (column == 0 && event.key == Key.DirectionLeft) onMoveLeft()
                        else if (rowIndex == 0 && event.key == Key.DirectionUp) topExit() else false
                      },
                      onFocused = { focused = index; if (index >= users.size - columns && !loading && !failed && !end) { loading = true; page++ } },
                      onClick = { selectedMid = user.mid })
                  }
                  repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
              }
              if (failed) item { DetailAction(stringResource(R.string.action_retry)) { retry++ } }
            }
          }
          else -> Column {
            if (failed) DetailAction(stringResource(R.string.action_retry)) { retry++ }
            AdaptiveVideoGrid(videos, if (destination == AppDestination.FollowBangumi) gridFocus else firstFocus,
            focused, if (returnFromVideo) 1 else 0, { returnFromVideo = false }, { index, _ -> focused = index },
            onLoadMore = { if (!loading && !failed && !end) { loading = true; page++ } },
            onRefresh = { page = 1; retry++ }, onMoveLeftToNav = onMoveLeft,
            onMoveUpFromFirstRow = { if (destination == AppDestination.FollowBangumi) typeFocus.requestFocus() else topExit() },
            onVideoSelected = { returnFromVideo = true; onVideoSelected(it) }, modifier = Modifier.fillMaxSize(),
            keyFactory = { _, video -> if (video.seasonId > 0) "season-${video.seasonId}" else video.bvid })
          }
        }
      }
    }
}

