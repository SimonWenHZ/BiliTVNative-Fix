package com.kirin.bilitv.ui.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kirin.bilitv.core.image.buildOwnerAvatarRequest
import com.kirin.bilitv.core.model.FollowedUp
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import kotlinx.coroutines.delay

@Composable
internal fun FollowedUpRow(
  ups: List<FollowedUp>,
  firstUpRequester: FocusRequester,
  onMoveLeftToNav: () -> Boolean,
  onDownToGrid: () -> Unit,
  onUpSelected: (FollowedUp) -> Unit,
) {
  LazyRow(
    contentPadding = PaddingValues(horizontal = BiliSizing.VideoGridHorizontalPadding + BiliSpacing.Lg),
    horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = BiliSpacing.Sm),
  ) {
    items(ups, key = { it.mid }) { up ->
      FollowedUpCard(
        up = up,
        focusRequester = if (ups.firstOrNull()?.mid == up.mid) firstUpRequester else null,
        isFirst = ups.firstOrNull()?.mid == up.mid,
        onMoveLeftToNav = onMoveLeftToNav,
        onDownToGrid = onDownToGrid,
        onUpSelected = onUpSelected,
      )
    }
  }
}

@Composable
private fun FollowedUpCard(
  up: FollowedUp,
  focusRequester: FocusRequester?,
  isFirst: Boolean,
  onMoveLeftToNav: () -> Boolean,
  onDownToGrid: () -> Unit,
  onUpSelected: (FollowedUp) -> Unit,
) {
  val context = LocalContext.current
  val performancePolicy = LocalBiliPerformancePolicy.current
  val avatarSizePx = performancePolicy.ownerAvatarSizePx
  val request = remember(context, up.face, avatarSizePx, performancePolicy.imageMemoryCacheEnabled) {
    if (up.face.isBlank()) {
      null
    } else {
      buildOwnerAvatarRequest(
        context = context,
        url = up.face,
        sizePx = avatarSizePx,
        allowRgb565 = performancePolicy.ownerAvatarRgb565Enabled,
        memoryCacheEnabled = performancePolicy.imageMemoryCacheEnabled,
      )
    }
  }

  var focused by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .width(FollowedUpCardWidth)
      .padding(vertical = BiliSpacing.Sm),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // 选中描边/缩放只作用在头像圆上，昵称不套框
    BiliFocusableSurface(
      shape = CircleShape,
      scaleOnFocus = true,
      onClick = { onUpSelected(up) },
      onFocusChanged = { focused = it },
      modifier = Modifier
        .size(BiliSizing.PlayerPanelAvatarSize)
        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
        .onPreviewKeyEvent { event ->
          if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
          when (event.key) {
            Key.DirectionLeft -> if (isFirst) onMoveLeftToNav() else false
            Key.DirectionDown -> {
              onDownToGrid()
              true
            }
            else -> false
          }
        },
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .clip(CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        if (request != null) {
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
              .clip(CircleShape)
              .background(BiliColors.SurfaceElevated),
          )
        }
      }
    }
    Spacer(modifier = Modifier.height(BiliSpacing.Sm))
    UpNameMarquee(name = up.uname, focused = focused)
  }
}

@Composable
private fun UpNameMarquee(name: String, focused: Boolean) {
  val scrollState = rememberScrollState()

  LaunchedEffect(name, focused) {
    if (!focused) {
      scrollState.scrollTo(0)
      return@LaunchedEffect
    }
    withFrameNanos { }
    val maxScroll = scrollState.maxValue
    if (maxScroll <= 0) return@LaunchedEffect
    while (true) {
      scrollState.scrollTo(maxScroll)
      delay(MarqueeHoldMs)
      scrollState.scrollTo(0)
      delay(MarqueeHoldMs)
    }
  }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .clipToBounds(),
    contentAlignment = Alignment.Center,
  ) {
    Row(Modifier.horizontalScroll(scrollState)) {
      Text(
        text = name,
        color = BiliColors.TextPrimary,
        fontSize = BiliTypography.BodySmall,
        textAlign = TextAlign.Center,
        maxLines = 1,
      )
    }
  }
}

private val FollowedUpCardWidth = 76.dp
private const val MarqueeHoldMs = 800L
