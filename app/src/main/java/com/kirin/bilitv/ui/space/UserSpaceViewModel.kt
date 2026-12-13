package com.kirin.bilitv.ui.space

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kirin.bilitv.core.network.VideoRepository
import com.kirin.bilitv.ui.feed.UserFeedState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class UserSpaceViewModel(
  private val videoRepository: VideoRepository,
) : ViewModel() {
  private val _viewState = MutableStateFlow<UserFeedState>(UserFeedState.Loading)
  val viewState: StateFlow<UserFeedState> = _viewState.asStateFlow()

  private var currentMid = 0L
  private var nextPage = 1
  private var loadedOnce = false
  private var firstPageRequestId = 0
  private var firstPageJob: Job? = null
  private var nextPageJob: Job? = null

  fun load(mid: Long) {
    if (currentMid == mid && loadedOnce) {
      return
    }
    currentMid = mid
    loadFirstPage()
  }

  fun loadFirstPage() {
    if (currentMid <= 0L) {
      _viewState.value = UserFeedState.Empty
      return
    }

    val requestId = ++firstPageRequestId
    nextPage = 2
    firstPageJob?.cancel()
    nextPageJob?.cancel()
    _viewState.value = UserFeedState.Loading

    firstPageJob = viewModelScope.launch {
      val nextState = try {
        val videos = videoRepository.getSpaceVideos(mid = currentMid, page = 1)
        if (videos.isEmpty()) {
          UserFeedState.Empty
        } else {
          UserFeedState.Success(
            videos = videos,
            loadingMore = false,
            endReached = false,
            loadMoreError = "",
          )
        }
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        UserFeedState.Failed(error.message.orEmpty())
      }

      if (firstPageRequestId != requestId) {
        return@launch
      }
      loadedOnce = true
      _viewState.value = nextState
    }
  }

  fun loadNextPage() {
    val currentState = _viewState.value as? UserFeedState.Success ?: return
    if (currentState.loadingMore || currentState.endReached) {
      return
    }

    val pageToLoad = nextPage
    _viewState.value = currentState.copy(loadingMore = true, loadMoreError = "")

    nextPageJob?.cancel()
    nextPageJob = viewModelScope.launch {
      try {
        val videos = videoRepository.getSpaceVideos(mid = currentMid, page = pageToLoad)
        val latest = _viewState.value as? UserFeedState.Success ?: return@launch
        val merged = latest.videos.appendUniqueSpaceVideos(videos)
        nextPage = pageToLoad + 1
        _viewState.value = latest.copy(
          videos = merged,
          loadingMore = false,
          endReached = videos.isEmpty() || merged.size == latest.videos.size,
          loadMoreError = "",
        )
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        val latest = _viewState.value as? UserFeedState.Success ?: return@launch
        _viewState.value = latest.copy(loadingMore = false, loadMoreError = error.message.orEmpty())
      }
    }
  }

  companion object {
    fun factory(videoRepository: VideoRepository): ViewModelProvider.Factory {
      return viewModelFactory {
        initializer {
          UserSpaceViewModel(videoRepository = videoRepository)
        }
      }
    }
  }
}

private const val SpacePageSize = 25

private fun List<com.kirin.bilitv.core.model.VideoSummary>.appendUniqueSpaceVideos(
  nextVideos: List<com.kirin.bilitv.core.model.VideoSummary>,
): List<com.kirin.bilitv.core.model.VideoSummary> {
  if (nextVideos.isEmpty()) {
    return this
  }
  val known = mapTo(mutableSetOf()) { video -> video.bvid.ifBlank { "cid-${video.cid}" } }
  return this + nextVideos.filter { video -> known.add(video.bvid.ifBlank { "cid-${video.cid}" }) }
}
