package com.kirin.bilitv.ui.player

import com.kirin.bilitv.core.player.toCardSummary
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.drawBehind
import com.kirin.bilitv.ui.theme.BiliMotion
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import com.kirin.bilitv.ui.common.ScrimStop
import com.kirin.bilitv.ui.common.bitmapScrim
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import com.kirin.bilitv.ui.common.Text
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import coil.compose.AsyncImage
import com.kirin.bilitv.R
import com.kirin.bilitv.core.image.buildOwnerAvatarRequest
import com.kirin.bilitv.core.image.buildVideoThumbnailRequest
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.player.AirJumpSegment
import com.kirin.bilitv.core.player.DanmakuSettings
import com.kirin.bilitv.core.player.PlaybackInfo
import com.kirin.bilitv.core.player.PlaybackEpisode
import com.kirin.bilitv.core.player.PlaybackQuality
import com.kirin.bilitv.core.player.PlaybackRequest
import com.kirin.bilitv.core.player.PlaybackVideoMetadata
import com.kirin.bilitv.core.player.VideoshotData
import com.kirin.bilitv.core.player.VideoshotFrame
import com.kirin.bilitv.ui.common.ClockOverlay
import com.kirin.bilitv.ui.i18n.convertChineseText
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.LocalHomeColors
import com.kirin.bilitv.ui.theme.PlayerContentColors
import com.kirin.bilitv.ui.theme.BiliTypography
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

internal enum class PlayerControl {
  PlayPause,
  Episodes,
  Up,
  Related,
  Interaction,
  Comments,
  Settings;

  companion object {
    /** One control row under the timeline: playback on the left, content on the right. */
    val playback = listOf(PlayPause, Episodes, Settings)
    val content = listOf(Up, Related, Interaction, Comments)
    val bar = playback + content
  }
}

internal enum class PlayerPanel {
  None,
  Main,
  Quality,
  Danmaku,
  Speed,
  Rotation,
  Episodes,
  UpSpace,
  RelatedVideos,
  Interaction,
  Comments,
}

private enum class PlayerTouchAction {
  Episodes,
  Up,
  Related,
  Interaction,
  Comments,
  Settings,
}

@Composable
internal fun BoxScope.PlayerTvChrome(
  request: PlaybackRequest,
  info: PlaybackInfo,
  onlineCountText: String,
  currentCodecText: String,
  controlsVisible: () -> Boolean,
  isPlaying: Boolean = false,
  focusedControlState: State<PlayerControl>,
  progressFocusedState: State<Boolean>,
  danmakuSettings: DanmakuSettings,
  positionState: State<Long>,
  durationState: State<Long>,
  bufferedPercentageState: State<Long>,
  airJumpSegments: List<AirJumpSegment>,
  previewPositionState: State<Long?>,
  showClock: Boolean,
  clockText: String,
) {
  val controlsVisible = controlsVisible()
  // Stays composed while hidden: showing only animates layer alpha, so the first D-pad press never pays for composition.
  val chromeAlpha = animateFloatAsState(
    targetValue = if (controlsVisible) 1f else 0f,
    animationSpec = tween(BiliMotion.OverlayMs, easing = BiliMotion.FocusEasing),
    label = "playerChrome",
  )
  val chromeLayer = Modifier
    .graphicsLayer {
      alpha = chromeAlpha.value
      // Per-draw alpha: no offscreen layer for the faded region on every animation frame.
      compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
    }
    // Hidden chrome stays composed for speed but must not be read out by accessibility services.
    .then(if (controlsVisible) Modifier else Modifier.clearAndSetSemantics {})
  if (showClock) {
    ClockOverlay(clockText = clockText, modifier = Modifier.align(Alignment.TopEnd)
      .padding(top = BiliSizing.ClockOverlayTopPadding, end = BiliSizing.ClockOverlayEndPadding)
      .then(chromeLayer))
  }
  run {
    PlayerTitleOverlay(request, info, Modifier.align(Alignment.TopStart).then(chromeLayer))
    PlayerBottomOverlay(
      visible = controlsVisible,
      focusedControlState = focusedControlState,
      progressFocusedState = progressFocusedState,
      request = request,
      info = info,
      isPlaying = isPlaying,
      positionState = positionState,
      durationState = durationState,
      bufferedPercentageState = bufferedPercentageState,
      airJumpSegments = airJumpSegments,
      previewPositionState = previewPositionState,
      danmakuSettings = danmakuSettings,
      onlineCountText = onlineCountText,
      currentCodecText = currentCodecText,
      modifier = Modifier.align(Alignment.BottomCenter).then(chromeLayer),
    )
  }
}

@Composable
internal fun BoxScope.PlayerSharedOverlay(
  request: PlaybackRequest,
  info: PlaybackInfo,
  metadata: PlaybackVideoMetadata?,
  sidePanelVideos: List<VideoSummary>,
  sidePanelLoading: Boolean,
  sidePanelFailed: Boolean,
  videoRepository: com.kirin.bilitv.core.network.VideoRepository,
  isLoggedIn: Boolean,
  loadComments: suspend () -> List<com.kirin.bilitv.core.player.PlayerComment>,
  playbackRepository: com.kirin.bilitv.core.player.PlaybackRepository,
  onPanelVideoSelected: (VideoSummary) -> Unit,
  onContentDismiss: () -> Unit,
  showPauseIndicator: Boolean,
  seekPreviewSpritesEnabled: Boolean,
  videoshotData: VideoshotData?,
  videoshotSprites: Map<String, ImageBitmap>,
  currentCodecText: String,
  activePanel: PlayerPanel,
  focusedPanelIndex: Int,
  playbackSpeed: Float,
  danmakuSettings: DanmakuSettings,
  videoRotationDegrees: Int = 0,
  durationState: State<Long>,
  previewPositionState: State<Long?>,
  previewDeltaMs: Long? = null,
  onDismissPanel: (() -> Unit)? = null,
  onSettingsRowClick: ((Int) -> Unit)? = null,
  onSettingsRowAdjust: ((Int, Int) -> Unit)? = null,
  onEpisodeClick: ((Int) -> Unit)? = null,
  onVideoClick: ((Int) -> Unit)? = null,
  commentsState: androidx.compose.runtime.MutableState<List<com.kirin.bilitv.core.player.PlayerComment>?> = remember(request.bvid) { androidx.compose.runtime.mutableStateOf(null) },
  upSpacePageState: com.kirin.bilitv.ui.space.UpSpacePageState = remember(metadata?.ownerMid?.takeIf { it > 0 } ?: request.ownerMid) {
    com.kirin.bilitv.ui.space.UpSpacePageState(metadata?.ownerMid?.takeIf { it > 0 } ?: request.ownerMid)
  },
) {
  val previewPositionMs = previewPositionState.value
  if (previewPositionMs != null) {
    SeekPreviewOverlay(
      previewPositionMs = previewPositionMs,
      durationMs = durationState.value,
      deltaMs = previewDeltaMs,
      videoshotData = if (seekPreviewSpritesEnabled) videoshotData else null,
      videoshotSprites = videoshotSprites,
      modifier = Modifier.align(Alignment.Center),
    )
  } else if (showPauseIndicator) {
    PauseIndicatorOverlay(modifier = Modifier.align(Alignment.Center))
  }

  if (activePanel != PlayerPanel.None) {
    val dismissPanel = onDismissPanel
    val panelDismissModifier = if (dismissPanel != null) {
      Modifier.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = dismissPanel,
      )
    } else {
      Modifier
    }
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(BiliColors.OverlayStrong.copy(alpha = BiliFocus.PlaybackHeroScrimAlpha))
        .then(panelDismissModifier),
    )
    val panelModifier = Modifier
      .align(Alignment.BottomEnd)
      .padding(
        top = BiliSizing.TvSafeAreaVerticalPadding,
        end = BiliSizing.TvSafeAreaHorizontalPadding,
        bottom = BiliSizing.TvSafeAreaVerticalPadding,
      )
    val contentPanelModifier = Modifier.align(Alignment.BottomCenter)
      .padding(horizontal = BiliSizing.TvSafeAreaHorizontalPadding, vertical = BiliSizing.TvSafeAreaVerticalPadding)
      .fillMaxWidth()
      .height(BiliSizing.PlayerDiscoveryHeight)
      .playerPanelSurface()
      .padding(BiliSpacing.Lg)
    when (activePanel) {
      PlayerPanel.Main,
      PlayerPanel.Quality,
      PlayerPanel.Danmaku,
      PlayerPanel.Speed,
      PlayerPanel.Rotation -> PlayerSettingsPanel(
        activePanel = activePanel,
        focusedIndex = focusedPanelIndex,
        info = info,
        currentCodecText = currentCodecText,
        playbackSpeed = playbackSpeed,
        videoRotationDegrees = videoRotationDegrees,
        danmakuSettings = danmakuSettings,
        onRowClick = onSettingsRowClick,
        onRowAdjust = onSettingsRowAdjust,
        modifier = panelModifier,
      )
      // Same thumbnail shelf as related videos, so picking an episode shows its first frame.
      PlayerPanel.Episodes -> {
        val nowPlaying = stringResource(R.string.detail_now_playing)
        val pageLabel = stringResource(R.string.detail_page_label)
        val pages = metadata?.pages.orEmpty()
        val episodeCards = remember(pages, request.cid, nowPlaying, pageLabel) {
          pages.map { episode ->
            episode.toCardSummary(request.bvid, request.title, metadata?.coverUrl.orEmpty(), pageLabel,
              if (episode.cid == request.cid) nowPlaying else "")
          }
        }
        PlayerVideoListPanel(
          titleRes = R.string.player_panel_episodes,
          videos = episodeCards,
          loading = false,
          focusedIndex = focusedPanelIndex,
          onVideoClick = onEpisodeClick,
          modifier = contentPanelModifier,
        )
      }
      PlayerPanel.UpSpace -> Box(Modifier.fillMaxSize().background(LocalHomeColors.current.backgroundTop)) {
        com.kirin.bilitv.ui.space.UpSpaceScreen(
          user = com.kirin.bilitv.core.model.SearchUser(
            metadata?.ownerMid?.takeIf { it > 0 } ?: request.ownerMid,
            metadata?.ownerName ?: request.ownerName, metadata?.ownerFace ?: request.ownerFace, ""),
          repository = videoRepository,
          pageState = upSpacePageState,
          onVideoSelected = onPanelVideoSelected,
          onBack = onContentDismiss,
        )
      }
      PlayerPanel.RelatedVideos -> PlayerVideoListPanel(
        titleRes = R.string.player_panel_related_videos,
        videos = sidePanelVideos,
        loading = sidePanelLoading,
        failed = sidePanelFailed,
        focusedIndex = focusedPanelIndex,
        onVideoClick = onVideoClick,
        modifier = contentPanelModifier,
      )
      PlayerPanel.Interaction -> PlayerInteractionPanel(metadata, videoRepository, isLoggedIn,
        panelModifier.width(BiliSizing.PlayerInteractionPanelWidth).playerPanelSurface().padding(BiliSpacing.Xl))
      PlayerPanel.Comments -> CompositionLocalProvider(LocalHomeColors provides PlayerContentColors) {
        PlayerCommentsPanel(
          videoKey = request.bvid,
          commentsState = commentsState,
          loadComments = loadComments,
          playbackRepository = playbackRepository,
          onVideoSelected = onPanelVideoSelected,
          onDismiss = onContentDismiss,
          modifier = panelModifier.width(BiliSizing.PlayerCommentsPanelWidth).fillMaxHeight().playerPanelSurface(),
        )
      }
      PlayerPanel.None -> Unit
    }
  }


}

@Composable
internal fun BoxScope.PlayerTouchOverlay(
  request: PlaybackRequest,
  info: PlaybackInfo,
  controlsVisible: Boolean,
  activePanel: PlayerPanel,
  positionState: State<Long>,
  durationState: State<Long>,
  bufferedPercentageState: State<Long>,
  airJumpSegments: List<AirJumpSegment>,
  previewPositionMs: Long?,
  showClock: Boolean,
  clockText: String,
  onBack: () -> Unit,
  onSeekStart: () -> Unit,
  onSeekPreview: (Long) -> Unit,
  onSeekCommit: (Long) -> Unit,
  onSeekCancel: () -> Unit,
  onPanelSelected: (PlayerPanel) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!controlsVisible || activePanel != PlayerPanel.None) return

  Box(modifier = modifier) {
    PlayerTouchTopOverlay(
      request = request,
      title = info.title,
      showClock = showClock,
      clockText = clockText,
      onBack = onBack,
      modifier = Modifier.align(Alignment.TopCenter),
    )
    PlayerTouchBottomOverlay(
      activePanel = activePanel,
      positionState = positionState,
      durationState = durationState,
      bufferedPercentageState = bufferedPercentageState,
      airJumpSegments = airJumpSegments,
      previewPositionMs = previewPositionMs,
      onSeekStart = onSeekStart,
      onSeekPreview = onSeekPreview,
      onSeekCommit = onSeekCommit,
      onSeekCancel = onSeekCancel,
      onPanelSelected = onPanelSelected,
      modifier = Modifier.align(Alignment.BottomCenter),
    )
  }
}

@Composable
private fun PlayerTouchTopOverlay(
  request: PlaybackRequest,
  title: String,
  showClock: Boolean,
  clockText: String,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val displayTitle = convertChineseText(title.ifBlank { request.title })
  val ownerName = convertChineseText(request.ownerName)
  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(BiliSizing.PlayerTouchTopGradientHeight)
      .background(BiliColors.OverlayStrong.copy(alpha = BiliFocus.PlaybackHeroScrimAlpha)),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(
          start = BiliSizing.TvSafeAreaHorizontalPadding,
          top = BiliSizing.TvSafeAreaVerticalPadding,
          end = BiliSizing.TvSafeAreaHorizontalPadding,
        ),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Sm),
    ) {
      PlayerTouchIconButton(
        iconRes = R.drawable.ic_player_chevron_left,
        contentDescription = stringResource(R.string.player_control_back),
        active = false,
        buttonSize = BiliSizing.PlayerTouchBackButtonSize,
        iconSize = BiliSizing.PlayerTouchBackIconSize,
        onClick = onBack,
      )
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(BiliSpacing.Sm),
      ) {
        Text(
          text = displayTitle,
          color = BiliColors.TextPrimary,
          fontSize = BiliTypography.PlayerTitle,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (ownerName.isNotBlank()) {
            PlayerMetaItem(
              iconRes = R.drawable.ic_nav_account,
              text = ownerName,
              modifier = Modifier.weight(1f, fill = false),
            )
          }
          request.formatPubdate()?.let { pubdate ->
            PlayerMetaItem(
              iconRes = R.drawable.ic_player_calendar,
              text = stringResource(R.string.player_meta_pubdate, pubdate),
            )
          }
          if (request.viewCount > 0) {
            PlayerMetaItem(
              iconRes = R.drawable.ic_video_play_count,
              text = stringResource(R.string.player_meta_view_count, request.viewCount.formatCompactCountText()),
            )
          }
        }
      }
      if (showClock) {
        ClockOverlay(clockText = clockText)
      }
    }
  }
}

@Composable
private fun PlayerTouchBottomOverlay(
  activePanel: PlayerPanel,
  positionState: State<Long>,
  durationState: State<Long>,
  bufferedPercentageState: State<Long>,
  airJumpSegments: List<AirJumpSegment>,
  previewPositionMs: Long?,
  onSeekStart: () -> Unit,
  onSeekPreview: (Long) -> Unit,
  onSeekCommit: (Long) -> Unit,
  onSeekCancel: () -> Unit,
  onPanelSelected: (PlayerPanel) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(BiliSizing.PlayerBottomGradientHeight)
      .background(BiliColors.OverlayStrong.copy(alpha = BiliFocus.PlaybackHeroScrimAlpha))
      .padding(
        start = BiliSizing.TvSafeAreaHorizontalPadding,
        end = BiliSizing.TvSafeAreaHorizontalPadding,
        bottom = BiliSizing.TvSafeAreaVerticalPadding,
      ),
    contentAlignment = Alignment.BottomCenter,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(BiliSizing.PlayerTouchControlBarHeight)
        .padding(horizontal = BiliSizing.PlayerTouchControlBarHorizontalPadding),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
    ) {
      PlayerTouchSlider(
        positionState = positionState,
        durationState = durationState,
        bufferedPercentageState = bufferedPercentageState,
        airJumpSegments = airJumpSegments,
        previewPositionMs = previewPositionMs,
        onSeekStart = onSeekStart,
        onSeekPreview = onSeekPreview,
        onSeekCommit = onSeekCommit,
        onSeekCancel = onSeekCancel,
        modifier = Modifier.weight(1f),
      )
      PlayerTouchTimeText(
        positionState = positionState,
        durationState = durationState,
        previewPositionMs = previewPositionMs,
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        PlayerTouchAction.entries.forEach { action ->
          PlayerTouchIconButton(
            iconRes = action.iconRes,
            contentDescription = stringResource(action.labelRes),
            active = action.isActive(activePanel),
            onClick = { onPanelSelected(action.panel) },
          )
        }
      }
    }
  }
}

@Composable
private fun PlayerTouchSlider(
  positionState: State<Long>,
  durationState: State<Long>,
  bufferedPercentageState: State<Long>,
  airJumpSegments: List<AirJumpSegment>,
  previewPositionMs: Long?,
  onSeekStart: () -> Unit,
  onSeekPreview: (Long) -> Unit,
  onSeekCommit: (Long) -> Unit,
  onSeekCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var dragging by remember { mutableStateOf(false) }
  var dragTargetMs by remember { mutableLongStateOf(0L) }
  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(BiliSizing.PlayerTouchSliderHeight)
      .pointerInput(durationState.value) {
        fun targetAt(x: Float): Long {
          val durationMs = durationState.value
          if (durationMs <= 0L || size.width <= 0) return 0L
          return ((x.coerceIn(0f, size.width.toFloat()) / size.width.toFloat()) * durationMs).toLong()
            .coerceIn(0L, durationMs)
        }

        detectDragGestures(
          onDragStart = { offset ->
            val durationMs = durationState.value
            if (durationMs <= 0L) return@detectDragGestures
            dragging = true
            dragTargetMs = targetAt(offset.x)
            onSeekStart()
            onSeekPreview(dragTargetMs)
          },
          onDrag = { change, _ ->
            if (!dragging) return@detectDragGestures
            change.consume()
            dragTargetMs = targetAt(change.position.x)
            onSeekPreview(dragTargetMs)
          },
          onDragEnd = {
            if (dragging) {
              onSeekCommit(dragTargetMs)
            }
            dragging = false
          },
          onDragCancel = {
            if (dragging) {
              onSeekCancel()
            }
            dragging = false
          },
        )
      },
  ) {
    val durationMs = durationState.value
    val buffered = (bufferedPercentageState.value / 100f).coerceIn(0f, 1f)
    val displayedPositionMs = when {
      dragging -> dragTargetMs
      previewPositionMs != null -> previewPositionMs
      else -> positionState.value
    }
    val progress = progressFraction(displayedPositionMs, durationMs)
    val barHeight = BiliSizing.PlayerTouchSliderTrackHeight.toPx()
    val centerY = size.height / 2f
    val radius = barHeight / 2f
    val thumbSize = if (dragging) {
      BiliSizing.PlayerTouchSliderExpandedThumbSize.toPx()
    } else {
      BiliSizing.PlayerTouchSliderThumbSize.toPx()
    }
    val knobCenterX = (size.width * progress).coerceIn(thumbSize / 2f, size.width - thumbSize / 2f)

    drawRoundBar(1f, centerY, barHeight, radius, BiliColors.TextPrimary.copy(alpha = BiliFocus.PlayerTouchSliderTrackAlpha))
    drawRoundBar(buffered, centerY, barHeight, radius, BiliColors.TextPrimary.copy(alpha = BiliFocus.PlayerTouchSliderBufferedAlpha))
    drawRoundBar(progress, centerY, barHeight, radius, BiliColors.TextPrimary)
    drawAirJumpSegments(airJumpSegments, durationMs, centerY, barHeight, radius)
    drawCircle(
      color = BiliColors.TextPrimary.copy(alpha = BiliFocus.PlayerTouchSliderThumbSurfaceAlpha),
      radius = thumbSize / 2f,
      center = Offset(knobCenterX, centerY),
    )
    drawCircle(
      color = BiliColors.TextPrimary,
      radius = thumbSize * 0.28f,
      center = Offset(knobCenterX, centerY),
    )
  }
}

@Composable
private fun PlayerTouchTimeText(
  positionState: State<Long>,
  durationState: State<Long>,
  previewPositionMs: Long?,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = (previewPositionMs ?: positionState.value).toPlayerTime(),
      color = BiliColors.TextPrimary,
      fontSize = BiliTypography.PlayerTime,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
    )
    Text(
      text = " / ${durationState.value.toPlayerTime()}",
      color = BiliColors.TextTertiary,
      fontSize = BiliTypography.PlayerTime,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
    )
  }
}

@Composable
private fun PlayerTouchIconButton(
  @DrawableRes iconRes: Int,
  contentDescription: String,
  active: Boolean,
  onClick: () -> Unit,
  buttonSize: androidx.compose.ui.unit.Dp = BiliSizing.PlayerTouchActionButtonSize,
  iconSize: androidx.compose.ui.unit.Dp = BiliSizing.PlayerTouchActionIconSize,
) {
  val shape = CircleShape
  Box(
    modifier = Modifier
      .size(buttonSize)
      .playerTouchChromeSurface(shape = shape, active = active)
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = contentDescription,
      tint = if (active) BiliColors.TextPrimary else BiliColors.TextPrimary,
      modifier = Modifier.size(iconSize),
    )
  }
}

@Composable
private fun Modifier.playerTouchChromeSurface(
  shape: Shape,
  active: Boolean,
): Modifier {
  if (!active) return this
  return background(
    color = BiliColors.PlayerPanelFocused,
    shape = shape,
  ).border(
    width = BiliFocus.RestingBorderWidth,
    color = BiliColors.TextPrimary,
    shape = shape,
  )
}

@Composable
private fun PauseIndicatorOverlay(modifier: Modifier = Modifier) {
  val shape = RoundedCornerShape(BiliRadius.Card)
  Box(
    modifier = modifier
      .size(BiliSizing.PlayerPauseIndicatorSize)
      .background(BiliColors.OverlayStrong, shape)
      .border(
        width = BiliFocus.RestingBorderWidth,
        color = BiliColors.TextPrimary.copy(alpha = BiliFocus.CinematicFocusedBorderAlpha),
        shape = shape,
      ),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val barWidth = size.width * 0.16f
      val barHeight = size.height * 0.48f
      val gap = size.width * 0.14f
      val left = (size.width - barWidth * 2f - gap) / 2f
      val top = (size.height - barHeight) / 2f
      val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
      drawRoundRect(
        color = BiliColors.TextPrimary,
        topLeft = Offset(left, top),
        size = Size(barWidth, barHeight),
        cornerRadius = radius,
      )
      drawRoundRect(
        color = BiliColors.TextPrimary,
        topLeft = Offset(left + barWidth + gap, top),
        size = Size(barWidth, barHeight),
        cornerRadius = radius,
      )
    }
  }
}
@Composable
private fun PlayerBottomOverlay(
  visible: Boolean,
  request: PlaybackRequest,
  info: PlaybackInfo,
  isPlaying: Boolean,
  focusedControlState: State<PlayerControl>,
  progressFocusedState: State<Boolean>,
  positionState: State<Long>,
  durationState: State<Long>,
  bufferedPercentageState: State<Long>,
  airJumpSegments: List<AirJumpSegment>,
  previewPositionState: State<Long?>,
  danmakuSettings: DanmakuSettings,
  onlineCountText: String,
  currentCodecText: String,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .height(BiliSizing.PlayerBottomGradientHeight)
      .bitmapScrim(
        color = BiliColors.VideoBlack,
        vertical = remember { listOf(ScrimStop(0f, 0f), ScrimStop(BiliSizing.PlayerBottomScrimStop, BiliColors.OverlayStrong.alpha), ScrimStop(1f, BiliColors.OverlayStrong.alpha)) },
      )
      .padding(
        start = BiliSizing.TvSafeAreaHorizontalPadding,
        end = BiliSizing.TvSafeAreaHorizontalPadding,
        bottom = BiliSizing.PlayerBottomPadding,
      ),
    verticalArrangement = Arrangement.Bottom,
  ) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween) {
      PlayerTimeText(visible, positionState, durationState, previewPositionState, remaining = false)
      PlayerStatusTexts(request, info, danmakuSettings, onlineCountText, currentCodecText)
      PlayerTimeText(visible, positionState, durationState, previewPositionState, remaining = true)
    }
    TvProgressBar(
      visible = visible,
      positionState = positionState,
      durationState = durationState,
      bufferedPercentageState = bufferedPercentageState,
      airJumpSegments = airJumpSegments,
      isFocused = { progressFocusedState.value },
      previewPositionMs = { previewPositionState.value },
    )
    Spacer(Modifier.height(BiliSpacing.Sm))
    PlayerControlBar(isPlaying, focusedControlState, progressFocusedState)
  }
}

/** Title block pinned top-left while the chrome is visible. */
@Composable
private fun PlayerTitleOverlay(request: PlaybackRequest, info: PlaybackInfo, modifier: Modifier = Modifier) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .bitmapScrim(
        color = BiliColors.VideoBlack,
        vertical = remember { listOf(ScrimStop(0f, BiliColors.OverlayStrong.alpha), ScrimStop(1f, 0f)) },
      )
      .padding(
        start = BiliSizing.TvSafeAreaHorizontalPadding,
        end = BiliSizing.PlayerTitleEndPadding,
        top = BiliSizing.TvSafeAreaVerticalPadding,
        bottom = BiliSizing.PlayerTitleScrimBottom,
      ),
    verticalArrangement = Arrangement.spacedBy(BiliSpacing.Xs),
  ) {
    Text(convertChineseText(info.title.ifBlank { request.title }), color = BiliColors.TextPrimary,
      fontSize = BiliTypography.PlayerTitle, fontWeight = FontWeight.Bold, lineHeight = BiliTypography.PlayerTitleLineHeight,
      maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(convertChineseText(request.ownerName), color = BiliColors.TextSecondary, fontSize = BiliTypography.BodySmall, maxLines = 1)
  }
}

// Each piece below subscribes only to the state it shows, so a D-pad step recomposes one small scope.
@Composable
private fun PlayerControlBar(
  isPlaying: Boolean,
  focusedControlState: State<PlayerControl>,
  progressFocusedState: State<Boolean>,
) {
  val focusedControl = focusedControlState.value
  val progressFocused = progressFocusedState.value
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md)) {
    PlayerControl.bar.forEach { control ->
      if (control == PlayerControl.content.first()) Spacer(Modifier.weight(1f))
      val label = stringResource(
        if (control == PlayerControl.PlayPause) {
          if (isPlaying) R.string.player_action_pause else R.string.detail_play
        } else control.labelRes,
      )
      PlayerIconButton(
        iconRes = if (control == PlayerControl.PlayPause) {
          if (isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play
        } else control.iconRes,
        contentDescription = label,
        focused = !progressFocused && focusedControl == control,
      )
    }
  }
}

@Composable
private fun PlayerTimeText(
  visible: Boolean,
  positionState: State<Long>,
  durationState: State<Long>,
  previewPositionState: State<Long?>,
  remaining: Boolean,
) {
  // Hidden chrome must not subscribe to the 500 ms position ticks; it keeps the last shown values instead.
  val lastShown = remember { longArrayOf(0L, 0L) }
  if (visible) {
    lastShown[0] = previewPositionState.value ?: positionState.value
    lastShown[1] = durationState.value
  }
  val positionMs = lastShown[0]
  val text = if (remaining) {
    val durationMs = lastShown[1]
    stringResource(R.string.player_remaining_time, (durationMs - positionMs).coerceAtLeast(0L).toPlayerTime())
  } else {
    positionMs.toPlayerTime()
  }
  Text(text, color = BiliColors.TextPrimary, fontSize = BiliTypography.BodySmall)
}

@Composable
private fun PlayerIconButton(
  @DrawableRes iconRes: Int,
  contentDescription: String,
  focused: Boolean,
) {
  // Focus only swaps colors and the label's alpha; the layout is fixed, so D-pad moves skip measure.
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Box(
      modifier = Modifier
        .size(BiliSizing.PlayerControlIconButtonSize)
        .drawBehind {
          drawCircle(if (focused) BiliColors.TextPrimary else BiliColors.PlayerControlIdle)
        },
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = contentDescription,
        tint = if (focused) BiliColors.VideoBlack else BiliColors.TextPrimary,
        modifier = Modifier.size(BiliSizing.PlayerControlIconSize),
      )
    }
    Text(
      text = contentDescription,
      color = BiliColors.TextPrimary,
      fontSize = BiliTypography.PlayerStatus,
      maxLines = 1,
      softWrap = false,
      modifier = Modifier
        .requiredWidth(BiliSizing.PlayerControlLabelWidth)
        .padding(top = BiliSpacing.Xs)
        .graphicsLayer { alpha = if (focused) 1f else 0f },
      textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
  }
}

@Composable
private fun PlayerMetaItem(
  @DrawableRes iconRes: Int,
  text: String,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      tint = BiliColors.TextSecondary,
      modifier = Modifier.size(BiliSizing.VideoOverlayIconSize),
    )
    Spacer(modifier = Modifier.width(BiliSpacing.Xs))
    Text(
      text = text,
      color = BiliColors.TextSecondary,
      fontSize = BiliTypography.PlayerMeta,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}


private fun Modifier.playerFocusedSurface(
  shape: Shape,
  focused: Boolean,
): Modifier = background(if (focused) BiliColors.TextPrimary else BiliColors.Transparent, shape)

@Composable
private fun PlayerStatusTexts(
  request: PlaybackRequest,
  info: PlaybackInfo,
  danmakuSettings: DanmakuSettings,
  onlineCountText: String,
  currentCodecText: String,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Lg),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (onlineCountText.isNotBlank()) {
      Text(
        text = stringResource(R.string.player_online_status, onlineCountText),
        color = BiliColors.TextSecondary,
        fontSize = BiliTypography.PlayerStatus,
        maxLines = 1,
      )
    }
    val danmakuText = when {
      !danmakuSettings.enabled -> stringResource(R.string.player_danmaku_off)
      request.danmakuCount > 0 -> stringResource(
        R.string.player_danmaku_count_status,
        request.danmakuCount.formatCompactCountText(),
      )
      else -> stringResource(R.string.player_danmaku_on)
    }
    Text(
      text = danmakuText,
      color = if (danmakuSettings.enabled) BiliColors.TextSecondary else BiliColors.TextTertiary,
      fontSize = BiliTypography.PlayerStatus,
      maxLines = 1,
    )
    Text(
      text = info.selectedQuality.description.withCodecLabel(currentCodecText),
      color = BiliColors.TextSecondary,
      fontSize = BiliTypography.PlayerStatus,
      maxLines = 1,
    )
  }
}

@Composable
private fun TvProgressBar(
  visible: Boolean,
  positionState: State<Long>,
  durationState: State<Long>,
  bufferedPercentageState: State<Long>,
  airJumpSegments: List<AirJumpSegment>,
  isFocused: () -> Boolean,
  previewPositionMs: () -> Long?,
  modifier: Modifier = Modifier,
) {
  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(BiliSizing.PlayerProgressTouchHeight),
  ) {
    if (!visible) return@Canvas
    // Read in the draw phase: seek steps and focus moves only redraw the bar.
    val isFocused = isFocused()
    val previewPositionMs = previewPositionMs()
    val positionMs = positionState.value
    val durationMs = durationState.value
    val bufferedPercentage = bufferedPercentageState.value
    val progress = progressFraction(positionMs, durationMs)
    val buffered = (bufferedPercentage / 100f).coerceIn(0f, 1f)
    val preview = previewPositionMs?.let { progressFraction(it, durationMs) }
    val barHeight = if (isFocused) {
      BiliSizing.PlayerProgressFocusedHeight.toPx()
    } else {
      BiliSizing.PlayerProgressHeight.toPx()
    }
    val centerY = size.height / 2f
    val radius = barHeight / 2f
    val knobSize = if (isFocused) {
      BiliSizing.PlayerProgressFocusedKnobSize.toPx()
    } else {
      BiliSizing.PlayerProgressKnobSize.toPx()
    }

    drawRoundBar(1f, centerY, barHeight, radius, BiliColors.ProgressTrack)
    drawRoundBar(buffered, centerY, barHeight, radius, BiliColors.ProgressBuffered)
    drawRoundBar(progress, centerY, barHeight, radius, BiliColors.TextPrimary)
    drawAirJumpSegments(airJumpSegments, durationMs, centerY, barHeight, radius)

    if (preview != null) {
      val previewX = preview * size.width
      val previewKnobRadius = knobSize * 0.95f
      val previewKnobCenterX = previewX.coerceIn(previewKnobRadius, size.width - previewKnobRadius)
      drawCircle(
        color = BiliColors.PlayerFocusGlow,
        radius = previewKnobRadius,
        center = Offset(previewKnobCenterX, centerY),
      )
      drawCircle(
        color = BiliColors.TextPrimary,
        radius = knobSize * 0.48f,
        center = Offset(previewKnobCenterX, centerY),
      )
      drawCircle(
        color = BiliColors.TextPrimary,
        radius = knobSize * 0.22f,
        center = Offset(previewKnobCenterX, centerY),
      )
    } else {
      val x = progress * size.width
      val knobRadius = if (isFocused) knobSize * 0.62f else knobSize * 0.5f
      val knobCenterX = x.coerceIn(knobRadius, size.width - knobRadius)
      drawCircle(
        color = if (isFocused) BiliColors.PlayerFocusGlow else BiliColors.TextPrimary,
        radius = knobRadius,
        center = Offset(knobCenterX, centerY),
      )
      drawCircle(
        color = BiliColors.TextPrimary,
        radius = knobSize * 0.38f,
        center = Offset(knobCenterX, centerY),
      )
    }
  }
}

@Composable
private fun SeekPreviewOverlay(
  previewPositionMs: Long,
  durationMs: Long,
  deltaMs: Long?,
  videoshotData: VideoshotData?,
  videoshotSprites: Map<String, ImageBitmap>,
  modifier: Modifier = Modifier,
) {
  val frame = videoshotData?.frameAt(previewPositionMs, durationMs)
  val spriteBitmap = frame?.let { videoshotSprites[it.imageUrl] }
  if (frame != null && spriteBitmap != null) {
    Column(
      modifier = modifier,
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      VideoshotFramePreview(
        image = spriteBitmap,
        frame = frame,
      )
      Spacer(modifier = Modifier.height(BiliSpacing.Md))
      Text(
        text = "${previewPositionMs.toPlayerTime()} / ${durationMs.toPlayerTime()}",
        color = BiliColors.TextPrimary,
        fontSize = BiliTypography.PlayerStatus,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        modifier = Modifier
          .background(BiliColors.OverlayStrong, RoundedCornerShape(BiliRadius.Card))
          .border(
            width = BiliFocus.RestingBorderWidth,
            color = BiliColors.BorderSubtle,
            shape = RoundedCornerShape(BiliRadius.Card),
          )
          .padding(horizontal = BiliSpacing.Lg, vertical = BiliSpacing.Sm),
      )
      SeekPreviewDeltaText(deltaMs = deltaMs)
    }
    return
  }

  val shape = RoundedCornerShape(BiliRadius.Card)
  Column(
    modifier = modifier
      .width(BiliSizing.PlayerSeekPreviewWidth)
      .height(BiliSizing.PlayerSeekPreviewHeight)
      .background(BiliColors.OverlayStrong, shape)
      .border(
        width = BiliFocus.RestingBorderWidth,
        color = BiliColors.BorderSubtle,
        shape = shape,
      )
      .padding(BiliSpacing.Lg),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Text(
      text = stringResource(R.string.player_seek_preview),
      color = BiliColors.TextSecondary,
      fontSize = BiliTypography.PlayerStatus,
      maxLines = 1,
    )
    Text(
      text = "${previewPositionMs.toPlayerTime()} / ${durationMs.toPlayerTime()}",
      color = BiliColors.TextPrimary,
      fontSize = BiliTypography.PlayerSeekPreview,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
    )
    SeekPreviewDeltaText(deltaMs = deltaMs)
  }
}

@Composable
private fun SeekPreviewDeltaText(deltaMs: Long?) {
  val deltaSeconds = ((deltaMs ?: 0L) / 1000L).toInt()
  if (deltaSeconds == 0) return
  Text(
    text = stringResource(
      if (deltaSeconds > 0) {
        R.string.player_touch_seek_delta_forward
      } else {
        R.string.player_touch_seek_delta_backward
      },
      abs(deltaSeconds),
    ),
    color = if (deltaSeconds > 0) BiliColors.AirJumpGreen else BiliColors.TextPrimary,
    fontSize = BiliTypography.PlayerStatus,
    fontWeight = FontWeight.Bold,
    maxLines = 1,
    modifier = Modifier
      .background(BiliColors.OverlayStrong, RoundedCornerShape(BiliRadius.Card))
      .border(
        width = BiliFocus.RestingBorderWidth,
        color = BiliColors.BorderSubtle,
        shape = RoundedCornerShape(BiliRadius.Card),
      )
      .padding(horizontal = BiliSpacing.Md, vertical = BiliSpacing.Xs),
  )
}

@Composable
private fun VideoshotFramePreview(
  image: ImageBitmap,
  frame: VideoshotFrame,
) {
  val rawDisplayWidth = frame.width * SeekPreviewSpriteScale
  val rawDisplayHeight = frame.height * SeekPreviewSpriteScale
  val fitRatio = min(
    1f,
    min(
      SeekPreviewSpriteMaxWidth / rawDisplayWidth,
      SeekPreviewSpriteMaxHeight / rawDisplayHeight,
    ),
  )
  val renderScale = SeekPreviewSpriteScale * fitRatio
  val displayWidth = (frame.width * renderScale).dp
  val displayHeight = (frame.height * renderScale).dp

  Box(
    modifier = Modifier
      .width(displayWidth)
      .height(displayHeight)
      .clip(RoundedCornerShape(BiliRadius.Card))
      .background(BiliColors.SurfaceElevated),
    contentAlignment = Alignment.Center,
  ) {
    VideoshotCroppedCanvas(
      image = image,
      frame = frame,
      modifier = Modifier.fillMaxSize(),
    )
  }
}

@Composable
private fun VideoshotCroppedCanvas(
  image: ImageBitmap,
  frame: VideoshotFrame,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val metadataSpriteWidth = frame.spriteWidth.coerceAtLeast(frame.width).coerceAtLeast(1)
    val metadataSpriteHeight = frame.spriteHeight.coerceAtLeast(frame.height).coerceAtLeast(1)
    val sourceScaleX = image.width.toFloat() / metadataSpriteWidth.toFloat()
    val sourceScaleY = image.height.toFloat() / metadataSpriteHeight.toFloat()
    val srcX = (frame.x * sourceScaleX).roundToInt().coerceIn(0, (image.width - 1).coerceAtLeast(0))
    val srcY = (frame.y * sourceScaleY).roundToInt().coerceIn(0, (image.height - 1).coerceAtLeast(0))
    val srcRight = ((frame.x + frame.width) * sourceScaleX).roundToInt().coerceIn(srcX + 1, image.width)
    val srcBottom = ((frame.y + frame.height) * sourceScaleY).roundToInt().coerceIn(srcY + 1, image.height)
    drawImage(
      image = image,
      srcOffset = IntOffset(srcX, srcY),
      srcSize = IntSize(srcRight - srcX, srcBottom - srcY),
      dstOffset = IntOffset.Zero,
      dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
    )
  }
}

@Composable
internal fun PlayerVideoListPanel(
  titleRes: Int,
  videos: List<VideoSummary>,
  loading: Boolean,
  failed: Boolean = false,
  focusedIndex: Int,
  onVideoClick: ((Int) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()
  val performancePolicy = LocalBiliPerformancePolicy.current
  val focusedVideoIndex = focusedIndex
  val scrollRevealPaddingPx = with(LocalDensity.current) { BiliSpacing.Sm.roundToPx() }
  LaunchedEffect(focusedVideoIndex, videos.size, scrollRevealPaddingPx) {
    if (videos.isNotEmpty() && focusedVideoIndex >= 0) {
      val target = focusedVideoIndex.coerceIn(0, videos.lastIndex)
      val layoutInfo = listState.layoutInfo
      val targetItem = layoutInfo.visibleItemsInfo.firstOrNull { item -> item.index == target }
      if (targetItem == null) {
        if (performancePolicy.smoothScrollingEnabled) {
          listState.animateScrollToItem(target)
        } else {
          listState.scrollToItem(target)
        }
      } else {
        val viewportStart = layoutInfo.viewportStartOffset + scrollRevealPaddingPx
        val viewportEnd = layoutInfo.viewportEndOffset - scrollRevealPaddingPx
        val itemStart = targetItem.offset
        val itemEnd = targetItem.offset + targetItem.size
        val scrollDelta = when {
          itemStart < viewportStart -> itemStart - viewportStart
          itemEnd > viewportEnd -> itemEnd - viewportEnd
          else -> 0
        }
        if (scrollDelta != 0) {
          if (performancePolicy.smoothScrollingEnabled) {
            listState.animateScrollBy(scrollDelta.toFloat())
          } else {
            listState.scroll {
              scrollBy(scrollDelta.toFloat())
            }
          }
        }
      }
    }
  }

  Column(
    modifier = modifier,
  ) {
    PlayerPanelTitleRow(titleRes = titleRes)
    Spacer(Modifier.height(BiliSpacing.Sm))
    when {
      loading || videos.isEmpty() -> PlayerPanelLoadingOrEmpty(
        loading = loading,
        failed = failed,
        modifier = Modifier.weight(1f),
      )
      else -> LazyRow(
        contentPadding = PaddingValues(BiliSpacing.Sm),
        horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Lg),
        state = listState,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
      ) {
        itemsIndexed(
          items = videos,
          key = { _, video -> "${video.bvid}-${video.cid}" },
        ) { index, video ->
          VideoPanelRow(
            video = video,
            focused = focusedIndex == index,
            onClick = onVideoClick?.let { click -> { click(index) } },
          )
        }
      }
    }
  }
}

@Composable
internal fun PlayerInteractionPanel(
  metadata: PlaybackVideoMetadata?,
  repository: com.kirin.bilitv.core.network.VideoRepository,
  isLoggedIn: Boolean,
  modifier: Modifier = Modifier,
) {
  val first = remember { androidx.compose.ui.focus.FocusRequester() }
  Column(modifier, verticalArrangement = Arrangement.spacedBy(BiliSpacing.Lg)) {
    Text(stringResource(R.string.player_control_interaction), color = BiliColors.TextPrimary,
      fontSize = BiliTypography.PlayerPanelTitle)
    CompositionLocalProvider(LocalHomeColors provides PlayerContentColors) {
      com.kirin.bilitv.ui.detail.VideoDetailActions(metadata, isLoggedIn, repository,
        interactionOnly = true, firstFocusRequester = first)
    }
  }
  LaunchedEffect(Unit) { withFrameNanos { }; first.requestFocus() }
}

@Composable
private fun PlayerPanelTitleRow(titleRes: Int) {
  // Same header metrics as the settings menu so every player popover reads as one component.
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(BiliSizing.PlayerSettingsHeaderHeight)
      .padding(horizontal = BiliSpacing.Xl),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = stringResource(titleRes),
      color = BiliColors.TextPrimary,
      fontSize = BiliTypography.PlayerPanelTitle,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
@Composable
private fun PlayerPanelDivider() {
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(BiliSizing.PlayerSettingsDividerHeight)
      .background(BiliColors.PlayerPanelDivider),
  )
}

private fun Modifier.playerPanelSurface(): Modifier =
  background(BiliColors.PlayerPanel, RoundedCornerShape(BiliRadius.Panel))

@Composable
internal fun PlayerPanelLoadingOrEmpty(
  loading: Boolean,
  failed: Boolean = false,
  modifier: Modifier = Modifier,
) {
  if (loading) {
    Row(modifier.fillMaxSize().padding(BiliSpacing.Sm),
      horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Lg)) {
      repeat(com.kirin.bilitv.ui.theme.BiliSkeleton.RowCount) {
        Column(Modifier.width(BiliSizing.PlayerDiscoveryCardWidth),
          verticalArrangement = Arrangement.spacedBy(BiliSpacing.Md)) {
          com.kirin.bilitv.ui.common.SkeletonBlock(
            Modifier.fillMaxWidth().aspectRatio(BiliSizing.VideoThumbnailAspectRatio),
            color = BiliColors.PlayerControlIdle,
          )
          com.kirin.bilitv.ui.common.SkeletonBlock(Modifier.fillMaxWidth().height(BiliSpacing.Lg), BiliColors.PlayerControlIdle)
          com.kirin.bilitv.ui.common.SkeletonBlock(Modifier.fillMaxWidth(com.kirin.bilitv.ui.theme.BiliSkeleton.TitleShortWidthFraction)
            .height(BiliSpacing.Md), BiliColors.PlayerControlIdle)
        }
      }
    }
  } else {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      Text(stringResource(if (failed) R.string.player_panel_failed else R.string.player_panel_empty), color = BiliColors.TextSecondary,
        fontSize = BiliTypography.PlayerStatus)
    }
  }
}

@Composable
private fun VideoPanelRow(
  video: VideoSummary,
  focused: Boolean,
  onClick: (() -> Unit)? = null,
) {
  // The app's standard card; the panel's key handler owns focus, so the card only mirrors it.
  com.kirin.bilitv.ui.home.VideoCard(
    video,
    Modifier.width(BiliSizing.PlayerDiscoveryCardWidth),
    accentBadge = video.badge.isNotBlank(),
    selected = focused,
    onClick = onClick ?: {},
  )
}

@Composable
private fun PlayerSettingsPanel(
  activePanel: PlayerPanel,
  focusedIndex: Int,
  info: PlaybackInfo,
  currentCodecText: String,
  playbackSpeed: Float,
  videoRotationDegrees: Int,
  danmakuSettings: DanmakuSettings,
  onRowClick: ((Int) -> Unit)? = null,
  onRowAdjust: ((Int, Int) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()
  val performancePolicy = LocalBiliPerformancePolicy.current
  val rowCount = activePanel.settingsRowCount(info)
  LaunchedEffect(activePanel, focusedIndex, rowCount) {
    if (rowCount > 0) {
      val target = focusedIndex.coerceIn(0, rowCount - 1)
      if (performancePolicy.smoothScrollingEnabled) {
        listState.animateScrollToItem(target)
      } else {
        listState.scrollToItem(target)
      }
    }
  }
  Column(
    modifier = modifier
      .width(BiliSizing.PlayerSettingsPanelWidth)
      .heightIn(max = BiliSizing.PlayerMenuMaxHeight)
      .playerPanelSurface(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(BiliSizing.PlayerSettingsHeaderHeight)
        .padding(horizontal = BiliSpacing.Xl),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(activePanel.titleRes),
        color = BiliColors.TextPrimary,
        fontSize = BiliTypography.PlayerPanelTitle,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
      )
    }
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(BiliSizing.PlayerSettingsDividerHeight)
        .background(BiliColors.PlayerPanelDivider),
    )
    LazyColumn(
      state = listState,
      contentPadding = PaddingValues(BiliSpacing.Lg),
      verticalArrangement = Arrangement.spacedBy(BiliSpacing.Sm),
      modifier = Modifier
        .weight(1f, fill = false)
        .fillMaxWidth(),
    ) {
      when (activePanel) {
        PlayerPanel.Main -> {
          item(key = "quality") {
            SettingsRow(
              iconRes = R.drawable.ic_player_hd,
              title = stringResource(R.string.player_settings_quality),
              value = info.selectedQuality.description.withCodecLabel(currentCodecText),
              focused = focusedIndex == 0,
              trailingChevron = true,
              onClick = onRowClick?.let { click -> { click(0) } },
            )
          }
          item(key = "danmaku") {
            SettingsRow(
              iconRes = R.drawable.ic_player_subtitles,
              title = stringResource(R.string.player_settings_danmaku),
              value = if (danmakuSettings.enabled) stringResource(R.string.player_value_on) else stringResource(R.string.player_value_off),
              focused = focusedIndex == 1,
              trailingChevron = true,
              onClick = onRowClick?.let { click -> { click(1) } },
            )
          }
          item(key = "speed") {
            SettingsRow(
              iconRes = R.drawable.ic_player_speed,
              title = stringResource(R.string.player_settings_speed),
              value = playbackSpeed.speedText(),
              focused = focusedIndex == 2,
              trailingChevron = true,
              onClick = onRowClick?.let { click -> { click(2) } },
            )
          }
          item(key = "rotation") {
            SettingsRow(
              iconRes = R.drawable.ic_player_rotate,
              title = stringResource(R.string.player_settings_rotation),
              value = videoRotationDegrees.rotationText(),
              focused = focusedIndex == 3,
              trailingChevron = true,
              onClick = onRowClick?.let { click -> { click(3) } },
            )
          }
        }
        PlayerPanel.Quality -> {
          val qualities = info.qualities.ifEmpty { listOf(info.selectedQuality) }
          itemsIndexed(qualities, key = { _, quality -> quality.id }) { index, quality ->
            SettingsRow(
              iconRes = R.drawable.ic_player_hd,
              title = convertChineseText(quality.description),
              value = if (quality.id == info.selectedQuality.id) stringResource(R.string.player_value_current) else "",
              focused = focusedIndex == index,
              trailingCheck = quality.id == info.selectedQuality.id,
              onClick = onRowClick?.let { click -> { click(index) } },
            )
          }
        }
        PlayerPanel.Danmaku -> {
          val rows = danmakuSettingRows(danmakuSettings)
          itemsIndexed(rows) { index, row ->
            SettingsRow(
              iconRes = row.iconRes,
              title = stringResource(row.titleRes),
              value = row.valueRes?.let { valueRes -> stringResource(valueRes) } ?: row.value,
              focused = focusedIndex == index,
              adjustable = row.adjustable,
              onClick = onRowClick?.let { click -> { click(index) } },
              onAdjust = if (row.adjustable) {
                onRowAdjust?.let { adjust -> { delta -> adjust(index, delta) } }
              } else {
                null
              },
            )
          }
        }
        PlayerPanel.Speed -> {
          itemsIndexed(PlayerSpeedOptions) { index, speed ->
            val selected = speed == playbackSpeed
            SettingsRow(
              iconRes = R.drawable.ic_player_speed,
              title = speed.speedText(),
              value = if (selected) stringResource(R.string.player_value_current) else "",
              focused = focusedIndex == index,
              trailingCheck = selected,
              onClick = onRowClick?.let { click -> { click(index) } },
            )
          }
        }
        PlayerPanel.Rotation -> {
          itemsIndexed(PlayerRotationOptions) { index, degrees ->
            val selected = degrees == videoRotationDegrees
            SettingsRow(
              iconRes = R.drawable.ic_player_rotate,
              title = degrees.rotationText(),
              value = if (selected) stringResource(R.string.player_value_current) else "",
              focused = focusedIndex == index,
              trailingCheck = selected,
              onClick = onRowClick?.let { click -> { click(index) } },
            )
          }
        }
        PlayerPanel.Episodes,
        PlayerPanel.UpSpace,
        PlayerPanel.RelatedVideos,
        PlayerPanel.Interaction,
        PlayerPanel.Comments,
        PlayerPanel.None -> Unit
      }
    }
  }
}

private fun PlayerPanel.settingsRowCount(info: PlaybackInfo): Int {
  return when (this) {
    PlayerPanel.Main -> 4
    PlayerPanel.Quality -> info.qualities.size.coerceAtLeast(1)
    PlayerPanel.Danmaku -> DanmakuSettingsRowCount
    PlayerPanel.Speed -> PlayerSpeedOptions.size
    PlayerPanel.Rotation -> PlayerRotationOptions.size
    PlayerPanel.Episodes,
    PlayerPanel.UpSpace,
    PlayerPanel.RelatedVideos,
    PlayerPanel.Interaction,
    PlayerPanel.Comments,
    PlayerPanel.None -> 0
  }
}

@Composable
private fun MainSettingsRows(
  focusedIndex: Int,
  quality: String,
  playbackSpeed: Float,
  danmakuSettings: DanmakuSettings,
) {
  SettingsRow(
    iconRes = R.drawable.ic_player_hd,
    title = stringResource(R.string.player_settings_quality),
    value = quality,
    focused = focusedIndex == 0,
    trailingChevron = true,
  )
  SettingsRow(
    iconRes = R.drawable.ic_player_subtitles,
    title = stringResource(R.string.player_settings_danmaku),
    value = if (danmakuSettings.enabled) stringResource(R.string.player_value_on) else stringResource(R.string.player_value_off),
    focused = focusedIndex == 1,
    trailingChevron = true,
  )
  SettingsRow(
    iconRes = R.drawable.ic_player_speed,
    title = stringResource(R.string.player_settings_speed),
    value = playbackSpeed.speedText(),
    focused = focusedIndex == 2,
    trailingChevron = true,
  )
}

@Composable
private fun QualityRows(
  focusedIndex: Int,
  qualities: List<PlaybackQuality>,
  currentQuality: PlaybackQuality,
) {
  qualities.ifEmpty { listOf(currentQuality) }.forEachIndexed { index, quality ->
    SettingsRow(
      iconRes = R.drawable.ic_player_hd,
      title = convertChineseText(quality.description),
      value = if (quality.id == currentQuality.id) stringResource(R.string.player_value_current) else "",
      focused = focusedIndex == index,
      trailingCheck = quality.id == currentQuality.id,
    )
  }
}

private fun danmakuSettingRows(settings: DanmakuSettings): List<DanmakuSettingRow> {
  return listOf(
    DanmakuSettingRow(
      titleRes = R.string.player_settings_danmaku_toggle,
      iconRes = R.drawable.ic_player_subtitles,
      valueRes = if (settings.enabled) R.string.player_value_on else R.string.player_value_off,
    ),
    DanmakuSettingRow(
      titleRes = R.string.player_settings_danmaku_opacity,
      iconRes = R.drawable.ic_player_subtitles,
      value = "%.1f".format(Locale.US, settings.opacity),
      adjustable = true,
    ),
    DanmakuSettingRow(
      titleRes = R.string.player_settings_danmaku_font_size,
      iconRes = R.drawable.ic_player_subtitles,
      value = settings.fontSize.toString(),
      adjustable = true,
    ),
    DanmakuSettingRow(
      titleRes = R.string.player_settings_danmaku_area,
      iconRes = R.drawable.ic_player_subtitles,
      valueRes = settings.area.areaTextRes(),
      adjustable = true,
    ),
    DanmakuSettingRow(
      titleRes = R.string.player_settings_danmaku_speed,
      iconRes = R.drawable.ic_player_speed,
      value = settings.speed.toString(),
      adjustable = true,
    ),
    DanmakuSettingRow(
      titleRes = R.string.player_settings_danmaku_top,
      iconRes = R.drawable.ic_player_subtitles,
      valueRes = if (settings.allowTop) R.string.player_value_on else R.string.player_value_off,
    ),
    DanmakuSettingRow(
      titleRes = R.string.player_settings_danmaku_bottom,
      iconRes = R.drawable.ic_player_subtitles,
      valueRes = if (settings.allowBottom) R.string.player_value_on else R.string.player_value_off,
    ),
  )
}

private data class DanmakuSettingRow(
  @param:StringRes val titleRes: Int,
  @param:DrawableRes val iconRes: Int,
  val value: String = "",
  @param:StringRes val valueRes: Int? = null,
  val adjustable: Boolean = false,
)

@Composable
private fun SpeedRows(
  focusedIndex: Int,
  playbackSpeed: Float,
) {
  PlayerSpeedOptions.forEachIndexed { index, speed ->
    val selected = speed == playbackSpeed
    SettingsRow(
      iconRes = R.drawable.ic_player_speed,
      title = speed.speedText(),
      value = if (selected) stringResource(R.string.player_value_current) else "",
      focused = focusedIndex == index,
      trailingCheck = selected,
    )
  }
}

@Composable
private fun SettingsRow(
  @DrawableRes iconRes: Int,
  title: String,
  value: String,
  focused: Boolean,
  trailingChevron: Boolean = false,
  trailingCheck: Boolean = false,
  adjustable: Boolean = false,
  onClick: (() -> Unit)? = null,
  onAdjust: ((Int) -> Unit)? = null,
) {
  val shape = RoundedCornerShape(BiliRadius.Card)
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(BiliSizing.PlayerSettingsRowHeight)
        .playerFocusedSurface(shape = shape, focused = focused)
        .optionalTouchClick(onClick)
        .padding(horizontal = BiliSpacing.Lg),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = if (focused) BiliColors.VideoBlack else BiliColors.TextSecondary,
        modifier = Modifier.size(BiliSizing.PlayerSettingsIconSize),
      )
      Spacer(modifier = Modifier.width(BiliSpacing.Md))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          color = if (focused) BiliColors.VideoBlack else BiliColors.TextPrimary,
          fontSize = BiliTypography.PlayerSettingTitle,
          fontWeight = if (focused) FontWeight.Bold else FontWeight.Normal,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (value.isNotBlank() && !adjustable) {
          Text(
            text = value,
            color = if (focused) BiliColors.VideoBlack else BiliColors.TextTertiary,
            fontSize = BiliTypography.PlayerSettingValue,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      if (adjustable && value.isNotBlank()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_player_chevron_left),
            contentDescription = null,
            tint = if (focused) BiliColors.VideoBlack else BiliColors.TextTertiary,
            modifier = Modifier
              .size(BiliSizing.PlayerSettingsChevronSize)
              .optionalTouchClick(onAdjust?.let { adjust -> { adjust(-1) } }),
          )
          Spacer(modifier = Modifier.width(BiliSpacing.Sm))
          Text(
            text = value,
            color = if (focused) BiliColors.VideoBlack else BiliColors.TextTertiary,
            fontSize = BiliTypography.PlayerSettingValue,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.width(BiliSpacing.Sm))
          Icon(
            painter = painterResource(R.drawable.ic_player_chevron_right),
            contentDescription = null,
            tint = if (focused) BiliColors.VideoBlack else BiliColors.TextTertiary,
            modifier = Modifier
              .size(BiliSizing.PlayerSettingsChevronSize)
              .optionalTouchClick(onAdjust?.let { adjust -> { adjust(1) } }),
          )
        }
      }
      when {
        trailingCheck -> Icon(
          painter = painterResource(R.drawable.ic_player_check),
          contentDescription = null,
          tint = if (focused) BiliColors.VideoBlack else BiliColors.TextPrimary,
          modifier = Modifier.size(BiliSizing.PlayerSettingsChevronSize),
        )
        trailingChevron -> Icon(
          painter = painterResource(R.drawable.ic_player_chevron_right),
          contentDescription = null,
          tint = if (focused) BiliColors.VideoBlack else BiliColors.TextTertiary,
          modifier = Modifier.size(BiliSizing.PlayerSettingsChevronSize),
        )
      }
    }
  }
}

private fun Modifier.optionalTouchClick(onClick: (() -> Unit)?): Modifier {
  return if (onClick == null) this else clickable(onClick = onClick)
}

private fun DrawScope.drawRoundBar(
  fraction: Float,
  centerY: Float,
  height: Float,
  radius: Float,
  color: Color,
) {
  drawRoundRect(
    color = color,
    topLeft = Offset(0f, centerY - height / 2f),
    size = Size(size.width * fraction.coerceIn(0f, 1f), height),
    cornerRadius = CornerRadius(radius, radius),
  )
}

private fun DrawScope.drawAirJumpSegments(
  segments: List<AirJumpSegment>,
  durationMs: Long,
  centerY: Float,
  height: Float,
  radius: Float,
) {
  if (durationMs <= 0L || segments.isEmpty()) return
  segments.forEach { segment ->
    val startFraction = progressFraction(segment.startMs, durationMs)
    val endFraction = progressFraction(segment.endMs, durationMs)
    if (endFraction <= startFraction) return@forEach
    val left = (size.width * startFraction).coerceIn(0f, size.width)
    val right = (size.width * endFraction).coerceIn(left, size.width)
    if (right <= left) return@forEach
    val markerWidth = (right - left).coerceAtLeast(BiliSizing.PlayerAirJumpMinWidth.toPx()).coerceAtMost(size.width)
    val markerHeight = height.coerceAtLeast(BiliSizing.PlayerAirJumpMinHeight.toPx())
    drawRoundRect(
      color = BiliColors.AirJumpGreen,
      topLeft = Offset(((left + right - markerWidth) / 2f).coerceIn(0f, size.width - markerWidth), centerY - markerHeight / 2f),
      size = Size(markerWidth, markerHeight),
      cornerRadius = CornerRadius(radius, radius),
    )
  }
}

private fun progressFraction(positionMs: Long, durationMs: Long): Float {
  return if (durationMs > 0L) {
    (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
  } else {
    0f
  }
}

private val PlayerControl.iconRes: Int
  @DrawableRes
  get() = when (this) {
    PlayerControl.PlayPause -> R.drawable.ic_player_play
    PlayerControl.Episodes -> R.drawable.ic_player_playlist
    PlayerControl.Up -> R.drawable.ic_nav_account
    PlayerControl.Related -> R.drawable.ic_player_related
    PlayerControl.Interaction -> R.drawable.ic_action_like
    PlayerControl.Comments -> R.drawable.ic_action_comment
    PlayerControl.Settings -> R.drawable.ic_nav_settings
  }

private val PlayerControl.labelRes: Int
  get() = when (this) {
    PlayerControl.PlayPause -> R.string.player_control_play_pause
    PlayerControl.Episodes -> R.string.player_control_episodes
    PlayerControl.Up -> R.string.player_control_up
    PlayerControl.Related -> R.string.player_control_related
    PlayerControl.Interaction -> R.string.player_control_interaction
    PlayerControl.Comments -> R.string.player_control_comments
    PlayerControl.Settings -> R.string.player_control_settings
  }

private val PlayerTouchAction.iconRes: Int
  @DrawableRes
  get() = when (this) {
    PlayerTouchAction.Episodes -> R.drawable.ic_player_playlist
    PlayerTouchAction.Up -> R.drawable.ic_nav_account
    PlayerTouchAction.Related -> R.drawable.ic_player_related
    PlayerTouchAction.Interaction -> R.drawable.ic_action_like
    PlayerTouchAction.Comments -> R.drawable.ic_action_comment
    PlayerTouchAction.Settings -> R.drawable.ic_nav_settings
  }

private val PlayerTouchAction.labelRes: Int
  @StringRes
  get() = when (this) {
    PlayerTouchAction.Episodes -> R.string.player_control_episodes
    PlayerTouchAction.Up -> R.string.player_control_up
    PlayerTouchAction.Related -> R.string.player_control_related
    PlayerTouchAction.Interaction -> R.string.player_control_interaction
    PlayerTouchAction.Comments -> R.string.player_control_comments
    PlayerTouchAction.Settings -> R.string.player_control_settings
  }

private val PlayerTouchAction.panel: PlayerPanel
  get() = when (this) {
    PlayerTouchAction.Episodes -> PlayerPanel.Episodes
    PlayerTouchAction.Up -> PlayerPanel.UpSpace
    PlayerTouchAction.Related -> PlayerPanel.RelatedVideos
    PlayerTouchAction.Interaction -> PlayerPanel.Interaction
    PlayerTouchAction.Comments -> PlayerPanel.Comments
    PlayerTouchAction.Settings -> PlayerPanel.Main
  }

private fun PlayerTouchAction.isActive(activePanel: PlayerPanel): Boolean {
  return when (this) {
    PlayerTouchAction.Episodes -> activePanel == PlayerPanel.Episodes
    PlayerTouchAction.Up -> activePanel == PlayerPanel.UpSpace
    PlayerTouchAction.Related -> activePanel == PlayerPanel.RelatedVideos
    PlayerTouchAction.Interaction -> activePanel == PlayerPanel.Interaction
    PlayerTouchAction.Comments -> activePanel == PlayerPanel.Comments
    PlayerTouchAction.Settings -> activePanel == PlayerPanel.Main ||
      activePanel == PlayerPanel.Quality ||
      activePanel == PlayerPanel.Danmaku ||
      activePanel == PlayerPanel.Speed
  }
}

private val PlayerPanel.titleRes: Int
  get() = when (this) {
    PlayerPanel.Main -> R.string.player_settings_title
    PlayerPanel.Quality -> R.string.player_settings_quality
    PlayerPanel.Danmaku -> R.string.player_settings_danmaku
    PlayerPanel.Speed -> R.string.player_settings_speed
    PlayerPanel.Rotation -> R.string.player_settings_rotation
    PlayerPanel.Episodes -> R.string.player_panel_episodes
    PlayerPanel.UpSpace -> R.string.player_panel_up_videos
    PlayerPanel.RelatedVideos -> R.string.player_panel_related_videos
    PlayerPanel.Interaction -> R.string.player_control_interaction
    PlayerPanel.Comments -> R.string.player_panel_comments
    PlayerPanel.None -> R.string.player_settings_title
  }

private fun String.withCodecLabel(codec: String): String {
  return if (codec.isBlank()) this else "$this($codec)"
}

private fun PlaybackEpisode.panelTitle(index: Int): String {
  val pageIndex = page.takeIf { it > 0 } ?: index + 1
  return if (title.isBlank()) "P$pageIndex" else "P$pageIndex $title"
}

@Composable
private fun PlaybackRequest.formatPubdate(): String? {
  if (pubdate <= 0L) return null
  val date = Date(pubdate * 1000L)
  return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
}

@Composable
private fun Int.formatCompactCountText(): String {
  return when {
    this >= 100_000_000 -> stringResource(R.string.player_count_yi, this / 100_000_000.0)
    this >= 10_000 -> stringResource(R.string.player_count_wan, this / 10_000.0)
    else -> toString()
  }
}

@Composable
private fun Float.areaText(): String {
  return stringResource(areaTextRes())
}

@StringRes
private fun Float.areaTextRes(): Int {
  return when {
    this >= 1f -> R.string.player_area_full
    this >= 0.75f -> R.string.player_area_three_quarters
    this >= 0.5f -> R.string.player_area_half
    else -> R.string.player_area_quarter
  }
}

@Composable
private fun Float.speedText(): String {
  return when (this) {
    0.5f -> stringResource(R.string.player_speed_050)
    0.75f -> stringResource(R.string.player_speed_075)
    1.0f -> stringResource(R.string.player_speed_100)
    1.25f -> stringResource(R.string.player_speed_125)
    1.5f -> stringResource(R.string.player_speed_150)
    2.0f -> stringResource(R.string.player_speed_200)
    else -> stringResource(R.string.player_speed_value, this)
  }
}

internal fun Long.toPlayerTime(): String {
  val totalSeconds = (this / 1000L).coerceAtLeast(0L)
  val hours = totalSeconds / 3600L
  val minutes = (totalSeconds % 3600L) / 60L
  val seconds = totalSeconds % 60L
  return if (hours > 0L) {
    "%d:%02d:%02d".format(Locale.US, hours, minutes, seconds)
  } else {
    "%02d:%02d".format(Locale.US, minutes, seconds)
  }
}

@Composable
private fun Int.rotationText(): String {
  return stringResource(R.string.player_rotation_degrees, this)
}

internal val PlayerSpeedOptions = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
internal val PlayerRotationOptions = listOf(0, 90, 180, 270)


private const val DanmakuSettingsRowCount = 7
private const val SeekPreviewSpriteScale = 2f
private const val SeekPreviewSpriteMaxWidth = 360f
private const val SeekPreviewSpriteMaxHeight = 220f
