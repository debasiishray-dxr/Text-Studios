package com.example.garden

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Surface
import androidx.core.content.FileProvider
import java.io.File
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class VideoExportResult(
  val fileName: String,
  val savedToMovies: Boolean,
  val frameCount: Int,
  val cacheFile: File,
)

object GardenMp4Encoder {

  private const val MIME_AVC = MediaFormat.MIMETYPE_VIDEO_AVC
  private const val TIMEOUT_US = 10_000L

  private fun candidateAvcEncoders(): List<String> {
    val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
    val hw = ArrayList<String>()
    val sw = ArrayList<String>()
    for (info in list.codecInfos) {
      if (!info.isEncoder) continue
      if (info.supportedTypes.none { it.equals(MIME_AVC, ignoreCase = true) }) continue
      val caps = runCatching { info.getCapabilitiesForType(MIME_AVC) }.getOrNull() ?: continue
      val supportsSurface = caps.colorFormats.any {
        it == MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
      }
      if (!supportsSurface) continue
      val name = info.name
      val isSoftware = name.startsWith("OMX.google.", ignoreCase = true) ||
        name.startsWith("c2.android.", ignoreCase = true)
      if (isSoftware) sw.add(name) else hw.add(name)
    }
    return hw + sw
  }

  private fun bitrateFor(resolution: VideoResolution, frameRate: VideoFrameRate): Int =
    when (resolution) {
      VideoResolution.HD_720P -> if (frameRate == VideoFrameRate.FPS_60) 10_000_000 else 7_000_000
      VideoResolution.FHD_1080P -> if (frameRate == VideoFrameRate.FPS_60) 16_000_000 else 12_000_000
    }

  private fun openConfiguredEncoder(format: MediaFormat): Pair<MediaCodec, Surface> {
    var lastError: Throwable? = null
    val candidates = candidateAvcEncoders()
    for (name in candidates) {
      var codec: MediaCodec? = null
      try {
        codec = MediaCodec.createByCodecName(name)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val surface = codec.createInputSurface()
        codec.start()
        return codec to surface
      } catch (t: Throwable) {
        lastError = t
        runCatching { codec?.release() }
      }
    }
    val fallback = MediaCodec.createEncoderByType(MIME_AVC)
    try {
      fallback.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
      val surface = fallback.createInputSurface()
      fallback.start()
      return fallback to surface
    } catch (t: Throwable) {
      runCatching { fallback.release() }
      throw lastError ?: t
    }
  }

  suspend fun exportMp4(
    context: Context,
    timeline: GardenVideoTimeline,
    resolution: VideoResolution,
    frameRate: VideoFrameRate,
    baseName: String,
    onProgress: (Int) -> Unit,
  ): VideoExportResult = withContext(Dispatchers.Default) {
    val width = resolution.width
    val height = resolution.height
    val fps = frameRate.fps
    val totalFrames = ceil((timeline.durationMs / 1000.0) * fps).toInt().coerceAtLeast(1)

    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val fileName = "$baseName.mp4"
    val outFile = File(exportDir, fileName)
    if (outFile.exists()) outFile.delete()

    val format = MediaFormat.createVideoFormat(MIME_AVC, width, height).apply {
      setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
      setInteger(MediaFormat.KEY_BIT_RATE, bitrateFor(resolution, frameRate))
      setInteger(MediaFormat.KEY_FRAME_RATE, fps)
      setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
      }
    }

    val (encoder, inputSurface) = openConfiguredEncoder(format)
    var muxer: MediaMuxer? = null
    var muxerStarted = false
    var videoTrackIndex = -1
    var emittedFrames = 0L
    val bufferInfo = MediaCodec.BufferInfo()

    fun drainEncoder(endOfStream: Boolean) {
      if (endOfStream) {
        encoder.signalEndOfInputStream()
      }
      while (true) {
        val status = encoder.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
        when {
          status == MediaCodec.INFO_TRY_AGAIN_LATER -> {
            if (!endOfStream) break
          }

          status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
            if (!muxerStarted) {
              val m = muxer ?: error("Muxer not initialized")
              videoTrackIndex = m.addTrack(encoder.outputFormat)
              m.start()
              muxerStarted = true
            }
          }

          status >= 0 -> {
            val encodedData = encoder.getOutputBuffer(status)
            if (encodedData != null) {
              val isCodecConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
              if (isCodecConfig) {
                bufferInfo.size = 0
              }
              if (bufferInfo.size > 0 && muxerStarted) {
                encodedData.position(bufferInfo.offset)
                encodedData.limit(bufferInfo.offset + bufferInfo.size)
                // Assign exact deterministic CFR timestamp so playback speed is exact at 30/60 FPS
                bufferInfo.presentationTimeUs = emittedFrames * 1_000_000L / fps
                emittedFrames++
                muxer?.writeSampleData(videoTrackIndex, encodedData, bufferInfo)
              }
            }
            encoder.releaseOutputBuffer(status, false)
            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
              break
            }
          }
        }
      }
    }

    try {
      muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

      for (i in 0 until totalFrames) {
        coroutineContext.ensureActive()
        val timeMs = i * (1000.0 / fps)
        val canvas = inputSurface.lockCanvas(null)
        try {
          timeline.drawFrame(canvas, timeMs)
        } finally {
          inputSurface.unlockCanvasAndPost(canvas)
        }
        drainEncoder(endOfStream = false)

        if (i % 4 == 0 || i == totalFrames - 1) {
          val pct = (((i + 1).toFloat() / totalFrames) * 100f).toInt().coerceIn(0, 100)
          withContext(Dispatchers.Main) { onProgress(pct) }
        }
      }

      drainEncoder(endOfStream = true)
    } finally {
      runCatching { encoder.stop() }
      runCatching { encoder.release() }
      runCatching { inputSurface.release() }
      if (muxerStarted) {
        runCatching { muxer?.stop() }
      }
      runCatching { muxer?.release() }
    }

    val savedToMovies = withContext(Dispatchers.IO) {
      saveVideoToMediaStore(context, fileName, outFile)
    }

    VideoExportResult(
      fileName = fileName,
      savedToMovies = savedToMovies,
      frameCount = totalFrames,
      cacheFile = outFile,
    )
  }

  private fun saveVideoToMediaStore(context: Context, fileName: String, sourceFile: File): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    return runCatching {
      val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/TextStudios")
        put(MediaStore.Video.Media.IS_PENDING, 1)
      }
      val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        ?: return false
      context.contentResolver.openOutputStream(uri)?.use { out ->
        sourceFile.inputStream().use { input -> input.copyTo(out) }
      }
      values.clear()
      values.put(MediaStore.Video.Media.IS_PENDING, 0)
      context.contentResolver.update(uri, values, null, null)
      true
    }.getOrDefault(false)
  }

  fun shareVideo(context: Context, file: File, chooserTitle: String) {
    val uri = FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      file,
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "video/mp4"
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(intent, chooserTitle).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
  }
}
