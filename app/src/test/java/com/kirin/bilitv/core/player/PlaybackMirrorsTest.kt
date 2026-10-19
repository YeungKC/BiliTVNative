package com.kirin.bilitv.core.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.URI

class PlaybackMirrorsTest {
  private val cos = "https://upos-sz-mirrorcosov.bilivideo.com/upgcxcode/55/00/1/1-1-30080.m4s?e=ig8&deadline=1&os=cosovbv&upsig=abc"
  private val akam = "https://upos-hz-mirrorakam.akamaized.net/upgcxcode/55/00/1/1-1-30080.m4s?e=ig8&deadline=1&os=akam&upsig=def"

  private fun track(vararg urls: String) = PlaybackTrack(
    id = 80, baseUrl = urls.first(), backupUrls = urls.drop(1), bandwidth = 2_000_000, codecs = "avc1",
    width = 1920, height = 1080, mimeType = "video/mp4", segmentBase = PlaybackSegmentBase("0-1", "2-3"),
  )

  private fun hosts(track: PlaybackTrack) = (listOf(track.baseUrl) + track.backupUrls).map { URI(it).host }

  @Test fun mirrorRewriteKeepsPathAndSignedQuery() {
    assertEquals(
      "https://upos-sz-mirrorali.bilivideo.com/upgcxcode/55/00/1/1-1-30080.m4s?e=ig8&deadline=1&os=cosovbv&upsig=abc",
      cos.withMirrorHost("upos-sz-mirrorali.bilivideo.com"),
    )
    assertNull("https://xy1x2x3x4xy.mcdn.bilivideo.cn:4483/v1/resource/x.m4s?a=1".withMirrorHost("upos-sz-mirrorali.bilivideo.com"))
  }

  @Test fun unmeasuredHostsKeepPlayurlOrderThenMirrors() {
    val arranged = PlaybackHostRanking().arrange(track(akam, cos))
    assertEquals(listOf("upos-hz-mirrorakam.akamaized.net", "upos-sz-mirrorcosov.bilivideo.com"), hosts(arranged).take(2))
    assertEquals(UposMirrorHosts.size, hosts(arranged).size)
  }

  @Test fun fastHostLeadsAndTooSlowHostFallsBehindUnmeasured() {
    val ranking = PlaybackHostRanking()
    ranking.recordLoad("upos-sz-mirrorcosov.bilivideo.com", 1_500_000, 200) // 60 Mbps
    ranking.recordLoad("upos-hz-mirrorakam.akamaized.net", 1_500_000, 20_000) // 0.6 Mbps, below 2x of 2 Mbps
    val order = hosts(ranking.arrange(track(akam, cos)))
    assertEquals("upos-sz-mirrorcosov.bilivideo.com", order.first())
    assertEquals("upos-hz-mirrorakam.akamaized.net", order.last())
  }

  @Test fun restoredSpeedsRankHostsButNeverOverrideThisSession() {
    val ranking = PlaybackHostRanking()
    ranking.recordLoad("upos-sz-mirrorcosov.bilivideo.com", 1_500_000, 20_000)
    ranking.restore(mapOf("upos-sz-mirrorcosov.bilivideo.com" to 99_000.0, "upos-hz-mirrorakam.akamaized.net" to 40_000.0))
    assertEquals(600.0, ranking.snapshot().getValue("upos-sz-mirrorcosov.bilivideo.com"), 0.1)
    assertEquals("upos-hz-mirrorakam.akamaized.net", hosts(ranking.arrange(track(cos, akam))).first())
  }
}
