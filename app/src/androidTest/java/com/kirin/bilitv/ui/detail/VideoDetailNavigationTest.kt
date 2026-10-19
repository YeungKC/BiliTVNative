package com.kirin.bilitv.ui.detail

import androidx.compose.ui.test.*
import com.kirin.bilitv.ui.player.PlayerSharedOverlay
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.input.key.Key
import androidx.test.platform.app.InstrumentationRegistry
import com.kirin.bilitv.IsolatedPreferencesRule
import com.kirin.bilitv.core.auth.*
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.network.*
import com.kirin.bilitv.core.player.*
import com.kirin.bilitv.core.storage.*
import com.kirin.bilitv.ui.theme.BiliTvTheme
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Rule
import org.junit.Test

class VideoDetailNavigationTest {
  @get:Rule val preferences = IsolatedPreferencesRule()
  @get:Rule val composeRule = createComposeRule()

  @Test fun authorDescriptionAndCommentReturnToTheirEntry() {
    val title = "这是一个需要换行显示的视频标题，中文上下两行应当保留清楚的间距。".repeat(3)
    val description = "这块人行道水雷童年竟然坑垮过我们好像从未仔细观察，原来它背后还有这样丰富的故事与历史！\n希望Samtalk的内容能给你启发和思考（看到请查看标题）"
    val session = SessionStore(preferences.dataStore)
    runBlocking { session.saveDeviceCookies("fixture-device", null) }
    val metadataReady = java.util.concurrent.CountDownLatch(1)
    val relatedRequests = java.util.concurrent.atomic.AtomicInteger()
    val requests = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicInteger>()
    val client = OkHttpClient.Builder().addInterceptor { chain ->
      requests.computeIfAbsent(chain.request().url.encodedPath) { java.util.concurrent.atomic.AtomicInteger() }.incrementAndGet()
      if (chain.request().url.encodedPath == "/x/web-interface/archive/related") relatedRequests.incrementAndGet()
      if (chain.request().url.encodedPath == "/x/web-interface/wbi/view/detail") {
        check(metadataReady.await(10, java.util.concurrent.TimeUnit.SECONDS))
      }
      val body = when (chain.request().url.encodedPath) {
        "/x/web-interface/wbi/view/detail" -> """{"code":0,"data":{"Card":{"follower":42},"View":{"aid":123,"bvid":"BV1xx411c7mD","cid":456,"title":"$title","desc":${kotlinx.serialization.json.JsonPrimitive(description)},"owner":{"mid":789,"name":"Author"},"stat":{"like":22918,"coin":3004,"favorite":11841},"pages":[{"cid":456,"page":1,"part":"Part 1"}]}}}"""
        "/x/web-interface/archive/related" -> """{"code":0,"data":[]}"""
        "/x/v2/reply/main" -> """{"code":0,"data":{"replies":[{"rpid":1,"member":{"uname":"Reader"},"content":{"message":"Comment body"},"replies":[{"rpid":2,"member":{"uname":"Replier"},"content":{"message":"Nested reply"}}]}]}}"""
        "/x/space/wbi/acc/info" -> """{"code":0,"data":{"mid":789,"name":"Author","sign":"Profile signature"}}"""
        "/x/space/wbi/arc/search" -> """{"code":0,"data":{"list":{"vlist":[]}}}"""
        "/x/web-interface/nav" -> """{"code":0,"data":{}}"""
        else -> error("Unexpected request: ${chain.request().url.encodedPath}")
      }
      Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .body(body.toResponseBody()).build()
    }.build()
    val api = BiliApiClient(client, Json)
    val wbi = WbiKeyRepository(api, WbiKeyStore(preferences.dataStore))
    val repository = VideoRepository(api, wbi, WbiSigner(), session)
    val playback = PlaybackRepository(api, wbi, WbiSigner(), session, CodecCapabilityProbe(),
      PlaybackProgressStore(InstrumentationRegistry.getInstrumentation().targetContext))
    val video = VideoSummary("BV1xx411c7mD", title, "", "Author", "", 789, 0, 0, 0, 0, "")
    val navigation = com.kirin.bilitv.ui.shell.AppShellNavigationViewModel()
    navigation.openDetail(video)
    val retained = navigation.state.value.details.single().pageState
    val showing = androidx.compose.runtime.mutableStateOf(true)
    try {
      composeRule.setContent {
        val savedState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
        BiliTvTheme { if (showing.value) savedState.SaveableStateProvider("detail") {
          VideoDetailScreen(video, PlaybackRequest(video.bvid, 456, video.title), playback, repository, false,
            { _, _ -> }, {}, {}, pageState = retained)
        } }
      }
      val playBefore = composeRule.onNodeWithContentDescription("播放").getUnclippedBoundsInRoot()
      val summaryBefore = composeRule.onNodeWithTag("detail_summary").getUnclippedBoundsInRoot()
      val previewBefore = composeRule.onNodeWithText("暂无简介").getUnclippedBoundsInRoot()
      metadataReady.countDown()
      composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText(description).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
      composeRule.waitForIdle()
      org.junit.Assert.assertEquals("Related videos should load once", 1, relatedRequests.get())
      val playAfter = composeRule.onNodeWithContentDescription("播放").getUnclippedBoundsInRoot()
      org.junit.Assert.assertEquals("Metadata must not move the play action; preview before=$previewBefore after=${composeRule.onNodeWithText(description).getUnclippedBoundsInRoot()}", playBefore.top, playAfter.top)
      val summaryAfter = composeRule.onNodeWithTag("detail_summary").getUnclippedBoundsInRoot()
      org.junit.Assert.assertEquals("Metadata must not resize the summary", summaryBefore.bottom - summaryBefore.top,
        summaryAfter.bottom - summaryAfter.top)
      composeRule.onNodeWithText(title).assertTopPositionInRootIsEqualTo(
        com.kirin.bilitv.ui.theme.BiliSizing.TvSafeAreaVerticalPadding + com.kirin.bilitv.ui.theme.BiliSizing.DetailSummaryTopPadding,
      )
      val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
      composeRule.onNodeWithText(title).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
      val layout = layouts.single()
      org.junit.Assert.assertEquals(2, layout.lineCount)
      org.junit.Assert.assertTrue("Wrapped title baselines need breathing room",
        layout.getLineBaseline(1) - layout.getLineBaseline(0) >=
          with(composeRule.density) { com.kirin.bilitv.ui.theme.BiliTypography.DetailTitle.toPx() * 1.2f })
      composeRule.waitUntil(5_000) { retained.comments.value != null }
      composeRule.runOnIdle { showing.value = false }
      composeRule.waitForIdle()
      composeRule.runOnIdle { showing.value = true }
      composeRule.onNodeWithText(description).assertExists()
      composeRule.runOnIdle {
        org.junit.Assert.assertEquals(1, requests.getValue("/x/web-interface/wbi/view/detail").get())
        org.junit.Assert.assertEquals(1, requests.getValue("/x/v2/reply/main").get())
        org.junit.Assert.assertEquals(1, relatedRequests.get())
      }
      composeRule.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
      composeRule.onNodeWithText("Author").assertIsFocused().performClick()
      composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("Profile signature").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
      composeRule.waitUntil(5_000) { retained.upSpaceFor(789).videos != null }
      InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
      composeRule.onNodeWithText("Author").assertIsFocused().performClick()
      composeRule.waitUntil(5_000) { retained.upSpaceFor(789).videos != null }
      composeRule.onNodeWithText("Profile signature").assertExists()
      composeRule.runOnIdle {
        org.junit.Assert.assertEquals(1, requests.getValue("/x/space/wbi/acc/info").get())
        org.junit.Assert.assertEquals(1, requests.getValue("/x/space/wbi/arc/search").get())
      }
      InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
      composeRule.onNodeWithText("Author").assertIsFocused()
      composeRule.onNodeWithText(description).performClick()
      composeRule.onNodeWithText("简介").assertExists()
      InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
      composeRule.onNodeWithText(description).assertIsFocused()
      composeRule.onNodeWithContentDescription("评论").assertIsDisplayed().performClick()
      composeRule.onNodeWithTag("detail_comments_heading").assertIsFocused()
      composeRule.onNodeWithText("Comment body").performClick()
      composeRule.onNodeWithText("Nested reply").performClick()
      composeRule.onNodeWithText("Replier").assertExists()
      InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
      composeRule.onNodeWithText("Nested reply").assertIsFocused()
      InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
      composeRule.onNodeWithText("Comment body").assertIsFocused()
    } finally { metadataReady.countDown(); client.dispatcher.executorService.shutdown() }
  }
  @Test fun returningFromDetailKeepsFollowingItemsAndFocus() {
    val session = SessionStore(preferences.dataStore)
    runBlocking { session.saveSession("fixture-session", null) }
    val requests = java.util.concurrent.atomic.AtomicInteger()
    val client = OkHttpClient.Builder().addInterceptor { chain ->
      val version = requests.incrementAndGet()
      val items = (0..11).joinToString(",") { index ->
        """{"modules":{"module_author":{"name":"Author"},"module_dynamic":{"major":{"type":"MAJOR_TYPE_ARCHIVE","archive":{"bvid":"BVtest$index","title":"Following item $version-$index"}}}}}"""
      }
      val body = """{"code":0,"data":{"has_more":false,"items":[$items]}}"""
      Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .body(body.toResponseBody()).build()
    }.build()
    val api = BiliApiClient(client, Json)
    val repository = VideoRepository(api, WbiKeyRepository(api, WbiKeyStore(preferences.dataStore)), WbiSigner(), session)
    val feed = com.kirin.bilitv.ui.feed.DynamicFeedViewModel(repository)
    val focus = com.kirin.bilitv.ui.feed.UserFeedFocusState()
    val shellFocus = com.kirin.bilitv.ui.shell.AppShellFocusState()
    val destination = com.kirin.bilitv.ui.shell.AppDestination.Dynamic
    val showing = androidx.compose.runtime.mutableStateOf(true)
    try {
      composeRule.setContent { BiliTvTheme {
        if (showing.value) com.kirin.bilitv.ui.feed.DynamicFeedScreen(
          feed, true, focus, true, 0, shellFocus.dynamicFocusRequester,
          shellFocus.restoreFocusRequestKeyFor(destination),
          { shellFocus.clearFocusRestoreRequest(destination, it) }, { true }, { showing.value = false },
        )
      } }
      composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("Following item 1-5").fetchSemanticsNodes().isNotEmpty() }
      composeRule.onNodeWithText("Following item 1-5").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
      composeRule.onNodeWithText("Following item 1-5").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
      composeRule.waitForIdle()
      composeRule.runOnIdle { org.junit.Assert.assertFalse("Card must open detail", showing.value) }
      composeRule.onNodeWithText("Following item 1-5").assertDoesNotExist()
      composeRule.runOnIdle {
        shellFocus.requestContentFocusRestore(destination)
        showing.value = true
      }
      composeRule.waitForIdle()
      composeRule.mainClock.advanceTimeBy(500)
      composeRule.waitForIdle()
      org.junit.Assert.assertEquals("Detail return must not reload the following feed", 1, requests.get())
      composeRule.onNodeWithText("Following item 1-5").assertIsFocused()
    } finally { client.dispatcher.executorService.shutdown() }
  }

  @Test fun playerUpEntryOpensFullProfileAndReturns() {
    val session = SessionStore(preferences.dataStore)
    runBlocking { session.saveDeviceCookies("fixture-device", null) }
    val client = OkHttpClient.Builder().addInterceptor { chain ->
      val body = when (chain.request().url.encodedPath) {
        "/x/space/wbi/acc/info" -> """{"code":0,"data":{"mid":789,"name":"Author","sign":"Full UP profile"}}"""
        "/x/space/wbi/arc/search" -> """{"code":0,"data":{"list":{"vlist":[]}}}"""
        "/x/web-interface/nav" -> """{"code":0,"data":{}}"""
        else -> error("Unexpected request: ${chain.request().url.encodedPath}")
      }
      Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .body(body.toResponseBody()).build()
    }.build()
    val api = BiliApiClient(client, Json)
    val wbi = WbiKeyRepository(api, WbiKeyStore(preferences.dataStore))
    val repository = VideoRepository(api, wbi, WbiSigner(), session)
    val playback = PlaybackRepository(api, wbi, WbiSigner(), session, CodecCapabilityProbe(),
      PlaybackProgressStore(InstrumentationRegistry.getInstrumentation().targetContext))
    var dismissed = false
    composeRule.setContent { BiliTvTheme {
      androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
        PlayerSharedOverlay(
          request = PlaybackRequest("BVtest", 1, "Title", ownerMid = 789, ownerName = "Author"),
          info = PlaybackInfo("BVtest", 1, "Title", 60_000, emptyList(), PlaybackQuality(80, "1080P"),
            emptyList(), emptyList(), BiliPlaybackHeaders(null, null)),
          metadata = null, sidePanelVideos = emptyList(), sidePanelLoading = false, sidePanelFailed = false,
          videoRepository = repository, isLoggedIn = false, loadComments = { emptyList() },
          playbackRepository = playback, onPanelVideoSelected = {}, onContentDismiss = { dismissed = true },
          showPauseIndicator = false, seekPreviewSpritesEnabled = false, videoshotData = null,
          videoshotSprites = emptyMap(), currentCodecText = "H.264",
          activePanel = com.kirin.bilitv.ui.player.PlayerPanel.UpSpace, focusedPanelIndex = 0,
          playbackSpeed = 1f, danmakuSettings = DanmakuSettings(),
          durationState = androidx.compose.runtime.mutableStateOf(60_000L), previewPositionState = androidx.compose.runtime.mutableStateOf<Long?>(null),
        )
      }
    } }
    try {
      composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("Full UP profile").fetchSemanticsNodes().isNotEmpty() }
      InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
      composeRule.runOnIdle { org.junit.Assert.assertTrue(dismissed) }
    } finally { client.dispatcher.executorService.shutdown() }
  }

}
