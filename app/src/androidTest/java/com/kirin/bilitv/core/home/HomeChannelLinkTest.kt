package com.kirin.bilitv.core.home

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeChannelLinkTest {
  @Test
  fun parsesChannelAndVideoLinks() {
    assertEquals(
      HomeChannelLink(HomeChannelKind.Recommend),
      parseHomeChannelLink(Uri.parse("bilitv://home/recommend")),
    )
    assertEquals(
      HomeChannelLink(HomeChannelKind.Popular, "BV1Abc234567"),
      parseHomeChannelLink(Uri.parse("bilitv://home/popular?bvid=BV1Abc234567")),
    )
    assertEquals(
      Uri.parse("bilitv://home/weekly?bvid=BV1Abc234567"),
      HomeChannelLink(HomeChannelKind.Weekly, "BV1Abc234567").toUri(),
    )
  }

  @Test
  fun rejectsInvalidOrExtraParts() {
    listOf(
      "https://home/recommend",
      "bilitv://other/recommend",
      "bilitv://home/recommend/extra",
      "bilitv://home/recommend/",
      "bilitv://home/recommend?bvid=BV1short",
      "bilitv://home/recommend?bvid=BV1Abc234567&extra=1",
      "bilitv://home/recommend?bvid=BV1Abc234567&bvid=BV1Abc234567",
      "bilitv://home/recommend?bvid=BV1Abc234567&",
      "bilitv://home/recommend?%62vid=BV1Abc234567",
      "bilitv://home/recommend?",
      "bilitv://home/unknown",
    ).forEach { rawUri ->
      assertNull(rawUri, parseHomeChannelLink(Uri.parse(rawUri)))
    }
  }
}
