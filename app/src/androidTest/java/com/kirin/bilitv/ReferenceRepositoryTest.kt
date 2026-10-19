package com.kirin.bilitv

import com.kirin.bilitv.core.auth.*
import com.kirin.bilitv.core.model.RankingCategory
import com.kirin.bilitv.core.network.*
import com.kirin.bilitv.core.storage.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ReferenceRepositoryTest {
  @get:Rule val preferences = IsolatedPreferencesRule()

  @Test fun signedListsAndSubscriptionPagesPreserveTheirRouteIdentity() = runBlocking {
    val session = SessionStore(preferences.dataStore)
    session.saveSession("fixture-session", "fixture-csrf")
    session.saveUserProfile(123, null, "Fixture", false)
    val requests = mutableListOf<Request>()
    val client = OkHttpClient.Builder().addInterceptor { chain ->
      val request = chain.request()
      requests += request
      val body = when (request.url.encodedPath) {
        "/x/web-interface/nav" -> """{"code":0,"data":{"wbi_img":{"img_url":"https://i0.hdslb.com/bfs/wbi/abcdefghijklmnopqrstuvwxyz012345.png","sub_url":"https://i0.hdslb.com/bfs/wbi/ABCDEFGHIJKLMNOPQRSTUVWXYZ012345.png"}}}"""
        "/x/web-interface/popular/series/list" -> """{"code":0,"data":{"list":[{"number":12,"name":"Week 12","subject":"Topic"}]}}"""
        "/x/web-interface/popular/series/one", "/x/web-interface/ranking/v2" -> """{"code":0,"data":{"list":[{"bvid":"BV1xx411c7mD","title":"Video"}]}}"""
        "/pgc/web/rank/list" -> """{"code":0,"result":{"list":[{"season_id":42,"title":"Season"}]}}"""
        "/x/v3/fav/folder/collected/list" -> """{"code":0,"data":{"list":[{"id":99,"mid":456,"title":"Collection","media_count":45}]}}"""
        "/x/space/fav/season/list" -> """{"code":0,"data":{"medias":[{"bvid":"BV1xx411c7mD","title":"Video"}]}}"""
        else -> error("Unexpected route")
      }
      Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK").body(body.toResponseBody()).build()
    }.build()
    try {
      val api = BiliApiClient(client, Json)
      val repository = VideoRepository(api, WbiKeyRepository(api, WbiKeyStore(preferences.dataStore)), WbiSigner(), session)
      assertEquals("Week 12 · Topic", repository.getWeeklyVideos().first)
      assertEquals(1, repository.getRankingVideos().size)
      assertEquals(42L, repository.getRankingVideos(RankingCategory.Bangumi).single().seasonId)
      val subscription = repository.getFavoriteSubscriptions().single()
      assertTrue(subscription.subscription)
      assertEquals(1, repository.getFavoriteVideos(subscription, page = 2).size)
      val pageRequest = requests.last()
      assertEquals("99", pageRequest.url.queryParameter("season_id"))
      assertEquals("2", pageRequest.url.queryParameter("pn"))
      for (request in requests.filter { it.url.encodedPath.contains("series/") || it.url.encodedPath.endsWith("ranking/v2") }) {
        assertEquals(BiliHeaders.UserAgent, request.header("User-Agent"))
        assertEquals(32, request.url.queryParameter("w_rid")?.length)
      }
    } finally { client.dispatcher.executorService.shutdown() }
  }
}
