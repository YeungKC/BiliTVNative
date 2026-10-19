package com.kirin.bilitv.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import com.kirin.bilitv.ui.common.Text
import com.kirin.bilitv.R
import com.kirin.bilitv.core.model.FavoriteFolder
import com.kirin.bilitv.core.network.VideoActionState
import com.kirin.bilitv.core.network.VideoRepository
import com.kirin.bilitv.core.player.PlaybackVideoMetadata
import com.kirin.bilitv.ui.settings.SettingsOptionRow
import com.kirin.bilitv.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun VideoDetailActions(
  metadata: PlaybackVideoMetadata?,
  isLoggedIn: Boolean,
  repository: VideoRepository,
  feedbackMessage: Int = 0,
  interactionOnly: Boolean = false,
  includeFollow: Boolean = true,
  firstFocusRequester: FocusRequester? = null,
  primaryActions: @Composable RowScope.() -> Unit = {},
) {
  val colors = LocalHomeColors.current
  val scope = rememberCoroutineScope()
  var state by remember(metadata?.aid) { mutableStateOf<VideoActionState?>(null) }
  var following by remember(metadata?.ownerMid) { mutableStateOf<Boolean?>(null) }
  var loadFailed by remember(metadata?.aid) { mutableStateOf(false) }
  var retry by remember { mutableIntStateOf(0) }
  var panel by remember { mutableStateOf<DetailActionPanel?>(null) }
  var folders by remember { mutableStateOf<List<FavoriteFolder>?>(null) }
  var foldersFailed by remember { mutableStateOf(false) }
  var busy by remember { mutableStateOf(false) }
  var message by remember { mutableIntStateOf(0) }
  val requesters = remember { DetailActionPanel.entries.associateWith { FocusRequester() } }
  var returnTarget by remember { mutableStateOf(DetailActionPanel.Like) }

  LaunchedEffect(metadata?.aid, isLoggedIn, retry) {
    if (!isLoggedIn || metadata == null) return@LaunchedEffect
    loadFailed = false
    try {
      state = repository.getVideoActionState(metadata.aid)
      following = if (includeFollow || interactionOnly) repository.checkFollowStatus(metadata.ownerMid) else false
    } catch (cancelled: CancellationException) { throw cancelled
    } catch (_: Exception) { loadFailed = true }
  }

  fun dismiss() {
    if (busy) return
    panel = null
    requesters.getValue(returnTarget).requestFocus()
  }
  fun write(action: suspend () -> Unit) {
    if (busy) return
    busy = true
    message = 0
    scope.launch {
      try {
        action()
        message = R.string.detail_action_succeeded
        busy = false
        dismiss()
      } catch (cancelled: CancellationException) { throw cancelled
      } catch (_: Exception) { message = R.string.detail_action_failed
      } finally { busy = false }
    }
  }
  LaunchedEffect(panel, metadata?.aid) {
    if (panel != DetailActionPanel.Favorite || metadata == null) return@LaunchedEffect
    folders = null
    foldersFailed = false
    try { folders = repository.getFavoriteFolders(metadata.aid)
    } catch (cancelled: CancellationException) { throw cancelled
    } catch (_: Exception) { foldersFailed = true }
  }

  Column(verticalArrangement = Arrangement.spacedBy(BiliSpacing.Sm)) {
    Row(horizontalArrangement = Arrangement.spacedBy(if (interactionOnly) BiliSpacing.Xxl else BiliSpacing.Lg)) {
      primaryActions()
      val actions = if (interactionOnly) listOf(DetailActionPanel.Follow, DetailActionPanel.Like, DetailActionPanel.Favorite)
        else DetailActionPanel.entries.filter { includeFollow || it != DetailActionPanel.Follow }
      actions.forEach { action ->
        val label = when (action) {
          DetailActionPanel.Like -> if (state?.liked == true) R.string.detail_liked else R.string.detail_like
          DetailActionPanel.Coin -> if ((state?.coins ?: 0) > 0) R.string.detail_coined else R.string.detail_coin
          DetailActionPanel.Favorite -> if (state?.favorited == true) R.string.detail_favorited else R.string.detail_favorite
          DetailActionPanel.Follow -> if (following == true) R.string.detail_followed else R.string.detail_follow
        }
        DetailAction(
          stringResource(label),
          iconRes = when (action) {
            DetailActionPanel.Like -> R.drawable.ic_action_like
            DetailActionPanel.Coin -> R.drawable.ic_action_coin
            DetailActionPanel.Favorite -> R.drawable.ic_nav_favorite
            DetailActionPanel.Follow -> R.drawable.ic_nav_account
          },
          loading = action == DetailActionPanel.Follow && (busy || (isLoggedIn && following == null && !loadFailed)),
          count = when (action) {
            DetailActionPanel.Like -> metadata?.likeCount
            DetailActionPanel.Coin -> metadata?.coinCount
            DetailActionPanel.Favorite -> metadata?.favoriteCount
            DetailActionPanel.Follow -> null
          },
          modifier = Modifier.focusRequester(requesters.getValue(action))
            .then(if (action == actions.first() && firstFocusRequester != null) Modifier.focusRequester(firstFocusRequester) else Modifier),
        ) {
          if (loadFailed) { retry++; return@DetailAction }
          message = when {
            !isLoggedIn -> R.string.detail_sign_in_required
            metadata == null || state == null || following == null -> R.string.detail_action_state_loading
            action == DetailActionPanel.Follow && metadata.ownerMid <= 0 -> R.string.detail_action_unavailable
            else -> 0
          }
          if (message == 0) { returnTarget = action; panel = action }
        }
      }
    }
    // Keep action feedback from shifting the sections below it.
    Box(Modifier.fillMaxWidth().height(BiliSizing.DetailFeedbackHeight)) {
      if (loadFailed) {
        Text(stringResource(R.string.detail_action_retry_hint), color = colors.textSecondary, fontSize = BiliTypography.BodySmall)
      } else if ((message != 0 || feedbackMessage != 0) && panel == null) {
        Text(stringResource(if (message != 0) message else feedbackMessage), color = colors.textSecondary, fontSize = BiliTypography.BodySmall)
      }
    }
  }

  val selectedPanel = panel
  val current = state
  val info = metadata
  if (selectedPanel != null && current != null && info != null) {
    val cancelFocus = remember { FocusRequester() }
    Dialog(onDismissRequest = ::dismiss) {
      Column(
        Modifier.width(BiliSizing.SettingsChoiceWidth)
          .background(colors.backgroundBottom, RoundedCornerShape(BiliRadius.Card)).padding(BiliSpacing.Xl),
        verticalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
      ) {
        Text(stringResource(when (selectedPanel) {
          DetailActionPanel.Like -> if (current.liked) R.string.detail_unlike_confirm else R.string.detail_like_confirm
          DetailActionPanel.Coin -> R.string.detail_coin_confirm
          DetailActionPanel.Favorite -> R.string.detail_choose_favorite
          DetailActionPanel.Follow -> if (following == true) R.string.detail_unfollow_confirm else R.string.detail_follow_confirm
        }), color = colors.textPrimary, fontSize = BiliTypography.SectionTitle)
        LazyColumn(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(BiliSpacing.Sm)) {
          when (selectedPanel) {
            DetailActionPanel.Like -> item {
              SettingsOptionRow(stringResource(R.string.action_confirm), "", "", onClick = {
                write { repository.setVideoLike(info.aid, !current.liked); state = current.copy(liked = !current.liked) }
              })
            }
            DetailActionPanel.Coin -> {
              val remaining = 2 - current.coins
              if (remaining <= 0) item {
                Text(stringResource(R.string.detail_coin_limit), color = colors.textSecondary, fontSize = BiliTypography.Body)
              }
              items((1..remaining.coerceAtLeast(0)).toList()) { amount ->
                SettingsOptionRow(stringResource(R.string.detail_coin_amount, amount), "", "", onClick = {
                  write {
                    repository.addVideoCoins(info.aid, amount)
                    state = current.copy(coins = current.coins + amount, liked = true)
                  }
                })
              }
            }
            DetailActionPanel.Favorite -> {
              if (folders == null) item {
                if (foldersFailed) Text(stringResource(R.string.detail_action_failed),
                  color = colors.textSecondary, fontSize = BiliTypography.Body)
                else Column(verticalArrangement = Arrangement.spacedBy(BiliSpacing.Xl)) {
                  repeat(com.kirin.bilitv.ui.theme.BiliSkeleton.RowCount) {
                    com.kirin.bilitv.ui.common.SkeletonLine(com.kirin.bilitv.ui.theme.BiliSkeleton.TitleLongWidthFraction)
                  }
                }
              }
              if (folders?.isEmpty() == true) item {
                Text(stringResource(R.string.favorite_empty), color = colors.textSecondary, fontSize = BiliTypography.Body)
              }
              items(folders.orEmpty(), key = { it.mediaId }) { folder ->
                SettingsOptionRow(folder.title, "", stringResource(
                  if (folder.containsVideo) R.string.detail_remove_favorite else R.string.detail_add_favorite,
                ), onClick = {
                  write {
                    repository.setVideoFavorite(info.aid, folder.mediaId, !folder.containsVideo)
                    state = current.copy(favorited = !folder.containsVideo || folders.orEmpty().any {
                      it.mediaId != folder.mediaId && it.containsVideo
                    })
                  }
                })
              }
            }
            DetailActionPanel.Follow -> item {
              SettingsOptionRow(stringResource(R.string.action_confirm), "", "", onClick = {
                write {
                  check(repository.setFollowStatus(info.ownerMid, following != true))
                  following = following != true
                }
              })
            }
          }
        }
        if (busy || message != 0) Text(stringResource(if (busy) R.string.recommend_loading else message),
          color = colors.textSecondary, fontSize = BiliTypography.BodySmall)
        SettingsOptionRow(stringResource(R.string.action_cancel), "", "",
          modifier = Modifier.focusRequester(cancelFocus), onClick = ::dismiss)
      }
      LaunchedEffect(Unit) { withFrameNanos { }; cancelFocus.requestFocus() }
    }
  }
}

private enum class DetailActionPanel { Like, Coin, Favorite, Follow }

@Composable
internal fun OwnerFollowAction(mid: Long, repository: VideoRepository, isLoggedIn: Boolean) {
  var following by remember(mid) { mutableStateOf<Boolean?>(null) }
  var busy by remember(mid) { mutableStateOf(false) }
  var failed by remember(mid) { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  LaunchedEffect(mid, isLoggedIn) {
    following = null
    failed = false
    if (mid <= 0) { following = false; return@LaunchedEffect }
    try { following = repository.checkFollowStatus(mid)
    } catch (cancelled: CancellationException) { throw cancelled
    } catch (_: Exception) { failed = true }
  }
  Column {
    DetailAction(stringResource(if (failed) R.string.action_retry else if (following == true) R.string.detail_followed else R.string.detail_follow),
      loading = busy || (following == null && !failed)) {
      if (!busy && mid > 0) {
        busy = true
        scope.launch {
          try {
            val current = following
            if (current == null) following = repository.checkFollowStatus(mid)
            else {
              check(isLoggedIn && repository.setFollowStatus(mid, !current))
              following = !current
            }
            failed = false
          } catch (cancelled: CancellationException) { throw cancelled
          } catch (_: Exception) { failed = true
          } finally { busy = false }
        }
      }
    }
  }
}
