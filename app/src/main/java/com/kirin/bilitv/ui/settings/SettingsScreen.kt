package com.kirin.bilitv.ui.settings

import androidx.compose.foundation.focusGroup
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.layout.widthIn
import com.kirin.bilitv.ui.focus.BiliChipRow
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.saveable.rememberSaveable
import com.kirin.bilitv.ui.focus.MarginBringIntoViewSpec
import androidx.compose.foundation.layout.fillMaxWidth
import com.kirin.bilitv.ui.theme.BiliRadius
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import com.kirin.bilitv.ui.common.Text
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.kirin.bilitv.R
import com.kirin.bilitv.core.home.HomeChannels
import com.kirin.bilitv.core.i18n.ChineseTextVariant
import com.kirin.bilitv.core.player.CodecCapability
import com.kirin.bilitv.core.player.PlaybackCodecPreference
import com.kirin.bilitv.core.player.PlaybackQualityPreference
import com.kirin.bilitv.core.settings.AppSettings
import com.kirin.bilitv.core.settings.AppVisualPerformanceMode
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.LocalHomeColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
internal fun SettingsScreen(
  settings: AppSettings,
  cacheSizeText: String,
  codecCapability: CodecCapability,
  firstItemFocusRequester: FocusRequester,
  onMoveLeftToNav: () -> Boolean,
  onVisualPerformanceModeChange: (AppVisualPerformanceMode) -> Unit,
  onChineseTextVariantChange: (ChineseTextVariant) -> Unit,
  onClearCache: () -> Unit,
  onSeekPreviewSpritesEnabledChange: (Boolean) -> Unit,
  onPlaybackQualityPreferenceChange: (PlaybackQualityPreference) -> Unit,
  onPlaybackCodecPreferenceChange: (PlaybackCodecPreference) -> Unit,
  onAirJumpAssistantEnabledChange: (Boolean) -> Unit,
  onConfirmPlaybackExitChange: (Boolean) -> Unit,
  onAutoPlayNextEpisodeChange: (Boolean) -> Unit,
  onAutoPlayRelatedVideoChange: (Boolean) -> Unit,
  onAutoReturnHomeOnCompletionChange: (Boolean) -> Unit,
  onShowClockChange: (Boolean) -> Unit,
  onNavigationLayoutChange: (List<String>, List<String>) -> Unit,
  onAutoRefreshOnSwitchChange: (Boolean) -> Unit,
  homeChannels: HomeChannels? = null,
) {
  val settingFocusRequesters = remember { SettingsFocusableItems.associateWith { FocusRequester() } }
  var category by rememberSaveable { mutableStateOf(SettingsCategory.Playback) }
  var lastFocusedSettingItem by remember { mutableIntStateOf(SettingsItemPlaybackQuality) }
  var showNavigation by remember { mutableStateOf(false) }
  var showHomeChannels by remember { mutableStateOf(false) }
  val listEntryFocusRequester = remember { FocusRequester() }
  val coroutineScope = rememberCoroutineScope()

  fun focusSettingItem(itemIndex: Int) {
    coroutineScope.launch {
      withFrameNanos { }
      settingFocusRequesters[itemIndex]?.requestFocus()
    }
  }

  if (showNavigation) {
    androidx.compose.ui.window.Dialog(onDismissRequest = { showNavigation = false; focusSettingItem(SettingsItemNavigationTabs) },
      properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
    androidx.compose.material3.Surface(color = LocalHomeColors.current.backgroundBottom) {
    com.kirin.bilitv.ui.shell.NavigationCustomizationScreen(
      initialTabs = com.kirin.bilitv.ui.shell.navigationTabs(settings.navigationTabs),
      initialPersonalOrder = settings.personalPageOrder,
      onSave = { tabs, personal -> onNavigationLayoutChange(tabs, personal); showNavigation = false; focusSettingItem(SettingsItemNavigationTabs) },
      onBack = { showNavigation = false; focusSettingItem(SettingsItemNavigationTabs) },
    )
    }
    }
    return
  }
  if (showHomeChannels && homeChannels != null) {
    SettingsHomeChannelsDialog(
      homeChannels = homeChannels,
      onDismiss = {
        showHomeChannels = false
        focusSettingItem(SettingsItemHomeChannels)
      },
    )
  }
  Column(Modifier.fillMaxSize()) {
    BiliChipRow(
      items = SettingsCategory.entries,
      selected = category,
      label = { stringResource(it.titleRes) },
      // The rail's "right" lands on the current category chip.
      selectedFocusRequester = firstItemFocusRequester,
      downFocusRequester = listEntryFocusRequester.takeIf { category != SettingsCategory.About },
      onMoveLeftFromFirst = onMoveLeftToNav,
      onSelect = { category = it },
    )
    if (category == SettingsCategory.About) {
      // Display only (project rule): the panel takes no focus, so focus stays on the About chip.
      SettingsAboutColumn(
        modifier = Modifier
          .padding(start = BiliSizing.TvSafeAreaHorizontalPadding, top = BiliSpacing.Xl)
          .widthIn(max = BiliSizing.SettingsListMaxWidth),
      )
    } else {
      SettingsBehaviorColumn(
        category = category,
        settings = settings,
        cacheSizeText = cacheSizeText,
        codecCapability = codecCapability,
        focusRequesters = settingFocusRequesters,
        onSettingFocused = { itemIndex -> lastFocusedSettingItem = itemIndex },
        onMoveLeftToNav = onMoveLeftToNav,
        onVisualPerformanceModeChange = onVisualPerformanceModeChange,
        onChineseTextVariantChange = onChineseTextVariantChange,
        onClearCache = onClearCache,
        onSeekPreviewSpritesEnabledChange = onSeekPreviewSpritesEnabledChange,
        onPlaybackQualityPreferenceChange = onPlaybackQualityPreferenceChange,
        onPlaybackCodecPreferenceChange = onPlaybackCodecPreferenceChange,
        onAirJumpAssistantEnabledChange = onAirJumpAssistantEnabledChange,
        onConfirmPlaybackExitChange = onConfirmPlaybackExitChange,
        onAutoPlayNextEpisodeChange = onAutoPlayNextEpisodeChange,
        onAutoPlayRelatedVideoChange = onAutoPlayRelatedVideoChange,
        onAutoReturnHomeOnCompletionChange = onAutoReturnHomeOnCompletionChange,
        onShowClockChange = onShowClockChange,
        onNavigationSelected = { showNavigation = true },
        homeChannels = homeChannels,
        onHomeChannelsSelected = { showHomeChannels = true },
        onAutoRefreshOnSwitchChange = onAutoRefreshOnSwitchChange,
        modifier = Modifier
          .padding(horizontal = BiliSizing.TvSafeAreaHorizontalPadding)
          .padding(top = BiliSpacing.Lg)
          .widthIn(max = BiliSizing.SettingsListMaxWidth)
          .focusRequester(listEntryFocusRequester)
          // Entering the list from the chip lands on the first row of the category.
          .focusProperties { onEnter = { settingFocusRequesters[category.firstItem]?.requestFocus() } }
          .focusGroup(),
      )
    }
  }
}

internal enum class SettingsCategory(val titleRes: Int, val firstItem: Int) {
  Playback(R.string.settings_playback_section, SettingsItemPlaybackQuality),
  Interface(R.string.settings_interaction_section, SettingsItemNavigationTabs),
  System(R.string.settings_performance_section, SettingsItemClearCache),
  About(R.string.settings_about_title, SettingsItemClearCache),
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SettingsBehaviorColumn(
  category: SettingsCategory,
  settings: AppSettings,
  cacheSizeText: String,
  codecCapability: CodecCapability,
  focusRequesters: Map<Int, FocusRequester>,
  onSettingFocused: (Int) -> Unit,
  onMoveLeftToNav: () -> Boolean,
  onVisualPerformanceModeChange: (AppVisualPerformanceMode) -> Unit,
  onChineseTextVariantChange: (ChineseTextVariant) -> Unit,
  onClearCache: () -> Unit,
  onSeekPreviewSpritesEnabledChange: (Boolean) -> Unit,
  onPlaybackQualityPreferenceChange: (PlaybackQualityPreference) -> Unit,
  onPlaybackCodecPreferenceChange: (PlaybackCodecPreference) -> Unit,
  onAirJumpAssistantEnabledChange: (Boolean) -> Unit,
  onConfirmPlaybackExitChange: (Boolean) -> Unit,
  onAutoPlayNextEpisodeChange: (Boolean) -> Unit,
  onAutoPlayRelatedVideoChange: (Boolean) -> Unit,
  onAutoReturnHomeOnCompletionChange: (Boolean) -> Unit,
  onShowClockChange: (Boolean) -> Unit,
  onNavigationSelected: () -> Unit,
  homeChannels: HomeChannels?,
  onHomeChannelsSelected: () -> Unit,
  onAutoRefreshOnSwitchChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = androidx.compose.ui.platform.LocalDensity.current
  val bringIntoViewSpec = remember(density) {
    with(density) { MarginBringIntoViewSpec(BiliSizing.DetailFocusTopMargin.toPx(), BiliSizing.DetailFocusBottomMargin.toPx()) }
  }
  CompositionLocalProvider(LocalBringIntoViewSpec provides bringIntoViewSpec) {
    // At most nine rows per category, so a plain scrolling column; system focus search handles up/down.
    Column(
      modifier = modifier
        .verticalScroll(rememberScrollState())
        .padding(bottom = BiliSizing.TvSafeAreaVerticalPadding + BiliSpacing.Xxl),
      verticalArrangement = Arrangement.spacedBy(BiliSpacing.Xs),
    ) {

      if (category == SettingsCategory.Playback) {
        val qualityOptions = remember { PlaybackQualityPreference.entries.toList() }
        val effectivePreference = settings.playbackQualityPreference
        SettingsChoiceRow(
          title = stringResource(R.string.settings_playback_quality_title),
          description = stringResource(R.string.settings_playback_quality_description),
          value = effectivePreference,
        options = qualityOptions,
        optionLabel = { it.qualityLabel() },
          modifier = Modifier
            .focusRequester(focusRequesters.getValue(SettingsItemPlaybackQuality))
            .settingsRowKeys(onMoveLeftToNav),
          onFocused = { onSettingFocused(SettingsItemPlaybackQuality) },
          onSelect = onPlaybackQualityPreferenceChange,
        )
      }
      if (category == SettingsCategory.Playback) {
        val codecOptions = remember(codecCapability) { codecCapability.playbackCodecOptions() }
        val configuredPreference = settings.playbackCodecPreference.takeIf { preference ->
          preference in codecOptions
        } ?: PlaybackCodecPreference.Auto
        val effectivePreference = if (settings.lowSpecMode) {
          PlaybackCodecPreference.H264
        } else {
          configuredPreference
        }
        SettingsChoiceRow(
          title = stringResource(R.string.settings_playback_codec_title),
          description = stringResource(R.string.settings_playback_codec_description),
          value = effectivePreference,
        options = codecOptions,
        optionLabel = { it.codecLabel() },
          modifier = Modifier
            .focusRequester(focusRequesters.getValue(SettingsItemPlaybackCodec))
            .settingsRowKeys(onMoveLeftToNav),
          onFocused = { onSettingFocused(SettingsItemPlaybackCodec) },
          onSelect = onPlaybackCodecPreferenceChange,
        )
      }
      if (category == SettingsCategory.Playback) {
        SettingsToggleRow(
        title = stringResource(R.string.settings_seek_preview_sprites_title),
        description = stringResource(R.string.settings_seek_preview_sprites_description),
        checked = settings.seekPreviewSpritesEnabled,
        modifier = Modifier
          .focusRequester(focusRequesters.getValue(SettingsItemSeekPreviewSprites))
          .settingsRowKeys(onMoveLeftToNav),
        onFocused = { onSettingFocused(SettingsItemSeekPreviewSprites) },
        onCheckedChange = onSeekPreviewSpritesEnabledChange,
      )
    }
    if (category == SettingsCategory.Playback) {
      SettingsToggleRow(
        title = stringResource(R.string.settings_air_jump_assistant_title),
        description = stringResource(R.string.settings_air_jump_assistant_description),
        checked = settings.airJumpAssistantEnabled,
        modifier = Modifier
          .focusRequester(focusRequesters.getValue(SettingsItemAirJumpAssistant))
          .settingsRowKeys(onMoveLeftToNav),
        onFocused = { onSettingFocused(SettingsItemAirJumpAssistant) },
        onCheckedChange = onAirJumpAssistantEnabledChange,
      )
    }
    if (category == SettingsCategory.Playback) {
      SettingsToggleRow(
        title = stringResource(R.string.settings_confirm_playback_exit_title),
        description = stringResource(R.string.settings_confirm_playback_exit_description),
        checked = settings.confirmPlaybackExit,
        modifier = Modifier
          .focusRequester(focusRequesters.getValue(SettingsItemConfirmPlaybackExit))
          .settingsRowKeys(onMoveLeftToNav),
        onFocused = { onSettingFocused(SettingsItemConfirmPlaybackExit) },
        onCheckedChange = onConfirmPlaybackExitChange,
      )
    }
    if (category == SettingsCategory.Playback) {
      SettingsToggleRow(
        title = stringResource(R.string.settings_auto_play_next_episode_title),
        description = stringResource(R.string.settings_auto_play_next_episode_description),
        checked = settings.autoPlayNextEpisode,
        modifier = Modifier
          .focusRequester(focusRequesters.getValue(SettingsItemAutoPlayNextEpisode))
          .settingsRowKeys(onMoveLeftToNav),
        onFocused = { onSettingFocused(SettingsItemAutoPlayNextEpisode) },
        onCheckedChange = onAutoPlayNextEpisodeChange,
      )
    }
    if (category == SettingsCategory.Playback) {
      SettingsToggleRow(
        title = stringResource(R.string.settings_auto_play_related_video_title),
        description = stringResource(R.string.settings_auto_play_related_video_description),
        checked = settings.autoPlayRelatedVideo,
        modifier = Modifier
          .focusRequester(focusRequesters.getValue(SettingsItemAutoPlayRelatedVideo))
          .settingsRowKeys(onMoveLeftToNav),
        onFocused = { onSettingFocused(SettingsItemAutoPlayRelatedVideo) },
        onCheckedChange = onAutoPlayRelatedVideoChange,
      )
    }
    if (category == SettingsCategory.Playback) {
      SettingsToggleRow(
        title = stringResource(R.string.settings_auto_return_home_on_completion_title),
        description = stringResource(R.string.settings_auto_return_home_on_completion_description),
        checked = settings.autoReturnHomeOnCompletion,
        modifier = Modifier
          .focusRequester(focusRequesters.getValue(SettingsItemAutoReturnHomeOnCompletion))
          .settingsRowKeys(onMoveLeftToNav),
        onFocused = { onSettingFocused(SettingsItemAutoReturnHomeOnCompletion) },
        onCheckedChange = onAutoReturnHomeOnCompletionChange,
      )
    }
    if (category == SettingsCategory.Playback) {
      SettingsToggleRow(
        title = stringResource(R.string.settings_show_clock_title),
        description = stringResource(R.string.settings_show_clock_description),
        checked = settings.showClock,
        modifier = Modifier
          .focusRequester(focusRequesters.getValue(SettingsItemShowClock))
          .settingsRowKeys(onMoveLeftToNav),
        onFocused = { onSettingFocused(SettingsItemShowClock) },
        onCheckedChange = onShowClockChange,
      )
    }

    if (category == SettingsCategory.Interface) {
      SettingsOptionRow(
        title = stringResource(R.string.settings_navigation_title), description = "", value = "",
        modifier = Modifier.focusRequester(focusRequesters.getValue(SettingsItemNavigationTabs))
          .settingsRowKeys(onMoveLeftToNav),
        onFocused = { onSettingFocused(SettingsItemNavigationTabs) }, onClick = onNavigationSelected,
      )
    }
    if (category == SettingsCategory.Interface) {
      val homeChannelsAvailable = homeChannels != null
      SettingsOptionRow(
        title = stringResource(R.string.settings_home_channels_title),
        description = if (homeChannelsAvailable) {
          stringResource(R.string.settings_home_channels_description)
        } else {
          stringResource(R.string.settings_home_channels_unsupported)
        },
        value = stringResource(
          if (homeChannelsAvailable) R.string.settings_home_channels_manage
          else R.string.settings_option_unavailable,
        ),
        modifier = Modifier
          .focusRequester(focusRequesters.getValue(SettingsItemHomeChannels))
          .then(if (homeChannelsAvailable) Modifier else Modifier.semantics { disabled() })
          .settingsRowKeys(onMoveLeftToNav),
        onFocused = { onSettingFocused(SettingsItemHomeChannels) },
        onClick = { if (homeChannelsAvailable) onHomeChannelsSelected() },
      )
    }
    if (category == SettingsCategory.Interface) {
      val performanceOptions = remember { AppVisualPerformanceMode.entries.toList() }
      val effectiveMode = settings.visualPerformanceMode
      SettingsChoiceRow(
        title = stringResource(R.string.settings_visual_performance_title),
        description = stringResource(R.string.settings_visual_performance_description),
        value = effectiveMode,
        options = performanceOptions,
        optionLabel = { it.visualPerformanceLabel() },
        modifier = Modifier
          .focusRequester(focusRequesters.getValue(SettingsItemVisualPerformanceMode))
          .settingsRowKeys(onMoveLeftToNav),
        onFocused = { onSettingFocused(SettingsItemVisualPerformanceMode) },
        onSelect = onVisualPerformanceModeChange,
      )
    }
    if (category == SettingsCategory.Interface) {
      SettingsToggleRow(
        title = stringResource(R.string.settings_auto_refresh_on_switch_title),
        description = stringResource(R.string.settings_auto_refresh_on_switch_description),
        checked = settings.autoRefreshOnSwitch,
        modifier = Modifier
          .focusRequester(focusRequesters.getValue(SettingsItemAutoRefreshOnSwitch))
          .settingsRowKeys(onMoveLeftToNav),
        onFocused = { onSettingFocused(SettingsItemAutoRefreshOnSwitch) },
        onCheckedChange = onAutoRefreshOnSwitchChange,
      )
    }



    if (category == SettingsCategory.System) {
      SettingsActionRow(
        title = stringResource(R.string.settings_clear_cache_title),
        description = stringResource(R.string.settings_clear_cache_description),
        value = cacheSizeText,
        modifier = Modifier
          .focusRequester(focusRequesters.getValue(SettingsItemClearCache))
          .settingsRowKeys(onMoveLeftToNav),
        onFocused = { onSettingFocused(SettingsItemClearCache) },
        onClick = onClearCache,
      )
    }
    if (category == SettingsCategory.System) {
      val languageOptions = remember { ChineseTextVariant.entries.toList() }
      val effectiveVariant = settings.chineseTextVariant
      SettingsChoiceRow(
        title = stringResource(R.string.settings_language_title),
        description = stringResource(R.string.settings_language_description),
        value = effectiveVariant,
        options = languageOptions,
        optionLabel = { it.languageLabel() },
        modifier = Modifier
          .focusRequester(focusRequesters.getValue(SettingsItemChineseTextVariant))
          .settingsRowKeys(onMoveLeftToNav),
        onFocused = { onSettingFocused(SettingsItemChineseTextVariant) },
        onSelect = onChineseTextVariantChange,
      )
    }

  }
  }
}

private const val SettingsItemPlaybackQuality = 1
private const val SettingsItemPlaybackCodec = 2
private const val SettingsItemSeekPreviewSprites = 3
private const val SettingsItemAirJumpAssistant = 4
private const val SettingsItemConfirmPlaybackExit = 5
private const val SettingsItemAutoPlayNextEpisode = 6
private const val SettingsItemAutoPlayRelatedVideo = 7
private const val SettingsItemAutoReturnHomeOnCompletion = 8
private const val SettingsItemShowClock = 9
private const val SettingsItemNavigationTabs = 11
private const val SettingsItemHomeChannels = 12
private const val SettingsItemVisualPerformanceMode = 13
private const val SettingsItemAutoRefreshOnSwitch = 15
private const val SettingsItemClearCache = 17
private const val SettingsItemChineseTextVariant = 18

private val SettingsFocusableItems = listOf(
  SettingsItemPlaybackQuality,
  SettingsItemPlaybackCodec,
  SettingsItemSeekPreviewSprites,
  SettingsItemAirJumpAssistant,
  SettingsItemConfirmPlaybackExit,
  SettingsItemAutoPlayNextEpisode,
  SettingsItemAutoPlayRelatedVideo,
  SettingsItemAutoReturnHomeOnCompletion,
  SettingsItemShowClock,
  SettingsItemNavigationTabs,
  SettingsItemHomeChannels,
  SettingsItemVisualPerformanceMode,
  SettingsItemAutoRefreshOnSwitch,
  SettingsItemClearCache,
  SettingsItemChineseTextVariant,
)
