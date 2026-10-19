package com.kirin.bilitv.ui.settings

import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.kirin.bilitv.ui.theme.BiliSpacing
import kotlin.math.abs

/** Settings rows: left returns to the rail, right is consumed (no neighbour), up/down use focus search. */
internal fun Modifier.settingsRowKeys(onMoveLeftToNav: () -> Boolean): Modifier =
  onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    when (event.key) {
      Key.DirectionLeft -> onMoveLeftToNav()
      Key.DirectionRight -> true
      else -> false
    }
  }
