package com.example.garden

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

enum class VideoAnimationMode(val id: String, val label: String, val subtitle: String) {
  WRITING("writing", "Writing", "Appears character by character"),
  BACKSPACE("backspace", "Backspace", "Withers character by character"),
}

enum class VideoResolution(val label: String, val width: Int, val height: Int, val tag: String) {
  HD_720P("720p", 1280, 720, "720p"),
  FHD_1080P("1080p", 1920, 1080, "1080p"),
}

enum class VideoFrameRate(val fps: Int, val label: String) {
  FPS_30(30, "30 FPS"),
  FPS_60(60, "60 FPS"),
}

enum class VideoTimingMode(val id: String, val label: String) {
  SPEED("speed", "Speed"),
  LENGTH("length", "Video length"),
}

private class LayoutSnapshot(
  val fontSize: Float,
  val caretX: Float,
  val caretY: Float,
  val xs: FloatArray,
  val ys: FloatArray,
)

/**
 * Deterministic timeline that reuses the exact [GardenGrowth] and [GardenRenderer]
 * mechanics from live Type Mode (growth, weaving, bridge vines, space stem cut & recoil,
 * end-of-word rose burst, arrival sway, line boil, backspace wither, smooth layout
 * scaling/wrapping, and blinking caret) so the live preview and exported MP4 are identical.
 */
class GardenVideoTimeline(
  rawText: String,
  val mode: VideoAnimationMode,
  val seed: Int,
  val palette: GardenPalette,
  val settings: GardenSettings,
  val typeface: Typeface,
  val width: Float,
  val height: Float,
  val timingMode: VideoTimingMode = VideoTimingMode.SPEED,
  val speedMultiplier: Float = 1f,
  val targetLengthSec: Float = 5f,
) {
  companion object {
    private const val STEP_MS = 1000.0 / 60.0 // 60Hz layout physics simulation step
    private const val WRITING_LEAD_MS = 320.0
    private const val WRITING_HOLD_MS = 1650.0
    private const val BACKSPACE_HOLD_START_MS = 950.0
    private const val BACKSPACE_HOLD_END_MS = 700.0
  }

  private val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.typeface = this@GardenVideoTimeline.typeface
    isFakeBoldText = !this@GardenVideoTimeline.typeface.isBold
    textSize = 100f
  }
  private val widthCache = HashMap<Char, Float>()

  val cleanText: String = rawText.replace('\n', ' ').replace('\r', ' ').take(60)
  private val nodes: List<LetterNode>
  private val originalEndEls: List<List<BotanicalElement>?>
  private val birthTimes: DoubleArray
  private val cutTimes: Array<Double?>
  private val deadTimes: Array<Double?>
  private val uncutTimes: Array<Double?>

  private val snapshots: List<LayoutSnapshot>
  private val baseDurationMs: Double
  private val timeScale: Double
  val durationMs: Double

  private fun measureWidth(ch: Char): Float {
    widthCache[ch]?.let { return it }
    var w = measurePaint.measureText(ch.toString()) / 100f
    if (ch == ' ') w *= 1.4f
    widthCache[ch] = w
    return w
  }

  init {
    val text = cleanText.ifEmpty { "DXR" }
    val n = text.length
    val prng = GardenMath.rng(seed * 7919 + 17)

    val charStepMs = when {
      n <= 18 -> 145.0
      n <= 32 -> 120.0
      else -> 95.0
    }
    val backspaceStepMs = when {
      n <= 18 -> 165.0
      n <= 32 -> 130.0
      else -> 100.0
    }

    val list = ArrayList<LetterNode>(n)
    var prev: LetterNode? = null
    for (i in 0 until n) {
      val ch = text[i]
      if (ch == ' ') {
        val sp = LetterNode(ch = ' ', id = 5000 + i + 1)
        list.add(sp)
        prev = sp
      } else {
        val same = prev != null && prev.ch != ' '
        val node = LetterNode(
          ch = ch,
          id = 5000 + i + 1,
          ws = if (same) prev!!.ws else floor(prng() * 1e9f).toInt(),
          wi = if (same) prev!!.wi + 1 else 0,
          prev = if (same) prev else null,
        )
        GardenGrowth.gen(node, settings.density, ::measureWidth, prng)
        list.add(node)
        prev = node
      }
    }
    nodes = list

    birthTimes = DoubleArray(n)
    cutTimes = arrayOfNulls(n)
    deadTimes = arrayOfNulls(n)
    uncutTimes = arrayOfNulls(n)

    if (mode == VideoAnimationMode.WRITING) {
      for (i in 0 until n) {
        birthTimes[i] = WRITING_LEAD_MS + i * charStepMs
      }
      for (i in 0 until n) {
        val cur = nodes[i]
        val nx = nodes.getOrNull(i + 1)
        if (cur.ch != ' ' && nx != null && nx.ch == ' ') {
          val cutAt = birthTimes[i + 1]
          cutTimes[i] = cutAt
          GardenGrowth.genEnd(
            l = cur,
            relMs = max(30.0, cutAt - birthTimes[i]).toFloat(),
            density = settings.density,
            measureWidth = ::measureWidth,
            rand = prng,
          )
        }
      }
      baseDurationMs = WRITING_LEAD_MS + n * charStepMs + WRITING_HOLD_MS
    } else {
      // BACKSPACE mode: full garden already in bloom, then characters wither right-to-left
      for (i in 0 until n) {
        birthTimes[i] = -10_000.0
      }
      for (i in 0 until n) {
        val cur = nodes[i]
        val nx = nodes.getOrNull(i + 1)
        if (cur.ch != ' ' && nx != null && nx.ch == ' ') {
          cutTimes[i] = -9_500.0
          GardenGrowth.genEnd(
            l = cur,
            relMs = 500f,
            density = settings.density,
            measureWidth = ::measureWidth,
            rand = prng,
          )
        }
      }
      for (i in (n - 1) downTo 0) {
        val stepIdx = (n - 1) - i
        val dTime = BACKSPACE_HOLD_START_MS + stepIdx * backspaceStepMs
        deadTimes[i] = dTime
        // Match GardenEngine.witherLast(): deleting node i restores trailing tendril on node i - 1
        if (i - 1 >= 0 && nodes[i - 1].ch != ' ') {
          uncutTimes[i - 1] = dTime
        }
      }
      baseDurationMs = BACKSPACE_HOLD_START_MS + n * backspaceStepMs + BACKSPACE_HOLD_END_MS
    }

    when (timingMode) {
      VideoTimingMode.SPEED -> {
        val sp = speedMultiplier.coerceIn(0.4f, 3.0f).toDouble()
        timeScale = sp
        durationMs = baseDurationMs / sp
      }
      VideoTimingMode.LENGTH -> {
        val targetMs = targetLengthSec.coerceIn(1.5f, 20f).toDouble() * 1000.0
        durationMs = targetMs
        timeScale = baseDurationMs / targetMs
      }
    }

    originalEndEls = nodes.map { it.endEls }
    snapshots = simulateLayoutSnapshots()
  }

  private fun activeIndicesAt(timeMs: Double): List<Int> {
    val out = ArrayList<Int>(nodes.size)
    for (i in nodes.indices) {
      if (mode == VideoAnimationMode.WRITING) {
        if (timeMs >= birthTimes[i]) out.add(i)
      } else {
        val d = deadTimes[i]
        if (d == null || timeMs < d) out.add(i)
      }
    }
    return out
  }

  private fun simulateLayoutSnapshots(): List<LayoutSnapshot> {
    val totalSteps = (baseDurationMs / STEP_MS).toInt() + 2
    val out = ArrayList<LayoutSnapshot>(totalSteps)
    val n = nodes.size

    var wrapped = false
    var sd = 0f
    var cx = width * 0.5f
    var cy = height * 0.5f
    val xs = FloatArray(n)
    val ys = FloatArray(n)
    val initialized = BooleanArray(n)
    val k = (1.0 - exp(-STEP_MS / 80.0)).toFloat()

    for (step in 0 until totalSteps) {
      val t = step * STEP_MS
      val activeIdx = activeIndicesAt(t)
      val activeNodes = activeIdx.map { nodes[it] }
      val res = GardenGrowth.layoutCore(activeNodes, width, height, wrapped, ::measureWidth)
      wrapped = res.wrapped

      val st = res.fontSize
      val last = activeNodes.lastOrNull()
      val ctxTarget = if (last != null) last.tx + last.tw * 0.5f + 0.07f * st else width * 0.5f
      val ctyTarget = if (last != null) last.ty - 0.33f * st else height * 0.5f

      if (step == 0 || sd == 0f) {
        sd = st
        cx = ctxTarget
        cy = ctyTarget
        for (idx in activeIdx) {
          xs[idx] = nodes[idx].tx
          ys[idx] = nodes[idx].ty
          initialized[idx] = true
        }
      } else {
        sd += (st - sd) * k
        cx += (ctxTarget - cx) * k
        cy += (ctyTarget - cy) * k
        for (idx in activeIdx) {
          val node = nodes[idx]
          if (!initialized[idx]) {
            xs[idx] = node.tx
            ys[idx] = node.ty
            initialized[idx] = true
          } else {
            xs[idx] += (node.tx - xs[idx]) * k
            ys[idx] += (node.ty - ys[idx]) * k
          }
        }
      }

      out.add(
        LayoutSnapshot(
          fontSize = sd,
          caretX = cx,
          caretY = cy,
          xs = xs.copyOf(),
          ys = ys.copyOf(),
        ),
      )
    }
    return out
  }

  fun drawFrame(canvas: Canvas, rawTimeMs: Double) {
    val t = (rawTimeMs.coerceIn(0.0, durationMs) * timeScale).coerceIn(0.0, baseDurationMs)
    val exactStep = t / STEP_MS
    val s0Idx = floor(exactStep).toInt().coerceIn(0, snapshots.lastIndex)
    val s1Idx = min(snapshots.lastIndex, s0Idx + 1)
    val frac = (exactStep - s0Idx).toFloat().coerceIn(0f, 1f)

    val snap0 = snapshots[s0Idx]
    val snap1 = snapshots[s1Idx]
    val sd = snap0.fontSize + (snap1.fontSize - snap0.fontSize) * frac
    val cx = snap0.caretX + (snap1.caretX - snap0.caretX) * frac
    val cy = snap0.caretY + (snap1.caretY - snap0.caretY) * frac

    val visible = ArrayList<LetterNode>(nodes.size)
    var lastEventMs = -10_000.0

    for (i in nodes.indices) {
      val node = nodes[i]
      node.x = snap0.xs[i] + (snap1.xs[i] - snap0.xs[i]) * frac
      node.y = snap0.ys[i] + (snap1.ys[i] - snap0.ys[i]) * frac
      node.hasPos = true
      node.birth = birthTimes[i]
      node.tb = birthTimes[i]
      node.leanX = 0f
      node.leanY = 0f

      if (mode == VideoAnimationMode.WRITING) {
        if (t < birthTimes[i]) continue
        if (birthTimes[i] > lastEventMs) lastEventMs = birthTimes[i]
        node.dead = null
        val cutAt = cutTimes[i]
        if (cutAt != null && t >= cutAt) {
          node.cut = cutAt
          node.endEls = originalEndEls[i]
        } else {
          node.cut = null
          node.endEls = null
        }
        visible.add(node)
      } else {
        val dAt = deadTimes[i]
        if (dAt != null && t >= dAt) {
          if (dAt > lastEventMs) lastEventMs = dAt
          // Keep withering node rendered for 300ms just like GardenEngine.stepAndDrawType
          if (t - dAt > 300.0) continue
          node.dead = dAt
        } else {
          node.dead = null
        }
        val uAt = uncutTimes[i]
        if (uAt != null && t >= uAt) {
          node.cut = null
          node.endEls = null
          node.tb = uAt
        } else {
          node.cut = cutTimes[i]
          node.endEls = originalEndEls[i]
        }
        visible.add(node)
      }
    }

    val backend = CanvasDrawBackend(canvas, typeface)
    backend.fillBackground(width, height, palette.bgInt)

    val colors = palette.toPaletteColors()
    val cfg = RenderConfig(
      letters = visible,
      fontSize = sd,
      colors = colors,
      boil = settings.boil,
      recoil = settings.recoil,
      speed = 1f,
      witherMs = 260f,
      face = false,
      textAll = false,
    )

    GardenRenderer.render(
      backend = backend,
      nowMs = t,
      st = cfg,
      pointer = null,
      faceMap = null,
      perchOut = null,
    )

    // Blinking caret matching Type Mode exactly
    val caretOn = (t - lastEventMs < 500.0) || ((floor(t / 530.0).toLong() % 2L) == 0L)
    val hf = if (mode == VideoAnimationMode.WRITING) GardenMath.eo(t / 300.0) else 1f
    if (caretOn && hf > 0f) {
      val h = 0.8f * sd * hf
      val w = max(2f, sd * 0.03f)
      backend.rect(cx - w * 0.5f, cy - h * 0.5f, w, h, colors.text)
    }
  }
}
