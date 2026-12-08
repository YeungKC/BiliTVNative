package com.kirin.bilitv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class VideoRotationTransformTest {
  @Test
  fun landscapeVideoRotated90FitsHeightWithoutDistortion() {
    val transform = computeVideoRotationTransform(
      viewWidth = 1920,
      viewHeight = 1080,
      videoWidth = 1920,
      videoHeight = 1080,
      rotationDegrees = 90,
    )
    assertNotNull(transform)
    transform!!
    assertEquals(90, transform.rotationDegrees)
    // After 90-degree rotation: displayed height = viewW * scaleX = 1080, displayed width = viewH * scaleY = 607.5.
    assertEquals(1080f, 1920f * transform.scaleX, 0.01f)
    assertEquals(607.5f, 1080f * transform.scaleY, 0.01f)
  }

  @Test
  fun portraitVideoRotated90FillsLandscapeScreen() {
    val transform = computeVideoRotationTransform(
      viewWidth = 1920,
      viewHeight = 1080,
      videoWidth = 1080,
      videoHeight = 1920,
      rotationDegrees = 90,
    )
    assertNotNull(transform)
    transform!!
    assertEquals(90, transform.rotationDegrees)
    // After 90-degree rotation: displayed height = 1080, displayed width = 1920.
    assertEquals(1080f, 1920f * transform.scaleX, 0.01f)
    assertEquals(1920f, 1080f * transform.scaleY, 0.01f)
  }

  @Test
  fun landscapeVideoRotated180PreservesFullScreenFit() {
    val transform = computeVideoRotationTransform(
      viewWidth = 1920,
      viewHeight = 1080,
      videoWidth = 1920,
      videoHeight = 1080,
      rotationDegrees = 180,
    )
    assertNotNull(transform)
    transform!!
    assertEquals(180, transform.rotationDegrees)
    assertEquals(1f, transform.scaleX, 0.001f)
    assertEquals(1f, transform.scaleY, 0.001f)
  }

  @Test
  fun portraitVideoRotated270FillsLandscapeScreenAndRespectsPixelAspectRatio() {
    val transform = computeVideoRotationTransform(
      viewWidth = 1920,
      viewHeight = 1080,
      videoWidth = 540,
      videoHeight = 1920,
      pixelWidthHeightRatio = 2f,
      rotationDegrees = -90,
    )
    assertNotNull(transform)
    transform!!
    assertEquals(270, transform.rotationDegrees)
    assertEquals(1080f, 1920f * transform.scaleX, 0.01f)
    assertEquals(1920f, 1080f * transform.scaleY, 0.01f)
  }

  @Test
  fun invalidDimensionsReturnNull() {
    assertNull(computeVideoRotationTransform(0, 1080, 1920, 1080, rotationDegrees = 90))
    assertNull(computeVideoRotationTransform(1920, 1080, 0, 1080, rotationDegrees = 90))
    assertNull(computeVideoRotationTransform(1920, 1080, 1920, 0, rotationDegrees = 90))
  }
}
