package com.kirin.bilitv.core.model

data class LiveRoomSummary(
  val roomId: Long,
  val title: String,
  val anchorName: String,
  val anchorFace: String,
  val coverUrl: String,
  val areaName: String,
  val online: Int,
)
