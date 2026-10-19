package com.kirin.bilitv.ui.detail

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import com.kirin.bilitv.IsolatedPreferencesRule
import com.kirin.bilitv.core.auth.WbiKeyRepository
import com.kirin.bilitv.core.auth.WbiSigner
import com.kirin.bilitv.core.network.*
import com.kirin.bilitv.core.player.PlaybackVideoMetadata
import com.kirin.bilitv.core.storage.SessionStore
import com.kirin.bilitv.core.storage.WbiKeyStore
import com.kirin.bilitv.ui.theme.BiliTvTheme
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class VideoDetailActionsTest {
  @get:Rule val preferences = IsolatedPreferencesRule()
  @get:Rule val composeRule = createComposeRule()

  @Test
  fun cancelDoesNotWriteAndConfirmedCoinUsesIsolatedSession() {
    val session = SessionStore(preferences.dataStore)
    val writes = CopyOnWriteArrayList<Request>()
    val reads = CopyOnWriteArrayList<String>()
    val client = OkHttpClient.Builder().addInterceptor { chain ->
      val request = chain.request()
      if (request.method == "GET") reads.add(request.url.encodedPath)
      val body = if (request.method == "POST") {
        writes.add(request)
        """{"code":0,"data":{}}"""
      } else when (request.url.encodedPath) {
        "/x/web-interface/archive/has/like" -> """{"code":0,"data":0}"""
        "/x/web-interface/archive/coins" -> """{"code":0,"data":{"multiply":0}}"""
        "/x/v2/fav/video/favoured" -> """{"code":0,"data":{"favoured":false}}"""
        "/x/relation" -> """{"code":0,"data":{"attribute":0}}"""
        else -> error("Unexpected request")
      }
      Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .body(body.toResponseBody()).build()
    }.build()
    val api = BiliApiClient(client, Json)
    val repository = VideoRepository(api, WbiKeyRepository(api, WbiKeyStore(preferences.dataStore)), WbiSigner(), session)
    runBlocking { session.saveSession("isolated-session", "isolated-csrf") }
    try {
      composeRule.setContent {
        BiliTvTheme {
          VideoDetailActions(PlaybackVideoMetadata(
            aid = 123, bvid = "BVtest", cid = 456, title = "Video", ownerName = "Author", ownerFace = "",
            ownerMid = 789, viewCount = 0, danmakuCount = 0, pubdate = 0, pages = emptyList(),
          ), true, repository)
        }
      }
      composeRule.waitUntil(5_000) { reads.size >= 4 }
      composeRule.onNodeWithContentDescription("投币").performClick()
      composeRule.onNodeWithText("投币并点赞").assertExists()
      composeRule.onNodeWithText("取消").performClick()
      assertTrue(writes.isEmpty())
      composeRule.onNodeWithContentDescription("投币").performClick()
      composeRule.onNodeWithText("投 1 枚硬币").performClick()
      composeRule.waitUntil(5_000) { writes.size == 1 }
      composeRule.onNodeWithText("已投币").assertExists()
      val request = writes.single()
      assertEquals("/x/web-interface/coin/add", request.url.encodedPath)
      val form = request.body as FormBody
      val params = (0 until form.size).associate { form.name(it) to form.value(it) }
      assertEquals(mapOf("aid" to "123", "multiply" to "1", "select_like" to "1", "csrf" to "isolated-csrf"), params)
      assertTrue(request.header("Cookie").orEmpty().contains("SESSDATA=isolated-session"))
      assertTrue(runBlocking { runCatching { VideoActionsRepository(api, session).addCoins(123, 3) }.isFailure })
      assertEquals(1, writes.size)
    } finally {
      runBlocking { session.clearSession() }
      client.dispatcher.executorService.shutdown()
    }
  }

  @Test fun followKeepsFocusAndShowsSkeletonDuringReadAndWrite() {
    val readGate = java.util.concurrent.CountDownLatch(1)
    val writeGate = java.util.concurrent.CountDownLatch(1)
    val writes = java.util.concurrent.atomic.AtomicInteger(0)
    val session = SessionStore(preferences.dataStore)
    runBlocking { session.saveSession("isolated-session", "isolated-csrf") }
    val client = OkHttpClient.Builder().addInterceptor { chain ->
      val request = chain.request()
      if (request.method == "POST") {
        writes.incrementAndGet()
        check(writeGate.await(15, java.util.concurrent.TimeUnit.SECONDS))
      } else check(readGate.await(15, java.util.concurrent.TimeUnit.SECONDS))
      Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .body("""{"code":0,"data":{"attribute":0}}""".toResponseBody()).build()
    }.build()
    val api = BiliApiClient(client, Json)
    val repository = VideoRepository(api, WbiKeyRepository(api, WbiKeyStore(preferences.dataStore)), WbiSigner(), session)
    try {
      composeRule.setContent { BiliTvTheme { OwnerFollowAction(789, repository, true) } }
      composeRule.onNodeWithTag("detail_action_loading", useUnmergedTree = true).assertIsDisplayed()
      readGate.countDown()
      composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("关注").fetchSemanticsNodes().isNotEmpty() }
      composeRule.onNodeWithText("关注").performSemanticsAction(SemanticsActions.RequestFocus) { it() }
      composeRule.onNodeWithText("关注").performClick()
      composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("detail_action_loading", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
      composeRule.onNodeWithContentDescription("关注").assertIsFocused().performClick()
      writeGate.countDown()
      composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("已关注").fetchSemanticsNodes().isNotEmpty() }
      composeRule.onNodeWithText("已关注").assertIsFocused()
      assertEquals(1, writes.get())
    } finally {
      readGate.countDown(); writeGate.countDown()
      client.dispatcher.executorService.shutdown()
    }
  }

  @Test fun playerInteractionButtonsLeaveRoomForFocus() {
    val client = OkHttpClient()
    val api = BiliApiClient(client, Json)
    val repository = VideoRepository(api, WbiKeyRepository(api, WbiKeyStore(preferences.dataStore)), WbiSigner(), SessionStore(preferences.dataStore))
    try {
      composeRule.setContent { BiliTvTheme {
        com.kirin.bilitv.ui.player.PlayerInteractionPanel(null, repository, false,
          androidx.compose.ui.Modifier.width(com.kirin.bilitv.ui.theme.BiliSizing.PlayerInteractionPanelWidth)
            .padding(com.kirin.bilitv.ui.theme.BiliSpacing.Xl))
      } }
      val follow = composeRule.onNodeWithContentDescription("关注").fetchSemanticsNode().boundsInRoot
      val like = composeRule.onNodeWithContentDescription("点赞").fetchSemanticsNode().boundsInRoot
      assertTrue("Interaction buttons need space for their focused scale: $follow, $like",
        like.left - follow.right >= with(composeRule.density) { com.kirin.bilitv.ui.theme.BiliSpacing.Xl.toPx() })
    } finally { client.dispatcher.executorService.shutdown() }
  }

  @Test
  fun serverRejectionDoesNotReportSuccessfulWrite() = runBlocking {
    val session = SessionStore(preferences.dataStore)
    session.saveSession("isolated-session", "isolated-csrf")
    val client = OkHttpClient.Builder().addInterceptor { chain ->
      Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .body("""{"code":-400,"message":"Rejected"}""".toResponseBody()).build()
    }.build()
    try {
      assertTrue(runCatching { VideoActionsRepository(BiliApiClient(client, Json), session).setLike(123, true) }.isFailure)
    } finally {
      session.clearSession()
      client.dispatcher.executorService.shutdown()
    }
  }
}
