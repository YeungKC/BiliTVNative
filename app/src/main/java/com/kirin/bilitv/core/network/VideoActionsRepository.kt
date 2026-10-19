package com.kirin.bilitv.core.network

import com.kirin.bilitv.core.storage.SessionStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

// Read from the server on entry; only acknowledged writes update the detail UI.
data class VideoActionState(val liked: Boolean, val coins: Int, val favorited: Boolean)

internal class VideoActionsRepository(
  private val apiClient: BiliApiClient,
  private val sessionStore: SessionStore,
) {
  suspend fun getState(aid: Long): VideoActionState {
    require(aid > 0)
    val session = sessionStore.session.first()
    check(session.isLoggedIn) { "Sign in required" }
    suspend fun get(url: String) = apiClient.getJson(
      url, mapOf("aid" to aid.toString()), sessData = session.sessData,
    ).rootObject().also { it.requireBiliCodeOk("video action state") }
    val liked = (get(BiliApiEndpoints.VideoLikeStatus)["data"] as? JsonPrimitive)?.intOrNull == 1
    val coins = get(BiliApiEndpoints.VideoCoinStatus).obj("data")?.int("multiply") ?: 0
    val favorited = get(BiliApiEndpoints.VideoFavoriteStatus).obj("data")?.boolean("favoured") == true
    return VideoActionState(liked, coins, favorited)
  }

  suspend fun setLike(aid: Long, liked: Boolean) {
    require(aid > 0)
    post(BiliApiEndpoints.VideoLike, mapOf("aid" to "$aid", "like" to if (liked) "1" else "2"))
  }

  suspend fun addCoins(aid: Long, count: Int) {
    require(aid > 0 && count in 1..2)
    post(BiliApiEndpoints.VideoCoin, mapOf("aid" to "$aid", "multiply" to "$count", "select_like" to "1"))
  }

  suspend fun setFavorite(aid: Long, folderId: Long, added: Boolean) {
    require(aid > 0 && folderId > 0)
    post(BiliApiEndpoints.VideoFavorite, mapOf(
      "rid" to "$aid", "type" to "2",
      (if (added) "add_media_ids" else "del_media_ids") to "$folderId",
    ))
  }

  private suspend fun post(url: String, params: Map<String, String>) {
    val session = sessionStore.session.first()
    check(session.isLoggedIn && !session.biliJct.isNullOrBlank()) { "Sign in required" }
    val root = apiClient.postFormJson(
      url, params + ("csrf" to session.biliJct.orEmpty()),
      sessData = session.sessData, biliJct = session.biliJct,
    ).rootObject()
    check((root["code"] as? JsonPrimitive)?.intOrNull != null) { "Invalid action response" }
    root.requireBiliCodeOk("video action")
  }
}
