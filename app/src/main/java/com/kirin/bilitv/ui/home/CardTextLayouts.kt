package com.kirin.bilitv.ui.home

import com.kirin.bilitv.core.model.durationText
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliColors
import androidx.compose.ui.layout.layout
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.layout.Spacer
import android.util.LruCache
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.ui.i18n.LocalChineseTextConverter
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Card title/meta layouts, keyed by text and width.
 *
 * Laying out CJK text costs ~1.7 ms per paragraph on the target TV, i.e. ~13 ms per grid row. The card text
 * area has a fixed height, so layouts can be built off the main thread ahead of time and only drawn here.
 */
internal object CardTextLayoutCache {
  private val cache = LruCache<String, TextLayoutResult>(CacheEntries)

  /** Width of the last drawn card text area; background precompute waits for the first real value. */
  val widthPx = mutableIntStateOf(0)

  fun key(kind: Char, text: String, widthPx: Int): String = "$kind$widthPx|$text"

  fun get(key: String): TextLayoutResult? = cache.get(key)

  fun put(key: String, layout: TextLayoutResult) {
    cache.put(key, layout)
  }

  private const val CacheEntries = 600
}

internal val CardTitleStyle = TextStyle(
  fontSize = BiliTypography.CardTitle,
  lineHeight = BiliTypography.CardTitleLineHeight,
  fontWeight = FontWeight.Medium,
)
internal val CardMetaStyle = TextStyle(
  fontSize = BiliTypography.CardMeta,
  lineHeight = BiliTypography.CardMetaLineHeight,
)
internal val CardBadgeStyle = TextStyle(
  color = BiliColors.TextPrimary,
  fontSize = BiliTypography.CardBadge,
  lineHeight = BiliTypography.CardBadgeLineHeight,
  fontWeight = FontWeight.SemiBold,
)

private fun TextMeasurer.cardBadge(text: String): TextLayoutResult = measure(text, CardBadgeStyle, maxLines = 1)

private fun TextMeasurer.cachedBadge(text: String): TextLayoutResult {
  val key = CardTextLayoutCache.key('b', text, 0)
  return CardTextLayoutCache.get(key) ?: cardBadge(text).also { CardTextLayoutCache.put(key, it) }
}

/** Duration/status pill sized from a cached text layout, so it adds no text node or text measure. */
@Composable
internal fun CardBadge(text: String, background: Color, modifier: Modifier = Modifier) {
  val fontFamilyResolver = LocalFontFamilyResolver.current
  val density = LocalDensity.current
  val measurer = remember(fontFamilyResolver, density) { TextMeasurer(fontFamilyResolver, density, LayoutDirection.Ltr, 0) }
  Spacer(
    modifier
      .semantics { this.text = AnnotatedString(text) }
      .layout { measurable, constraints ->
        val layout = measurer.cachedBadge(text)
        val width = (layout.size.width + (BiliSpacing.Sm - BiliSpacing.Xxs).roundToPx() * 2).coerceAtMost(constraints.maxWidth)
        val height = BiliSizing.VideoBadgeMinHeight.roundToPx()
        val placeable = measurable.measure(Constraints.fixed(width, height))
        layout(width, height) { placeable.place(0, 0) }
      }
      .drawWithCache {
        val layout = measurer.cachedBadge(text)
        val radius = CornerRadius(BiliRadius.Badge.toPx())
        val origin = Offset((size.width - layout.size.width) / 2f, (size.height - layout.size.height) / 2f)
        onDrawBehind {
          drawRoundRect(background, cornerRadius = radius)
          drawText(layout, topLeft = origin)
        }
      },
  )
}

private fun TextMeasurer.cardTitle(text: String, widthPx: Int): TextLayoutResult =
  measure(text, CardTitleStyle, TextOverflow.Ellipsis, maxLines = 2, constraints = Constraints(maxWidth = widthPx))

private fun TextMeasurer.cardMeta(text: String, widthPx: Int): TextLayoutResult =
  measure(text, CardMetaStyle, TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = widthPx))

/** Builds the card text layouts for [videos] on a background thread once the card width is known. */
@Composable
internal fun PrecomputeCardTexts(videos: List<VideoSummary>, mode: VideoCardMode) {
  val fontFamilyResolver = LocalFontFamilyResolver.current
  val density = LocalDensity.current
  val converter = LocalChineseTextConverter.current
  val strings = videoCardStrings()
  LaunchedEffect(videos, mode, converter, strings, fontFamilyResolver, density) {
    val width = snapshotFlow { CardTextLayoutCache.widthPx.intValue }.first { it > 0 }
    withContext(Dispatchers.Default) {
      val measurer = TextMeasurer(fontFamilyResolver, density, LayoutDirection.Ltr, 0)
      for (video in videos) {
        ensureActive()
        val title = converter.convert(video.title)
        val titleKey = CardTextLayoutCache.key('t', title, width)
        if (CardTextLayoutCache.get(titleKey) == null) CardTextLayoutCache.put(titleKey, measurer.cardTitle(title, width))
        val meta = video.cardMeta(mode, strings, converter::convert)
        val metaKey = CardTextLayoutCache.key('m', meta, width)
        if (CardTextLayoutCache.get(metaKey) == null) CardTextLayoutCache.put(metaKey, measurer.cardMeta(meta, width))
        if (video.duration > 0 && !video.isLive) measurer.cachedBadge(video.durationText())
      }
    }
  }
}
