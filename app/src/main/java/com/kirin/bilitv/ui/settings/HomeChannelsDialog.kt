package com.kirin.bilitv.ui.settings

import android.content.Intent
import android.os.Build
import android.media.tv.TvContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import com.kirin.bilitv.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kirin.bilitv.R
import com.kirin.bilitv.core.home.HomeChannelKind
import com.kirin.bilitv.core.home.HomeChannelState
import com.kirin.bilitv.core.home.HomeChannels
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.LocalHomeColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun SettingsHomeChannelsDialog(
  homeChannels: HomeChannels,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  val colors = LocalHomeColors.current
  val rowFocusRequesters = remember(homeChannels) {
    HomeChannelKind.entries.associateWith { FocusRequester() }
  }
  val closeFocusRequester = remember { FocusRequester() }
  var channelStates by remember(homeChannels) { mutableStateOf<List<HomeChannelState>>(emptyList()) }
  var loading by remember(homeChannels) { mutableStateOf(homeChannels.isSupported) }
  var busyKind by remember { mutableStateOf<HomeChannelKind?>(null) }
  var showError by remember { mutableStateOf(false) }

  suspend fun loadChannelStates() {
    if (!homeChannels.isSupported) {
      loading = false
      return
    }
    loading = true
    try {
      channelStates = homeChannels.channels()
      showError = false
    } catch (error: CancellationException) {
      throw error
    } catch (_: Exception) {
      showError = true
    } finally {
      loading = false
    }
  }

  val browsableLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.StartActivityForResult(),
  ) {
    scope.launch {
      loadChannelStates()
      busyKind = null
    }
  }

  LaunchedEffect(homeChannels) {
    loadChannelStates()
    withFrameNanos { }
    if (homeChannels.isSupported) {
      rowFocusRequesters[HomeChannelKind.Recommend]?.requestFocus()
    } else {
      closeFocusRequester.requestFocus()
    }
  }

  fun refreshKind(kind: HomeChannelKind, currentlyBrowsable: Boolean) {
    if (!homeChannels.isSupported || busyKind != null || loading) return
    scope.launch {
      busyKind = kind
      showError = false
      try {
        val channelId = homeChannels.refreshChannel(kind)
        if (currentlyBrowsable) {
          channelStates = homeChannels.channels()
          busyKind = null
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && channelId > 0L) {
          browsableLauncher.launch(createBrowsableRequest(channelId))
        } else {
          showError = true
          busyKind = null
        }
      } catch (error: CancellationException) {
        throw error
      } catch (_: Exception) {
        showError = true
        busyKind = null
      }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.width(BiliSizing.SettingsChoiceWidth),
      color = colors.backgroundBottom,
      shape = RoundedCornerShape(BiliRadius.Card),
    ) {
      Column(
        modifier = Modifier.padding(BiliSpacing.Xl),
        verticalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
      ) {
        Text(
          text = stringResource(R.string.settings_home_channels_title),
          color = colors.textPrimary,
          fontSize = BiliTypography.SectionTitle,
        )
        Text(
          text = if (homeChannels.isSupported) {
            stringResource(R.string.settings_home_channels_description)
          } else {
            stringResource(R.string.settings_home_channels_unsupported)
          },
          color = colors.textSecondary,
          fontSize = BiliTypography.BodySmall,
        )
        if (homeChannels.isSupported) {
          if (loading && channelStates.isEmpty()) {
            CircularProgressIndicator(
              modifier = Modifier.align(Alignment.CenterHorizontally),
              color = BiliColors.TextPrimary,
            )
          }
          HomeChannelKind.entries.forEachIndexed { index, kind ->
            val state = channelStates.firstOrNull { it.kind == kind }
            val currentlyBrowsable = state?.browsable == true
            val previousKind = HomeChannelKind.entries.getOrNull(index - 1)
            val nextKind = HomeChannelKind.entries.getOrNull(index + 1)
            val value = when {
              busyKind == kind -> stringResource(R.string.settings_home_channels_working)
              loading -> stringResource(R.string.settings_home_channels_loading)
              currentlyBrowsable -> stringResource(R.string.settings_home_channels_added)
              else -> stringResource(R.string.settings_home_channels_not_added)
            }
            SettingsOptionRow(
              title = stringResource(kind.titleRes),
              description = "",
              value = value,
              modifier = Modifier
                .focusRequester(rowFocusRequesters.getValue(kind))
                .focusProperties {
                  up = previousKind?.let { rowFocusRequesters.getValue(it) } ?: FocusRequester.Cancel
                  down = nextKind?.let { rowFocusRequesters.getValue(it) } ?: closeFocusRequester
                },
              onClick = {
                refreshKind(
                  kind = kind,
                  currentlyBrowsable = currentlyBrowsable,
                )
              },
            )
          }
          if (showError) {
            Text(
              text = stringResource(R.string.settings_home_channels_error),
              color = colors.textSecondary,
              fontSize = BiliTypography.BodySmall,
            )
          }
        }
        SettingsOptionRow(
          title = stringResource(R.string.action_cancel),
          description = "",
          value = "",
          modifier = Modifier
            .focusRequester(closeFocusRequester)
            .focusProperties {
              up = if (homeChannels.isSupported) {
                HomeChannelKind.entries.lastOrNull()?.let { rowFocusRequesters.getValue(it) }
                  ?: FocusRequester.Cancel
              } else {
                FocusRequester.Cancel
              }
              down = FocusRequester.Cancel
            },
          onClick = onDismiss,
        )
      }
    }
  }
}

@RequiresApi(Build.VERSION_CODES.O)
private fun createBrowsableRequest(channelId: Long): Intent {
  return Intent(TvContract.ACTION_REQUEST_CHANNEL_BROWSABLE)
    .putExtra(TvContract.EXTRA_CHANNEL_ID, channelId)
}
