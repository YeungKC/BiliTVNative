package com.kirin.bilitv.ui.player

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerSidePanelLoaderTest {
  @Test fun failedRequestIsDistinctFromAnEmptyList() = runBlocking {
    val failures = mutableListOf<Boolean>()
    for (fail in listOf(true, false)) {
      launchVideoListPanelLoad(
        panel = PlayerPanel.RelatedVideos, loadToken = 1, defaultFocusedIndex = 0,
        loader = { if (fail) throw java.io.IOException("Offline") else emptyList() },
        isCurrentLoad = { _, _ -> true },
        applyResult = { _, _, failed -> failures += failed }, showControls = {},
      ).join()
    }
    assertEquals(listOf(true, false), failures)
  }
  @Test fun reopeningPanelReusesPendingAndCompletedRequestsIncludingEmptyResults() = runBlocking {
    val holder = PlayerSidePanelStateHolder()
    var calls = 0
    var active = true
    var focusUpdates = 0
    val response = kotlinx.coroutines.CompletableDeferred<List<com.kirin.bilitv.core.model.VideoSummary>>()
    fun open() = holder.openVideoListPanel(this, PlayerPanel.RelatedVideos, 0,
      loader = { calls++; response.await() }, isActivePanel = { active },
      updateFocusedPanelIndex = { focusUpdates++ }, showControls = {})
    open()
    open()
    kotlinx.coroutines.yield()
    assertEquals(1, calls)
    active = false
    val beforeCompletion = focusUpdates
    response.complete(emptyList())
    kotlinx.coroutines.yield()
    assertEquals(beforeCompletion, focusUpdates)
    org.junit.Assert.assertTrue(holder.viewState.loaded)
    active = true
    open()
    kotlinx.coroutines.yield()
    assertEquals(1, calls)
    holder.clearVideos()
    open()
    kotlinx.coroutines.yield()
    assertEquals(2, calls)
  }

}
