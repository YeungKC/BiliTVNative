package com.kirin.bilitv.ui.search

import androidx.compose.runtime.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.input.key.Key
import com.kirin.bilitv.IsolatedPreferencesRule
import com.kirin.bilitv.core.auth.WbiKeyRepository
import com.kirin.bilitv.core.auth.WbiSigner
import com.kirin.bilitv.core.network.BiliApiClient
import com.kirin.bilitv.core.network.VideoRepository
import com.kirin.bilitv.core.storage.SearchHistoryStore
import com.kirin.bilitv.core.storage.SessionStore
import com.kirin.bilitv.core.storage.UserSession
import com.kirin.bilitv.core.storage.WbiKeyStore
import com.kirin.bilitv.ui.input.*
import com.kirin.bilitv.ui.shell.AdaptiveAppScaffold
import com.kirin.bilitv.ui.shell.AppDestination
import com.kirin.bilitv.ui.theme.BiliTvTheme
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SearchScreenTest {
  @get:Rule val preferences = IsolatedPreferencesRule()
  @get:Rule val composeRule = createComposeRule()

  @Test fun suggestionsRemainAvailableWithAutomaticResults() {
    composeRule.setContent {
      BiliTvTheme {
        SearchKeyboardView(
          searchText = "yuanshen", suggestions = listOf("原神", "原神剧情"), searchHistory = emptyList(),
          keyboardFocusRequester = remember { FocusRequester() },
          resultsContent = { androidx.tv.material3.Text("Results preview") },
          onMoveLeftToNav = { true }, onTextChange = {}, onClearSearchHistory = {}, onSearch = {},
        )
      }
    }
    composeRule.onNodeWithText("系统输入法").assertDoesNotExist()
    composeRule.onNodeWithText("切换输入法").assertDoesNotExist()
    composeRule.onNodeWithText("原神").assertExists()
    composeRule.onNodeWithText("Results preview").assertExists()
  }

  @Test fun openingUserKeepsSearchNavigationWhileContentLoads() {
    val release = CountDownLatch(1)
    val client = OkHttpClient.Builder().addInterceptor { chain ->
      val result = if (chain.request().url.encodedPath.endsWith("search/all/v2")) {
        """{"code":0,"data":{"result":[{"result_type":"bili_user","data":[{"mid":123,"uname":"Test author","upic":"","usign":"Profile"}]}]}}"""
      } else if (chain.request().url.encodedPath in listOf("/x/web-interface/nav", "/x/web-interface/wbi/search/type")) {
        """{"code":0,"data":{}}"""
      } else {
        release.await(10, TimeUnit.SECONDS)
        """{"code":0,"data":{}}"""
      }
      Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .body(result.toResponseBody()).build()
    }.build()
    val api = BiliApiClient(client, Json)
    val viewModel = SearchViewModel(
      VideoRepository(api, WbiKeyRepository(api, WbiKeyStore(preferences.dataStore)), WbiSigner(), SessionStore(preferences.dataStore)),
      SearchHistoryStore(preferences.dataStore),
    )
    val focusState = SearchFocusState()
    var destination by mutableStateOf(AppDestination.Search)
    val requesters = AppDestination.entries.associateWith { FocusRequester() }
    try {
      composeRule.setContent {
        val contentFocus = remember { FocusRequester() }
        BiliTvTheme {
          CompositionLocalProvider(
            LocalInteractionProfile provides InteractionProfile(DeviceClass.Tv, InputMode.Remote),
            LocalInteractionMode provides InteractionMode.Tv,
          ) {
            AdaptiveAppScaffold(
              selectedDestination = destination, accountSelected = false, userSession = UserSession(),
              autoConfirmOnFocus = true, accountFocusRequester = remember { FocusRequester() },
              navFocusRequesters = requesters, contentFocusRequester = contentFocus,
              onAccountSelected = {}, onDestinationSelected = { destination = it }, shouldAutoConfirmDestination = { true },
              onBackToRail = {},
            ) {
              SearchScreen(viewModel, focusState, contentFocus, 0, {}, onLiveSelected = {},
                onMoveLeftToNav = { requesters.getValue(AppDestination.Search).requestFocus() }, onVideoSelected = {})
            }
          }
        }
      }
      composeRule.runOnIdle { requesters.getValue(AppDestination.Search).requestFocus(); viewModel.startSearch("Test author") }
      composeRule.waitUntil(5_000) { viewModel.viewState.value.resultState is SearchResultState.Success }
      composeRule.runOnIdle { assertEquals(AppDestination.Search, destination) }
      composeRule.onNodeWithText("Test author").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) { it() }
      composeRule.waitUntil(5_000) { viewModel.viewState.value.collection != null }
      composeRule.runOnIdle { assertEquals("user-123", focusState.focusedResultKey) }
      composeRule.runOnIdle { assertEquals(AppDestination.Search, destination) }
    } finally {
      release.countDown()
      viewModel.closeCollection()
      client.dispatcher.executorService.shutdown()
    }
  }
}
