package com.kirin.bilitv.ui.shell

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.kirin.bilitv.ui.focus.BiliChipRow
import com.kirin.bilitv.ui.focus.LocalContentTopExit
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing

internal val PersonalDestinations = listOf(
  AppDestination.FollowBangumi, AppDestination.FollowUps, AppDestination.WatchLater,
  AppDestination.History, AppDestination.Favorite, AppDestination.Weekly,
)

/** 我的: the personal pages as a chip row above the selected page, YouTube Library style. */
@Composable
internal fun LibraryScreen(
  pages: List<AppDestination>,
  selectedDestination: AppDestination,
  chipFocusRequester: FocusRequester,
  contentFocusRequester: FocusRequester,
  railFocusRequester: FocusRequester,
  onDestinationSelected: (AppDestination) -> Unit,
  content: @Composable () -> Unit,
) {
  val topExit = remember(chipFocusRequester) {
    { runCatching { chipFocusRequester.requestFocus() }.getOrDefault(true) }
  }
  Column(Modifier.fillMaxSize()) {
    BiliChipRow(
      items = pages,
      selected = selectedDestination,
      label = { stringResource(it.titleRes) },
      selectedFocusRequester = chipFocusRequester,
      downFocusRequester = contentFocusRequester,
      onMoveLeftFromFirst = { runCatching { railFocusRequester.requestFocus() }.getOrDefault(false) },
      onSelect = onDestinationSelected,
    )
    Box(Modifier.weight(1f).fillMaxWidth()) {
      CompositionLocalProvider(LocalContentTopExit provides topExit, content = content)
    }
  }
}
