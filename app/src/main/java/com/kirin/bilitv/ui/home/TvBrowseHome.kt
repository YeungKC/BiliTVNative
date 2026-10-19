package com.kirin.bilitv.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.tv.material3.ExperimentalTvMaterial3Api
import com.kirin.bilitv.ui.common.Text
import com.kirin.bilitv.R
import com.kirin.bilitv.core.model.HomeSection
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.ui.i18n.convertChineseText
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.LocalHomeColors

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvBrowseHome(
  sections: List<HomeSection>,
  activeSectionKey: String,
  showSectionTitle: Boolean,
  sectionStates: Map<String, RecommendState>,
  focusState: RecommendFocusState,
  firstItemFocusRequester: FocusRequester,
  restoreFocusRequestKey: Int,
  onRestoreFocusHandled: (Int) -> Unit,
  requestInitialFocus: Boolean,
  onInitialFocusRequested: () -> Unit,
  onMoveLeftToNav: () -> Boolean,
  sectionFocusRequester: FocusRequester?,
  headerContent: (@Composable () -> Unit)?,
  onSectionComposed: (HomeSection) -> Unit,
  onSectionFocused: (HomeSection) -> Unit,
  onSectionRetry: (HomeSection) -> Unit,
  onFocusedIndexChange: (HomeSection, Int, VideoSummary) -> Unit,
  onLoadMore: (HomeSection) -> Unit,
  onVideoSelected: (VideoSummary) -> Unit,
  modifier: Modifier = Modifier,
) {
  val topExit = com.kirin.bilitv.ui.focus.LocalContentTopExit.current
  val activeSection = sections.firstOrNull { section -> section.key == activeSectionKey }
    ?: sections.firstOrNull { section ->
      (sectionStates[section.key] as? RecommendState.Success)?.videos?.isNotEmpty() == true
    }
    ?: sections.firstOrNull()
    ?: return
  val state = sectionStates[activeSection.key] ?: RecommendState.Loading
  val successState = state as? RecommendState.Success
  val videos = successState?.videos.orEmpty()
  val homeColors = LocalHomeColors.current
  val statusFocusRequester = remember(activeSection.key) { FocusRequester() }

  LaunchedEffect(activeSection.key) {
    onSectionComposed(activeSection)
  }
  LaunchedEffect(requestInitialFocus, activeSection.key, state) {
    if (!requestInitialFocus || videos.isNotEmpty() || state is RecommendState.Loading) {
      return@LaunchedEffect
    }
    repeat(FocusRestoreRetryCount) {
      withFrameNanos { }
      if (runCatching { statusFocusRequester.requestFocus() }.getOrDefault(false)) {
        onInitialFocusRequested()
        return@LaunchedEffect
      }
    }
  }

  val shouldShowSectionTitle = showSectionTitle && activeSection != HomeSection.Recommend
  val shouldShowStatus = videos.isEmpty()
  val gridHeaderContent: (@Composable () -> Unit)? = if (
    headerContent != null || shouldShowSectionTitle || shouldShowStatus
  ) {
    {
      Column(
        modifier = Modifier.fillMaxWidth(),
      ) {
        headerContent?.invoke()
        if (shouldShowSectionTitle) {
          Text(
            text = convertChineseText(stringResource(activeSection.titleRes())),
            color = homeColors.textPrimary,
            fontSize = BiliTypography.SectionTitle,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(
              start = BiliSizing.TvSafeAreaHorizontalPadding,
              end = BiliSizing.TvSafeAreaHorizontalPadding,
            ),
          )
        }
        when (val currentState = state) {
          RecommendState.Loading -> Unit
          RecommendState.Empty -> TvSectionStatus(
            message = stringResource(R.string.recommend_empty),
            actionFocusRequester = statusFocusRequester,
            firstItemFocusRequester = firstItemFocusRequester,
            onAction = { onSectionRetry(activeSection) },
          )
          is RecommendState.Failed -> TvSectionStatus(
            message = stringResource(R.string.recommend_failed_with_message, currentState.message),
            actionFocusRequester = statusFocusRequester,
            firstItemFocusRequester = firstItemFocusRequester,
            onAction = { onSectionRetry(activeSection) },
          )
          is RecommendState.Success -> {
            if (videos.isEmpty()) {
              TvSectionStatus(
                message = stringResource(R.string.recommend_empty),
                actionFocusRequester = statusFocusRequester,
                firstItemFocusRequester = firstItemFocusRequester,
                onAction = { onSectionRetry(activeSection) },
              )
            }
          }
        }
      }
    }
  } else {
    null
  }

  Box(
    modifier = modifier.fillMaxSize(),
  ) {
    if (state is RecommendState.Loading) {
      Column {
        headerContent?.invoke()
        com.kirin.bilitv.ui.common.VideoGridSkeleton(topPadding = BiliSizing.HomeVideoGridTopPadding)
      }
    } else TvVideoGrid(
      videos = videos,
      firstItemFocusRequester = firstItemFocusRequester,
      restoredFocusIndex = if (videos.isEmpty()) {
        0
      } else {
        videos.indexOfFirst { video ->
          video.focusRestoreKey() == focusState.focusedKeyFor(activeSection.key)
        }.takeIf { index -> index >= 0 }
          ?: focusState.focusedIndexFor(activeSection.key).coerceIn(0, videos.lastIndex)
      },
      restoreFocusRequestKey = restoreFocusRequestKey,
      onRestoreFocusHandled = onRestoreFocusHandled,
      onFocusedIndexChange = { index, video ->
        focusState.recordFocusedVideo(
          section = activeSection,
          index = index,
          video = video,
        )
        onFocusedIndexChange(activeSection, index, video)
        onSectionFocused(activeSection)
      },
      onLoadMore = { onLoadMore(activeSection) },
      onMoveLeftToNav = onMoveLeftToNav,
      onVideoSelected = onVideoSelected,
      requestInitialFocus = requestInitialFocus,
      onInitialFocusRequested = onInitialFocusRequested,
      onMoveUpFromFirstRow = {
        if (sectionFocusRequester != null) {
          runCatching { sectionFocusRequester.requestFocus() }.getOrDefault(false)
        } else {
          topExit()
        }
      },
      headerContent = gridHeaderContent,
      horizontalPadding = BiliSizing.TvSafeAreaHorizontalPadding,
      topPadding = BiliSizing.HomeVideoGridTopPadding,
      modifier = Modifier.fillMaxSize(),
    )
    if (
      successState != null &&
      videos.isNotEmpty() &&
      (successState.loadingMore || successState.loadMoreError.isNotBlank())
    ) {
      TvPaginationStatus(
        state = successState,
        actionFocusRequester = statusFocusRequester,
        onRetry = { onLoadMore(activeSection) },
        modifier = Modifier.align(Alignment.BottomStart),
      )
    }
  }
}


@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvSectionStatus(
  message: String,
  actionFocusRequester: FocusRequester?,
  firstItemFocusRequester: FocusRequester?,
  onAction: (() -> Unit)?,
) {
  val homeColors = LocalHomeColors.current
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(BiliSizing.VideoCardMinHeight)
      .padding(
        start = BiliSizing.TvSafeAreaHorizontalPadding,
        end = BiliSizing.TvSafeAreaHorizontalPadding,
      ),
    contentAlignment = Alignment.CenterStart,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(BiliSpacing.Md)) {
      Text(
        text = message,
        color = homeColors.textSecondary,
        fontSize = BiliTypography.Body,
      )
      if (onAction != null && actionFocusRequester != null) {
        com.kirin.bilitv.ui.detail.DetailAction(
          stringResource(R.string.action_retry),
          modifier = Modifier
            .focusRequester(actionFocusRequester)
            .then(if (firstItemFocusRequester != null) Modifier.focusRequester(firstItemFocusRequester) else Modifier),
          onClick = onAction,
        )
      }
    }
  }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvPaginationStatus(
  state: RecommendState.Success,
  actionFocusRequester: FocusRequester?,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val homeColors = LocalHomeColors.current
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(
        start = BiliSizing.TvSafeAreaHorizontalPadding,
        end = BiliSizing.TvSafeAreaHorizontalPadding,
      ),
    horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = if (state.loadingMore) {
        stringResource(R.string.recommend_loading)
      } else {
        stringResource(R.string.recommend_failed_with_message, state.loadMoreError)
      },
      color = homeColors.textSecondary,
      fontSize = BiliTypography.BodySmall,
    )
    if (!state.loadingMore && actionFocusRequester != null) {
      com.kirin.bilitv.ui.detail.DetailAction(
        stringResource(R.string.action_retry),
        modifier = Modifier.focusRequester(actionFocusRequester),
        onClick = onRetry,
      )
    }
  }
}


private const val FocusRestoreRetryCount = 8
private fun VideoSummary.focusRestoreKey(): String {
  return bvid.ifBlank {
    when {
      cid > 0L -> "cid-$cid"
      historyPage > 0 -> "p-$historyPage"
      else -> ""
    }
  }
}

