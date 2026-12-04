package com.example.garden

import android.app.Application
import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import kotlin.random.Random
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VideoExportUiState(
  val isOpen: Boolean = false,
  val text: String = "DXR",
  val mode: VideoAnimationMode = VideoAnimationMode.WRITING,
  val resolution: VideoResolution = VideoResolution.HD_720P,
  val frameRate: VideoFrameRate = VideoFrameRate.FPS_30,
  val timingMode: VideoTimingMode = VideoTimingMode.SPEED,
  val speedMultiplier: Float = 1f,
  val targetLengthSec: Float = 5f,
  val seed: Int = 7,
  val exporting: Boolean = false,
  val progressPct: Int = 0,
  val statusMessage: String = "",
  val lastExportedPath: String? = null,
)

data class TypeGardenUiState(
  val mode: AppMode = AppMode.TYPE,
  val paletteIndex: Int = 0,
  val posterText: String = "in bloom",
  val preset: MotionPreset = MotionPreset.BREATHE,
  val seed: Int = 7,
  val settings: GardenSettings = GardenSettings(),
  val showTuneSheet: Boolean = false,
  val exportBusy: Boolean = false,
  val statusMessage: String = "",
  val typeToast: String = "",
  val videoExport: VideoExportUiState = VideoExportUiState(),
) {
  val palette: GardenPalette get() = GardenPalettes.ALL[paletteIndex.coerceIn(0, GardenPalettes.ALL.lastIndex)]
}

class GardenViewModel(application: Application) : AndroidViewModel(application) {

  companion object {
    const val SENTINEL = "\u200B"
  }

  val engine: GardenEngine

  private val _uiState = MutableStateFlow(TypeGardenUiState())
  val uiState: StateFlow<TypeGardenUiState> = _uiState.asStateFlow()

  private var introJob: Job? = null
  private var toastJob: Job? = null
  private var lastFieldValue: String = SENTINEL

  init {
    val rawTf = ResourcesCompat.getFont(application, R.font.playfair_display) ?: Typeface.SERIF
    val boldTf = Typeface.create(rawTf, Typeface.BOLD)
    engine = GardenEngine(boldTf)
    val initial = _uiState.value
    engine.palette = initial.palette
    engine.settings = initial.settings
    engine.buildPoster(initial.posterText, initial.preset, initial.seed)
    startIntroBloom()
  }

  private fun startIntroBloom() {
    introJob?.cancel()
    introJob = viewModelScope.launch {
      delay(350L)
      val intro = "DXR"
      for (ch in intro) {
        if (_uiState.value.mode != AppMode.TYPE) break
        engine.addChar(ch)
        delay(145L)
      }
    }
  }

  fun cancelIntro() {
    introJob?.cancel()
    introJob = null
  }

  // Mirrors the hidden TextField sentinel diff logic from Type Garden so soft keyboards
  // (including Gboard predictions, swipe words, backspace, and Return) work cleanly.
  fun onTextFieldChanged(newValue: String): String {
    cancelIntro()
    val old = lastFieldValue
    var p = 0
    while (p < old.length && p < newValue.length && old[p] == newValue[p]) p++
    var dels = old.length - p
    if (p == 0 && old.startsWith(SENTINEL) && old.length > 1) {
      dels -= 1
    }
    if (old == SENTINEL && newValue.isEmpty()) {
      // Backspace pressed on sentinel
      dels = 1
    }
    repeat(dels.coerceAtLeast(0)) {
      engine.witherLast()
    }
    for (ch in newValue.substring(p)) {
      if (ch == SENTINEL[0]) continue
      if (ch == '\n' || ch == '\r') {
        engine.clear()
      } else {
        engine.addChar(ch)
      }
    }
    lastFieldValue = SENTINEL
    return SENTINEL
  }

  fun onHardwareBackspace() {
    cancelIntro()
    engine.witherLast()
  }

  fun onHardwareEnter() {
    cancelIntro()
    engine.clear()
  }

  fun onHardwareChar(ch: Char) {
    cancelIntro()
    engine.addChar(ch)
  }

  fun setMode(mode: AppMode) {
    val cur = _uiState.value
    if (cur.mode == mode) return
    cancelIntro()
    if (mode == AppMode.POSTER) {
      val live = engine.liveText()
      val nextText = live.ifEmpty { cur.posterText }
      _uiState.update { it.copy(mode = AppMode.POSTER, posterText = nextText, showTuneSheet = false) }
      engine.buildPoster(nextText, cur.preset, cur.seed)
    } else {
      _uiState.update { it.copy(mode = AppMode.TYPE) }
    }
  }

  fun selectPalette(index: Int) {
    val clamped = index.coerceIn(0, GardenPalettes.ALL.lastIndex)
    val pal = GardenPalettes.ALL[clamped]
    engine.palette = pal
    _uiState.update { it.copy(paletteIndex = clamped) }
  }

  fun updatePosterText(text: String) {
    val clean = text.take(40)
    _uiState.update { it.copy(posterText = clean) }
    val cur = _uiState.value
    engine.buildPoster(clean, cur.preset, cur.seed)
  }

  fun selectPreset(preset: MotionPreset) {
    _uiState.update { it.copy(preset = preset) }
    val cur = _uiState.value
    engine.buildPoster(cur.posterText, preset, cur.seed)
  }

  fun regrowPoster() {
    val newSeed = Random.nextInt(1, 1_000_000)
    _uiState.update { it.copy(seed = newSeed) }
    val cur = _uiState.value
    engine.buildPoster(cur.posterText, cur.preset, newSeed)
  }

  fun toggleTuneSheet(show: Boolean) {
    _uiState.update { it.copy(showTuneSheet = show) }
  }

  fun updateSettings(settings: GardenSettings) {
    engine.settings = settings
    _uiState.update { it.copy(settings = settings) }
    val cur = _uiState.value
    if (cur.mode == AppMode.POSTER) {
      engine.buildPoster(cur.posterText, cur.preset, cur.seed)
    }
  }

  private fun showTypeToast(msg: String) {
    toastJob?.cancel()
    _uiState.update { it.copy(typeToast = msg) }
    toastJob = viewModelScope.launch {
      delay(2400L)
      _uiState.update { it.copy(typeToast = "") }
    }
  }

  private fun posterFileBaseName(): String {
    val s = _uiState.value
    val slug = s.posterText.trim()
      .lowercase()
      .replace(Regex("[^a-z0-9]+"), "-")
      .trim('-')
      .take(24)
      .ifEmpty { "loop" }
    return "garden-$slug-${s.preset.id}"
  }

  fun exportTypePng(context: Context) {
    if (_uiState.value.exportBusy) return
    viewModelScope.launch {
      _uiState.update { it.copy(exportBusy = true) }
      try {
        val bmp = engine.renderTypeBitmap()
        GardenExporter.exportPng(
          context = context,
          bitmap = bmp,
          baseName = "type-garden",
          chooserTitle = context.getString(R.string.share_garden_title),
        )
        showTypeToast(context.getString(R.string.status_saved_png))
      } catch (t: Throwable) {
        showTypeToast(context.getString(R.string.status_export_failed, t.localizedMessage ?: "error"))
      } finally {
        _uiState.update { it.copy(exportBusy = false) }
      }
    }
  }

  fun exportTypeSvg(context: Context) {
    if (_uiState.value.exportBusy) return
    viewModelScope.launch {
      _uiState.update { it.copy(exportBusy = true) }
      try {
        val svg = engine.renderTypeSvg()
        GardenExporter.exportSvg(
          context = context,
          svgContent = svg,
          baseName = "type-garden",
          chooserTitle = context.getString(R.string.share_garden_title),
        )
        showTypeToast(context.getString(R.string.status_saved_svg))
      } catch (t: Throwable) {
        showTypeToast(context.getString(R.string.status_export_failed, t.localizedMessage ?: "error"))
      } finally {
        _uiState.update { it.copy(exportBusy = false) }
      }
    }
  }

  fun exportPosterPng(context: Context) {
    if (_uiState.value.exportBusy) return
    viewModelScope.launch {
      _uiState.update { it.copy(exportBusy = true, statusMessage = "Rendering 1440×1080 PNG…") }
      try {
        val bmp = engine.renderPosterBitmap()
        GardenExporter.exportPng(
          context = context,
          bitmap = bmp,
          baseName = posterFileBaseName(),
          chooserTitle = context.getString(R.string.share_garden_title),
        )
        _uiState.update { it.copy(statusMessage = "Saved 1440×1080 (4:3) PNG") }
      } catch (t: Throwable) {
        _uiState.update {
          it.copy(statusMessage = context.getString(R.string.status_export_failed, t.localizedMessage ?: "error"))
        }
      } finally {
        _uiState.update { it.copy(exportBusy = false) }
      }
    }
  }

  fun exportPosterSvg(context: Context) {
    if (_uiState.value.exportBusy) return
    viewModelScope.launch {
      _uiState.update { it.copy(exportBusy = true, statusMessage = "Building vector SVG…") }
      try {
        val svg = engine.renderPosterSvg()
        GardenExporter.exportSvg(
          context = context,
          svgContent = svg,
          baseName = posterFileBaseName(),
          chooserTitle = context.getString(R.string.share_garden_title),
        )
        _uiState.update { it.copy(statusMessage = "Saved 1440×1080 (4:3) SVG") }
      } catch (t: Throwable) {
        _uiState.update {
          it.copy(statusMessage = context.getString(R.string.status_export_failed, t.localizedMessage ?: "error"))
        }
      } finally {
        _uiState.update { it.copy(exportBusy = false) }
      }
    }
  }

  fun exportPosterFramesZip(context: Context) {
    if (_uiState.value.exportBusy) return
    viewModelScope.launch {
      _uiState.update { it.copy(exportBusy = true, statusMessage = context.getString(R.string.status_rendering_frames)) }
      try {
        val count = GardenExporter.exportPosterFramesZip(
          context = context,
          engine = engine,
          baseName = posterFileBaseName(),
          chooserTitle = context.getString(R.string.share_garden_title),
          onProgress = { pct ->
            _uiState.update { it.copy(statusMessage = "Rendering $pct%") }
          },
        )
        _uiState.update { it.copy(statusMessage = "Saved $count PNG frames · 30 fps") }
      } catch (t: Throwable) {
        _uiState.update {
          it.copy(statusMessage = context.getString(R.string.status_export_failed, t.localizedMessage ?: "error"))
        }
      } finally {
        _uiState.update { it.copy(exportBusy = false) }
      }
    }
  }

  // ---------- Text-to-Animation MP4 Video Export ----------

  fun currentEditorText(): String {
    val cur = _uiState.value
    val fromType = engine.liveText()
    return when (cur.mode) {
      AppMode.TYPE -> fromType.ifEmpty { cur.posterText.ifEmpty { "DXR" } }
      AppMode.POSTER -> cur.posterText.ifEmpty { fromType.ifEmpty { "DXR" } }
    }
  }

  fun openVideoExport() {
    cancelIntro()
    val seedText = currentEditorText().take(60)
    _uiState.update { state ->
      state.copy(
        showTuneSheet = false,
        videoExport = state.videoExport.copy(
          isOpen = true,
          text = seedText,
          statusMessage = "",
          progressPct = 0,
          lastExportedPath = null,
        ),
      )
    }
  }

  fun closeVideoExport() {
    if (_uiState.value.videoExport.exporting) return
    _uiState.update { it.copy(videoExport = it.videoExport.copy(isOpen = false)) }
  }

  fun updateVideoText(text: String) {
    val clean = text.replace('\n', ' ').replace('\r', ' ').take(60)
    _uiState.update {
      it.copy(videoExport = it.videoExport.copy(text = clean, statusMessage = "", lastExportedPath = null))
    }
  }

  fun useEditorTextForVideo() {
    updateVideoText(currentEditorText())
  }

  fun selectVideoMode(mode: VideoAnimationMode) {
    _uiState.update {
      it.copy(videoExport = it.videoExport.copy(mode = mode, statusMessage = "", lastExportedPath = null))
    }
  }

  fun selectVideoResolution(resolution: VideoResolution) {
    _uiState.update {
      it.copy(videoExport = it.videoExport.copy(resolution = resolution, statusMessage = "", lastExportedPath = null))
    }
  }

  fun selectVideoFrameRate(frameRate: VideoFrameRate) {
    _uiState.update {
      it.copy(videoExport = it.videoExport.copy(frameRate = frameRate, statusMessage = "", lastExportedPath = null))
    }
  }

  fun selectVideoTimingMode(timingMode: VideoTimingMode) {
    _uiState.update {
      it.copy(videoExport = it.videoExport.copy(timingMode = timingMode, statusMessage = "", lastExportedPath = null))
    }
  }

  fun updateVideoSpeed(speed: Float) {
    val clamped = speed.coerceIn(0.5f, 2.5f)
    _uiState.update {
      it.copy(videoExport = it.videoExport.copy(speedMultiplier = clamped, statusMessage = "", lastExportedPath = null))
    }
  }

  fun updateVideoTargetLength(seconds: Float) {
    val clamped = seconds.coerceIn(2f, 15f)
    _uiState.update {
      it.copy(videoExport = it.videoExport.copy(targetLengthSec = clamped, statusMessage = "", lastExportedPath = null))
    }
  }

  fun regrowVideoSeed() {
    val newSeed = Random.nextInt(1, 1_000_000)
    _uiState.update {
      it.copy(videoExport = it.videoExport.copy(seed = newSeed, statusMessage = "", lastExportedPath = null))
    }
  }

  private fun videoFileBaseName(ve: VideoExportUiState): String {
    val slug = ve.text.trim()
      .lowercase()
      .replace(Regex("[^a-z0-9]+"), "-")
      .trim('-')
      .take(20)
      .ifEmpty { "dxr" }
    return "text-studios-$slug-${ve.mode.id}-${ve.resolution.tag}-${ve.frameRate.fps}fps"
  }

  fun exportAnimationMp4(context: Context) {
    val cur = _uiState.value
    val ve = cur.videoExport
    if (ve.exporting || cur.exportBusy) return

    viewModelScope.launch {
      _uiState.update {
        it.copy(
          videoExport = it.videoExport.copy(
            exporting = true,
            progressPct = 0,
            statusMessage = "Encoding 0% · ${ve.resolution.width}×${ve.resolution.height} · ${ve.frameRate.label}",
            lastExportedPath = null,
          ),
        )
      }
      try {
        val timeline = GardenVideoTimeline(
          rawText = ve.text.ifBlank { "DXR" },
          mode = ve.mode,
          seed = ve.seed,
          palette = cur.palette,
          settings = cur.settings,
          typeface = engine.typeface,
          width = ve.resolution.width.toFloat(),
          height = ve.resolution.height.toFloat(),
          timingMode = ve.timingMode,
          speedMultiplier = ve.speedMultiplier,
          targetLengthSec = ve.targetLengthSec,
        )
        val result = GardenMp4Encoder.exportMp4(
          context = context,
          timeline = timeline,
          resolution = ve.resolution,
          frameRate = ve.frameRate,
          baseName = videoFileBaseName(ve),
          onProgress = { pct ->
            _uiState.update {
              it.copy(
                videoExport = it.videoExport.copy(
                  progressPct = pct,
                  statusMessage = "Encoding $pct% · ${ve.resolution.width}×${ve.resolution.height} · ${ve.frameRate.label}",
                ),
              )
            }
          },
        )
        val savedNote = if (result.savedToMovies) {
          "Saved to Movies/TextStudios/${result.fileName}"
        } else {
          "Exported ${result.fileName} (${result.frameCount} frames)"
        }
        _uiState.update {
          it.copy(
            videoExport = it.videoExport.copy(
              exporting = false,
              progressPct = 100,
              statusMessage = savedNote,
              lastExportedPath = result.cacheFile.absolutePath,
            ),
          )
        }
        if (!result.savedToMovies) {
          GardenMp4Encoder.shareVideo(context, result.cacheFile, context.getString(R.string.share_video_title))
        }
      } catch (t: Throwable) {
        _uiState.update {
          it.copy(
            videoExport = it.videoExport.copy(
              exporting = false,
              progressPct = 0,
              statusMessage = context.getString(R.string.status_export_failed, t.localizedMessage ?: "codec error"),
            ),
          )
        }
      }
    }
  }

  fun shareLastExportedMp4(context: Context) {
    val path = _uiState.value.videoExport.lastExportedPath ?: return
    val file = java.io.File(path)
    if (file.exists()) {
      GardenMp4Encoder.shareVideo(context, file, context.getString(R.string.share_video_title))
    }
  }
}
