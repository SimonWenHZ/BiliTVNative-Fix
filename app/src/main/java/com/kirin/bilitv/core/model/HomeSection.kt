package com.kirin.bilitv.core.model

/**
 * 主页分区。[regionCode] 对应 B 站官方分区推荐流（region/feed/rcmd）的 from_region 编码；
 * null 表示暂无对应公开推荐流（如番剧 OGV，走独立 pgc 链路，待单独接入）。
 */
enum class HomeSection(
  val key: String,
  val regionCode: Int?,
) {
  Recommend("recommend", null),
  Popular("popular", null),
  Anime("anime", null),
  Movie("movie", 1001),
  Game("game", 1008),
  Knowledge("knowledge", 1010),
  Tech("tech", 1012),
  Music("music", 1003),
  Dance("dance", 1004),
  Life("life", 1002),
  Food("food", 1020),
  Douga("douga", 1005);

  companion object {
    val DefaultOrder = entries.toList()

    fun fromKey(key: String): HomeSection? {
      return entries.firstOrNull { section -> section.key == key }
    }
  }
}
