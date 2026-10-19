package com.kirin.bilitv.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Icon
import com.kirin.bilitv.ui.common.Text
import com.kirin.bilitv.R
import com.kirin.bilitv.ui.detail.DetailAction
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.theme.*
import kotlinx.coroutines.launch

internal val DefaultNavigationTabs = listOf(AppDestination.Search, AppDestination.Recommend, AppDestination.Hot,
  AppDestination.Ranking, AppDestination.Dynamic, AppDestination.History, AppDestination.Library)
internal val LocalNavigationTabs = staticCompositionLocalOf { DefaultNavigationTabs }
internal val LocalPersonalPageOrder = staticCompositionLocalOf<List<String>> { emptyList() }

internal fun navigationTabs(keys: List<String>): List<AppDestination> {
  // Older layouts stored "Settings" as the slot for 我的; it now maps to Library, and Settings is fixed in the rail.
  val tabs = keys.mapNotNull { key ->
    if (key == AppDestination.Settings.name) AppDestination.Library else AppDestination.entries.find { it.name == key }
  }.distinct()
  return tabs.takeIf { it.size in 3..8 && AppDestination.Library in it } ?: DefaultNavigationTabs
}

/** Pages shown as chips under 我的: everything the rail does not hold, in the saved order. */
internal fun personalDestinations(tabs: List<AppDestination>, order: List<String> = emptyList()): List<AppDestination> {
  val available = (PersonalDestinations + AppDestination.entries).distinct()
    .filter { it !in tabs && it != AppDestination.Settings && it != AppDestination.Library }
  return (order.mapNotNull { name -> available.find { it.name == name } } + available).distinct()
}

@Composable
internal fun NavigationCustomizationScreen(
  initialTabs: List<AppDestination>,
  initialPersonalOrder: List<String>,
  onSave: (List<String>, List<String>) -> Unit,
  onBack: () -> Unit,
) {
  var tabs by remember { mutableStateOf(initialTabs) }
  var personal by remember { mutableStateOf(personalDestinations(initialTabs, initialPersonalOrder)) }
  var editing by remember { mutableStateOf<AppDestination?>(null) }
  var message by remember { mutableIntStateOf(0) }
  val colors = LocalHomeColors.current
  val editingLabel = stringResource(R.string.settings_navigation_editing)
  val saveFocus = remember { FocusRequester() }
  val requesters = remember { AppDestination.entries.associateWith { FocusRequester() } }
  val scope = rememberCoroutineScope()

  fun focus(destination: AppDestination) {
    scope.launch { withFrameNanos { }; requesters.getValue(destination).requestFocus() }
  }
  fun move(destination: AppDestination, key: Key) {
    val inTabs = destination in tabs
    val source = if (inTabs) tabs else personal
    val index = source.indexOf(destination)
    if (key == Key.DirectionLeft || key == Key.DirectionRight) {
      val target = index + if (key == Key.DirectionLeft) -1 else 1
      if (target in source.indices) {
        val reordered = source.toMutableList().apply { add(target, removeAt(index)) }
        if (inTabs) tabs = reordered else personal = reordered
      }
    } else if ((inTabs && key == Key.DirectionDown) || (!inTabs && key == Key.DirectionUp)) {
      if (destination == AppDestination.Library || (inTabs && tabs.size <= 3) || (!inTabs && tabs.size >= 8)) {
        message = R.string.settings_navigation_limits
        return
      }
      if (inTabs) { tabs = tabs - destination; personal = personal + destination }
      else { personal = personal - destination; tabs = tabs + destination }
    }
    message = 0
    focus(destination)
  }
  BackHandler { if (editing != null) editing = null else onBack() }
  Column(Modifier.fillMaxSize().padding(horizontal = BiliSizing.TvSafeAreaHorizontalPadding,
    vertical = BiliSizing.TvSafeAreaVerticalPadding), verticalArrangement = Arrangement.spacedBy(BiliSpacing.Lg)) {
    Text(stringResource(R.string.settings_navigation_title), color = colors.textPrimary, fontSize = BiliTypography.ScreenTitle)
    Text(stringResource(R.string.settings_navigation_hint), color = colors.textSecondary, fontSize = BiliTypography.BodySmall)
    Row(horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md)) {
      DetailAction(stringResource(R.string.action_confirm), Modifier.focusRequester(saveFocus)) { onSave(tabs.map { it.name }, personal.map { it.name }) }
      DetailAction(stringResource(R.string.action_cancel), onClick = onBack)
      DetailAction(stringResource(R.string.settings_navigation_reset)) {
        tabs = DefaultNavigationTabs
        personal = personalDestinations(tabs)
        editing = null
        message = 0
      }
    }
    listOf(tabs, personal).forEachIndexed { row, pages ->
      Text(stringResource(if (row == 0) R.string.settings_navigation_group else R.string.nav_personal),
        color = colors.textPrimary, fontSize = BiliTypography.SectionTitle)
      Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Sm)) {
        pages.forEachIndexed { index, destination ->
          key(destination) {
            BiliFocusableSurface(Modifier.width(BiliSizing.NavigationEditorItemWidth).height(BiliSizing.NavigationEditorItemHeight)
              .semantics { stateDescription = if (editing == destination) editingLabel else "" }
              .testTag("navigation-${destination.name}").focusRequester(requesters.getValue(destination))
              .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || event.key !in listOf(Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp, Key.DirectionDown)) false
                else {
                  if (editing == destination) move(destination, event.key)
                  else when (event.key) {
                    Key.DirectionLeft -> pages.getOrNull(index - 1)?.let(::focus)
                    Key.DirectionRight -> pages.getOrNull(index + 1)?.let(::focus)
                    Key.DirectionUp -> if (row == 0) saveFocus.requestFocus() else tabs.getOrNull(index.coerceAtMost(tabs.lastIndex))?.let(::focus)
                    Key.DirectionDown -> if (row == 0) personal.getOrNull(index.coerceAtMost(personal.lastIndex))?.let(::focus) else Unit
                  }
                  true
                }
              },
              scaleOnFocus = false, focusedBorderColor = if (editing == destination) colors.accent else colors.textPrimary,
              restingBorderColor = if (editing == destination) colors.accent else BiliColors.Transparent,
              onClick = { editing = if (editing == destination) null else destination; message = 0 }) {
              Column(Modifier.fillMaxSize().padding(BiliSpacing.Sm), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BiliSpacing.Sm, Alignment.CenterVertically)) {
                Icon(painterResource(destination.iconRes), contentDescription = null, tint = LocalHomeColors.current.textPrimary,
                  modifier = Modifier.size(BiliSizing.PlayerControlIconSize))
                Text(stringResource(destination.titleRes),
                  color = LocalHomeColors.current.textPrimary, fontSize = BiliTypography.BodySmall, maxLines = 2)
              }
            }
          }
        }
      }
    }
    if (message != 0 || editing != null) Text(if (message != 0) stringResource(message) else editingLabel,
      color = colors.textSecondary, fontSize = BiliTypography.BodySmall)
  }
  LaunchedEffect(Unit) { withFrameNanos { }; saveFocus.requestFocus() }
}
