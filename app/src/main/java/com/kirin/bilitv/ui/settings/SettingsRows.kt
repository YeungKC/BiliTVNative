package com.kirin.bilitv.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import com.kirin.bilitv.ui.common.Text
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.kirin.bilitv.R
import com.kirin.bilitv.core.i18n.ChineseTextVariant
import com.kirin.bilitv.core.player.CodecCapability
import com.kirin.bilitv.core.player.PlaybackCodecPreference
import com.kirin.bilitv.core.player.PlaybackQualityPreference
import com.kirin.bilitv.core.settings.AppVisualPerformanceMode
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.LocalHomeColors

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.*
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.window.Dialog
import com.kirin.bilitv.ui.theme.BiliRadius

@Composable
internal fun SettingsFlatFocusableSurface(
  modifier: Modifier = Modifier,
  onFocused: () -> Unit = {},
  onClick: () -> Unit,
  content: @Composable () -> Unit,
) {
  val colors = LocalHomeColors.current
  BiliFocusableSurface(
    modifier = modifier,
    scaleOnFocus = false,
    shadowOnFocus = true,
    shape = RoundedCornerShape(BiliRadius.Card),
    focusedBorderColor = BiliColors.Transparent,
    restingBorderColor = BiliColors.Transparent,
    focusedBorderWidth = BiliFocus.NoBorderWidth,
    restingBorderWidth = BiliFocus.NoBorderWidth,
    focusedBackgroundColor = colors.cardFocusedSurface,
    restingBackgroundColor = BiliColors.Transparent,
    onClick = onClick,
    onFocused = onFocused,
    content = content,
  )
}

@Composable
internal fun SettingsOptionRow(
  title: String,
  description: String,
  value: String,
  modifier: Modifier = Modifier,
  onFocused: () -> Unit = {},
  onClick: () -> Unit,
) {
  val colors = LocalHomeColors.current
  val rowHeight = if (description.isBlank()) {
    BiliSizing.SettingsRowHeight
  } else {
    BiliSizing.SettingsRowWithDescriptionHeight
  }
  SettingsFlatFocusableSurface(
    modifier = modifier.fillMaxWidth().height(rowHeight)
      .semantics { stateDescription = value; contentDescription = "$title. $description" },
    onFocused = onFocused,
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier.fillMaxSize().padding(horizontal = BiliSpacing.Lg),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Lg),
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(BiliSpacing.Xs),
      ) {
        Text(title, color = LocalHomeColors.current.textPrimary, fontSize = BiliTypography.Body,
          maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (description.isNotBlank()) {
          Text(description, color = LocalHomeColors.current.textSecondary, fontSize = BiliTypography.BodySmall,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
      }
      Text(value, color = LocalHomeColors.current.textSecondary, fontSize = BiliTypography.Body,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = BiliSizing.SettingsCodecValueWidth))
    }
  }
}

@Composable
internal fun <T> SettingsChoiceRow(
  title: String,
  description: String,
  value: T,
  options: List<T>,
  optionLabel: @Composable (T) -> String,
  modifier: Modifier = Modifier,
  onFocused: () -> Unit = {},
  onSelect: (T) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  val rowFocus = remember { FocusRequester() }
  val colors = LocalHomeColors.current
  SettingsOptionRow(title, description, optionLabel(value), modifier.focusRequester(rowFocus),
    onFocused = onFocused, onClick = { expanded = true })
  if (expanded) {
    val selectedFocus = remember { FocusRequester() }
    fun dismiss() { expanded = false; rowFocus.requestFocus() }
    Dialog(onDismissRequest = ::dismiss) {
      Column(
        modifier = Modifier.width(BiliSizing.SettingsChoiceWidth)
          .background(colors.backgroundBottom, RoundedCornerShape(BiliRadius.Card))
          .padding(BiliSpacing.Xl),
        verticalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
      ) {
        Text(title, color = colors.textPrimary, fontSize = BiliTypography.SectionTitle)
        Text(description, color = colors.textSecondary, fontSize = BiliTypography.BodySmall)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(BiliSpacing.Xs)) {
          itemsIndexed(options) { index, option ->
            SettingsOptionRow(
              title = optionLabel(option), description = "",
              value = if (option == value) stringResource(R.string.settings_option_selected) else "",
              modifier = if (option == value || value !in options && index == 0) {
                Modifier.focusRequester(selectedFocus)
              } else Modifier,
              onClick = { onSelect(option); dismiss() },
            )
          }
          item {
            SettingsOptionRow(stringResource(R.string.action_cancel), "", "", onClick = ::dismiss)
          }
        }
      }
      LaunchedEffect(Unit) { withFrameNanos { }; selectedFocus.requestFocus() }
    }
  }
}

@Composable
internal fun SettingsActionRow(
  title: String,
  description: String,
  value: String,
  modifier: Modifier = Modifier,
  onFocused: () -> Unit = {},
  onClick: () -> Unit,
) = SettingsOptionRow(title, description, value, modifier, onFocused, onClick)

@Composable
internal fun SettingsToggleRow(
  title: String,
  description: String,
  checked: Boolean,
  enabled: Boolean = true,
  modifier: Modifier = Modifier,
  onFocused: () -> Unit = {},
  onCheckedChange: (Boolean) -> Unit,
) {
  SettingsOptionRow(
    title, description,
    stringResource(if (!enabled) R.string.settings_option_unavailable else if (checked) {
      R.string.settings_option_on
    } else R.string.settings_option_off),
    modifier.semantics {
      role = Role.Switch
      toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
      if (!enabled) disabled()
    },
    onFocused,
    onClick = { if (enabled) onCheckedChange(!checked) },
  )
}

internal fun CodecCapability.playbackCodecOptions(): List<PlaybackCodecPreference> {
  return buildList {
    add(PlaybackCodecPreference.Auto)
    if (supportsAv1) add(PlaybackCodecPreference.Av1)
    if (supportsH265) add(PlaybackCodecPreference.H265)
    if (supportsH264) add(PlaybackCodecPreference.H264)
  }
}

@Composable
internal fun ChineseTextVariant.languageLabel(): String {
  return when (this) {
    ChineseTextVariant.Simplified -> stringResource(R.string.settings_language_simplified)
    ChineseTextVariant.HongKong -> stringResource(R.string.settings_language_hong_kong)
    ChineseTextVariant.Taiwan -> stringResource(R.string.settings_language_taiwan)
  }
}

@Composable
internal fun AppVisualPerformanceMode.visualPerformanceLabel(): String {
  return when (this) {
    AppVisualPerformanceMode.Smooth -> stringResource(R.string.settings_visual_performance_smooth)
    AppVisualPerformanceMode.Balanced -> stringResource(R.string.settings_visual_performance_balanced)
    AppVisualPerformanceMode.Refined -> stringResource(R.string.settings_visual_performance_refined)
  }
}

@Composable
internal fun PlaybackQualityPreference.qualityLabel(): String {
  return when (this) {
    PlaybackQualityPreference.Highest -> stringResource(R.string.settings_playback_quality_highest)
    PlaybackQualityPreference.Q1080 -> stringResource(R.string.settings_playback_quality_1080)
    PlaybackQualityPreference.Q720 -> stringResource(R.string.settings_playback_quality_720)
    PlaybackQualityPreference.Q480 -> stringResource(R.string.settings_playback_quality_480)
  }
}

@Composable
internal fun PlaybackCodecPreference.codecLabel(): String {
  return when (this) {
    PlaybackCodecPreference.Auto -> stringResource(R.string.settings_playback_codec_auto)
    PlaybackCodecPreference.H264 -> stringResource(R.string.settings_playback_codec_h264)
    PlaybackCodecPreference.H265 -> stringResource(R.string.settings_playback_codec_h265)
    PlaybackCodecPreference.Av1 -> stringResource(R.string.settings_playback_codec_av1)
  }
}
