package com.kirin.bilitv.ui.watchlater

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kirin.bilitv.core.model.WatchLaterItem
import com.kirin.bilitv.core.network.VideoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class WatchLaterViewModel(
  private val videoRepository: VideoRepository,
) : ViewModel() {
  private val _state = MutableStateFlow<WatchLaterState>(WatchLaterState.Loading)
  val state: StateFlow<WatchLaterState> = _state.asStateFlow()

  private var loaded = false
  private var handledManualRefreshKey = 0

  fun load(forceRefresh: Boolean = false) {
    if (loaded && !forceRefresh) return
    loaded = true
    _state.value = WatchLaterState.Loading
    viewModelScope.launch {
      val nextState = try {
        val items = videoRepository.getWatchLaterItems()
        if (items.isEmpty()) WatchLaterState.Empty else WatchLaterState.Success(items)
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        WatchLaterState.Failed(error.message.orEmpty())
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

  fun delete(item: WatchLaterItem) {
    val currentState = _state.value as? WatchLaterState.Success ?: return
    if (currentState.deletingAid != null) return
    _state.value = currentState.copy(deletingAid = item.aid)
    viewModelScope.launch {
      try {
        check(videoRepository.deleteWatchLater(item.aid)) { "Unable to delete watch later item" }
        val items = videoRepository.getWatchLaterItems()
        _state.value = if (items.isEmpty()) WatchLaterState.Empty else WatchLaterState.Success(items)
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        _state.value = WatchLaterState.Failed(error.message.orEmpty())
      }
    }
  }

  companion object {
    fun factory(videoRepository: VideoRepository): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        WatchLaterViewModel(videoRepository)
      }
    }
  }
}

internal sealed interface WatchLaterState {
  data object Loading : WatchLaterState
  data object Empty : WatchLaterState
  data class Success(
    val items: List<WatchLaterItem>,
    val deletingAid: Long? = null,
  ) : WatchLaterState
  data class Failed(val message: String) : WatchLaterState
}
