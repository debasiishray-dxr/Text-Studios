package com.example.garden

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class GardenEngine(
  val typeface: Typeface,
) {
  private val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.typeface = this@GardenEngine.typeface
    isFakeBoldText = !this@GardenEngine.typeface.isBold
    textSize = 100f
  }
  private val widthCache = HashMap<Char, Float>()

  // Live typing state
  private val letters = ArrayList<LetterNode>()
  private var uid = 1
  private var width = 0f
  private var height = 0f
  private var sd = 0f
  private var st = 0f
  private var cx = 0f
  private var cy = 0f
  private var ctxTarget = 0f
  private var ctyTarget = 0f
  private var wrapped = false

  private val t0Ms = System.nanoTime() / 1_000_000.0
  private var lastKeyMs = 0.0
  private var lastFrameMs = t0Ms
  private var lastFlyMs = t0Ms

  private val faceMap = HashMap<Int, FloatArray>()
  private val butterflies = ArrayList<Butterfly>()
  private val perchPoints = ArrayList<PerchPoint>()
  private val giftRoses = ArrayList<GiftRose>()
  private var pointer: Pt? = null

  // Poster state
  private var posterScene: PosterScene? = null
  private var posterStartMs: Double = t0Ms
  private val posterPerch = ArrayList<PerchPoint>()

  // Live configuration mirrors
  var settings: GardenSettings = GardenSettings()
  var palette: GardenPalette = GardenPalettes.ALL[0]

  fun nowMs(): Double = System.nanoTime() / 1_000_000.0

  fun measureWidth(ch: Char): Float {
    widthCache[ch]?.let { return it }
    var w = measurePaint.measureText(ch.toString()) / 100f
    if (ch == ' ') w *= 1.4f
    widthCache[ch] = w
    return w
  }

  fun onViewportSizeChanged(w: Float, h: Float) {
    if (w <= 0f || h <= 0f) return
    val sizeChanged = abs(w - width) > 1f || abs(h - height) > 1f
    width = w
    height = h
    if (sizeChanged) layout(snap = sd == 0f)
  }

  fun liveText(): String =
    letters.filter { it.dead == null }.map { it.ch }.joinToString("").trim()

  fun hasActiveLetters(): Boolean = letters.any { it.dead == null }

  fun updatePointer(x: Float?, y: Float?) {
    pointer = if (x != null && y != null) Pt(x, y) else null
  }

  fun addChar(ch: Char) {
    val now = nowMs()
    lastKeyMs = now
    if (ch == '\n' || ch == '\r') {
      clear()
      return
    }
    val active = letters.filter { it.dead == null }
    val last = active.lastOrNull()
    if (ch == ' ') {
      if (last != null && last.ch != ' ') {
        last.cut = now
        GardenGrowth.genEnd(
          l = last,
          relMs = (now - last.birth).toFloat(),
          density = settings.density,
          measureWidth = ::measureWidth,
          rand = { Random.nextFloat() },
        )
      }
      letters.add(LetterNode(ch = ' ', id = uid++, birth = now, tb = now))
      layout(snap = false)
      return
    }

    val sameWord = last != null && last.ch != ' '
    val node = LetterNode(
      ch = ch,
      id = uid++,
      birth = now,
      tb = now,
      ws = if (sameWord) last!!.ws else Random.nextInt(1, 1_000_000_000),
      wi = if (sameWord) last!!.wi + 1 else 0,
      prev = if (sameWord) last else null,
    )
    GardenGrowth.gen(
      l = node,
      density = settings.density,
      measureWidth = ::measureWidth,
      rand = { Random.nextFloat() },
    )
    letters.add(node)
    layout(snap = false)
  }

  fun witherLast() {
    val now = nowMs()
    lastKeyMs = now
    val active = letters.filter { it.dead == null }
    val last = active.lastOrNull() ?: return
    last.dead = now
    val prev = active.getOrNull(active.size - 2)
    if (prev != null && prev.ch != ' ') {
      prev.cut = null
      prev.endEls = null
      prev.tb = now
    }
    layout(snap = false)
  }

  fun clear() {
    lastKeyMs = nowMs()
    letters.clear()
    giftRoses.clear()
    butterflies.clear()
    faceMap.clear()
    layout(snap = false)
  }

  private fun layout(snap: Boolean) {
    if (width <= 0f || height <= 0f) return
    val active = letters.filter { it.dead == null }
    val res = GardenGrowth.layoutCore(active, width, height, wrapped, ::measureWidth)
    wrapped = res.wrapped
    for (l in active) {
      if (!l.hasPos) {
        l.x = l.tx
        l.y = l.ty
        l.hasPos = true
      }
    }
    val s = res.fontSize
    val last = active.lastOrNull()
    st = s
    ctxTarget = if (last != null) last.tx + last.tw * 0.5f + 0.07f * s else width * 0.5f
    ctyTarget = if (last != null) last.ty - 0.33f * s else height * 0.5f
    if (snap || sd == 0f) {
      sd = s
      cx = ctxTarget
      cy = ctyTarget
      for (l in active) {
        l.x = l.tx
        l.y = l.ty
        l.hasPos = true
      }
    }
  }

  // ---------- Butterflies & Gift Roses ----------

  fun spawnButterfly(tapX: Float, tapY: Float) {
    if (width <= 0f || height <= 0f) return
    if (butterflies.size >= 6) {
      butterflies.firstOrNull { it.state != "leave" }?.let { flyOff(it) }
    }
    val taken = butterflies.filter { it.state != "leave" }.mapNotNull { it.perchId }.toHashSet()
    var best: PerchPoint? = null
    var bestDist = Float.MAX_VALUE
    for (p in perchPoints) {
      if (p.id in taken) continue
      val d = hypot(p.x - tapX, p.y - tapY)
      if (d < bestDist) {
        bestDist = d
        best = p
      }
    }
    val fromLeft = tapX < width * 0.5f
    val sz = max(12f, sd * 0.09f)
    butterflies.add(
      Butterfly(
        x = if (fromLeft) -40f else width + 40f,
        y = tapY + (Random.nextFloat() - 0.5f) * height * 0.4f,
        state = if (best != null) "fly" else "wander",
        perchId = best?.id,
        hx = tapX,
        hy = tapY,
        t0 = nowMs(),
        ph = Random.nextFloat() * 6f,
        sz = sz,
        seed = Random.nextFloat() * 100f,
      ),
    )
  }

  fun plantGiftRose(tapX: Float, tapY: Float) {
    if (width <= 0f || height <= 0f) return
    val r = GardenMath.rng(Random.nextInt(1, 1_000_000))
    val roseData = BotanicalElement.Rose(
      id = uid++,
      x = 0f,
      y = 0f,
      radius = 0.24f,
      rot = (r() - 0.5f) * 0.8f,
      ph1 = r() * GardenMath.TAU,
      ph2 = r() * GardenMath.TAU,
      turns = 1.4f + r() * 0.5f,
      layer = 1,
      d0 = 0f,
    )
    giftRoses.add(
      GiftRose(
        nx = (tapX / width).coerceIn(0f, 1f),
        ny = (tapY / height).coerceIn(0f, 1f),
        t0 = nowMs(),
        rot = roseData.rot,
        roseData = roseData,
      ),
    )
    if (giftRoses.size > 14) giftRoses.removeAt(0)
  }

  private fun flyOff(f: Butterfly) {
    f.state = "leave"
    f.perchId = null
    f.ex = if (f.x < width * 0.5f) -80f else width + 80f
    f.ey = f.y - height * 0.3f
  }

  private fun drawFlies(backend: DrawBackend, now: Double, colors: PaletteColors) {
    val dt = min(48.0, max(1.0, now - lastFlyMs)).toFloat()
    lastFlyMs = now
    val byId = HashMap<Int, PerchPoint>(perchPoints.size)
    for (p in perchPoints) byId[p.id] = p

    val iter = butterflies.iterator()
    while (iter.hasNext()) {
      val f = iter.next()
      val t = ((now - f.t0) / 1000.0).toFloat()
      var tx = f.hx
      var ty = f.hy

      if (f.state == "sit" || f.state == "fly") {
        val p = f.perchId?.let { byId[it] }
        if (p == null) {
          flyOff(f)
        } else {
          tx = p.x + p.r * 0.05f
          ty = p.y - p.r * 0.55f
        }
      }
      if (f.state == "wander") {
        tx = f.hx + sin(t * 1.3f + f.seed) * 70f
        ty = f.hy + sin(t * 2.1f + f.seed) * 40f
        if (t > 3.5f) flyOff(f)
      }
      if (f.state == "leave") {
        tx = f.ex
        ty = f.ey
      }

      if (f.state == "sit") {
        f.x += (tx - f.x) * 0.35f
        f.y += (ty - f.y) * 0.35f
        f.ang *= 0.85f
        f.ph += dt * 0.004f
        val burst = sin((now / 1000.0 * 0.9 + f.seed).toFloat()) > 0.75f
        f.open = if (burst) {
          0.2f + 0.8f * abs(cos((now / 1000.0 * 9.0 + f.seed).toFloat()))
        } else {
          0.25f + 0.15f * sin(f.ph)
        }
      } else {
        val dx = tx - f.x
        val dy = ty - f.y
        val d = max(1f, hypot(dx, dy))
        val sp = if (f.state == "leave") 0.42f else min(0.34f, 0.06f + d * 0.0016f)
        val flut = sin(t * 7f + f.seed) * 0.12f
        val wob = cos(t * 4.3f + f.seed) * 0.1f
        val ax = (dx / d * sp + wob) - f.vx
        val ay = (dy / d * sp + flut) - f.vy
        f.vx += ax * 0.06f * dt / 16f
        f.vy += ay * 0.06f * dt / 16f
        f.x += f.vx * dt
        f.y += f.vy * dt + sin(t * 13f + f.seed) * 0.6f
        f.ang += (max(-0.5f, min(0.5f, f.vx * 1.4f)) - f.ang) * 0.1f
        f.open = abs(cos(t * 17f + f.seed))
        if (f.state == "fly" && d < 5f) {
          f.state = "sit"
          f.ph = 0f
        }
        if (f.state == "leave" && (f.x < -60f || f.x > width + 60f || f.y < -60f)) {
          iter.remove()
          continue
        }
      }
      GardenRenderer.butterfly(backend, f.x, f.y, f.sz, f.ang, f.open, colors)
    }
  }

  // ---------- Type Mode Frame Rendering ----------

  fun mainRenderConfig(): RenderConfig = RenderConfig(
    letters = letters,
    fontSize = sd,
    colors = palette.toPaletteColors(),
    boil = settings.boil,
    recoil = settings.recoil,
    speed = 1f,
    witherMs = 260f,
    face = true,
  )

  fun stepAndDrawType(canvas: Canvas, showCaret: Boolean = true) {
    if (width <= 0f || height <= 0f) return
    val now = nowMs()
    val dt = min(64.0, max(1.0, now - lastFrameMs))
    lastFrameMs = now

    val k = (1.0 - exp(-dt / 80.0)).toFloat()
    sd += (st - sd) * k
    cx += (ctxTarget - cx) * k
    cy += (ctyTarget - cy) * k
    for (l in letters) {
      if (l.dead == null && l.hasPos) {
        l.x += (l.tx - l.x) * k
        l.y += (l.ty - l.y) * k
      }
    }
    letters.removeAll { it.dead != null && now - it.dead!! > 300.0 }

    val backend = CanvasDrawBackend(canvas, typeface)
    backend.fillBackground(width, height, palette.bgInt)
    val cfg = mainRenderConfig()
    GardenRenderer.render(
      backend = backend,
      nowMs = now,
      st = cfg,
      pointer = pointer,
      faceMap = faceMap,
      perchOut = perchPoints,
    )
    drawFlies(backend, now, cfg.colors)

    // Gift roses planted via double-tap
    if (giftRoses.isNotEmpty()) {
      val lifeMs = 60_000.0
      giftRoses.removeAll { now - it.t0 >= lifeMs }
      for (gf in giftRoses) {
        val age = now - gf.t0
        val w = 1f - GardenMath.eo((age - (lifeMs - 2200.0)) / 2200.0)
        backend.saveAlphaLayer(w)
        GardenRenderer.rose(
          backend = backend,
          cx = gf.nx * width,
          cy = gf.ny * height + (1f - w) * sd * 0.3f,
          radius = sd * 0.24f * (0.65f + 0.35f * w),
          rot = gf.rot + (1f - w) * 0.6f,
          e = gf.roseData,
          ageMs = age,
          tilt = null,
          colors = cfg.colors,
        )
      }
      backend.resetAlpha()
    }

    if (showCaret) {
      val on = (now - lastKeyMs < 500.0) || ((floor(now / 530.0).toLong() % 2L) == 0L)
      val hf = GardenMath.eo((now - t0Ms) / 600.0)
      if (on && hf > 0f) {
        val h = 0.8f * sd * hf
        val w = max(2f, sd * 0.03f)
        backend.rect(cx - w * 0.5f, cy - h * 0.5f, w, h, cfg.colors.text)
      }
    }
  }

  fun renderTypeBitmap(): Bitmap {
    val w = max(1, width.toInt())
    val h = max(1, height.toInt())
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    stepAndDrawType(canvas, showCaret = false)
    return bmp
  }

  fun renderTypeSvg(timeMs: Double = nowMs()): String {
    val svg = SvgDrawBackend(max(1f, width), max(1f, height), palette.bgInt)
    val cfg = mainRenderConfig()
    GardenRenderer.render(
      backend = svg,
      nowMs = timeMs,
      st = cfg,
      pointer = null,
      faceMap = null,
      perchOut = null,
    )
    return svg.buildSvg()
  }

  // ---------- Poster Mode Studio (1440 x 1080 · 4:3) ----------

  companion object {
    const val POSTER_W = 1440f
    const val POSTER_H = 1080f
  }

  fun buildPoster(textInput: String, preset: MotionPreset, seed: Int) {
    val text = textInput.take(40).ifEmpty { " " }
    val prng = GardenMath.rng(seed * 7919 + 1)
    val list = ArrayList<LetterNode>(text.length)
    var prev: LetterNode? = null
    var localUid = 1

    for (ch in text) {
      if (ch == ' ') {
        val sp = LetterNode(ch = ' ', id = 9000 + localUid++)
        list.add(sp)
        prev = sp
        continue
      }
      val same = prev != null && prev.ch != ' '
      val node = LetterNode(
        ch = ch,
        id = 9000 + localUid++,
        ws = if (same) prev!!.ws else floor(prng() * 1e9f).toInt(),
        wi = if (same) prev!!.wi + 1 else 0,
        prev = if (same) prev else null,
      )
      GardenGrowth.gen(node, settings.density, ::measureWidth, prng)
      list.add(node)
      prev = node
    }

    val n = max(1, list.size)
    val step = when (preset) {
      MotionPreset.GROW -> min(110.0, 3000.0 / n)
      MotionPreset.TYPED -> min(85.0, 3600.0 / n)
      else -> 0.0
    }
    val off = when (preset) {
      MotionPreset.GROW -> 200.0
      MotionPreset.TYPED -> 300.0
      else -> 0.0
    }
    list.forEachIndexed { i, l -> l.bOffset = off + i * step }
    if (preset == MotionPreset.SCATTER) {
      val sr = GardenMath.rng(seed * 31 + 5)
      list.forEach { it.bOffset = 150.0 + sr() * 2400.0 }
    }

    val wd = min(60.0, 900.0 / n)
    list.forEachIndexed { i, l ->
      l.dOffset = if (preset == MotionPreset.SCATTER) {
        4700.0 + i * 8.0
      } else {
        4200.0 + (n - 1 - i) * wd
      }
      val nx = list.getOrNull(i + 1)
      l.cutRel = null
      if (preset != MotionPreset.SCATTER && l.ch != ' ' && nx != null && nx.ch == ' ') {
        val rel = max(30.0, nx.bOffset - l.bOffset)
        l.cutRel = rel
        GardenGrowth.genEnd(l, rel.toFloat(), settings.density, ::measureWidth, prng)
      }
    }

    val pw = POSTER_W
    val ph = POSTER_H
    val res = GardenGrowth.layoutCore(list, pw, ph, prevWrapped = false, ::measureWidth)
    val baseS = res.fontSize
    var x0 = 1e9f
    var y0 = 1e9f
    var x1 = -1e9f
    var y1 = -1e9f

    fun addBounds(l: LetterNode, ox: Float, oy: Float, rad: Float = 0f) {
      val xx = l.tx + ox * baseS
      val yy = l.ty + oy * baseS
      val rr = rad * baseS
      x0 = min(x0, xx - rr)
      x1 = max(x1, xx + rr)
      y0 = min(y0, yy - rr)
      y1 = max(y1, yy + rr)
    }

    for (l in list) {
      if (l.ch == ' ') continue
      addBounds(l, -l.tw / baseS * 0.5f, -0.75f)
      addBounds(l, l.tw / baseS * 0.5f, 0.1f)
      val all = buildList {
        addAll(l.els)
        l.endEls?.let { addAll(it) }
      }
      for (e in all) {
        when (e) {
          is BotanicalElement.Stem -> e.pts.forEach { addBounds(l, it.x, it.y, 0.02f) }
          is BotanicalElement.Leaf -> addBounds(l, e.x, e.y, e.length)
          is BotanicalElement.Rose -> addBounds(l, e.x, e.y, e.radius * 1.15f)
        }
      }
    }

    // Center on the type itself; scale so the full garden clears 6% margins on every side
    var tx0 = 1e9f
    var tx1 = -1e9f
    var ty0 = 1e9f
    var ty1 = -1e9f
    for (l in list) {
      if (l.ch != ' ') {
        tx0 = min(tx0, l.tx - l.tw * 0.5f)
        tx1 = max(tx1, l.tx + l.tw * 0.5f)
        ty0 = min(ty0, l.ty - 0.72f * baseS)
        ty1 = max(ty1, l.ty)
      }
    }
    if (tx0 > tx1) {
      tx0 = pw * 0.4f; tx1 = pw * 0.6f; ty0 = ph * 0.4f; ty1 = ph * 0.6f
    }
    val halfW = pw * 0.44f
    val halfH = ph * 0.44f
    val bcx = (tx0 + tx1) * 0.5f
    val bcy = (ty0 + ty1) * 0.5f
    val scaleK = min(
      1.25f,
      min(
        halfW / max(1f, max(bcx - x0, x1 - bcx)),
        halfH / max(1f, max(bcy - y0, y1 - bcy)),
      ),
    )

    for (l in list) {
      l.tx = pw * 0.5f + (l.tx - bcx) * scaleK
      l.ty = ph * 0.5f + (l.ty - bcy) * scaleK
      l.tw *= scaleK
      l.x = l.tx
      l.y = l.ty
      l.hasPos = true
    }

    posterScene = PosterScene(
      letters = list,
      fontSize = baseS * scaleK,
      durationMs = preset.durationMs,
      preset = preset,
    )
    posterStartMs = nowMs()
  }

  fun currentPosterDurationMs(): Long = posterScene?.durationMs ?: 3000L

  fun drawPosterLive(canvas: Canvas, canvasWidth: Float, canvasHeight: Float) {
    val scene = posterScene ?: return
    val elapsed = nowMs() - posterStartMs
    canvas.save()
    val scale = min(canvasWidth / POSTER_W, canvasHeight / POSTER_H)
    val dx = (canvasWidth - POSTER_W * scale) * 0.5f
    val dy = (canvasHeight - POSTER_H * scale) * 0.5f
    canvas.translate(dx, dy)
    canvas.scale(scale, scale)
    drawPosterFrame(CanvasDrawBackend(canvas, typeface), elapsed, scene)
    canvas.restore()
  }

  fun renderPosterBitmap(timeMs: Double? = null): Bitmap {
    val scene = posterScene
    val bmp = Bitmap.createBitmap(POSTER_W.toInt(), POSTER_H.toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val backend = CanvasDrawBackend(canvas, typeface)
    if (scene != null) {
      val t = timeMs ?: (nowMs() - posterStartMs)
      drawPosterFrame(backend, t, scene)
    } else {
      backend.fillBackground(POSTER_W, POSTER_H, palette.bgInt)
    }
    return bmp
  }

  fun renderPosterSvg(timeMs: Double? = null): String {
    val svg = SvgDrawBackend(POSTER_W, POSTER_H, palette.bgInt)
    val scene = posterScene ?: return svg.buildSvg()
    drawPosterFrame(svg, timeMs ?: (nowMs() - posterStartMs), scene)
    return svg.buildSvg()
  }

  private fun drawPosterFrame(backend: DrawBackend, rawTimeMs: Double, scene: PosterScene) {
    val pw = POSTER_W
    val ph = POSTER_H
    val colors = palette.toPaletteColors()
    if (backend is CanvasDrawBackend) {
      backend.fillBackground(pw, ph, palette.bgInt)
    }

    val dur = scene.durationMs.toDouble()
    val tt = ((rawTimeMs % dur) + dur) % dur
    val letters = scene.letters
    val s = scene.fontSize

    for (l in letters) {
      l.x = l.tx
      l.y = l.ty
      l.dead = null
    }

    fun setBirths(base: Double) {
      for (l in letters) {
        l.birth = base + l.bOffset
        l.tb = l.birth
        l.cut = l.cutRel?.let { l.birth + it }
      }
    }

    var activeLetters: List<LetterNode> = letters
    var textAll = true
    var perchOn = false
    var warpFn: ((Float, Float, LetterNode) -> Pt)? = null
    var rotwFn: ((BotanicalElement) -> Float)? = null
    var lightPos: Pt? = null

    when (scene.preset) {
      MotionPreset.BREATHE -> {
        setBirths(-1e5)
        val phase = (tt / dur * GardenMath.TAU).toFloat()
        warpFn = { x, y, l ->
          val h = max(0f, (l.y - y) / s)
          Pt(
            x + sin(phase + l.x * 0.004f + h * 1.1f) * s * 0.03f * h,
            y + cos(phase + x * 0.003f) * s * 0.008f * h,
          )
        }
        rotwFn = { e -> sin(phase + e.id * 0.7f) * 0.12f }
      }

      MotionPreset.GROW, MotionPreset.SCATTER -> {
        setBirths(0.0)
        for (l in letters) {
          if (tt >= l.dOffset) l.dead = l.dOffset
        }
      }

      MotionPreset.WIND -> {
        setBirths(-1e5)
        val u = (tt / dur).toFloat()
        val front = -0.35f + u * 1.9f
        warpFn = { x, y, l ->
          val hh = max(0f, (l.y - y) / s)
          val d = l.x / pw - front
          val g = if (d < 0f) exp(d * 2.2f) * cos(-d * 9f) else exp(-d * d * 30f)
          val idle = sin((tt / 1000.0 * 1.6 + l.x * 0.01).toFloat()) * 0.012f
          val sway = (g * 0.13f + idle) * s
          Pt(
            x + sway * hh * hh * 0.6f + sway * hh * 0.4f,
            y + abs(g) * 0.02f * s * hh,
          )
        }
        rotwFn = { e ->
          val ex = when (e) {
            is BotanicalElement.Leaf -> e.x
            is BotanicalElement.Rose -> e.x
            is BotanicalElement.Stem -> 0f
          }
          val d = ex / pw - front
          val g = if (d < 0f) exp(d * 2.2f) * cos(-d * 9f) else exp(-d * d * 30f)
          g * 0.35f
        }
      }

      MotionPreset.REACH -> {
        setBirths(-1e5)
        val phase = (tt / dur * GardenMath.TAU).toFloat()
        val lx = pw * 0.5f + sin(phase) * (pw * 0.38f)
        val ly = ph * 0.5f + sin(phase * 2f) * (ph * 0.24f)
        lightPos = Pt(lx, ly)
        warpFn = { x, y, l ->
          val dx = lx - l.x
          val dy = ly - (l.y - s * 0.6f)
          val d = max(1f, hypot(dx, dy))
          val w = max(0f, 1f - d / 620f)
          val smooth = w * w * (3f - 2f * w)
          val hh = min(2.5f, max(0f, (l.y - y) / s))
          val f = hh * hh * 0.5f + hh * 0.5f
          Pt(x + dx / d * smooth * s * 0.12f * f, y + dy / d * smooth * s * 0.06f * f)
        }
        rotwFn = { e ->
          val ex = when (e) {
            is BotanicalElement.Leaf -> e.x
            is BotanicalElement.Rose -> e.x
            is BotanicalElement.Stem -> 0f
          }
          val ey = when (e) {
            is BotanicalElement.Leaf -> e.y
            is BotanicalElement.Rose -> e.y
            is BotanicalElement.Stem -> 0f
          }
          sin(kotlin.math.atan2(ly - ey, lx - ex)) * 0.15f
        }
      }

      MotionPreset.VISIT -> {
        setBirths(-1e5)
        perchOn = true
        posterPerch.clear()
        val phase = (tt / dur * GardenMath.TAU).toFloat()
        warpFn = { x, y, l ->
          val hh = max(0f, (l.y - y) / s)
          Pt(x + sin(phase + l.x * 0.004f + hh) * s * 0.015f * hh, y)
        }
      }

      MotionPreset.TYPED -> {
        if (tt >= 4400.0) return
        setBirths(0.0)
        activeLetters = letters.filter { tt >= it.birth }
        textAll = false
      }
    }

    val cfg = RenderConfig(
      letters = activeLetters,
      fontSize = s,
      colors = colors,
      boil = settings.boil,
      recoil = settings.recoil,
      speed = 1f,
      witherMs = 600f,
      face = false,
      perchOn = perchOn,
      textAll = textAll,
      warp = warpFn,
      rotw = rotwFn,
    )

    GardenRenderer.render(
      backend = backend,
      nowMs = tt,
      st = cfg,
      pointer = null,
      faceMap = null,
      perchOut = if (perchOn) posterPerch else null,
    )

    if (scene.preset == MotionPreset.REACH && lightPos != null) {
      val r = s * 0.09f
      val pts = ArrayList<Pt>(20)
      for (k in 0 until 20) {
        val a = k / 20f * GardenMath.TAU
        pts.add(Pt(lightPos.x + cos(a) * r, lightPos.y + sin(a) * r))
      }
      backend.fill(pts, colors.line)
    }

    if (scene.preset == MotionPreset.VISIT) {
      drawPosterVisitorButterfly(backend, tt, scene, colors)
    }

    if (scene.preset == MotionPreset.TYPED) {
      val last = activeLetters.lastOrNull()
      val blinkOn = (floor(tt / 400.0).toLong() % 2L) == 0L || (last != null && tt - last.birth < 300.0)
      if (blinkOn) {
        val bx = if (last != null) last.tx + last.tw * 0.5f + 0.07f * s else pw * 0.5f
        val by = if (last != null) last.ty - 0.33f * s else ph * 0.5f
        val bw = max(2f, s * 0.03f)
        val bh = 0.8f * s
        backend.rect(bx - bw * 0.5f, by - bh * 0.5f, bw, bh, colors.text)
      }
    }
  }

  private fun drawPosterVisitorButterfly(
    backend: DrawBackend,
    tt: Double,
    scene: PosterScene,
    colors: PaletteColors,
  ) {
    val ps = posterPerch.sortedBy { it.x }
    if (ps.isEmpty()) return
    val p1 = ps[floor(ps.size * 0.25f).toInt().coerceIn(0, ps.lastIndex)]
    val p2 = ps[floor(ps.size * 0.75f).toInt().coerceIn(0, ps.lastIndex)]
    val aPt = Pt(-80f, 300f)
    val s1 = Pt(p1.x, p1.y - p1.r * 0.55f)
    val s2 = Pt(p2.x, p2.y - p2.r * 0.55f)
    val ePt = Pt(POSTER_W + 80f, 260f)
    val sz = max(12f, scene.fontSize * 0.09f)
    val t = (tt / 1000.0).toFloat()

    fun leg(a: Pt, b: Pt, u: Float, lift: Float): Pt {
      val e = GardenMath.eo(u.coerceIn(0f, 1f).toDouble())
      return Pt(
        a.x + (b.x - a.x) * e,
        a.y + (b.y - a.y) * e - sin(e * PI.toFloat()) * lift,
      )
    }

    var p: Pt
    var flying = true
    var vx = 0f
    when {
      t < 1.8f -> {
        p = leg(aPt, s1, t / 1.8f, 160f)
        vx = 1f
      }
      t < 3.4f -> {
        p = s1
        flying = false
      }
      t < 4.6f -> {
        p = leg(s1, s2, (t - 3.4f) / 1.2f, 140f)
        vx = if (s2.x > s1.x) 1f else -1f
      }
      t < 5.8f -> {
        p = s2
        flying = false
      }
      else -> {
        p = leg(s2, ePt, (t - 5.8f) / 1.2f, 60f)
        vx = 1f
      }
    }

    val open: Float
    val ang: Float
    if (flying) {
      open = abs(cos(t * 17f))
      p = Pt(p.x + sin(t * 7f) * 6f, p.y + sin(t * 13f) * 4f)
      ang = vx * 0.3f
    } else {
      val burst = (t > 2.4f && t < 2.8f) || (t > 5.0f && t < 5.3f)
      open = if (burst) 0.2f + 0.8f * abs(cos(t * 9f)) else 0.3f + 0.1f * sin(t * 3f)
      ang = 0f
    }
    GardenRenderer.butterfly(backend, p.x, p.y, sz, ang, open, colors)
  }
}
