package com.example.garden

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

object GardenRenderer {

  // Rose petals back-to-front: [cx, cy, rx, ry, angle, depth, edge]
  private val ROSE_PETALS: Array<FloatArray> = arrayOf(
    floatArrayOf(0f, -0.36f, 0.56f, 0.54f, 0f, 0f, 0f),
    floatArrayOf(-0.5f, -0.06f, 0.6f, 0.6f, -0.35f, 0f, 0f),
    floatArrayOf(0.52f, -0.06f, 0.6f, 0.6f, 0.35f, 0f, 0f),
    floatArrayOf(-0.42f, 0.3f, 0.62f, 0.48f, 0.2f, 0.12f, 1f),
    floatArrayOf(0.47f, 0.3f, 0.62f, 0.48f, -0.2f, 0.12f, 1f),
    floatArrayOf(0.05f, 0.42f, 0.56f, 0.38f, 0f, 0.14f, 0f),
  )

  fun strokeRange(
    backend: DrawBackend,
    pts: List<Pt>,
    a: Float,
    b: Float,
    color: Int,
    width: Float,
  ) {
    val n = pts.size - 1
    if (n <= 0) return
    val ia = (a * n).coerceIn(0f, n.toFloat())
    val ib = (b * n).coerceIn(0f, n.toFloat())
    if (ib <= ia) return

    fun lerpPt(t: Float): Pt {
      val i = min(n - 1, floor(t).toInt().coerceAtLeast(0))
      val f = t - i
      val p0 = pts[i]
      val p1 = pts[i + 1]
      return Pt(p0.x + (p1.x - p0.x) * f, p0.y + (p1.y - p0.y) * f)
    }

    val out = ArrayList<Pt>(pts.size + 2)
    out.add(lerpPt(ia))
    var idx = floor(ia).toInt() + 1
    while (idx < ib && idx < pts.size) {
      out.add(pts[idx])
      idx++
    }
    out.add(lerpPt(ib))
    if (out.size >= 2) backend.stroke(out, color, width)
  }

  fun thorn(
    backend: DrawBackend,
    pts: List<Pt>,
    u: Float,
    side: Int,
    fontSize: Float,
    colors: PaletteColors,
  ) {
    val (p, a) = GardenMath.at(pts, u)
    val d = a + side * 2.3f
    val len = fontSize * 0.045f
    backend.stroke(
      listOf(p, Pt(p.x + cos(d) * len, p.y + sin(d) * len)),
      colors.blue,
      fontSize * 0.022f,
    )
  }

  fun leaf(
    backend: DrawBackend,
    bx: Float,
    by: Float,
    angle: Float,
    length: Float,
    bend: Float,
    colors: PaletteColors,
  ) {
    if (length < 0.5f) return
    val ca = cos(angle)
    val sa = sin(angle)
    val px = -sa
    val py = ca

    fun ax(u: Float): Pt {
      val b = sin(PI.toFloat() * u) * bend * 0.15f * length
      return Pt(bx + ca * u * length + px * b, by + sa * u * length + py * b)
    }

    fun hw(u: Float): Float =
      length * 0.18f * sin(PI.toFloat() * u.toDouble().pow(0.8).toFloat())

    val n = 12
    val s1 = ArrayList<Pt>(n + 1)
    val s2 = ArrayList<Pt>(n + 1)
    for (i in 0..n) {
      val u = i.toFloat() / n
      val c = ax(u)
      val w = hw(u)
      s1.add(Pt(c.x + px * w, c.y + py * w))
      s2.add(Pt(c.x - px * w, c.y - py * w))
    }
    val tip = ax(1f)
    val base = ax(0f)
    val poly = ArrayList<Pt>(n * 2 + 4)
    poly.add(base)
    for (i in 1 until n) poly.add(s1[i])
    poly.add(tip)
    poly.add(tip)
    for (i in n - 1 downTo 1) poly.add(s2[i])
    poly.add(base)
    backend.fill(poly, colors.blue)

    if (length > 6f) {
      val vein = ArrayList<Pt>(9)
      for (i in 0..8) {
        vein.add(ax(0.08f + 0.72f * i / 8f))
      }
      backend.stroke(vein, colors.vein, max(0.8f, length * 0.03f))
    }
  }

  fun rose(
    backend: DrawBackend,
    cx: Float,
    cy: Float,
    radius: Float,
    rot: Float,
    e: BotanicalElement.Rose,
    ageMs: Double,
    tilt: FloatArray?,
    colors: PaletteColors,
  ) {
    val cr = cos(rot)
    val sr = sin(rot)
    val tx = tilt?.get(0) ?: 0f
    val ty = tilt?.get(1) ?: 0f
    val tm = if (tilt != null) hypot(tx, ty) else 0f
    val ux = if (tm > 0f) tx / tm else 0f
    val uy = if (tm > 0f) ty / tm else 0f
    val sq = -0.28f * tm

    fun transform(x: Float, y: Float, z: Float = 0f): Pt {
      var dx = x * cr - y * sr
      var dy = x * sr + y * cr
      if (tm > 0f) {
        val k = (dx * ux + dy * uy) * sq
        dx += k * ux + tx * radius * z
        dy += k * uy + ty * radius * z
      }
      return Pt(cx + dx, cy + dy)
    }

    val ax0 = 0f
    val ay0 = 0.5f
    val lw = max(0.8f, radius * 0.045f)
    val st = 85.0

    ROSE_PETALS.forEachIndexed { i, q ->
      val s = GardenMath.spr((ageMs - i * st) / 1000.0, 8.0, 14.0)
      if (s <= 0.001f) return@forEachIndexed
      val open = (1f - min(1f, s)) * (if (q[0] < 0f) 0.5f else -0.5f)
      val ang = q[4] + open
      val ca = cos(ang)
      val sa = sin(ang)

      fun petalPt(th: Float): Pt {
        val rr = 1f + 0.08f * sin(3f * th + e.ph1 + i) + 0.04f * sin(5f * th + e.ph2)
        val lx = cos(th) * q[2] * rr
        val ly = sin(th) * q[3] * rr
        val px = q[0] + lx * ca - ly * sa
        val py = q[1] + lx * sa + ly * ca
        return transform((ax0 + (px - ax0) * s) * radius, (ay0 + (py - ay0) * s) * radius, q[5])
      }

      val pts = ArrayList<Pt>(26)
      for (k in 0 until 26) pts.add(petalPt(k / 26f * GardenMath.TAU))
      backend.fill(pts, colors.red)

      if (q[6] > 0.5f && radius >= 12f && s > 0.4f) {
        val arc = ArrayList<Pt>(15)
        for (k in 0..14) arc.add(petalPt(PI.toFloat() * (1.18f + 0.64f * k / 14f)))
        strokeRange(backend, arc, 0f, min(1f, (s - 0.4f) / 0.5f), colors.line, lw * 0.8f)
      }
    }

    val fr = GardenMath.eo((ageMs - ROSE_PETALS.size * st - 80.0) / 520.0)
    if (fr > 0f && radius > 3f) {
      val sp = ArrayList<Pt>(71)
      val turns = when {
        radius < 20f -> min(e.turns, 1.3f)
        radius < 32f -> e.turns * 0.8f
        else -> e.turns
      }
      for (i in 0..70) {
        val u = i / 70f
        val th = e.ph1 + u * turns * GardenMath.TAU
        val rr = radius * (0.08f + 0.57f * u)
        sp.add(
          transform(
            cos(th) * rr * 1.05f,
            sin(th) * rr * 0.72f - 0.12f * radius,
            0.34f - 0.24f * u,
          ),
        )
      }
      strokeRange(backend, sp, 0f, fr, colors.line, lw)

      if (radius >= 14f) {
        val scl = ArrayList<Pt>(37)
        for (i in 0..36) {
          val u = i / 36f
          scl.add(
            transform(
              (-0.72f + 1.5f * u) * radius,
              0.36f * radius + 0.16f * radius * abs(sin(u * PI.toFloat() * 3f)),
              0.18f,
            ),
          )
        }
        strokeRange(backend, scl, 0f, fr, colors.line, lw)
      }
    }
  }

  fun butterfly(
    backend: DrawBackend,
    x: Float,
    y: Float,
    s: Float,
    ang: Float,
    open: Float,
    colors: PaletteColors,
  ) {
    val ca = cos(ang)
    val sa = sin(ang)
    fun transform(px: Float, py: Float): Pt =
      Pt(x + (px * ca - py * sa) * s, y + (px * sa + py * ca) * s)

    fun wing(cx: Float, cy: Float, rx: Float, ry: Float, a: Float, side: Int): List<Pt> {
      val pts = ArrayList<Pt>(22)
      val c = cos(a)
      val sn = sin(a)
      for (k in 0 until 22) {
        val th = k / 22f * GardenMath.TAU
        val r = 1f + 0.08f * sin(th * 3f)
        val lx = cos(th) * rx * r
        val ly = sin(th) * ry * r
        pts.add(
          transform(
            side * (cx + lx * c - ly * sn) * (0.12f + 0.88f * open),
            cy + lx * sn + ly * c,
          ),
        )
      }
      return pts
    }

    for (sd in intArrayOf(-1, 1)) {
      backend.fill(wing(0.46f, 0.28f, 0.36f, 0.3f, 0.5f, sd), colors.text)
      backend.fill(wing(0.55f, -0.32f, 0.55f, 0.36f, -0.55f, sd), colors.text)
      if (open > 0.35f) {
        backend.fill(wing(0.66f, -0.4f, 0.13f, 0.11f, 0f, sd), colors.red)
      }
    }

    val body = ArrayList<Pt>(18)
    for (k in 0 until 18) {
      val th = k / 18f * GardenMath.TAU
      body.add(transform(cos(th) * 0.08f, sin(th) * 0.48f))
    }
    backend.fill(body, colors.blue)

    val lw = max(0.8f, s * 0.05f)
    backend.stroke(
      listOf(transform(0f, -0.42f), transform(-0.14f, -0.72f), transform(-0.24f, -0.86f)),
      colors.blue,
      lw,
    )
    backend.stroke(
      listOf(transform(0f, -0.42f), transform(0.14f, -0.72f), transform(0.24f, -0.86f)),
      colors.blue,
      lw,
    )
  }

  private fun warpPoint(
    st: RenderConfig,
    l: LetterNode,
    x0: Float,
    y0: Float,
    nowMs: Double,
  ): Pt {
    var x = x0
    var y = y0
    val t = (nowMs - l.birth) * st.speed / 1000.0
    if (t > 0.0 && t < 2.5) {
      val hh = max(0f, (l.y - y) / st.fontSize)
      val dmp = exp(-t * 3.2).toFloat()
      val dir = if (l.id % 2 != 0) 1f else -1f
      x += st.fontSize * 0.07f * hh * dmp * sin(t * 11.0).toFloat() * dir
      y += st.fontSize * 0.035f * hh * dmp * sin(t * 11.0 + 1.2).toFloat()
    }
    if (st.face) {
      val hh = min(2.5f, max(0f, (l.y - y) / st.fontSize))
      val f = hh * hh * 0.5f + hh * 0.5f
      x += l.leanX * st.fontSize * 0.1f * f
      y += l.leanY * st.fontSize * 0.05f * f
    }
    return st.warp?.invoke(x, y, l) ?: Pt(x, y)
  }

  fun render(
    backend: DrawBackend,
    nowMs: Double,
    st: RenderConfig,
    pointer: Pt?,
    faceMap: MutableMap<Int, FloatArray>?,
    perchOut: MutableList<PerchPoint>?,
  ) {
    val s = st.fontSize
    val letters = st.letters
    val active = letters.filter { it.dead == null }
    val sp = st.speed

    if (st.face || st.perchOn) perchOut?.clear()

    if (st.face) {
      for (l in letters) {
        var tx = 0f
        var ty = 0f
        if (l.dead == null && l.ch != ' ' && pointer != null) {
          val dx = pointer.x - l.x
          val dy = pointer.y - (l.y - s * 0.6f)
          val d = hypot(dx, dy)
          val reach = max(260f, s * 3.2f)
          if (d < reach && d > 1f) {
            val w = 1f - d / reach
            val smooth = w * w * (3f - 2f * w)
            tx = dx / d * smooth
            ty = dy / d * smooth
          }
        }
        l.leanX += (tx - l.leanX) * 0.07f
        l.leanY += (ty - l.leanY) * 0.07f
      }
    }

    val f = if (st.boil) floor(nowMs / 120.0).toLong() else 0L
    val amp = if (st.boil) max(0.8f, s * 0.01f) else 0f

    fun kd(l: LetterNode): Float {
      val dead = l.dead ?: return 1f
      return 1f - GardenMath.eo((nowMs - dead) / st.witherMs.toDouble())
    }

    fun faceTurn(id: Int, x: Float, y: Float): FloatArray? {
      if (faceMap == null) return null
      var wx = 0f
      var wy = 0f
      if (pointer != null) {
        val dx = pointer.x - x
        val dy = pointer.y - y
        val d = hypot(dx, dy)
        val reach = 300f
        if (d < reach && d > 0.001f) {
          val w = 1f - d / reach
          val smooth = w * w * (3f - 2f * w) * min(1f, d / 40f)
          wx = dx / d * smooth
          wy = dy / d * smooth
        }
      }
      val cur = faceMap.getOrPut(id) { floatArrayOf(0f, 0f) }
      cur[0] += (wx - cur[0]) * 0.09f
      cur[1] += (wy - cur[1]) * 0.09f
      return cur
    }

    fun drawStem(
      e: BotanicalElement.Stem,
      l: LetterNode,
      age: Double,
      kk: Float,
      layer: Int,
      frOverride: Float? = null,
    ) {
      val fr = frOverride ?: (GardenMath.eo((age - e.d0) / e.dur) * kk)
      if (fr <= 0f) return
      val j = GardenMath.jit(e.id, f, amp)
      val pts = e.pts.map { p ->
        warpPoint(st, l, l.x + p.x * s + j[0], l.y + p.y * s + j[1], nowMs)
      }
      for (sg in e.segs) {
        if (sg.layer != layer) continue
        val b = min(sg.u1, fr)
        if (b <= sg.u0) continue
        strokeRange(backend, pts, sg.u0, b, st.colors.blue, s * 0.022f * e.weight)
      }
      for (th in e.thorns) {
        if (fr > th.u && GardenMath.layerAt(e.segs, th.u) == layer) {
          thorn(backend, pts, th.u, th.side, s, st.colors)
        }
      }
    }

    fun drawEl(
      e: BotanicalElement,
      l: LetterNode,
      age: Double,
      kk: Float,
    ) {
      val j = GardenMath.jit(e.id, f, amp)
      val rw = st.rotw?.invoke(e) ?: 0f
      when (e) {
        is BotanicalElement.Leaf -> {
          val sc = GardenMath.spr((age - e.d0) / 1000.0, 7.0, 15.0) * kk
          if (sc <= 0f) return
          val p = warpPoint(st, l, l.x + e.x * s + j[0], l.y + e.y * s + j[1], nowMs)
          leaf(backend, p.x, p.y, e.angle + j[2] + rw, e.length * s * sc, e.bend, st.colors)
        }

        is BotanicalElement.Rose -> {
          val a = age - e.d0
          if (a < 0.0 || kk <= 0.001f) return
          val p = warpPoint(st, l, l.x + e.x * s + j[0], l.y + e.y * s + j[1], nowMs)
          val tl = if (st.face) faceTurn(e.id, p.x, p.y) else null
          if ((st.face || st.perchOn) && l.dead == null && a > 700.0) {
            perchOut?.add(PerchPoint(e.id, p.x, p.y, e.radius * s * kk))
          }
          rose(
            backend = backend,
            cx = p.x,
            cy = p.y,
            radius = e.radius * s * kk,
            rot = e.rot + j[2] + rw + (if (tl != null) tl[0] * 0.22f else 0f),
            e = e,
            ageMs = a,
            tilt = tl,
            colors = st.colors,
          )
        }

        is BotanicalElement.Stem -> Unit
      }
    }

    fun drawLayer(layer: Int) {
      for (l in letters) {
        if (l.ch == ' ' || l.els.isEmpty()) continue
        val age = (nowMs - l.birth) * sp
        val kk = kd(l)
        for (e in l.els) {
          if (e is BotanicalElement.Stem) drawStem(e, l, age, kk, layer)
          else if ((e is BotanicalElement.Leaf && e.layer == layer) ||
            (e is BotanicalElement.Rose && e.layer == layer)
          ) {
            drawEl(e, l, age, kk)
          }
        }
        l.endEls?.forEach { e ->
          if (e is BotanicalElement.Stem) drawStem(e, l, age, kk, layer)
          else if ((e is BotanicalElement.Leaf && e.layer == layer) ||
            (e is BotanicalElement.Rose && e.layer == layer)
          ) {
            drawEl(e, l, age, kk)
          }
        }

        val activeIdx = active.indexOf(l)
        val nx = if (activeIdx >= 0 && activeIdx + 1 < active.size) active[activeIdx + 1] else null
        val tend = l.tend
        if (tend != null && (l.dead != null || nx == null || nx.ch == ' ')) {
          var fr = GardenMath.eo(((nowMs - l.tb) * sp - 150.0) / 450.0)
          val cutAt = l.cut
          if (cutAt != null) {
            fr *= 1f - GardenMath.eo((nowMs - cutAt) * sp / 150.0) * min(0.85f, st.recoil / (0.6f * s))
          }
          for (e in tend) drawStem(e, l, age, kk, layer, fr * kk)
        }
      }
    }

    // Back layer -> Letters -> Front layer
    drawLayer(0)
    for (l in letters) {
      if (l.ch != ' ' && (st.textAll || l.dead == null)) {
        backend.text(l.ch, l.x, l.y, s, st.colors.text)
      }
    }
    drawLayer(1)
  }
}
