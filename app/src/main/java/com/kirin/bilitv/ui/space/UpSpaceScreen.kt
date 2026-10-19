package com.kirin.bilitv.ui.space

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import com.kirin.bilitv.ui.common.Text
import coil.compose.AsyncImage
import com.kirin.bilitv.R
import com.kirin.bilitv.core.image.buildOwnerAvatarRequest
import com.kirin.bilitv.core.model.SearchUser
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.network.VideoRepository
import com.kirin.bilitv.ui.common.FeedStatusScreen
import com.kirin.bilitv.ui.common.VideoGridSkeleton
import com.kirin.bilitv.ui.detail.DetailAction
import com.kirin.bilitv.ui.home.AdaptiveVideoGrid
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal class UpSpacePageState(val mid: Long) {
  var profile by mutableStateOf<SearchUser?>(null)
  var videos by mutableStateOf<List<VideoSummary>?>(null)
  var order by mutableStateOf("pubdate")
  var focusedIndex by mutableIntStateOf(0)
  var returningFromVideo by mutableStateOf(false)
  var loadedPage = 0
  var end by mutableStateOf(false)
  var lastLoadedAt = 0L
  fun needsRefresh(nowMs: Long = android.os.SystemClock.elapsedRealtime()): Boolean =
    lastLoadedAt > 0 && nowMs - lastLoadedAt >= 60 * 60 * 1000L
}

@Composable
internal fun UpSpaceScreen(
  user: SearchUser,
  repository: VideoRepository,
  onVideoSelected: (VideoSummary) -> Unit,
  onBack: () -> Unit,
  pageState: UpSpacePageState = remember(user.mid) { UpSpacePageState(user.mid) },
) {
  val colors = LocalHomeColors.current
  val context = LocalContext.current
  val policy = LocalBiliPerformancePolicy.current
  val scope = rememberCoroutineScope()
  val profile = pageState.profile ?: user
  val videos = pageState.videos.orEmpty()
  var relation by remember(user.mid) { mutableStateOf<Int?>(null) }
  val order = pageState.order
  val focusedIndex = pageState.focusedIndex
  var returningFromVideo by pageState::returningFromVideo
  val expiredOnEntry = remember(pageState) {
    pageState.needsRefresh()
  }
  var page by remember(pageState, order) { mutableIntStateOf(if (expiredOnEntry) 1 else pageState.loadedPage.coerceAtLeast(1)) }
  var loading by remember(pageState, order) { mutableStateOf(pageState.videos == null) }
  var failed by remember(pageState, order) { mutableStateOf(false) }
  var retry by remember { mutableIntStateOf(0) }
  var busy by remember { mutableStateOf(false) }
  var actionFailed by remember { mutableStateOf(false) }
  var profileFailed by remember { mutableStateOf(false) }
  var confirmBlock by remember { mutableStateOf(false) }
  val sortFocus = remember { FocusRequester() }
  val blockFocus = remember { FocusRequester() }
  val videoFocus = remember { FocusRequester() }
  val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner, pageState) {
    var firstResume = true
    val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
      if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        if (!firstResume && pageState.needsRefresh()) {
          page = 1
          retry++
        }
        firstResume = false
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }
  BackHandler(onBack = onBack)
  LaunchedEffect(user.mid, retry) {
    try {
      if (pageState.profile == null || expiredOnEntry || retry > 0) pageState.profile = repository.getSpaceProfile(user.mid)
      profileFailed = false
    } catch (cancelled: CancellationException) { throw cancelled
    } catch (_: Exception) { profileFailed = true }
    try { relation = repository.getRelationAttribute(user.mid)
    } catch (cancelled: CancellationException) { throw cancelled
    } catch (_: Exception) { actionFailed = true }
  }
  LaunchedEffect(user.mid, order, page, retry, relation == 128) {
    if (relation == 128) { pageState.videos = null; pageState.loadedPage = 0; loading = false; return@LaunchedEffect }
    if (pageState.videos != null && page == pageState.loadedPage && retry == 0 && !expiredOnEntry) return@LaunchedEffect
    loading = true
    failed = false
    try {
      val next = repository.getSpaceVideos(user.mid, page, order)
      val previous = if (page == 1) emptyList() else videos
      val merged = (previous + next).distinctBy { it.bvid }
      pageState.videos = merged
      pageState.loadedPage = page
      pageState.end = next.isEmpty() || merged.size == previous.size
      if (page == 1) pageState.lastLoadedAt = android.os.SystemClock.elapsedRealtime()
    } catch (cancelled: CancellationException) { throw cancelled
    } catch (_: Exception) { failed = true
    } finally { loading = false }
  }
  LaunchedEffect(user.mid) { if (!returningFromVideo) { withFrameNanos { }; sortFocus.requestFocus() } }
  Column(Modifier.fillMaxSize().padding(top = BiliSizing.TvSafeAreaVerticalPadding)) {
    Row(Modifier.fillMaxWidth().padding(horizontal = BiliSizing.TvSafeAreaHorizontalPadding),
      verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Lg)) {
      AsyncImage(
        model = remember(profile.face, policy.imageMemoryCacheEnabled) {
          buildOwnerAvatarRequest(context, profile.face, policy.ownerAvatarSizePx,
            memoryCacheEnabled = policy.imageMemoryCacheEnabled)
        }, contentDescription = null, contentScale = ContentScale.Crop,
        modifier = Modifier.size(BiliSizing.AccountAvatarSize).clip(CircleShape),
      )
      Column(Modifier.weight(1f)) {
        Text(profile.name, color = colors.textPrimary, fontSize = BiliTypography.ScreenTitle)
        Text(profile.signature, color = colors.textSecondary, fontSize = BiliTypography.BodySmall, maxLines = 2)
      }
      DetailAction(stringResource(if (order == "pubdate") R.string.space_latest else R.string.space_popular),
        Modifier.focusRequester(sortFocus).focusProperties { down = if (!loading && relation != 128) videoFocus else FocusRequester.Cancel }) {
        pageState.loadedPage = 0
        pageState.videos = null
        pageState.end = false
        pageState.order = if (order == "pubdate") "click" else "pubdate"
        pageState.focusedIndex = 0
      }
      if (relation != 128) DetailAction(stringResource(if (relation == 2 || relation == 6) R.string.detail_followed else R.string.detail_follow),
        loading = busy || (relation == null && !actionFailed)) {
        if (!busy && relation != null) {
          busy = true
          scope.launch {
            try {
              val follow = relation != 2 && relation != 6
              check(repository.setFollowStatus(user.mid, follow))
              relation = if (follow) 2 else 0
              actionFailed = false
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) { actionFailed = true
            } finally { busy = false }
          }
        }
      }
      DetailAction(stringResource(if (relation == 128) R.string.space_unblock else R.string.space_block),
        Modifier.focusRequester(blockFocus)) { if (!busy && relation != null) confirmBlock = true }
    }
    if (profileFailed) DetailAction(stringResource(R.string.action_retry)) { retry++ }
    if (actionFailed) Text(stringResource(R.string.detail_action_failed), color = colors.textSecondary,
      modifier = Modifier.padding(horizontal = BiliSizing.TvSafeAreaHorizontalPadding), fontSize = BiliTypography.BodySmall)
    Box(Modifier.weight(1f).fillMaxWidth()) {
      when {
        relation == 128 -> FeedStatusScreen(stringResource(R.string.space_blocked))
        loading && videos.isEmpty() -> VideoGridSkeleton()
        videos.isEmpty() -> FeedStatusScreen(stringResource(if (failed) R.string.feed_load_failed else R.string.search_empty),
          stringResource(R.string.action_retry), { retry++ }, videoFocus)
        else -> Column {
          if (failed) DetailAction(stringResource(R.string.action_retry)) { retry++ }
          AdaptiveVideoGrid(videos, videoFocus, focusedIndex, if (returningFromVideo) 1 else 0, { returningFromVideo = false },
            onFocusedIndexChange = { index, _ -> pageState.focusedIndex = index },
            onLoadMore = { if (!loading && !failed && !pageState.end) { loading = true; page++ } },
            onRefresh = { page = 1; retry++ },
            onMoveLeftToNav = { sortFocus.requestFocus() },
            onMoveUpFromFirstRow = { sortFocus.requestFocus() },
            onVideoSelected = { returningFromVideo = true; onVideoSelected(it) }, modifier = Modifier.fillMaxSize())
        }
      }
    }
  }
  if (confirmBlock) {
    val cancel = remember { FocusRequester() }
    fun dismiss() { if (!busy) { confirmBlock = false; blockFocus.requestFocus() } }
    Dialog(onDismissRequest = ::dismiss) {
      Column(Modifier.width(BiliSizing.SettingsChoiceWidth).background(colors.backgroundBottom, androidx.compose.foundation.shape.RoundedCornerShape(BiliRadius.Card)).padding(BiliSpacing.Xl),
        verticalArrangement = Arrangement.spacedBy(BiliSpacing.Lg)) {
        Text(stringResource(if (relation == 128) R.string.space_unblock_confirm else R.string.space_block_confirm),
          color = colors.textPrimary, fontSize = BiliTypography.SectionTitle)
        DetailAction(stringResource(R.string.action_confirm)) {
          if (!busy) {
            busy = true
            scope.launch {
              try {
                repository.setBlocked(user.mid, relation != 128)
                relation = if (relation == 128) 0 else 128
                actionFailed = false
                busy = false
                dismiss()
              } catch (cancelled: CancellationException) { throw cancelled
              } catch (_: Exception) { actionFailed = true
              } finally { busy = false }
            }
          }
        }
        if (actionFailed) Text(stringResource(R.string.detail_action_failed), color = colors.textSecondary)
        DetailAction(stringResource(R.string.action_cancel), Modifier.focusRequester(cancel), onClick = ::dismiss)
      }
      LaunchedEffect(Unit) { withFrameNanos { }; cancel.requestFocus() }
    }
  }
}
