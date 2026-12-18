package com.kirin.bilitv.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kirin.bilitv.core.model.FollowedUp
import com.kirin.bilitv.core.network.VideoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class DynamicFeedViewModel(
  private val videoRepository: VideoRepository,
) : ViewModel() {
  private val _viewState = MutableStateFlow(UserFeedViewState())
  val viewState: StateFlow<UserFeedViewState> = _viewState.asStateFlow()

  private val _followedUps = MutableStateFlow<List<FollowedUp>>(emptyList())
  val followedUps: StateFlow<List<FollowedUp>> = _followedUps.asStateFlow()

  private var nextOffset = ""
  private var loadedOnce = false
  private var handledManualRefreshKey = 0
  private var firstPageRequestId = 0
  private var firstPageJob: Job? = null
  private var nextPageJob: Job? = null

  fun loadFirstPage(forceRefresh: Boolean) {
    if (!forceRefresh && loadedOnce) {
      return
    }

    val requestId = ++firstPageRequestId
    nextOffset = ""
    firstPageJob?.cancel()
    nextPageJob?.cancel()
    _viewState.value = UserFeedViewState(UserFeedState.Loading)

    firstPageJob = viewModelScope.launch {
      var nextOffsetValue = ""
      var recentUps: List<FollowedUp> = emptyList()
      val nextState = try {
        val page = videoRepository.getDynamicFeed()
        nextOffsetValue = page.offset
        recentUps = page.recentUps
        if (page.videos.isEmpty()) {
          UserFeedState.Empty
        } else {
          UserFeedState.Success(
            videos = page.videos,
            loadingMore = false,
            endReached = !page.hasMore,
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
      nextOffset = nextOffsetValue
      _viewState.value = UserFeedViewState(nextState)
      refreshFollowedUps(recentUps = recentUps)
    }
  }

  fun refreshForManualKey(manualRefreshKey: Int): Boolean {
    if (manualRefreshKey <= 0 || manualRefreshKey == handledManualRefreshKey) {
      return false
    }
    handledManualRefreshKey = manualRefreshKey
    loadFirstPage(forceRefresh = true)
    return true
  }

  fun retry() {
    loadFirstPage(forceRefresh = true)
  }

  private fun refreshFollowedUps(recentUps: List<FollowedUp>) {
    viewModelScope.launch {
      runCatching { videoRepository.getFollowedUpers() }
        .onSuccess { followings -> _followedUps.value = mergeFollowedUps(recentUps, followings) }
        .onFailure { _followedUps.value = recentUps }
    }
  }

  fun loadNextPage() {
    val currentState = _viewState.value.state as? UserFeedState.Success ?: return
    if (currentState.loadingMore || currentState.endReached) {
      return
    }

    val offsetToLoad = nextOffset
    _viewState.value = UserFeedViewState(
      currentState.copy(loadingMore = true, loadMoreError = ""),
    )

    nextPageJob?.cancel()
    nextPageJob = viewModelScope.launch {
      try {
        val page = videoRepository.getDynamicFeed(offset = offsetToLoad)
        val latestState = _viewState.value.state as? UserFeedState.Success ?: return@launch
        val mergedVideos = latestState.videos.appendUniqueFeedVideos(nextVideos = page.videos)
        nextOffset = page.offset
        _viewState.value = UserFeedViewState(
          latestState.copy(
            videos = mergedVideos,
            loadingMore = false,
            endReached = !page.hasMore ||
              page.videos.isEmpty() ||
              mergedVideos.size == latestState.videos.size,
            loadMoreError = "",
          ),
        )
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        val latestState = _viewState.value.state as? UserFeedState.Success ?: return@launch
        _viewState.value = UserFeedViewState(
          latestState.copy(loadingMore = false, loadMoreError = error.message.orEmpty()),
        )
      }
    }
  }

  companion object {
    fun factory(videoRepository: VideoRepository): ViewModelProvider.Factory {
      return viewModelFactory {
        initializer {
          DynamicFeedViewModel(videoRepository = videoRepository)
        }
      }
    }
  }
}

/**
 * 关注页横排排序：动态首屏里有新投稿的 UP 按投稿时间倒序排前面，
 * 其余关注对象保持关注列表原顺序补在后面。
 */
private fun mergeFollowedUps(
  recentUps: List<FollowedUp>,
  followings: List<FollowedUp>,
): List<FollowedUp> {
  if (recentUps.isEmpty()) {
    return followings
  }
  val followedMids = followings.mapTo(HashSet()) { it.mid }
  val orderedHead = (if (followedMids.isEmpty()) recentUps else recentUps.filter { it.mid in followedMids })
    .distinctBy { it.mid }
  if (orderedHead.isEmpty()) {
    return followings
  }
  val headMids = orderedHead.mapTo(HashSet()) { it.mid }
  val tail = followings.filterNot { it.mid in headMids }
  return orderedHead + tail
}
