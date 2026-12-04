package com.example.garden

import androidx.compose.ui.graphics.Color

enum class AppMode {
  TYPE,
  POSTER,
}

data class PaletteColors(
  val red: Int,
  val blue: Int,
  val line: Int,
  val text: Int,
  val vein: Int,
)

data class GardenPalette(
  val name: String,
  val bgInt: Int,
  val flowerInt: Int,
  val stemInt: Int,
  val lineInt: Int,
  val textInt: Int,
) {
  val bg: Color get() = Color(bgInt)
  val flower: Color get() = Color(flowerInt)
  val stem: Color get() = Color(stemInt)
  val line: Color get() = Color(lineInt)
  val text: Color get() = Color(textInt)

  fun toPaletteColors(): PaletteColors = PaletteColors(
    red = flowerInt,
    blue = stemInt,
    line = lineInt,
    text = textInt,
    vein = bgInt,
  )
}

object GardenPalettes {
  // Exact 10 palettes from Type Garden: name, background, flower, stem & leaf, flower line, type
  val ALL: List<GardenPalette> = listOf(
    GardenPalette("Rose noir", 0xFF000000.toInt(), 0xFFFF1400.toInt(), 0xFF3257FF.toInt(), 0xFFFFB4A8.toInt(), 0xFFFFFFFF.toInt()),
    GardenPalette("Paper", 0xFFF3EEE4.toInt(), 0xFFFF3B1F.toInt(), 0xFF1C2B8F.toInt(), 0xFFFFD2C4.toInt(), 0xFF111111.toInt()),
    GardenPalette("Midnight", 0xFF0D1B4C.toInt(), 0xFFFF5A4E.toInt(), 0xFF9FB4FF.toInt(), 0xFFFFD6CF.toInt(), 0xFFFFFFFF.toInt()),
    GardenPalette("Citrus", 0xFF0E1A12.toInt(), 0xFFFF8A00.toInt(), 0xFF1FA463.toInt(), 0xFFFFE2B8.toInt(), 0xFFFFF6E8.toInt()),
    GardenPalette("Orchid", 0xFF140A1F.toInt(), 0xFFE63CFF.toInt(), 0xFF2FB8A6.toInt(), 0xFFF9D1FF.toInt(), 0xFFFFFFFF.toInt()),
    GardenPalette("Moss", 0xFF133A2A.toInt(), 0xFFFFB7C5.toInt(), 0xFF7FD18B.toInt(), 0xFFFFFFFF.toInt(), 0xFFF6F1E7.toInt()),
    GardenPalette("Tomato", 0xFFFF1400.toInt(), 0xFFFFF1E0.toInt(), 0xFF0B0B0B.toInt(), 0xFFFF1400.toInt(), 0xFF000000.toInt()),
    GardenPalette("Butter", 0xFFFFE9A8.toInt(), 0xFFE4002B.toInt(), 0xFF0F5132.toInt(), 0xFFFFC2C2.toInt(), 0xFF1A1A1A.toInt()),
    GardenPalette("Blush", 0xFFFAD4D8.toInt(), 0xFFC8102E.toInt(), 0xFF274690.toInt(), 0xFFFFE3E6.toInt(), 0xFF1A1A1A.toInt()),
    GardenPalette("Mono", 0xFF000000.toInt(), 0xFFF2F2F2.toInt(), 0xFF6E6E6E.toInt(), 0xFF000000.toInt(), 0xFFFFFFFF.toInt()),
  )
}

enum class MotionPreset(
  val id: String,
  val label: String,
  val sub: String,
  val durationMs: Long,
) {
  BREATHE("breathe", "Breathe", "Slow sway · 3s", 3000L),
  GROW("grow", "Grow & wither", "Bloom, then back · 6s", 6000L),
  TYPED("typed", "Typed", "Type, cut, repeat · 5s", 5000L),
  WIND("wind", "Gust", "Wind sweeps through · 4s", 4000L),
  REACH("reach", "Reach", "Stems follow a light · 6s", 6000L),
  SCATTER("scatter", "Scatter", "Random bloom, fade · 6s", 6000L),
  VISIT("visit", "Visitor", "Butterfly drops by · 7s", 7000L),
}

data class GardenSettings(
  val boil: Boolean = true,
  val recoil: Float = 20f,
  val density: Float = 1f,
)

data class Pt(val x: Float, val y: Float)

data class WeaveSegment(val u0: Float, val u1: Float, val layer: Int)

data class Thorn(val u: Float, val side: Int)

sealed class BotanicalElement {
  abstract val id: Int
  abstract val d0: Float

  data class Stem(
    override val id: Int,
    val pts: List<Pt>,
    val segs: List<WeaveSegment>,
    override val d0: Float,
    val dur: Float,
    val weight: Float,
    val thorns: List<Thorn>,
  ) : BotanicalElement()

  data class Leaf(
    override val id: Int,
    val x: Float,
    val y: Float,
    val angle: Float,
    val length: Float,
    val bend: Float,
    val layer: Int,
    override val d0: Float,
  ) : BotanicalElement()

  data class Rose(
    override val id: Int,
    val x: Float,
    val y: Float,
    val radius: Float,
    val rot: Float,
    val ph1: Float,
    val ph2: Float,
    val turns: Float,
    val layer: Int,
    override val d0: Float,
  ) : BotanicalElement()
}

data class WordParams(
  val roseP: Float,
  val leafy: Float,
  val dens: Float,
  val lean: Float,
  val big: Float,
  val curvy: Float,
  val bridgeP: Float,
  var w: Float = 0.5f,
)

class LetterNode(
  val ch: Char,
  val id: Int,
  var birth: Double = 0.0,
  var tb: Double = 0.0,
  val ws: Int = 0,
  val wi: Int = 0,
  val prev: LetterNode? = null,
) {
  var els: List<BotanicalElement> = emptyList()
  var endEls: List<BotanicalElement>? = null
  var tend: List<BotanicalElement.Stem>? = null
  var cut: Double? = null
  var dead: Double? = null

  // Layout targets and animated display positions
  var tx: Float = 0f
  var ty: Float = 0f
  var tw: Float = 0f
  var line: Int = 0
  var hasPos: Boolean = false
  var x: Float = 0f
  var y: Float = 0f

  // Poster timings
  var bOffset: Double = 0.0
  var dOffset: Double = 0.0
  var cutRel: Double? = null

  // Interactive pointer lean
  var leanX: Float = 0f
  var leanY: Float = 0f
}

class Butterfly(
  var x: Float,
  var y: Float,
  var vx: Float = 0f,
  var vy: Float = 0f,
  var state: String, // "fly", "sit", "wander", "leave"
  var perchId: Int?,
  val hx: Float,
  val hy: Float,
  val t0: Double,
  var ph: Float,
  val sz: Float,
  val seed: Float,
  var ang: Float = 0f,
  var open: Float = 0.5f,
  var ex: Float = 0f,
  var ey: Float = 0f,
)

data class PerchPoint(
  val id: Int,
  val x: Float,
  val y: Float,
  val r: Float,
)

data class GiftRose(
  val nx: Float,
  val ny: Float,
  val t0: Double,
  val rot: Float,
  val roseData: BotanicalElement.Rose,
)

data class LayoutResult(
  val fontSize: Float,
  val wrapped: Boolean,
  val lineCount: Int,
)

data class PosterScene(
  val letters: List<LetterNode>,
  val fontSize: Float,
  val durationMs: Long,
  val preset: MotionPreset,
)

data class RenderConfig(
  val letters: List<LetterNode>,
  val fontSize: Float,
  val colors: PaletteColors,
  val boil: Boolean,
  val recoil: Float,
  val speed: Float = 1f,
  val witherMs: Float = 260f,
  val face: Boolean = false,
  val perchOn: Boolean = false,
  val textAll: Boolean = false,
  val warp: ((Float, Float, LetterNode) -> Pt)? = null,
  val rotw: ((BotanicalElement) -> Float)? = null,
)
