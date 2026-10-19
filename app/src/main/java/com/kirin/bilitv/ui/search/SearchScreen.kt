package com.kirin.bilitv.ui.search

import com.kirin.bilitv.ui.theme.navSelectedPlate
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.kirin.bilitv.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kirin.bilitv.R
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.ui.common.FeedStatusScreen
import com.kirin.bilitv.ui.common.VideoGridSkeleton
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.home.AdaptiveVideoGrid
import com.kirin.bilitv.ui.i18n.convertChineseText
import com.kirin.bilitv.ui.input.InteractionMode
import com.kirin.bilitv.ui.input.LocalInteractionMode
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliFocus
import com.kirin.bilitv.ui.theme.BiliMotion
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.LocalHomeColors

@Stable
internal class SearchFocusState {
  var restoreGroups by mutableStateOf(false)
  var focusFirstResult by mutableStateOf(true)
  var focusedResultIndex by mutableIntStateOf(0)
  var focusedResultKey by mutableStateOf("")

  fun clear() {
    focusFirstResult = true
    focusedResultIndex = 0
    focusedResultKey = ""
  }

  fun resetForSortChange() {
    focusFirstResult = false
    focusedResultIndex = 0
    focusedResultKey = ""
  }
}

@Composable
internal fun SearchScreen(
  viewModel: SearchViewModel,
  focusState: SearchFocusState,
  firstItemFocusRequester: FocusRequester,
  restoreFocusRequestKey: Int,
  onRestoreFocusHandled: (Int) -> Unit,
  onMoveLeftToNav: () -> Boolean,
  onVideoSelected: (VideoSummary) -> Unit,
  onLiveSelected: (com.kirin.bilitv.core.model.LiveRoomSummary) -> Unit,
) {
  val viewState by viewModel.viewState.collectAsStateWithLifecycle()
  val interactionMode = LocalInteractionMode.current
  if (interactionMode == InteractionMode.Touch) {
    SearchTouchScreen(
      viewModel = viewModel,
      viewState = viewState,
      focusState = focusState,
      onVideoSelected = onVideoSelected,
    )
    return
  }

  val selectedUser = viewState.collection
  if (selectedUser != null) {
    com.kirin.bilitv.ui.space.UpSpaceScreen(selectedUser, viewModel.videoRepository,
      pageState = requireNotNull(viewModel.upSpacePageState),
      onBack = { onMoveLeftToNav(); viewModel.closeCollection(); focusState.restoreGroups = true },
      onVideoSelected = onVideoSelected)
    return
  }
  val previewFocus = remember { FocusRequester() }
  var returnFocusToKeyboard by remember { mutableStateOf(false) }
  val screenFocusRequester = remember { FocusRequester() }

  LaunchedEffect(viewState.editing, returnFocusToKeyboard) {
    if (viewState.editing && returnFocusToKeyboard) {
      withFrameNanos { }
      runCatching {
        firstItemFocusRequester.requestFocus()
      }
      returnFocusToKeyboard = false
    }
  }

  val query = viewState.activeQuery
  Box(
    modifier = Modifier
      .fillMaxSize()
      .focusRequester(screenFocusRequester)
      .focusable(),
  ) {
    if (viewState.editing || query == null) {
      SearchKeyboardView(
        searchText = viewState.searchText,
        suggestions = viewState.suggestions,
        searchHistory = viewState.searchHistory,
        keyboardFocusRequester = firstItemFocusRequester,
        onMoveToResults = { runCatching { previewFocus.requestFocus() }.getOrDefault(false) },
        resultsContent = if (query == null) null else ({
          SearchGroupedResults(query, viewState.resultState, viewModel, focusState, previewFocus,
            onLiveSelected = onLiveSelected,
            onMoveUp = { runCatching { firstItemFocusRequester.requestFocus() }.getOrDefault(false) },
            onMoveLeft = { runCatching { firstItemFocusRequester.requestFocus() }.getOrDefault(false) },
            onVideoSelected = onVideoSelected,
            onBeforeOpenCollection = { onMoveLeftToNav() },
            horizontalPadding = BiliSpacing.Lg,
            restoreFocus = focusState.restoreGroups || restoreFocusRequestKey > 0,
            onRestored = { focusState.restoreGroups = false; onRestoreFocusHandled(restoreFocusRequestKey) })
        }),
        onMoveLeftToNav = onMoveLeftToNav,
        onTextChange = { nextText ->
          viewModel.updateSearchText(nextText)
        },
        onClearSearchHistory = {
          runCatching {
            firstItemFocusRequester.requestFocus()
          }
          viewModel.clearSearchHistory()
        },
        onSearch = { text ->
          val trimmed = text.trim()
          if (trimmed.isNotEmpty()) {
            runCatching {
              screenFocusRequester.requestFocus()
            }
            focusState.clear()
            viewModel.startSearch(trimmed)
          }
        },
      )
    } else {
      SearchResultsView(
        onLiveSelected = onLiveSelected,
        query = query,
        viewModel = viewModel,
        viewState = viewState,
        focusState = focusState,
        firstResultFocusRequester = firstItemFocusRequester,
        restoreFocusRequestKey = restoreFocusRequestKey,
        onRestoreFocusHandled = onRestoreFocusHandled,
        onMoveLeftToNav = onMoveLeftToNav,
        onBackToKeyboard = {
          onMoveLeftToNav()
          viewModel.backToKeyboard()
          returnFocusToKeyboard = true
        },
        onVideoSelected = onVideoSelected,
      )
    }
  }
}

@Composable
private fun SearchTouchScreen(
  viewModel: SearchViewModel,
  viewState: SearchViewState,
  focusState: SearchFocusState,
  onVideoSelected: (VideoSummary) -> Unit,
) {
  val inputFocusRequester = remember { FocusRequester() }
  val focusManager = LocalFocusManager.current

  fun submitSearch(text: String) {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return
    focusState.clear()
    viewModel.startSearch(trimmed)
    focusManager.clearFocus()
  }

  LaunchedEffect(Unit) {
    withFrameNanos { }
    runCatching {
      inputFocusRequester.requestFocus()
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(
        start = BiliSizing.ContentPadding,
        top = BiliSizing.SearchTouchTopPadding,
        end = BiliSizing.ContentPadding,
        bottom = BiliSizing.ContentPadding,
      ),
  ) {
    SearchTouchInputBar(
      searchText = viewState.searchText,
      inputFocusRequester = inputFocusRequester,
      onTextChange = viewModel::updateSearchText,
      onClear = {
        viewModel.clear()
        runCatching {
          inputFocusRequester.requestFocus()
        }
      },
      onSearch = ::submitSearch,
    )
    Spacer(modifier = Modifier.height(BiliSizing.SearchTouchContentTopPadding))
    val query = viewState.activeQuery
    if (query == null) {
      SearchTouchSuggestionContent(
        searchText = viewState.searchText,
        suggestions = viewState.suggestions,
        searchHistory = viewState.searchHistory,
        onSuggestionSelected = ::submitSearch,
        onClearSearchHistory = viewModel::clearSearchHistory,
        modifier = Modifier.weight(1f),
      )
    } else {
      SearchTouchResultsView(
        query = query,
        viewModel = viewModel,
        viewState = viewState,
        focusState = focusState,
        onBackToSuggestions = viewModel::backToKeyboard,
        onVideoSelected = onVideoSelected,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun SearchTouchInputBar(
  searchText: String,
  inputFocusRequester: FocusRequester,
  onTextChange: (String) -> Unit,
  onClear: () -> Unit,
  onSearch: (String) -> Unit,
) {
  val homeColors = LocalHomeColors.current
  val shape = RoundedCornerShape(BiliRadius.Card)
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(BiliSizing.SearchTouchInputHeight),
    horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    BasicTextField(
      value = searchText,
      onValueChange = onTextChange,
      modifier = Modifier
        .weight(1f)
        .fillMaxHeight()
        .focusRequester(inputFocusRequester)
        .clip(shape)
        .background(homeColors.glassSurfaceStrong, shape)
        .border(BorderStroke(BiliFocus.RestingBorderWidth, homeColors.glassBorder), shape)
        .padding(horizontal = BiliSpacing.Lg),
      singleLine = true,
      textStyle = TextStyle(
        color = homeColors.textPrimary,
        fontSize = BiliTypography.SearchInput,
        fontWeight = FontWeight.Bold,
      ),
      cursorBrush = SolidColor(homeColors.accent),
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
      keyboardActions = KeyboardActions(
        onSearch = {
          onSearch(searchText)
        },
      ),
      decorationBox = { innerTextField ->
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.CenterStart,
        ) {
          if (searchText.isBlank()) {
            Text(
              text = stringResource(R.string.search_input_placeholder),
              color = homeColors.textTertiary,
              fontSize = BiliTypography.SearchInput,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          innerTextField()
        }
      },
    )
    if (searchText.isNotBlank()) {
      SearchTouchActionButton(
        label = stringResource(R.string.search_action_clear),
        onClick = onClear,
      )
    }
    SearchTouchActionButton(
      label = stringResource(R.string.search_action_search),
      action = true,
      onClick = {
        onSearch(searchText)
      },
    )
  }
}

@Composable
private fun SearchTouchActionButton(
  label: String,
  action: Boolean = false,
  onClick: () -> Unit,
) {
  val homeColors = LocalHomeColors.current
  val shape = RoundedCornerShape(BiliRadius.Card)
  Box(
    modifier = Modifier
      .width(BiliSizing.SearchTouchActionButtonWidth)
      .fillMaxHeight()
      .clip(shape)
      .background(
        color = if (action) homeColors.accent else homeColors.glassSurfaceStrong,
        shape = shape,
      )
      .border(
        BorderStroke(
          BiliFocus.RestingBorderWidth,
          if (action) BiliColors.Transparent else homeColors.glassBorder,
        ),
        shape,
      )
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      color = if (action) homeColors.textPrimary else homeColors.textSecondary,
      fontSize = BiliTypography.BodySmall,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
    )
  }
}

@Composable
private fun SearchTouchSuggestionContent(
  searchText: String,
  suggestions: List<String>,
  searchHistory: List<String>,
  onSuggestionSelected: (String) -> Unit,
  onClearSearchHistory: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier.fillMaxSize()) {
    when {
      searchText.isBlank() && searchHistory.isEmpty() -> SearchHintText(
        text = stringResource(R.string.search_empty_prompt),
      )
      searchText.isBlank() -> SearchHistoryList(
        history = searchHistory,
        onHistorySelected = onSuggestionSelected,
        onClearSearchHistory = onClearSearchHistory,
      )
      suggestions.isEmpty() -> SearchHintText(
        text = stringResource(R.string.search_no_suggestions),
      )
      else -> {
        val homeColors = LocalHomeColors.current
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(vertical = BiliSpacing.Md),
          verticalArrangement = Arrangement.spacedBy(BiliSpacing.Sm),
        ) {
          item {
            Text(
              text = stringResource(R.string.search_suggestions_title),
              color = homeColors.textSecondary,
              fontSize = BiliTypography.SectionTitle,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(bottom = BiliSpacing.Sm),
            )
          }
          items(suggestions, key = { suggestion -> suggestion }) { suggestion ->
            SearchSuggestionItem(
              text = suggestion,
              displayText = convertChineseText(suggestion),
              onClick = {
                onSuggestionSelected(suggestion)
              },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SearchTouchResultsView(
  query: String,
  viewModel: SearchViewModel,
  viewState: SearchViewState,
  focusState: SearchFocusState,
  onBackToSuggestions: () -> Unit,
  onVideoSelected: (VideoSummary) -> Unit,
  modifier: Modifier = Modifier,
) {
  val firstResultFocusRequester = remember { FocusRequester() }
  val selectedSortFocusRequester = remember { FocusRequester() }
  Column(
    modifier = modifier.fillMaxSize(),
    verticalArrangement = Arrangement.spacedBy(BiliSpacing.Lg),
  ) {
    SearchTouchResultsHeader(
      query = query,
      selectedOrderKey = viewState.selectedOrderKey,
      onOrderSelected = { orderKey ->
        if (orderKey != viewState.selectedOrderKey) {
          focusState.resetForSortChange()
        }
        viewModel.selectOrder(orderKey)
      },
    )
    Box(modifier = Modifier.fillMaxSize()) {
      when (val currentState = viewState.resultState) {
        SearchResultState.Loading -> VideoGridSkeleton()
        SearchResultState.Empty -> FeedStatusScreen(message = stringResource(R.string.search_empty))
        is SearchResultState.Failed -> FeedStatusScreen(
          message = stringResource(R.string.search_failed_with_message, currentState.message),
          actionLabel = stringResource(R.string.action_retry),
          onAction = {
            viewModel.retry()
          },
          actionFocusRequester = firstResultFocusRequester,
        )
        is SearchResultState.Success -> SearchResultGrid(
          videos = currentState.videos,
          firstResultFocusRequester = firstResultFocusRequester,
          selectedSortFocusRequester = selectedSortFocusRequester,
          restoredFocusIndex = currentState.videos.resolveFocusIndex(
            focusKey = focusState.focusedResultKey,
            fallbackIndex = focusState.focusedResultIndex,
          ),
          restoreFocusRequestKey = 0,
          onRestoreFocusHandled = {},
          focusFirstResult = false,
          onFirstResultFocused = {},
          onFocusedIndexChange = { index, video ->
            focusState.focusedResultIndex = index
            focusState.focusedResultKey = video.focusRestoreKey()
          },
          onLoadMore = viewModel::loadNextPage,
          onRefresh = {
            focusState.clear()
            viewModel.retry()
          },
          onMoveLeftToNav = { false },
          onBackToKeyboard = onBackToSuggestions,
          onVideoSelected = onVideoSelected,
        )
      }
    }
  }
}

@Composable
private fun SearchTouchResultsHeader(
  query: String,
  selectedOrderKey: String,
  onOrderSelected: (String) -> Unit,
) {
  val homeColors = LocalHomeColors.current
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
  ) {
    Text(
      text = stringResource(R.string.search_results_title, convertChineseText(query)),
      color = homeColors.textPrimary,
      fontSize = BiliTypography.ScreenTitle,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    LazyRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
      contentPadding = PaddingValues(horizontal = BiliSpacing.Xs),
    ) {
      items(SearchSortOptions, key = { option -> option.key }) { option ->
        SearchTouchSortButton(
          option = option,
          selected = selectedOrderKey == option.key,
          onSelected = {
            onOrderSelected(option.key)
          },
        )
      }
    }
  }
}

@Composable
private fun SearchTouchSortButton(
  option: SearchSortOption,
  selected: Boolean,
  onSelected: () -> Unit,
) {
  val homeColors = LocalHomeColors.current
  val shape = RoundedCornerShape(BiliRadius.Pill)
  Box(
    modifier = Modifier
      .height(BiliSizing.HomeSectionTabHeight)
      .widthIn(min = BiliSizing.HomeSectionTabMinWidth)
      .clip(shape)
      .background(
        color = if (selected) homeColors.accent else homeColors.glassSurfaceStrong,
        shape = shape,
      )
      .border(
        BorderStroke(
          BiliFocus.RestingBorderWidth,
          if (selected) BiliColors.Transparent else homeColors.glassBorder,
        ),
        shape,
      )
      .clickable(onClick = onSelected)
      .padding(horizontal = BiliSpacing.Lg),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = stringResource(option.titleRes),
      color = if (selected) homeColors.textPrimary else homeColors.textSecondary,
      fontSize = BiliTypography.HomeSectionTab,
      lineHeight = BiliTypography.HomeSectionTabLineHeight,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      maxLines = 1,
      style = TextStyle(
        platformStyle = PlatformTextStyle(includeFontPadding = false),
      ),
    )
  }
}

@Composable
internal fun SearchKeyboardView(
  searchText: String,
  suggestions: List<String>,
  searchHistory: List<String>,
  keyboardFocusRequester: FocusRequester,
  resultsContent: (@Composable () -> Unit)? = null,
  onMoveToResults: () -> Boolean = { false },
  onMoveLeftToNav: () -> Boolean,
  onTextChange: (String) -> Unit,
  onClearSearchHistory: () -> Unit,
  onSearch: (String) -> Unit,
) {
  val suggestionFocus = remember { FocusRequester() }
  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(
        start = BiliSizing.TvSafeAreaHorizontalPadding,
        top = BiliSizing.TvSafeAreaVerticalPadding,
        end = BiliSizing.TvSafeAreaHorizontalPadding,
        bottom = BiliSizing.TvSafeAreaVerticalPadding,
      ),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f),
      verticalAlignment = Alignment.Top,
    ) {
      Column(
        modifier = Modifier
          .width(BiliSizing.SearchKeyboardPanelWidth)
          .fillMaxHeight(),
        verticalArrangement = Arrangement.Top,
      ) {
        SearchInputText(
          searchText = searchText,
          onTextChange = onTextChange,
          onSearch = onSearch,
          onMoveUpToNav = { true },
          onMoveRight = {
            if (suggestions.isNotEmpty()) suggestionFocus.requestFocus() else onMoveToResults()
          },
        )
        Spacer(modifier = Modifier.height(BiliSpacing.Md))
        Row(
          horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
          modifier = Modifier
            .fillMaxWidth()
            .height(BiliSizing.SearchKeyboardButtonHeight),
        ) {
          SearchKeyboardButton(
            label = stringResource(R.string.search_action_clear),
            modifier = Modifier
              .weight(1f),
            onMoveLeft = onMoveLeftToNav,
            onClick = {
              onTextChange("")
            },
          )
          SearchKeyboardButton(
            label = stringResource(R.string.search_action_backspace),
            modifier = Modifier.weight(1f),
            onClick = {
              if (searchText.isNotEmpty()) {
                onTextChange(searchText.dropLast(1))
              }
            },
          )
        }
        Spacer(modifier = Modifier.height(BiliSpacing.Md))
        SearchKeyGrid(
          onKeyClick = { key ->
            onTextChange(searchText + key)
          },
          onMoveLeftToNav = onMoveLeftToNav,
          firstKeyFocusRequester = keyboardFocusRequester,
        )
        Spacer(modifier = Modifier.height(BiliSpacing.Lg))
        SearchKeyboardButton(
          label = stringResource(R.string.search_action_search),
          action = true,
          modifier = Modifier
            .fillMaxWidth()
            .height(BiliSizing.SearchKeyboardButtonHeight),
          onMoveLeft = onMoveLeftToNav,
          onClick = {
            onSearch(searchText)
          },
        )
      }
      if (resultsContent != null || searchText.isNotBlank()) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
          if (suggestions.isNotEmpty()) {
            LazyRow(
              contentPadding = PaddingValues(horizontal = BiliSpacing.Lg, vertical = BiliSpacing.Md),
              horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Sm),
            ) {
              itemsIndexed(suggestions, key = { _, suggestion -> suggestion }) { index, suggestion ->
                Box(Modifier.width(BiliSizing.SearchResultCardWidth)
                  .then(if (index == 0) Modifier.focusRequester(suggestionFocus) else Modifier)
                  .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) false else when (event.key) {
                      Key.DirectionLeft -> if (index == 0) keyboardFocusRequester.requestFocus() else false
                      Key.DirectionDown -> onMoveToResults()
                      Key.DirectionUp -> onMoveLeftToNav()
                      else -> false
                    }
                  }) {
                  SearchSuggestionItem(suggestion, convertChineseText(suggestion)) { onSearch(suggestion) }
                }
              }
            }
          }
          Box(Modifier.weight(1f).fillMaxWidth()) { resultsContent?.invoke() }
        }
      } else {
      SearchSuggestionPanel(
        searchText = searchText,
        suggestions = suggestions,
        searchHistory = searchHistory,
        onSuggestionSelected = { suggestion ->
          onSearch(suggestion)
        },
        onClearSearchHistory = onClearSearchHistory,
        modifier = Modifier.weight(1f),
      )
      }
    }
  }
}

@Composable
private fun SearchInputText(
  searchText: String,
  onTextChange: (String) -> Unit,
  onSearch: (String) -> Unit,
  onMoveUpToNav: () -> Boolean,
  onMoveRight: () -> Boolean = { false },
  modifier: Modifier = Modifier,
) {
  val colors = LocalHomeColors.current
  val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
  val shape = RoundedCornerShape(BiliRadius.Card)
  var focused by remember { mutableStateOf(false) }
  // Read-only until OK: landing on the field must not throw the system keyboard over half the screen.
  var editing by remember { mutableStateOf(false) }
  BasicTextField(
    value = searchText,
    onValueChange = onTextChange,
    readOnly = !editing,
    singleLine = true,
    // The focused field uses the light focus fill, so text and cursor switch to the focus ink.
    textStyle = TextStyle(color = if (focused) colors.focusedText else colors.textPrimary, fontSize = BiliTypography.SearchInput),
    cursorBrush = SolidColor(if (focused) colors.focusedText else colors.accent),
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide(); onSearch(searchText) }),
    modifier = modifier.fillMaxWidth().height(BiliSizing.SearchInputHeight)
      .onFocusChanged {
        focused = it.isFocused
        if (!it.isFocused) editing = false
      }
      .onPreviewKeyEvent {
        if (it.type == KeyEventType.KeyDown) {
          when (it.key) {
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> { editing = true; keyboard?.show(); true }
            Key.DirectionUp -> onMoveUpToNav()
            Key.DirectionRight -> onMoveRight()
            else -> false
          }
        } else false
      }
      .background(if (focused) colors.cardFocusedSurface else colors.cardSurface, shape)
      .padding(horizontal = BiliSpacing.Lg),
    decorationBox = { field ->
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
        if (searchText.isEmpty()) Text(stringResource(R.string.search_input_placeholder),
          color = if (focused) colors.focusedTextSecondary else colors.textTertiary, fontSize = BiliTypography.SearchInput)
        field()
      }
    },
  )
}

@Composable
private fun SearchKeyGrid(
  onKeyClick: (String) -> Unit,
  onMoveLeftToNav: () -> Boolean,
  firstKeyFocusRequester: FocusRequester,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(BiliSpacing.Sm),
    modifier = Modifier.fillMaxWidth(),
  ) {
    SearchKeyboardRows.forEachIndexed { rowIndex, row ->
      Row(
        horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Sm),
        modifier = Modifier.fillMaxWidth(),
      ) {
        row.forEachIndexed { columnIndex, key ->
          SearchKeyboardButton(
            label = key,
            modifier = Modifier
              .weight(1f)
              .height(BiliSizing.SearchKeyboardButtonHeight)
              // Entering the page lands on "A", not on the text field.
              .then(if (rowIndex == 0 && columnIndex == 0) Modifier.focusRequester(firstKeyFocusRequester) else Modifier),
            onMoveLeft = if (columnIndex == 0) onMoveLeftToNav else null,
            onClick = {
              onKeyClick(key)
            },
          )
        }
      }
    }
  }
}

@Composable
private fun SearchKeyboardButton(
  label: String,
  modifier: Modifier = Modifier,
  action: Boolean = false,
  onMoveLeft: (() -> Boolean)? = null,
  onClick: () -> Unit,
) {
  val homeColors = LocalHomeColors.current
  CompositionLocalProvider(
    LocalBiliPerformancePolicy provides LocalBiliPerformancePolicy.current.copy(
      cinematicVisualEffectsEnabled = false,
    ),
  ) {
    BiliFocusableSurface(
      scaleOnFocus = false,
      shadowOnFocus = false,
      shape = RoundedCornerShape(BiliRadius.Card),
      focusedBorderColor = BiliColors.Transparent,
      restingBorderColor = BiliColors.Transparent,
      restingBorderWidth = BiliFocus.NoBorderWidth,
      focusedBackgroundColor = homeColors.cardFocusedSurface,
      // Keys read as keys: a grey cap at rest, a lighter one for the search action.
      restingBackgroundColor = if (action) homeColors.navSelectedPlate() else homeColors.cardSurface,
      onClick = onClick,
      modifier = modifier
        .onPreviewKeyEvent { event ->
          if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft && onMoveLeft != null) {
            onMoveLeft()
          } else {
            false
          }
        },
    ) {
      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = label,
          color = LocalHomeColors.current.textPrimary,
          fontSize = BiliTypography.Body,
          fontWeight = FontWeight.SemiBold,
        )
      }
    }
  }
}

@Composable
private fun SearchSuggestionPanel(
  searchText: String,
  suggestions: List<String>,
  searchHistory: List<String>,
  onSuggestionSelected: (String) -> Unit,
  onClearSearchHistory: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val homeColors = LocalHomeColors.current
  Box(
    modifier = modifier
      .fillMaxHeight()
      .padding(start = BiliSpacing.Xl),
  ) {
    if (searchText.isBlank()) {
      if (searchHistory.isEmpty()) {
        SearchHintText(text = stringResource(R.string.search_empty_prompt))
      } else {
        SearchHistoryList(
          history = searchHistory,
          onHistorySelected = onSuggestionSelected,
          onClearSearchHistory = onClearSearchHistory,
        )
      }
    } else if (suggestions.isEmpty()) {
      SearchHintText(text = stringResource(R.string.search_no_suggestions))
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = BiliSpacing.Md),
        verticalArrangement = Arrangement.spacedBy(BiliSpacing.Sm),
      ) {
        item {
          Text(
            text = stringResource(R.string.search_suggestions_title),
            color = homeColors.textSecondary,
            fontSize = BiliTypography.SectionTitle,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = BiliSpacing.Sm),
          )
        }
        items(suggestions, key = { suggestion -> suggestion }) { suggestion ->
          SearchSuggestionItem(
            text = suggestion,
            displayText = convertChineseText(suggestion),
            onClick = {
              onSuggestionSelected(suggestion)
            },
          )
        }
      }
    }
  }
}

@Composable
private fun SearchHistoryList(
  history: List<String>,
  onHistorySelected: (String) -> Unit,
  onClearSearchHistory: () -> Unit,
) {
  val homeColors = LocalHomeColors.current
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(vertical = BiliSpacing.Md),
    verticalArrangement = Arrangement.spacedBy(BiliSpacing.Sm),
  ) {
    item {
      Text(
        text = stringResource(R.string.search_history_title),
        color = homeColors.textSecondary,
        fontSize = BiliTypography.SectionTitle,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = BiliSpacing.Sm),
      )
    }
    items(history, key = { item -> item }) { item ->
      SearchSuggestionItem(
        text = item,
        displayText = convertChineseText(item),
        onClick = {
          onHistorySelected(item)
        },
      )
    }
    item {
      SearchSuggestionItem(
        text = stringResource(R.string.search_history_clear),
        onClick = onClearSearchHistory,
      )
    }
  }
}

@Composable
private fun SearchHintText(text: String) {
  val homeColors = LocalHomeColors.current
  Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      color = homeColors.textTertiary,
      fontSize = BiliTypography.Body,
      fontWeight = FontWeight.Medium,
    )
  }
}

@Composable
private fun SearchSuggestionItem(
  text: String,
  displayText: String = text,
  onClick: () -> Unit,
) {
  val homeColors = LocalHomeColors.current
  CompositionLocalProvider(
    LocalBiliPerformancePolicy provides LocalBiliPerformancePolicy.current.copy(
      cinematicVisualEffectsEnabled = false,
    ),
  ) {
    BiliFocusableSurface(
      scaleOnFocus = false,
      shadowOnFocus = false,
      shape = RoundedCornerShape(BiliRadius.Card),
      focusedBorderColor = BiliColors.Transparent,
      restingBorderColor = BiliColors.Transparent,
      restingBorderWidth = BiliFocus.NoBorderWidth,
      focusedBackgroundColor = homeColors.cardFocusedSurface,
      restingBackgroundColor = BiliColors.Transparent,
      onClick = onClick,
      modifier = Modifier
        .fillMaxWidth()
        .height(BiliSizing.SearchKeyboardButtonHeight),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = BiliSpacing.Lg),
        contentAlignment = Alignment.CenterStart,
      ) {
        Text(
          text = displayText,
          color = LocalHomeColors.current.textSecondary,
          fontSize = BiliTypography.Body,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun SearchResultsView(
  query: String,
  viewModel: SearchViewModel,
  viewState: SearchViewState,
  focusState: SearchFocusState,
  firstResultFocusRequester: FocusRequester,
  restoreFocusRequestKey: Int,
  onRestoreFocusHandled: (Int) -> Unit,
  onMoveLeftToNav: () -> Boolean,
  onBackToKeyboard: () -> Unit,
  onVideoSelected: (VideoSummary) -> Unit,
  onLiveSelected: (com.kirin.bilitv.core.model.LiveRoomSummary) -> Unit,
) {
  val sortFocusRequesters = remember {
    SearchSortOptions.associate { option -> option.key to FocusRequester() }
  }
  val selectedOrderKey = viewState.selectedOrderKey

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(top = BiliSizing.TvSafeAreaVerticalPadding)
      .onPreviewKeyEvent { event ->
        if (event.type == KeyEventType.KeyDown && event.key == Key.Back) {
          onBackToKeyboard()
          true
        } else {
          false
        }
      },
  ) {
    SearchResultsHeader(
      query = query,
      selectedOrderKey = selectedOrderKey,
      sortFocusRequesters = sortFocusRequesters,
      firstResultFocusRequester = firstResultFocusRequester,
      onMoveLeftToNav = onMoveLeftToNav,
      onOrderSelected = { orderKey ->
        if (orderKey != viewState.selectedOrderKey) {
          focusState.resetForSortChange()
        }
        viewModel.selectOrder(orderKey)
      },
    )
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .padding(top = BiliSpacing.Lg),
    ) {
      when (val currentState = viewState.resultState) {
        SearchResultState.Loading -> VideoGridSkeleton()
        SearchResultState.Empty -> FeedStatusScreen(message = stringResource(R.string.search_empty))
        is SearchResultState.Failed -> FeedStatusScreen(
          message = stringResource(R.string.search_failed_with_message, currentState.message),
          actionLabel = stringResource(R.string.action_retry),
          onAction = {
            viewModel.retry()
          },
          actionFocusRequester = firstResultFocusRequester,
        )
        is SearchResultState.Success -> if (selectedOrderKey == SearchSortOptions.first().key) {
          SearchGroupedResults(query, currentState, viewModel, focusState, firstResultFocusRequester,
            onLiveSelected = onLiveSelected,
            onMoveUp = { runCatching { sortFocusRequesters.getValue(selectedOrderKey).requestFocus() }.getOrDefault(false) },
            onMoveLeft = onMoveLeftToNav, onVideoSelected = onVideoSelected,
            onBeforeOpenCollection = { onMoveLeftToNav() },
            restoreFocus = focusState.focusFirstResult || focusState.restoreGroups || restoreFocusRequestKey > 0,
            onRestored = {
              focusState.focusFirstResult = false; focusState.restoreGroups = false
              onRestoreFocusHandled(restoreFocusRequestKey)
            })
        } else {
        SearchResultGrid(
          videos = currentState.videos,
          firstResultFocusRequester = firstResultFocusRequester,
          selectedSortFocusRequester = sortFocusRequesters.getValue(selectedOrderKey),
          restoredFocusIndex = currentState.videos.resolveFocusIndex(
            focusKey = focusState.focusedResultKey,
            fallbackIndex = focusState.focusedResultIndex,
          ),
          restoreFocusRequestKey = restoreFocusRequestKey,
          onRestoreFocusHandled = onRestoreFocusHandled,
          focusFirstResult = focusState.focusFirstResult,
          onFirstResultFocused = {
            focusState.focusFirstResult = false
          },
          onFocusedIndexChange = { index, video ->
            focusState.focusedResultIndex = index
            focusState.focusedResultKey = video.focusRestoreKey()
          },
          onLoadMore = viewModel::loadNextPage,
          onMoveLeftToNav = onMoveLeftToNav,
          onBackToKeyboard = onBackToKeyboard,
          onVideoSelected = onVideoSelected,
        )
        }
      }
    }
  }
}

@Composable
internal fun SearchResultsHeader(
  query: String,
  selectedOrderKey: String,
  sortFocusRequesters: Map<String, FocusRequester>,
  firstResultFocusRequester: FocusRequester,
  onMoveLeftToNav: () -> Boolean,
  onOrderSelected: (String) -> Unit,
) {
  val homeColors = LocalHomeColors.current
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
  ) {
    Text(
      text = stringResource(R.string.search_results_title, convertChineseText(query)),
      color = homeColors.textPrimary,
      fontSize = BiliTypography.ScreenTitle,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(
        start = BiliSizing.TvSafeAreaHorizontalPadding,
        end = BiliSizing.TvSafeAreaHorizontalPadding,
      ),
    )
    LazyRow(
      modifier = Modifier
        .padding(
          start = BiliSizing.TvSafeAreaHorizontalPadding,
          end = BiliSizing.TvSafeAreaHorizontalPadding,
        )
        .fillMaxWidth()
        .height(BiliSizing.HomeSectionTabHeight + BiliSpacing.Xs)
        .padding(BiliSpacing.Xs),
      horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Lg),
      contentPadding = PaddingValues(horizontal = BiliSpacing.Xs),
    ) {
      itemsIndexed(SearchSortOptions, key = { _, option -> option.key }) { index, option ->
        val selected = selectedOrderKey == option.key
        SearchSortButton(
          option = option,
          selected = selected,
          modifier = Modifier.focusRequester(sortFocusRequesters.getValue(option.key)),
          onMoveLeftToNav = if (index == 0) onMoveLeftToNav else null,
          onMoveUpToNav = onMoveLeftToNav,
          onMoveDownToResults = {
            runCatching {
              firstResultFocusRequester.requestFocus()
            }.getOrDefault(false)
          },
          onSelected = {
            onOrderSelected(option.key)
          },
        )
      }
    }
  }
}

@Composable
private fun SearchSortButton(
  option: SearchSortOption,
  selected: Boolean,
  modifier: Modifier = Modifier,
  onMoveLeftToNav: (() -> Boolean)? = null,
  onMoveUpToNav: () -> Boolean,
  onMoveDownToResults: () -> Boolean,
  onSelected: () -> Unit,
) {
  val colors = LocalHomeColors.current
  BiliFocusableSurface(
    modifier = modifier.height(BiliSizing.HomeSectionTabHeight)
      .widthIn(min = BiliSizing.HomeSectionTabCompactMinWidth)
      .onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.key) {
          Key.DirectionLeft -> onMoveLeftToNav?.invoke() ?: false
          Key.DirectionUp -> onMoveUpToNav()
          Key.DirectionDown -> onMoveDownToResults()
          else -> false
        }
      },
    scaleOnFocus = false,
    shape = RoundedCornerShape(BiliRadius.Pill),
    focusedBorderWidth = BiliFocus.NoBorderWidth,
    restingBorderWidth = BiliFocus.NoBorderWidth,
    focusedShadowColor = colors.textSecondary,
    focusedBackgroundColor = colors.cardFocusedSurface,
    restingBackgroundColor = if (selected) colors.cardSurface else BiliColors.Transparent,
    onFocused = { if (!selected) onSelected() },
    onClick = onSelected,
  ) {
    Box(Modifier.fillMaxSize().padding(horizontal = BiliSpacing.Sm), contentAlignment = Alignment.Center) {
      Text(stringResource(option.titleRes), color = LocalHomeColors.current.textPrimary,
        fontSize = BiliTypography.BodySmall, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        textAlign = TextAlign.Center, maxLines = 1)
    }
  }
}


@Composable
private fun SearchResultGrid(
  videos: List<VideoSummary>,
  firstResultFocusRequester: FocusRequester,
  selectedSortFocusRequester: FocusRequester,
  restoredFocusIndex: Int,
  restoreFocusRequestKey: Int,
  onRestoreFocusHandled: (Int) -> Unit,
  focusFirstResult: Boolean,
  onFirstResultFocused: () -> Unit,
  onFocusedIndexChange: (Int, VideoSummary) -> Unit,
  onLoadMore: () -> Unit,
  onRefresh: (() -> Unit)? = null,
  onMoveLeftToNav: () -> Boolean,
  onBackToKeyboard: () -> Unit,
  onVideoSelected: (VideoSummary) -> Unit,
) {
  LaunchedEffect(videos, focusFirstResult) {
    if (videos.isNotEmpty() && focusFirstResult) {
      withFrameNanos { }
      runCatching {
        firstResultFocusRequester.requestFocus()
      }
      onFirstResultFocused()
    }
  }

  AdaptiveVideoGrid(
    videos = videos,
    firstItemFocusRequester = firstResultFocusRequester,
    restoredFocusIndex = restoredFocusIndex,
    restoreFocusRequestKey = restoreFocusRequestKey,
    onRestoreFocusHandled = onRestoreFocusHandled,
    onFocusedIndexChange = onFocusedIndexChange,
    onLoadMore = onLoadMore,
    onRefresh = onRefresh,
    onMoveLeftToNav = onMoveLeftToNav,
    onMoveUpFromFirstRow = {
      runCatching {
        selectedSortFocusRequester.requestFocus()
      }.getOrDefault(false)
    },
    onBackKey = {
      onBackToKeyboard()
      true
    },
    onVideoSelected = onVideoSelected,
    horizontalPadding = BiliSizing.TvSafeAreaHorizontalPadding,
  )
}

private fun Key.isConfirmKey(): Boolean {
  return this == Key.Enter || this == Key.NumPadEnter || this == Key.DirectionCenter
}

private fun List<VideoSummary>.resolveFocusIndex(focusKey: String, fallbackIndex: Int): Int {
  val keyIndex = focusKey
    .takeIf { key -> key.isNotBlank() }
    ?.let { key -> indexOfFirst { video -> video.focusRestoreKey() == key } }
    ?.takeIf { index -> index >= 0 }
  return keyIndex ?: fallbackIndex.coerceIn(0, lastIndex)
}

private fun VideoSummary.focusRestoreKey(): String {
  return bvid.ifBlank {
    when {
      cid > 0L -> "cid-$cid"
      historyPage > 0 -> "p-$historyPage"
      else -> ""
    }
  }
}

private val SearchKeyboardRows = listOf(
  listOf("A", "B", "C", "D", "E", "F"),
  listOf("G", "H", "I", "J", "K", "L"),
  listOf("M", "N", "O", "P", "Q", "R"),
  listOf("S", "T", "U", "V", "W", "X"),
  listOf("Y", "Z", "1", "2", "3", "4"),
  listOf("5", "6", "7", "8", "9", "0"),
)
