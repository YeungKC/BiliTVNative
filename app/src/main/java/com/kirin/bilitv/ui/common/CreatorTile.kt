package com.kirin.bilitv.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import com.kirin.bilitv.ui.i18n.LocalChineseTextConverter
import com.kirin.bilitv.core.i18n.ChineseTextConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.kirin.bilitv.ui.common.Text
import coil.compose.AsyncImage
import com.kirin.bilitv.core.image.buildOwnerAvatarRequest
import com.kirin.bilitv.ui.focus.BiliFocusableSurface
import com.kirin.bilitv.ui.focus.inkOnFocus
import com.kirin.bilitv.ui.i18n.convertChineseText
import com.kirin.bilitv.ui.settings.LocalBiliPerformancePolicy
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.LocalHomeColors

/** Round avatar, name and one line of detail: the one creator tile (search, 关注 UP). */
@Composable
internal fun CreatorTile(
  name: String,
  detail: String,
  face: String,
  modifier: Modifier = Modifier,
  onFocused: () -> Unit = {},
  onClick: () -> Unit,
) {
  val context = LocalContext.current
  val policy = LocalBiliPerformancePolicy.current
  val colors = LocalHomeColors.current
  val request = remember(context, face, policy.ownerAvatarSizePx, policy.imageMemoryCacheEnabled) {
    buildOwnerAvatarRequest(context, face, policy.ownerAvatarSizePx, memoryCacheEnabled = policy.imageMemoryCacheEnabled)
  }
  BiliFocusableSurface(
    modifier = modifier.height(BiliSizing.CreatorTileHeight),
    scaleOnFocus = false,
    shadowOnFocus = false,
    tintContentOnFocus = false,
    onFocused = onFocused,
    onClick = onClick,
  ) {
    Column(
      Modifier.fillMaxWidth().padding(BiliSpacing.Lg),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(BiliSpacing.Sm, Alignment.CenterVertically),
    ) {
      AsyncImage(request, contentDescription = null, contentScale = ContentScale.Crop,
        modifier = Modifier.size(BiliSizing.CreatorAvatarSize).clip(CircleShape).background(colors.placeholder))
      Text(convertChineseText(name), color = colors.textPrimary, style = CreatorNameStyle,
        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.inkOnFocus())
      Text(convertChineseText(detail), color = colors.textSecondary, style = CreatorDetailStyle, maxLines = 2,
        overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.inkOnFocus())
    }
  }
}

private val CreatorNameStyle = TextStyle(fontSize = BiliTypography.Body, fontWeight = FontWeight.SemiBold)
private val CreatorDetailStyle = TextStyle(fontSize = BiliTypography.Caption, textAlign = TextAlign.Center)

/**
 * Shapes tile texts on a background thread before the tiles show. The platform word-layout cache is
 * process-wide, so the tiles' own measure then skips the shaping (~3 ms per tile on the target TV).
 */
internal class CreatorTextShaper(
  private val fontFamilyResolver: FontFamily.Resolver,
  private val density: Density,
  private val converter: ChineseTextConverter,
) {
  suspend fun shape(texts: List<Pair<String, String>>) = withContext(Dispatchers.Default) {
    val measurer = TextMeasurer(fontFamilyResolver, density, LayoutDirection.Ltr, 0)
    for ((name, detail) in texts) {
      ensureActive()
      measurer.measure(converter.convert(name), CreatorNameStyle, maxLines = 1)
      measurer.measure(converter.convert(detail), CreatorDetailStyle, maxLines = 2)
    }
  }
}

@Composable
internal fun rememberCreatorTextShaper(): CreatorTextShaper {
  val fontFamilyResolver = LocalFontFamilyResolver.current
  val density = LocalDensity.current
  val converter = LocalChineseTextConverter.current
  return remember(fontFamilyResolver, density, converter) { CreatorTextShaper(fontFamilyResolver, density, converter) }
}
