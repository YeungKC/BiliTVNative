package com.kirin.bilitv.core.model

data class FavoriteFolder(
  val mediaId: Long,
  val title: String,
  val mediaCount: Int,
  val containsVideo: Boolean = false,
  val subscription: Boolean = false,
)
