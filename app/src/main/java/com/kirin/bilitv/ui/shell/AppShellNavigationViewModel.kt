package com.kirin.bilitv.ui.shell

import com.kirin.bilitv.core.model.VideoSummary
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class AppShellNavigationState(
  val selectedDestination: AppDestination = AppDestination.Recommend,
  val visitedDestinations: Set<AppDestination> = setOf(AppDestination.Recommend),
  val accountSelected: Boolean = false,
  val details: List<VideoDetailEntry> = emptyList(),
)

internal data class VideoDetailEntry(val video: VideoSummary, val forceStartPosition: Boolean = false) {
  val pageState = com.kirin.bilitv.ui.detail.VideoDetailPageState()
}

internal class AppShellNavigationViewModel : ViewModel() {
  private val _state = MutableStateFlow(AppShellNavigationState())
  val state: StateFlow<AppShellNavigationState> = _state.asStateFlow()

  fun openDetail(video: VideoSummary, forceStartPosition: Boolean = false) {
    _state.value = _state.value.copy(details = _state.value.details + VideoDetailEntry(video, forceStartPosition))
  }

  fun closeDetail() {
    _state.value = _state.value.copy(details = _state.value.details.dropLast(1))
  }

  fun clearDetails() {
    if (_state.value.details.isNotEmpty()) {
      _state.value = _state.value.copy(details = emptyList())
    }
  }

  fun selectDestination(destination: AppDestination) {
    val current = _state.value
    _state.value = current.copy(
      selectedDestination = destination,
      visitedDestinations = current.visitedDestinations + destination,
      accountSelected = false,
    )
  }

  fun selectAccount() {
    _state.value = _state.value.copy(accountSelected = true)
  }


}

internal fun shouldAutoConfirmDestinationOnFocus(
  autoConfirmOnFocus: Boolean,
  destinationVisited: Boolean,
  startupFocusPending: Boolean,
): Boolean {
  return !startupFocusPending && (autoConfirmOnFocus || !destinationVisited)
}
