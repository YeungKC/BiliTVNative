package com.kirin.bilitv.ui.favorite

import com.kirin.bilitv.ui.focus.BiliChipRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.kirin.bilitv.ui.common.Text
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kirin.bilitv.R
import com.kirin.bilitv.core.model.FavoriteFolder
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.ui.common.FeedStatusScreen
import com.kirin.bilitv.ui.common.VideoGridSkeleton
import com.kirin.bilitv.ui.home.AdaptiveVideoGrid
import com.kirin.bilitv.ui.home.VideoCardMode
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.LocalHomeColors
import com.kirin.bilitv.ui.i18n.convertChineseText
import kotlinx.coroutines.launch

@Stable
internal class FavoriteFocusState {
  var focusedVideoIndex by mutableIntStateOf(0)
  var focusedVideoKey by mutableStateOf("")

  fun clear() {
    focusedVideoIndex = 0
    focusedVideoKey = ""
  }
}

@Composable
internal fun FavoriteScreen(
  viewModel: FavoriteViewModel,
  focusState: FavoriteFocusState,
  isLoggedIn: Boolean,
  autoConfirmOnFocus: Boolean,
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
      .fillMaxSize(),
  ) {
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
    ) {
      if (!isLoggedIn) {
        FeedStatusScreen(message = stringResource(R.string.favorite_login_required))
      } else {
        when (val currentState = state) {
          FavoriteState.Loading -> Row(
            Modifier.fillMaxSize().padding(horizontal = BiliSizing.TvSafeAreaHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Xxl),
          ) {
            VideoGridSkeleton(Modifier.weight(1f), topPadding = BiliSpacing.Md, horizontalPadding = BiliSpacing.None)
          }
          FavoriteState.Empty -> FeedStatusScreen(message = stringResource(R.string.favorite_empty))
          is FavoriteState.Failed -> FeedStatusScreen(
            message = stringResource(R.string.favorite_failed_with_message, currentState.message),
            actionLabel = stringResource(R.string.action_retry),
            onAction = {
              focusState.clear()
              viewModel.retrySelectedFolder()
            },
            actionFocusRequester = firstItemFocusRequester,
          )
          is FavoriteState.Success -> FavoriteContent(
            folders = currentState.folders,
            selectedFolderIndex = currentState.selectedFolderIndex,
            videos = currentState.videos,
            loadingVideos = currentState.loadingVideos,
            errorMessage = currentState.errorMessage,
            focusState = focusState,
            firstItemFocusRequester = firstItemFocusRequester,
            restoreFocusRequestKey = restoreFocusRequestKey,
            onRestoreFocusHandled = onRestoreFocusHandled,
            onMoveLeftToNav = onMoveLeftToNav,
            onVideoSelected = onVideoSelected,
            onFolderSelected = { index ->
              focusState.clear()
              viewModel.selectFolder(index)
            },
            onRetryFolder = viewModel::retrySelectedFolder,
            onLoadMore = viewModel::loadMore,
            autoConfirmOnFocus = autoConfirmOnFocus,
          )
        }
      }
    }
  }
}

@Composable
private fun FavoriteContent(
  folders: List<FavoriteFolder>,
  selectedFolderIndex: Int,
  videos: List<VideoSummary>,
  loadingVideos: Boolean,
  errorMessage: String?,
  focusState: FavoriteFocusState,
  firstItemFocusRequester: FocusRequester,
  restoreFocusRequestKey: Int,
  onRestoreFocusHandled: (Int) -> Unit,
  onMoveLeftToNav: () -> Boolean,
  onVideoSelected: (VideoSummary) -> Unit,
  onFolderSelected: (Int) -> Unit,
  onRetryFolder: () -> Unit,
  onLoadMore: () -> Unit,
  autoConfirmOnFocus: Boolean,
) {
  val selectedFolderFocusRequester = remember { FocusRequester() }
  val folderFocusScope = rememberCoroutineScope()
  fun requestFolderFocus(): Boolean {
    if (folders.isEmpty()) return false
    folderFocusScope.launch {
      withFrameNanos { }
      runCatching { selectedFolderFocusRequester.requestFocus() }
    }
    return true
  }

  val topExit = com.kirin.bilitv.ui.focus.LocalContentTopExit.current
  val selectedFolder = folders.getOrNull(selectedFolderIndex.coerceIn(0, (folders.size - 1).coerceAtLeast(0)))
  Column(modifier = Modifier.fillMaxSize()) {
    if (selectedFolder != null) {
      // Folders are a second chip row under 我的, the same pattern as 追番's 番剧/影视.
      BiliChipRow(
        items = folders,
        selected = selectedFolder,
        label = { convertChineseText(it.title) },
        selectedFocusRequester = selectedFolderFocusRequester,
        downFocusRequester = firstItemFocusRequester.takeIf { videos.isNotEmpty() || errorMessage != null },
        onMoveLeftFromFirst = onMoveLeftToNav,
        onSelect = { folder -> onFolderSelected(folders.indexOf(folder)) },
        topPadding = BiliSpacing.Sm,
        onMoveUp = topExit,
        modifier = Modifier.then(
          if (videos.isEmpty() && !loadingVideos && errorMessage == null) Modifier.focusRequester(firstItemFocusRequester) else Modifier,
        ),
      )
    }
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
    ) {
      when {
        loadingVideos && videos.isEmpty() -> VideoGridSkeleton(topPadding = BiliSpacing.Md)
        errorMessage != null && videos.isEmpty() -> FeedStatusScreen(
          message = stringResource(R.string.favorite_failed_with_message, errorMessage),
          actionLabel = stringResource(R.string.action_retry),
          onAction = onRetryFolder,
          actionFocusRequester = firstItemFocusRequester,
        )
        videos.isEmpty() -> FeedStatusScreen(message = stringResource(R.string.favorite_folder_empty))
        else -> Column {
          if (errorMessage != null) com.kirin.bilitv.ui.detail.DetailAction(stringResource(R.string.action_retry), onClick = onRetryFolder)
          AdaptiveVideoGrid(
          videos = videos,
          keyFactory = { _, video -> if (video.seasonId > 0) "season-${video.seasonId}" else video.bvid },
          firstItemFocusRequester = firstItemFocusRequester,
          restoredFocusIndex = videos.indexOfFirst { video ->
            (if (video.seasonId > 0) "season-${video.seasonId}" else video.bvid) == focusState.focusedVideoKey
          }.takeIf { it >= 0 } ?: focusState.focusedVideoIndex,
          restoreFocusRequestKey = restoreFocusRequestKey,
          onRestoreFocusHandled = onRestoreFocusHandled,
          onFocusedIndexChange = { index, video ->
            focusState.focusedVideoIndex = index
            focusState.focusedVideoKey = if (video.seasonId > 0) "season-${video.seasonId}" else video.bvid
          },
          onLoadMore = onLoadMore,
          onMoveLeftToNav = onMoveLeftToNav,
          onMoveUpFromFirstRow = ::requestFolderFocus,
          onVideoSelected = onVideoSelected,
          modifier = Modifier.fillMaxSize(),
          topPadding = BiliSpacing.Md,
          cardMode = VideoCardMode.Standard,
        )
        }
      }
    }
  }
}
