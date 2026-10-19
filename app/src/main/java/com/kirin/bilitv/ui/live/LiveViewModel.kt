package com.kirin.bilitv.ui.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kirin.bilitv.core.model.LiveRoomSummary
import com.kirin.bilitv.core.network.VideoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class LiveViewModel(
  private val videoRepository: VideoRepository,
) : ViewModel() {
  private val _state = MutableStateFlow<LiveState>(LiveState.Loading)
  val state = _state.asStateFlow()

  private var loaded = false
  private var requestId = 0
  private var nextPage = 1
  private var loadingMore = false
  private var endReached = false
  private var handledManualRefreshKey = 0

  fun load(forceRefresh: Boolean = false) {
    if (loaded && !forceRefresh) return
    loaded = true
    loadingMore = false
    endReached = false
    nextPage = 1
    val currentRequestId = ++requestId
    _state.value = LiveState.Loading
    viewModelScope.launch {
      val nextState = try {
        val rooms = videoRepository.getRecommendedLiveRooms()
        if (rooms.isEmpty()) {
          LiveState.Empty
        } else {
          nextPage = 2
          endReached = rooms.size < PageSize
          LiveState.Success(rooms)
        }
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        LiveState.Failed(error.message.orEmpty())
      }
      if (currentRequestId == requestId) {
        _state.value = nextState
      }
    }
  }

  fun loadNextPage() {
    val currentState = _state.value as? LiveState.Success ?: return
    if (loadingMore || endReached) return

    val pageToLoad = nextPage
    loadingMore = true
    _state.value = currentState.copy(loadingMore = true, loadMoreError = "")
    viewModelScope.launch {
      val result = try {
        Result.success(videoRepository.getRecommendedLiveRooms(pageToLoad))
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        Result.failure(error)
      }
      val latestState = _state.value as? LiveState.Success ?: return@launch
      result.fold(
        onSuccess = { rooms ->
          val mergedRooms = latestState.rooms.appendUniqueByRoomId(rooms)
          nextPage = pageToLoad + 1
          endReached = rooms.size < PageSize || mergedRooms.size == latestState.rooms.size
          loadingMore = false
          _state.value = latestState.copy(
            rooms = mergedRooms,
            loadingMore = false,
            loadMoreError = "",
          )
        },
        onFailure = { error ->
          loadingMore = false
          _state.value = latestState.copy(
            loadingMore = false,
            loadMoreError = error.message.orEmpty(),
          )
        },
      )
    }
  }

  fun refreshForManualKey(manualRefreshKey: Int): Boolean {
    if (manualRefreshKey <= 0 || manualRefreshKey == handledManualRefreshKey) {
      return false
    }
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
        LiveViewModel(videoRepository)
      }
    }
  }
}

internal sealed interface LiveState {
  data object Loading : LiveState
  data object Empty : LiveState
  data class Success(
    val rooms: List<LiveRoomSummary>,
    val loadingMore: Boolean = false,
    val loadMoreError: String = "",
  ) : LiveState
  data class Failed(val message: String) : LiveState
}

private const val PageSize = 30

private fun List<LiveRoomSummary>.appendUniqueByRoomId(nextRooms: List<LiveRoomSummary>): List<LiveRoomSummary> {
  if (nextRooms.isEmpty()) return this
  val existingIds = mapTo(HashSet(size)) { room -> room.roomId }
  return buildList(size + nextRooms.size) {
    addAll(this@appendUniqueByRoomId)
    nextRooms.forEach { room ->
      if (existingIds.add(room.roomId)) {
        add(room)
      }
    }
  }
}
