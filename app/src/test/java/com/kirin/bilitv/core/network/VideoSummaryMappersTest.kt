package com.kirin.bilitv.core.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoSummaryMappersTest {
  @Test
  fun stripsSearchHighlightAndDecodesEntities() {
    assertEquals(
      "懒人宝宝轴&装备 <推荐> 'x'",
      VideoSummaryMappers.stripHtmlTags("<em class=\"keyword\">懒人</em>宝宝轴&amp;装备 &lt;推荐&gt; &#39;x&#x27;"),
    )
    assertEquals("A & B &unknown;", VideoSummaryMappers.stripHtmlTags("A &amp; B &unknown;"))
  }

  @Test
  fun mapsBangumiRedirectArchiveToEpisode() {
    val archive = Json.parseToJsonElement(
      """{"bvid":"BV1Nep465Eao","title":"t","pic":"","redirect_url":"https://www.bilibili.com/bangumi/play/ep5137681"}""",
    ).jsonObject

    assertEquals(5137681L, VideoSummaryMappers.fromArchive(archive).episodeId)
    assertEquals(0L, VideoSummaryMappers.episodeIdFromRedirect("https://www.bilibili.com/video/BV1xx"))
  }

  @Test
  fun mapsFavoriteMediaWithBvIdAndNestedStats() {
    val media = Json.parseToJsonElement(
      """
      {
        "bv_id": "BV1FAVORITE",
        "title": "收藏视频",
        "cover": "//example.com/cover.jpg",
        "duration": 125,
        "pubtime": 1700000000,
        "upper": {
          "mid": 42,
          "name": "UP 主",
          "face": "//example.com/face.jpg"
        },
        "cnt_info": {
          "play": 12345,
          "danmaku": 678
        }
      }
      """.trimIndent(),
    ).jsonObject

    val video = VideoSummaryMappers.fromFavoriteMedia(media)

    assertEquals("BV1FAVORITE", video.bvid)
    assertEquals("https://example.com/cover.jpg", video.pic)
    assertEquals("UP 主", video.ownerName)
    assertEquals(42L, video.ownerMid)
    assertEquals(12345, video.view)
    assertEquals(678, video.danmaku)
    assertEquals(125, video.duration)
    assertEquals(1700000000L, video.pubdate)
  }
}
