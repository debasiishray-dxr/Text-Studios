package com.example.garden

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import java.util.Locale
import kotlin.math.round

interface DrawBackend {
  fun fill(pts: List<Pt>, color: Int)
  fun stroke(pts: List<Pt>, color: Int, width: Float)
  fun rect(x: Float, y: Float, w: Float, h: Float, color: Int)
  fun text(ch: Char, x: Float, y: Float, size: Float, color: Int)
}

class CanvasDrawBackend(
  private val canvas: Canvas,
  typeface: Typeface,
) : DrawBackend {

  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
  }
  private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }
  private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    this.typeface = typeface
    isFakeBoldText = !typeface.isBold
    textAlign = Paint.Align.CENTER
  }
  private val reusablePath = Path()

  private fun buildSmoothPath(pts: List<Pt>, closed: Boolean): Boolean {
    val n = pts.size
    if (n < 2) return false
    reusablePath.rewind()
    if (closed) {
      val sx = (pts[n - 1].x + pts[0].x) * 0.5f
      val sy = (pts[n - 1].y + pts[0].y) * 0.5f
      reusablePath.moveTo(sx, sy)
      for (i in 0 until n) {
        val p = pts[i]
        val nxt = pts[(i + 1) % n]
        reusablePath.quadTo(p.x, p.y, (p.x + nxt.x) * 0.5f, (p.y + nxt.y) * 0.5f)
      }
      reusablePath.close()
    } else {
      reusablePath.moveTo(pts[0].x, pts[0].y)
      for (i in 1 until n - 1) {
        val p = pts[i]
        val nxt = pts[i + 1]
        reusablePath.quadTo(p.x, p.y, (p.x + nxt.x) * 0.5f, (p.y + nxt.y) * 0.5f)
      }
      reusablePath.lineTo(pts[n - 1].x, pts[n - 1].y)
    }
    return true
  }

  override fun fill(pts: List<Pt>, color: Int) {
    if (!buildSmoothPath(pts, closed = true)) return
    fillPaint.color = color
    canvas.drawPath(reusablePath, fillPaint)
  }

  override fun stroke(pts: List<Pt>, color: Int, width: Float) {
    if (!buildSmoothPath(pts, closed = false)) return
    strokePaint.color = color
    strokePaint.strokeWidth = width
    canvas.drawPath(reusablePath, strokePaint)
  }

  override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) {
    fillPaint.color = color
    canvas.drawRect(x, y, x + w, y + h, fillPaint)
  }

  override fun text(ch: Char, x: Float, y: Float, size: Float, color: Int) {
    textPaint.textSize = size
    textPaint.color = color
    canvas.drawText(ch.toString(), x, y, textPaint)
  }

  fun fillBackground(width: Float, height: Float, color: Int) {
    fillPaint.color = color
    canvas.drawRect(0f, 0f, width, height, fillPaint)
  }

  fun saveAlphaLayer(alpha: Float) {
    fillPaint.alpha = (alpha.coerceIn(0f, 1f) * 255f).toInt()
    strokePaint.alpha = (alpha.coerceIn(0f, 1f) * 255f).toInt()
  }

  fun resetAlpha() {
    fillPaint.alpha = 255
    strokePaint.alpha = 255
  }
}

class SvgDrawBackend(
  private val width: Float,
  private val height: Float,
  private val bgColor: Int,
) : DrawBackend {

  private val parts = StringBuilder(16_384)

  private fun n(v: Float): String {
    val r = round(v * 100f) / 100f
    return if (r == r.toInt().toFloat()) r.toInt().toString() else String.format(Locale.US, "%.2f", r)
  }

  private fun hex(color: Int): String = String.format(Locale.US, "#%06X", color and 0xFFFFFF)

  private fun esc(ch: Char): String = when (ch) {
    '&' -> "&amp;"
    '<' -> "&lt;"
    '>' -> "&gt;"
    '"' -> "&quot;"
    else -> ch.toString()
  }

  private fun pathData(pts: List<Pt>, closed: Boolean): String {
    val size = pts.size
    if (size < 2) return ""
    val sb = StringBuilder(size * 14)
    if (closed) {
      val sx = (pts[size - 1].x + pts[0].x) * 0.5f
      val sy = (pts[size - 1].y + pts[0].y) * 0.5f
      sb.append('M').append(n(sx)).append(' ').append(n(sy))
      for (i in 0 until size) {
        val p = pts[i]
        val nxt = pts[(i + 1) % size]
        sb.append('Q').append(n(p.x)).append(' ').append(n(p.y))
          .append(' ').append(n((p.x + nxt.x) * 0.5f)).append(' ').append(n((p.y + nxt.y) * 0.5f))
      }
      sb.append('Z')
    } else {
      sb.append('M').append(n(pts[0].x)).append(' ').append(n(pts[0].y))
      for (i in 1 until size - 1) {
        val p = pts[i]
        val nxt = pts[i + 1]
        sb.append('Q').append(n(p.x)).append(' ').append(n(p.y))
          .append(' ').append(n((p.x + nxt.x) * 0.5f)).append(' ').append(n((p.y + nxt.y) * 0.5f))
      }
      sb.append('L').append(n(pts[size - 1].x)).append(' ').append(n(pts[size - 1].y))
    }
    return sb.toString()
  }

  override fun fill(pts: List<Pt>, color: Int) {
    val d = pathData(pts, closed = true)
    if (d.isEmpty()) return
    parts.append("<path d=\"").append(d).append("\" fill=\"").append(hex(color)).append("\"/>")
  }

  override fun stroke(pts: List<Pt>, color: Int, width: Float) {
    val d = pathData(pts, closed = false)
    if (d.isEmpty()) return
    parts.append("<path d=\"").append(d)
      .append("\" fill=\"none\" stroke=\"").append(hex(color))
      .append("\" stroke-width=\"").append(n(width))
      .append("\" stroke-linecap=\"round\" stroke-linejoin=\"round\"/>")
  }

  override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) {
    // Omitted for clean SVG art export (matching original Type Garden)
  }

  override fun text(ch: Char, x: Float, y: Float, size: Float, color: Int) {
    parts.append("<text x=\"").append(n(x))
      .append("\" y=\"").append(n(y))
      .append("\" text-anchor=\"middle\" font-family=\"Playfair Display, Georgia, serif\" font-weight=\"700\" font-size=\"")
      .append(n(size)).append("\" fill=\"").append(hex(color)).append("\">")
      .append(esc(ch)).append("</text>")
  }

  fun buildSvg(): String =
    "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"${n(width)}\" height=\"${n(height)}\" viewBox=\"0 0 ${n(width)} ${n(height)}\">" +
      "<rect width=\"100%\" height=\"100%\" fill=\"${hex(bgColor)}\"/>" +
      parts.toString() +
      "</svg>"
}
