package com.kirin.bilitv.core.network

import com.kirin.bilitv.core.player.PlaybackEpisode
import com.kirin.bilitv.core.player.PlaybackRequest
import com.kirin.bilitv.core.player.withEpisode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

class SearchResultsTest {
  @Test fun comprehensiveSearchPreservesTypesAndIgnoresUnknownSections() {
    val result = parseSearchResults(Json.parseToJsonElement("""{"result":[
      {"result_type":"video","data":[{"bvid":"BVtest","title":"<em>Cat</em>","pic":"//example.com/v.jpg"}]},
      {"result_type":"media_bangumi","data":[{"season_id":11,"title":"Anime","cover":"//example.com/a.jpg"}]},
      {"result_type":"media_ft","data":[{"season_id":12,"title":"Movie","cover":"//example.com/m.jpg"}]},
      {"result_type":"bili_user","data":[{"mid":13,"uname":"User","upic":"//example.com/u.jpg"},{"mid":0}]},
      {"result_type":"future_type","data":[{}]}
    ]}""").jsonObject)
    assertEquals("Cat", result.videos.single().title)
    assertEquals(11L, result.bangumi.single().seasonId)
    assertEquals(12L, result.movies.single().seasonId)
    assertEquals("https://example.com/u.jpg", result.users.single().face)
    assertFalse(result.isEmpty)
  }

  @Test fun episodeSelectionUpdatesPgcIdentityAndResetsPosition() {
    val request = PlaybackRequest("BVold", 1, "Old", startPositionMs = 50_000, aid = 2, episodeId = 3)
    val next = request.withEpisode(PlaybackEpisode(10, 2, "Episode 2", 60, "BVnew", 20, 30))
    assertEquals("BVnew", next.bvid)
    assertEquals(20L, next.aid)
    assertEquals(30L, next.episodeId)
    assertEquals(10L, next.cid)
    assertEquals(0L, next.startPositionMs)
    assertTrue(next.forceStartPosition)
    val ugc = request.copy(episodeId = 0).withEpisode(PlaybackEpisode(11, 2, "Part 2", 60))
    assertEquals("BVold", ugc.bvid)
    assertEquals(0L, ugc.episodeId)
  }
}
