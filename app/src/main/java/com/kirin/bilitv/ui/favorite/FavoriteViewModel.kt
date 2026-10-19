package com.kirin.bilitv.ui.favorite

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kirin.bilitv.core.model.FavoriteFolder
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.network.VideoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class FavoriteViewModel(
  private val videoRepository: VideoRepository,
) : ViewModel() {
  private val _state = MutableStateFlow<FavoriteState>(FavoriteState.Loading)
  val state: StateFlow<FavoriteState> = _state.asStateFlow()

  private var loaded = false
  private var handledManualRefreshKey = 0
  private var loadJob: Job? = null

  fun load(forceRefresh: Boolean = false) {
    if (loaded && !forceRefresh) return
    loaded = true
    loadJob?.cancel()
    _state.value = FavoriteState.Loading
    loadJob = viewModelScope.launch {
      try {
        val folders = videoRepository.getFavoriteFolders() + videoRepository.getFavoriteSubscriptions()
        if (folders.isEmpty()) {
          _state.value = FavoriteState.Empty
          return@launch
        }
        loadFolder(folders = folders, selectedFolderIndex = 0)
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        _state.value = FavoriteState.Failed(error.message.orEmpty())
      }
    }
  }

  fun refreshForManualKey(manualRefreshKey: Int): Boolean {
    if (manualRefreshKey <= 0 || manualRefreshKey == handledManualRefreshKey) return false
    handledManualRefreshKey = manualRefreshKey
    load(forceRefresh = true)
    return true
  }

  fun selectFolder(index: Int) {
    val currentState = _state.value as? FavoriteState.Success ?: return
    if (index !in currentState.folders.indices || index == currentState.selectedFolderIndex) return
    loadJob?.cancel()
    loadJob = viewModelScope.launch {
      loadFolder(
        folders = currentState.folders,
        selectedFolderIndex = index,
      )
    }
  }

  fun retrySelectedFolder() {
    val currentState = _state.value as? FavoriteState.Success ?: run {
      loaded = false
      load()
      return
    }
    if (currentState.videos.isNotEmpty()) {
      _state.value = currentState.copy(errorMessage = null)
      loadMore()
      return
    }
    loadJob?.cancel()
    loadJob = viewModelScope.launch {
      loadFolder(
        folders = currentState.folders,
        selectedFolderIndex = currentState.selectedFolderIndex,
      )
    }
  }

  fun loadMore() {
    val current = _state.value as? FavoriteState.Success ?: return
    if (current.loadingVideos || current.endReached || current.errorMessage != null) return
    _state.value = current.copy(loadingVideos = true)
    loadJob = viewModelScope.launch {
      try {
        val next = videoRepository.getFavoriteVideos(current.folders[current.selectedFolderIndex], current.page + 1)
        val videos = (current.videos + next).distinctBy { if (it.seasonId > 0) "season-${it.seasonId}" else it.bvid }
        _state.value = current.copy(videos = videos, page = current.page + 1,
          loadingVideos = false, endReached = next.isEmpty() || videos.size == current.videos.size)
      } catch (cancelled: CancellationException) { throw cancelled
      } catch (error: Exception) { _state.value = current.copy(errorMessage = error.message.orEmpty()) }
    }
  }

  private suspend fun loadFolder(
    folders: List<FavoriteFolder>,
    selectedFolderIndex: Int,
  ) {
    val selectedFolder = folders[selectedFolderIndex]
    _state.value = FavoriteState.Success(
      folders = folders,
      selectedFolderIndex = selectedFolderIndex,
      videos = emptyList(),
      loadingVideos = true,
    )
    try {
      val videos = videoRepository.getFavoriteVideos(selectedFolder)
      _state.value = FavoriteState.Success(
        folders = folders,
        selectedFolderIndex = selectedFolderIndex,
        videos = videos,
        loadingVideos = false,
      )
    } catch (error: CancellationException) {
      throw error
    } catch (error: Exception) {
      _state.value = FavoriteState.Success(
        folders = folders,
        selectedFolderIndex = selectedFolderIndex,
        videos = emptyList(),
        loadingVideos = false,
        errorMessage = error.message.orEmpty(),
      )
    }
  }

  override fun onCleared() {
    loadJob?.cancel()
    super.onCleared()
  }

  companion object {
    fun factory(videoRepository: VideoRepository): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        FavoriteViewModel(videoRepository)
      }
    }
  }
}

internal sealed interface FavoriteState {
  data object Loading : FavoriteState
  data object Empty : FavoriteState
  data class Success(
    val folders: List<FavoriteFolder>,
    val selectedFolderIndex: Int,
    val videos: List<VideoSummary>,
    val loadingVideos: Boolean,
    val errorMessage: String? = null,
    val page: Int = 1,
    val endReached: Boolean = false,
  ) : FavoriteState
  data class Failed(val message: String) : FavoriteState
}
