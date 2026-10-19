package com.kirin.bilitv.core.network

import com.kirin.bilitv.core.model.WatchLaterItem
import com.kirin.bilitv.core.storage.SessionStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray

internal class WatchLaterRepository(
  private val apiClient: BiliApiClient,
  private val sessionStore: SessionStore,
) {
  suspend fun getItems(): List<WatchLaterItem> {
    val sessData = sessionStore.sessData.first()
    if (sessData.isNullOrBlank()) return emptyList()

    val biliJct = sessionStore.biliJct.first()
    val root = apiClient.getJson(
      url = BiliApiEndpoints.WatchLater,
      sessData = sessData,
      biliJct = biliJct,
    ).rootObject()
    root.requireBiliCodeOk("watch later")

    val list = root.obj("data")?.get("list") as? JsonArray ?: return emptyList()
    return list.mapNotNull { element ->
      val item = element.asObjectOrNull() ?: return@mapNotNull null
      val aid = item.long("aid")
      val bvid = item.string("bvid")
      if (aid <= 0L || bvid.isBlank()) return@mapNotNull null
      val video = VideoSummaryMappers.fromArchive(item).copy(
        cid = item.long("cid"),
        progress = item.int("progress").coerceAtLeast(0),
      )
      WatchLaterItem(aid = aid, video = video)
    }
  }

  suspend fun add(bvid: String): Boolean {
    val sessData = sessionStore.sessData.first()
    val biliJct = sessionStore.biliJct.first()
    if (sessData.isNullOrBlank() || biliJct.isNullOrBlank() || bvid.isBlank()) return false

    val root = apiClient.postFormJson(
      url = BiliApiEndpoints.WatchLaterAdd,
      params = mapOf(
        "bvid" to bvid,
        "csrf" to biliJct,
      ),
      sessData = sessData,
      biliJct = biliJct,
    ).rootObject()
    root.requireBiliCodeOk("watch later add")
    return true
  }

  suspend fun delete(aid: Long): Boolean {
    val sessData = sessionStore.sessData.first()
    val biliJct = sessionStore.biliJct.first()
    if (sessData.isNullOrBlank() || biliJct.isNullOrBlank() || aid <= 0L) return false

    val root = apiClient.postFormJson(
      url = BiliApiEndpoints.WatchLaterDelete,
      params = mapOf(
        "aid" to aid.toString(),
        "csrf" to biliJct,
      ),
      sessData = sessData,
      biliJct = biliJct,
    ).rootObject()
    root.requireBiliCodeOk("watch later delete")
    return true
  }
}
