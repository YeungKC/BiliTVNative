package com.kirin.bilitv.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import com.kirin.bilitv.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.kirin.bilitv.R
import com.kirin.bilitv.ui.login.createQrCodeBitmap
import com.kirin.bilitv.ui.theme.BiliColors
import com.kirin.bilitv.ui.theme.BiliRadius
import com.kirin.bilitv.ui.theme.BiliSizing
import com.kirin.bilitv.ui.theme.BiliSpacing
import com.kirin.bilitv.ui.theme.BiliTypography
import com.kirin.bilitv.ui.theme.LocalHomeColors

@Composable
internal fun SettingsAboutColumn(modifier: Modifier = Modifier) {
  val colors = LocalHomeColors.current
  val qrBitmap = remember { createQrCodeBitmap(SettingsAboutProjectUrl, SettingsAboutQrSizePx) }
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(BiliSpacing.Md),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(BiliSpacing.Sm)) {
        Text(stringResource(R.string.settings_about_title), color = colors.textSecondary,
          fontSize = BiliTypography.BodySmall)
        Text(stringResource(R.string.settings_about_project_name), color = colors.textPrimary,
          fontSize = BiliTypography.SectionTitle, fontWeight = FontWeight.Bold)
      }
      Image(
        bitmap = qrBitmap.asImageBitmap(),
        contentDescription = stringResource(R.string.settings_about_project_url_qr_content_description),
        modifier = Modifier.size(BiliSizing.AboutQrImageSize)
          .background(BiliColors.TextPrimary, RoundedCornerShape(BiliRadius.Card))
          .padding(BiliSpacing.Sm),
      )
    }
    Text(SettingsAboutProjectUrl, color = colors.textSecondary, fontSize = BiliTypography.BodySmall)
    Text(
      stringResource(R.string.settings_about_license_title) + " · " +
        stringResource(R.string.settings_about_license_value),
      color = colors.textSecondary, fontSize = BiliTypography.BodySmall,
    )
    Text(stringResource(R.string.settings_about_libraries_title), color = colors.textPrimary,
      fontSize = BiliTypography.Body, fontWeight = FontWeight.Medium)
    SettingsAboutLibraries.forEach { library ->
      Text(library,
        color = colors.textSecondary, fontSize = BiliTypography.BodySmall)
    }
  }
}

private const val SettingsAboutProjectUrl = "https://github.com/Hyper-Beast/BiliTVNative"
private const val SettingsAboutQrSizePx = 320

private val SettingsAboutLibraries = listOf(
  "OkHttp",
  "Coil",
  "DanmakuRenderEngine",
  "OpenCC4J",
  "ZXing",
)
