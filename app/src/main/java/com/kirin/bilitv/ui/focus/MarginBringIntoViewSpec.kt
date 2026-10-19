package com.kirin.bilitv.ui.focus

import androidx.compose.foundation.gestures.BringIntoViewSpec

/**
 * Keeps the focused element inside a margin band instead of parking it on the viewport edge, so section
 * titles above it stay visible; an element already inside the band does not scroll the list at all.
 */
internal class MarginBringIntoViewSpec(private val topMargin: Float, private val bottomMargin: Float) : BringIntoViewSpec {
  override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
    val bottomLimit = containerSize - bottomMargin
    return when {
      offset >= topMargin && offset + size <= bottomLimit -> 0f
      offset < topMargin || size > bottomLimit - topMargin -> offset - topMargin
      else -> offset + size - bottomLimit
    }
  }
}
