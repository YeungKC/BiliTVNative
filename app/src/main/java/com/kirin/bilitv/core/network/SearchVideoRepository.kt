package com.kirin.bilitv.core.network

import com.kirin.bilitv.core.auth.WbiKeyRepository
import com.kirin.bilitv.core.auth.WbiSigner
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.model.SearchResults
import com.kirin.bilitv.core.model.SearchSeason
import com.kirin.bilitv.core.model.SearchUser
import com.kirin.bilitv.core.storage.SessionStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

internal class SearchVideoRepository(
  private val apiClient: BiliApiClient,
  private val wbiKeyRepository: WbiKeyRepository,
  private val wbiSigner: WbiSigner,
  private val sessionStore: SessionStore,
) {
  suspend fun searchVideos(
    keyword: String,
    page: Int,
    order: String,
  ): List<VideoSummary> {
    if (keyword.isBlank()) return emptyList()

    val sessData = sessionStore.sessData.first()
    val keys = wbiKeyRepository.ensureKeys(sessData)
    val params = mutableMapOf(
      "keyword" to keyword,
      "search_type" to "video",
      "page" to page.toString(),
      "pagesize" to "20",
      "order" to order,
    )

    val signedParams = if (keys != null) {
      wbiSigner.sign(params, keys.imgKey, keys.subKey)
    } else {
      params
    }

    val result = runCatching {
      val signedRoot = apiClient.getJson(
        url = BiliApiEndpoints.Search,
        params = signedParams,
        sessData = sessData,
      ).rootObject()
      signedRoot.requireBiliCodeOk("search")
      signedRoot.searchResultOrNull()
    }.getOrNull()
      ?: runCatching {
        val unsignedRoot = apiClient.getJson(
          url = BiliApiEndpoints.Search,
          params = params,
        ).rootObject()
        unsignedRoot.requireBiliCodeOk("search fallback")
        unsignedRoot.searchResultOrNull()
      }.getOrNull()
      ?: return emptyList()

    return result
      .mapNotNull { it.asObjectOrNull() }
      .filter { it.string("bvid").isNotBlank() }
      .map(VideoSummaryMappers::fromSearch)
  }

  suspend fun searchAll(keyword: String): SearchResults {
    if (keyword.isBlank()) return SearchResults()
    val session = sessionStore.session.first()
    val root = apiClient.getJson(
      BiliApiEndpoints.SearchAll, mapOf("keyword" to keyword.trim()),
      sessData = session.sessData, biliJct = session.biliJct,
    ).rootObject()
    root.requireBiliCodeOk("comprehensive search")
    val params = mapOf("keyword" to keyword.trim(), "search_type" to "live")
    val keys = wbiKeyRepository.ensureKeys(session.sessData)
    val live = apiClient.getJson(BiliApiEndpoints.Search,
      if (keys == null) params else wbiSigner.sign(params, keys.imgKey, keys.subKey), session.sessData).rootObject()
    live.requireBiliCodeOk("live search")
    val rooms = (live.obj("data")?.obj("result")?.get("live_room") as? JsonArray).orEmpty()
      .mapNotNull { it.asObjectOrNull() }.mapNotNull { item ->
        val roomId = item.long("roomid").takeIf { it > 0 } ?: return@mapNotNull null
        com.kirin.bilitv.core.model.LiveRoomSummary(roomId, VideoSummaryMappers.stripHtmlTags(item.string("title")),
          item.string("uname"), VideoSummaryMappers.fixPicUrl(item.string("uface")),
          VideoSummaryMappers.fixPicUrl(item.string("user_cover").ifBlank { item.string("cover") }),
          item.string("area_v2_name"), item.int("online"))
      }
    return parseSearchResults(root.obj("data") ?: JsonObject(emptyMap())).copy(liveRooms = rooms)
  }

  suspend fun getSearchSuggestions(keyword: String): List<String> {
    if (keyword.isBlank()) return emptyList()

    val root = apiClient.getJson(
      url = BiliApiEndpoints.SearchSuggest,
      params = mapOf(
        "term" to keyword,
        "main_ver" to "v1",
        "highlight" to "",
      ),
    ).rootObject()
    root.requireBiliCodeOk("search suggestions")

    val tags = root.obj("result")?.get("tag") as? JsonArray ?: return emptyList()
    return tags
      .mapNotNull { it.asObjectOrNull()?.string("value") }
      .filter { it.isNotBlank() }
  }

  private fun JsonObject.searchResultOrNull(): JsonArray? {
    return obj("data")?.get("result") as? JsonArray
  }

}

internal fun parseSearchResults(data: JsonObject): SearchResults {
  val sections = (data["result"] as? JsonArray).orEmpty().mapNotNull { it.asObjectOrNull() }
  fun entries(type: String) = sections.filter { it.string("result_type") == type }
    .flatMap { (it["data"] as? JsonArray).orEmpty() }.mapNotNull { it.asObjectOrNull() }
  fun seasons(type: String) = entries(type).mapNotNull {
    val id = it.long("season_id").takeIf { id -> id > 0 } ?: return@mapNotNull null
    SearchSeason(id, VideoSummaryMappers.stripHtmlTags(it.string("title")), VideoSummaryMappers.fixPicUrl(it.string("cover")), it.string("styles"))
  }.distinctBy { it.seasonId }
  return SearchResults(
    videos = entries("video").map(VideoSummaryMappers::fromSearch).filter { it.bvid.isNotBlank() }
      .distinctBy { it.bvid },
    bangumi = seasons("media_bangumi"), movies = seasons("media_ft"),
    users = entries("bili_user").mapNotNull {
      val mid = it.long("mid").takeIf { id -> id > 0 } ?: return@mapNotNull null
      SearchUser(mid, VideoSummaryMappers.stripHtmlTags(it.string("uname")), VideoSummaryMappers.fixPicUrl(it.string("upic")), it.string("usign"))
    }.distinctBy { it.mid },
  )
}
