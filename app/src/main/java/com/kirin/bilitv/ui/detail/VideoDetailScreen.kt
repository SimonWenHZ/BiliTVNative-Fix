package com.kirin.bilitv.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kirin.bilitv.R
import com.kirin.bilitv.core.image.BiliImageSizing
import com.kirin.bilitv.core.image.buildOwnerAvatarRequest
import com.kirin.bilitv.core.image.buildVideoThumbnailRequest
import com.kirin.bilitv.core.model.VideoDetail
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.ui.common.FeedStatusScreen
import com.kirin.bilitv.ui.common.VideoGridSkeleton
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.home.AdaptiveVideoGrid
import com.kirin.bilitv.ui.home.VideoCardMenuHost
import com.kirin.bilitv.ui.home.VideoCardMode
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CoverWidth = 352.dp
private val CoverHeight = 198.dp

@Composable
internal fun VideoDetailScreen(
  video: VideoSummary,
  viewModel: VideoDetailViewModel,
  rootFocusRequester: FocusRequester,
  onPlay: (VideoSummary) -> Unit,
  onUpSelected: (VideoSummary) -> Unit,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  LaunchedEffect(video.bvid) { viewModel.load(video) }

  val coverRequester = remember { FocusRequester() }
  val gridFirstRequester = remember { FocusRequester() }

  LaunchedEffect(video.bvid) {
    runCatching { coverRequester.requestFocus() }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .focusRequester(rootFocusRequester)
      .padding(start = BiliSpacing.Xl, end = BiliSpacing.Xl, top = BiliSpacing.Xl, bottom = BiliSpacing.Sm),
  ) {

    Row(modifier = Modifier.fillMaxWidth()) {
      DetailCover(
        video = video,
        detail = (state as? VideoDetailUiState.Success)?.detail,
        focusRequester = coverRequester,
        onClick = { onPlay(video) },
      )
      Spacer(modifier = Modifier.width(BiliSpacing.Xl))
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(BiliSpacing.Sm),
      ) {
        val detail = (state as? VideoDetailUiState.Success)?.detail
        Text(
          text = detail?.title?.ifBlank { video.title } ?: video.title,
          color = BiliColors.TextPrimary,
          fontSize = 22.sp,
          lineHeight = 28.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        DetailOwnerRow(
          name = detail?.ownerName?.ifBlank { video.ownerName } ?: video.ownerName,
          face = detail?.ownerFace?.ifBlank { video.ownerFace } ?: video.ownerFace,
          fans = detail?.fans ?: 0,
          onUpClick = { onUpSelected(video) },
        )
        DetailMetaRow(detail = detail, video = video)
        DetailDesc(
          desc = detail?.desc.orEmpty(),
        )
        DetailTagRow(
          tags = detail?.tags.orEmpty(),
          tname = detail?.tname.orEmpty(),
        )
      }
    }

    Spacer(modifier = Modifier.height(BiliSpacing.Md))
    Text(
      text = stringResource(R.string.video_detail_related_title),
      color = BiliColors.TextPrimary,
      fontSize = BiliTypography.SectionTitle,
      fontWeight = FontWeight.Bold,
    )
    Spacer(modifier = Modifier.height(BiliSpacing.Sm))

    Box(modifier = Modifier.weight(1f)) {
      when (val current = state) {
        VideoDetailUiState.Loading -> VideoGridSkeleton(count = 4)
        is VideoDetailUiState.Failed -> FeedStatusScreen(
          message = current.message.ifBlank { stringResource(R.string.video_detail_load_failed) },
          actionLabel = stringResource(R.string.action_retry),
          onAction = { viewModel.reload(video) },
        )
        is VideoDetailUiState.Success -> RelatedGrid(
          videos = current.detail.related,
          firstItemFocusRequester = gridFirstRequester,
          onVideoSelected = onPlay,
        )
      }
    }
  }
}

@Composable
private fun DetailCover(
  video: VideoSummary,
  detail: VideoDetail?,
  focusRequester: FocusRequester,
  onClick: () -> Unit,
) {
  val context = LocalContext.current
  val performancePolicy = LocalBiliPerformancePolicy.current
  val coverUrl = detail?.pic?.ifBlank { video.pic } ?: video.pic
  val request = remember(context, coverUrl, performancePolicy.imageMemoryCacheEnabled) {
    buildVideoThumbnailRequest(
      context = context,
      url = coverUrl,
      widthPx = BiliImageSizing.StandardVideoThumbnailWidthPx * 2,
      heightPx = BiliImageSizing.StandardVideoThumbnailHeightPx * 2,
      memoryCacheEnabled = performancePolicy.imageMemoryCacheEnabled,
    )
  }

  BiliFocusableSurface(
    modifier = Modifier
      .width(CoverWidth)
      .height(CoverHeight)
      .focusRequester(focusRequester),
    shape = RoundedCornerShape(BiliRadius.Panel),
    focusedBackgroundColor = BiliColors.SurfaceElevated,
    restingBackgroundColor = BiliColors.Surface,
    onClick = onClick,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      AsyncImage(
        model = request,
        contentDescription = video.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier = Modifier
          .align(Alignment.Center)
          .size(64.dp)
          .clip(CircleShape)
          .background(BiliColors.OverlayStrong),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "\u25B6",
          color = BiliColors.TextPrimary,
          fontSize = 24.sp,
          textAlign = TextAlign.Center,
        )
      }
      Text(
        text = (detail?.durationSeconds ?: video.duration).formatDurationSeconds(),
        color = BiliColors.TextPrimary,
        fontSize = BiliTypography.CardOverlay,
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(BiliSpacing.Sm)
          .clip(RoundedCornerShape(BiliRadius.Card))
          .background(BiliColors.OverlayStrong)
          .padding(horizontal = 6.dp, vertical = 2.dp),
      )
    }
  }
}

@Composable
private fun DetailOwnerRow(
  name: String,
  face: String,
  fans: Int,
  onUpClick: () -> Unit,
) {
  val context = LocalContext.current
  val performancePolicy = LocalBiliPerformancePolicy.current
  val avatarRequest = remember(context, face, performancePolicy.ownerAvatarSizePx) {
    buildOwnerAvatarRequest(
      context = context,
      url = face,
      sizePx = performancePolicy.ownerAvatarSizePx,
      allowRgb565 = performancePolicy.ownerAvatarRgb565Enabled,
      memoryCacheEnabled = performancePolicy.imageMemoryCacheEnabled,
    )
  }

  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(
      modifier = Modifier
        .size(34.dp)
        .clip(CircleShape)
        .background(BiliColors.SurfaceElevated),
    ) {
      if (face.isNotBlank()) {
        AsyncImage(
          model = avatarRequest,
          contentDescription = name,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
    Spacer(modifier = Modifier.width(BiliSpacing.Sm))
    Column {
      Text(
        text = name,
        color = BiliColors.TextPrimary,
        fontSize = BiliTypography.BodySmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (fans > 0) {
        Text(
          text = stringResource(R.string.video_detail_fans, fans.formatCompactCountText()),
          color = BiliColors.TextTertiary,
          fontSize = BiliTypography.CardMeta,
          maxLines = 1,
        )
      }
    }
    Spacer(modifier = Modifier.width(BiliSpacing.Lg))
    DetailPillButton(
      label = stringResource(R.string.video_menu_up_space),
      modifier = Modifier.width(120.dp).height(34.dp),
      onClick = onUpClick,
    )
  }
}

@Composable
private fun DetailMetaRow(detail: VideoDetail?, video: VideoSummary) {
  val viewCount = detail?.view ?: video.view
  val danmakuCount = detail?.danmaku ?: video.danmaku
  val pubdate = detail?.pubdate ?: video.pubdate
  val parts = buildList {
    if (viewCount > 0) add(stringResource(R.string.player_meta_view_count, viewCount.formatCompactCountText()))
    if (danmakuCount > 0) add(stringResource(R.string.player_danmaku_count_status, danmakuCount.formatCompactCountText()))
    if (pubdate > 0L) add(pubdate.formatDateTimeText())
  }
  if (parts.isEmpty()) return
  Text(
    text = parts.joinToString(stringResource(R.string.player_meta_separator)),
    color = BiliColors.TextSecondary,
    fontSize = BiliTypography.CardMeta,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
  )
}

@Composable
private fun DetailDesc(desc: String) {
  if (desc.isBlank()) return
  Text(
    text = desc,
    color = BiliColors.TextSecondary,
    fontSize = BiliTypography.CardMeta,
    lineHeight = 18.sp,
    maxLines = 2,
    overflow = TextOverflow.Ellipsis,
  )
}

@Composable
private fun DetailTagRow(tags: List<String>, tname: String) {
  val chips = buildList {
    if (tname.isNotBlank()) add(tname)
    tags.forEach { tag -> if (tag.isNotBlank() && tag != tname) add(tag) }
  }.take(5)
  if (chips.isEmpty()) return
  Row(horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Sm)) {
    chips.forEach { tag ->
      Text(
        text = tag,
        color = BiliColors.TextSecondary,
        fontSize = BiliTypography.CardMeta,
        maxLines = 1,
        modifier = Modifier
          .clip(RoundedCornerShape(BiliRadius.Card))
          .background(BiliColors.SurfaceElevated)
          .padding(horizontal = 8.dp, vertical = 3.dp),
      )
    }
  }
}

@Composable
private fun RelatedGrid(
  videos: List<VideoSummary>,
  firstItemFocusRequester: FocusRequester,
  onVideoSelected: (VideoSummary) -> Unit,
) {
  if (videos.isEmpty()) {
    FeedStatusScreen(message = stringResource(R.string.video_detail_related_empty))
    return
  }
  VideoCardMenuHost(
    videos = videos,
    signedIn = true,
    onUpSelected = null,
  ) { visibleVideos, onVideoLongPress ->
    AdaptiveVideoGrid(
      videos = visibleVideos,
      cardMode = VideoCardMode.Standard,
      firstItemFocusRequester = firstItemFocusRequester,
      restoredFocusIndex = 0,
      restoreFocusRequestKey = 0,
      onRestoreFocusHandled = {},
      onFocusedIndexChange = { _, _ -> },
      onLoadMore = {},
      onMoveLeftToNav = { false },
      onVideoSelected = onVideoSelected,
      onVideoLongPress = onVideoLongPress,
      keyFactory = { _, video -> video.bvid },
    )
  }
}

/** 统一按钮：文字永远在按钮内上下左右居中。 */
@Composable
private fun DetailPillButton(
  label: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  BiliFocusableSurface(
    modifier = modifier,
    shape = RoundedCornerShape(BiliRadius.Pill),
    focusedBackgroundColor = BiliColors.BiliPink,
    restingBackgroundColor = BiliColors.SurfaceElevated,
    onClick = onClick,
  ) {
    Box(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        color = BiliColors.TextPrimary,
        fontSize = BiliTypography.CardMeta,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun Int.formatCompactCountText(): String {
  return when {
    this >= 100_000_000 -> stringResource(R.string.video_count_yi, this / 100_000_000.0)
    this >= 10_000 -> stringResource(R.string.video_count_wan, this / 10_000.0)
    else -> toString()
  }
}

private fun Int.formatDurationSeconds(): String {
  val total = if (this > 0) this else 0
  val hours = total / 3600
  val minutes = (total % 3600) / 60
  val seconds = total % 60
  return if (hours > 0) {
    String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
  } else {
    String.format(Locale.US, "%02d:%02d", minutes, seconds)
  }
}

private fun Long.formatDateTimeText(): String {
  if (this <= 0L) return ""
  val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
  return formatter.format(Date(this * 1000L))
}
