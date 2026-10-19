package com.kirin.bilitv.ui.common

import com.kirin.bilitv.ui.theme.BiliMotion
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlin.math.roundToInt

/**
 * Center-cropped cover for grid cards.
 *
 * Coil's AsyncImage costs ~4 ms of composition per card on the target TV, which made each new grid row
 * blow the frame budget. This keeps Coil's loader and caches but only adds one state and one effect:
 * a memory-cache hit draws in the first frame, and a late load only invalidates drawing.
 */
@Composable
internal fun CoverImage(
  request: ImageRequest,
  placeholder: Color,
  modifier: Modifier = Modifier,
) {
  val loader = LocalContext.current.imageLoader
  val memoryKey = request.memoryCacheKey
  var image by remember(request) {
    mutableStateOf(memoryKey?.let { key -> loader.memoryCache?.get(key)?.bitmap?.asImageBitmap() })
  }
  // Cache hits start fully visible; a fresh load fades in. The value is read only while drawing.
  val reveal = remember(request) { Animatable(if (image != null) 1f else 0f) }
  LaunchedEffect(request) {
    if (image != null) return@LaunchedEffect
    val result = loader.execute(request) as? SuccessResult ?: return@LaunchedEffect
    image = (result.drawable as? BitmapDrawable)?.bitmap?.asImageBitmap() ?: return@LaunchedEffect
    reveal.animateTo(1f, tween(BiliMotion.ImageRevealMs, easing = BiliMotion.FocusEasing))
  }
  // Read in the draw lambda so the image arriving redraws this node without recomposing the card.
  Box(modifier.drawBehind {
    val bitmap = image
    val alpha = reveal.value
    if (bitmap == null || alpha < 1f) drawRect(placeholder)
    if (bitmap != null && alpha > 0f) {
      val (srcOffset, srcSize) = centerCrop(bitmap, size.width, size.height)
      drawImage(
        image = bitmap,
        srcOffset = srcOffset,
        srcSize = srcSize,
        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        alpha = alpha,
      )
    }
  })
}

private fun centerCrop(bitmap: ImageBitmap, dstWidth: Float, dstHeight: Float): Pair<IntOffset, IntSize> {
  if (dstWidth <= 0f || dstHeight <= 0f) return IntOffset.Zero to IntSize(bitmap.width, bitmap.height)
  val scale = maxOf(dstWidth / bitmap.width, dstHeight / bitmap.height)
  val width = (dstWidth / scale).roundToInt().coerceIn(1, bitmap.width)
  val height = (dstHeight / scale).roundToInt().coerceIn(1, bitmap.height)
  return IntOffset((bitmap.width - width) / 2, (bitmap.height - height) / 2) to IntSize(width, height)
}

