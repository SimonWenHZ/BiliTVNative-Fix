package com.kirin.bilitv.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kirin.bilitv.R
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.model.durationText
import com.kirin.bilitv.ui.detail.LocalVideoDetailOpener
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.glass.biliLiquidGlassSurface
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.LocalHomeColors

/** 卡片长按菜单里的一项，具体行为由调用方解释。 */
internal enum class VideoCardMenuAction {
  WatchLater,
  Details,
  UpSpace,
  HideVideo,
  BlockUp,
}

private class VideoMenuRowSpec(
  val action: VideoCardMenuAction,
  val titleRes: Int,
  val descriptionRes: Int,
  val enabled: Boolean,
)

private val MenuPanelWidth = 620.dp
private val MenuRowHeight = 66.dp


@Composable
internal fun VideoCardMenuOverlay(
  video: VideoSummary,
  signedIn: Boolean,
  onDismiss: () -> Unit,
  onAction: (VideoCardMenuAction) -> Unit,
) {
  val homeColors = LocalHomeColors.current
  val rows = remember(signedIn) {
    listOf(
      VideoMenuRowSpec(
        VideoCardMenuAction.WatchLater,
        R.string.video_menu_watch_later,
        R.string.video_menu_watch_later_desc,
        signedIn,
      ),
      VideoMenuRowSpec(
        VideoCardMenuAction.Details,
        R.string.video_menu_details,
        R.string.video_menu_details_desc,
        true,
      ),
      VideoMenuRowSpec(
        VideoCardMenuAction.UpSpace,
        R.string.video_menu_up_space,
        R.string.video_menu_up_space_desc,
        true,
      ),
      VideoMenuRowSpec(
        VideoCardMenuAction.HideVideo,
        R.string.video_menu_hide,
        R.string.video_menu_hide_desc,
        true,
      ),
      VideoMenuRowSpec(
        VideoCardMenuAction.BlockUp,
        R.string.video_menu_block_up,
        R.string.video_menu_block_up_desc,
        true,
      ),
    )
  }
  val requesters = remember(rows.size) { List(rows.size) { FocusRequester() } }
  var pendingReleaseConsume by remember { mutableStateOf(true) }
  LaunchedEffect(rows) {
    withFrameNanos { }
    val firstEnabled = rows.indexOfFirst { it.enabled }
    if (firstEnabled >= 0) {
      runCatching { requesters[firstEnabled].requestFocus() }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Column(
      modifier = Modifier
        .width(MenuPanelWidth)
        .biliLiquidGlassSurface(
          enabled = true,
          shape = RoundedCornerShape(BiliRadius.Panel),
          surfaceColor = homeColors.glassSurfaceStrong,
          borderColor = homeColors.glassBorder,
          borderWidth = BiliFocus.RestingBorderWidth,
        )
        .padding(horizontal = BiliSpacing.Xl, vertical = BiliSpacing.Xl)
        .onPreviewKeyEvent { event ->
          if (event.type == KeyEventType.KeyUp && event.key.isConfirmKey() && pendingReleaseConsume) {
            pendingReleaseConsume = false
            true
          } else {
            false
          }
        },
    ) {
      Text(
        text = video.title,
        color = homeColors.textPrimary,
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(BiliSpacing.Sm))
      Text(
        text = video.ownerName,
        color = homeColors.textTertiary,
        fontSize = 13.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(BiliSpacing.Lg))

      rows.forEachIndexed { index, spec ->
        val loginHint = stringResource(R.string.video_menu_login_required)
        if (spec.enabled) {
          BiliFocusableSurface(
            modifier = Modifier
              .fillMaxWidth()
              .height(MenuRowHeight)
              .focusRequester(requesters[index]),
            scaleOnFocus = false,
            shadowOnFocus = false,
            shape = RoundedCornerShape(BiliRadius.Card),
            focusedBackgroundColor = homeColors.accent.copy(alpha = 0.24f),
            restingBackgroundColor = homeColors.cardInfoSurface.copy(alpha = 0.72f),
            focusedBorderColor = homeColors.accent.copy(alpha = 0.85f),
            restingBorderColor = Color.Transparent,
            onClick = { onAction(spec.action) },
          ) {
            MenuRowContent(
              title = stringResource(spec.titleRes),
              description = stringResource(spec.descriptionRes),
              enabled = true,
            )
          }
        } else {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(MenuRowHeight)
              .background(
                color = homeColors.cardSurface.copy(alpha = 0.18f),
                shape = RoundedCornerShape(BiliRadius.Card),
              ),
          ) {
            MenuRowContent(
              title = stringResource(spec.titleRes),
              description = loginHint,
              enabled = false,
            )
          }
        }
        if (index != rows.lastIndex) {
          Spacer(modifier = Modifier.height(BiliSpacing.Sm))
        }
      }
    }
  }
}

@Composable
private fun MenuRowContent(
  title: String,
  description: String,
  enabled: Boolean,
) {
  val homeColors = LocalHomeColors.current
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .fillMaxHeight()
      .padding(horizontal = BiliSpacing.Lg),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.Start,
  ) {
    Text(
      text = title,
      color = if (enabled) homeColors.textPrimary else homeColors.textTertiary,
      fontSize = 17.sp,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = description,
      color = if (enabled) homeColors.textSecondary else homeColors.textTertiary.copy(alpha = 0.7f),
      fontSize = 12.sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

/** 「视频详情」面板：先给可核验的本地字段，不请求新接口。 */
@Composable
internal fun VideoDetailOverlay(
  video: VideoSummary,
  onDismiss: () -> Unit,
) {
  val homeColors = LocalHomeColors.current
  val closeRequester = remember { FocusRequester() }
  var pendingReleaseConsume by remember { mutableStateOf(true) }
  LaunchedEffect(Unit) {
    withFrameNanos { }
    runCatching { closeRequester.requestFocus() }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Column(
      modifier = Modifier
        .width(MenuPanelWidth)
        .biliLiquidGlassSurface(
          enabled = true,
          shape = RoundedCornerShape(BiliRadius.Panel),
          surfaceColor = homeColors.glassSurfaceStrong,
          borderColor = homeColors.glassBorder,
          borderWidth = BiliFocus.RestingBorderWidth,
        )
        .padding(horizontal = BiliSpacing.Xl, vertical = BiliSpacing.Xl)
        .onPreviewKeyEvent { event ->
          if (event.type == KeyEventType.KeyUp && event.key.isConfirmKey() && pendingReleaseConsume) {
            pendingReleaseConsume = false
            true
          } else {
            false
          }
        },
    ) {
      Text(
        text = video.title,
        color = homeColors.textPrimary,
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(BiliSpacing.Sm))
      Text(
        text = video.ownerName,
        color = homeColors.textSecondary,
        fontSize = 14.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(BiliSpacing.Md))
      Row(verticalAlignment = Alignment.CenterVertically) {
        val viewText = if (video.view > 0) {
          stringResource(R.string.player_meta_view_count, video.view.formatCompactCountText())
        } else {
          ""
        }
        val durationText = video.durationText()
        listOf(viewText, durationText).filter { it.isNotBlank() }.forEachIndexed { index, text ->
          if (index > 0) {
            Text(
              text = " · ",
              color = homeColors.textTertiary,
              fontSize = 13.sp,
            )
          }
          Text(
            text = text,
            color = homeColors.textSecondary,
            fontSize = 13.sp,
          )
        }
      }
      Spacer(modifier = Modifier.height(BiliSpacing.Xl))
      BiliFocusableSurface(
        modifier = Modifier
          .width(160.dp)
          .height(48.dp)
          .focusRequester(closeRequester),
        scaleOnFocus = false,
        shadowOnFocus = false,
        shape = RoundedCornerShape(BiliRadius.Pill),
        focusedBackgroundColor = homeColors.accent,
        restingBackgroundColor = homeColors.cardSurface,
        focusedBorderColor = homeColors.accent,
        restingBorderColor = Color.Transparent,
        onClick = onDismiss,
      ) {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = stringResource(R.string.video_detail_close),
            color = homeColors.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
          )
        }
      }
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

/**
 * 统一给任意视频网格挂上长按菜单：负责本地隐藏/屏蔽过滤与两个浮层，
 * 调用方只需把列表交给 content，并把 onVideoLongPress 接到网格上。
 */
@Composable
internal fun VideoCardMenuHost(
  videos: List<VideoSummary>,
  signedIn: Boolean,
  onUpSelected: ((VideoSummary) -> Unit)?,
  content: @Composable (visibleVideos: List<VideoSummary>, onVideoLongPress: (VideoSummary) -> Unit) -> Unit,
) {
  var menuVideo by remember { mutableStateOf<VideoSummary?>(null) }
  var detailVideo by remember { mutableStateOf<VideoSummary?>(null) }
  var hiddenBvids by remember { mutableStateOf<Set<String>>(emptySet()) }
  var blockedMids by remember { mutableStateOf<Set<Long>>(emptySet()) }

  val visibleVideos = remember(videos, hiddenBvids, blockedMids) {
    if (hiddenBvids.isEmpty() && blockedMids.isEmpty()) {
      videos
    } else {
      videos.filter { video ->
        video.bvid !in hiddenBvids && (video.ownerMid <= 0L || video.ownerMid !in blockedMids)
      }
    }
  }

  content(visibleVideos) { video -> menuVideo = video }

  val openVideoDetail = LocalVideoDetailOpener.current

  menuVideo?.let { video ->
    VideoCardMenuOverlay(
      video = video,
      signedIn = signedIn,
      onDismiss = { menuVideo = null },
      onAction = { action ->
        menuVideo = null
        when (action) {
          VideoCardMenuAction.WatchLater -> Unit
          VideoCardMenuAction.Details -> {
            if (openVideoDetail != null) {
              openVideoDetail(video)
            } else {
              detailVideo = video
            }
          }
          VideoCardMenuAction.UpSpace -> onUpSelected?.invoke(video)
          VideoCardMenuAction.HideVideo -> {
            if (video.bvid.isNotBlank()) {
              hiddenBvids = hiddenBvids + video.bvid
            }
          }
          VideoCardMenuAction.BlockUp -> {
            if (video.ownerMid > 0L) {
              blockedMids = blockedMids + video.ownerMid
            }
          }
        }
      },
    )
  }

  detailVideo?.let { video ->
    VideoDetailOverlay(
      video = video,
      onDismiss = { detailVideo = null },
    )
  }
}

private fun Key.isConfirmKey(): Boolean {
  return this == Key.Enter || this == Key.NumPadEnter || this == Key.DirectionCenter
}
