package com.kirin.bilitv.core.home

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.media.tv.TvContract
import android.net.Uri
import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.kirin.bilitv.R
import com.kirin.bilitv.core.image.BiliImageSizing
import com.kirin.bilitv.core.image.biliCdnResizedImageUrl
import com.kirin.bilitv.core.model.HomeSection
import com.kirin.bilitv.core.model.VideoSummary
import com.kirin.bilitv.core.network.VideoRepository
import com.kirin.bilitv.core.storage.biliDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class HomeChannelKind(
  val key: String,
  @StringRes val titleRes: Int,
) {
  Recommend("recommend", R.string.home_channel_recommend),
  Popular("popular", R.string.home_channel_popular),
  Weekly("weekly", R.string.home_channel_weekly),
}

data class HomeChannelState(
  val kind: HomeChannelKind,
  val id: Long,
  val browsable: Boolean,
)

class HomeChannels(
  context: Context,
  private val videoRepository: VideoRepository,
) {
  private val appContext = context.applicationContext
  private val resolver = appContext.contentResolver
  private val mutex = Mutex()

  @get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.O)
  val isSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
      appContext.packageManager.resolveContentProvider(TvContract.AUTHORITY, 0) != null

  suspend fun channels(): List<HomeChannelState> = withContext(Dispatchers.IO) {
    if (!isSupported) return@withContext emptyList()
    mutex.withLock {
      val rows = queryChannels().associateBy(ChannelRow::providerId)
      HomeChannelKind.entries.mapNotNull { kind ->
        rows[channelProviderId(kind)]?.let { row ->
          HomeChannelState(kind, row.id, row.browsable)
        }
      }
    }
  }

  suspend fun refresh(): Unit = withContext(Dispatchers.IO) {
    if (!isSupported) return@withContext
    val kinds = mutex.withLock {
      val existing = queryChannels().associateBy(ChannelRow::providerId)
      HomeChannelKind.entries.filter { existing[channelProviderId(it)]?.browsable != false }
    }
    var failure: Exception? = null
    kinds.forEach { kind ->
      try {
        // Network work must not delay the system's program-dismissal broadcast.
        val videos = fetchVideos(kind)
        mutex.withLock {
          val current = queryChannels().firstOrNull { it.providerId == channelProviderId(kind) }
          if (current?.browsable == false) return@withLock
          val id = ensureChannel(kind)
          publishChannelPrograms(kind, id, videos, dismissedProgramKeys())
          if (current == null && kind == HomeChannelKind.Recommend && videos.isNotEmpty()) {
            TvContract.requestChannelBrowsable(appContext, id)
          }
        }
      } catch (error: CancellationException) {
        throw error
      } catch (error: Exception) {
        if (failure == null) failure = error
      }
    }
    failure?.let { throw it }
  }

  suspend fun refreshChannel(kind: HomeChannelKind): Long = withContext(Dispatchers.IO) {
    if (!isSupported) return@withContext 0L

    val videos = fetchVideos(kind)
    mutex.withLock {
      val channel = ensureChannel(kind)
      publishChannelPrograms(
        kind = kind,
        channelId = channel,
        videos = videos,
        dismissed = dismissedProgramKeys(),
      )
      channel
    }
  }

  suspend fun dismissProgram(id: Long): Unit = withContext(Dispatchers.IO) {
    if (!isSupported || id <= 0L) return@withContext
    mutex.withLock {
      val program = queryPrograms().firstOrNull { row -> row.id == id } ?: return@withLock
      val kind = queryChannels().firstOrNull { row -> row.id == program.channelId }
        ?.let { channel ->
          HomeChannelKind.entries.firstOrNull { candidate ->
            channel.providerId == channelProviderId(candidate)
          }
        }
        ?: return@withLock
      // The exported receiver can only remove a row disabled by TvProvider.
      if (program.browsable || program.bvid.isBlank()) return@withLock

      appContext.biliDataStore.edit { preferences ->
        preferences[DismissedPrograms] =
          preferences[DismissedPrograms].orEmpty() + dismissedKey(kind, program.bvid)
      }
      resolver.delete(
        ContentUris.withAppendedId(TvContract.PreviewPrograms.CONTENT_URI, id),
        null,
        null,
      )
    }
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private fun publishChannelPrograms(
    kind: HomeChannelKind,
    channelId: Long,
    videos: List<VideoSummary>,
    dismissed: Set<String>,
  ) {
    val filteredVideos = videos
      .distinctBy(VideoSummary::bvid)
      .filter { video -> video.bvid.isNotBlank() }
      .filter { video -> dismissedKey(kind, video.bvid) !in dismissed }
      .take(MaxPrograms)
    val existing = queryPrograms().filter { it.channelId == channelId }.associateBy(ProgramRow::bvid)
    val retained = filteredVideos.map(VideoSummary::bvid).toSet()

    filteredVideos.forEachIndexed { index, video ->
      val values = programValues(kind, channelId, video, index, filteredVideos.size)
      val row = existing[video.bvid]
      if (row == null) {
        resolver.insert(TvContract.PreviewPrograms.CONTENT_URI, values)
          ?: error("Unable to insert home channel program ${video.bvid}")
      } else {
        resolver.update(
          ContentUris.withAppendedId(TvContract.PreviewPrograms.CONTENT_URI, row.id),
          values,
          null,
          null,
        )
      }
    }
    existing.values
      .filter { row -> row.bvid !in retained }
      .forEach { row ->
        resolver.delete(ContentUris.withAppendedId(TvContract.PreviewPrograms.CONTENT_URI, row.id), null, null)
      }
  }

  private suspend fun fetchVideos(kind: HomeChannelKind): List<VideoSummary> {
    return when (kind) {
      HomeChannelKind.Recommend -> videoRepository.getRecommendVideos()
      HomeChannelKind.Popular -> videoRepository.getHomeSectionVideos(HomeSection.Popular)
      HomeChannelKind.Weekly -> videoRepository.getWeeklyVideos().second
    }
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private fun ensureChannel(kind: HomeChannelKind): Long {
    val values = channelValues(kind)
    val existing = queryChannels().firstOrNull { row -> row.providerId == channelProviderId(kind) }
    if (existing != null) {
      resolver.update(ContentUris.withAppendedId(TvContract.Channels.CONTENT_URI, existing.id), values, null, null)
      return existing.id
    }

    val uri = resolver.insert(TvContract.Channels.CONTENT_URI, values)
      ?: error("Unable to insert home channel ${kind.key}")
    val id = ContentUris.parseId(uri)
    writeChannelLogo(id)
    return id
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private fun channelValues(kind: HomeChannelKind): ContentValues {
    return ContentValues().apply {
      put(TvContract.Channels.COLUMN_TYPE, TvContract.Channels.TYPE_PREVIEW)
      put(TvContract.Channels.COLUMN_DISPLAY_NAME, appContext.getString(kind.titleRes))
      put(TvContract.Channels.COLUMN_INTERNAL_PROVIDER_ID, channelProviderId(kind))
      put(TvContract.Channels.COLUMN_APP_LINK_INTENT_URI, intentUri(kind))
    }
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private fun programValues(
    kind: HomeChannelKind,
    channelId: Long,
    video: VideoSummary,
    index: Int,
    size: Int,
  ): ContentValues {
    return ContentValues().apply {
      put(TvContract.PreviewPrograms.COLUMN_CHANNEL_ID, channelId)
      put(TvContract.PreviewPrograms.COLUMN_TYPE, TvContract.PreviewPrograms.TYPE_CLIP)
      put(TvContract.PreviewPrograms.COLUMN_TITLE, video.title)
      put(TvContract.PreviewPrograms.COLUMN_SHORT_DESCRIPTION, video.ownerName)
      put(TvContract.PreviewPrograms.COLUMN_DURATION_MILLIS, video.duration.coerceAtLeast(0).toLong() * 1_000L)
      put(TvContract.PreviewPrograms.COLUMN_POSTER_ART_ASPECT_RATIO, TvContract.PreviewPrograms.ASPECT_RATIO_16_9)
      put(TvContract.PreviewPrograms.COLUMN_INTERNAL_PROVIDER_ID, video.bvid)
      put(TvContract.PreviewPrograms.COLUMN_CONTENT_ID, video.bvid)
      put(TvContract.PreviewPrograms.COLUMN_WEIGHT, size - index)
      put(TvContract.PreviewPrograms.COLUMN_INTENT_URI, intentUri(kind, video.bvid))
      validHttpUri(
        video.pic.biliCdnResizedImageUrl(
          BiliImageSizing.StandardVideoThumbnailWidthPx,
          BiliImageSizing.StandardVideoThumbnailHeightPx,
        ),
      )?.let { poster -> put(TvContract.PreviewPrograms.COLUMN_POSTER_ART_URI, poster) }
    }
  }

  private fun writeChannelLogo(id: Long) {
    val size = (ChannelLogoDp * appContext.resources.displayMetrics.density)
      .roundToInt()
      .coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    try {
      Canvas(bitmap).apply {
        drawColor(Color.WHITE)
        val drawable = requireNotNull(appContext.getDrawable(R.mipmap.ic_launcher))
        drawable.setBounds(0, 0, width, height)
        drawable.draw(this)
      }
      resolver.openOutputStream(TvContract.buildChannelLogoUri(id))?.use { output ->
        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
      } ?: error("Unable to open logo for home channel $id")
    } finally {
      bitmap.recycle()
    }
  }

  private fun intentUri(kind: HomeChannelKind, bvid: String? = null): String {
    return HomeChannelLink(kind, bvid).toIntent(appContext).toUri(Intent.URI_INTENT_SCHEME)
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private fun queryChannels(): List<ChannelRow> {
    val rows = mutableListOf<ChannelRow>()
    resolver.query(
      TvContract.Channels.CONTENT_URI,
      arrayOf(
        TvContract.BaseTvColumns._ID,
        TvContract.Channels.COLUMN_INTERNAL_PROVIDER_ID,
        TvContract.Channels.COLUMN_BROWSABLE,
      ),
      null,
      null,
      null,
    )?.use { cursor ->
      val idIndex = cursor.getColumnIndexOrThrow(TvContract.BaseTvColumns._ID)
      val providerIdIndex = cursor.getColumnIndexOrThrow(TvContract.Channels.COLUMN_INTERNAL_PROVIDER_ID)
      val browsableIndex = cursor.getColumnIndexOrThrow(TvContract.Channels.COLUMN_BROWSABLE)
      while (cursor.moveToNext()) {
        rows += ChannelRow(
          id = cursor.getLong(idIndex),
          providerId = cursor.getString(providerIdIndex).orEmpty(),
          browsable = cursor.getInt(browsableIndex) != 0,
        )
      }
    }
    return rows
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private fun queryPrograms(): List<ProgramRow> {
    val rows = mutableListOf<ProgramRow>()
    resolver.query(
      TvContract.PreviewPrograms.CONTENT_URI,
      arrayOf(
        TvContract.BaseTvColumns._ID,
        TvContract.PreviewPrograms.COLUMN_CHANNEL_ID,
        TvContract.PreviewPrograms.COLUMN_INTERNAL_PROVIDER_ID,
        TvContract.PreviewPrograms.COLUMN_BROWSABLE,
      ),
      null,
      null,
      null,
    )?.use { cursor ->
      val idIndex = cursor.getColumnIndexOrThrow(TvContract.BaseTvColumns._ID)
      val channelIdIndex = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_CHANNEL_ID)
      val providerIdIndex = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_INTERNAL_PROVIDER_ID)
      val browsableIndex = cursor.getColumnIndexOrThrow(TvContract.PreviewPrograms.COLUMN_BROWSABLE)
      while (cursor.moveToNext()) {
        rows += ProgramRow(
          id = cursor.getLong(idIndex),
          channelId = cursor.getLong(channelIdIndex),
          bvid = cursor.getString(providerIdIndex).orEmpty(),
          browsable = cursor.getInt(browsableIndex) != 0,
        )
      }
    }
    return rows
  }

  private suspend fun dismissedProgramKeys(): Set<String> {
    return appContext.biliDataStore.data.first()[DismissedPrograms].orEmpty()
  }

  private data class ChannelRow(
    val id: Long,
    val providerId: String,
    val browsable: Boolean,
  )

  private data class ProgramRow(
    val id: Long,
    val channelId: Long,
    val bvid: String,
    val browsable: Boolean,
  )

  private companion object {
    val DismissedPrograms = stringSetPreferencesKey("home_channel_dismissed_programs")
    const val MaxPrograms = 20
    const val ChannelLogoDp = 80f

    fun channelProviderId(kind: HomeChannelKind): String = "bilitv.home.channel.${kind.key}"

    fun dismissedKey(kind: HomeChannelKind, bvid: String): String = "${kind.key}:$bvid"

    fun validHttpUri(value: String): String? {
      val trimmed = value.trim()
      val uri = trimmed.takeIf(String::isNotBlank)?.let(Uri::parse) ?: return null
      return trimmed.takeIf { uri.scheme == "http" || uri.scheme == "https" }
    }
  }
}
