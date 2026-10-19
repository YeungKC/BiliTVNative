package com.kirin.bilitv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerOverlayFocusStateHolderTest {
  @Test fun horizontalMovementCrossesTheWholeBarAndStopsAtItsEnds() {
    val focus = PlayerOverlayFocusStateHolder()
    focus.focusedControlState.value = PlayerControl.Settings
    focus.moveFocusedControl(1)
    assertEquals(PlayerControl.Up, focus.focusedControlState.value)
    repeat(5) { focus.moveFocusedControl(1) }
    assertEquals(PlayerControl.Comments, focus.focusedControlState.value)
    repeat(10) { focus.moveFocusedControl(-1) }
    assertEquals(PlayerControl.PlayPause, focus.focusedControlState.value)
  }

  @Test fun verticalNavigationConnectsTimelineAndBar() {
    val focus = PlayerOverlayFocusStateHolder()
    focus.resetPrimaryControlFocus()
    assertTrue(focus.progressFocusedState.value)
    focus.moveVerticalFocus(-1)
    assertTrue("Nothing above the timeline", focus.progressFocusedState.value)
    focus.moveVerticalFocus(1)
    assertFalse(focus.progressFocusedState.value)
    assertEquals(PlayerControl.PlayPause, focus.focusedControlState.value)
    focus.moveFocusedControl(4)
    focus.moveVerticalFocus(1)
    assertEquals("Nothing below the bar", PlayerControl.Related, focus.focusedControlState.value)
    focus.moveVerticalFocus(-1)
    assertTrue(focus.progressFocusedState.value)
    focus.moveVerticalFocus(1)
    assertEquals("Re-entering the bar keeps the last control", PlayerControl.Related, focus.focusedControlState.value)
  }
}
