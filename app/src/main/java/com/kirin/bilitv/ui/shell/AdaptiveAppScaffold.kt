package com.kirin.bilitv.ui.shell

import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.FocusRequester
import com.kirin.bilitv.core.storage.UserSession

internal const val AdaptiveAppScaffoldTopNavigationTestTag = "adaptive_app_scaffold_top_navigation"

@Composable
internal fun AdaptiveAppScaffold(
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
  TvAppScaffold(
    selectedDestination = selectedDestination,
    accountSelected = accountSelected,
    userSession = userSession,
    autoConfirmOnFocus = autoConfirmOnFocus,
    accountFocusRequester = accountFocusRequester,
    navFocusRequesters = navFocusRequesters,
    contentFocusRequester = contentFocusRequester,
    onAccountSelected = onAccountSelected,
    onDestinationSelected = onDestinationSelected,
    shouldAutoConfirmDestination = shouldAutoConfirmDestination,
    onBackToRail = onBackToRail,
    content = content,
  )
}
