package com.kirin.bilitv.ui.ranking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.network.VideoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class RankingViewModel(
  private val videoRepository: VideoRepository,
) : ViewModel() {
  private val _state = MutableStateFlow<RankingState>(RankingState.Loading)
  val state: StateFlow<RankingState> = _state.asStateFlow()

  private val _category = MutableStateFlow(com.kirin.bilitv.core.model.RankingCategory.All)
  val category = _category.asStateFlow()
  private var loadJob: kotlinx.coroutines.Job? = null

  fun select(category: com.kirin.bilitv.core.model.RankingCategory) {
    if (category == _category.value) return
    _category.value = category
    load(forceRefresh = true)
  }

  private var loaded = false
  private var handledManualRefreshKey = 0

  fun load(forceRefresh: Boolean = false) {
    if (loaded && !forceRefresh) return
    loaded = true
    _state.value = RankingState.Loading
    loadJob?.cancel()
    val selected = _category.value
    loadJob = viewModelScope.launch {
      val nextState = try {
        val videos = videoRepository.getRankingVideos(selected)
        if (videos.isEmpty()) RankingState.Empty else RankingState.Success(videos)
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        RankingState.Failed(error.message.orEmpty())
      }
      _state.value = nextState
    }
  }
  fun refreshForManualKey(manualRefreshKey: Int): Boolean {
    if (manualRefreshKey <= 0 || manualRefreshKey == handledManualRefreshKey) return false
    handledManualRefreshKey = manualRefreshKey
    load(forceRefresh = true)
    return true
  }

  fun retry() {
    loaded = false
    load()
  }

  companion object {
    fun factory(videoRepository: VideoRepository): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        RankingViewModel(videoRepository)
      }
    }
  }
}

internal sealed interface RankingState {
  data object Loading : RankingState
  data object Empty : RankingState
  data class Success(val videos: List<VideoSummary>) : RankingState
  data class Failed(val message: String) : RankingState
}
