package com.kirin.bilitv.ui.favorite

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.kirin.bilitv.core.model.FavoriteFolder
import com.kirin.bilitv.ui.theme.BiliTvTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FavoriteFolderMenuTest {
  @get:Rule val composeRule = createComposeRule()

  @Test fun chipLabelIsCenteredInsideItsChip() {
    composeRule.setContent {
      BiliTvTheme {
        com.kirin.bilitv.ui.focus.BiliChipRow(
          items = listOf("默认收藏夹"), selected = "默认收藏夹", label = { it },
          selectedFocusRequester = FocusRequester(), downFocusRequester = null,
          onMoveLeftFromFirst = { true }, onSelect = {},
        )
      }
    }
    val chip = composeRule.onNodeWithText("默认收藏夹").fetchSemanticsNode().boundsInRoot
    val label = composeRule.onNodeWithText("默认收藏夹", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    assertEquals("Vertical center", chip.center.y, label.center.y, 1f)
    assertEquals("Horizontal center", chip.center.x, label.center.x, 1f)
  }
  @Test fun insetContentGridHonorsExplicitZeroPadding() {
    composeRule.setContent {
      BiliTvTheme {
        com.kirin.bilitv.ui.home.TvVideoGrid(
          videos = listOf(com.kirin.bilitv.core.model.VideoSummary(
            bvid = "BVtest", title = "Video", pic = "", ownerName = "Author", ownerFace = "",
            ownerMid = 1, view = 0, danmaku = 0, duration = 60, pubdate = 0, badge = "",
          )),
          firstItemFocusRequester = FocusRequester(), restoredFocusIndex = 0,
          restoreFocusRequestKey = 0, onRestoreFocusHandled = {}, onFocusedIndexChange = { _, _ -> },
          onLoadMore = {}, onMoveLeftToNav = { true }, onVideoSelected = {}, horizontalPadding = 0.dp,
          modifier = Modifier.width(600.dp),
        )
      }
    }
    assertEquals(0f, composeRule.onNodeWithText("Video").fetchSemanticsNode().boundsInRoot.left, 1f)
  }

}
