package com.kirin.bilitv.ui.player

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf

internal class PlayerOverlayFocusStateHolder {
  val progressFocusedState = mutableStateOf(true)
  val focusedControlState = mutableStateOf(PlayerControl.PlayPause)
  val focusedPanelIndexState = mutableIntStateOf(0)

  fun resetPrimaryControlFocus() {
    focusedControlState.value = PlayerControl.PlayPause
    progressFocusedState.value = true
  }

  fun clearProgressFocus() {
    progressFocusedState.value = false
  }

  fun focusProgress() {
    progressFocusedState.value = true
  }

  /** Two rows: the timeline and the control bar. Down enters the bar on the last control used. */
  fun moveVerticalFocus(delta: Int) {
    if (progressFocusedState.value) {
      if (delta > 0) clearProgressFocus()
    } else if (delta < 0) {
      focusProgress()
    }
  }

  fun moveFocusedControl(delta: Int) {
    val controls = PlayerControl.bar
    val next = (controls.indexOf(focusedControlState.value) + delta).coerceIn(0, controls.lastIndex)
    focusedControlState.value = controls[next]
    clearProgressFocus()
  }
}

internal class PlayerTouchGestureStateHolder {
  val seekActiveState = mutableStateOf(false)
  val gestureSeekActiveState = mutableStateOf(false)
  val gestureSeekDeltaMsState = mutableLongStateOf(0L)
  val feedbackState = mutableStateOf<PlayerTouchFeedback?>(null)

  fun beginSeek() {
    seekActiveState.value = true
  }

  fun endSeek() {
    seekActiveState.value = false
  }

  fun clearSeek() {
    seekActiveState.value = false
    gestureSeekActiveState.value = false
    gestureSeekDeltaMsState.longValue = 0L
  }

  fun beginGestureSeek() {
    seekActiveState.value = true
    gestureSeekActiveState.value = true
    gestureSeekDeltaMsState.longValue = 0L
  }

  fun updateGestureSeekDelta(deltaMs: Long) {
    gestureSeekDeltaMsState.longValue = deltaMs
  }

  fun showFeedback(type: PlayerTouchFeedbackType, percent: Int = 0) {
    feedbackState.value = PlayerTouchFeedback(type = type, percent = percent)
  }

  fun clearFeedback() {
    feedbackState.value = null
  }

  fun clearFeedbackUnlessSpeedBoost() {
    if (feedbackState.value?.type != PlayerTouchFeedbackType.SpeedBoost) {
      feedbackState.value = null
    }
  }
}

internal data class PlayerTouchFeedback(
  val type: PlayerTouchFeedbackType,
  val percent: Int = 0,
)

internal enum class PlayerTouchFeedbackType {
  Brightness,
  Volume,
  SpeedBoost,
}
