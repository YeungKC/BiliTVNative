package com.kirin.bilitv.ui.focus

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.LocalHomeColors
import com.kirin.bilitv.ui.theme.navSelectedPlate

/**
 * Filter chip used by every page with sub-sections (我的, 排行榜, 收藏夹, 设置): grey plate at rest,
 * lighter plate when selected, light fill with dark ink on focus.
 *
 * One layout node with a cached text layout: a row of 18 Surface + Text chips cost ~60 ms to compose
 * and measure on the target TV, i.e. a dropped frame on every page switch.
 */
@Composable
internal fun BiliChip(
  label: String,
  selected: Boolean,
  modifier: Modifier = Modifier,
  onFocused: () -> Unit = {},
  onClick: () -> Unit = {},
) {
  val colors = LocalHomeColors.current
  val fontFamilyResolver = LocalFontFamilyResolver.current
  val density = LocalDensity.current
  val measurer = remember(fontFamilyResolver, density) { TextMeasurer(fontFamilyResolver, density, LayoutDirection.Ltr, 0) }
  val layout = remember(measurer, label, selected) {
    measurer.measure(label, if (selected) ChipSelectedStyle else ChipStyle, maxLines = 1)
  }
  var focused by remember { mutableStateOf(false) }
  val resting = if (selected) colors.navSelectedPlate() else colors.cardSurface
  Spacer(
    modifier
      .semantics { text = AnnotatedString(label); this.selected = selected }
      .layout { measurable, _ ->
        val width = layout.size.width + BiliSpacing.Lg.roundToPx() * 2
        val height = BiliSizing.ChipHeight.roundToPx()
        val placeable = measurable.measure(Constraints.fixed(width, height))
        layout(width, height) { placeable.place(0, 0) }
      }
      .onFocusChanged {
        if (focused != it.isFocused) focused = it.isFocused
        if (it.isFocused) onFocused()
      }
      .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
      .drawWithCache {
        val radius = CornerRadius(BiliRadius.Panel.toPx())
        val origin = Offset((size.width - layout.size.width) / 2f, (size.height - layout.size.height) / 2f)
        onDrawBehind {
          drawRoundRect(if (focused) colors.cardFocusedSurface else resting, cornerRadius = radius)
          drawText(layout, color = if (focused) colors.focusedText else colors.textPrimary, topLeft = origin)
        }
      },
  )
}

private val ChipStyle = TextStyle(fontSize = BiliTypography.Chip, fontWeight = FontWeight.Medium)
private val ChipSelectedStyle = TextStyle(fontSize = BiliTypography.Chip, fontWeight = FontWeight.SemiBold)

/**
 * Where "up" goes from the top edge of page content. Pages with a chip row point it at the chip; the
 * default consumes the key, since the rail sits to the left and nothing is above the page.
 */
internal val LocalContentTopExit = staticCompositionLocalOf<() -> Boolean> { { true } }

/**
 * The one chip row used above every page with sub-sections. Standing on a chip selects it (same as the
 * rail); OK or down enters [downFocusRequester]; left from the first chip calls [onMoveLeftFromFirst].
 */
@Composable
internal fun <T> BiliChipRow(
  items: List<T>,
  selected: T,
  label: @Composable (T) -> String,
  selectedFocusRequester: FocusRequester,
  downFocusRequester: FocusRequester?,
  onMoveLeftFromFirst: () -> Boolean,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier,
  /** Page-level rows sit at the safe area; a second-level row under them uses a smaller gap. */
  topPadding: androidx.compose.ui.unit.Dp = BiliSizing.TvSafeAreaVerticalPadding,
  onMoveUp: () -> Boolean = { true },
) {
  val dwell = rememberFocusDwell()
  val latestDown = androidx.compose.runtime.rememberUpdatedState(downFocusRequester)
  Row(
    modifier = modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState())
      .padding(horizontal = BiliSizing.TvSafeAreaHorizontalPadding)
      .padding(top = topPadding, bottom = BiliSpacing.Sm)
      .onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) false
        else when (event.key) {
          Key.DirectionUp -> onMoveUp()
          Key.DirectionDown -> dwell.flushThenFocus { latestDown.value }
          else -> false
        }
      },
    horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
    verticalAlignment = Alignment.Bottom,
  ) {
    items.forEachIndexed { index, item ->
      val isSelected = item == selected
      BiliChip(
        label = label(item),
        selected = isSelected,
        modifier = Modifier
          .then(if (isSelected) Modifier.focusRequester(selectedFocusRequester) else Modifier)
          .focusProperties {
            downFocusRequester?.let { down = it }
            if (index == items.lastIndex) right = FocusRequester.Cancel
          }
          .then(
            if (index == 0) {
              Modifier.onPreviewKeyEvent { event ->
                event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft && onMoveLeftFromFirst()
              }
            } else {
              Modifier
            },
          ),
        onFocused = { if (isSelected) dwell.cancel() else dwell.schedule { onSelect(item) } },
        onClick = {
          dwell.cancel()
          if (!isSelected) onSelect(item)
          downFocusRequester?.let { runCatching { it.requestFocus() } }
        },
      )
    }
  }
}
