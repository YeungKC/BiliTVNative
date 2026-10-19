package com.kirin.bilitv.core.player

import androidx.media3.datasource.DataSource
import androidx.media3.datasource.HttpDataSource.HttpDataSourceException
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.kirin.bilitv.core.network.BiliHeaders
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit

class BiliMediaDataSourceFactory(
  client: OkHttpClient,
  private val headers: BiliPlaybackHeaders,
) {
  private val factory = OkHttpDataSource.Factory(
    client.newBuilder()
      // A slow trickle can exhaust the buffer without hitting the per-read timeout.
      .callTimeout(15, TimeUnit.SECONDS)
      .build(),
  )
    .setUserAgent(BiliHeaders.UserAgent)

  fun create(): DataSource.Factory {
    return factory.setDefaultRequestProperties(headers.asMediaMap())
  }
}

internal class BiliPlaybackLoadErrorHandlingPolicy : DefaultLoadErrorHandlingPolicy() {
  // Any failure to reach a mirror (DNS, connect, timeout), not just the default HTTP codes, moves to the
  // next BaseURL: with retries alone, one unreachable mirror ended playback (measured on the TV).
  override fun isEligibleForFallback(exception: IOException): Boolean {
    return super.isEligibleForFallback(exception) || exception is HttpDataSourceException
  }

  // The default 5-minute exclusion let one transient 503 pin playback to a much slower mirror until
  // the buffer ran dry (measured on the TV); a short exclusion lets the preferred mirror come back.
  override fun getFallbackSelectionFor(
    fallbackOptions: LoadErrorHandlingPolicy.FallbackOptions,
    loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo,
  ): LoadErrorHandlingPolicy.FallbackSelection? {
    val selection = super.getFallbackSelectionFor(fallbackOptions, loadErrorInfo) ?: return null
    if (selection.type != LoadErrorHandlingPolicy.FALLBACK_TYPE_LOCATION) return selection
    return LoadErrorHandlingPolicy.FallbackSelection(selection.type, PlaybackLocationExclusionMs)
  }
}

internal const val PlaybackLocationExclusionMs = 20_000L
