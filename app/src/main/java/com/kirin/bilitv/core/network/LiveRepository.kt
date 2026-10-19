package com.kirin.bilitv.core.network

import com.kirin.bilitv.core.model.LivePlaybackInfo
import com.kirin.bilitv.core.model.LiveRoomSummary
import com.kirin.bilitv.core.storage.SessionStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray

internal class LiveRepository(
  private val apiClient: BiliApiClient,
  private val sessionStore: SessionStore,
) {
  suspend fun getRecommendedRooms(page: Int = 1): List<LiveRoomSummary> {
    val sessData = sessionStore.sessData.first()
    val biliJct = sessionStore.biliJct.first()
    val root = apiClient.getJson(
      url = BiliApiEndpoints.LiveRecommend,
      params = mapOf(
        "platform" to "web",
        "page_size" to "30",
        "page" to page.toString(),
      ),
      sessData = sessData,
      biliJct = biliJct,
    ).rootObject()
    root.requireBiliCodeOk("live recommend")

    val list = root.obj("data")?.get("recommend_room_list") as? JsonArray ?: return emptyList()
    return list.mapNotNull { element ->
      val room = element.asObjectOrNull() ?: return@mapNotNull null
      val roomId = room.long("roomid")
      val title = room.string("title")
      if (roomId <= 0L || title.isBlank() || room.boolean("is_ad") || room.boolean("show_ad_icon")) {
        return@mapNotNull null
      }
      LiveRoomSummary(
        roomId = roomId,
        title = title,
        anchorName = room.string("uname"),
        anchorFace = fixImageUrl(room.string("face")),
        coverUrl = fixImageUrl(room.string("cover")),
        areaName = room.string("area_v2_name"),
        online = room.int("online"),
      )
    }
  }
  suspend fun getPlaybackInfo(roomId: Long, title: String): LivePlaybackInfo {
    require(roomId > 0L) { "Invalid live room id" }
    val sessData = sessionStore.sessData.first()
    val biliJct = sessionStore.biliJct.first()
    val root = apiClient.getJson(
      url = BiliApiEndpoints.LiveRoomPlayUrl,
      params = mapOf(
        "cid" to roomId.toString(),
        "qn" to "10000",
        "platform" to "web",
      ),
      sessData = sessData,
      biliJct = biliJct,
    ).rootObject()
    root.requireBiliCodeOk("live playback")
    val streamUrls = (root.obj("data")?.get("durl") as? JsonArray)
      ?.mapNotNull { element ->
        element.asObjectOrNull()?.string("url")?.takeIf { it.isNotBlank() }
      }
      .orEmpty()
    if (streamUrls.isEmpty()) {
      error("Live room returned no playable stream")
    }
    val headers = buildMap {
      put("User-Agent", BiliHeaders.UserAgent)
      put("Referer", "https://live.bilibili.com/")
      put("Origin", "https://live.bilibili.com")
      BiliHeaders.cookie(sessData, biliJct)?.let { cookie ->
        put("Cookie", cookie)
      }
    }
    return LivePlaybackInfo(
      roomId = roomId,
      title = title,
      streamUrls = streamUrls,
      headers = headers,
    )
  }

  private fun fixImageUrl(url: String): String {
    return when {
      url.startsWith("//") -> "https:$url"
      url.startsWith("http://") -> "https://${url.removePrefix("http://")}"
      else -> url
    }
  }
}
