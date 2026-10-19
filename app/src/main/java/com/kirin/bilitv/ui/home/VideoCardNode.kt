package com.kirin.bilitv.ui.home

import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.invalidateMeasurement
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.BiliMotion
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Everything a card shows, resolved once per video during composition. */
internal data class VideoCardContent(
  val title: String,
  val meta: String,
  /** Bottom-right label: duration, or watch status in history mode. */
  val cornerLabel: String,
  val cornerAccent: Boolean,
  /** Bottom-left label, e.g. "已看至 P3". */
  val leadingLabel: String,
  /** Top-right label (番剧, 正在播放…). */
  val badge: String,
  val badgeAccent: Boolean,
  /** History progress in 0..1, or null for no bar. */
  val progress: Float?,
)

internal data class VideoCardColors(
  val placeholder: Color,
  val ring: Color,
  val title: Color,
  val titleResting: Color,
  val meta: Color,
  val accent: Color,
  val labelPlate: Color,
)

/**
 * The whole video card as one layout node: cover, focus ring and scale, badges, history bar, title and
 * meta are drawn here and the cover loads in the node's own coroutine.
 *
 * Built from ~15 composables a card cost ~3 ms to compose on the target TV, so every new grid row and
 * every page switch dropped frames; this keeps composition to a single node per card.
 */
internal fun Modifier.videoCard(
  content: VideoCardContent,
  request: ImageRequest,
  colors: VideoCardColors,
  motion: Boolean,
  onFocused: () -> Unit,
  selected: Boolean? = null,
): Modifier = this then VideoCardElement(content, request, colors, motion, onFocused, selected)

private data class VideoCardElement(
  val content: VideoCardContent,
  val request: ImageRequest,
  val colors: VideoCardColors,
  val motion: Boolean,
  val onFocused: () -> Unit,
  val selected: Boolean?,
) : ModifierNodeElement<VideoCardNode>() {
  override fun create() = VideoCardNode(content, request, colors, motion, onFocused, selected)

  override fun update(node: VideoCardNode) {
    node.update(content, request, colors, motion, onFocused, selected)
  }

  // onFocused is a fresh lambda on most recompositions; it must not count as a content change.
  override fun equals(other: Any?): Boolean = other is VideoCardElement && other.content == content &&
    other.request == request && other.colors == colors && other.motion == motion && other.selected == selected

  override fun hashCode(): Int = ((content.hashCode() * 31 + request.hashCode()) * 31 + colors.hashCode()) * 31 + motion.hashCode() + selected.hashCode()
}

private class VideoCardNode(
  var content: VideoCardContent,
  var request: ImageRequest,
  var colors: VideoCardColors,
  var motion: Boolean,
  var onFocused: () -> Unit,
  /** Focus look driven by the caller (lists whose focus a key handler owns); null follows real focus. */
  var selected: Boolean?,
) : Modifier.Node(), LayoutModifierNode, DrawModifierNode, FocusEventModifierNode,
  CompositionLocalConsumerModifierNode {

  private var focused = false
  private val focusProgress = Animatable(0f)
  private val reveal = Animatable(0f)
  private var image: ImageBitmap? = null
  private var loadJob: Job? = null
  private var measurer: TextMeasurer? = null
  private var titleLayout: TextLayoutResult? = null
  private var metaLayout: TextLayoutResult? = null
  private var cornerLayout: TextLayoutResult? = null
  private var leadingLayout: TextLayoutResult? = null
  private var badgeLayout: TextLayoutResult? = null
  private var coverPath = Path()
  private var coverPathSize = Size.Zero

  // update() invalidates only what actually changed (a focus-callback swap must not re-measure).
  override val shouldAutoInvalidate: Boolean get() = false

  fun update(
    content: VideoCardContent,
    request: ImageRequest,
    colors: VideoCardColors,
    motion: Boolean,
    onFocused: () -> Unit,
    selected: Boolean?,
  ) {
    this.onFocused = onFocused
    this.selected = selected
    val contentChanged = content != this.content
    val requestChanged = request != this.request
    this.content = content
    this.colors = colors
    this.motion = motion
    if (requestChanged) {
      this.request = request
      if (isAttached) loadCover()
    }
    if (contentChanged) {
      titleLayout = null
      invalidateMeasurement()
    }
    invalidateDraw()
    if (isAttached) selected?.let(::setFocused)
  }

  override fun onAttach() {
    loadCover()
    selected?.let(::setFocused)
  }

  override fun onDetach() {
    loadJob?.cancel()
    loadJob = null
  }

  private fun loadCover() {
    loadJob?.cancel()
    val loader = currentValueOf(LocalContext).imageLoader
    val cached = request.memoryCacheKey?.let { key -> loader.memoryCache?.get(key)?.bitmap }
    if (cached != null) {
      // Cache hits draw in the first frame, fully visible.
      image = cached.asImageBitmap()
      loadJob = coroutineScope.launch { reveal.snapTo(1f) }
      invalidateDraw()
      return
    }
    image = null
    loadJob = coroutineScope.launch {
      reveal.snapTo(0f)
      val result = loader.execute(request) as? SuccessResult ?: return@launch
      image = (result.drawable as? BitmapDrawable)?.bitmap?.asImageBitmap() ?: return@launch
      reveal.animateTo(1f, tween(BiliMotion.ImageRevealMs, easing = BiliMotion.FocusEasing)) { invalidateDraw() }
      invalidateDraw()
    }
  }

  override fun onFocusEvent(focusState: FocusState) {
    if (selected == null) setFocused(focusState.isFocused)
  }

  private fun setFocused(now: Boolean) {
    if (now == focused) return
    focused = now
    if (now) onFocused()
    // The focused card is placed above its neighbours so the scaled cover and ring overlap them.
    invalidatePlacement()
    coroutineScope.launch {
      val target = if (now) 1f else 0f
      if (motion) {
        focusProgress.animateTo(target, spring(dampingRatio = 1f, stiffness = BiliMotion.CardFocusStiffness)) { invalidateDraw() }
      } else {
        focusProgress.snapTo(target)
      }
      invalidateDraw()
    }
  }

  override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
    val width = constraints.maxWidth.takeIf { it != Constraints.Infinity } ?: constraints.minWidth
    val coverHeight = (width / BiliSizing.VideoThumbnailAspectRatio).roundToInt()
    val height = coverHeight + BiliSizing.VideoTextHeight.roundToPx()
    val textWidth = (width - BiliSpacing.Xxs.roundToPx() * 2).coerceAtLeast(1)
    if (titleLayout == null || titleLayout?.layoutInput?.constraints?.maxWidth != textWidth) layoutTexts(textWidth)
    // Published for the background precompute only. Reading it here unobserved matters: cards of another
    // width on the same screen would otherwise remeasure each other forever.
    Snapshot.withoutReadObservation {
      if (CardTextLayoutCache.widthPx.intValue != textWidth) CardTextLayoutCache.widthPx.intValue = textWidth
    }
    val placeable = measurable.measure(Constraints.fixed(width, height))
    return layout(width, height) {
      placeable.place(0, 0, zIndex = if (focused) BiliFocus.FocusedZIndex else 0f)
    }
  }

  private fun layoutTexts(textWidth: Int) {
    val measurer = measurer ?: TextMeasurer(
      currentValueOf(LocalFontFamilyResolver), currentValueOf(LocalDensity), LayoutDirection.Ltr, 0,
    ).also { measurer = it }
    // Shared with the background precompute (CardTextLayouts.kt), so scrolled-in rows usually hit the cache.
    val titleKey = CardTextLayoutCache.key('t', content.title, textWidth)
    titleLayout = CardTextLayoutCache.get(titleKey) ?: measurer.measure(
      content.title, CardTitleStyle, TextOverflow.Ellipsis, maxLines = 2, constraints = Constraints(maxWidth = textWidth),
    ).also { CardTextLayoutCache.put(titleKey, it) }
    val metaKey = CardTextLayoutCache.key('m', content.meta, textWidth)
    metaLayout = CardTextLayoutCache.get(metaKey) ?: measurer.measure(
      content.meta, CardMetaStyle, TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = textWidth),
    ).also { CardTextLayoutCache.put(metaKey, it) }
    cornerLayout = content.cornerLabel.takeIf(String::isNotBlank)?.let(::labelLayout)
    leadingLayout = content.leadingLabel.takeIf(String::isNotBlank)?.let(::labelLayout)
    badgeLayout = content.badge.takeIf(String::isNotBlank)?.let(::labelLayout)
  }

  private fun labelLayout(text: String): TextLayoutResult {
    val key = CardTextLayoutCache.key('b', text, 0)
    return CardTextLayoutCache.get(key) ?: measurer!!.measure(text, CardLabelStyle, maxLines = 1)
      .also { CardTextLayoutCache.put(key, it) }
  }

  override fun ContentDrawScope.draw() {
    val coverHeight = size.width / BiliSizing.VideoThumbnailAspectRatio
    val coverSize = Size(size.width, coverHeight)
    val radius = BiliRadius.Card.toPx()
    val p = focusProgress.value
    val scale = 1f + (BiliFocus.CardScale - 1f) * p
    val lift = BiliFocus.CardLift.toPx() * p
    withTransform({
      translate(top = -lift)
      scale(scale, scale, pivot = Offset(size.width / 2f, coverHeight / 2f))
    }) {
      if (coverPathSize != coverSize) {
        coverPath = Path().apply { addRoundRect(RoundRect(0f, 0f, coverSize.width, coverSize.height, CornerRadius(radius))) }
        coverPathSize = coverSize
      }
      clipPath(coverPath) {
        val bitmap = image
        val alpha = reveal.value
        if (bitmap == null || alpha < 1f) drawRect(colors.placeholder, size = coverSize)
        if (bitmap != null && alpha > 0f) {
          val (srcOffset, srcSize) = centerCrop(bitmap, coverSize.width, coverSize.height)
          drawImage(bitmap, srcOffset, srcSize, dstSize = IntSize(coverSize.width.roundToInt(), coverSize.height.roundToInt()), alpha = alpha)
        }
        content.progress?.let { ratio ->
          val barHeight = BiliSizing.VideoProgressBarHeight.toPx()
          drawRect(BiliColors.ProgressTrack, Offset(0f, coverHeight - barHeight), Size(coverSize.width, barHeight))
          drawRect(colors.accent, Offset(0f, coverHeight - barHeight), Size(coverSize.width * ratio, barHeight))
        }
      }
      val inset = BiliSpacing.Sm.toPx()
      val bottom = coverHeight - inset - (if (content.progress != null) BiliSizing.VideoProgressBarHeight.toPx() else 0f)
      cornerLayout?.let { drawLabel(it, Offset(coverSize.width - inset, bottom), alignEnd = true, alignBottom = true, accent = content.cornerAccent) }
      leadingLayout?.let { drawLabel(it, Offset(inset, bottom), alignEnd = false, alignBottom = true, accent = false) }
      badgeLayout?.let { drawLabel(it, Offset(coverSize.width - inset, inset), alignEnd = true, alignBottom = false, accent = content.badgeAccent) }
      if (p > 0f) {
        val stroke = BiliFocus.VideoCardFocusedBorderWidth.toPx()
        drawRoundRect(
          color = colors.ring.copy(alpha = p),
          topLeft = Offset(stroke / 2f, stroke / 2f),
          size = Size(coverSize.width - stroke, coverSize.height - stroke),
          cornerRadius = CornerRadius(radius - stroke / 2f),
          style = Stroke(stroke),
        )
      }
    }
    val textLeft = BiliSpacing.Xxs.toPx()
    val textTop = coverHeight + BiliSpacing.Md.toPx()
    titleLayout?.let { drawText(it, color = if (p > 0.5f) colors.title else colors.titleResting, topLeft = Offset(textLeft, textTop)) }
    metaLayout?.let { meta ->
      val titleHeight = titleLayout?.size?.height ?: 0
      drawText(meta, color = colors.meta, topLeft = Offset(textLeft, textTop + titleHeight + BiliSpacing.Xs.toPx()))
    }
  }

  private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLabel(layout: TextLayoutResult, anchor: Offset, alignEnd: Boolean, alignBottom: Boolean, accent: Boolean) {
    val padH = BiliSpacing.Sm.toPx() - BiliSpacing.Xxs.toPx()
    val plateH = BiliSizing.VideoBadgeMinHeight.toPx()
    val plateW = layout.size.width + padH * 2
    val left = if (alignEnd) anchor.x - plateW else anchor.x
    val top = if (alignBottom) anchor.y - plateH else anchor.y
    drawRoundRect(if (accent) colors.accent else colors.labelPlate, Offset(left, top), Size(plateW, plateH), CornerRadius(BiliRadius.Badge.toPx()))
    drawText(layout, color = BiliColors.TextPrimary, topLeft = Offset(left + padH, top + (plateH - layout.size.height) / 2f))
  }
}

private val CardLabelStyle = TextStyle(
  fontSize = BiliTypography.CardBadge,
  lineHeight = BiliTypography.CardBadgeLineHeight,
  fontWeight = FontWeight.SemiBold,
)

private fun centerCrop(bitmap: ImageBitmap, dstWidth: Float, dstHeight: Float): Pair<IntOffset, IntSize> {
  if (dstWidth <= 0f || dstHeight <= 0f) return IntOffset.Zero to IntSize(bitmap.width, bitmap.height)
  val scale = maxOf(dstWidth / bitmap.width, dstHeight / bitmap.height)
  val width = (dstWidth / scale).roundToInt().coerceIn(1, bitmap.width)
  val height = (dstHeight / scale).roundToInt().coerceIn(1, bitmap.height)
  return IntOffset((bitmap.width - width) / 2, (bitmap.height - height) / 2) to IntSize(width, height)
}
