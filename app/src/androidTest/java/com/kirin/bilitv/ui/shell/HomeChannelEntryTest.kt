package com.kirin.bilitv.ui.shell

import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.kirin.bilitv.MainActivity
import com.kirin.bilitv.core.home.HomeChannelKind
import com.kirin.bilitv.core.home.HomeChannelLink
import com.kirin.bilitv.ui.player.PlaybackSessionViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeChannelEntryTest {
  @Test fun coldAndWarmLinksSelectPagesAndPlayOnceAcrossRecreation() {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val launchIntent = HomeChannelLink(HomeChannelKind.Weekly).toIntent(context)
    ActivityScenario.launch<MainActivity>(launchIntent).use { scenario ->
      scenario.awaitConsumedLink(AppDestination.Weekly)
      // ActivityScenario matches lifecycle events by Intent data; follow consumption.
      launchIntent.data = null
      scenario.onActivity { activity ->
        assertEquals(AppDestination.Weekly, ViewModelProvider(activity)[AppShellNavigationViewModel::class.java].state.value.selectedDestination)
        activity.startActivity(HomeChannelLink(HomeChannelKind.Popular, "BV1QKaY6FEsp").toIntent(activity))
      }
      scenario.awaitConsumedLink(AppDestination.Hot, "BV1QKaY6FEsp")
      scenario.onActivity { activity ->
        assertEquals(AppDestination.Hot, ViewModelProvider(activity)[AppShellNavigationViewModel::class.java].state.value.selectedDestination)
        assertEquals("BV1QKaY6FEsp", ViewModelProvider(activity)[PlaybackSessionViewModel::class.java].activeRequest.value?.bvid)
      }
      var oldActivity: MainActivity? = null
      scenario.onActivity { oldActivity = it; it.recreate() }
      var recreated = false
      val deadline = SystemClock.uptimeMillis() + 15_000
      while (!recreated && SystemClock.uptimeMillis() < deadline) {
        runCatching { scenario.onActivity { recreated = it !== oldActivity } }
        if (!recreated) SystemClock.sleep(100)
      }
      scenario.onActivity { activity ->
        org.junit.Assert.assertNotSame(oldActivity, activity)
        assertNull(activity.intent.data)
        assertEquals("BV1QKaY6FEsp", ViewModelProvider(activity)[PlaybackSessionViewModel::class.java].activeRequest.value?.bvid)
        activity.startActivity(HomeChannelLink(HomeChannelKind.Recommend).toIntent(activity))
      }
      scenario.awaitConsumedLink(AppDestination.Recommend)
      scenario.onActivity { activity ->
        assertEquals(AppDestination.Recommend, ViewModelProvider(activity)[AppShellNavigationViewModel::class.java].state.value.selectedDestination)
        assertNull(ViewModelProvider(activity)[PlaybackSessionViewModel::class.java].activeRequest.value)
      }
    }
  }

  private fun ActivityScenario<MainActivity>.awaitConsumedLink(destination: AppDestination, bvid: String? = null) {
    repeat(150) {
      var consumed = false
      onActivity { activity ->
        val models = ViewModelProvider(activity)
        consumed = activity.intent.data == null &&
          models[AppShellNavigationViewModel::class.java].state.value.selectedDestination == destination &&
          models[PlaybackSessionViewModel::class.java].activeRequest.value?.bvid == bvid
      }
      if (consumed) return
      SystemClock.sleep(100)
    }
    error("Home channel link was not consumed for $destination")
  }
}
