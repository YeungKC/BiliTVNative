package com.kirin.bilitv.ui.live

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.kirin.bilitv.R
import com.kirin.bilitv.core.model.LivePlaybackInfo
import com.kirin.bilitv.core.model.LiveRoomSummary
import com.kirin.bilitv.core.network.BiliHeaders
import com.kirin.bilitv.core.network.VideoRepository
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.BiliMotion
import com.kirin.bilitv.ui.theme.BiliFocus
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient

private sealed interface LivePlayerState {
  data object Loading : LivePlayerState
  data class Ready(val info: LivePlaybackInfo) : LivePlayerState
  data class Failed(val message: String) : LivePlayerState
}

@Composable
internal fun LivePlayerScreen(
  room: LiveRoomSummary,
  videoRepository: VideoRepository,
  playbackHttpClient: OkHttpClient,
  onBack: () -> Unit,
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var playerState by remember(room.roomId) { mutableStateOf<LivePlayerState>(LivePlayerState.Loading) }
  var preparedInfo by remember(room.roomId) { mutableStateOf<LivePlaybackInfo?>(null) }
  var retryToken by remember(room.roomId) { mutableStateOf(0) }
  var playerIsPlaying by remember(room.roomId) { mutableStateOf(false) }
  var controlsVisible by remember(room.roomId) { mutableStateOf(false) }
  val playerFocusRequester = remember(room.roomId) { FocusRequester() }
  val controlsFocusRequester = remember(room.roomId) { FocusRequester() }
  val retryFocusRequester = remember(room.roomId) { FocusRequester() }
  val player = remember(room.roomId) {
    ExoPlayer.Builder(context).build()
  }

  fun togglePlayback() {
    if (player.isPlaying) {
      player.pause()
    } else {
      player.play()
    }
  }
  BackHandler(
    enabled = playerState !is LivePlayerState.Ready,
    onBack = onBack,
  )


  DisposableEffect(player, lifecycleOwner) {
    var wasPlayingBeforeStop = false
    val listener = object : Player.Listener {
      override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_READY) {
          preparedInfo?.let { info ->
            playerState = LivePlayerState.Ready(info)
          }
        }
      }

      override fun onPlayerError(error: PlaybackException) {
        playerIsPlaying = false
        playerState = LivePlayerState.Failed(error.localizedMessage ?: error.message.orEmpty())
      }

      override fun onIsPlayingChanged(isPlaying: Boolean) {
        playerIsPlaying = isPlaying
      }
    }
    val lifecycleObserver = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_STOP -> {
          wasPlayingBeforeStop = player.isPlaying
          player.pause()
        }
        Lifecycle.Event.ON_START -> {
          if (wasPlayingBeforeStop) {
            player.play()
          }
        }
        else -> Unit
      }
    }
    player.addListener(listener)
    lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
    onDispose {
      player.removeListener(listener)
      lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
      player.release()
    }
  }

  LaunchedEffect(room.roomId, retryToken) {
    playerState = LivePlayerState.Loading
    preparedInfo = null
    playerIsPlaying = false
    controlsVisible = false
    player.stop()
    player.clearMediaItems()
    try {
      val info = videoRepository.getLivePlaybackInfo(room.roomId, room.title)
      preparedInfo = info
      val dataSourceFactory = OkHttpDataSource.Factory(playbackHttpClient)
        .setUserAgent(BiliHeaders.UserAgent)
        .setDefaultRequestProperties(info.headers)
      val streamUrl = info.streamUrls.firstOrNull()
        ?: throw IllegalStateException(context.getString(R.string.player_error_empty_tracks))
      val mediaSource = ProgressiveMediaSource.Factory(
        DefaultDataSource.Factory(context, dataSourceFactory),
      ).createMediaSource(MediaItem.fromUri(streamUrl))
      player.setMediaSource(mediaSource)
      player.prepare()
      player.playWhenReady = true
    } catch (error: kotlinx.coroutines.CancellationException) {
      throw error
    } catch (error: Exception) {
      playerState = LivePlayerState.Failed(error.localizedMessage ?: error.message.orEmpty())
    }
  }

  LaunchedEffect(playerState, controlsVisible) {
    when (playerState) {
      is LivePlayerState.Ready -> {
        withFrameNanos { }
        if (controlsVisible) {
          runCatching { controlsFocusRequester.requestFocus() }
        } else {
          runCatching { playerFocusRequester.requestFocus() }
        }
      }
      is LivePlayerState.Failed -> {
        withFrameNanos { }
        runCatching { retryFocusRequester.requestFocus() }
      }
      LivePlayerState.Loading -> Unit
    }
  }

  LaunchedEffect(playerState, controlsVisible, playerIsPlaying) {
    if (playerState is LivePlayerState.Ready && controlsVisible && playerIsPlaying) {
      delay(BiliMotion.PlayerControlsAutoHideMs)
      if (playerState is LivePlayerState.Ready && controlsVisible && playerIsPlaying) {
        controlsVisible = false
      }
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(BiliColors.VideoBlack)
      .focusable()
      .onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) {
          return@onPreviewKeyEvent false
        }
        if (event.key == Key.Back) {
          onBack()
          return@onPreviewKeyEvent true
        }
        if (playerState !is LivePlayerState.Ready) {
          return@onPreviewKeyEvent false
        }
        when (event.key) {
          Key.Menu -> {
            controlsVisible = !controlsVisible
            true
          }
          Key.DirectionCenter,
          Key.Enter,
          Key.NumPadEnter,
          Key.DirectionLeft,
          Key.DirectionRight,
          Key.DirectionUp,
          Key.DirectionDown -> {
            if (!controlsVisible) {
              controlsVisible = true
              true
            } else {
              false
            }
          }
          else -> false
        }
      },
  ) {
    AndroidView(
      factory = { viewContext ->
        PlayerView(viewContext).apply {
          useController = false
          isFocusable = false
          isFocusableInTouchMode = false
          keepScreenOn = true
          resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
          this.player = player
        }
      },
      update = { view ->
        view.player = player
      },
      modifier = Modifier.fillMaxSize(),
    )
    if (!controlsVisible && playerState is LivePlayerState.Ready) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .focusRequester(playerFocusRequester)
          .focusable()
          .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) {
              return@onPreviewKeyEvent false
            }
            when (event.key) {
              Key.Menu,
              Key.DirectionCenter,
              Key.Enter,
              Key.NumPadEnter,
              Key.DirectionLeft,
              Key.DirectionRight,
              Key.DirectionUp,
              Key.DirectionDown -> {
                controlsVisible = true
                true
              }
              else -> false
            }
          },
      )
    }
    if (controlsVisible && playerState is LivePlayerState.Ready) {
      Box(
        modifier = Modifier
          .align(Alignment.TopStart)
          .fillMaxWidth()
          .height(BiliSizing.PlayerTopGradientHeight)
          .background(BiliColors.OverlayStrong.copy(alpha = BiliFocus.PlaybackHeroScrimAlpha)),
      )
      Row(
        modifier = Modifier
          .align(Alignment.TopStart)
          .fillMaxWidth()
          .padding(
            horizontal = BiliSizing.TvSafeAreaHorizontalPadding,
            vertical = BiliSizing.TvSafeAreaVerticalPadding,
          ),
        horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AsyncImage(
          model = room.anchorFace,
          contentDescription = null,
          modifier = Modifier.size(BiliSizing.AccountAvatarSize),
        )
        Column(
          modifier = Modifier.weight(1f),
        ) {
          androidx.tv.material3.Text(
            text = room.title,
            color = BiliColors.TextPrimary,
            fontSize = BiliTypography.TopNavigationLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          androidx.tv.material3.Text(
            text = room.anchorName,
            color = BiliColors.TextSecondary,
            fontSize = BiliTypography.TopNavigationAccountLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
    when (val state = playerState) {
      LivePlayerState.Loading -> {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
          ) {
            CircularProgressIndicator(color = BiliColors.TextPrimary)
            androidx.tv.material3.Text(
              text = androidx.compose.ui.res.stringResource(R.string.player_loading),
              color = BiliColors.TextPrimary,
              fontSize = BiliTypography.Body,
            )
          }
        }
      }
      is LivePlayerState.Ready -> {
        if (controlsVisible) {
          LiveTvChrome(
            isPlaying = playerIsPlaying,
            controlsFocusRequester = controlsFocusRequester,
            onTogglePlayback = ::togglePlayback,
            onBack = onBack,
          )
        }
      }
      is LivePlayerState.Failed -> {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(BiliColors.OverlayStrong),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
          ) {
            androidx.tv.material3.Text(
              text = androidx.compose.ui.res.stringResource(
                R.string.player_failed_with_message,
                state.message.ifBlank {
                  androidx.compose.ui.res.stringResource(R.string.player_error_empty_tracks)
                },
              ),
              color = BiliColors.TextPrimary,
              fontSize = BiliTypography.Body,
              maxLines = 3,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md)) {
              BiliFocusableSurface(
                modifier = Modifier.focusRequester(retryFocusRequester),
                scaleOnFocus = false,
                shape = RoundedCornerShape(BiliRadius.Card),
                focusedBorderColor = BiliColors.TextPrimary,
                onClick = { retryToken += 1 },
              ) {
                androidx.tv.material3.Text(
                  text = androidx.compose.ui.res.stringResource(R.string.action_retry),
                  color = BiliColors.TextPrimary,
                  fontSize = BiliTypography.Body,
                  modifier = Modifier.padding(
                    horizontal = BiliSpacing.Lg,
                    vertical = BiliSpacing.Sm,
                  ),
                )
              }
              BiliFocusableSurface(
                scaleOnFocus = false,
                shape = RoundedCornerShape(BiliRadius.Card),
                focusedBorderColor = BiliColors.TextPrimary,
                onClick = onBack,
              ) {
                androidx.tv.material3.Text(
                  text = androidx.compose.ui.res.stringResource(R.string.player_control_back),
                  color = BiliColors.TextPrimary,
                  fontSize = BiliTypography.Body,
                  modifier = Modifier.padding(
                    horizontal = BiliSpacing.Lg,
                    vertical = BiliSpacing.Sm,
                  ),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LiveTvChrome(
  isPlaying: Boolean,
  controlsFocusRequester: FocusRequester,
  onTogglePlayback: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier.fillMaxSize()) {
    Box(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .height(BiliSizing.PlayerBottomGradientHeight)
        .background(BiliColors.OverlayStrong.copy(alpha = BiliFocus.PlaybackHeroScrimAlpha)),
    )
    Row(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(
          start = BiliSizing.TvSafeAreaHorizontalPadding,
          end = BiliSizing.TvSafeAreaHorizontalPadding,
          bottom = BiliSizing.TvSafeAreaVerticalPadding,
        ),
      horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Lg),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      LivePlayerControlButton(
        iconRes = if (isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play,
        label = stringResource(R.string.player_control_play_pause),
        modifier = Modifier.focusRequester(controlsFocusRequester),
        onClick = onTogglePlayback,
      )
      LivePlayerControlButton(
        iconRes = R.drawable.ic_player_chevron_left,
        label = stringResource(R.string.player_control_back),
        onClick = onBack,
      )
    }
  }
}

@Composable
private fun LivePlayerControlButton(
  iconRes: Int,
  label: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  BiliFocusableSurface(
    modifier = modifier
      .width(BiliSizing.PlayerControlButtonWidth)
      .height(BiliSizing.PlayerControlIconButtonSize)
      .onPreviewKeyEvent { event ->
        if (
          event.key != Key.Enter &&
          event.key != Key.NumPadEnter &&
          event.key != Key.DirectionCenter
        ) {
          return@onPreviewKeyEvent false
        }
        when (event.type) {
          KeyEventType.KeyDown -> {
            onClick()
            true
          }
          KeyEventType.KeyUp -> true
          else -> false
        }
      },
    scaleOnFocus = false,
    shadowOnFocus = false,
    shape = RoundedCornerShape(BiliRadius.None),
    focusedBorderColor = BiliColors.TextPrimary,
    restingBorderColor = BiliColors.Transparent,
    focusedBackgroundColor = BiliColors.PlayerPanelFocused,
    restingBackgroundColor = BiliColors.Transparent,
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = BiliSpacing.Sm),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = label,
        tint = BiliColors.TextPrimary,
        modifier = Modifier.size(BiliSizing.NavIconSize),
      )
      androidx.tv.material3.Text(
        text = label,
        color = BiliColors.TextPrimary,
        fontSize = BiliTypography.BodySmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = BiliSpacing.Xs),
      )
    }
  }
}
