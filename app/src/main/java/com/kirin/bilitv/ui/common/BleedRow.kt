package com.kirin.bilitv.ui.common

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp

/**
 * Lets a horizontal shelf run under the page's side margins (Apple TV style): pair it with the same
 * value as horizontal content padding so the first item still lines up with the section title, and a
 * scaled focused card has room instead of being clipped at the list edge.
 */
internal fun Modifier.bleedHorizontally(bleed: Dp): Modifier = layout { measurable, constraints ->
  val bleedPx = bleed.roundToPx()
  val placeable = measurable.measure(
    constraints.copy(minWidth = constraints.minWidth + bleedPx * 2, maxWidth = constraints.maxWidth + bleedPx * 2),
  )
  layout(constraints.maxWidth, placeable.height) { placeable.place(-bleedPx, 0) }
}
