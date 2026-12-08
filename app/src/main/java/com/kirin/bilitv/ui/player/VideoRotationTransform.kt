package com.kirin.bilitv.ui.player

import android.content.Context
import android.graphics.Color
import android.graphics.Matrix
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

internal data class VideoRotationTransform(
  val scaleX: Float,
  val scaleY: Float,
  val rotationDegrees: Int,
)

internal fun normalizeRotationDegrees(rotationDegrees: Int): Int {
  return ((rotationDegrees % 360) + 360) % 360
}

internal fun computeVideoRotationTransform(
  viewWidth: Int,
  viewHeight: Int,
  videoWidth: Int,
  videoHeight: Int,
  pixelWidthHeightRatio: Float = 1f,
  rotationDegrees: Int,
): VideoRotationTransform? {
  if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) {
    return null
  }
  val safePar = if (pixelWidthHeightRatio.isFinite() && pixelWidthHeightRatio > 0f) {
    pixelWidthHeightRatio
  } else {
    1f
  }
  val srcWidth = videoWidth * safePar
  val srcHeight = videoHeight.toFloat()
  val normalized = normalizeRotationDegrees(rotationDegrees)
  val swapAxes = normalized == 90 || normalized == 270
  val rotatedWidth = if (swapAxes) srcHeight else srcWidth
  val rotatedHeight = if (swapAxes) srcWidth else srcHeight
  val fitScale = minOf(viewWidth / rotatedWidth, viewHeight / rotatedHeight)
  return VideoRotationTransform(
    scaleX = (srcWidth * fitScale) / viewWidth,
    scaleY = (srcHeight * fitScale) / viewHeight,
    rotationDegrees = normalized,
  )
}

/**
 * Keeps the default zero-copy SurfaceView path at 0 degrees and switches to a TextureView only
 * when the user requests a non-zero rotation (SurfaceView cannot be rotated by View transforms).
 */
internal class PlayerVideoSurfaceHost(context: Context) : FrameLayout(context) {
  val playerView: PlayerView = PlayerView(context).apply {
    useController = false
    keepScreenOn = true
    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
    setShutterBackgroundColor(Color.BLACK)
  }

  private var boundPlayer: Player? = null
  private var textureView: TextureView? = null
  private var rotationDegrees: Int = 0
  private var videoWidth: Int = 0
  private var videoHeight: Int = 0
  private var pixelWidthHeightRatio: Float = 1f
  private val transformMatrix = Matrix()

  init {
    setBackgroundColor(Color.BLACK)
    keepScreenOn = true
    addView(
      playerView,
      LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
    )
  }

  fun bind(player: Player, rotationDegrees: Int) {
    val normalized = normalizeRotationDegrees(rotationDegrees)
    val playerChanged = boundPlayer !== player
    val rotationChanged = this.rotationDegrees != normalized
    boundPlayer = player
    this.rotationDegrees = normalized
    keepScreenOn = true
    playerView.keepScreenOn = true

    if (videoWidth <= 0 || videoHeight <= 0 || playerChanged) {
      captureVideoSize(player.videoSize)
    }

    if (normalized == 0) {
      val currentTexture = textureView
      if (currentTexture != null) {
        player.clearVideoTextureView(currentTexture)
        removeView(currentTexture)
        textureView = null
      }
      if (playerView.visibility != View.VISIBLE) {
        playerView.visibility = View.VISIBLE
      }
      if (playerView.player !== player) {
        playerView.player = player
      }
    } else {
      if (playerView.player != null) {
        playerView.player = null
      }
      if (playerView.visibility != View.GONE) {
        playerView.visibility = View.GONE
      }
      val currentTexture = textureView ?: createTextureView().also { created ->
        textureView = created
        addView(created, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        player.setVideoTextureView(created)
      }
      if (playerChanged) {
        player.setVideoTextureView(currentTexture)
      }
      if (rotationChanged || playerChanged || currentTexture.width > 0) {
        applyTransform(currentTexture)
      }
    }
  }

  fun updateVideoSize(videoSize: VideoSize) {
    if (!captureVideoSize(videoSize)) return
    textureView?.let(::applyTransform)
  }

  fun release() {
    val player = boundPlayer
    val currentTexture = textureView
    if (currentTexture != null) {
      player?.clearVideoTextureView(currentTexture)
      removeView(currentTexture)
      textureView = null
    }
    playerView.player = null
    boundPlayer = null
  }

  private fun captureVideoSize(videoSize: VideoSize): Boolean {
    if (videoSize.width <= 0 || videoSize.height <= 0) return false
    videoWidth = videoSize.width
    videoHeight = videoSize.height
    pixelWidthHeightRatio = videoSize.pixelWidthHeightRatio
    return true
  }

  private fun createTextureView(): TextureView {
    return TextureView(context).apply {
      isOpaque = true
      keepScreenOn = true
      addOnLayoutChangeListener { view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
        if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
          applyTransform(view as TextureView)
        }
      }
    }
  }

  private fun applyTransform(view: TextureView) {
    val transform = computeVideoRotationTransform(
      viewWidth = view.width,
      viewHeight = view.height,
      videoWidth = videoWidth,
      videoHeight = videoHeight,
      pixelWidthHeightRatio = pixelWidthHeightRatio,
      rotationDegrees = rotationDegrees,
    ) ?: return
    val cx = view.width / 2f
    val cy = view.height / 2f
    transformMatrix.reset()
    transformMatrix.setScale(transform.scaleX, transform.scaleY, cx, cy)
    transformMatrix.postRotate(transform.rotationDegrees.toFloat(), cx, cy)
    view.setTransform(transformMatrix)
    view.invalidate()
  }
}
