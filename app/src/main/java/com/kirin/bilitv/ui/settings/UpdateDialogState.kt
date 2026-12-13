package com.kirin.bilitv.ui.settings

import com.kirin.bilitv.core.update.ReleaseInfo

/** 更新检查/下载对话框的状态机。 */
sealed interface UpdateDialogState {
  /** 隐藏。 */
  object Hidden : UpdateDialogState

  /** 正在检查更新。 */
  object Checking : UpdateDialogState

  /** 已是最新版本。 */
  object UpToDate : UpdateDialogState

  /** 发现新版本。 */
  data class Available(val release: ReleaseInfo) : UpdateDialogState

  /** 正在下载 APK。 */
  data class Downloading(val progress: Int) : UpdateDialogState

  /** 下载完成，正在安装。 */
  object Downloaded : UpdateDialogState

  /** 下载或校验失败。 */
  object DownloadFailed : UpdateDialogState
}
