package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import androidx.test.core.app.ApplicationProvider
import com.example.garden.GardenEngine
import com.example.garden.GardenPalettes
import com.example.garden.GardenSettings
import com.example.garden.GardenVideoTimeline
import com.example.garden.MotionPreset
import com.example.garden.VideoAnimationMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `app name matches Text Studios`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Text Studios", appName)
  }

  @Test
  fun `typing space backspace and svg export work cleanly`() {
    val engine = GardenEngine(Typeface.SERIF)
    engine.onViewportSizeChanged(1080f, 1920f)
    "in bloom".forEach { engine.addChar(it) }
    assertEquals("in bloom", engine.liveText())

    val svg = engine.renderTypeSvg(engine.nowMs() + 1200.0)
    assertTrue(svg.startsWith("<svg "))
    assertTrue(svg.contains("<path "))

    engine.witherLast()
    assertEquals("in bloo", engine.liveText())

    engine.buildPoster("in bloom", MotionPreset.BREATHE, 7)
    val posterSvg = engine.renderPosterSvg(1000.0)
    assertTrue(posterSvg.contains("viewBox=\"0 0 1440 1080\""))
  }

  @Test
  fun `video timeline renders both writing and backspace animations cleanly`() {
    val writing = GardenVideoTimeline(
      rawText = "DXR bloom",
      mode = VideoAnimationMode.WRITING,
      seed = 7,
      palette = GardenPalettes.ALL[0],
      settings = GardenSettings(),
      typeface = Typeface.SERIF,
      width = 1280f,
      height = 720f,
    )
    assertTrue(writing.durationMs > 2000.0)
    val bmp720 = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
    val canvas720 = Canvas(bmp720)
    writing.drawFrame(canvas720, 0.0)
    writing.drawFrame(canvas720, writing.durationMs * 0.5)
    writing.drawFrame(canvas720, writing.durationMs)
    bmp720.recycle()

    val backspace = GardenVideoTimeline(
      rawText = "DXR bloom",
      mode = VideoAnimationMode.BACKSPACE,
      seed = 7,
      palette = GardenPalettes.ALL[1],
      settings = GardenSettings(),
      typeface = Typeface.SERIF,
      width = 1920f,
      height = 1080f,
    )
    assertTrue(backspace.durationMs > 2000.0)
    val bmp1080 = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888)
    val canvas1080 = Canvas(bmp1080)
    backspace.drawFrame(canvas1080, 0.0)
    backspace.drawFrame(canvas1080, backspace.durationMs * 0.6)
    backspace.drawFrame(canvas1080, backspace.durationMs)
    bmp1080.recycle()

    val fast = GardenVideoTimeline(
      rawText = "DXR bloom",
      mode = VideoAnimationMode.WRITING,
      seed = 7,
      palette = GardenPalettes.ALL[0],
      settings = GardenSettings(boil = true, recoil = 60f, density = 1.5f),
      typeface = Typeface.SERIF,
      width = 1280f,
      height = 720f,
      timingMode = com.example.garden.VideoTimingMode.SPEED,
      speedMultiplier = 2.0f,
    )
    assertEquals(writing.durationMs / 2.0, fast.durationMs, 1.0)

    val fixedLength = GardenVideoTimeline(
      rawText = "DXR bloom",
      mode = VideoAnimationMode.WRITING,
      seed = 7,
      palette = GardenPalettes.ALL[0],
      settings = GardenSettings(boil = true, recoil = 45f, density = 1.2f),
      typeface = Typeface.SERIF,
      width = 1280f,
      height = 720f,
      timingMode = com.example.garden.VideoTimingMode.LENGTH,
      targetLengthSec = 8.0f,
    )
    assertEquals(8000.0, fixedLength.durationMs, 0.1)
  }
}
