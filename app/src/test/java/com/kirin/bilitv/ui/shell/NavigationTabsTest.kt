package com.kirin.bilitv.ui.shell

import org.junit.Assert.*
import org.junit.Test

class NavigationTabsTest {
  @Test fun customOrderPreservesMyAndMovesOtherPagesIntoPersonal() {
    assertTrue(AppDestination.History in DefaultNavigationTabs)
    assertFalse(AppDestination.Favorite in DefaultNavigationTabs)
    assertTrue(AppDestination.Favorite in personalDestinations(DefaultNavigationTabs))
    val selected = listOf(AppDestination.Weekly, AppDestination.Library, AppDestination.Search)
    assertEquals(selected, navigationTabs(selected.map { it.name } + "Unknown"))
    assertEquals(DefaultNavigationTabs, navigationTabs(listOf("Weekly", "Search", "Ranking")))
    assertEquals(DefaultNavigationTabs, navigationTabs(listOf("Library", "Search", "Search")))
    val personal = personalDestinations(selected)
    assertFalse(AppDestination.Weekly in personal)
    assertTrue(AppDestination.Recommend in personal)
    // Settings and Library live in the rail itself, never among the chips.
    assertFalse(AppDestination.Settings in personal)
    assertFalse(AppDestination.Library in personal)
    assertEquals(AppDestination.entries.toSet() - AppDestination.Settings, (selected + personal).toSet())
    assertEquals(personal.distinct(), personal)
    assertEquals(listOf(AppDestination.Live, AppDestination.Hot), personalDestinations(selected, listOf("Live", "Hot")).take(2))
  }

  @Test fun legacySettingsSlotBecomesLibrary() {
    assertEquals(
      listOf(AppDestination.Recommend, AppDestination.Library, AppDestination.Search),
      navigationTabs(listOf("Recommend", "Settings", "Search")),
    )
  }
}
