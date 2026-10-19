package com.kirin.bilitv.ui.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class BiliSizingGridTest {
  @Test
  fun videoGridColumnsFitNarrowPersonalPane() {
    assertEquals(2, BiliSizing.videoGridColumnsForWidth(400.dp))
    assertEquals(3, BiliSizing.videoGridColumnsForWidth(600.dp))
    assertEquals(3, BiliSizing.videoGridColumnsForWidth(800.dp))
  }
}
