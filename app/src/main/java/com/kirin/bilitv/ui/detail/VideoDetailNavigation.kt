package com.kirin.bilitv.ui.detail

import androidx.compose.runtime.staticCompositionLocalOf
import com.kirin.bilitv.core.model.VideoSummary

/**
 * 打开视频详情页的入口。由 AppShell 提供，卡片长按菜单里的“视频详情”直接调用，
 * 避免把回调一层层穿过所有列表页面。
 */
internal val LocalVideoDetailOpener = staticCompositionLocalOf<((VideoSummary) -> Unit)?> { null }
