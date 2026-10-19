package com.kirin.bilitv.ui.shell

import com.kirin.bilitv.core.model.VideoSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppShellNavigationViewModelTest {
  @Test
  fun relatedDetailsReturnThroughOriginalVideoToSourcePage() {
    val navigation = AppShellNavigationViewModel()
    navigation.selectDestination(AppDestination.History)
    val first = VideoSummary("BV1", "First", "", "", "", 0, 0, 0, 0, 0, "", progress = 42)
    navigation.openDetail(first, forceStartPosition = true)
    navigation.openDetail(first.copy(bvid = "BV2", title = "Related"))
    navigation.closeDetail()
    assertEquals(first, navigation.state.value.details.single().video)
    assertTrue(navigation.state.value.details.single().forceStartPosition)
    navigation.closeDetail()
    assertTrue(navigation.state.value.details.isEmpty())
    assertEquals(AppDestination.History, navigation.state.value.selectedDestination)
  }

  @Test
  fun freshInstanceStartsOnRecommend() {
    val state = AppShellNavigationViewModel().state.value

    assertEquals(AppDestination.Recommend, state.selectedDestination)
    assertEquals(setOf(AppDestination.Recommend), state.visitedDestinations)
    assertFalse(state.accountSelected)
  }

  @Test
  fun selectingDestinationClosesAccountAndTracksVisit() {
    val viewModel = AppShellNavigationViewModel()
    viewModel.selectAccount()

    viewModel.selectDestination(AppDestination.Search)

    val state = viewModel.state.value
    assertEquals(AppDestination.Search, state.selectedDestination)
    assertTrue(AppDestination.Search in state.visitedDestinations)
    assertFalse(state.accountSelected)
  }

  @Test
  fun newInstanceResetsPreviousRouteToRecommend() {
    AppShellNavigationViewModel().selectDestination(AppDestination.Search)

    val restartedState = AppShellNavigationViewModel().state.value

    assertEquals(AppDestination.Recommend, restartedState.selectedDestination)
  }

  @Test
  fun startupFocusGuardBlocksFirstFocusableDestinationFromOpening() {
    assertFalse(
      shouldAutoConfirmDestinationOnFocus(
        autoConfirmOnFocus = false,
        destinationVisited = false,
        startupFocusPending = true,
      ),
    )
    assertTrue(
      shouldAutoConfirmDestinationOnFocus(
        autoConfirmOnFocus = false,
        destinationVisited = false,
        startupFocusPending = false,
      ),
    )
  }
  @Test
  fun pageDataBelongsToTheNavigationEntryAndListsExpireAfterAnHour() {
    val navigation = AppShellNavigationViewModel()
    val video = VideoSummary("BV1", "First", "", "", "", 0, 0, 0, 0, 0, "")
    navigation.openDetail(video)
    val page = navigation.state.value.details.single().pageState
    page.related.value = emptyList()
    val upSpace = page.upSpaceFor(1)
    upSpace.lastLoadedAt = 100
    assertFalse(upSpace.needsRefresh(3_600_099))
    assertTrue(upSpace.needsRefresh(3_600_100))
    navigation.openDetail(video.copy(bvid = "BV2"))
    navigation.closeDetail()
    org.junit.Assert.assertSame(page, navigation.state.value.details.single().pageState)
    org.junit.Assert.assertSame(upSpace, page.upSpaceFor(1))
    org.junit.Assert.assertNotSame(upSpace, page.upSpaceFor(2))
    navigation.closeDetail()
    navigation.openDetail(video)
    org.junit.Assert.assertNotSame(page, navigation.state.value.details.single().pageState)
  }

}
