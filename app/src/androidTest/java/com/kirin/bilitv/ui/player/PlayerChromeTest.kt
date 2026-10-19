package com.kirin.bilitv.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.R
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.*
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.toPixelMap
import com.kirin.bilitv.core.player.*
import com.kirin.bilitv.ui.theme.BiliTvTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PlayerChromeTest {
  @get:Rule val composeRule = createComposeRule()

  @Test fun transportActionsStayAboveTimeAndLongTitleDoesNotOverlapThem() {
    val title = "A long video title ".repeat(20)
    composeRule.setContent {
      BiliTvTheme {
        Box(Modifier.fillMaxSize()) {
          PlayerTvChrome(
            request = PlaybackRequest("BVtest", 1, title, ownerName = "Author"),
            info = PlaybackInfo("BVtest", 1, title, 60_000, emptyList(), PlaybackQuality(80, "1080P"),
              emptyList(), emptyList(), BiliPlaybackHeaders(null, null)),
            onlineCountText = "", currentCodecText = "H.264", controlsVisible = { true },
            focusedControlState = mutableStateOf(PlayerControl.Settings), progressFocusedState = mutableStateOf(false),
            danmakuSettings = DanmakuSettings(), positionState = mutableStateOf(10_000L),
            durationState = mutableStateOf(60_000L), bufferedPercentageState = mutableStateOf(50L),
            airJumpSegments = emptyList(), previewPositionState = mutableStateOf<Long?>(null),
            showClock = false, clockText = "",
          )
        }
      }
    }
    val remaining = composeRule.onNodeWithText("-00:50").fetchSemanticsNode().boundsInRoot
    val play = composeRule.onNodeWithContentDescription("播放").fetchSemanticsNode().boundsInRoot
    val heading = composeRule.onNodeWithText(title).fetchSemanticsNode().boundsInRoot
    // Title sits above the timeline; the control row sits below it.
    assertTrue(heading.bottom < remaining.top)
    assertTrue(play.top > remaining.bottom)
  }
  @Test fun shortAirJumpSegmentRemainsVisibleAfterPlayedAndBufferedTracks() {
    composeRule.setContent { BiliTvTheme {
      Box(Modifier.fillMaxSize()) {
        PlayerTvChrome(
          request = PlaybackRequest("BVtest", 1, "Title"),
          info = PlaybackInfo("BVtest", 1, "Title", 3_600_000, emptyList(), PlaybackQuality(80, "1080P"),
            emptyList(), emptyList(), BiliPlaybackHeaders(null, null)),
          onlineCountText = "", currentCodecText = "H.264", controlsVisible = { true },
          focusedControlState = mutableStateOf(PlayerControl.Settings), progressFocusedState = mutableStateOf(false),
          danmakuSettings = DanmakuSettings(), positionState = mutableStateOf(2_700_000L),
          durationState = mutableStateOf(3_600_000L), bufferedPercentageState = mutableStateOf(100L),
          airJumpSegments = listOf(AirJumpSegment("short", "sponsor", 1_800_000, 1_803_000)),
          previewPositionState = mutableStateOf<Long?>(null), showClock = false, clockText = "",
        )
      }
    } }
    val pixels = composeRule.onRoot().captureToImage().toPixelMap()
    val green = com.kirin.bilitv.ui.theme.BiliColors.AirJumpGreen
    var left = pixels.width
    var right = -1
    var top = pixels.height
    var bottom = -1
    for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
      val color = pixels[x, y]
      if (kotlin.math.abs(color.red - green.red) < 0.03f &&
        kotlin.math.abs(color.green - green.green) < 0.03f &&
        kotlin.math.abs(color.blue - green.blue) < 0.03f) {
        left = minOf(left, x); right = maxOf(right, x)
        top = minOf(top, y); bottom = maxOf(bottom, y)
      }
    }
    val density = composeRule.density.density
    assertTrue("Short segments need a visible 3dp marker", right - left + 1 >= 3 * density - 1)
    assertTrue("Segments need a visible 6dp height", bottom - top + 1 >= 6 * density - 1)
  }

  @Test fun hiddenTransportHasNoClockOrProgress() {
    composeRule.setContent {
      BiliTvTheme {
        Box(Modifier.fillMaxSize()) {
          PlayerTvChrome(
            request = PlaybackRequest("BVtest", 1, "Title"),
            info = PlaybackInfo("BVtest", 1, "Title", 60_000, emptyList(), PlaybackQuality(80, "1080P"),
              emptyList(), emptyList(), BiliPlaybackHeaders(null, null)),
            onlineCountText = "", currentCodecText = "H.264", controlsVisible = { false },
            focusedControlState = mutableStateOf(PlayerControl.Settings), progressFocusedState = mutableStateOf(false),
            danmakuSettings = DanmakuSettings(), positionState = mutableStateOf(10_000L),
            durationState = mutableStateOf(60_000L), bufferedPercentageState = mutableStateOf(50L),
            airJumpSegments = emptyList(), previewPositionState = mutableStateOf<Long?>(null),
            showClock = true, clockText = "12:34",
          )
        }
      }
    }
    composeRule.onNodeWithText("12:34").assertDoesNotExist()
  }

  @Test fun failedPanelShowsFailureInsteadOfEmptyContent() {
    composeRule.setContent {
      BiliTvTheme { PlayerPanelLoadingOrEmpty(loading = false, failed = true) }
    }
    composeRule.onNodeWithText("加载失败，请返回后重试").assertExists()
  }

  @Test fun relatedVideosAreHorizontalPostersWithTitleBelowCover() {
    val videos = (1..3).map { VideoSummary("BV$it", "Video $it with a long title that wraps onto two lines", "", "Author $it", "", 1, 0, 0, 60, 0, "") }
    composeRule.setContent {
      BiliTvTheme {
        PlayerVideoListPanel(
          titleRes = R.string.player_panel_related_videos,
          videos = videos,
          loading = false, focusedIndex = 0,
          modifier = Modifier.fillMaxWidth().height(BiliSizing.PlayerDiscoveryHeight),
        )
      }
    }
    val first = composeRule.onNodeWithText(videos[0].title).fetchSemanticsNode().boundsInRoot
    val second = composeRule.onNodeWithText(videos[1].title).fetchSemanticsNode().boundsInRoot
    assertTrue(second.left > first.right)
    // Cards are the app's standard single-node video card: cover above, text area below.
    assertTrue(first.height > first.width / BiliSizing.VideoThumbnailAspectRatio)
  }

  @Test fun playerLoadingUsesCompactNeutralIndicatorWithoutVisibleCaption() {
    composeRule.setContent { BiliTvTheme { PlayerLoadingOverlay() } }
    composeRule.onNodeWithText("正在加载播放地址...").assertDoesNotExist()
    val indicator = composeRule.onNodeWithContentDescription("正在加载播放地址...")
    val pixels = indicator.captureToImage().toPixelMap()
    var hasVisibleSpoke = false
    for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
      val color = pixels[x, y]
      assertTrue(kotlin.math.abs(color.red - color.green) < 0.02f)
      assertTrue(kotlin.math.abs(color.green - color.blue) < 0.02f)
      if (color.alpha > 0.1f && color.red > 0.5f) hasVisibleSpoke = true
    }
    assertTrue(hasVisibleSpoke)
  }

  @Test fun commentsLoadOnDemandAndReturnFromRepliesWithoutReloading() {
    val gate = kotlinx.coroutines.CompletableDeferred<List<PlayerComment>>()
    var loads = 0
    var dismissed = false
    val reply = PlayerComment(2, "Replier", "", "Reply body", 0, 0, 0)
    val author = "这是一位名字很长的评论作者用于验证换行间距"
    val comment = PlayerComment(1, author, "", "Comment body", 12, 1, 0, replies = listOf(reply))
    composeRule.setContent {
      BiliTvTheme {
        androidx.compose.runtime.CompositionLocalProvider(com.kirin.bilitv.ui.theme.LocalHomeColors provides com.kirin.bilitv.ui.theme.PlayerContentColors) {
          PlayerCommentsPanel("fixture", { loads++; gate.await() }, { dismissed = true },
            Modifier.width(BiliSizing.PlayerCommentsPanelWidth).fillMaxSize())
        }
      }
    }
    composeRule.onNodeWithTag("player_comments_loading").assertIsDisplayed()
    gate.complete(listOf(comment))
    composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("Comment body").fetchSemanticsNodes().isNotEmpty() }
    composeRule.onNodeWithText("Comment body").assertIsFocused().performClick()
    val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
    composeRule.onNodeWithText(author).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
    // The author heads the thread on one line beside the avatar; a long name ellipsizes.
    val heading = layouts.single()
    org.junit.Assert.assertEquals(1, heading.lineCount)
    composeRule.onNodeWithText("Reply body").performClick()
    composeRule.onNodeWithText("Replier").assertExists()
    val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
    instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
    composeRule.onNodeWithText("Reply body").assertIsFocused()
    instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
    composeRule.onNodeWithText("Comment body").assertIsFocused()
    org.junit.Assert.assertEquals(1, loads)
    org.junit.Assert.assertFalse(dismissed)
    instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
    assertTrue(dismissed)
  }

  @Test fun commentsCanRetryAnErrorAndShowAnEmptyResult() {
    var loads = 0
    composeRule.setContent { BiliTvTheme {
      PlayerCommentsPanel("fixture", {
        loads++
        if (loads == 1) error("Fixture failure")
        emptyList()
      }, {})
    } }
    composeRule.onNodeWithText("重试").assertIsFocused().performClick()
    composeRule.onNodeWithText("暂无评论。").assertIsDisplayed()
    org.junit.Assert.assertEquals(2, loads)
  }

  @Test fun closingCommentsCancelsTheirPendingRequest() {
    val visible = mutableStateOf(true)
    val started = java.util.concurrent.atomic.AtomicBoolean(false)
    val cancelled = java.util.concurrent.atomic.AtomicBoolean(false)
    composeRule.setContent { BiliTvTheme {
      if (visible.value) PlayerCommentsPanel("fixture", {
        started.set(true)
        try { kotlinx.coroutines.awaitCancellation() } finally { cancelled.set(true) }
      }, {})
    } }
    composeRule.waitUntil(5_000) { started.get() }
    composeRule.runOnIdle { visible.value = false }
    composeRule.waitUntil(5_000) { cancelled.get() }
  }

  @Test fun reopeningCommentsReusesAnEmptyResponse() {
    val visible = mutableStateOf(true)
    val comments = mutableStateOf<List<PlayerComment>?>(null)
    var calls = 0
    composeRule.setContent { BiliTvTheme {
      if (visible.value) PlayerCommentsPanel("BVfixture", { calls++; emptyList() }, {}, commentsState = comments)
    } }
    composeRule.waitUntil(5_000) { comments.value != null }
    composeRule.runOnIdle { visible.value = false }
    composeRule.waitForIdle()
    composeRule.runOnIdle { visible.value = true }
    composeRule.waitForIdle()
    composeRule.runOnIdle { org.junit.Assert.assertEquals(1, calls) }
  }

}
