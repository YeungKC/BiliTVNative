package com.kirin.bilitv.ui.common

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/**
 * Gradient scrims baked into a tiny bitmap and stretched with bilinear filtering.
 *
 * On the MT5896 target a full-screen Brush gradient costs ~17 ms of GPU time per frame,
 * while a stretched texture costs ~0, so every large scrim must go through this.
 */
internal data class ScrimStop(val position: Float, val alpha: Float)

internal fun alphaAt(stops: List<ScrimStop>, t: Float): Float {
  if (stops.isEmpty()) return 0f
  if (t <= stops.first().position) return stops.first().alpha
  for (i in 1 until stops.size) {
    val a = stops[i - 1]
    val b = stops[i]
    if (t <= b.position) {
      val span = (b.position - a.position).takeIf { it > 0f } ?: return b.alpha
      return a.alpha + (b.alpha - a.alpha) * ((t - a.position) / span)
    }
  }
  return stops.last().alpha
}

/** Builds the bitmap; horizontal and vertical ramps combine like two stacked translucent layers. */
internal fun buildScrimBitmap(
  color: Color,
  horizontal: List<ScrimStop>,
  vertical: List<ScrimStop>,
  width: Int = ScrimBitmapWidth,
  height: Int = ScrimBitmapHeight,
): ImageBitmap {
  val rgb = color.toArgb() and 0x00FFFFFF
  val pixels = IntArray(width * height)
  for (y in 0 until height) {
    val vy = alphaAt(vertical, (y + 0.5f) / height)
    for (x in 0 until width) {
      val hx = alphaAt(horizontal, (x + 0.5f) / width)
      val alpha = 1f - (1f - hx) * (1f - vy)
      pixels[y * width + x] = ((alpha * 255f).roundToInt().coerceIn(0, 255) shl 24) or rgb
    }
  }
  return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
}

@Composable
internal fun Modifier.bitmapScrim(
  color: Color,
  horizontal: List<ScrimStop> = emptyList(),
  vertical: List<ScrimStop> = emptyList(),
): Modifier {
  val bitmap = remember(color, horizontal, vertical) { buildScrimBitmap(color, horizontal, vertical) }
  return drawBehind {
    drawImage(
      image = bitmap,
      srcOffset = IntOffset.Zero,
      srcSize = IntSize(bitmap.width, bitmap.height),
      dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
      filterQuality = FilterQuality.Low,
    )
  }
}

private const val ScrimBitmapWidth = 96
private const val ScrimBitmapHeight = 54
