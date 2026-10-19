package com.kirin.bilitv.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class HomeColorScheme(
  /** Focus highlight (rings, cursors). */
  val accent: Color,
  /** Single accent: progress, live and current-item marks only. */
  val brand: Color,
  val backgroundTop: Color,
  val backgroundBottom: Color,
  val glassSurface: Color,
  val glassSurfaceStrong: Color,
  val sidebarSurface: Color,
  val glassBorder: Color,
  val cardSurface: Color,
  val cardInfoSurface: Color,
  val cardFocusedSurface: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val textTertiary: Color,
  val shineColor: Color,
  val focusedText: Color,
  val focusedTextSecondary: Color,
  val placeholder: Color,
  val cardShade: Color,
)

val HomeColors = HomeColorScheme(
  accent = BiliHomeThemeColors.FocusFill,
  brand = BiliColors.Accent,
  backgroundTop = BiliHomeThemeColors.Canvas,
  backgroundBottom = BiliHomeThemeColors.Canvas,
  glassSurface = BiliHomeThemeColors.Surface,
  glassSurfaceStrong = BiliHomeThemeColors.SurfaceRaised,
  sidebarSurface = BiliHomeThemeColors.Surface,
  glassBorder = BiliHomeThemeColors.Hairline,
  cardSurface = BiliHomeThemeColors.Surface,
  cardInfoSurface = BiliColors.Transparent,
  cardFocusedSurface = BiliHomeThemeColors.FocusFill,
  textPrimary = BiliHomeThemeColors.TextPrimary,
  textSecondary = BiliHomeThemeColors.TextSecondary,
  textTertiary = BiliHomeThemeColors.TextTertiary,
  shineColor = BiliColors.TextPrimary,
  focusedText = BiliHomeThemeColors.FocusText,
  focusedTextSecondary = BiliHomeThemeColors.FocusTextSecondary,
  placeholder = BiliHomeThemeColors.Placeholder,
  cardShade = BiliHomeThemeColors.CardShade,
)

/** Colors for content that sits on the light focus fill. */
fun HomeColorScheme.onFocusFill(): HomeColorScheme = copy(
  textPrimary = focusedText,
  textSecondary = focusedTextSecondary,
  textTertiary = focusedTextSecondary,
)

internal val PlayerContentColors = HomeColors.copy(
  backgroundTop = BiliColors.PlayerPanel,
  backgroundBottom = BiliColors.PlayerPanel,
  cardSurface = BiliColors.PlayerControlIdle,
  // Same light focus fill as everywhere else, so inverted text reads on it.
  cardFocusedSurface = BiliHomeThemeColors.FocusFill,
  textPrimary = BiliColors.TextPrimary,
  textSecondary = BiliColors.TextSecondary,
  textTertiary = BiliColors.TextTertiary,
)

val LocalHomeColors = staticCompositionLocalOf { HomeColors }

/** Resting plate for the selected tab; lighter than the bar track, far quieter than the focus fill. */
fun HomeColorScheme.navSelectedPlate(): androidx.compose.ui.graphics.Color = glassSurfaceStrong
