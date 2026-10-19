package com.kirin.bilitv.ui.home

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.semantics
import com.kirin.bilitv.ui.i18n.LocalChineseTextConverter
import com.kirin.bilitv.ui.common.CoverImage
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import com.kirin.bilitv.ui.theme.BiliMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Icon
import com.kirin.bilitv.ui.common.Text
import coil.compose.AsyncImage
import com.kirin.bilitv.R
import com.kirin.bilitv.core.image.buildVideoThumbnailRequest
import com.kirin.bilitv.core.model.VideoCardRelativeText
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.model.durationText
import com.kirin.bilitv.core.model.isWatchCompleted
import com.kirin.bilitv.core.model.pubdateText
import com.kirin.bilitv.core.model.viewAtText
import com.kirin.bilitv.core.model.watchProgressRatio
import com.kirin.bilitv.core.model.watchProgressText
import com.kirin.bilitv.ui.i18n.convertChineseText
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.LocalHomeColors


enum class VideoCardMode {
  Standard,
  Dynamic,
  History,
}

@Composable
fun VideoCard(
  video: VideoSummary,
  modifier: Modifier = Modifier,
  mode: VideoCardMode = VideoCardMode.Standard,
  interactionPaused: Boolean = false,
  /** Marks the badge with the accent, e.g. the episode that is playing. */
  accentBadge: Boolean = false,
  /** Focus look set by the caller, for lists whose focus a key handler owns (player panels). */
  selected: Boolean? = null,
  onClick: () -> Unit = {},
  onFocused: () -> Unit = {},
) {
  val context = LocalContext.current
  val homeColors = LocalHomeColors.current
  val performancePolicy = LocalBiliPerformancePolicy.current
  val converter = LocalChineseTextConverter.current
  val strings = videoCardStrings()
  val request = remember(
    context,
    video.pic,
    performancePolicy.videoThumbnailWidthPx,
    performancePolicy.videoThumbnailHeightPx,
    performancePolicy.videoThumbnailRgb565Enabled,
    performancePolicy.imageMemoryCacheEnabled,
  ) {
    buildVideoThumbnailRequest(
      context = context,
      url = video.pic,
      widthPx = performancePolicy.videoThumbnailWidthPx,
      heightPx = performancePolicy.videoThumbnailHeightPx,
      allowRgb565 = performancePolicy.videoThumbnailRgb565Enabled,
      memoryCacheEnabled = performancePolicy.imageMemoryCacheEnabled,
    )
  }
  val content = remember(video, mode, strings, converter, accentBadge) { video.cardContent(mode, strings, converter::convert, accentBadge) }
  val colors = remember(homeColors) {
    VideoCardColors(
      placeholder = homeColors.placeholder,
      ring = homeColors.cardFocusedSurface,
      title = homeColors.textPrimary,
      titleResting = homeColors.textPrimary.copy(alpha = BiliFocus.CardRestingTitleAlpha),
      meta = homeColors.textSecondary,
      accent = homeColors.brand,
      labelPlate = homeColors.cardShade,
    )
  }
  Spacer(
    modifier
      .fillMaxWidth()
      .semantics { text = AnnotatedString(content.title) }
      .videoCard(content, request, colors, performancePolicy.motionEnabled && !interactionPaused, onFocused, selected)
      .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
  )
}

private fun VideoSummary.cardContent(
  mode: VideoCardMode,
  strings: VideoCardStrings,
  convert: (String) -> String,
  accentBadge: Boolean,
): VideoCardContent {
  val history = mode == VideoCardMode.History
  val corner = when {
    history && isLive -> strings.liveBadge
    history && isWatchCompleted() -> strings.watchCompleted
    history -> watchProgressText(strings.watchCompleted)
    duration > 0 && !isLive -> durationText()
    else -> ""
  }
  return VideoCardContent(
    title = convert(title),
    meta = cardMeta(mode, strings, convert),
    cornerLabel = corner,
    cornerAccent = history && isLive,
    leadingLabel = if (history && historyVideos > 1 && historyPage > 0) strings.historyPageFormat.format(historyPage) else "",
    badge = if (isLive) strings.liveBadge else convert(badge),
    badgeAccent = isLive || accentBadge,
    progress = if (history && !isLive) watchProgressRatio() else null,
  )
}

internal fun VideoSummary.cardMeta(mode: VideoCardMode, strings: VideoCardStrings, convert: (String) -> String): String {
  val owner = convert(ownerName)
  val time = when (mode) {
    VideoCardMode.Standard,
    VideoCardMode.Dynamic -> pubdateText(strings.relative)
    VideoCardMode.History -> viewAtText(strings.relative)
  }
  return when {
    owner.isBlank() -> time
    time.isBlank() -> owner
    else -> "$owner · $time"
  }
}

/** Card strings resolved once per locale; per-card stringResource calls cost several ms per grid row on the TV CPU. */
internal class VideoCardStrings(
  val relative: VideoCardRelativeText,
  val liveBadge: String,
  val watchCompleted: String,
  val historyPageFormat: String,
)

internal val LocalVideoCardStrings = staticCompositionLocalOf<VideoCardStrings?> { null }

@Composable
internal fun rememberVideoCardStrings(): VideoCardStrings {
  val viewedSuffixFormat = stringResource(R.string.video_viewed_suffix)
  val minutesAgoFormat = stringResource(R.string.video_relative_minutes_ago)
  val hoursAgoFormat = stringResource(R.string.video_relative_hours_ago)
  val yesterday = stringResource(R.string.video_relative_yesterday)
  val daysAgoFormat = stringResource(R.string.video_relative_days_ago)
  val liveBadge = stringResource(R.string.live_badge)
  val watchCompleted = stringResource(R.string.video_watch_completed)
  val historyPageFormat = stringResource(R.string.video_history_page)
  return remember(viewedSuffixFormat, minutesAgoFormat, hoursAgoFormat, yesterday, daysAgoFormat, liveBadge, watchCompleted, historyPageFormat) {
    VideoCardStrings(
      relative = VideoCardRelativeText(
        viewedSuffixFormat = viewedSuffixFormat,
        minutesAgoFormat = minutesAgoFormat,
        hoursAgoFormat = hoursAgoFormat,
        yesterday = yesterday,
        daysAgoFormat = daysAgoFormat,
      ),
      liveBadge = liveBadge,
      watchCompleted = watchCompleted,
      historyPageFormat = historyPageFormat,
    )
  }
}

@Composable
internal fun videoCardStrings(): VideoCardStrings = LocalVideoCardStrings.current ?: rememberVideoCardStrings()

@Composable
private fun Int.formatCompactCountText(): String {
  return when {
    this >= 100_000_000 -> stringResource(R.string.video_count_yi, this / 100_000_000.0)
    this >= 10_000 -> stringResource(R.string.video_count_wan, this / 10_000.0)
    else -> toString()
  }
}
