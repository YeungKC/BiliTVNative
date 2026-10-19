package com.kirin.bilitv.ui.player

import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.ParserException
import androidx.media3.common.PlaybackException
import com.kirin.bilitv.R
import com.kirin.bilitv.core.player.PlaybackCodecPreference
import com.kirin.bilitv.core.player.PlaybackInfo
import com.kirin.bilitv.core.player.PlaybackQuality
import com.kirin.bilitv.core.player.PlaybackQualityPreference
import com.kirin.bilitv.core.player.PlaybackRepository
import com.kirin.bilitv.core.player.withEpisode
import com.kirin.bilitv.core.player.PlaybackRequest
import com.kirin.bilitv.core.player.PlaybackTrack
import com.kirin.bilitv.core.player.PlaybackVideoMetadata
import com.kirin.bilitv.core.player.manifestBaseUrls
import kotlinx.coroutines.CancellationException

internal data class PlayerLoadViewState(
  val activeRequest: PlaybackRequest,
  val displayRequest: PlaybackRequest,
  val screenState: PlayerScreenState,
  val metadata: PlaybackVideoMetadata?,
  val selectedQuality: PlaybackQuality?,
  val retryToken: Long,
  val retryRequest: PlaybackRequest? = null,
)

internal sealed interface PlayerScreenState {
  data object Loading : PlayerScreenState
  data class Ready(
    val info: PlaybackInfo,
    val startPositionMs: Long,
  ) : PlayerScreenState
  data class Failed(val message: String) : PlayerScreenState
}

@StringRes
internal fun playerPlaybackErrorMessageResId(errorCode: Int): Int {
  return when (errorCode) {
    PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
    PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
    -> R.string.player_error_network

    PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
    PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
    PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
    -> R.string.player_error_http

    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
    PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
    PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
    -> R.string.player_error_parser

    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
    PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
    PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED,
    -> R.string.player_error_decoder

    PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
    PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED,
    PlaybackException.ERROR_CODE_AUDIO_TRACK_OFFLOAD_INIT_FAILED,
    PlaybackException.ERROR_CODE_AUDIO_TRACK_OFFLOAD_WRITE_FAILED,
    -> R.string.player_error_audio

    else -> R.string.player_error_unknown
  }
}

internal class PlayerLoadStateHolder(
  initialRequest: PlaybackRequest,
  private val playbackRepository: PlaybackRepository,
  initialMetadata: PlaybackVideoMetadata? = null,
) {
  private var playbackRecoveryUsed = false

  var viewState by mutableStateOf(
    PlayerLoadViewState(
      activeRequest = initialRequest,
      displayRequest = initialRequest,
      screenState = PlayerScreenState.Loading,
      metadata = initialMetadata?.takeIf { it.bvid == initialRequest.bvid &&
        (initialRequest.episodeId == 0L || it.pages.any { page -> page.episodeId == initialRequest.episodeId }) },
      selectedQuality = null,
      retryToken = 0L,
      retryRequest = null,
    ),
  )
    private set

  suspend fun load(
    codecPreference: PlaybackCodecPreference,
    qualityPreference: PlaybackQualityPreference,
    missingCidMessage: String,
    emptyTracksMessage: String,
    describeError: (Exception) -> String = { it.message.orEmpty() },
  ): PlayerScreenState.Ready? {
    val loadRequest = viewState.activeRequest
    val preferBackupUrls = playbackRecoveryUsed
    viewState = viewState.copy(screenState = PlayerScreenState.Loading, retryRequest = null)
    return try {
      val videoMetadata = viewState.metadata ?: fetchVideoMetadata(loadRequest)
      if (viewState.activeRequest != loadRequest) return null
      viewState = viewState.copy(metadata = videoMetadata)

      var effectiveRequest = loadRequest.withNextHistoryEpisodeIfNeeded(videoMetadata)
      if (effectiveRequest.canUseLatestSavedProgress()) {
        val latestSavedProgress = playbackRepository.getLatestSavedProgress(effectiveRequest.bvid)
        val latestSavedCid = latestSavedProgress?.cid?.takeIf { savedCid ->
          savedCid > 0L && videoMetadata.hasEpisodeCid(savedCid)
        }
        if (latestSavedCid != null) {
          effectiveRequest = effectiveRequest.copy(cid = latestSavedCid)
        }
      }

      val cid = effectiveRequest.cid.takeIf { it > 0L }
        ?: videoMetadata?.cid?.takeIf { it > 0L }
        ?: playbackRepository.resolveCid(effectiveRequest.bvid)
      if (cid <= 0L) {
        fail(missingCidMessage)
        return null
      }

      val resolvedRequest = effectiveRequest.withResolvedMetadata(
        metadata = videoMetadata,
        cid = cid,
      )
      if (viewState.activeRequest != loadRequest) return null
      viewState = viewState.copy(displayRequest = resolvedRequest)

      val fetchedInfo = playbackRepository.getPlaybackInfo(
        request = resolvedRequest,
        codecPreference = codecPreference,
        qualityPreference = qualityPreference,
      )
      val info = if (preferBackupUrls) fetchedInfo.preferBackupUrls() else fetchedInfo
      if (info.videoTracks.isEmpty() || info.audioTracks.isEmpty()) {
        fail(emptyTracksMessage)
        return null
      }

      val requestedStartPositionMs = if (resolvedRequest.preferredQualityId != null || resolvedRequest.forceStartPosition) {
        resolvedRequest.startPositionMs
      } else {
        playbackRepository.getSavedProgress(info.bvid, info.cid)?.positionMs
          ?: resolvedRequest.startPositionMs
      }
      val readyState = PlayerScreenState.Ready(
        info = info,
        startPositionMs = requestedStartPositionMs,
      )
      if (viewState.activeRequest == loadRequest) {
        viewState = viewState.copy(
          screenState = readyState,
          selectedQuality = info.selectedQuality,
        )
      }
      readyState
    } catch (error: CancellationException) {
      throw error
    } catch (error: Exception) {
      fail(describeError(error))
      null
    }
  }

  fun retry() {
    val retryRequest = viewState.retryRequest
    viewState = viewState.copy(
      activeRequest = retryRequest ?: viewState.activeRequest,
      displayRequest = retryRequest ?: viewState.displayRequest,
      screenState = PlayerScreenState.Loading,
      retryToken = viewState.retryToken + 1L,
      retryRequest = null,
    )
  }

  fun fail(message: String) {
    viewState = viewState.copy(
      screenState = PlayerScreenState.Failed(message),
      retryRequest = null,
    )
  }

  fun failPlayback(message: String, positionMs: Long, error: PlaybackException? = null) {
    val readyState = viewState.screenState as? PlayerScreenState.Ready ?: return
    val retryRequest = viewState.displayRequest.withPlaybackRetry(
      cid = readyState.info.cid,
      positionMs = positionMs,
      preferredQualityId = viewState.selectedQuality?.id,
    )
    viewState = viewState.copy(
      screenState = PlayerScreenState.Failed(message),
      retryRequest = retryRequest,
    )
    // One automatic reload per request: a fresh playurl, backup mirror first, same position.
    if (!playbackRecoveryUsed && (error?.isInvalidNalLength() == true || error?.isNetworkLoadError() == true)) {
      playbackRecoveryUsed = true
      retry()
    }
  }

  fun startPlaybackRequest(nextRequest: PlaybackRequest, clearMetadata: Boolean) {
    playbackRecoveryUsed = false
    viewState = viewState.copy(
      activeRequest = nextRequest,
      displayRequest = nextRequest,
      screenState = PlayerScreenState.Loading,
      metadata = if (clearMetadata || nextRequest.bvid != viewState.activeRequest.bvid ||
        nextRequest.episodeId != viewState.activeRequest.episodeId) null else viewState.metadata,
      selectedQuality = if (nextRequest.preferredQualityId == null) null else viewState.selectedQuality,
      retryRequest = null,
    )
  }

  fun selectQuality(quality: PlaybackQuality, startPositionMs: Long) {
    playbackRecoveryUsed = false
    viewState = viewState.copy(
      activeRequest = viewState.activeRequest.copy(
        startPositionMs = startPositionMs,
        preferredQualityId = quality.id,
      ),
      screenState = PlayerScreenState.Loading,
      selectedQuality = quality,
      retryRequest = null,
    )
  }

  suspend fun resolveDisplayMetadata(): PlaybackVideoMetadata? {
    viewState.metadata?.let { metadata -> return metadata }
    val request = viewState.displayRequest
    val videoMetadata = try {
      playbackRepository.getVideoMetadata(request)
    } catch (error: CancellationException) {
      throw error
    } catch (error: Exception) {
      Log.w(PlayerUpVideosLogTag, "metadata resolve failed bvid=${request.bvid}: ${error.toLogBrief()}")
      null
    } ?: return null
    if (viewState.displayRequest == request) {
      applyResolvedMetadata(videoMetadata)
    }
    return videoMetadata
  }

  private fun applyResolvedMetadata(videoMetadata: PlaybackVideoMetadata): PlaybackRequest {
    val resolved = viewState.displayRequest.withResolvedMetadata(
      metadata = videoMetadata,
      cid = viewState.displayRequest.cid.takeIf { it > 0L } ?: videoMetadata.cid,
    )
    viewState = viewState.copy(
      metadata = videoMetadata,
      displayRequest = resolved,
    )
    return resolved
  }

  private suspend fun fetchVideoMetadata(request: PlaybackRequest): PlaybackVideoMetadata? {
    return try {
      playbackRepository.getVideoMetadata(request)
    } catch (error: CancellationException) {
      throw error
    } catch (_: Exception) {
      null
    }
  }
}

private fun PlaybackException.isNetworkLoadError(): Boolean =
  errorCode in PlaybackException.ERROR_CODE_IO_UNSPECIFIED..PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE

private fun PlaybackException.isInvalidNalLength(): Boolean {
  if (errorCode != PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED) {
    return false
  }
  var cause: Throwable? = this
  while (cause != null) {
    if (cause is ParserException && cause.message?.startsWith("Invalid NAL length") == true) {
      return true
    }
    cause = cause.cause
  }
  return false
}

private fun PlaybackInfo.preferBackupUrls(): PlaybackInfo {
  return copy(
    videoTracks = videoTracks.map(PlaybackTrack::preferBackupUrl),
    audioTracks = audioTracks.map(PlaybackTrack::preferBackupUrl),
  )
}

private fun PlaybackTrack.preferBackupUrl(): PlaybackTrack {
  val urls = manifestBaseUrls()
  val preferredBackup = urls.drop(1).firstOrNull() ?: return this
  return copy(
    baseUrl = preferredBackup,
    backupUrls = urls.filterNot { url -> url == preferredBackup },
  )
}

private fun PlaybackRequest.withNextHistoryEpisodeIfNeeded(
  metadata: PlaybackVideoMetadata?,
): PlaybackRequest {
  if (!advanceToNextHistoryEpisode || metadata == null) return this
  val currentIndex = metadata.pages.indexOfFirst { episode ->
    (historyPage > 0 && episode.page == historyPage) || (cid > 0L && episode.cid == cid)
  }
  val nextEpisode = metadata.pages.getOrNull(currentIndex + 1) ?: return this
  return withEpisode(nextEpisode)
}

private fun PlaybackRequest.canUseLatestSavedProgress(): Boolean {
  return bvid.isNotBlank() && preferredQualityId == null && !forceStartPosition
}

internal fun PlaybackRequest.withPlaybackRetry(
  cid: Long,
  positionMs: Long,
  preferredQualityId: Int?,
): PlaybackRequest {
  return copy(
    cid = cid.takeIf { it > 0L } ?: this.cid,
    startPositionMs = positionMs.coerceAtLeast(0L),
    preferredQualityId = preferredQualityId ?: this.preferredQualityId,
    forceStartPosition = true,
    advanceToNextHistoryEpisode = false,
  )
}

private fun PlaybackVideoMetadata?.hasEpisodeCid(cid: Long): Boolean {
  if (cid <= 0L) return false
  if (this == null) return true
  return pages.isEmpty() || pages.any { episode -> episode.cid == cid }
}

private fun PlaybackRequest.withResolvedMetadata(
  metadata: PlaybackVideoMetadata?,
  cid: Long,
): PlaybackRequest {
  return copy(
    cid = cid,
    aid = aid.takeIf { it > 0L } ?: metadata?.aid ?: 0L,
    title = title.ifBlank { metadata?.title.orEmpty() },
    ownerName = ownerName.ifBlank { metadata?.ownerName.orEmpty() },
    ownerFace = ownerFace.ifBlank { metadata?.ownerFace.orEmpty() },
    ownerMid = ownerMid.takeIf { it > 0L } ?: metadata?.ownerMid ?: 0L,
    viewCount = viewCount.takeIf { it > 0 } ?: metadata?.viewCount ?: 0,
    danmakuCount = danmakuCount.takeIf { it > 0 } ?: metadata?.danmakuCount ?: 0,
    pubdate = pubdate.takeIf { it > 0L } ?: metadata?.pubdate ?: 0L,
  )
}

internal fun PlaybackTrack.codecLabel(): String {
  return codecs.codecLabelFromCodecs().orEmpty()
}

internal fun String.codecLabelFromCodecs(): String? {
  return when {
    contains("av01", ignoreCase = true) -> "AV1"
    contains("hev", ignoreCase = true) || contains("hvc", ignoreCase = true) -> "H.265"
    contains("avc", ignoreCase = true) -> "H.264"
    else -> null
  }
}
