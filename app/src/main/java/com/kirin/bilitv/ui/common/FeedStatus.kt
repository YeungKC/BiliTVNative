package com.kirin.bilitv.ui.common

import kotlin.math.roundToInt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import com.kirin.bilitv.ui.theme.BiliMotion
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.kirin.bilitv.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.input.InputMode
import com.kirin.bilitv.ui.input.LocalInteractionProfile
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSkeleton
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.LocalHomeColors

@Composable
fun FeedStatusScreen(
  message: String,
  actionLabel: String? = null,
  onAction: () -> Unit = {},
  actionFocusRequester: FocusRequester? = null,
) {
  val isTv = LocalInteractionProfile.current.inputMode == InputMode.Remote
  val homeColors = LocalHomeColors.current
  val horizontalPadding = if (isTv) {
    BiliSizing.TvSafeAreaHorizontalPadding
  } else {
    BiliSizing.ContentPadding
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = horizontalPadding),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = message,
      color = homeColors.textSecondary,
      fontSize = BiliTypography.Body,
      textAlign = TextAlign.Center,
    )
    if (actionLabel != null) {
      BiliFocusableSurface(
        scaleOnFocus = false,
        shadowOnFocus = false,
        shape = RoundedCornerShape(BiliRadius.None),
        focusedBorderColor = homeColors.accent,
        restingBorderColor = BiliColors.Transparent,
        restingBorderWidth = BiliFocus.NoBorderWidth,
        focusedBackgroundColor = homeColors.accent.copy(alpha = BiliFocus.CinematicFocusedBackgroundAlpha),
        restingBackgroundColor = BiliColors.Transparent,
        onClick = onAction,
        modifier = Modifier
          .then(
            if (actionFocusRequester != null) {
              Modifier.focusRequester(actionFocusRequester)
            } else {
              Modifier
            },
          )
          .padding(top = BiliSpacing.Lg),
      ) {
        Text(
          text = actionLabel,
          color = homeColors.accent,
          fontSize = BiliTypography.BodySmall,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = BiliSpacing.Lg, vertical = BiliSpacing.Md),
        )
      }
    }
  }
}

@Composable
fun VideoGridSkeleton(
  modifier: Modifier = Modifier,
  count: Int? = null,
  topPadding: Dp = BiliFocus.ScrollInset,
  horizontalPadding: Dp? = null,
) {
  val performancePolicy = LocalBiliPerformancePolicy.current
  val isTv = LocalInteractionProfile.current.inputMode == InputMode.Remote
  val startPadding = if (isTv) {
    BiliSizing.TvSafeAreaHorizontalPadding
  } else {
    BiliSizing.VideoGridHorizontalPadding
  }
  val endPadding = if (isTv) {
    BiliSizing.TvSafeAreaHorizontalPadding
  } else {
    BiliSizing.VideoGridHorizontalPadding
  }
  val bottomPadding = if (isTv) {
    BiliSizing.TvSafeAreaVerticalPadding + BiliSizing.VideoGridBottomPadding
  } else {
    BiliSizing.VideoGridBottomPadding
  }
  val itemCount = count ?: if (performancePolicy.lowSpecMode) {
    BiliSkeleton.LowSpecItemCount
  } else {
    BiliSkeleton.StandardItemCount
  }

  // Plain rows of single-node placeholders: a LazyVerticalGrid of composed skeleton cards cost a
  // dropped frame on every page switch, which is exactly when the skeleton shows.
  BoxWithConstraints(modifier.fillMaxSize()) {
    val columns = if (isTv) BiliSizing.videoGridColumnsForWidth(maxWidth) else BiliSizing.VideoGridColumns
    // Unbounded height: rows past the screen edge keep their full height instead of being squeezed
    // and centered over the row above, so the skeleton lines up with the grid that replaces it.
    Column(
      modifier = Modifier.fillMaxSize().clipToBounds().wrapContentHeight(Alignment.Top, unbounded = true).padding(
        start = horizontalPadding ?: startPadding,
        top = topPadding,
        end = horizontalPadding ?: endPadding,
        bottom = bottomPadding,
      ),
      verticalArrangement = Arrangement.spacedBy(BiliSizing.VideoGridSpacing),
    ) {
      (0 until itemCount).chunked(columns).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(BiliSizing.VideoGridSpacing)) {
          row.forEach { index -> SkeletonVideoCard(Modifier.weight(1f).testTag("video-skeleton-$index")) }
          repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
      }
    }
  }
}

/** Card-sized placeholder drawn by one node: cover plate plus title and meta bars. */
@Composable
internal fun SkeletonVideoCard(
  modifier: Modifier = Modifier,
  fill: androidx.compose.ui.graphics.Color = LocalHomeColors.current.textPrimary.copy(alpha = BiliSkeleton.FillAlpha),
  showText: Boolean = true,
) {
  Spacer(
    modifier
      .fillMaxWidth()
      .layout { measurable, constraints ->
        val width = constraints.maxWidth
        val height = (width / BiliSizing.VideoThumbnailAspectRatio).roundToInt() + BiliSizing.VideoTextHeight.roundToPx()
        val placeable = measurable.measure(Constraints.fixed(width, height))
        layout(width, height) { placeable.place(0, 0) }
      }
      .drawBehind {
        val coverHeight = size.width / BiliSizing.VideoThumbnailAspectRatio
        val radius = CornerRadius(BiliRadius.Card.toPx())
        val bar = BiliSpacing.Md.toPx()
        val barRadius = CornerRadius(bar / 2f)
        drawRoundRect(fill, size = Size(size.width, coverHeight), cornerRadius = radius)
        if (!showText) return@drawBehind
        val top = coverHeight + BiliSpacing.Md.toPx()
        drawRoundRect(fill, Offset(0f, top), Size(size.width * BiliSkeleton.TitleLongWidthFraction, bar), barRadius)
        drawRoundRect(fill, Offset(0f, top + bar + BiliSpacing.Sm.toPx()), Size(size.width * BiliSkeleton.MetaWidthFraction, bar), barRadius)
      },
  )
}

@Composable
internal fun SkeletonLine(widthFraction: Float, modifier: Modifier = Modifier) {
  Spacer(
    modifier = modifier
      .fillMaxWidth(widthFraction)
      .height(BiliSpacing.Md)
      .clip(RoundedCornerShape(BiliRadius.Pill))
      .background(LocalHomeColors.current.textPrimary.copy(alpha = BiliSkeleton.FillAlpha)),
  )
}

@Composable
internal fun SkeletonBlock(
  modifier: Modifier,
  color: androidx.compose.ui.graphics.Color = LocalHomeColors.current.textPrimary.copy(alpha = BiliSkeleton.FillAlpha),
) {
  Spacer(modifier.clip(RoundedCornerShape(BiliRadius.Card)).background(color))
}

/** Skeleton while [loading], then a draw-phase crossfade to [content]; already-loaded content shows at once. */
@Composable
internal fun LoadingCrossfade(
  loading: Boolean,
  modifier: Modifier = Modifier,
  skeleton: @Composable BoxScope.() -> Unit,
  content: @Composable BoxScope.() -> Unit,
) {
  val shown = remember { Animatable(if (loading) 0f else 1f) }
  LaunchedEffect(loading) {
    shown.animateTo(if (loading) 0f else 1f, tween(BiliMotion.ImageRevealMs, easing = BiliMotion.FocusEasing))
  }
  // Min constraints pass through both boxes, so fill-size content keeps its own alignment.
  Box(modifier, propagateMinConstraints = true) {
    Box(Modifier.graphicsLayer { alpha = shown.value }, propagateMinConstraints = true, content = content)
    if (loading || shown.isRunning) {
      Box(Modifier.matchParentSize().graphicsLayer { alpha = 1f - shown.value }, content = skeleton)
    }
  }
}
