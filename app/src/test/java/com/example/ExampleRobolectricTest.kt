package com.example

import android.content.Context
import android.graphics.Typeface
import androidx.test.core.app.ApplicationProvider
import com.example.garden.GardenEngine
import com.example.garden.MotionPreset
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
}
