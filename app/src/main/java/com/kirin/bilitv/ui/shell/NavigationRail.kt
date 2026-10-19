package com.kirin.bilitv.ui.shell

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import com.kirin.bilitv.ui.common.Text
import com.kirin.bilitv.R
import com.kirin.bilitv.core.storage.UserSession
import com.kirin.bilitv.ui.account.ProfileAvatar
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.focus.inkOnFocus
import com.kirin.bilitv.ui.i18n.convertChineseText
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.BiliMotion
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.LocalHomeColors

/** What the rail marks as current; personal pages all map to [AppDestination.Library]. */
internal sealed interface RailSelection {
  data object Account : RailSelection
  data class Item(val destination: AppDestination) : RailSelection
}

internal fun railSelectionFor(
  destination: AppDestination,
  accountSelected: Boolean,
  tabs: List<AppDestination>,
): RailSelection = when {
  accountSelected -> RailSelection.Account
  destination == AppDestination.Settings || destination in tabs -> RailSelection.Item(destination)
  else -> RailSelection.Item(AppDestination.Library)
}

/**
 * YouTube TV style rail: icons only while content has focus, labels slide out when focus enters.
 * It overlays the content, so expanding never re-lays out the page; [expansion] drives the page scrim.
 */
@Composable
internal fun AppNavigationRail(
  tabs: List<AppDestination>,
  // Read only in lambdas and the draw phase: a page switch must not recompose every rail item.
  selection: State<RailSelection>,
  userSession: UserSession,
  accountFocusRequester: FocusRequester,
  navFocusRequesters: Map<AppDestination, FocusRequester>,
  contentFocusRequester: () -> FocusRequester,
  autoConfirmOnFocus: Boolean,
  onAccountSelected: () -> Unit,
  onDestinationSelected: (AppDestination) -> Unit,
  shouldAutoConfirmDestination: (AppDestination) -> Boolean,
  onExpansionChanged: (Boolean) -> Unit,
  expansion: State<Float>,
  modifier: Modifier = Modifier,
) {
  var focused by remember { mutableStateOf(false) }
  val dwell = com.kirin.bilitv.ui.focus.rememberFocusDwell()
  Column(
    modifier = modifier
      .fillMaxHeight()
      .onPreviewKeyEvent { event ->
        event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight &&
          dwell.flushThenFocus(contentFocusRequester)
      }
      // Fixed width: expanding only fades labels and the panel in (draw phase). Animating the width
      // re-measured every rail item each frame (~20 ms on the target TV). Collapsed, the label area is
      // transparent and focus never rests there, so overlaying the page is harmless.
      .width(BiliSizing.RailExpandedWidth)
      .onFocusChanged {
        if (focused != it.hasFocus) {
          focused = it.hasFocus
          onExpansionChanged(it.hasFocus)
        }
      }
      .padding(horizontal = BiliSpacing.Lg, vertical = BiliSizing.TvSafeAreaVerticalPadding),
    verticalArrangement = Arrangement.spacedBy(BiliSpacing.Xs),
  ) {
    RailItem(
      label = userSession.uname?.let { convertChineseText(it) } ?: stringResource(R.string.nav_login),
      selected = { selection.value == RailSelection.Account },
      expansion = expansion,
      modifier = Modifier.focusRequester(accountFocusRequester)
        .focusProperties { up = FocusRequester.Cancel; right = contentFocusRequester(); left = FocusRequester.Cancel },
      onClick = { dwell.cancel(); onAccountSelected() },
      onFocused = {
        if (autoConfirmOnFocus && selection.value != RailSelection.Account) dwell.schedule(onAccountSelected) else dwell.cancel()
      },
      leading = {
        ProfileAvatar(userSession, Modifier.size(BiliSizing.RailAvatarSize).clip(CircleShape))
      },
      hasImage = true,
    )
    Spacer(Modifier.height(BiliSpacing.Md))
    tabs.forEach { destination ->
      RailDestinationItem(destination, selection, expansion, navFocusRequesters, contentFocusRequester,
        onDestinationSelected, shouldAutoConfirmDestination, dwell)
    }
    Spacer(Modifier.weight(1f))
    RailDestinationItem(AppDestination.Settings, selection, expansion, navFocusRequesters, contentFocusRequester,
      onDestinationSelected, shouldAutoConfirmDestination, dwell, isLast = true)
  }
}

@Composable
private fun RailDestinationItem(
  destination: AppDestination,
  selection: State<RailSelection>,
  expansion: State<Float>,
  navFocusRequesters: Map<AppDestination, FocusRequester>,
  contentFocusRequester: () -> FocusRequester,
  onDestinationSelected: (AppDestination) -> Unit,
  shouldAutoConfirmDestination: (AppDestination) -> Boolean,
  dwell: com.kirin.bilitv.ui.focus.FocusDwell,
  isLast: Boolean = false,
) {
  val item = remember(destination) { RailSelection.Item(destination) }
  RailItem(
    label = stringResource(destination.titleRes),
    selected = { selection.value == item },
    expansion = expansion,
    modifier = Modifier.focusRequester(navFocusRequesters.getValue(destination))
      .focusProperties {
        right = contentFocusRequester()
        left = FocusRequester.Cancel
        if (isLast) down = FocusRequester.Cancel
      },
    onClick = { dwell.cancel(); onDestinationSelected(destination) },
    onFocused = {
      if (selection.value != item && shouldAutoConfirmDestination(destination)) dwell.schedule { onDestinationSelected(destination) } else dwell.cancel()
    },
    leading = {
      val colors = LocalHomeColors.current
      Icon(painterResource(destination.iconRes), contentDescription = null, tint = colors.textPrimary,
        modifier = Modifier.size(BiliSizing.RailIconSize))
    },
  )
}

@Composable
private fun RailItem(
  label: String,
  selected: () -> Boolean,
  expansion: State<Float>,
  modifier: Modifier,
  onClick: () -> Unit,
  onFocused: () -> Unit,
  leading: @Composable () -> Unit,
  hasImage: Boolean = false,
) {
  var itemFocused by remember { mutableStateOf(false) }
  BiliFocusableSurface(
    modifier = modifier.fillMaxWidth().height(BiliSizing.RailItemHeight),
    shape = RoundedCornerShape(BiliRadius.Panel),
    scaleOnFocus = false,
    shadowOnFocus = false,
    restingBorderColor = BiliColors.Transparent,
    restingBorderWidth = BiliFocus.NoBorderWidth,
    focusedBorderWidth = BiliFocus.NoBorderWidth,
    // No resting plate (YouTube TV): the current page is told apart by a bright icon and bold label.
    restingBackgroundColor = BiliColors.Transparent,
    onClick = onClick,
    onFocused = onFocused,
    onFocusChanged = { itemFocused = it },
    tintContentOnFocus = !hasImage,
  ) {
    val colors = LocalHomeColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
      // Icons stay centered in the collapsed circle; dimmed unless selected or focused, like YouTube TV.
      Box(
        Modifier.size(BiliSizing.RailItemHeight)
          .graphicsLayer { alpha = if (selected() || itemFocused) 1f else BiliFocus.RailIdleIconAlpha },
        contentAlignment = Alignment.Center,
      ) { leading() }
      Text(
        label,
        color = colors.textPrimary,
        fontSize = BiliTypography.Nav,
        // One weight: changing it per selection would re-measure the label on every page switch.
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        modifier = Modifier
          .padding(end = BiliSpacing.Lg)
          .width(BiliSizing.RailLabelWidth)
          .graphicsLayer { alpha = expansion.value }
          .then(if (hasImage) Modifier.inkOnFocus() else Modifier),
      )
    }
  }
}

/** Expansion progress shared by the rail width and the page scrim. */
@Composable
internal fun rememberRailExpansion(expanded: Boolean): State<Float> = animateFloatAsState(
  targetValue = if (expanded) 1f else 0f,
  animationSpec = spring(dampingRatio = 1f, stiffness = BiliMotion.RailStiffness),
  label = "railExpansion",
)
