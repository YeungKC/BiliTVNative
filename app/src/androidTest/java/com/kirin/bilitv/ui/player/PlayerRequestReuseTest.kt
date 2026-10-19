package com.kirin.bilitv.ui.player

import androidx.media3.common.ParserException
import androidx.media3.common.PlaybackException
import androidx.test.platform.app.InstrumentationRegistry
import com.kirin.bilitv.IsolatedPreferencesRule
import com.kirin.bilitv.core.auth.*
import com.kirin.bilitv.core.network.BiliApiClient
import com.kirin.bilitv.core.player.*
import com.kirin.bilitv.core.storage.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class PlayerRequestReuseTest {
  @get:Rule val preferences = IsolatedPreferencesRule()

  @Test fun detailMetadataSurvivesQualityChangesButNotAnotherVideo() = runBlocking {
    var metadataRequests = 0
    var playRequests = 0
    val client = OkHttpClient.Builder().addInterceptor { chain ->
      val request = chain.request()
      val body = when (request.url.encodedPath) {
        "/x/web-interface/nav" -> """{"code":0,"data":{}}"""
        "/x/web-interface/view" -> {
          metadataRequests++
          """{"code":0,"data":{"aid":2,"bvid":"BVsecond","cid":22,"owner":{"mid":2}}}"""
        }
        "/x/player/wbi/playurl" -> {
          playRequests++
          """{"code":0,"data":{"quality":80,"dash":{"duration":60,"video":[{"id":80,"baseUrl":"https://example.invalid/video","codecs":"avc1.640028"}],"audio":[{"id":30280,"baseUrl":"https://example.invalid/audio","codecs":"mp4a.40.2"}]}}}"""
        }
        else -> error("Unexpected request path: ${request.url.encodedPath}")
      }
      Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .body(body.toResponseBody()).build()
    }.build()
    try {
      val api = BiliApiClient(client, Json)
      val repository = PlaybackRepository(api, WbiKeyRepository(api, WbiKeyStore(preferences.dataStore)),
        WbiSigner(), SessionStore(preferences.dataStore), CodecCapabilityProbe(),
        PlaybackProgressStore(InstrumentationRegistry.getInstrumentation().targetContext))
      val metadata = PlaybackVideoMetadata(1, "BVfirst", 11, "First", "Author", "", 1, 0, 0, 0,
        listOf(PlaybackEpisode(11, 1, "Part 1", 60)))
      val holder = PlayerLoadStateHolder(PlaybackRequest("BVfirst", 11, "First", forceStartPosition = true),
        repository, initialMetadata = metadata)
      suspend fun load() = holder.load(PlaybackCodecPreference.H264, PlaybackQualityPreference.Q1080, "Missing CID", "Empty tracks")
      assertNotNull(load())
      assertSame(metadata, holder.viewState.metadata)
      assertEquals(0, metadataRequests)

      holder.failPlayback("视频流解析失败，请重试", 8_123L)
      holder.failPlayback("Late error", 0L)
      assertEquals("视频流解析失败，请重试", (holder.viewState.screenState as PlayerScreenState.Failed).message)
      assertEquals(11L, holder.viewState.retryRequest?.cid)
      assertEquals(8_123L, holder.viewState.retryRequest?.startPositionMs)
      assertEquals(80, holder.viewState.retryRequest?.preferredQualityId)
      assertTrue(holder.viewState.retryRequest?.forceStartPosition == true)
      holder.retry()
      holder.failPlayback("Old media error during retry", 0L)
      assertSame(PlayerScreenState.Loading, holder.viewState.screenState)
      assertEquals(11L, holder.viewState.activeRequest.cid)
      assertEquals(8_123L, holder.viewState.activeRequest.startPositionMs)
      assertTrue(holder.viewState.activeRequest.forceStartPosition)
      val retried = load()
      assertEquals(8_123L, retried?.startPositionMs)

      holder.selectQuality(PlaybackQuality(64, "720P"), 5_000)
      assertNotNull(load())
      assertEquals(0, metadataRequests)
      holder.startPlaybackRequest(PlaybackRequest("BVsecond", 22, "Second", forceStartPosition = true), clearMetadata = true)
      assertNotNull(load())
      assertEquals("BVsecond", holder.viewState.metadata?.bvid)
      assertEquals(1, metadataRequests)
      holder.selectQuality(PlaybackQuality(80, "1080P"), 8_000)
      assertNotNull(load())
      assertEquals(1, metadataRequests)
      assertEquals(5, playRequests)
    } finally { client.dispatcher.executorService.shutdown() }
  }

  @Test fun media3ErrorCodeMapsToSafeParserMessage() {
    assertEquals(
      com.kirin.bilitv.R.string.player_error_parser,
      playerPlaybackErrorMessageResId(
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
      ),
    )
  }

  @Test fun malformedNalReloadsOnceWithBackupAndPreservesPlaybackRequest() = runBlocking {
    var playRequests = 0
    val client = OkHttpClient.Builder().addInterceptor { chain ->
      val request = chain.request()
      val body = when (request.url.encodedPath) {
        "/x/web-interface/nav" -> """{"code":0,"data":{}}"""
        "/x/web-interface/view" -> {
          val bvid = request.url.queryParameter("bvid").orEmpty()
          val cid = if (bvid == "BVsecond") 22 else 11
          """{"code":0,"data":{"aid":2,"bvid":"$bvid","cid":$cid,"owner":{"mid":2}}}"""
        }
        "/x/player/wbi/playurl" -> {
          val requestNumber = ++playRequests
          """{"code":0,"data":{"quality":80,"dash":{"duration":60,"video":[{"id":80,"baseUrl":"https://primary.invalid/video-$requestNumber","backupUrl":["https://backup.invalid/video-$requestNumber","https://backup2.invalid/video-$requestNumber"],"codecs":"avc1.640028"}],"audio":[{"id":30280,"baseUrl":"https://primary.invalid/audio-$requestNumber","backupUrl":["https://backup.invalid/audio-$requestNumber","https://backup2.invalid/audio-$requestNumber"],"codecs":"mp4a.40.2"}]}}}"""
        }
        else -> error("Unexpected request path: ${request.url.encodedPath}")
      }
      Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .body(body.toResponseBody()).build()
    }.build()
    try {
      val api = BiliApiClient(client, Json)
      val repository = PlaybackRepository(api, WbiKeyRepository(api, WbiKeyStore(preferences.dataStore)),
        WbiSigner(), SessionStore(preferences.dataStore), CodecCapabilityProbe(),
        PlaybackProgressStore(InstrumentationRegistry.getInstrumentation().targetContext))
      val holder = PlayerLoadStateHolder(
        PlaybackRequest("BVfirst", 11, "First", preferredQualityId = 80, forceStartPosition = true),
        repository,
      )
      suspend fun load() = holder.load(PlaybackCodecPreference.H264, PlaybackQualityPreference.Q1080, "Missing CID", "Empty tracks")
      fun invalidNalError() = PlaybackException(
        "Source error",
        ParserException.createForMalformedContainer("Invalid NAL length", null),
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
      )

      assertEquals("https://primary.invalid/video-1", load()?.info?.videoTracks?.single()?.baseUrl)
      assertEquals(1, playRequests)

      holder.failPlayback("视频流解析失败，请重试", 8_123L, invalidNalError())
      assertEquals(PlayerScreenState.Loading, holder.viewState.screenState)
      assertEquals(11L, holder.viewState.activeRequest.cid)
      assertEquals(8_123L, holder.viewState.activeRequest.startPositionMs)
      assertEquals(80, holder.viewState.activeRequest.preferredQualityId)
      assertTrue(holder.viewState.activeRequest.forceStartPosition)

      val recovered = load()!!
      assertEquals(2, playRequests)
      assertEquals(8_123L, recovered.startPositionMs)
      assertEquals("https://backup.invalid/video-2", recovered.info.videoTracks.single().baseUrl)
      assertEquals("https://backup.invalid/audio-2", recovered.info.audioTracks.single().baseUrl)
      assertEquals(
        listOf("https://backup.invalid/video-2", "https://primary.invalid/video-2", "https://backup2.invalid/video-2"),
        recovered.info.videoTracks.single().manifestBaseUrls(),
      )

      holder.failPlayback("再次解析失败", 9_123L, invalidNalError())
      assertEquals(2, playRequests)
      assertTrue(holder.viewState.screenState is PlayerScreenState.Failed)
      assertEquals(9_123L, holder.viewState.retryRequest?.startPositionMs)

      holder.retry()
      val manualRetry = load()!!
      assertEquals(3, playRequests)
      assertEquals("https://backup.invalid/video-3", manualRetry.info.videoTracks.single().baseUrl)

      holder.startPlaybackRequest(PlaybackRequest("BVsecond", 22, "Second", forceStartPosition = true), clearMetadata = true)
      assertEquals("https://primary.invalid/video-4", load()?.info?.videoTracks?.single()?.baseUrl)
      holder.failPlayback("解析失败", 11_123L, invalidNalError())
      assertSame(PlayerScreenState.Loading, holder.viewState.screenState)
      assertEquals("https://backup.invalid/video-5", load()?.info?.videoTracks?.single()?.baseUrl)
    } finally {
      client.dispatcher.executorService.shutdown()
    }
  }

  @Test fun playbackRecoveryRunsOncePerRequestForNalAndNetworkErrors() = runBlocking {
    var playRequests = 0
    val client = OkHttpClient.Builder().addInterceptor { chain ->
      val request = chain.request()
      val body = when (request.url.encodedPath) {
        "/x/web-interface/nav" -> """{"code":0,"data":{}}"""
        "/x/web-interface/view" -> {
          val bvid = request.url.queryParameter("bvid").orEmpty()
          val cid = if (bvid == "BVsecond") 22 else 11
          """{"code":0,"data":{"aid":2,"bvid":"$bvid","cid":$cid,"owner":{"mid":2}}}"""
        }
        "/x/player/wbi/playurl" -> {
          val requestNumber = ++playRequests
          """{"code":0,"data":{"quality":80,"dash":{"duration":60,"video":[{"id":80,"baseUrl":"https://primary.invalid/video-$requestNumber","backupUrl":["https://backup.invalid/video-$requestNumber"],"codecs":"avc1.640028"}],"audio":[{"id":30280,"baseUrl":"https://primary.invalid/audio-$requestNumber","backupUrl":["https://backup.invalid/audio-$requestNumber"],"codecs":"mp4a.40.2"}]}}}"""
        }
        else -> error("Unexpected request path: ${request.url.encodedPath}")
      }
      Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .body(body.toResponseBody()).build()
    }.build()
    try {
      val api = BiliApiClient(client, Json)
      val repository = PlaybackRepository(api, WbiKeyRepository(api, WbiKeyStore(preferences.dataStore)),
        WbiSigner(), SessionStore(preferences.dataStore), CodecCapabilityProbe(),
        PlaybackProgressStore(InstrumentationRegistry.getInstrumentation().targetContext))
      val holder = PlayerLoadStateHolder(PlaybackRequest("BVfirst", 11, "First", forceStartPosition = true), repository)
      suspend fun load() = holder.load(PlaybackCodecPreference.H264, PlaybackQualityPreference.Q1080, "Missing CID", "Empty tracks")
      fun parserError(message: String) = PlaybackException(
        "Source error",
        ParserException.createForMalformedContainer(message, null),
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
      )

      assertEquals("https://primary.invalid/video-1", load()?.info?.videoTracks?.single()?.baseUrl)
      holder.failPlayback("格式错误", 5_000L, parserError("Not an NAL length"))
      assertTrue(holder.viewState.screenState is PlayerScreenState.Failed)
      assertEquals(1, playRequests)
      holder.retry()
      assertEquals("https://primary.invalid/video-2", load()?.info?.videoTracks?.single()?.baseUrl)

      holder.startPlaybackRequest(PlaybackRequest("BVsecond", 22, "Second", forceStartPosition = true), clearMetadata = true)
      assertEquals("https://primary.invalid/video-3", load()?.info?.videoTracks?.single()?.baseUrl)
      holder.failPlayback("格式错误", 6_000L, parserError("Invalid NAL length"))
      assertEquals("https://backup.invalid/video-4", load()?.info?.videoTracks?.single()?.baseUrl)

      holder.selectQuality(PlaybackQuality(64, "720P"), 7_000L)
      assertEquals("https://primary.invalid/video-5", load()?.info?.videoTracks?.single()?.baseUrl)
      holder.failPlayback(
        "格式错误",
        7_000L,
        PlaybackException("Source error", IOException("network"), PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED),
      )
      // Network failures also reload once automatically, backup mirror first.
      assertSame(PlayerScreenState.Loading, holder.viewState.screenState)
      assertEquals("https://backup.invalid/video-6", load()?.info?.videoTracks?.single()?.baseUrl)
      holder.failPlayback("解析失败", 7_500L, parserError("Invalid NAL length"))
      assertTrue(holder.viewState.screenState is PlayerScreenState.Failed)
      assertEquals(6, playRequests)
    } finally {
      client.dispatcher.executorService.shutdown()
    }
  }
}
