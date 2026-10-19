package com.kirin.bilitv.core.home

import android.content.ContentResolver
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.tv.TvContract
import androidx.test.platform.app.InstrumentationRegistry
import com.kirin.bilitv.BiliTvApplication
import com.kirin.bilitv.core.network.BiliApiClient
import com.kirin.bilitv.core.network.VideoRepository
import java.io.IOException
import okhttp3.OkHttpClient
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class HomeChannelsTest {
  @Test
  fun refreshPublishesStableChannelsAndPrograms() = runBlocking {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val homeChannels = (context.applicationContext as BiliTvApplication).appContainer.homeChannels
    assumeTrue("TvProvider is unavailable", homeChannels.isSupported)

    HomeChannelKind.entries.forEach { kind ->
      assertTrue(homeChannels.refreshChannel(kind) > 0L)
    }
    val firstChannels = ownedChannels(context.contentResolver)

    HomeChannelKind.entries.forEach { kind ->
      val channel = firstChannels.single { it.providerId == providerId(kind) }
      assertChannel(context.contentResolver, kind, channel.id)
      assertPrograms(context.contentResolver, kind, channel.id)
    }

    // A second refresh must update the stable provider rows instead of
    // inserting another channel for the same internal provider id.
    HomeChannelKind.entries.forEach { kind ->
      assertEquals(firstChannels.single { it.providerId == providerId(kind) }.id, homeChannels.refreshChannel(kind))
    }
    val secondChannels = ownedChannels(context.contentResolver)
    HomeChannelKind.entries.forEach { kind ->
      val rows = secondChannels.filter { it.providerId == providerId(kind) }
      assertEquals("duplicate channel for ${kind.key}", 1, rows.size)
      assertEquals(firstChannels.single { it.providerId == providerId(kind) }.id, rows.single().id)
    }
  }

  @Test fun failedFetchPreservesPublishedPrograms(): Unit = runBlocking {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val container = (context.applicationContext as BiliTvApplication).appContainer
    assumeTrue(container.homeChannels.isSupported)
    container.homeChannels.refreshChannel(HomeChannelKind.Popular)
    fun programIds(): List<Long> = buildList {
      context.contentResolver.query(TvContract.PreviewPrograms.CONTENT_URI,
        arrayOf("_id"), null, null, null)!!.use { cursor ->
        while (cursor.moveToNext()) add(cursor.getLong(0))
      }
    }.sorted()
    val before = programIds()
    assertTrue(before.isNotEmpty())
    val client = OkHttpClient.Builder().addInterceptor { throw IOException("Test network failure") }.build()
    try {
      val repository = VideoRepository(BiliApiClient(client, container.json), container.wbiKeyRepository,
        container.wbiSigner, container.sessionStore)
      try {
        HomeChannels(context, repository).refreshChannel(HomeChannelKind.Popular)
        throw AssertionError("Expected the API failure")
      } catch (_: IOException) { }
      assertEquals(before, programIds())
    } finally {
      client.dispatcher.executorService.shutdown()
    }
  }

  private fun assertChannel(resolver: ContentResolver, kind: HomeChannelKind, id: Long) {
    resolver.query(
      TvContract.buildChannelUri(id),
      arrayOf(
        TvContract.Channels.COLUMN_DISPLAY_NAME,
        TvContract.Channels.COLUMN_APP_LINK_INTENT_URI,
      ),
      null,
      null,
      null,
    )!!.use { cursor ->
      assertTrue(cursor.moveToFirst())
      assertFalse(cursor.getString(0).isNullOrBlank())
      val intent = Intent.parseUri(cursor.getString(1), Intent.URI_INTENT_SCHEME)
      assertEquals("bilitv", intent.data?.scheme)
      assertEquals("/${kind.key}", intent.data?.path)
      assertEquals("home", intent.data?.host)
      assertTrue(intent.data?.getQueryParameter("bvid").isNullOrBlank())
    }

    val bitmap = resolver.openInputStream(TvContract.buildChannelLogoUri(id))!!.use { stream ->
      BitmapFactory.decodeStream(stream)
    }
    assertNotNull("missing logo for ${kind.key}", bitmap)
    assertTrue(bitmap!!.width > 0 && bitmap.height > 0)
    bitmap.recycle()
  }

  private fun assertPrograms(resolver: ContentResolver, kind: HomeChannelKind, channelId: Long) {
    val programs = mutableListOf<ProgramRow>()
    resolver.query(
      TvContract.PreviewPrograms.CONTENT_URI,
      arrayOf(
        TvContract.BaseTvColumns._ID,
        TvContract.PreviewPrograms.COLUMN_CHANNEL_ID,
        TvContract.PreviewPrograms.COLUMN_TYPE,
        TvContract.PreviewPrograms.COLUMN_TITLE,
        TvContract.PreviewPrograms.COLUMN_DURATION_MILLIS,
        TvContract.PreviewPrograms.COLUMN_POSTER_ART_ASPECT_RATIO,
        TvContract.PreviewPrograms.COLUMN_INTERNAL_PROVIDER_ID,
        TvContract.PreviewPrograms.COLUMN_INTENT_URI,
      ),
      null,
      null,
      null,
    )!!.use { cursor ->
      val id = cursor.getColumnIndexOrThrow(TvContract.BaseTvColumns._ID)
      val channel = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_CHANNEL_ID)
      val type = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_TYPE)
      val title = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_TITLE)
      val duration = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_DURATION_MILLIS)
      val aspect = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_POSTER_ART_ASPECT_RATIO)
      val providerId = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_INTERNAL_PROVIDER_ID)
      val intentUri = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_INTENT_URI)
      while (cursor.moveToNext()) {
        if (cursor.getLong(channel) == channelId) {
          programs += ProgramRow(
            id = cursor.getLong(id),
            type = cursor.getInt(type),
            title = cursor.getString(title),
            durationMillis = cursor.getLong(duration),
            aspectRatio = cursor.getInt(aspect),
            providerId = cursor.getString(providerId),
            intentUri = cursor.getString(intentUri),
          )
        }
      }
    }

    assertTrue("${kind.key} must publish 1 to 20 programs", programs.size in 1..20)
    assertEquals(programs.size, programs.map(ProgramRow::providerId).toSet().size)
    programs.forEach { program ->
      assertEquals(TvContract.PreviewPrograms.TYPE_CLIP, program.type)
      assertFalse(program.title.isNullOrBlank())
      assertTrue(program.durationMillis >= 0L)
      assertEquals(TvContract.PreviewPrograms.ASPECT_RATIO_16_9, program.aspectRatio)
      assertFalse(program.providerId.isNullOrBlank())
      val intent = Intent.parseUri(program.intentUri, Intent.URI_INTENT_SCHEME)
      assertEquals("bilitv", intent.data?.scheme)
      assertEquals("/${kind.key}", intent.data?.path)
      assertEquals("home", intent.data?.host)
      assertEquals(program.providerId, intent.data?.getQueryParameter("bvid"))
    }
  }

  private fun ownedChannels(resolver: ContentResolver): List<ChannelRow> {
    val rows = mutableListOf<ChannelRow>()
    resolver.query(
      TvContract.Channels.CONTENT_URI,
      arrayOf(TvContract.BaseTvColumns._ID, TvContract.Channels.COLUMN_INTERNAL_PROVIDER_ID),
      null,
      null,
      null,
    )!!.use { cursor ->
      val id = cursor.getColumnIndexOrThrow(TvContract.BaseTvColumns._ID)
      val providerId = cursor.getColumnIndexOrThrow(TvContract.Channels.COLUMN_INTERNAL_PROVIDER_ID)
      while (cursor.moveToNext()) {
        val value = cursor.getString(providerId).orEmpty()
        if (HomeChannelKind.entries.any { kind -> value == providerId(kind) }) {
          rows += ChannelRow(cursor.getLong(id), value)
        }
      }
    }
    return rows
  }

  private data class ChannelRow(val id: Long, val providerId: String)

  private data class ProgramRow(
    val id: Long,
    val type: Int,
    val title: String?,
    val durationMillis: Long,
    val aspectRatio: Int,
    val providerId: String?,
    val intentUri: String,
  )

  private companion object {
    fun providerId(kind: HomeChannelKind): String = "bilitv.home.channel.${kind.key}"
  }
}
