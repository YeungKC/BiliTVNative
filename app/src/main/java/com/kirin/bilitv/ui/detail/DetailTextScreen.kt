package com.kirin.bilitv.ui.detail

import androidx.activity.compose.BackHandler
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import com.kirin.bilitv.core.player.PlaybackRepository
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.kirin.bilitv.ui.common.Text
import coil.compose.AsyncImage
import com.kirin.bilitv.R
import com.kirin.bilitv.core.image.buildVideoThumbnailRequest
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.player.PlayerComment
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.kirin.bilitv.core.image.buildOwnerAvatarRequest
import com.kirin.bilitv.core.model.formatRelativeTime
import com.kirin.bilitv.ui.focus.inkOnFocus
import com.kirin.bilitv.ui.home.videoCardStrings

@Composable
internal fun DetailTextScreen(
  title: String,
  text: String,
  onBack: () -> Unit,
  comment: PlayerComment? = null,
  onVideoSelected: (VideoSummary) -> Unit = {},
  playbackRepository: PlaybackRepository? = null,
  inPanel: Boolean = false,
) {
  val colors = LocalHomeColors.current
  val scope = rememberCoroutineScope()
  var resolving by remember { mutableStateOf(false) }
  var failedReference by remember { mutableStateOf<String?>(null) }
  var returnReference by rememberSaveable { mutableStateOf("") }
  val referenceFocus = remember { FocusRequester() }
  val context = LocalContext.current
  val policy = LocalBiliPerformancePolicy.current
  var replyIndex by rememberSaveable(comment?.rpid) { mutableIntStateOf(-1) }
  var returnIndex by rememberSaveable(comment?.rpid) { mutableIntStateOf(-1) }
  val firstFocus = remember { FocusRequester() }
  val replyFocus = remember { FocusRequester() }
  val reply = comment?.replies?.getOrNull(replyIndex)
  if (reply != null) {
    DetailTextScreen(reply.authorName, reply.message, { replyIndex = -1 }, reply, onVideoSelected, playbackRepository, inPanel)
    return
  }
  BackHandler(onBack = onBack)
  val listState = androidx.compose.foundation.lazy.rememberLazyListState()
  val paragraphs = remember(text) { text.chunked(240).ifEmpty { listOf("") } }
  val replyStart = 1 + paragraphs.size + comment?.pictures.orEmpty().size + comment?.references.orEmpty().size
  LaunchedEffect(comment?.rpid, text) {
    val referenceIndex = comment?.references.orEmpty().keys.indexOf(returnReference)
    if (referenceIndex >= 0) listState.scrollToItem(1 + paragraphs.size + comment?.pictures.orEmpty().size + referenceIndex)
    else if (returnIndex >= 0) listState.scrollToItem(replyStart + returnIndex)
    withFrameNanos { }
    if (referenceIndex >= 0) referenceFocus.requestFocus()
    else if (returnIndex >= 0) replyFocus.requestFocus() else firstFocus.requestFocus()
  }
  LazyColumn(state = listState, modifier = Modifier.fillMaxSize(),
    contentPadding = if (inPanel) PaddingValues(horizontal = BiliSpacing.Sm, vertical = BiliSpacing.Xl) else
      PaddingValues(horizontal = BiliSizing.TvSafeAreaHorizontalPadding, vertical = BiliSizing.TvSafeAreaVerticalPadding),
    verticalArrangement = Arrangement.spacedBy(BiliSpacing.Md)) {
    item {
      if (comment != null) {
        // A comment is headed by who wrote it, aligned with the text below it.
        CommentAuthor(comment, Modifier.padding(horizontal = BiliSpacing.Lg))
      } else {
        Text(title, color = colors.textPrimary,
          fontSize = if (inPanel) BiliTypography.PlayerPanelTitle else BiliTypography.ScreenTitle,
          lineHeight = if (inPanel) BiliTypography.PlayerPanelTitleLineHeight else BiliTypography.ScreenTitleLineHeight,
          maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
      }
    }
    itemsIndexed(paragraphs) { index, paragraph ->
      // Focusable only so D-pad can scroll long text: a quiet plate, not the card fill.
      BiliFocusableSurface(Modifier.fillMaxWidth().then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier),
        scaleOnFocus = false, shadowOnFocus = false,
        restingBackgroundColor = BiliColors.Transparent, restingBorderColor = BiliColors.Transparent,
        focusedBackgroundColor = colors.glassSurfaceStrong, focusedBorderWidth = BiliFocus.NoBorderWidth,
        tintContentOnFocus = false) {
        Text(paragraph, color = colors.textPrimary, fontSize = BiliTypography.Body,
          lineHeight = BiliTypography.DetailTextLineHeight, modifier = Modifier.padding(BiliSpacing.Lg))
      }
    }
    itemsIndexed(comment?.pictures.orEmpty()) { _, url ->
      // A picture that cannot load leaves no hole in the thread.
      var pictureFailed by remember(url) { mutableStateOf(false) }
      if (!pictureFailed) AsyncImage(model = remember(url, policy.imageMemoryCacheEnabled) {
        buildVideoThumbnailRequest(context, url, BiliSizing.DetailCoverWidthPx, BiliSizing.DetailCoverHeightPx,
          allowRgb565 = false, memoryCacheEnabled = policy.imageMemoryCacheEnabled)
      }, contentDescription = stringResource(R.string.detail_comment_image), contentScale = ContentScale.Fit,
        onError = { pictureFailed = true },
        modifier = Modifier.padding(horizontal = BiliSpacing.Lg).fillMaxWidth().height(BiliSizing.DetailHeaderMinHeight))
    }
    comment?.references.orEmpty().forEach { (url, label) ->
      item(key = url) {
        DetailAction(label, Modifier.then(if (url == returnReference) Modifier.focusRequester(referenceFocus) else Modifier)) {
          if (!resolving) {
            resolving = true
            scope.launch {
              try {
                val bvid = playbackRepository?.resolveCommentVideo(url) ?: error("Video reference unavailable")
                failedReference = null
                returnReference = url
                onVideoSelected(VideoSummary(bvid, label, "", "", "", 0, 0, 0, 0, 0, ""))
              } catch (cancelled: CancellationException) { throw cancelled
              } catch (_: Exception) { failedReference = url
              } finally { resolving = false }
            }
          }
        }
        if (failedReference == url) Text(stringResource(R.string.feed_load_failed), color = colors.textSecondary)
      }
    }
    if (comment != null && comment.replies.isNotEmpty()) item(key = "replies-heading") {
      Text(stringResource(R.string.detail_comment_replies, comment.replyCount.coerceAtLeast(comment.replies.size)),
        color = colors.textSecondary, fontSize = BiliTypography.BodySmall, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = BiliSpacing.Lg, top = BiliSpacing.Lg))
    }
    itemsIndexed(comment?.replies.orEmpty(), key = { _, entry -> entry.rpid }) { index, entry ->
      CommentCard(entry, Modifier.then(if (index == returnIndex) Modifier.focusRequester(replyFocus) else Modifier),
        plate = false) {
        returnReference = ""
        returnIndex = index
        replyIndex = index
      }
    }
  }
}

/**
 * One comment: avatar, author and time, text, then counts. [plate] is for cards laid out in a row;
 * in a vertical list the rows rest bare and only focus draws a plate (YouTube TV).
 */
@Composable
internal fun CommentCard(
  comment: PlayerComment,
  modifier: Modifier = Modifier,
  plate: Boolean = true,
  onClick: () -> Unit,
) {
  val colors = LocalHomeColors.current
  BiliFocusableSurface(modifier.fillMaxWidth(), scaleOnFocus = false, shadowOnFocus = false,
    restingBackgroundColor = if (plate) colors.cardSurface else BiliColors.Transparent,
    restingBorderColor = BiliColors.Transparent, focusedBorderWidth = BiliFocus.NoBorderWidth,
    tintContentOnFocus = false, onClick = onClick) {
    Row(Modifier.padding(BiliSpacing.Lg), horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md)) {
      CommentAvatar(comment.authorAvatar)
      Column(Modifier.weight(1f).inkOnFocus(), verticalArrangement = Arrangement.spacedBy(BiliSpacing.Xs)) {
        Text(listOf(comment.authorName, commentTimeText(comment.ctime)).filter(String::isNotBlank).joinToString(" · "),
          color = colors.textSecondary, fontSize = BiliTypography.BodySmall, maxLines = 1,
          overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Text(comment.message, color = colors.textPrimary, fontSize = BiliTypography.Body, maxLines = 3,
          overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Text(stringResource(R.string.detail_comment_stats, comment.likeCount, comment.replyCount),
          color = colors.textTertiary, fontSize = BiliTypography.Caption)
      }
    }
  }
}

@Composable
private fun CommentAuthor(comment: PlayerComment, modifier: Modifier = Modifier) {
  val colors = LocalHomeColors.current
  Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md)) {
    CommentAvatar(comment.authorAvatar, BiliSizing.AccountAvatarSize)
    Column {
      Text(comment.authorName, color = colors.textPrimary, fontSize = BiliTypography.Body, fontWeight = FontWeight.SemiBold,
        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
      Text(listOf(commentTimeText(comment.ctime),
        stringResource(R.string.detail_comment_stats, comment.likeCount, comment.replyCount)).filter(String::isNotBlank).joinToString(" · "),
        color = colors.textSecondary, fontSize = BiliTypography.Caption, maxLines = 1)
    }
  }
}

@Composable
private fun CommentAvatar(url: String, size: androidx.compose.ui.unit.Dp = BiliSizing.CommentAvatarSize) {
  val context = LocalContext.current
  val policy = LocalBiliPerformancePolicy.current
  AsyncImage(
    model = remember(context, url, policy.imageMemoryCacheEnabled) {
      buildOwnerAvatarRequest(context, url, sizePx = policy.ownerAvatarSizePx, memoryCacheEnabled = policy.imageMemoryCacheEnabled)
    },
    contentDescription = null, contentScale = ContentScale.Crop,
    modifier = Modifier.size(size).clip(CircleShape).background(LocalHomeColors.current.placeholder),
  )
}

@Composable
private fun commentTimeText(ctime: Long): String =
  ctime.formatRelativeTime(videoCardStrings().relative, System.currentTimeMillis())
