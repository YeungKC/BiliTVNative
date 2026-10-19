package com.kirin.bilitv

import com.kirin.bilitv.core.storage.SessionStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class SessionStoreIsolationTest {
  @get:Rule val first = IsolatedPreferencesRule()
  @get:Rule val second = IsolatedPreferencesRule()

  @Test fun clearingOneStoreCannotClearAnother() = runBlocking {
    val retained = SessionStore(first.dataStore)
    val cleared = SessionStore(second.dataStore)
    retained.saveSession("retained", "retained-csrf")
    cleared.saveSession("cleared", "cleared-csrf")
    cleared.clearSession()
    assertEquals("retained", retained.session.first().sessData)
    assertFalse(cleared.session.first().isLoggedIn)
  }
}
