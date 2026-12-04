package com.example.garden

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class GrowOptions(
  val base: Pt = Pt(0f, 0f),
  val dir: Float = -(PI / 2.0).toFloat(),
  val len: Float = 0.8f,
  val d0: Float = 0f,
  val tip: String? = null,
  val depth: Int = 0,
  val layer0: Int? = null,
  val pts: List<Pt>? = null,
)

object GardenGrowth {

  fun wordParams(ws: Int, density: Float): WordParams {
    val r = GardenMath.rng(ws * 7 + 13)
    return WordParams(
      roseP = 0.3f + r() * 0.3f,
      leafy = (0.6f + r() * 0.8f) * density,
      dens = density,
      lean = (r() - 0.5f) * 0.6f,
      big = 0.85f + r() * 0.45f,
      curvy = 0.8f + r() * 0.6f,
      bridgeP = min(0.95f, (0.45f + r() * 0.35f) * density),
      w = 0.5f,
    )
  }

  fun grow(
    r: () -> Float,
    elements: MutableList<BotanicalElement>,
    nid: () -> Int,
    p: WordParams,
    o: GrowOptions,
  ): List<Pt> {
    val tip = o.tip ?: when {
      r() < p.roseP -> "rose"
      r() < 0.45f -> "fan"
      r() < 0.6f -> "leaf"
      else -> "curl"
    }
    val ptsMutable = o.pts?.toMutableList() ?: GardenMath.vine(
      base = o.base,
      dir = o.dir,
      len = o.len,
      amp = (0.35f + r() * 0.45f) * p.curvy,
      waves = 1f + r() * 1.6f,
      ph = r() * 6.28f,
      bend = (r() - 0.5f) * 1.2f,
      n = 40,
    )
    if (tip == "curl") {
      GardenMath.curl(ptsMutable, if (r() < 0.5f) -1 else 1, 0.05f + r() * 0.05f)
    }
    val pts = ptsMutable.toList()
    val segs = GardenMath.weave(r, o.layer0 ?: if (r() < 0.5f) 0 else 1)
    val dur = max(320f, (if (o.len > 0f) o.len else 0.8f) * 620f)
    val nt = floor(r() * 2.5f).toInt()
    val thorns = ArrayList<Thorn>(nt)
    for (i in 0 until nt) {
      thorns.add(Thorn(u = 0.15f + r() * 0.65f, side = if (r() < 0.5f) -1 else 1))
    }
    elements.add(
      BotanicalElement.Stem(
        id = nid(),
        pts = pts,
        segs = segs,
        d0 = o.d0,
        dur = dur,
        weight = if (o.depth > 0) 0.82f else 1f,
        thorns = thorns,
      ),
    )

    val nl = floor(r() * 2.8f * p.leafy).toInt()
    var sd = if (r() < 0.5f) -1 else 1
    for (i in 0 until nl) {
      val u = 0.25f + r() * 0.6f
      val (q, a) = GardenMath.at(pts, u)
      sd = -sd
      elements.add(
        BotanicalElement.Leaf(
          id = nid(),
          x = q.x,
          y = q.y,
          angle = a + sd * (0.55f + r() * 0.5f),
          length = (0.14f + r() * 0.2f) * (if (o.depth > 0) 0.8f else 1f),
          bend = (r() - 0.5f) * 1.2f,
          layer = GardenMath.layerAt(segs, u),
          d0 = o.d0 + dur * u,
        ),
      )
    }

    val (tp, ta) = GardenMath.at(pts, 1f)
    val td = o.d0 + dur * 0.8f
    val tl = GardenMath.layerAt(segs, 1f)

    when (tip) {
      "rose" -> {
        val radius = (0.13f + r() * 0.15f) * p.big * (if (o.depth > 0) 0.75f else 1f)
        // Legibility: a rose sitting over the letter body mostly goes behind it
        val over = tp.y > -0.78f && tp.y < 0.05f && abs(tp.x) < p.w * 0.5f
        val layer = if (over) (if (r() < 0.22f) 1 else 0) else (if (r() < 0.6f) 1 else tl)
        elements.add(
          BotanicalElement.Rose(
            id = nid(),
            x = tp.x,
            y = tp.y,
            radius = radius,
            rot = (r() - 0.5f) * 1.0f,
            ph1 = r() * 6.28f,
            ph2 = r() * 6.28f,
            turns = 1.8f + r() * 1.0f,
            layer = layer,
            d0 = td,
          ),
        )
        if (r() < 0.2f) {
          val oo = ta + (if (r() < 0.5f) 1f else -1f) * 1.3f
          elements.add(
            BotanicalElement.Rose(
              id = nid(),
              x = tp.x + cos(oo) * radius * 1.4f,
              y = tp.y + sin(oo) * radius * 1.4f,
              radius = radius * (0.6f + r() * 0.3f),
              rot = (r() - 0.5f) * 1.2f,
              ph1 = r() * 6.28f,
              ph2 = r() * 6.28f,
              turns = 1.8f + r(),
              layer = layer,
              d0 = td + 120f,
            ),
          )
        }
      }

      "fan" -> {
        val spread = 0.6f + r() * 0.3f
        for (j in 0 until 2) {
          elements.add(
            BotanicalElement.Leaf(
              id = nid(),
              x = tp.x,
              y = tp.y,
              angle = ta + (j - 0.5f) * spread,
              length = 0.2f + r() * 0.2f,
              bend = (j - 0.5f) * 0.8f,
              layer = tl,
              d0 = td + j * 60f,
            ),
          )
        }
      }

      "leaf" -> {
        elements.add(
          BotanicalElement.Leaf(
            id = nid(),
            x = tp.x,
            y = tp.y,
            angle = ta + (r() - 0.5f) * 0.3f,
            length = 0.16f + r() * 0.16f,
            bend = r() - 0.5f,
            layer = tl,
            d0 = td,
          ),
        )
      }
    }

    if (o.depth == 0 && r() < 0.3f) {
      val u = 0.35f + r() * 0.35f
      val (q, a) = GardenMath.at(pts, u)
      grow(
        r = r,
        elements = elements,
        nid = nid,
        p = p,
        o = GrowOptions(
          base = q,
          dir = a + (if (r() < 0.5f) -1f else 1f) * (0.7f + r() * 0.4f),
          len = (if (o.len > 0f) o.len else 0.8f) * (0.35f + r() * 0.2f),
          d0 = o.d0 + dur * u,
          depth = 1,
          layer0 = GardenMath.layerAt(segs, u),
        ),
      )
    }

    return pts
  }

  fun gen(
    l: LetterNode,
    density: Float,
    measureWidth: (Char) -> Float,
    rand: () -> Float,
  ) {
    val seed = (l.ws xor ((l.wi + 1) * -1640531527)) + floor(rand() * 1e6f).toInt()
    val r = GardenMath.rng(seed)
    val p = wordParams(l.ws, density)
    val elements = ArrayList<BotanicalElement>()
    var k0 = 0
    val nid = { l.id * 100 + (k0++) }
    val w = measureWidth(l.ch)
    p.w = w
    val inX = { (r() - 0.5f) * w * 0.7f }

    val nUp = 1 + if (r() < 0.45f * p.dens) 1 else 0
    for (i in 0 until nUp) {
      grow(
        r = r,
        elements = elements,
        nid = nid,
        p = p,
        o = GrowOptions(
          base = Pt(inX(), -r() * 0.3f),
          dir = -(PI / 2.0).toFloat() + p.lean * 0.5f + (r() - 0.5f) * 0.7f,
          len = 0.6f + r() * 0.5f,
          d0 = 40f + i * 130f,
          tip = if (l.wi == 0 && i == 0) "rose" else null,
        ),
      )
    }

    if (r() < 0.4f * p.dens) {
      grow(
        r = r,
        elements = elements,
        nid = nid,
        p = p,
        o = GrowOptions(
          base = Pt(inX(), -0.1f - r() * 0.35f),
          dir = (PI / 2.0).toFloat() + (r() - 0.5f) * 0.8f,
          len = 0.35f + r() * 0.35f,
          d0 = 160f,
        ),
      )
    }

    if (l.prev != null && r() < p.bridgeP) {
      val px = -(measureWidth(l.prev.ch) + w) / 2f
      val a = Pt(inX(), -0.05f - r() * 0.55f)
      val b = Pt(px + (r() - 0.5f) * 0.25f, -0.05f - r() * 0.55f)
      val bulge = (if (r() < 0.55f) -1f else 1f) * (0.4f + r() * 0.4f)
      val dx = b.x - a.x
      var bridgePts = GardenMath.bez(
        a,
        Pt(a.x + dx * 0.15f, a.y + bulge),
        Pt(b.x - dx * 0.15f, b.y + bulge * 0.9f),
        b,
        40,
      )
      if (r() < 0.45f) {
        val cutLen = max(4, floor(bridgePts.size * (0.7f + r() * 0.2f)).toInt())
        bridgePts = bridgePts.subList(0, min(bridgePts.size, cutLen))
      }
      val bridgeTip = when {
        r() < 0.5f -> "curl"
        r() < 0.5f -> "leaf"
        else -> "rose"
      }
      grow(
        r = r,
        elements = elements,
        nid = nid,
        p = p,
        o = GrowOptions(
          pts = bridgePts,
          len = abs(dx) + abs(bulge),
          d0 = 90f,
          tip = bridgeTip,
        ),
      )
    }

    if (l.wi == 0) {
      grow(
        r = r,
        elements = elements,
        nid = nid,
        p = p,
        o = GrowOptions(
          base = Pt(-w * 0.3f, -0.15f - r() * 0.4f),
          dir = PI.toFloat() + (r() - 0.5f) * 1.2f,
          len = 0.45f + r() * 0.3f,
          d0 = 120f,
          tip = "curl",
        ),
      )
    }

    l.els = elements
    l.endEls = null

    val tendList = ArrayList<BotanicalElement>()
    val tr = GardenMath.rng(l.id * 977 + floor(rand() * 1e6f).toInt())
    grow(
      r = tr,
      elements = tendList,
      nid = { l.id * 100 + 90 + tendList.size },
      p = p,
      o = GrowOptions(
        base = Pt(w * 0.25f, -0.1f - tr() * 0.45f),
        dir = (tr() - 0.5f) * 1.4f,
        len = 0.45f + tr() * 0.25f,
        d0 = 0f,
        tip = "curl",
        depth = 1,
      ),
    )
    l.tend = tendList.filterIsInstance<BotanicalElement.Stem>().take(1)
  }

  fun genEnd(
    l: LetterNode,
    relMs: Float,
    density: Float,
    measureWidth: (Char) -> Float,
    rand: () -> Float,
  ) {
    val r = GardenMath.rng(l.ws + l.wi * 31 + floor(rand() * 1e6f).toInt())
    val p = wordParams(l.ws, density)
    val elements = ArrayList<BotanicalElement>()
    var k0 = 50
    val nid = { l.id * 100 + (k0++) }
    val w = measureWidth(l.ch)
    p.w = w
    val n = 1 + floor(r() * 2.5f).toInt()
    for (i in 0 until n) {
      val dir = -(PI / 2.0).toFloat() + 0.6f + (i - (n - 1) / 2f) * 0.9f + (r() - 0.5f) * 0.4f
      grow(
        r = r,
        elements = elements,
        nid = nid,
        p = p,
        o = GrowOptions(
          base = Pt((r() - 0.2f) * w * 0.6f, -r() * 0.5f),
          dir = dir,
          len = 0.4f + r() * 0.45f,
          d0 = relMs + 40f + i * 90f,
          depth = 1,
          tip = if (i == 0 || r() < 0.5f) "rose" else "fan",
        ),
      )
    }
    l.endEls = elements
  }

  fun layoutCore(
    active: List<LetterNode>,
    width: Float,
    height: Float,
    prevWrapped: Boolean,
    measureWidth: (Char) -> Float,
  ): LayoutResult {
    val maxW = width * 0.8f
    val s0 = height * 0.28f
    val lhRatio = 2.1f
    val ws = FloatArray(active.size) { measureWidth(active[it].ch) }

    data class WordGroup(val sp: Boolean, val idx: MutableList<Int>)

    val words = ArrayList<WordGroup>()
    var cur: WordGroup? = null
    active.forEachIndexed { i, l ->
      if (l.ch == ' ') {
        if (cur != null) {
          words.add(cur!!)
          cur = null
        }
        words.add(WordGroup(sp = true, idx = mutableListOf(i)))
      } else {
        if (cur == null) cur = WordGroup(sp = false, idx = mutableListOf())
        cur!!.idx.add(i)
      }
    }
    if (cur != null) words.add(cur!!)

    fun lineW(li: List<Int>, s: Float): Float {
      var e = li.size
      while (e > 0 && active[li[e - 1]].ch == ' ') e--
      var total = 0f
      for (k in 0 until e) total += ws[li[k]]
      return total * s
    }

    fun wrap(s: Float): List<List<Int>> {
      val lines = mutableListOf<MutableList<Int>>(mutableListOf())
      var lw = 0f
      for (w in words) {
        var ww = 0f
        for (i in w.idx) ww += ws[i]
        ww *= s
        if (!w.sp && lw > 0f && lw + ww > maxW) {
          lines.add(mutableListOf())
          lw = 0f
        }
        lines.last().addAll(w.idx)
        lw += ww
      }
      return lines
    }

    var lines: List<List<Int>> = listOf(active.indices.toList())
    val unit = lineW(lines[0], 1f)
    var s = if (unit > 0f) min(s0, maxW / unit) else s0
    val multi = words.count { !it.sp } > 1
    var wrapped = multi && (s < height * 0.1f || (prevWrapped && s < height * 0.14f))

    if (wrapped) {
      var lo = height * 0.03f
      var hi = height * 0.15f
      repeat(22) {
        val mid = (lo + hi) * 0.5f
        val ls = wrap(mid)
        val ok = ls.all { lineW(it, mid) <= maxW } && ls.size * lhRatio * mid <= height * 0.82f
        if (ok) lo = mid else hi = mid
      }
      s = lo
      lines = wrap(s)
      if (lines.size < 2) wrapped = false
    }

    val n = lines.size
    val lh = lhRatio * s
    lines.forEachIndexed { k, li ->
      var x = width * 0.5f - lineW(li, s) * 0.5f
      val y = height * 0.5f + (k - (n - 1) * 0.5f) * lh + 0.33f * s
      for (i in li) {
        val l = active[i]
        val w = ws[i] * s
        l.tx = x + w * 0.5f
        l.ty = y
        l.tw = w
        l.line = k
        x += w
      }
    }

    return LayoutResult(fontSize = s, wrapped = wrapped, lineCount = n)
  }
}
