package com.kirin.bilitv.ui.login

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.kirin.bilitv.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.withFrameNanos
import com.kirin.bilitv.ui.theme.BiliRadius
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.kirin.bilitv.R
import com.kirin.bilitv.core.auth.AuthRepository
import com.kirin.bilitv.core.auth.TvLoginPollResult
import com.kirin.bilitv.core.storage.UserSession
import com.kirin.bilitv.ui.account.AccountProfileCard
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.LocalHomeColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AccountScreen(
  userSession: UserSession,
  authRepository: AuthRepository,
  contentFocusRequester: FocusRequester,
) {
  val performancePolicy = LocalBiliPerformancePolicy.current
  CompositionLocalProvider(
    LocalBiliPerformancePolicy provides performancePolicy.copy(
      cinematicVisualEffectsEnabled = false,
    ),
  ) {
    if (userSession.isLoggedIn) {
      LaunchedEffect(userSession.face, userSession.uname, userSession.isLoggedIn) {
        if (userSession.isLoggedIn && (userSession.face.isNullOrBlank() || userSession.uname.isNullOrBlank())) {
          runCatching {
            authRepository.refreshUserProfile()
          }
        }
      }
      LoggedInAccount(
        userSession = userSession,
        authRepository = authRepository,
        contentFocusRequester = contentFocusRequester,
      )
    } else {
      TvQrLoginPanel(
        authRepository = authRepository,
        contentFocusRequester = contentFocusRequester,
      )
    }
  }
}

@Composable
private fun LoggedInAccount(
  userSession: UserSession,
  authRepository: AuthRepository,
  contentFocusRequester: FocusRequester,
) {
  val coroutineScope = rememberCoroutineScope()
  val homeColors = LocalHomeColors.current
  var confirmLogout by remember { mutableStateOf(false) }
  if (confirmLogout) {
    val cancelFocus = remember { FocusRequester() }
    fun dismiss() { confirmLogout = false; contentFocusRequester.requestFocus() }
    Dialog(onDismissRequest = ::dismiss) {
      Column(
        modifier = Modifier.width(BiliSizing.SettingsChoiceWidth)
          .background(homeColors.backgroundBottom, RoundedCornerShape(BiliRadius.Card))
          .padding(BiliSpacing.Xl),
        verticalArrangement = Arrangement.spacedBy(BiliSpacing.Lg),
      ) {
        Text(stringResource(R.string.account_logout_confirmation), color = homeColors.textPrimary,
          fontSize = BiliTypography.SectionTitle)
        AccountAction(stringResource(R.string.account_logout)) {
          coroutineScope.launch { authRepository.clearSession() }
          confirmLogout = false
        }
        AccountAction(stringResource(R.string.action_cancel), Modifier.focusRequester(cancelFocus), ::dismiss)
      }
      LaunchedEffect(Unit) { withFrameNanos { }; cancelFocus.requestFocus() }
    }
  }
  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(
        horizontal = BiliSizing.TvSafeAreaHorizontalPadding,
        vertical = BiliSizing.TvSafeAreaVerticalPadding,
      ),
    verticalArrangement = Arrangement.spacedBy(BiliSpacing.Xxl),
    horizontalAlignment = Alignment.Start,
  ) {
    Text(
      text = stringResource(R.string.settings_account_section),
      color = homeColors.textPrimary,
      fontSize = BiliTypography.ScreenTitle,
      fontWeight = FontWeight.Bold,
    )
    AccountProfileCard(
      userSession = userSession,
      modifier = Modifier.fillMaxWidth(),
      action = {
        AccountAction(
          text = stringResource(R.string.account_logout),
          modifier = Modifier.focusRequester(contentFocusRequester),
          onClick = { confirmLogout = true },
        )
      },
    )
  }
}

@Composable
private fun TvQrLoginPanel(
  authRepository: AuthRepository,
  contentFocusRequester: FocusRequester,
) {
  val coroutineScope = rememberCoroutineScope()
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  var state by remember { mutableStateOf<QrLoginState>(QrLoginState.Loading) }

  fun generateQrCode() {
    state = QrLoginState.Loading
    coroutineScope.launch {
      state = try {
        val qrCode = authRepository.generateTvQrCode()
        QrLoginState.Waiting(
          authCode = qrCode.authCode,
          qrBitmap = createQrCodeBitmap(qrCode.url, QrCodeSizePx),
        )
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        QrLoginState.Error(error.message.orEmpty())
      }
    }
  }

  LaunchedEffect(Unit) {
    generateQrCode()
  }

  LaunchedEffect(state) {
    val waitingState = state as? QrLoginState.Waiting ?: return@LaunchedEffect
    lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
      while (true) {
        delay(LoginPollIntervalMs)
        when (val result = authRepository.pollTvLogin(waitingState.authCode)) {
          TvLoginPollResult.Waiting -> Unit
          TvLoginPollResult.Scanned -> state = waitingState.copy(scanned = true)
          TvLoginPollResult.Expired -> {
            state = QrLoginState.Expired
            break
          }
          TvLoginPollResult.Success -> {
            state = QrLoginState.Success
            break
          }
          is TvLoginPollResult.Error -> {
            state = QrLoginState.Error(result.message)
            break
          }
        }
      }
    }
  }

  val homeColors = LocalHomeColors.current
  val currentState = state
  Row(
    modifier = Modifier
      .fillMaxSize()
      .padding(
        horizontal = BiliSizing.TvSafeAreaHorizontalPadding,
        vertical = BiliSizing.TvSafeAreaVerticalPadding,
      ),
    horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Xxl),
    verticalAlignment = Alignment.Top,
  ) {
    QrContent(state = currentState)
    Column(
      modifier = Modifier
        .weight(1f)
        .padding(top = BiliSpacing.Md),
      verticalArrangement = Arrangement.spacedBy(BiliSpacing.Lg),
    ) {
      Text(
        text = stringResource(R.string.login_tv_title),
        color = homeColors.textPrimary,
        fontSize = BiliTypography.ScreenTitle,
        fontWeight = FontWeight.Bold,
      )
      if (currentState is QrLoginState.Waiting && !currentState.scanned) {
        Text(
          text = stringResource(R.string.login_status_waiting),
          color = homeColors.textSecondary,
          fontSize = BiliTypography.Body,
        )
      }
      if (currentState !is QrLoginState.Waiting || currentState.scanned) {
        LoginStatusText(state = currentState)
      }
      if (currentState !is QrLoginState.Success) {
        AccountAction(
          text = stringResource(R.string.login_qr_refresh),
          modifier = Modifier.focusRequester(contentFocusRequester),
          onClick = ::generateQrCode,
        )
      }
    }
  }
}

// Same pill button as the detail page actions.
@Composable
private fun AccountAction(
  text: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  BiliFocusableSurface(
    modifier = modifier
      .fillMaxWidth()
      .height(BiliSizing.DetailActionHeight),
    scaleOnFocus = false,
    shadowOnFocus = false,
    shape = RoundedCornerShape(BiliRadius.Pill),
    restingBorderColor = BiliColors.Transparent,
    focusedBorderWidth = BiliFocus.NoBorderWidth,
    restingBorderWidth = BiliFocus.NoBorderWidth,
    restingBackgroundColor = LocalHomeColors.current.cardSurface,
    onClick = onClick,
  ) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      Text(
        text = text,
        color = LocalHomeColors.current.textPrimary,
        fontSize = BiliTypography.Body,
        fontWeight = FontWeight.SemiBold,
      )
    }
  }
}

@Composable
private fun QrContent(state: QrLoginState) {
  Box(
    modifier = Modifier
      .size(BiliSizing.LoginQrContainerSize)
      .background(BiliColors.TextPrimary)
      .padding(BiliSpacing.Lg),
    contentAlignment = Alignment.Center,
  ) {
    val bitmap = (state as? QrLoginState.Waiting)?.qrBitmap
    if (bitmap != null) {
      Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = stringResource(R.string.login_qr_content_description),
        modifier = Modifier.size(BiliSizing.LoginQrImageSize),
      )
    } else if (state is QrLoginState.Loading) {
      com.kirin.bilitv.ui.common.SkeletonBlock(
        Modifier.size(BiliSizing.LoginQrImageSize),
        color = BiliColors.VideoBlack.copy(alpha = com.kirin.bilitv.ui.theme.BiliSkeleton.FillAlpha),
      )
    } else {
      Text(
        text = stringResource(R.string.login_qr_unavailable),
        color = BiliColors.Background,
        fontSize = BiliTypography.Body,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
private fun LoginStatusText(state: QrLoginState) {
  val text = when (state) {
    QrLoginState.Loading -> stringResource(R.string.login_status_loading)
    is QrLoginState.Waiting -> if (state.scanned) {
      stringResource(R.string.login_status_scanned)
    } else {
      stringResource(R.string.login_status_waiting)
    }
    QrLoginState.Expired -> stringResource(R.string.login_status_expired)
    is QrLoginState.Error -> stringResource(R.string.login_status_error)
    QrLoginState.Success -> stringResource(R.string.login_status_success)
  }
  val color = when (state) {
    QrLoginState.Success,
    is QrLoginState.Waiting -> if (state is QrLoginState.Waiting && state.scanned) {
      BiliColors.Aqua
    } else {
      BiliColors.TextSecondary
    }
    QrLoginState.Expired,
    is QrLoginState.Error -> BiliColors.Accent
    QrLoginState.Loading -> BiliColors.TextSecondary
  }

  Text(
    text = text,
    color = color,
    fontSize = BiliTypography.Body,
    fontWeight = FontWeight.Medium,
  )
}

private sealed interface QrLoginState {
  data object Loading : QrLoginState
  data class Waiting(
    val authCode: String,
    val qrBitmap: Bitmap,
    val scanned: Boolean = false,
  ) : QrLoginState
  data object Expired : QrLoginState
  data object Success : QrLoginState
  data class Error(val message: String) : QrLoginState
}

private const val LoginPollIntervalMs = 2_000L
private const val QrCodeSizePx = 360
