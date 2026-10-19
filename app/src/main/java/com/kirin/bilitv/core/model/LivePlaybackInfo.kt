package com.kirin.bilitv.core.model

data class LivePlaybackInfo(
  val roomId: Long,
  val title: String,
  val streamUrls: List<String>,
  val headers: Map<String, String>,
)
