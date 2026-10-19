package com.kirin.bilitv.ui.shell

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.kirin.bilitv.IsolatedPreferencesRule
import com.kirin.bilitv.core.auth.*
import com.kirin.bilitv.core.network.*
import com.kirin.bilitv.core.storage.*
import com.kirin.bilitv.ui.theme.BiliTvTheme
import kotlinx.serialization.json.Json
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PersonalLibraryScreenTest {
  @get:Rule val preferences = IsolatedPreferencesRule()
  @get:Rule val composeRule = createComposeRule()

  @Test fun returningToAnEmptyLibraryReusesDataAndRetryStillRefreshes() {
    val requests = java.util.concurrent.atomic.AtomicInteger()
    val client = OkHttpClient.Builder().addInterceptor { chain ->
      val body = when (chain.request().url.encodedPath) {
        "/x/web-interface/nav" -> """{"code":0,"data":{}}"""
        "/x/web-interface/popular/series/list" -> {
          requests.incrementAndGet()
          """{"code":0,"data":{"list":[]}}"""
        }
        else -> error("Unexpected request path")
      }
      Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .body(body.toResponseBody()).build()
    }.build()
    val api = BiliApiClient(client, Json)
    val repository = VideoRepository(api, WbiKeyRepository(api, WbiKeyStore(preferences.dataStore)),
      WbiSigner(), SessionStore(preferences.dataStore))
    val page = PersonalLibraryPageState()
    val visible = mutableStateOf(true)
    val focus = FocusRequester()
    try {
      composeRule.setContent { BiliTvTheme {
        if (visible.value) PersonalLibraryScreen(AppDestination.Weekly, repository, false,
          focus, { true }, {}, pageState = page)
      } }
      composeRule.waitUntil(5_000) { page.loadedPage == 1 }
      composeRule.runOnIdle { visible.value = false }
      composeRule.waitForIdle()
      composeRule.runOnIdle { visible.value = true }
      composeRule.waitForIdle()
      assertEquals(1, requests.get())
      composeRule.onNodeWithText("重试").performClick()
      composeRule.waitUntil(5_000) { requests.get() == 2 }
    } finally { client.dispatcher.executorService.shutdown() }
  }
}
