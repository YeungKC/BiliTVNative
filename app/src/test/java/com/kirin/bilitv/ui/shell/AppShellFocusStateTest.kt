package com.kirin.bilitv.ui.shell

import org.junit.Assert.assertNotEquals
import org.junit.Test

class AppShellFocusStateTest {
  // Pages refresh on entry unless a restore key is set, so every grid page must get one back from detail.
  @Test fun gridPagesGetARestoreKeyWhenReturningFromDetail() {
    listOf(AppDestination.Recommend, AppDestination.Hot, AppDestination.Ranking, AppDestination.Favorite).forEach { destination ->
      val state = AppShellFocusState()
      state.requestContentFocusRestore(destination)
      assertNotEquals(destination.name, 0, state.restoreFocusRequestKeyFor(destination))
    }
  }
}
