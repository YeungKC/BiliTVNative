package com.kirin.bilitv.ui.focus

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.kirin.bilitv.ui.theme.BiliMotion
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Runs a "select on focus" action only after focus has rested on the item for a moment.
 * Scrolling through the rail or a chip row then never composes every page it passes, which would
 * cost a 100 ms+ frame per step on the target TV.
 */
internal class FocusDwell(private val launch: (suspend () -> Unit) -> Job) {
  private var job: Job? = null
  private var pending: (() -> Unit)? = null

  fun schedule(action: () -> Unit) {
    job?.cancel()
    pending = action
    job = launch {
      delay(BiliMotion.FocusDwellMs)
      pending = null
      action()
    }
  }

  fun cancel() {
    job?.cancel()
    job = null
    pending = null
  }

  /** Runs a pending selection now (the user is leaving the row); returns whether one was pending. */
  fun flush(): Boolean {
    val action = pending ?: return false
    cancel()
    action()
    return true
  }

  /**
   * Leaving the row while a selection is pending: apply it, then move focus into [target] once the
   * new page has composed (the requester may only be attached a few frames later).
   */
  fun flushThenFocus(target: () -> FocusRequester?): Boolean {
    if (!flush()) return false
    launch {
      repeat(FocusRetryFrames) {
        withFrameNanos { }
        if (runCatching { target()?.requestFocus() == true }.getOrDefault(false)) return@launch
      }
    }
    return true
  }
}

private const val FocusRetryFrames = 8

@Composable
internal fun rememberFocusDwell(): FocusDwell {
  val scope = rememberCoroutineScope()
  return remember(scope) { FocusDwell { block -> scope.launch { block() } } }
}
