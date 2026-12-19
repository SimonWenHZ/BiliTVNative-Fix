package com.kirin.bilitv.ui.space

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.kirin.bilitv.R
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kirin.bilitv.core.image.BiliImageSizing
import com.kirin.bilitv.core.image.buildOwnerAvatarRequest
import com.kirin.bilitv.core.model.FollowedUp
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.ui.common.FeedStatusScreen
import com.kirin.bilitv.ui.common.VideoGridSkeleton
import com.kirin.bilitv.ui.feed.UserFeedFocusState
import com.kirin.bilitv.ui.feed.UserFeedState
import com.kirin.bilitv.ui.home.AdaptiveVideoGrid
import com.kirin.bilitv.ui.home.VideoCardMenuHost
import com.kirin.bilitv.ui.home.VideoCardMode
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography

@Composable
internal fun UserSpaceScreen(
  viewModel: UserSpaceViewModel,
  up: FollowedUp,
  focusState: UserFeedFocusState,
  firstItemFocusRequester: FocusRequester,
  rootFocusRequester: FocusRequester,
  restoreFocusRequestKey: Int,
  onRestoreFocusHandled: (Int) -> Unit,
  onMoveLeftToNav: () -> Boolean,
  onVideoSelected: (VideoSummary) -> Unit,
  signedIn: Boolean = false,
) {
  val viewState by viewModel.viewState.collectAsStateWithLifecycle()

  LaunchedEffect(up.mid) {
    viewModel.load(up.mid)
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .focusRequester(rootFocusRequester)
      .focusable(),
  ) {
    SpaceHeader(up = up)
    val state = viewState
    when (state) {
      UserFeedState.Loading -> VideoGridSkeleton()
      UserFeedState.Empty -> FeedStatusScreen(message = stringResource(R.string.space_empty))
      is UserFeedState.Failed -> FeedStatusScreen(
        message = state.message.ifBlank { stringResource(R.string.space_load_failed) },
        actionLabel = stringResource(R.string.action_retry),
        onAction = { viewModel.loadFirstPage() },
      )
      is UserFeedState.Success -> SpaceGrid(
        state = state,
        focusState = focusState,
        firstItemFocusRequester = firstItemFocusRequester,
        restoreFocusRequestKey = restoreFocusRequestKey,
        onRestoreFocusHandled = onRestoreFocusHandled,
        onFocusedIndexChange = { index, video ->
          focusState.focusedVideoIndex = index
          focusState.focusedVideoKey = video.spaceFocusKey()
        },
        onLoadMore = viewModel::loadNextPage,
        onMoveLeftToNav = onMoveLeftToNav,
        onVideoSelected = onVideoSelected,
        signedIn = signedIn,
      )
    }
  }
}

@Composable
private fun SpaceHeader(up: FollowedUp) {
  val context = LocalContext.current
  val performancePolicy = LocalBiliPerformancePolicy.current
  val avatarSizePx = if (performancePolicy.lowSpecMode) {
    BiliImageSizing.AccountAvatarSizePx
  } else {
    BiliImageSizing.AccountProfileAvatarSizePx
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = BiliSpacing.Md),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Lg),
  ) {
    Box(
      modifier = Modifier
        .size(BiliSizing.AccountAvatarSize)
        .clip(CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      if (up.face.isNotBlank()) {
        val request = remember(
          context,
          up.face,
          avatarSizePx,
          performancePolicy.ownerAvatarRgb565Enabled,
          performancePolicy.imageMemoryCacheEnabled,
        ) {
          buildOwnerAvatarRequest(
            context = context,
            url = up.face,
            sizePx = avatarSizePx,
            allowRgb565 = performancePolicy.ownerAvatarRgb565Enabled,
            memoryCacheEnabled = performancePolicy.imageMemoryCacheEnabled,
          )
        }
        AsyncImage(
          model = request,
          contentDescription = up.uname,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(BiliColors.SurfaceElevated),
        )
      }
    }
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(BiliSpacing.Sm),
    ) {
      Text(
        text = up.uname,
        color = BiliColors.TextPrimary,
        fontSize = BiliTypography.ScreenTitle,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (up.sign.isNotBlank()) {
        Text(
          text = up.sign,
          color = BiliColors.TextSecondary,
          fontSize = BiliTypography.BodySmall,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun SpaceGrid(
  state: UserFeedState.Success,
  focusState: UserFeedFocusState,
  firstItemFocusRequester: FocusRequester,
  restoreFocusRequestKey: Int,
  onRestoreFocusHandled: (Int) -> Unit,
  onFocusedIndexChange: (Int, VideoSummary) -> Unit,
  onLoadMore: () -> Unit,
  onMoveLeftToNav: () -> Boolean,
  onVideoSelected: (VideoSummary) -> Unit,
  signedIn: Boolean = false,
) {
  VideoCardMenuHost(videos = state.videos, signedIn = signedIn, onUpSelected = null) { visibleVideos, onVideoLongPress ->
  AdaptiveVideoGrid(
    videos = visibleVideos,
    cardMode = VideoCardMode.Dynamic,
    firstItemFocusRequester = firstItemFocusRequester,
    restoredFocusIndex = state.videos.resolveFocusIndex(
      focusKey = focusState.focusedVideoKey,
      fallbackIndex = focusState.focusedVideoIndex,
    ),
    restoreFocusRequestKey = restoreFocusRequestKey,
    onRestoreFocusHandled = onRestoreFocusHandled,
    onFocusedIndexChange = onFocusedIndexChange,
    onLoadMore = onLoadMore,
    onMoveLeftToNav = onMoveLeftToNav,
    onVideoSelected = onVideoSelected,
    onVideoLongPress = onVideoLongPress,
    requestInitialFocus = true,
    keyFactory = { _, video -> video.spaceFocusKey() },
  )
  }
}

private fun List<VideoSummary>.resolveFocusIndex(focusKey: String, fallbackIndex: Int): Int {
  val keyIndex = focusKey
    .takeIf { key -> key.isNotBlank() }
    ?.let { key -> indexOfFirst { video -> video.spaceFocusKey() == key } }
    ?.takeIf { index -> index >= 0 }
  return keyIndex ?: fallbackIndex.coerceIn(0, lastIndex)
}

private fun VideoSummary.spaceFocusKey(): String {
  return bvid.ifBlank {
    when {
      cid > 0L -> "cid-$cid"
      else -> "mid-$ownerMid"
    }
  }
}
