package com.kirin.bilitv.ui.theme

import androidx.compose.runtime.Composable
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.darkColorScheme

private val BiliTvColorScheme = darkColorScheme(
  primary = BiliColors.TextPrimary,
  onPrimary = BiliColors.OnAccent,
  primaryContainer = BiliColors.SurfaceSelected,
  onPrimaryContainer = BiliColors.TextPrimary,
  inversePrimary = BiliColors.TextPrimary,
  secondary = BiliColors.SurfaceElevated,
  onSecondary = BiliColors.TextPrimary,
  secondaryContainer = BiliColors.SurfaceElevated,
  onSecondaryContainer = BiliColors.TextPrimary,
  tertiary = BiliColors.SurfaceElevated,
  onTertiary = BiliColors.TextPrimary,
  tertiaryContainer = BiliColors.SurfaceElevated,
  onTertiaryContainer = BiliColors.TextPrimary,
  background = BiliColors.Background,
  onBackground = BiliColors.TextPrimary,
  surface = BiliColors.Surface,
  onSurface = BiliColors.TextPrimary,
  surfaceVariant = BiliColors.SurfaceElevated,
  onSurfaceVariant = BiliColors.TextSecondary,
  surfaceTint = BiliColors.Surface,
  inverseSurface = BiliColors.TextPrimary,
  inverseOnSurface = BiliColors.Background,
  error = BiliColors.Accent,
  onError = BiliColors.OnAccent,
  errorContainer = BiliColors.SurfaceSelected,
  onErrorContainer = BiliColors.TextPrimary,
  border = BiliColors.TextPrimary,
  borderVariant = BiliColors.BorderSubtle,
  scrim = BiliColors.OverlayScrim,
)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun BiliTvTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = BiliTvColorScheme,
    content = content,
  )
}
