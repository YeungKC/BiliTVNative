package com.kirin.bilitv.core.network

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test

class CommentVideoReferenceTest {
  @Test fun resolvesOnlyVideoReferencesAndDoesNotFollowUntrustedRedirects() = runBlocking {
    val requests = mutableListOf<Request>()
    var location = "https://www.bilibili.com/video/BV1xx411c7mD/?from=comment"
    val client = OkHttpClient.Builder().addInterceptor { chain ->
      requests += chain.request()
      Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(302).message("Found")
        .header("Location", location).body("".toResponseBody()).build()
    }.build()
    try {
      val api = BiliApiClient(client, Json)
      assertEquals("BV1xx411c7mD", api.resolveCommentVideo("BV1xx411c7mD"))
      assertEquals("BV1xx411c7mD", api.resolveCommentVideo(location))
      assertNull(api.resolveCommentVideo("https://example.com/video/BV1xx411c7mD"))
      assertNull(api.resolveCommentVideo("https://b23.tv.example.com/abc"))
      assertTrue(requests.isEmpty())
      assertEquals("BV1xx411c7mD", api.resolveCommentVideo("https://b23.tv/abc"))
      assertEquals("HEAD", requests.single().method)
      assertNull(requests.single().header("Cookie"))
      location = "http://127.0.0.1/video/BV1xx411c7mD"
      assertNull(api.resolveCommentVideo("https://b23.tv/abc"))
      assertEquals(2, requests.size)
    } finally { client.dispatcher.executorService.shutdown() }
  }
}
