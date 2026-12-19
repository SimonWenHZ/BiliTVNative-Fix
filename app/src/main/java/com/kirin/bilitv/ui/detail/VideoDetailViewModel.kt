package com.kirin.bilitv.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kirin.bilitv.core.model.VideoDetail
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.network.VideoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal sealed interface VideoDetailUiState {
  data object Loading : VideoDetailUiState

  data class Success(val detail: VideoDetail) : VideoDetailUiState

  data class Failed(val message: String) : VideoDetailUiState
}

internal class VideoDetailViewModel(
  private val videoRepository: VideoRepository,
) : ViewModel() {
  private val _state = MutableStateFlow<VideoDetailUiState>(VideoDetailUiState.Loading)
  val state: StateFlow<VideoDetailUiState> = _state.asStateFlow()

  private var currentBvid: String = ""
  private var loadJob: Job? = null

  fun load(video: VideoSummary) {
    val bvid = video.bvid
    if (bvid.isBlank()) {
      currentBvid = ""
      _state.value = VideoDetailUiState.Failed("")
      return
    }
    if (bvid == currentBvid && _state.value is VideoDetailUiState.Success) {
      return
    }
    currentBvid = bvid
    reload(video)
  }

  fun reload(video: VideoSummary) {
    currentBvid = video.bvid
    loadJob?.cancel()
    _state.value = VideoDetailUiState.Loading
    loadJob = viewModelScope.launch {
      val next = try {
        val detail = videoRepository.getVideoDetail(video.bvid)
        if (detail == null) {
          VideoDetailUiState.Failed("")
        } else {
          VideoDetailUiState.Success(detail)
        }
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        VideoDetailUiState.Failed(error.message.orEmpty())
      }
      if (currentBvid == video.bvid) {
        _state.value = next
      }
    }
  }

  companion object {
    fun factory(videoRepository: VideoRepository): ViewModelProvider.Factory {
      return viewModelFactory {
        initializer {
          VideoDetailViewModel(videoRepository = videoRepository)
        }
      }
    }
  }
}
