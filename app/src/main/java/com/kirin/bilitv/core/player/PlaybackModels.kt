package com.kirin.bilitv.core.player

data class PlaybackRequest(
  val bvid: String,
  val cid: Long,
  val title: String,
  val startPositionMs: Long = 0L,
  val aid: Long = 0L,
  val ownerName: String = "",
  val ownerFace: String = "",
  val ownerMid: Long = 0L,
  val viewCount: Int = 0,
  val danmakuCount: Int = 0,
  val pubdate: Long = 0L,
  val preferredQualityId: Int? = null,
  val forceStartPosition: Boolean = false,
  val historyPage: Int = 0,
  val advanceToNextHistoryEpisode: Boolean = false,
  val episodeId: Long = 0L,
  val seasonId: Long = 0L,
) : java.io.Serializable

data class PlaybackInfo(
  val bvid: String,
  val cid: Long,
  val title: String,
  val durationMs: Long,
  val qualities: List<PlaybackQuality>,
  val selectedQuality: PlaybackQuality,
  val videoTracks: List<PlaybackTrack>,
  val audioTracks: List<PlaybackTrack>,
  val headers: BiliPlaybackHeaders,
)

data class PlaybackQuality(
  val id: Int,
  val description: String,
)

data class PlaybackVideoMetadata(
  val aid: Long,
  val bvid: String,
  val cid: Long,
  val title: String,
  val ownerName: String,
  val ownerFace: String,
  val ownerMid: Long,
  val viewCount: Int,
  val danmakuCount: Int,
  val pubdate: Long,
  val pages: List<PlaybackEpisode>,
  val description: String = "",
  val coverUrl: String = "",
  val likeCount: Int = 0,
  val coinCount: Int = 0,
  val favoriteCount: Int = 0,
  val followerCount: Int? = null,
  val durationSeconds: Int = 0,
  val collection: List<com.kirin.bilitv.core.model.VideoSummary> = emptyList(),
)

data class PlaybackEpisode(
  val cid: Long,
  val page: Int,
  val title: String,
  val durationSeconds: Int,
  val bvid: String = "",
  val aid: Long = 0L,
  val episodeId: Long = 0L,
  /** Still for the episode card: the page's first frame, or the episode cover for bangumi. */
  val cover: String = "",
)

data class PlaybackTrack(
  val id: Int,
  val baseUrl: String,
  val backupUrls: List<String>,
  val bandwidth: Int,
  val codecs: String,
  val width: Int,
  val height: Int,
  val mimeType: String,
  val segmentBase: PlaybackSegmentBase,
) {
  val isH264: Boolean
    get() = codecs.contains("avc", ignoreCase = true)

  val isH265: Boolean
    get() = codecs.contains("hev", ignoreCase = true) || codecs.contains("hvc", ignoreCase = true)

  val isAv1: Boolean
    get() = codecs.contains("av01", ignoreCase = true)
}

// ponytail: cap the signed URL list at eight; add probing only if TV measurements justify it.
internal fun PlaybackTrack.manifestBaseUrls(): List<String> =
  (listOf(baseUrl) + backupUrls)
    .filter(String::isNotBlank)
    .distinct()
    .take(8)

data class PlaybackSegmentBase(
  val initializationRange: String,
  val indexRange: String,
)

fun PlaybackRequest.withEpisode(episode: PlaybackEpisode): PlaybackRequest = copy(
  bvid = episode.bvid.ifBlank { bvid },
  aid = episode.aid.takeIf { it > 0 } ?: aid,
  cid = episode.cid,
  episodeId = episode.episodeId,
  title = if (episode.episodeId > 0) episode.title else title,
  startPositionMs = 0L,
  forceStartPosition = true,
  historyPage = episode.page,
  advanceToNextHistoryEpisode = false,
)

/** Episode as a video card: its first frame (or the video cover) with a "P1"-style meta line. */
fun PlaybackEpisode.toCardSummary(
  fallbackBvid: String,
  fallbackTitle: String,
  fallbackPic: String,
  pageLabel: String,
  badge: String,
): com.kirin.bilitv.core.model.VideoSummary = com.kirin.bilitv.core.model.VideoSummary(
  bvid = bvid.ifBlank { fallbackBvid },
  title = title.ifBlank { fallbackTitle },
  pic = cover.ifBlank { fallbackPic },
  ownerName = pageLabel.format(page),
  ownerFace = "", ownerMid = 0, view = 0, danmaku = 0,
  duration = durationSeconds, pubdate = 0, badge = badge, cid = cid,
)
