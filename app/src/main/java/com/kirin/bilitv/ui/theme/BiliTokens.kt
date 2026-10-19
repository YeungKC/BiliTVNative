package com.kirin.bilitv.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object BiliColors {
  val VideoBlack = Color(0xFF000000)
  /** The only accent: progress fills, live marks and the current item. Everything else is neutral. */
  val Accent = Color(0xFFFB7299)
  val Aqua = Color(0xFF35D0BA)
  val AirJumpGreen = Color(0xFF35D66B)
  val Background = Color(0xFF0F0F0F)
  val Surface = Color(0xFF1A1A20)
  val SurfaceElevated = Color(0xFF24242C)
  val SurfaceSelected = Color(0xFF302833)
  val Border = Color(0xFF3D3A40)
  val BorderSubtle = Color(0xFF2D2B30)
  val OverlayScrim = Color(0xE6000000)
  val OverlayStrong = Color(0xCC000000)
  val OverlayTransparent = Color(0x00000000)
  val ProgressTrack = Color(0x4DFFFFFF)
  val ProgressBuffered = Color(0x3DFFFFFF)
  val PlayerPanel = Color(0xF21F1F1F)
  val PlayerPanelDivider = Color(0x1AFFFFFF)
  val PlayerPanelFocused = Color(0xFF424242)
  val PlayerControlIdle = Color(0x26FFFFFF)
  val PlayerControlFocused = Color(0xCCFFFFFF)
  val PlayerFocusGlow = Color(0x99FFFFFF)
  val TextPrimary = Color(0xFFFFFFFF)
  val TextSecondary = Color(0xB3FFFFFF)
  val TextTertiary = Color(0x80FFFFFF)
  val OnAccent = Color(0xFF25151B)
  val Transparent = Color(0x00000000)
}

object BiliHomeThemeColors {
  // Browse pages share one dark canvas; it equals the window background so Compose never repaints it.
  // Neutral greys measured from YouTube on TV (#0F0F0F canvas, #272727 controls, #AAAAAA meta).
  val Canvas = BiliColors.Background
  val TextPrimary = Color(0xFFF1F1F1)
  val TextSecondary = Color(0xFFAAAAAA)
  val TextTertiary = Color(0xFF717171)
  val Surface = Color(0xFF272727)
  val SurfaceRaised = Color(0xFF3F3F3F)
  val Placeholder = Color(0xFF1F1F1F)
  val Hairline = Color(0x1AFFFFFF)
  val FocusFill = Color(0xFFF1F1F1)
  val FocusText = Color(0xFF0F0F0F)
  val FocusTextSecondary = Color(0xFF494949)
  val CardShade = Color(0xA6000000)
}

object BiliSpacing {
  val None = 0.dp
  val Xxs = 2.dp
  val Xs = 4.dp
  val Sm = 8.dp
  val Md = 12.dp
  val Lg = 16.dp
  val Xl = 24.dp
  val Xxl = 32.dp
}

object BiliRadius {
  val None = 0.dp
  val Card = 12.dp
  val Badge = 6.dp
  val Panel = 12.dp
  val Pill = 999.dp
  val Sidebar = 30.dp
}

object BiliSizing {
  val SidebarWidth = 76.dp
  val RailCollapsedWidth = 80.dp
  val RailExpandedWidth = 256.dp
  val RailContentGap = 24.dp
  val RailScrimWidth = 400.dp
  val RailItemHeight = 40.dp
  val RailIconSize = 22.dp
  val RailAvatarSize = 28.dp
  val RailLabelWidth = 160.dp
  val ChipHeight = 40.dp
  val CreatorAvatarSize = 72.dp
  val CreatorTileWidth = 200.dp
  val CreatorTileHeight = 200.dp
  val NavItemHeight = 48.dp
  val NavIconSize = 24.dp
  val SidebarNavGroupTopPadding = 58.dp
  val SidebarNavGroupSpacing = 26.dp
  val AccountAvatarSize = 40.dp
  val CommentAvatarSize = 32.dp
  val AccountAvatarContainerSize = 50.dp
  val AccountProfileAvatarSize = 96.dp
  val AccountProfilePanelWidth = 520.dp
  val AccountProfilePanelHeight = 220.dp
  val AccountVipBadgeSize = 20.dp
  val AccountProfileVipBadgeSize = 34.dp
  val ContentPadding = 16.dp
  val TvSafeAreaHorizontalPadding = 58.dp
  val TvSafeAreaVerticalPadding = 28.dp
  // Keep the legacy name as an alias so every TV page shares the same safe rail.
  val TvMainContentStartPadding = TvSafeAreaHorizontalPadding
  val TopNavigationSurfaceHeight = 36.dp
  val TopNavigationVerticalInset = 20.dp
  val ContentTopFadeHeight = 28.dp
  val TopNavigationHeight = TopNavigationVerticalInset * 2 + TopNavigationSurfaceHeight
  val TopNavigationRailMaxWidth = 556.dp
  val TopNavigationItemGap = 16.dp
  val TopNavigationItemMinWidth = 72.dp
  val TopNavigationItemHorizontalPadding = 16.dp
  val TopNavigationIndicatorWidth = 24.dp
  val TopNavigationIndicatorHeight = 3.dp
  val TopNavigationAccountWidth = 72.dp
  val TopNavigationAccountHeight = 36.dp
  val HomeBrowseRowSpacing = 16.dp
  val HomeBrowseTitleToRowSpacing = 12.dp
  val HomeBrowseSectionSpacing = 28.dp
  val HomeSectionTabHorizontalPadding = 8.dp
  val HomeSectionTabVerticalPadding = 4.dp
  val DetailBackdropWidth = 600.dp
  val DetailInfoWidth = 480.dp
  val DetailHeaderMinHeight = 250.dp
  val DetailActionHeight = 52.dp
  val DetailFeedbackHeight = 24.dp
  val DetailActionMinWidth = 112.dp
  val DetailPrimaryActionWidth = 188.dp
  val DetailIconActionWidth = 88.dp
  val DetailActionLabelHeight = 22.dp
  val DetailActionCountHeight = 18.dp
  val DetailOwnerHeight = 52.dp
  val DetailFollowerSkeletonWidth = 72.dp
  val DetailSummaryTopPadding = 36.dp
  val DetailFocusTopMargin = 80.dp
  val DetailFocusBottomMargin = 40.dp
  val PersonalMenuWidth = 260.dp
  val MenuItemHeight = 48.dp
  val NavigationEditorItemHeight = 104.dp
  val NavigationEditorItemWidth = 96.dp
  const val DetailBackgroundWidthPx = 16
  const val DetailBackgroundHeightPx = 9
  val DetailCoverWidthPx = 960
  val DetailCoverHeightPx = 540
  val VideoCardWidth = 248.dp
  // Matches a four-column home grid card so rows and grids read as one system.
  val RowCardWidth = 240.dp
  val CommentCardWidth = 360.dp
  val CommentCardHeight = 172.dp
  // Three large thumbnails per row read better from the couch than four small ones, and draw less.
  const val VideoGridColumns = 3
  val NarrowGridMaxWidth = 480.dp
  val CompactGridMaxWidth = 760.dp
  val VideoGridSpacing = 24.dp
  val VideoGridHorizontalPadding = 0.dp
  val HomeVideoGridTopPadding = 40.dp
  val HomeVideoGridTopBleed = 16.dp
  val SearchResultCardWidth = 192.dp
  val SearchVideoGridHorizontalPadding = 16.dp
  val TouchPullRefreshTriggerDistance = 72.dp
  val TouchPullRefreshMaxDistance = 112.dp
  val TouchPullRefreshSpinnerSize = 28.dp
  val TouchPullRefreshIndicatorTopPadding = 0.dp
  val TouchPullRefreshContentTravel = 58.dp
  val VideoGridBottomPadding = 72.dp
  val VideoCardMinHeight = 240.dp
  const val VideoThumbnailAspectRatio = 16f / 9f
  val VideoTextHeight = 88.dp
  val TitleMarqueeVelocity = 40.dp
  val VideoCoverGradientHeight = 60.dp
  val VideoBadgeMinHeight = 22.dp
  val VideoProgressBarHeight = 4.dp
  val VideoOverlayIconSize = 14.dp
  val OwnerAvatarSize = 24.dp
  val SettingsRowHeight = 52.dp
  val SettingsRowWithDescriptionHeight = 80.dp
  val SettingsChoiceWidth = 420.dp
  val SettingsListMaxWidth = 720.dp
  val AboutQrImageSize = 96.dp
  val SettingsChipHeight = 44.dp
  val SettingsCodecValueWidth = 112.dp
  val SettingsHomeSectionGridHeight = 156.dp
  const val SettingsHomeSectionColumns = 4
  val HomeSectionTabHeight = 40.dp
  val HomeSectionTabMinWidth = 72.dp
  val HomeSectionTabCompactMinWidth = 44.dp
  val SearchKeyboardPanelWidth = 380.dp
  val SearchInputHeight = 44.dp
  val SearchKeyboardButtonHeight = 48.dp
  val SearchTouchInputHeight = 56.dp
  val SearchTouchActionButtonWidth = 86.dp
  val SearchTouchTopPadding = 20.dp
  val SearchTouchContentTopPadding = 18.dp
  val LoginQrContainerSize = 220.dp
  val LoginQrImageSize = 180.dp
  val PlayerControlButtonWidth = 112.dp
  val ClockOverlayTopPadding = 4.dp
  val ClockOverlayEndPadding = 10.dp
  val PlayerOverlayHorizontalPadding = 40.dp
  val PlayerTopPadding = 20.dp
  val PlayerTopTimeEndPadding = 18.dp
  val PlayerTopTimeReservedWidth = 150.dp
  val PlayerTopGradientHeight = 132.dp
  val PlayerBottomGradientHeight = 240.dp
  const val PlayerBottomScrimStop = 0.65f
  val PlayerBottomPadding = 25.dp
  val PlayerProgressTouchHeight = 24.dp
  val PlayerAirJumpMinWidth = 3.dp
  val PlayerAirJumpMinHeight = 6.dp
  val PlayerProgressHeight = 4.dp
  val PlayerProgressFocusedHeight = 6.dp
  val PlayerProgressKnobSize = 8.dp
  val PlayerProgressFocusedKnobSize = 12.dp
  val PlayerControlIconButtonSize = 48.dp
  val PlayerControlLabelWidth = 96.dp
  val PlayerTitleEndPadding = 240.dp
  val PlayerTitleScrimBottom = 72.dp
  val PlayerControlIconSize = 24.dp
  val PlayerStatusMinWidth = 84.dp
  val PlayerSettingsPanelWidth = 350.dp
  val PlayerInteractionPanelWidth = 520.dp
  val PlayerCommentsPanelWidth = 420.dp
  val PlayerDiscoveryHeight = 300.dp
  val PlayerDiscoveryHeaderHeight = 56.dp
  val PlayerDiscoveryCardWidth = 190.dp
  val PlayerMenuMaxHeight = 420.dp
  val PlayerSettingsHeaderHeight = 52.dp
  val PlayerSettingsRowHeight = 56.dp
  val PlayerEpisodeRowHeight = 54.dp
  val PlayerEpisodeAccentWidth = 4.dp
  val PlayerPanelAvatarSize = 48.dp
  val PlayerPanelChipHeight = 36.dp
  val PlayerUnfollowDialogWidth = 420.dp
  val PlayerUnfollowDialogButtonHeight = 44.dp
  val PlayerSettingsDividerHeight = 1.dp
  val PlayerSettingsIconSize = 24.dp
  val PlayerSettingsChevronSize = 20.dp
  val PlayerSeekPreviewWidth = 240.dp
  val PlayerSeekPreviewHeight = 96.dp
  val PlayerLoadingSize = 32.dp
  val PlayerLoadingStrokeWidth = 2.dp
  const val PlayerLoadingSpokeCount = 12
  const val PlayerLoadingInnerRadiusFraction = 0.55f
  val PlayerPauseIndicatorSize = 96.dp
  val PlayerTouchEdgeSwipeWidth = 80.dp
  val PlayerTouchBottomGestureIgnoreHeight = 44.dp
  val PlayerTouchFeedbackCompactSize = 80.dp
  val PlayerTouchFeedbackSize = 96.dp
  val PlayerTouchFeedbackRefinedSize = 108.dp
  val PlayerTouchFeedbackIconSize = 40.dp
  val PlayerTouchFeedbackRefinedIconSize = 46.dp
  val PlayerTouchFeedbackRingStroke = 5.dp
  val PlayerTouchSpeedBoostTopPadding = 16.dp
  val PlayerTouchSpeedBoostWidth = 116.dp
  val PlayerTouchSpeedBoostHeight = 40.dp
  val PlayerTouchSpeedBoostIconSize = 22.dp
  val PlayerTouchSpeedBoostHorizontalPadding = 16.dp
  val PlayerTouchSpeedBoostVerticalPadding = 8.dp
  val PlayerTouchTopGradientHeight = 176.dp
  val PlayerTouchTopPadding = 28.dp
  val PlayerTouchOverlayHorizontalPadding = 24.dp
  val PlayerTouchBottomOverlayHorizontalPadding = 0.dp
  val PlayerTouchBackButtonSize = 52.dp
  val PlayerTouchBackIconSize = 28.dp
  val PlayerTouchControlBarHeight = 76.dp
  val PlayerTouchControlBarHorizontalPadding = 22.dp
  val PlayerTouchControlBarBottomPadding = 16.dp
  val PlayerTouchActionButtonSize = 46.dp
  val PlayerTouchActionIconSize = 24.dp
  val PlayerTouchSliderHeight = 34.dp
  val PlayerTouchSliderTrackHeight = 7.dp
  val PlayerTouchSliderThumbSize = 22.dp
  val PlayerTouchSliderExpandedThumbSize = 30.dp

  fun videoGridColumnsForWidth(maxWidth: Dp): Int {
    return when {
      maxWidth < NarrowGridMaxWidth -> 2
      else -> VideoGridColumns
    }
  }
}

object BiliTypography {
  val ScreenTitle = 32.sp
  val ScreenTitleLineHeight = 42.sp
  val DetailTitle = 32.sp
  val DetailTitleLineHeight = 42.sp
  val DetailTextLineHeight = 20.sp
  val AboutProjectTitle = 28.sp
  val SectionTitle = 19.sp
  val Body = 18.sp
  val BodySmall = 15.sp
  val Caption = 13.sp
  val Nav = 17.sp
  val TopNavigationLabel = 17.sp
  val TopNavigationAccountLabel = 16.sp
  val AccountVipBadge = 13.sp
  val AccountVipBadgeLineHeight = 18.sp
  val AccountProfileVipBadge = 22.sp
  val AccountProfileVipBadgeLineHeight = 22.sp
  val SearchInput = 18.sp
  val HomeSectionTab = 19.sp
  val Chip = 15.sp
  val HomeSectionTabLineHeight = 23.sp
  val CardTitle = 17.sp
  val CardTitleLineHeight = 24.sp
  val CardMeta = 14.sp
  val CardMetaLineHeight = 18.sp
  val CardOverlay = 12.sp
  val CardOverlayLineHeight = 16.sp
  val CardBadge = 11.sp
  val CardBadgeLineHeight = 15.sp
  val PlayerTitle = 26.sp
  val PlayerTitleLineHeight = 34.sp
  val PlayerMeta = 18.sp
  val PlayerTime = 22.sp
  val PlayerStatus = 14.sp
  val PlayerPanelTitle = 20.sp
  val PlayerPanelTitleLineHeight = 28.sp
  val PlayerSettingTitle = 15.sp
  val PlayerSettingValue = 13.sp
  val PlayerSeekPreview = 28.sp
}

object BiliMotion {
  const val PlayerLoadingCycleMs = 1000
  const val FocusMs = 150
  const val FocusOutMs = 100
  const val FocusScrollMs = 300
  const val FocusScrollDelayMs = 60L
  const val FocusScrollSettleMs = 120L
  const val FocusScrollMinDeltaPx = 50
  const val FocusedCoverBlurDelayMs = 90L
  const val FocusShineMs = 700
  const val FocusShineInitialDelayMs = 2_000L
  const val FocusShineRepeatDelayMs = 5_000L
  const val TitleMarqueeInitialDelayMs = 350
  const val TitleMarqueeRepeatDelayMs = 900
  const val PanelMs = 180
  const val OverlayMs = 160
  const val ImageRevealMs = 220
  const val FocusDwellMs = 260L
  const val FocusSpringDampingRatio = 0.86f
  const val FocusSpringStiffness = 560f
  const val CardFocusStiffness = 420f
  const val RailStiffness = 520f
  const val PlayerControlsAutoHideMs = 4_000L
  const val PlayerProgressUpdateMs = 500L
  const val PlayerSeekPreviewAutoCommitMs = 1_200L
  const val PlayerClockUpdateMs = 30_000L
  const val TouchPullRefreshSpinnerRotationMs = 720
  const val PlaybackHeroTransitionMs = 500
  const val PlaybackTransitionScrimInMs = 30
  const val PlaybackTransitionScrimHoldMs = 5
  const val PlaybackTransitionScrimOutMs = 30
  val FocusEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
  val FocusScrollEasing = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1.0f)
  val PlaybackHeroEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
}
object BiliFocus {
  const val CinematicNavScale = 1.06f
  const val CardScale = 1.05f
  const val ButtonScale = 1.06f
  const val RailIdleIconAlpha = 0.62f
  // Solid across the expanded rail (256 of 400dp), then a short fade over the page.
  const val RailScrimSolidStop = 0.64f
  const val RailScrimSolidAlpha = 1f
  const val CardRestingTitleAlpha = 0.86f
  // Detail backdrop scrim: the info column ends ~30% into the art, where the canvas still covers 85%.
  const val DetailBackdropTextStop = 0.3f
  const val DetailBackdropTextAlpha = 0.85f
  const val DetailBackdropClearStop = 0.62f
  const val DetailBackdropBottomFadeStart = 0.45f
  const val TopNavigationFocusedSurfaceAlpha = 0.16f
  val TopNavigationFocusedBorderWidth = 0.dp
  val TopNavigationShadowElevation = 3.dp
  const val TopNavigationShadowAlpha = 0.12f
  val VideoCardFocusedBorderWidth = 3.dp
  const val CinematicCardScale = CardScale
  const val CoverHighlightAlpha = 0.08f
  const val CinematicCoverHighlightAlpha = 0.06f
  const val FocusedCoverBlurAlpha = 0.10f
  const val FocusedZIndex = 1f
  const val ShadowAlpha = 0.34f
  const val CinematicFocusedBorderAlpha = 0.54f
  const val CinematicCardGlassBorderAlpha = 0f
  const val CinematicCardGlassOuterAlpha = 0.22f
  const val CinematicCardGlassOuterSheenAlpha = 0.34f
  const val CinematicCardGlassInnerAlpha = 0.16f
  const val CinematicCardGlassInnerSheenAlpha = 0.38f
  const val CinematicRestingBorderAlpha = 0.14f
  const val CinematicCardRestingBorderAlpha = 0.10f
  const val CinematicFocusedBackgroundAlpha = 0.10f
  const val CinematicSelectedBackgroundAlpha = 0.08f
  const val CinematicRestingBackgroundAlpha = 0.03f
  const val FocusShineEdgeAlpha = 0.07f
  const val FocusShineCenterAlpha = 0.24f
  const val CinematicFocusGlowAlpha = 0.18f
  const val CinematicCoverVignetteAlpha = 0.28f
  const val CinematicCoverSheenAlpha = 0.18f
  const val CinematicCoverGlowAlphaMultiplier = 0.45f
  const val CinematicCardSheenEdgeAlpha = 0.06f
  const val CinematicCardSheenCenterAlpha = 0.20f
  const val CinematicCardSheenRidgeAlpha = 0.18f
  const val CinematicCardSheenHazeWidthFraction = 0.20f
  const val CinematicCardSheenCoreWidthFraction = 0.055f
  const val CinematicCardSheenRidgeWidthFraction = 0.006f
  const val CinematicCardSheenTravelPaddingMultiplier = 2f
  const val HomeBackgroundCinematicDrift = 0.5f
  const val HomeBackgroundCinematicCardSurfaceAlpha = 1f
  const val HomeBackgroundCinematicAmbientAAlpha = 0.58f
  const val HomeBackgroundCinematicAmbientAX = 0.18f
  const val HomeBackgroundCinematicAmbientAY = 0.04f
  const val HomeBackgroundCinematicAmbientADriftX = 0.04f
  const val HomeBackgroundCinematicAmbientADriftY = 0.03f
  const val HomeBackgroundCinematicAmbientARadius = 0.62f
  const val HomeBackgroundCinematicAmbientBAlpha = 0.48f
  const val HomeBackgroundCinematicAmbientBX = 0.88f
  const val HomeBackgroundCinematicAmbientBY = 0.05f
  const val HomeBackgroundCinematicAmbientBDriftX = 0.05f
  const val HomeBackgroundCinematicAmbientBDriftY = 0.04f
  const val HomeBackgroundCinematicAmbientBRadius = 0.72f
  const val HomeBackgroundCinematicAmbientCAlpha = 0.20f
  const val HomeBackgroundCinematicAmbientCX = 0.66f
  const val HomeBackgroundCinematicAmbientCY = 0.48f
  const val HomeBackgroundCinematicAmbientCDriftX = 0.03f
  const val HomeBackgroundCinematicAmbientCDriftY = 0.04f
  const val HomeBackgroundCinematicAmbientCRadius = 0.55f
  const val HomeBackgroundCinematicBokehAlpha = 0.10f
  const val HomeBackgroundCinematicBokehDriftX = 10f
  const val HomeBackgroundCinematicBokehDriftY = 4f
  const val HomeBackgroundCinematicBokehRadiusDrift = 4f
  const val HomeBackgroundRefinedAmbientAX = 0.14f
  const val HomeBackgroundRefinedAmbientAY = 0.10f
  const val HomeBackgroundRefinedAmbientARadius = 0.72f
  const val HomeBackgroundRefinedAmbientBX = 0.88f
  const val HomeBackgroundRefinedAmbientBY = 0.14f
  const val HomeBackgroundRefinedAmbientBRadius = 0.82f
  const val HomeSidebarCinematicStartAlpha = 0.96f
  const val HomeSidebarCinematicMidAlpha = 0.90f
  const val HomeSidebarCinematicEndAlpha = 0.84f
  const val HomeSidebarRefinedStartAlpha = 0.86f
  const val HomeSidebarRefinedMidAlpha = 0.78f
  const val HomeSidebarRefinedEndAlpha = 0.70f
  const val HomeSidebarCinematicBorderAlpha = 0.22f
  const val HomeSectionCapsuleSurfaceAlpha = 0.54f
  const val HomeSectionCapsuleBorderAlpha = 0.18f
  const val HomeSectionTabFocusedSurfaceAlpha = 0.08f
  const val SettingsChipSelectedBackgroundAlpha = 0.24f
  const val PlayerTouchFeedbackSmoothSurfaceAlpha = 0.82f
  const val PlayerTouchFeedbackBalancedSurfaceAlpha = 0.92f
  const val PlayerTouchFeedbackRefinedSurfaceAlpha = 0.72f
  const val PlayerTouchFeedbackSmoothBorderAlpha = 0f
  const val PlayerTouchFeedbackBalancedBorderAlpha = 0.18f
  const val PlayerTouchFeedbackRefinedBorderAlpha = 0.36f
  const val PlayerTouchFeedbackTrackAlpha = 0.22f
  const val PlayerTouchChromeSmoothSurfaceAlpha = 0.86f
  const val PlayerTouchChromeBalancedSurfaceAlpha = 0.82f
  const val PlayerTouchChromeRefinedSurfaceAlpha = 0.68f
  const val PlayerTouchChromeSmoothBorderAlpha = 0.08f
  const val PlayerTouchChromeBalancedBorderAlpha = 0.14f
  const val PlayerTouchChromeRefinedBorderAlpha = 0.20f
  const val PlayerTouchSliderTrackAlpha = 0.16f
  const val PlayerTouchSliderBufferedAlpha = 0.40f
  const val PlayerTouchSliderThumbSurfaceAlpha = 0.12f
  const val PlaybackHeroScrimAlpha = 0.58f
  const val TouchPullRefreshSpinnerSweepDegrees = 255f
  val RestingBorderWidth = 1.dp
  val HairlineWidth = 1.dp
  val BorderWidth = 3.dp
  val NoBorderWidth = 0.dp
  val RestingShadowElevation = 0.dp
  val ShadowElevation = 12.dp
  val ActionShadowElevation = 6.dp
  val RestingLift = 0.dp
  val CardLift = 4.dp
  val GridFocusBleed = 16.dp
  val CinematicCardLift = 8.dp
  val CinematicCardGlassSafeInset = 5.dp
  val CinematicCardGlassOuterWidth = 3.dp
  val CinematicCardGlassInnerWidth = 1.dp
  val CinematicCardGlassInnerInset = 2.dp
  val FocusedCoverBlurRadius = 6.dp
  val ScrollInset = 32.dp
  // Extra space above a scrolled focused row for its scale, lift and ring (added to the top fade height).
  val FocusedRowTopPadding = 12.dp

  data class HomeBackgroundBokehDot(
    val xFraction: Float,
    val yFraction: Float,
    val radius: Float,
  )

  val HomeBackgroundCinematicBokehDots = listOf(
    HomeBackgroundBokehDot(xFraction = 0.50f, yFraction = 0.03f, radius = 24f),
    HomeBackgroundBokehDot(xFraction = 0.57f, yFraction = 0.11f, radius = 15f),
    HomeBackgroundBokehDot(xFraction = 0.70f, yFraction = 0.04f, radius = 22f),
    HomeBackgroundBokehDot(xFraction = 0.76f, yFraction = 0.16f, radius = 13f),
    HomeBackgroundBokehDot(xFraction = 0.84f, yFraction = 0.08f, radius = 18f),
    HomeBackgroundBokehDot(xFraction = 0.92f, yFraction = 0.19f, radius = 15f),
  )
}

object BiliSkeleton {
  const val FillAlpha = 0.12f
  const val RowCount = 3
  const val StandardItemCount = 12
  const val LowSpecItemCount = 8
  const val TitleLongWidthFraction = 0.92f
  const val TitleShortWidthFraction = 0.68f
  const val MetaWidthFraction = 0.46f
}
