package com.kirin.bilitv.core.i18n

import java.util.Locale

/**
 * 内嵌 UI 语言选择。中文变体（简/港/台）会继续把标题、弹幕、UP 主名按对应繁体/简体转换；
 * 英/日/西/韩只翻译内嵌界面，拉取到的动态文案保持原样不转换。
 */
enum class AppLanguage(
  val key: String,
  val tag: String,
  val endonym: String,
  val chineseVariant: ChineseTextVariant?,
) {
  System("system", "", "System", null),
  Simplified("zh-CN", "zh-CN", "简体中文", ChineseTextVariant.Simplified),
  HongKong("zh-HK", "zh-HK", "繁中香港", ChineseTextVariant.HongKong),
  Taiwan("zh-TW", "zh-TW", "繁中台湾", ChineseTextVariant.Taiwan),
  English("en", "en", "English", null),
  Japanese("ja", "ja", "日本語", null),
  Spanish("es", "es", "Español", null),
  Korean("ko", "ko", "한국어", null);

  val isChinese: Boolean get() = chineseVariant != null

  fun resolveLocale(systemLocale: Locale): Locale =
    if (this == System) systemLocale else Locale.forLanguageTag(tag)

  companion object {
    fun fromKey(key: String?): AppLanguage = entries.firstOrNull { it.key == key } ?: System
  }
}
