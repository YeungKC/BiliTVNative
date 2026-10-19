package com.kirin.bilitv.core.network

import com.kirin.bilitv.core.player.PlaybackEpisode
import com.kirin.bilitv.core.player.PlaybackRequest
import com.kirin.bilitv.core.player.PlaybackVideoMetadata
import com.kirin.bilitv.core.storage.SessionStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

internal class SeasonRepository(private val apiClient: BiliApiClient, private val sessionStore: SessionStore) {
  suspend fun getMetadata(request: PlaybackRequest): PlaybackVideoMetadata {
    require(request.episodeId > 0 || request.seasonId > 0)
    val result = get(if (request.episodeId > 0) mapOf("ep_id" to "${request.episodeId}")
      else mapOf("season_id" to "${request.seasonId}"))
    val episodes = episodes(result)
    val episode = (if (request.episodeId > 0) episodes.firstOrNull { it.long("id") == request.episodeId } else episodes.firstOrNull())
      ?: error("Episode unavailable")
    val owner = result.obj("up_info")
    return PlaybackVideoMetadata(
      aid = episode.long("aid"), bvid = episode.string("bvid"), cid = episode.long("cid"),
      title = episode.string("share_copy").ifBlank { request.title },
      ownerName = owner?.string("uname").orEmpty().ifBlank { result.string("title") },
      ownerFace = owner?.string("avatar").orEmpty(), ownerMid = owner?.long("mid") ?: 0,
      viewCount = BiliNumberParser.toInt(result.obj("stat")?.get("views")),
      danmakuCount = BiliNumberParser.toInt(result.obj("stat")?.get("danmakus")), pubdate = episode.long("pubdate"),
      likeCount = BiliNumberParser.toInt(result.obj("stat")?.get("likes")),
      coinCount = BiliNumberParser.toInt(result.obj("stat")?.get("coins")),
      favoriteCount = BiliNumberParser.toInt(result.obj("stat")?.get("favorites")),
      followerCount = owner?.get("follower")?.let { BiliNumberParser.toInt(it) },
      durationSeconds = episode.int("duration") / 1000,
      description = result.string("evaluate"), coverUrl = episode.string("cover"),
      pages = episodes.mapIndexed { index, item ->
        PlaybackEpisode(
          cid = item.long("cid"), page = index + 1,
          title = listOf(item.string("title"), item.string("long_title")).filter(String::isNotBlank).joinToString(" · "),
          durationSeconds = item.int("duration") / 1000,
          bvid = item.string("bvid"), aid = item.long("aid"), episodeId = item.long("id"),
          cover = VideoSummaryMappers.fixPicUrl(item.string("cover")),
        )
      },
    )
  }

  private suspend fun get(params: Map<String, String>): JsonObject {
    val session = sessionStore.session.first()
    val root = apiClient.getJson(BiliApiEndpoints.SeasonView, params, session.sessData, session.biliJct).rootObject()
    root.requireBiliCodeOk("season")
    return root.obj("result") ?: error("Season unavailable")
  }

  private fun episodes(result: JsonObject): List<JsonObject> =
    ((result["episodes"] as? JsonArray).orEmpty() +
      (result["section"] as? JsonArray).orEmpty().flatMap {
        (it.asObjectOrNull()?.get("episodes") as? JsonArray).orEmpty()
      }).mapNotNull { it.asObjectOrNull() }
      .filter { it.long("id") > 0 && it.long("cid") > 0 && it.string("bvid").isNotBlank() }
      .distinctBy { it.long("id") }
}
