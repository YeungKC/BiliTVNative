package com.kirin.bilitv

import android.graphics.Color
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.kirin.bilitv.ui.shell.BiliTvApp
import com.kirin.bilitv.ui.theme.BiliTvTheme
import com.kirin.bilitv.core.home.HomeChannelLink
import com.kirin.bilitv.core.home.HomeChannelsJobService
import com.kirin.bilitv.core.home.parseHomeChannelLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  private var pendingHomeChannelLink by mutableStateOf<HomeChannelLink?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (savedInstanceState == null) {
      pendingHomeChannelLink = intent.parseHomeChannelLink()
    }
    configureImmersiveWindow()
    val appContainer = (application as BiliTvApplication).appContainer
    HomeChannelsJobService.schedule(this)
    if (savedInstanceState == null) {
      lifecycleScope.launch {
        try {
          appContainer.homeChannels.refresh()
        } catch (error: CancellationException) {
          throw error
        } catch (_: Exception) {
          Log.w("HomeChannels", "Channel refresh failed; retaining published programs")
        }
      }
    }
    setContent {
      BiliTvTheme {
        BiliTvApp(
          videoRepository = appContainer.videoRepository,
          playbackRepository = appContainer.playbackRepository,
          danmakuSettingsStore = appContainer.danmakuSettingsStore,
          playbackHttpClient = appContainer.playbackHttpClient,
          codecCapabilityProbe = appContainer.codecCapabilityProbe,
          authRepository = appContainer.authRepository,
          appSettingsStore = appContainer.appSettingsStore,
          appCacheManager = appContainer.appCacheManager,
          searchHistoryStore = appContainer.searchHistoryStore,
          sessionStore = appContainer.sessionStore,
          homeChannelLink = pendingHomeChannelLink,
          onHomeChannelLinkConsumed = ::consumeHomeChannelLink,
          homeChannels = appContainer.homeChannels,
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    pendingHomeChannelLink = intent.parseHomeChannelLink()
  }

  private fun consumeHomeChannelLink() {
    pendingHomeChannelLink = null
    intent.data = null
  }

  override fun onResume() {
    super.onResume()
    configureImmersiveWindow()
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) {
      configureImmersiveWindow()
    }
  }

  @Suppress("DEPRECATION")
  private fun configureImmersiveWindow() {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    window.statusBarColor = Color.TRANSPARENT
    window.navigationBarColor = Color.TRANSPARENT
    window.decorView.systemUiVisibility =
      View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
        View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
        View.SYSTEM_UI_FLAG_FULLSCREEN
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      window.attributes = window.attributes.apply {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
      }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      window.isStatusBarContrastEnforced = false
      window.isNavigationBarContrastEnforced = false
    }
    WindowCompat.getInsetsController(window, window.decorView).apply {
      systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      hide(WindowInsetsCompat.Type.systemBars())
    }
  }

}
