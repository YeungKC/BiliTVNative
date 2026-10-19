package com.kirin.bilitv.ui.shell

import androidx.annotation.DrawableRes
import com.kirin.bilitv.R

enum class AppDestination(
  val titleRes: Int,
  @DrawableRes val iconRes: Int,
) {
  Search(R.string.nav_search, R.drawable.ic_nav_search),
  Recommend(R.string.nav_recommend, R.drawable.ic_nav_home),
  Hot(R.string.nav_hot, R.drawable.ic_nav_hot),
  Live(R.string.nav_live, R.drawable.ic_nav_live),
  Ranking(R.string.nav_ranking, R.drawable.ic_nav_ranking),
  Dynamic(R.string.nav_following, R.drawable.ic_nav_dynamic),
  History(R.string.nav_history, R.drawable.ic_nav_history),
  WatchLater(R.string.nav_watch_later, R.drawable.ic_nav_watch_later),
  Favorite(R.string.nav_favorite, R.drawable.ic_nav_favorite),
  FollowBangumi(R.string.nav_follow_bangumi, R.drawable.ic_nav_bangumi),
  FollowUps(R.string.nav_follow_ups, R.drawable.ic_nav_follow_ups),
  Weekly(R.string.nav_weekly, R.drawable.ic_nav_weekly),
  Settings(R.string.nav_settings, R.drawable.ic_nav_settings),
  /** "我的": rail entry that hosts the personal pages as chips; never a page of its own. */
  Library(R.string.nav_personal, R.drawable.ic_nav_library),
}
