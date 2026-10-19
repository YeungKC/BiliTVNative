package com.kirin.bilitv.ui.shell

import androidx.compose.ui.test.*
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.kirin.bilitv.ui.theme.BiliTvTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class NavigationCustomizationTest {
  @get:Rule val composeRule = createComposeRule()



  @Test fun movingATabToMySavesTheRemainingOrder() {
    var saved = emptyList<String>()
    var savedPersonal = emptyList<String>()
    composeRule.setContent { BiliTvTheme {
      NavigationCustomizationScreen(DefaultNavigationTabs, emptyList(), { tabs, personal -> saved = tabs; savedPersonal = personal }, {})
    } }
    composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("navigation-History").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
    composeRule.onNodeWithTag("navigation-History").performSemanticsAction(SemanticsActions.RequestFocus) { it() }
    composeRule.onNodeWithTag("navigation-History").performKeyInput { pressKey(Key.DirectionCenter) }
    composeRule.onNodeWithTag("navigation-History").performKeyInput { pressKey(Key.DirectionDown) }
    composeRule.onNodeWithTag("navigation-History").assertIsFocused().performKeyInput { pressKey(Key.DirectionLeft) }
    composeRule.onNodeWithTag("navigation-History").performKeyInput { pressKey(Key.DirectionCenter) }
    composeRule.onNodeWithText("确认").performClick()
    assertEquals(DefaultNavigationTabs.filter { it != AppDestination.History }.map { it.name }, saved)
    // Moved to the end of "我的", then one step left: just before the last page.
    assertEquals("History", savedPersonal[savedPersonal.lastIndex - 1])
    composeRule.onNodeWithTag("navigation-Library").performSemanticsAction(SemanticsActions.RequestFocus) { it() }
    composeRule.onNodeWithTag("navigation-Library").performKeyInput { pressKey(Key.DirectionCenter); pressKey(Key.DirectionDown) }
    composeRule.onNodeWithText("导航栏保留 3 至 8 项，“我的”必须保留。").assertExists()
  }
}
