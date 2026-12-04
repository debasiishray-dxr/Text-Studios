package com.example.garden

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

object GardenMath {
  const val TAU = (PI * 2.0).toFloat()

  fun hash(n: Double): Float {
    val x = sin(n) * 43758.5453
    return (x - floor(x)).toFloat()
  }

  fun spr(t: Double, k: Double = 7.0, w: Double = 16.0): Float {
    if (t <= 0.0) return 0f
    return (1.0 - exp(-t * k) * cos(t * w)).toFloat()
  }

  fun eo(t: Double): Float {
    if (t <= 0.0) return 0f
    if (t >= 1.0) return 1f
    return (1.0 - (1.0 - t).pow(3.0)).toFloat()
  }

  fun eb(t: Double): Float {
    if (t <= 0.0) return 0f
    if (t >= 1.0) return 1f
    val c1 = 1.70158
    val c3 = c1 + 1.0
    return (1.0 + c3 * (t - 1.0).pow(3.0) + c1 * (t - 1.0).pow(2.0)).toFloat()
  }

  // Exact mulberry32 PRNG matching the original Type Garden source
  fun rng(seed: Int): () -> Float {
    var s = seed
    return {
      s = s + 0x6D2B79F5
      var t = (s xor (s ushr 15)) * (1 or s)
      t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
      val unsigned = (t xor (t ushr 14)).toLong() and 0xFFFFFFFFL
      (unsigned.toDouble() / 4294967296.0).toFloat()
    }
  }

  fun bez(a: Pt, b: Pt, c: Pt, d: Pt, n: Int): List<Pt> {
    val out = ArrayList<Pt>(n + 1)
    for (i in 0..n) {
      val t = i.toFloat() / n
      val u = 1f - t
      val uu = u * u
      val tt = t * t
      val x = uu * u * a.x + 3f * uu * t * b.x + 3f * u * tt * c.x + tt * t * d.x
      val y = uu * u * a.y + 3f * uu * t * b.y + 3f * u * tt * c.y + tt * t * d.y
      out.add(Pt(x, y))
    }
    return out
  }

  fun at(pts: List<Pt>, u: Float): Pair<Pt, Float> {
    val n = pts.size
    val i = min(n - 2, max(1, (u * (n - 1)).roundToInt()))
    val ang = atan2(pts[i + 1].y - pts[i - 1].y, pts[i + 1].x - pts[i - 1].x)
    return pts[i] to ang
  }

  fun jit(id: Int, f: Long, amp: Float): FloatArray {
    if (amp == 0f) return ZERO_JIT
    val fid = id.toDouble()
    val ff = f.toDouble()
    return floatArrayOf(
      (hash(fid * 1.37 + ff * 7.13) * 2f - 1f) * amp,
      (hash(fid * 2.71 + ff * 3.11) * 2f - 1f) * amp,
      (hash(fid * 5.3 + ff * 1.7) * 2f - 1f) * 0.035f,
    )
  }

  private val ZERO_JIT = floatArrayOf(0f, 0f, 0f)

  fun vine(
    base: Pt,
    dir: Float,
    len: Float,
    amp: Float,
    waves: Float,
    ph: Float,
    bend: Float,
    n: Int = 40,
  ): MutableList<Pt> {
    val pts = ArrayList<Pt>(n + 16)
    pts.add(base)
    val step = len / n
    var x = base.x
    var y = base.y
    for (i in 1..n) {
      val u = i.toFloat() / n
      val a = dir + bend * u + amp * sin(u * PI.toFloat() * waves + ph) * min(1f, u * 3f)
      x += cos(a) * step
      y += sin(a) * step
      pts.add(Pt(x, y))
    }
    return pts
  }

  fun curl(pts: MutableList<Pt>, sign: Int, rad: Float): MutableList<Pt> {
    val n = pts.size
    if (n < 2) return pts
    val e = pts[n - 1]
    val prev = pts[n - 2]
    val a = atan2(e.y - prev.y, e.x - prev.x)
    val cx = e.x - sin(a) * sign * rad
    val cy = e.y + cos(a) * sign * rad
    val a0 = atan2(e.y - cy, e.x - cx)
    for (i in 1..14) {
      val u = i.toFloat() / 14f
      val t = a0 + sign * u * PI.toFloat() * 1.6f
      val rr = rad * (1f - 0.5f * u)
      pts.add(Pt(cx + cos(t) * rr, cy + sin(t) * rr))
    }
    return pts
  }

  fun weave(r: () -> Float, startLayer: Int): List<WeaveSegment> {
    val nc = 1 + floor(r() * 3f).toInt()
    val cuts = FloatArray(nc) { 0.15f + r() * 0.7f }
    cuts.sort()
    val segs = ArrayList<WeaveSegment>(nc + 1)
    var u0 = 0f
    var layer = startLayer
    for (c in cuts) {
      if (c <= u0) continue
      segs.add(WeaveSegment(u0, c, layer))
      u0 = if (r() < 0.3f) {
        val g = 0.02f + r() * 0.03f
        min(0.98f, c + g)
      } else {
        c
      }
      layer = 1 - layer
    }
    segs.add(WeaveSegment(u0, 1f, layer))
    return segs
  }

  fun layerAt(segs: List<WeaveSegment>, u: Float): Int {
    for (s in segs) {
      if (u >= s.u0 && u <= s.u1) return s.layer
    }
    return segs.last().layer
  }
}
