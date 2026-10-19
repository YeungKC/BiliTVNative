package com.kirin.bilitv.ui.focus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import com.kirin.bilitv.ui.input.InteractionMode
import com.kirin.bilitv.ui.input.LocalInteractionMode
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.BiliMotion
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.LocalHomeColors

/**
 * The shared focusable plate (buttons, rail items, settings rows, comment cards…).
 *
 * Focus changes never recompose it: the focus flag is read only by the animation, the layer, the
 * placement and the draw lambdas. Content on the light focus fill is recoloured to the focus ink in
 * the draw phase ([tintContentOnFocus]) instead of swapping colour locals, which recomposed both the
 * old and the new focused item (~4 ms each) on every D-pad step on the target TV.
 */
@Composable
fun BiliFocusableSurface(
  modifier: Modifier = Modifier,
  scaleOnFocus: Boolean = true,
  shadowOnFocus: Boolean = true,
  shape: Shape = RoundedCornerShape(BiliRadius.Card),
  focusedScale: Float = BiliFocus.CardScale,
  focusedBorderColor: Color? = null,
  restingBorderColor: Color? = null,
  focusedBorderWidth: Dp = BiliFocus.BorderWidth,
  restingBorderWidth: Dp = BiliFocus.RestingBorderWidth,
  focusedShadowColor: Color? = null,
  focusedShadowElevation: Dp = BiliFocus.ShadowElevation,
  focusedLift: Dp = BiliFocus.RestingLift,
  focusedBackgroundColor: Color? = null,
  restingBackgroundColor: Color? = null,
  /** Recolour the content to the focus ink on the light fill; off for content with images. */
  tintContentOnFocus: Boolean = true,
  onClick: () -> Unit = {},
  onFocused: () -> Unit = {},
  onFocusChanged: (Boolean) -> Unit = {},
  content: @Composable () -> Unit,
) {
  val performancePolicy = LocalBiliPerformancePolicy.current
  val focusVisualsEnabled = LocalInteractionMode.current == InteractionMode.Tv
  val homeColors = LocalHomeColors.current
  val focused = remember { mutableStateOf(false) }
  val progress = remember { Animatable(0f) }
  val motion = performancePolicy.motionEnabled
  LaunchedEffect(progress, motion, focusVisualsEnabled) {
    snapshotFlow { focused.value }.collect { isFocused ->
      val target = if (isFocused && focusVisualsEnabled) 1f else 0f
      if (motion) {
        progress.animateTo(target, spring(dampingRatio = 1f, stiffness = BiliMotion.CardFocusStiffness))
      } else {
        progress.snapTo(target)
      }
    }
  }
  val focusShadowEnabled = focusVisualsEnabled && performancePolicy.focusShadowEnabled && shadowOnFocus
  val focusedFill = focusedBackgroundColor ?: homeColors.cardFocusedSurface
  val restingFill = restingBackgroundColor ?: homeColors.cardSurface
  val focusedBorder = focusedBorderColor ?: homeColors.cardFocusedSurface
  val restingBorder = restingBorderColor ?: homeColors.glassBorder
  val scaleDelta = if (scaleOnFocus && motion) focusedScale - 1f else 0f
  val shadowColor = focusedShadowColor ?: BiliColors.VideoBlack.copy(alpha = BiliFocus.ShadowAlpha)
  val inkContent = tintContentOnFocus && focusedFill == homeColors.cardFocusedSurface
  val ink = homeColors.focusedText
  val latestOnFocused = rememberUpdatedState(onFocused)
  val latestOnFocusChanged = rememberUpdatedState(onFocusChanged)

  Box(
    modifier = modifier
      // The focused plate is placed above its neighbours (placement-only invalidation).
      .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
          placeable.place(0, 0, zIndex = if (focused.value) BiliFocus.FocusedZIndex else 0f)
        }
      }
      .graphicsLayer {
        val p = progress.value
        val scale = 1f + scaleDelta * p
        scaleX = scale
        scaleY = scale
        translationY = -focusedLift.toPx() * p
        if (focusShadowEnabled && p > 0f) {
          shadowElevation = focusedShadowElevation.toPx() * p
          this.shape = shape
          ambientShadowColor = shadowColor
          spotShadowColor = shadowColor
        }
        clip = false
      }
      .drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val restingStroke = restingBorderWidth.toPx()
        val focusedStroke = focusedBorderWidth.toPx()
        onDrawBehind {
          val p = progress.value
          val fill = lerp(restingFill, focusedFill, p)
          if (fill.alpha > 0f) drawOutline(outline, fill)
          val stroke = restingStroke + (focusedStroke - restingStroke) * p
          val border = lerp(restingBorder, focusedBorder, p)
          if (stroke > 0f && border.alpha > 0f) drawOutline(outline, border, style = Stroke(stroke))
        }
      }
      .onFocusChanged { focusState ->
        val nextFocused = focusState.isFocused || focusState.hasFocus
        if (focused.value != nextFocused) {
          focused.value = nextFocused
          latestOnFocusChanged.value(nextFocused)
        }
        if (focusState.isFocused) {
          latestOnFocused.value()
        }
      }
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick,
      ),
  ) {
    val focusInk = remember(progress, ink) { FocusInk({ progress.value }, ink) }
    Box(
      modifier = Modifier
        .clip(shape)
        .then(if (inkContent) Modifier.focusInk(focusInk.progress, ink) else Modifier),
    ) {
      // With images inside (tintContentOnFocus = false), text parts opt in via Modifier.inkOnFocus().
      CompositionLocalProvider(LocalFocusInk provides focusInk.takeIf { !inkContent }, content = content)
    }
  }
}

/**
 * Blends drawn content toward [ink] by [progress] (SrcAtop keeps the content's own alpha), so light
 * text and icons read dark on the focus fill without recomposing them. Offscreen only while focused.
 */
internal fun Modifier.focusInk(progress: () -> Float, ink: Color): Modifier = this
  .graphicsLayer {
    compositingStrategy = if (progress() > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
  }
  .drawWithContent {
    drawContent()
    val p = progress()
    if (p > 0f) drawRect(ink.copy(alpha = p), blendMode = BlendMode.SrcAtop)
  }

internal class FocusInk(val progress: () -> Float, val ink: Color)

internal val LocalFocusInk = staticCompositionLocalOf<FocusInk?> { null }

/** Text inside a non-tinted surface (e.g. next to an avatar) still reads dark on the focus fill. */
@Composable
internal fun Modifier.inkOnFocus(): Modifier {
  val focusInk = LocalFocusInk.current ?: return this
  return focusInk(focusInk.progress, focusInk.ink)
}
