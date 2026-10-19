package com.kirin.bilitv.ui.detail

import com.kirin.bilitv.ui.focus.inkOnFocus
import com.kirin.bilitv.ui.common.LoadingCrossfade
import com.kirin.bilitv.ui.common.ScrimStop
import com.kirin.bilitv.ui.common.bitmapScrim
import com.kirin.bilitv.ui.common.SkeletonBlock
import com.kirin.bilitv.ui.common.SkeletonLine
import androidx.compose.foundation.layout.widthIn
import com.kirin.bilitv.core.player.toCardSummary
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.lazy.itemsIndexed
import com.kirin.bilitv.ui.focus.MarginBringIntoViewSpec
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import com.kirin.bilitv.ui.theme.navSelectedPlate
import com.kirin.bilitv.ui.common.bleedHorizontally
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.focusable
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.painterResource
import androidx.tv.material3.Icon
import com.kirin.bilitv.core.image.buildOwnerAvatarRequest
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import coil.size.Precision
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.kirin.bilitv.ui.common.Text
import coil.compose.AsyncImage
import com.kirin.bilitv.R
import com.kirin.bilitv.core.image.buildVideoThumbnailRequest
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.model.formatDurationSeconds
import com.kirin.bilitv.core.network.VideoRepository
import com.kirin.bilitv.core.player.*
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.home.VideoCard
import com.kirin.bilitv.ui.i18n.convertChineseText
import com.kirin.bilitv.ui.theme.*
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal class VideoDetailPageState {
  val metadata = mutableStateOf<PlaybackVideoMetadata?>(null)
  val comments = mutableStateOf<List<PlayerComment>?>(null)
  val related = mutableStateOf<List<VideoSummary>?>(null)
  private var upSpace: com.kirin.bilitv.ui.space.UpSpacePageState? = null

  fun upSpaceFor(mid: Long): com.kirin.bilitv.ui.space.UpSpacePageState {
    return upSpace?.takeIf { it.mid == mid }
      ?: com.kirin.bilitv.ui.space.UpSpacePageState(mid).also { upSpace = it }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun VideoDetailScreen(
  video: VideoSummary,
  request: PlaybackRequest,
  playbackRepository: PlaybackRepository,
  videoRepository: VideoRepository,
  isLoggedIn: Boolean,
  onPlay: (VideoSummary, Boolean) -> Unit,
  onRelatedSelected: (VideoSummary) -> Unit,
  onBack: () -> Unit,
  pageState: VideoDetailPageState = remember(video.bvid, video.seasonId) { VideoDetailPageState() },
) {
  val colors = LocalHomeColors.current
  val context = LocalContext.current
  val performancePolicy = LocalBiliPerformancePolicy.current
  val scope = rememberCoroutineScope()
  val ownerFocus = remember(video.bvid) { FocusRequester() }
  var viewingOwner by rememberSaveable { mutableStateOf(false) }
  var focusTarget by rememberSaveable { mutableStateOf("play") }
  var focusPending by remember { mutableStateOf(true) }
  val playFocus = remember(video.bvid) { FocusRequester() }
  val listState = rememberLazyListState()
  val relatedListState = rememberLazyListState()
  val relatedFocus = remember { FocusRequester() }
  val episodeFocus = remember { FocusRequester() }
  val collectionFocus = remember { FocusRequester() }
  val episodeListState = rememberLazyListState()
  val collectionListState = rememberLazyListState()
  val commentsListState = rememberLazyListState()
  val nowPlaying = stringResource(R.string.detail_now_playing)
  val pageLabel = stringResource(R.string.detail_page_label)
  var metadata by pageState.metadata
  var loadedComments by pageState.comments
  val comments = loadedComments.orEmpty()
  var commentsFailed by remember(video.bvid) { mutableStateOf(false) }
  var descriptionOpen by rememberSaveable { mutableStateOf(false) }
  var selectedComment by rememberSaveable { mutableLongStateOf(0L) }
  val descriptionFocus = remember { FocusRequester() }
  val commentFocus = remember { FocusRequester() }
  val commentsHeadingFocus = remember { FocusRequester() }
  var loadedRelated by pageState.related
  val related = loadedRelated.orEmpty()
  var failed by remember(video.bvid) { mutableStateOf(false) }
  var relatedFailed by remember(video.bvid) { mutableStateOf(false) }
  var refreshKey by remember(video.bvid) { mutableIntStateOf(0) }
  var adding by remember(video.bvid) { mutableStateOf(false) }
  var actionMessage by remember(video.bvid) { mutableIntStateOf(0) }
  val commentsLoaded = loadedComments != null || commentsFailed
  val relatedLoaded = loadedRelated != null || relatedFailed
  LaunchedEffect(request, refreshKey) {
    if (metadata != null && refreshKey == 0) return@LaunchedEffect
    failed = false
    try {
      metadata = playbackRepository.getVideoMetadata(request, includeOwnerStatistics = true)
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      failed = true
    }
  }
  LaunchedEffect(video.bvid, refreshKey) {
    if (loadedRelated != null && refreshKey == 0) return@LaunchedEffect
    relatedFailed = false
    try {
      loadedRelated = videoRepository.getRelatedVideos(video.bvid)
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (_: Exception) {
      relatedFailed = true
    }
  }
  LaunchedEffect(metadata?.aid, refreshKey) {
    val aid = metadata?.aid ?: return@LaunchedEffect
    if (loadedComments != null && refreshKey == 0) return@LaunchedEffect
    commentsFailed = false
    try { loadedComments = playbackRepository.getComments(aid)
    } catch (cancelled: CancellationException) { throw cancelled
    } catch (_: Exception) { commentsFailed = true }
  }
  if (descriptionOpen) {
    DetailTextScreen(stringResource(R.string.detail_description), metadata?.description.orEmpty(),
      { descriptionOpen = false; focusPending = true })
    return
  }
  val currentComment = comments.find { it.rpid == selectedComment }
  if (currentComment != null) {
    DetailTextScreen(currentComment.authorName, currentComment.message,
      { selectedComment = 0; focusPending = true },
      currentComment, onRelatedSelected, playbackRepository)
    return
  }
  if (viewingOwner) {
    com.kirin.bilitv.ui.space.UpSpaceScreen(
      user = com.kirin.bilitv.core.model.SearchUser(metadata?.ownerMid?.takeIf { it > 0 } ?: video.ownerMid,
        metadata?.ownerName ?: video.ownerName, metadata?.ownerFace ?: video.ownerFace, ""),
      repository = videoRepository, onVideoSelected = onRelatedSelected,
      pageState = pageState.upSpaceFor(metadata?.ownerMid?.takeIf { it > 0 } ?: video.ownerMid),
      onBack = { viewingOwner = false; focusPending = true },
    )
    return
  }
  BackHandler(onBack = onBack)
  LaunchedEffect(focusPending, metadata, related, comments, failed, relatedFailed, commentsFailed, commentsLoaded, relatedLoaded) {
    if (!focusPending) return@LaunchedEffect
    val episodesIndex = 1
    val collectionIndex = episodesIndex + if (metadata?.pages.orEmpty().size > 1) 1 else 0
    val relatedIndex = collectionIndex + if (metadata?.collection.orEmpty().isNotEmpty()) 1 else 0
    val commentsIndex = relatedIndex + (if (related.isNotEmpty()) 1 else 0)
    val target = when {
      focusTarget == "owner" -> { listState.scrollToItem(0); ownerFocus }
      focusTarget == "description" -> {
        if (metadata == null && !failed) return@LaunchedEffect
        listState.scrollToItem(0); descriptionFocus
      }
      focusTarget == "comments" -> { listState.scrollToItem(commentsIndex); commentsListState.scrollToItem(0); commentsHeadingFocus }
      focusTarget.startsWith("comment:") -> {
        val index = comments.indexOfFirst { "comment:${it.rpid}" == focusTarget }
        if (index < 0 && !commentsLoaded && !failed) return@LaunchedEffect
        if (index >= 0) { listState.scrollToItem(commentsIndex); commentsListState.scrollToItem(index); commentFocus } else playFocus
      }
      focusTarget.startsWith("episode:") -> {
        if (metadata == null && !failed) return@LaunchedEffect
        val index = metadata?.pages.orEmpty().indexOfFirst { "episode:${it.cid}" == focusTarget }
        if (index >= 0) { listState.scrollToItem(episodesIndex); episodeListState.scrollToItem(index); episodeFocus } else playFocus
      }
      focusTarget.startsWith("collection:") -> {
        if (metadata == null && !failed) return@LaunchedEffect
        val index = metadata?.collection.orEmpty().indexOfFirst { "collection:${it.bvid}" == focusTarget }
        if (index >= 0) { listState.scrollToItem(collectionIndex); collectionListState.scrollToItem(index); collectionFocus } else playFocus
      }
      focusTarget.startsWith("related:") -> {
        val index = related.indexOfFirst { "related:${it.bvid}" == focusTarget }
        if (index < 0 && !relatedLoaded) return@LaunchedEffect
        if (index >= 0) { listState.scrollToItem(relatedIndex); relatedListState.scrollToItem(index); relatedFocus } else playFocus
      }
      else -> playFocus
    }
    withFrameNanos { }
    if (target.requestFocus()) focusPending = false
  }
  val cover = metadata?.coverUrl?.takeIf(String::isNotBlank) ?: video.pic
  val coverRequest = remember(context, cover, performancePolicy.imageMemoryCacheEnabled) {
    buildVideoThumbnailRequest(
      context = context, url = cover,
      widthPx = BiliSizing.DetailCoverWidthPx, heightPx = BiliSizing.DetailCoverHeightPx,
      allowRgb565 = false,
      memoryCacheEnabled = performancePolicy.imageMemoryCacheEnabled,
    )
  }
  // The TV pivot scrolls an already-visible play action and hides the title; the default minimal scroll
  // parks focus on the screen edge and hides section titles. Keep focus inside a margin band instead.
  val density = LocalDensity.current
  CompositionLocalProvider(LocalBringIntoViewSpec provides remember(density) {
    with(density) { MarginBringIntoViewSpec(BiliSizing.DetailFocusTopMargin.toPx(), BiliSizing.DetailFocusBottomMargin.toPx()) }
  }) {
    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxSize().testTag("video_detail_list"),
      contentPadding = PaddingValues(
        horizontal = BiliSizing.TvSafeAreaHorizontalPadding,
        vertical = BiliSizing.TvSafeAreaVerticalPadding,
      ),
      verticalArrangement = Arrangement.spacedBy(BiliSpacing.Xxl),
    ) {
      item(key = "summary") {
        // Default bring-into-view is disabled on this list, so returning to the summary scrolls to the top explicitly.
        Box {
        DetailBackdrop(coverRequest, colors.backgroundTop, Modifier.align(Alignment.TopEnd)
          // Bleeds past the list's safe padding to the screen's top and right edges.
          .offset(x = BiliSizing.TvSafeAreaHorizontalPadding, y = -BiliSizing.TvSafeAreaVerticalPadding))
        Column(Modifier.testTag("detail_summary").padding(top = BiliSizing.DetailSummaryTopPadding)
          .onFocusChanged { if (it.hasFocus && listState.firstVisibleItemIndex + listState.firstVisibleItemScrollOffset > 0) {
            scope.launch {
              // Let the list's own bring-into-view scroll finish first; starting now would be cancelled by it.
              withFrameNanos { }
              snapshotFlow { listState.isScrollInProgress }.first { !it }
              listState.animateScrollToItem(0)
            }
          } }) {
          Column(Modifier.width(BiliSizing.DetailInfoWidth)) {
            Text(
              convertChineseText(metadata?.title ?: video.title),
              color = colors.textPrimary, fontSize = BiliTypography.DetailTitle,
              lineHeight = BiliTypography.DetailTitleLineHeight,
              fontWeight = FontWeight.Bold, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(BiliSpacing.Md))
            Text(
              listOfNotNull(
                stringResource(R.string.detail_statistics, metadata?.viewCount ?: video.view,
                  metadata?.danmakuCount ?: video.danmaku),
                (metadata?.pubdate ?: video.pubdate).takeIf { it > 0 }?.let {
                  java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(it * 1000L))
                },
                (metadata?.durationSeconds?.takeIf { it > 0 } ?: video.duration).takeIf { it > 0 }?.formatDurationSeconds(),
                metadata?.bvid?.takeIf(String::isNotBlank) ?: video.bvid.takeIf(String::isNotBlank),
              ).joinToString(" · "),
              color = colors.textSecondary, fontSize = BiliTypography.BodySmall,
              minLines = 1, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(BiliSpacing.Md))
            // Offset by the inner padding so the text aligns with the title; the focus plate overhangs instead.
            BiliFocusableSurface(Modifier.offset(x = -BiliSpacing.Sm).fillMaxWidth().focusRequester(descriptionFocus)
              .focusProperties { canFocus = metadata != null },
              scaleOnFocus = false, shadowOnFocus = false,
              restingBackgroundColor = BiliColors.Transparent,
              restingBorderColor = BiliColors.Transparent,
              focusedBackgroundColor = colors.glassSurfaceStrong,
              focusedBorderWidth = BiliFocus.NoBorderWidth,
              onClick = { if (metadata != null) { focusTarget = "description"; descriptionOpen = true } }) {
              // Paragraph and fallback-font metrics differ from minLines' loading measurement.
              Box(Modifier.height(with(LocalDensity.current) {
                (BiliTypography.DetailTextLineHeight * 3).toDp()
              } + BiliSpacing.Lg)) {
                LoadingCrossfade(metadata == null && !failed, Modifier.fillMaxSize(), skeleton = {
                  // Ragged lines read as a paragraph; equal bars read as a block.
                  Column(Modifier.fillMaxSize().padding(BiliSpacing.Sm), verticalArrangement = Arrangement.SpaceEvenly) {
                    SkeletonLine(BiliSkeleton.TitleLongWidthFraction)
                    SkeletonLine(BiliSkeleton.TitleShortWidthFraction)
                  }
                }) {
                  Text(convertChineseText(metadata?.description.orEmpty().ifBlank { stringResource(R.string.detail_description_empty) }),
                    color = LocalHomeColors.current.textSecondary, fontSize = BiliTypography.BodySmall,
                    lineHeight = BiliTypography.DetailTextLineHeight,
                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                    minLines = 3, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxSize().padding(BiliSpacing.Sm))
                }
              }
            }
            Spacer(Modifier.height(BiliSpacing.Md))
            Row(horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Lg), verticalAlignment = Alignment.CenterVertically) {
              BiliFocusableSurface(
                modifier = Modifier.offset(x = -BiliSpacing.Xs).height(BiliSizing.DetailOwnerHeight)
                  .focusRequester(ownerFocus).focusProperties { down = playFocus },
                shape = RoundedCornerShape(BiliRadius.Pill),
                scaleOnFocus = true, focusedScale = BiliFocus.ButtonScale, shadowOnFocus = false,
                restingBackgroundColor = BiliColors.Transparent,
                restingBorderColor = BiliColors.Transparent,
                focusedBorderWidth = BiliFocus.NoBorderWidth,
                tintContentOnFocus = false,
                onClick = { if ((metadata?.ownerMid ?: video.ownerMid) > 0) { focusTarget = "owner"; viewingOwner = true } },
              ) {
                val ownerColors = LocalHomeColors.current
                Row(Modifier.fillMaxHeight().padding(start = BiliSpacing.Xs, end = BiliSpacing.Lg),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md)) {
                  val face = metadata?.ownerFace?.takeIf(String::isNotBlank) ?: video.ownerFace
                  AsyncImage(
                    model = remember(context, face, performancePolicy.imageMemoryCacheEnabled) {
                      buildOwnerAvatarRequest(context, face, sizePx = performancePolicy.ownerAvatarSizePx,
                        memoryCacheEnabled = performancePolicy.imageMemoryCacheEnabled)
                    }, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(BiliSizing.AccountAvatarSize).clip(CircleShape).background(ownerColors.placeholder),
                  )
                  Column(Modifier.inkOnFocus()) {
                    Text(convertChineseText(metadata?.ownerName ?: video.ownerName),
                      color = LocalHomeColors.current.textPrimary, fontSize = BiliTypography.Body, fontWeight = FontWeight.Medium,
                      maxLines = 1, overflow = TextOverflow.Ellipsis)
                    LoadingCrossfade(metadata == null && !failed, skeleton = {
                      SkeletonBlock(Modifier.align(Alignment.CenterStart)
                        .size(BiliSizing.DetailFollowerSkeletonWidth, BiliSpacing.Md))
                    }) {
                      Text(metadata?.followerCount?.let { stringResource(R.string.detail_followers, it) }.orEmpty(),
                        color = LocalHomeColors.current.textSecondary, fontSize = BiliTypography.Caption, minLines = 1, maxLines = 1,
                        style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                        modifier = Modifier.widthIn(min = BiliSizing.DetailFollowerSkeletonWidth))
                    }
                  }
                }
              }
              OwnerFollowAction(metadata?.ownerMid ?: video.ownerMid, videoRepository, isLoggedIn)
            }
          }
          Spacer(Modifier.height(BiliSpacing.Xl))
          VideoDetailActions(metadata, isLoggedIn, videoRepository, feedbackMessage = actionMessage, includeFollow = false) {
            DetailAction(
              label = stringResource(if (request.startPositionMs > 0) R.string.detail_resume else R.string.detail_play),
              iconRes = R.drawable.ic_player_play,
              primary = true,
              modifier = Modifier.focusRequester(playFocus).focusProperties {
                up = ownerFocus
                left = FocusRequester.Cancel
              },
             ) {
              focusTarget = "play"
              val info = metadata
              if (video.seasonId == 0L) onPlay(video, request.forceStartPosition)
              else if (info != null) {
                onPlay(video.copy(bvid = info.bvid, cid = info.cid,
                  episodeId = info.pages.firstOrNull { it.cid == info.cid }?.episodeId ?: 0), request.forceStartPosition)
              }
            }
            DetailAction(label = stringResource(R.string.player_panel_comments),
              iconRes = R.drawable.ic_action_comment) {
              focusTarget = "comments"
              focusPending = true
            }
            DetailAction(label = stringResource(R.string.player_control_watch_later),
              iconRes = R.drawable.ic_nav_watch_later) {
              if (!adding) {
                adding = true
                scope.launch {
                  try {
                    actionMessage = if (videoRepository.addToWatchLater(video.bvid)) {
                      R.string.watch_later_added
                    } else R.string.watch_later_add_failed
                  } catch (cancelled: CancellationException) {
                    throw cancelled
                  } catch (_: Exception) {
                    actionMessage = R.string.watch_later_add_failed
                  } finally {
                    adding = false
                  }
                }
              }
            }
          }
          if (failed || relatedFailed) {
            Text(stringResource(R.string.detail_load_failed), color = colors.textSecondary, fontSize = BiliTypography.BodySmall)
            DetailAction(stringResource(R.string.action_retry)) { refreshKey++ }
          }
        }
        }
      }
      val pages = metadata?.pages.orEmpty()
      val currentCid = metadata?.cid ?: request.cid
      if (pages.size > 1) {
        item(key = "episodes") {
          DetailShelf(stringResource(R.string.detail_episodes), episodeListState, Modifier.focusProperties { up = playFocus }) {
            items(pages, key = { it.cid }) { episode ->
              val playing = episode.cid == currentCid
              VideoCard(
                episode.toCardSummary(video.bvid, video.title, video.pic, pageLabel, if (playing) nowPlaying else ""),
                Modifier.width(BiliSizing.RowCardWidth)
                  .then(if (focusTarget == "episode:${episode.cid}") Modifier.focusRequester(episodeFocus) else Modifier),
                accentBadge = playing,
                onClick = {
                  focusTarget = "episode:${episode.cid}"
                  onPlay(video.copy(
                    bvid = episode.bvid.ifBlank { video.bvid }, episodeId = episode.episodeId,
                    cid = episode.cid, progress = 0, historyPage = episode.page,
                    historyPart = episode.title, historyVideos = pages.size), true)
                },
              )
            }
          }
        }
      }
      if (metadata?.collection.orEmpty().isNotEmpty()) {
        item(key = "collection") {
          DetailShelf(stringResource(R.string.detail_collection), collectionListState) {
            items(metadata?.collection.orEmpty(), key = { it.bvid }) { entry ->
              VideoCard(entry, Modifier.width(BiliSizing.RowCardWidth)
                .then(if (focusTarget == "collection:${entry.bvid}") Modifier.focusRequester(collectionFocus) else Modifier),
                onClick = { focusTarget = "collection:${entry.bvid}"; onRelatedSelected(entry) })
            }
          }
        }
      }
      if (related.isNotEmpty()) {
        item(key = "related") {
          DetailShelf(stringResource(R.string.detail_related), relatedListState) {
            items(related, key = { it.bvid }) { item ->
              VideoCard(item, Modifier.width(BiliSizing.RowCardWidth)
                .then(if (focusTarget == "related:${item.bvid}") Modifier.focusRequester(relatedFocus) else Modifier),
                onClick = {
                  focusTarget = "related:${item.bvid}"
                  onRelatedSelected(item)
                })
            }
          }
        }
      }
      item(key = "comments") {
        // A shelf like the others: the page stays short and up returns to the actions in a few presses.
        DetailShelf(stringResource(R.string.player_panel_comments), commentsListState) {
          if (comments.isEmpty()) {
            item(key = "comments-status") {
              Column(Modifier.width(BiliSizing.CommentCardWidth).focusRequester(commentsHeadingFocus).focusGroup(),
                verticalArrangement = Arrangement.spacedBy(BiliSpacing.Md)) {
                Text(stringResource(when {
                  commentsFailed || failed -> R.string.detail_comments_failed
                  !commentsLoaded -> R.string.detail_comments_loading
                  else -> R.string.detail_comments_empty
                }), color = colors.textSecondary, fontSize = BiliTypography.Body)
                if (commentsFailed || failed) DetailAction(stringResource(R.string.action_retry)) { refreshKey++ }
              }
            }
          }
          itemsIndexed(comments, key = { _, comment -> "comment-${comment.rpid}" }) { index, comment ->
            CommentCard(comment, Modifier.width(BiliSizing.CommentCardWidth).height(BiliSizing.CommentCardHeight)
              .then(if (index == 0) Modifier.testTag("detail_comments_heading").focusRequester(commentsHeadingFocus) else Modifier)
              .then(if (focusTarget == "comment:${comment.rpid}") Modifier.focusRequester(commentFocus) else Modifier)) {
              focusTarget = "comment:${comment.rpid}"
              selectedComment = comment.rpid
            }
          }
        }
      }

    }
  }
}

@Composable
internal fun DetailAction(
  label: String,
  modifier: Modifier = Modifier,
  iconRes: Int? = null,
  count: Int? = null,
  loading: Boolean = false,
  primary: Boolean = false,
  selected: Boolean = false,
  onClick: () -> Unit,
) {
  val loadingLabel = stringResource(R.string.login_loading_short)
  val width = when {
    primary -> BiliSizing.DetailPrimaryActionWidth
    iconRes != null -> BiliSizing.DetailIconActionWidth
    else -> BiliSizing.DetailActionMinWidth
  }
  var focused by remember { mutableStateOf(false) }
  Column(modifier = modifier.width(width), horizontalAlignment = Alignment.CenterHorizontally) {
    BiliFocusableSurface(
      modifier = Modifier.fillMaxWidth().height(BiliSizing.DetailActionHeight).semantics {
        if (loading) { contentDescription = label; stateDescription = loadingLabel }
      },
      shape = RoundedCornerShape(BiliRadius.Pill),
      focusedScale = BiliFocus.ButtonScale,
      shadowOnFocus = false,
      restingBorderColor = BiliColors.Transparent,
      restingBorderWidth = BiliFocus.NoBorderWidth,
      focusedBorderWidth = BiliFocus.NoBorderWidth,
      restingBackgroundColor = when {
        selected -> LocalHomeColors.current.navSelectedPlate()
        primary -> LocalHomeColors.current.glassSurfaceStrong
        else -> LocalHomeColors.current.cardSurface
      },
      onClick = { if (!loading) onClick() },
      onFocusChanged = { focused = it },
    ) {
      // Read colors here so the focus fill's inverted palette applies to the icon and label.
      val colors = LocalHomeColors.current
      LoadingCrossfade(loading, Modifier.fillMaxSize().padding(horizontal = BiliSpacing.Lg), skeleton = {
        // The plate stays; only the label is pending, so the button never changes shape.
        SkeletonLine(BiliSkeleton.MetaWidthFraction, Modifier.align(Alignment.Center).testTag("detail_action_loading"))
      }) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Sm, Alignment.CenterHorizontally),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (iconRes != null) {
            Icon(painterResource(iconRes), contentDescription = label, tint = LocalHomeColors.current.textPrimary,
              modifier = Modifier.size(BiliSizing.PlayerControlIconSize))
          }
          if (iconRes == null || primary) {
            // The current item is marked in brand pink while resting; focus keeps the regular ink.
            Text(label, color = if (selected && !focused) colors.brand else colors.textPrimary,
              fontSize = BiliTypography.Body, fontWeight = FontWeight.SemiBold,
              maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }
    if (iconRes != null && !primary) {
      val colors = LocalHomeColors.current
      // Fixed line boxes: an empty count and a loaded one must not change the summary height.
      Text(label, color = colors.textSecondary, fontSize = BiliTypography.BodySmall, maxLines = 1,
        modifier = Modifier.padding(top = BiliSpacing.Sm).height(BiliSizing.DetailActionLabelHeight))
      Text(count?.let { formatCount(it) }.orEmpty(), color = colors.textTertiary, fontSize = BiliTypography.Caption,
        maxLines = 1, modifier = Modifier.height(BiliSizing.DetailActionCountHeight))
    }
  }
}

@Composable
private fun formatCount(value: Int): String = when {
  value >= 100_000_000 -> stringResource(R.string.video_count_yi, value / 100_000_000.0)
  value >= 10_000 -> stringResource(R.string.video_count_wan, value / 10_000.0)
  else -> value.toString()
}



/** One titled horizontal shelf: every row on the detail page (and its cards) shares these metrics. */
@Composable
private fun DetailShelf(
  title: String,
  state: androidx.compose.foundation.lazy.LazyListState,
  rowModifier: Modifier = Modifier,
  content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(BiliSpacing.Sm)) {
    Text(title, color = LocalHomeColors.current.textPrimary, fontSize = BiliTypography.SectionTitle, fontWeight = FontWeight.SemiBold)
    LazyRow(
      state = state,
      modifier = Modifier.bleedHorizontally(BiliSizing.TvSafeAreaHorizontalPadding).focusRestorer().then(rowModifier),
      horizontalArrangement = Arrangement.spacedBy(BiliSizing.VideoGridSpacing),
      contentPadding = PaddingValues(horizontal = BiliSizing.TvSafeAreaHorizontalPadding, vertical = BiliSpacing.Md),
      content = content,
    )
  }
}

/** The cover as a backdrop: it fades in on load and melts into the canvas on its left and bottom edges. */
@Composable
private fun DetailBackdrop(request: coil.request.ImageRequest, canvas: androidx.compose.ui.graphics.Color, modifier: Modifier) {
  Box(modifier.width(BiliSizing.DetailBackdropWidth).aspectRatio(BiliSizing.VideoThumbnailAspectRatio)) {
    com.kirin.bilitv.ui.common.CoverImage(request, BiliColors.Transparent, Modifier.matchParentSize())
    Box(Modifier.matchParentSize().bitmapScrim(canvas,
      horizontal = remember { listOf(ScrimStop(0f, 1f), ScrimStop(BiliFocus.DetailBackdropTextStop, BiliFocus.DetailBackdropTextAlpha), ScrimStop(BiliFocus.DetailBackdropClearStop, 0f)) },
      vertical = remember { listOf(ScrimStop(BiliFocus.DetailBackdropBottomFadeStart, 0f), ScrimStop(1f, 1f)) }))
  }
}
