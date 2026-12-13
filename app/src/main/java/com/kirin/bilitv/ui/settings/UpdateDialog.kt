package com.kirin.bilitv.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kirin.bilitv.R
import com.kirin.bilitv.core.update.ReleaseInfo
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.glass.biliLiquidGlassSurface
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.LocalHomeColors

@Composable
fun UpdateDialogOverlay(
  state: UpdateDialogState,
  currentVersionName: String,
  onDismiss: () -> Unit,
  onConfirmUpdate: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val homeColors = LocalHomeColors.current
  val primaryRequester = remember { FocusRequester() }
  val secondaryRequester = remember { FocusRequester() }

  LaunchedEffect(state) {
    withFrameNanos { }
    val target = when (state) {
      UpdateDialogState.Checking,
      is UpdateDialogState.Downloading -> secondaryRequester
      UpdateDialogState.UpToDate,
      is UpdateDialogState.Available,
      UpdateDialogState.Downloaded,
      UpdateDialogState.DownloadFailed -> primaryRequester
      UpdateDialogState.Hidden -> null
    }
    runCatching { target?.requestFocus() }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Column(
      modifier = modifier
        .width(BiliSizing.PlayerUnfollowDialogWidth)
        .biliLiquidGlassSurface(
          enabled = true,
          shape = RoundedCornerShape(BiliRadius.Panel),
          surfaceColor = homeColors.cardSurface,
          borderColor = homeColors.glassBorder,
          borderWidth = BiliFocus.RestingBorderWidth,
        )
        .padding(BiliSpacing.Xl),
      verticalArrangement = Arrangement.spacedBy(BiliSpacing.Lg),
    ) {
      Text(
        text = dialogTitle(state),
        color = homeColors.textPrimary,
        fontSize = BiliTypography.PlayerPanelTitle,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
      )
      when (state) {
        UpdateDialogState.Checking -> {
          Text(
            text = stringResource(R.string.update_checking),
            color = homeColors.textSecondary,
            fontSize = BiliTypography.BodySmall,
          )
        }
        UpdateDialogState.UpToDate -> {
          Text(
            text = stringResource(R.string.update_up_to_date),
            color = homeColors.textSecondary,
            fontSize = BiliTypography.BodySmall,
          )
        }
        is UpdateDialogState.Available -> AvailableBody(
          release = state.release,
          currentVersionName = currentVersionName,
        )
        is UpdateDialogState.Downloading -> {
          Text(
            text = stringResource(R.string.update_downloading_percent, state.progress),
            color = homeColors.textSecondary,
            fontSize = BiliTypography.BodySmall,
          )
          LinearProgressIndicator(
            progress = { state.progress / 100f },
            modifier = Modifier.fillMaxWidth(),
            color = homeColors.accent,
            trackColor = homeColors.glassSurfaceStrong,
          )
        }
        UpdateDialogState.Downloaded -> {
          Text(
            text = stringResource(R.string.update_downloaded),
            color = homeColors.textSecondary,
            fontSize = BiliTypography.BodySmall,
          )
        }
        UpdateDialogState.DownloadFailed -> {
          Text(
            text = stringResource(R.string.update_download_failed),
            color = homeColors.textSecondary,
            fontSize = BiliTypography.BodySmall,
          )
        }
        UpdateDialogState.Hidden -> Unit
      }
      DialogButtonRow(
        state = state,
        primaryRequester = primaryRequester,
        secondaryRequester = secondaryRequester,
        onDismiss = onDismiss,
        onConfirmUpdate = onConfirmUpdate,
      )
    }
  }
}

@Composable
private fun AvailableBody(
  release: ReleaseInfo,
  currentVersionName: String,
) {
  val homeColors = LocalHomeColors.current
  Column(verticalArrangement = Arrangement.spacedBy(BiliSpacing.Xs)) {
    Text(
      text = stringResource(R.string.update_latest_version, release.versionName),
      color = homeColors.textPrimary,
      fontSize = BiliTypography.Body,
      fontWeight = FontWeight.Bold,
    )
    Text(
      text = stringResource(R.string.update_current_version, currentVersionName),
      color = homeColors.textSecondary,
      fontSize = BiliTypography.BodySmall,
    )
    if (release.releaseNotes.isNotBlank()) {
      Text(
        text = release.releaseNotes,
        color = homeColors.textSecondary,
        fontSize = BiliTypography.BodySmall,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun DialogButtonRow(
  state: UpdateDialogState,
  primaryRequester: FocusRequester,
  secondaryRequester: FocusRequester,
  onDismiss: () -> Unit,
  onConfirmUpdate: () -> Unit,
) {
  val buttons: List<DialogButtonSpec> = when (state) {
    UpdateDialogState.Checking -> listOf(
      DialogButtonSpec.Secondary(stringResource(R.string.update_action_cancel), onDismiss, secondaryRequester),
    )
    UpdateDialogState.UpToDate -> listOf(
      DialogButtonSpec.Primary(stringResource(R.string.update_action_ok), onDismiss, primaryRequester),
    )
    is UpdateDialogState.Available -> listOf(
      DialogButtonSpec.Primary(stringResource(R.string.update_action_update), onConfirmUpdate, primaryRequester),
      DialogButtonSpec.Secondary(stringResource(R.string.update_action_cancel), onDismiss, secondaryRequester),
    )
    is UpdateDialogState.Downloading -> listOf(
      DialogButtonSpec.Secondary(stringResource(R.string.update_action_cancel), onDismiss, secondaryRequester),
    )
    UpdateDialogState.Downloaded -> listOf(
      DialogButtonSpec.Primary(stringResource(R.string.update_action_install), onConfirmUpdate, primaryRequester),
      DialogButtonSpec.Secondary(stringResource(R.string.update_action_cancel), onDismiss, secondaryRequester),
    )
    UpdateDialogState.DownloadFailed -> listOf(
      DialogButtonSpec.Primary(stringResource(R.string.update_action_ok), onDismiss, primaryRequester),
    )
    UpdateDialogState.Hidden -> emptyList()
  }

  if (buttons.isEmpty()) return

  val count = buttons.size
  val rowFraction = if (count == 1) 1f / 3f else 2f / 3f

  Box(
    modifier = Modifier.fillMaxWidth(),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(rowFraction),
    ) {
      buttons.forEach { spec ->
        DialogButton(
          spec = spec,
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

private data class DialogButtonSpec(
  val primary: Boolean,
  val text: String,
  val onClick: () -> Unit,
  val requester: FocusRequester,
) {
  companion object {
    fun Primary(text: String, onClick: () -> Unit, requester: FocusRequester) =
      DialogButtonSpec(true, text, onClick, requester)

    fun Secondary(text: String, onClick: () -> Unit, requester: FocusRequester) =
      DialogButtonSpec(false, text, onClick, requester)
  }
}

@Composable
private fun DialogButton(
  spec: DialogButtonSpec,
  modifier: Modifier = Modifier,
) {
  val homeColors = LocalHomeColors.current
  BiliFocusableSurface(
    shape = RoundedCornerShape(BiliRadius.Card),
    scaleOnFocus = false,
    shadowOnFocus = false,
    onClick = spec.onClick,
    focusedBackgroundColor = if (spec.primary) homeColors.accent else homeColors.cardFocusedSurface,
    modifier = modifier
      .focusRequester(spec.requester)
      .height(BiliSizing.PlayerUnfollowDialogButtonHeight),
  ) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      Text(
        text = spec.text,
        color = homeColors.textPrimary,
        fontSize = BiliTypography.PlayerSettingTitle,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun dialogTitle(state: UpdateDialogState): String = when (state) {
  UpdateDialogState.Checking -> stringResource(R.string.update_title_check)
  UpdateDialogState.UpToDate -> stringResource(R.string.update_title_check)
  is UpdateDialogState.Available -> stringResource(R.string.update_title_available)
  is UpdateDialogState.Downloading -> stringResource(R.string.update_title_downloading)
  UpdateDialogState.Downloaded -> stringResource(R.string.update_title_downloaded)
  UpdateDialogState.DownloadFailed -> stringResource(R.string.update_title_download_failed)
  UpdateDialogState.Hidden -> stringResource(R.string.update_title_check)
}
