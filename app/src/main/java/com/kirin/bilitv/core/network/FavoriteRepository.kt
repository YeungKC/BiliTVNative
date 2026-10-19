package com.kirin.bilitv.core.network

import com.kirin.bilitv.core.model.FavoriteFolder
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.storage.SessionStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray

internal class FavoriteRepository(
  private val apiClient: BiliApiClient,
  private val sessionStore: SessionStore,
) {
  suspend fun getFolders(aid: Long? = null): List<FavoriteFolder> {
    val session = sessionStore.session.first()
    val sessData = session.sessData
    val mid = session.mid
    if (sessData.isNullOrBlank() || mid == null || mid <= 0L) {
      return emptyList()
    }

    val root = apiClient.getJson(
      url = BiliApiEndpoints.FavoriteFolders,
      params = buildMap {
        put("up_mid", mid.toString())
        if (aid != null && aid > 0) { put("rid", aid.toString()); put("type", "2") }
      },
      sessData = sessData,
      biliJct = session.biliJct,
    ).rootObject()
    root.requireBiliCodeOk("favorite folders")

    val list = root.obj("data")?.get("list") as? JsonArray ?: return emptyList()
    return list
      .mapNotNull { item ->
        val folder = item.asObjectOrNull() ?: return@mapNotNull null
        val mediaId = folder.long("id").takeIf { it > 0L }
          ?: folder.long("media_id").takeIf { it > 0L }
          ?: return@mapNotNull null
        FavoriteFolder(
          mediaId = mediaId,
          title = folder.string("title").ifBlank { "收藏夹" },
          mediaCount = folder.int("media_count").coerceAtLeast(0),
          containsVideo = folder.int("fav_state") == 1,
        )
      }
      .distinctBy(FavoriteFolder::mediaId)
  }

  suspend fun getSubscriptions(): List<FavoriteFolder> {
    val session = sessionStore.session.first()
    if (!session.isLoggedIn) return emptyList()
    val root = apiClient.getJson(BiliApiEndpoints.FavoriteSubscriptions,
      mapOf("up_mid" to session.mid.toString(), "pn" to "1", "ps" to "100", "platform" to "web"),
      session.sessData).rootObject()
    root.requireBiliCodeOk("favorite subscriptions")
    return (root.obj("data")?.get("list") as? JsonArray).orEmpty().mapNotNull { element ->
      val item = element.asObjectOrNull() ?: return@mapNotNull null
      if (item.long("mid") == 0L || item.long("id") <= 0L) return@mapNotNull null
      FavoriteFolder(item.long("id"), item.string("title"), item.int("media_count"), subscription = true)
    }
  }

  suspend fun getVideos(mediaId: Long, page: Int = 1, subscription: Boolean = false): List<VideoSummary> {
    if (mediaId <= 0L) return emptyList()
    val session = sessionStore.session.first()
    val sessData = session.sessData
    if (sessData.isNullOrBlank()) return emptyList()

    val root = apiClient.getJson(
      url = if (subscription) BiliApiEndpoints.FavoriteSubscriptionVideos else BiliApiEndpoints.FavoriteResources,
      params = mapOf(
        (if (subscription) "season_id" else "media_id") to mediaId.toString(),
        "ps" to "30",
        "pn" to page.coerceAtLeast(1).toString(),
        "platform" to "web",
      ),
      sessData = sessData,
      biliJct = session.biliJct,
    ).rootObject()
    root.requireBiliCodeOk("favorite resources")

    val medias = root.obj("data")?.get("medias") as? JsonArray ?: return emptyList()
    return medias
      .mapNotNull { it.asObjectOrNull() }
      .map(VideoSummaryMappers::fromFavoriteMedia)
      .filter { it.bvid.isNotBlank() || it.seasonId > 0 }
  }
}
