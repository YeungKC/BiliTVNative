package com.kirin.bilitv.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.onNodeWithText
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import androidx.tv.material3.Text
import org.junit.Assert.assertEquals
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.kirin.bilitv.core.storage.UserSession
import com.kirin.bilitv.ui.input.DeviceClass
import com.kirin.bilitv.ui.input.InputMode
import com.kirin.bilitv.ui.input.InteractionProfile
import com.kirin.bilitv.ui.input.LocalInteractionMode
import com.kirin.bilitv.ui.input.LocalInteractionProfile
import com.kirin.bilitv.ui.theme.BiliTvTheme
import org.junit.Rule
import org.junit.Test

class AdaptiveAppScaffoldSmokeTest {
  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun remoteProfileRendersTvScaffoldAndContent() {
    renderScaffold(
      InteractionProfile(
        deviceClass = DeviceClass.Tv,
        inputMode = InputMode.Remote,
      ),
    )

    composeRule.onNodeWithTag(AdaptiveAppScaffoldTopNavigationTestTag).assertExists()
    composeRule.onNodeWithTag(ScaffoldContentTestTag).assertExists()
  }

  @Test
  fun confirmActivatesFocusedSurfaceOnce() {
    var clicks = 0
    composeRule.setContent {
      val requester = remember { FocusRequester() }
      val inputModeManager = LocalInputModeManager.current
      BiliTvTheme {
        BiliFocusableSurface(
          modifier = Modifier.focusRequester(requester).testTag("confirm-target"),
          onClick = { clicks++ },
        ) { Text("Confirm") }
      }
      LaunchedEffect(Unit) {
        inputModeManager.requestInputMode(androidx.compose.ui.input.InputMode.Keyboard)
        withFrameNanos { }
        requester.requestFocus()
      }
    }
    composeRule.waitUntil(5_000) {
      composeRule.onNodeWithTag("confirm-target").performSemanticsAction(SemanticsActions.RequestFocus)
      runCatching { composeRule.onNodeWithTag("confirm-target").assertIsFocused(); true }.getOrDefault(false)
    }
    composeRule.onNodeWithTag("confirm-target").assertIsFocused().performKeyInput {
      keyDown(Key.DirectionCenter)
      keyUp(Key.DirectionCenter)
    }
    composeRule.runOnIdle { assertEquals(1, clicks) }
  }

  @Test
  fun loadingHeaderDoesNotConsumeInitialVideoFocus() {
    var initialFocusHandled = false
    composeRule.setContent {
      val requester = remember { FocusRequester() }
      BiliTvTheme {
        com.kirin.bilitv.ui.home.TvVideoGrid(
          videos = emptyList(),
          firstItemFocusRequester = requester,
          restoredFocusIndex = 0,
          restoreFocusRequestKey = 0,
          onRestoreFocusHandled = {},
          onFocusedIndexChange = { _, _ -> },
          onLoadMore = {},
          onMoveLeftToNav = { true },
          onVideoSelected = {},
          requestInitialFocus = true,
          onInitialFocusRequested = { initialFocusHandled = true },
          headerContent = {
            BiliFocusableSurface(modifier = Modifier.focusRequester(requester), onClick = {}) {
              Text("Loading")
            }
          },
        )
      }
    }
    composeRule.runOnIdle { assertEquals(false, initialFocusHandled) }
  }

  @Test
  fun settingsChoiceChangesOnlyAfterConfirmation() {
    var selected = "A"
    composeRule.setContent {
      BiliTvTheme {
        com.kirin.bilitv.ui.settings.SettingsChoiceRow(
          title = "Quality", description = "Choose quality", value = selected,
          options = listOf("A", "B"), optionLabel = { it },
          onSelect = { selected = it },
        )
      }
    }
    composeRule.onNodeWithText("Choose quality").assertIsDisplayed()
    composeRule.onNodeWithText("Quality").performClick()
    composeRule.runOnIdle { assertEquals("A", selected) }
    composeRule.onNodeWithText("取消").performClick()
    composeRule.runOnIdle { assertEquals("A", selected) }
    composeRule.onNodeWithText("Quality").performClick()
    composeRule.onNodeWithText("B").performClick()
    composeRule.runOnIdle { assertEquals("B", selected) }
  }

  @Test
  fun searchSortUpReturnsToSearchNavigation() {
    var navigationRequests = 0
    composeRule.setContent {
      val inputModeManager = LocalInputModeManager.current
      val options = com.kirin.bilitv.ui.search.SearchSortOptions
      val requesters = remember { options.associate { it.key to FocusRequester() } }
      BiliTvTheme {
        com.kirin.bilitv.ui.search.SearchResultsHeader(
          query = "cat", selectedOrderKey = options.first().key,
          sortFocusRequesters = requesters, firstResultFocusRequester = FocusRequester(),
          onMoveLeftToNav = { navigationRequests++; true }, onOrderSelected = {},
        )
      }
      LaunchedEffect(Unit) {
        inputModeManager.requestInputMode(androidx.compose.ui.input.InputMode.Keyboard)
        withFrameNanos { }
        requesters.getValue(options.first().key).requestFocus()
      }
    }
    composeRule.waitUntil(5_000) {
      composeRule.onNodeWithText("综合排序").performSemanticsAction(SemanticsActions.RequestFocus)
      runCatching { composeRule.onNodeWithText("综合排序").assertIsFocused(); true }.getOrDefault(false)
    }
    composeRule.onNodeWithText("综合排序").assertIsFocused().performKeyInput {
      keyDown(Key.DirectionUp); keyUp(Key.DirectionUp)
    }
    composeRule.runOnIdle { assertEquals(1, navigationRequests) }
  }

  @Test
  fun paginationLoadingDoesNotResizeVideoViewport() {
    val loading = androidx.compose.runtime.mutableStateOf(false)
    val video = com.kirin.bilitv.core.model.VideoSummary(
      bvid = "BVtest", title = "Video", pic = "", ownerName = "Author", ownerFace = "",
      ownerMid = 1, view = 0, danmaku = 0, duration = 60, pubdate = 0, badge = "",
    )
    composeRule.setContent {
      val section = com.kirin.bilitv.core.model.HomeSection.Recommend
      BiliTvTheme {
        com.kirin.bilitv.ui.home.TvBrowseHome(
          sections = listOf(section), activeSectionKey = section.key, showSectionTitle = false,
          sectionStates = mapOf(section.key to com.kirin.bilitv.ui.home.RecommendState.Success(
            videos = listOf(video), nextPage = 2, loadingMore = loading.value,
            endReached = false, loadMoreError = "",
          )),
          focusState = remember { com.kirin.bilitv.ui.home.RecommendFocusState() },
          firstItemFocusRequester = remember { FocusRequester() }, restoreFocusRequestKey = 0,
          onRestoreFocusHandled = {}, requestInitialFocus = false, onInitialFocusRequested = {},
          onMoveLeftToNav = { true }, sectionFocusRequester = null, headerContent = null,
          onSectionComposed = {}, onSectionFocused = {}, onSectionRetry = {},
          onFocusedIndexChange = { _, _, _ -> }, onLoadMore = {}, onVideoSelected = {},
        )
      }
    }
    val viewport = composeRule.onNode(androidx.compose.ui.test.hasScrollAction())
    val before = viewport.fetchSemanticsNode().boundsInRoot
    composeRule.runOnIdle { loading.value = true }
    assertEquals(before, viewport.fetchSemanticsNode().boundsInRoot)
    composeRule.runOnIdle { loading.value = false }
    assertEquals(before, viewport.fetchSemanticsNode().boundsInRoot)
  }

  @Test
  fun personalLoadingSkeletonUsesSameThreeColumnsAsVideos() {
    composeRule.setContent {
      BiliTvTheme {
        CompositionLocalProvider(LocalInteractionProfile provides InteractionProfile(DeviceClass.Tv, InputMode.Remote)) {
          com.kirin.bilitv.ui.common.VideoGridSkeleton(Modifier.width(600.dp))
        }
      }
    }
    val first = composeRule.onNodeWithTag("video-skeleton-0").fetchSemanticsNode().boundsInRoot
    val third = composeRule.onNodeWithTag("video-skeleton-2").fetchSemanticsNode().boundsInRoot
    val fourth = composeRule.onNodeWithTag("video-skeleton-3").fetchSemanticsNode().boundsInRoot
    assertEquals(first.top, third.top)
    org.junit.Assert.assertTrue("The fourth placeholder must start the next row", fourth.top > first.top)
  }

  @Test
  fun backFromContentReturnsToSelectedRailItem() {
    renderScaffold(InteractionProfile(DeviceClass.Tv, InputMode.Remote))
    composeRule.onNodeWithText("Content target").performSemanticsAction(SemanticsActions.RequestFocus)
    composeRule.onNodeWithText("Content target").assertIsFocused()
    androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
      .sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
    composeRule.onNodeWithText("推荐").assertIsFocused()
  }

  @Test
  fun skeletonIsVisibleOnDefaultTheme() {
    composeRule.setContent {
      BiliTvTheme {
        Box(Modifier.background(com.kirin.bilitv.ui.theme.LocalHomeColors.current.backgroundTop).testTag("skeleton")) {
          com.kirin.bilitv.ui.common.SkeletonVideoCard(Modifier.width(200.dp))
        }
      }
    }
    val bitmap = composeRule.onNodeWithTag("skeleton").captureToImage().toPixelMap()
    org.junit.Assert.assertNotEquals("The cover placeholder must differ from its background", bitmap[0, 0], bitmap[bitmap.width / 2, bitmap.height / 4])
  }

  private fun renderScaffold(profile: InteractionProfile) {
    composeRule.setContent {
      val accountFocusRequester = remember { FocusRequester() }
      val navFocusRequesters = remember {
        AppDestination.entries.associateWith { FocusRequester() }
      }
      val contentFocusRequester = remember { FocusRequester() }
      BiliTvTheme {
        CompositionLocalProvider(
          LocalInteractionProfile provides profile,
          LocalInteractionMode provides profile.legacyMode,
        ) {
          AdaptiveAppScaffold(
            selectedDestination = AppDestination.Recommend,
            accountSelected = false,
            userSession = UserSession(),
            autoConfirmOnFocus = false,
            accountFocusRequester = accountFocusRequester,
            navFocusRequesters = navFocusRequesters,
            contentFocusRequester = contentFocusRequester,
            onAccountSelected = {},
            onDestinationSelected = {},
            shouldAutoConfirmDestination = { false },
            onBackToRail = { navFocusRequesters.getValue(AppDestination.Recommend).requestFocus() },
          ) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .testTag(ScaffoldContentTestTag),
            ) {
              BiliFocusableSurface(onClick = {}, modifier = Modifier.focusRequester(contentFocusRequester)) {
                Text("Content target")
              }
            }
          }
        }
      }
    }
  }

  private companion object {
    const val ScaffoldContentTestTag = "adaptive_app_scaffold_content"
  }
}
