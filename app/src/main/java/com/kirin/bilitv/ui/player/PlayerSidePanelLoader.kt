package com.kirin.bilitv.ui.player

import com.kirin.bilitv.core.model.VideoSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal fun CoroutineScope.launchVideoListPanelLoad(
  panel: PlayerPanel,
  loadToken: Long,
  defaultFocusedIndex: Int,
  loader: suspend () -> List<VideoSummary>,
  isCurrentLoad: (Long, PlayerPanel) -> Boolean,
  applyResult: (videos: List<VideoSummary>, focusedIndex: Int, failed: Boolean) -> Unit,
  showControls: () -> Unit,
): Job = launch {
  val result = runCatching { loader() }
  result.exceptionOrNull()?.let { if (it is kotlinx.coroutines.CancellationException) throw it }
  val videos = result.getOrDefault(emptyList())
  if (!isCurrentLoad(loadToken, panel)) {
    return@launch
  }
  applyResult(videos, if (videos.isNotEmpty()) defaultFocusedIndex else 0, result.isFailure)
  showControls()
}

internal fun Throwable.toLogBrief(): String {
  return "${javaClass.simpleName}: ${message.orEmpty()}"
}

internal const val PlayerUpVideosLogTag = "BiliTVNative:UpVideos"
