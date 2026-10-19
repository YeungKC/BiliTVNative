package com.kirin.bilitv.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.kirin.bilitv.ui.common.Text
import com.kirin.bilitv.R
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.player.PlaybackRepository
import com.kirin.bilitv.core.player.PlayerComment
import com.kirin.bilitv.ui.common.SkeletonBlock
import com.kirin.bilitv.ui.common.SkeletonLine
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import com.kirin.bilitv.ui.detail.CommentCard
import com.kirin.bilitv.ui.detail.DetailAction
import com.kirin.bilitv.ui.detail.DetailTextScreen
import com.kirin.bilitv.ui.theme.*
import kotlinx.coroutines.CancellationException

@Composable
internal fun PlayerCommentsPanel(
  videoKey: String,
  loadComments: suspend () -> List<PlayerComment>,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  playbackRepository: PlaybackRepository? = null,
  onVideoSelected: (VideoSummary) -> Unit = {},
  commentsState: MutableState<List<PlayerComment>?> = remember(videoKey) { mutableStateOf(null) },
) {
  var loadedComments by commentsState
  val comments = loadedComments.orEmpty()
  var loading by remember(videoKey) { mutableStateOf(loadedComments == null) }
  var failed by remember(videoKey) { mutableStateOf(false) }
  var retry by remember(videoKey) { mutableIntStateOf(0) }
  var selected by remember(videoKey) { mutableStateOf<PlayerComment?>(null) }
  var returnId by remember(videoKey) { mutableLongStateOf(0L) }
  val listState = rememberLazyListState()
  val entryFocus = remember { FocusRequester() }
  val returnIndex = comments.indexOfFirst { it.rpid == returnId }.coerceAtLeast(0)

  LaunchedEffect(videoKey, retry) {
    if (loadedComments != null && retry == 0) return@LaunchedEffect
    loading = true
    failed = false
    try { loadedComments = loadComments()
    } catch (cancelled: CancellationException) { throw cancelled
    } catch (_: Exception) { failed = true
    } finally { loading = false }
  }
  BackHandler(onBack = onDismiss)
  LaunchedEffect(loading, selected) {
    if (!loading && selected == null && (comments.isNotEmpty() || failed)) {
      if (comments.isNotEmpty()) listState.scrollToItem(returnIndex)
      withFrameNanos { }
      entryFocus.requestFocus()
    }
  }

  Box(modifier.testTag("player_comments_panel")) {
    val comment = selected
    if (comment != null) {
      DetailTextScreen(comment.authorName, comment.message, { selected = null },
        comment, onVideoSelected, playbackRepository, inPanel = true)
    } else {
      // Rows carry their own Lg inset, so the panel edge is Sm and titles indent to match the row text.
      Column(Modifier.fillMaxSize().padding(horizontal = BiliSpacing.Sm, vertical = BiliSpacing.Xl),
        verticalArrangement = Arrangement.spacedBy(BiliSpacing.Lg)) {
        Text(stringResource(R.string.player_panel_comments), color = BiliColors.TextPrimary,
          fontSize = BiliTypography.PlayerPanelTitle, modifier = Modifier.padding(horizontal = BiliSpacing.Lg))
        when {
          // Skeleton rows take the shape of the comment rows they stand in for.
          loading -> Column(Modifier.testTag("player_comments_loading"),
            verticalArrangement = Arrangement.spacedBy(BiliSpacing.Md)) {
            repeat(BiliSkeleton.RowCount) {
              Row(Modifier.padding(BiliSpacing.Lg), horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md)) {
                SkeletonBlock(Modifier.size(BiliSizing.CommentAvatarSize).clip(CircleShape), BiliColors.PlayerControlIdle)
                Column(verticalArrangement = Arrangement.spacedBy(BiliSpacing.Sm)) {
                  SkeletonLine(BiliSkeleton.MetaWidthFraction)
                  SkeletonLine(BiliSkeleton.TitleLongWidthFraction)
                  SkeletonLine(BiliSkeleton.TitleShortWidthFraction)
                }
              }
            }
          }
          failed -> {
            Text(stringResource(R.string.player_panel_failed), color = BiliColors.TextSecondary,
              fontSize = BiliTypography.Body, modifier = Modifier.padding(horizontal = BiliSpacing.Lg))
            DetailAction(stringResource(R.string.action_retry), Modifier.focusRequester(entryFocus)) { retry++ }
          }
          comments.isEmpty() -> Text(stringResource(R.string.detail_comments_empty),
            color = BiliColors.TextSecondary, fontSize = BiliTypography.Body,
            modifier = Modifier.padding(horizontal = BiliSpacing.Lg))
          else -> LazyColumn(state = listState, modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = BiliSpacing.Xl),
            verticalArrangement = Arrangement.spacedBy(BiliSpacing.Xs)) {
            itemsIndexed(comments, key = { _, entry -> entry.rpid }) { index, entry ->
              CommentCard(entry, Modifier.then(if (index == returnIndex) Modifier.focusRequester(entryFocus) else Modifier),
                plate = false) {
                returnId = entry.rpid
                selected = entry
              }
            }
          }
        }
      }
    }
  }
}
