package com.kirin.bilitv.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import com.kirin.bilitv.core.storage.UserSession
import com.kirin.bilitv.ui.common.ScrimStop
import com.kirin.bilitv.ui.common.bitmapScrim
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.LocalHomeColors

@Composable
internal fun TvAppScaffold(
  selectedDestination: AppDestination,
  accountSelected: Boolean,
  userSession: UserSession,
  autoConfirmOnFocus: Boolean,
  accountFocusRequester: FocusRequester,
  navFocusRequesters: Map<AppDestination, FocusRequester>,
  contentFocusRequester: FocusRequester,
  onAccountSelected: () -> Unit,
  onDestinationSelected: (AppDestination) -> Unit,
  shouldAutoConfirmDestination: (AppDestination) -> Boolean,
  onBackToRail: () -> Unit,
  content: @Composable () -> Unit,
) {
  val tabs = LocalNavigationTabs.current
  var contentFocused by remember { mutableStateOf(false) }
  var railExpanded by remember { mutableStateOf(false) }
  val expansion = rememberRailExpansion(railExpanded)
  val canvas = LocalHomeColors.current.backgroundTop
  // Back from any page content returns to its rail item first (YouTube TV); back on the rail exits.
  BackHandler(enabled = contentFocused) { onBackToRail() }
  Box(modifier = Modifier.fillMaxSize()) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        // Page safe padding already supplies the gutter, so only the part of the rail beyond it is reserved.
        .padding(start = BiliSizing.RailCollapsedWidth + BiliSizing.RailContentGap - BiliSizing.TvSafeAreaHorizontalPadding)
        .onFocusChanged { contentFocused = it.hasFocus }
        .focusGroup(),
    ) {
      content()
    }
    // Dims the page behind the expanded rail; a stretched bitmap, so it costs no gradient fill.
    Box(
      modifier = Modifier
        .fillMaxHeight()
        .width(BiliSizing.RailScrimWidth)
        .graphicsLayer { alpha = expansion.value }
        .bitmapScrim(canvas, horizontal = remember {
          listOf(ScrimStop(0f, 1f), ScrimStop(BiliFocus.RailScrimSolidStop, BiliFocus.RailScrimSolidAlpha), ScrimStop(1f, 0f))
        }),
    )
    // The shell rebuilds these on every page switch; stable wrappers keep the rail from recomposing.
    val latestContent = rememberUpdatedState(contentFocusRequester)
    val latestAccount = rememberUpdatedState(onAccountSelected)
    val latestSelect = rememberUpdatedState(onDestinationSelected)
    val latestAutoConfirm = rememberUpdatedState(shouldAutoConfirmDestination)
    AppNavigationRail(
      tabs = tabs,
      selection = rememberUpdatedState(railSelectionFor(selectedDestination, accountSelected, tabs)),
      userSession = userSession,
      accountFocusRequester = accountFocusRequester,
      navFocusRequesters = navFocusRequesters,
      contentFocusRequester = { latestContent.value },
      autoConfirmOnFocus = autoConfirmOnFocus,
      onAccountSelected = remember { { latestAccount.value() } },
      onDestinationSelected = remember { { destination -> latestSelect.value(destination) } },
      shouldAutoConfirmDestination = remember { { destination -> latestAutoConfirm.value(destination) } },
      onExpansionChanged = { railExpanded = it },
      expansion = expansion,
      modifier = Modifier.testTag(AdaptiveAppScaffoldTopNavigationTestTag),
    )
  }
}
