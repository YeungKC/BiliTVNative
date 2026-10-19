package com.kirin.bilitv.ui.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kirin.bilitv.core.model.VideoSummary
import kotlinx.coroutines.CoroutineScope

internal data class PlayerSidePanelViewState(
  val videos: List<VideoSummary> = emptyList(),
  val loading: Boolean = false,
  val failed: Boolean = false,
  val loaded: Boolean = false,
)

internal class PlayerSidePanelStateHolder(initialVideos: List<VideoSummary>? = null) {
  var viewState by mutableStateOf(PlayerSidePanelViewState(videos = initialVideos.orEmpty(), loaded = initialVideos != null))
    private set

  private var activeLoadToken = 0L

  fun clearVideos() {
    activeLoadToken += 1L
    viewState = viewState.copy(
      videos = emptyList(),
      loading = false,
      failed = false,
      loaded = false,
    )
  }

  fun openVideoListPanel(
    coroutineScope: CoroutineScope,
    panel: PlayerPanel,
    defaultFocusedIndex: Int,
    loader: suspend () -> List<VideoSummary>,
    isActivePanel: (PlayerPanel) -> Boolean,
    updateFocusedPanelIndex: (Int) -> Unit,
    showControls: () -> Unit,
  ) {
    updateFocusedPanelIndex(defaultFocusedIndex)
    if (viewState.loaded || viewState.loading) { showControls(); return }
    val loadToken = nextLoadToken()
    viewState = viewState.copy(
      videos = emptyList(),
      loading = true,
      failed = false,
    )
    coroutineScope.launchVideoListPanelLoad(
      panel = panel,
      loadToken = loadToken,
      defaultFocusedIndex = defaultFocusedIndex,
      loader = loader,
      isCurrentLoad = { token, _ -> activeLoadToken == token },
      applyResult = { videos, focusedIndex, failed ->
        viewState = viewState.copy(
          videos = videos,
          loading = false,
          failed = failed,
          loaded = !failed,
        )
        if (isActivePanel(panel)) updateFocusedPanelIndex(focusedIndex)
      },
      showControls = { if (isActivePanel(panel)) showControls() },
    )
  }

  private fun nextLoadToken(): Long {
    activeLoadToken += 1L
    return activeLoadToken
  }
}
