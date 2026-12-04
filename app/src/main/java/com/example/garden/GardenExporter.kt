package com.example.garden

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object GardenExporter {

  private fun exportCacheDir(context: Context): File =
    File(context.cacheDir, "exports").apply { mkdirs() }

  private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
    val uri = FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      file,
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = mimeType
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(intent, chooserTitle).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
  }

  private fun saveToMediaStorePictures(context: Context, fileName: String, bytes: ByteArray) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
    val values = ContentValues().apply {
      put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
      put(MediaStore.Images.Media.MIME_TYPE, "image/png")
      put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/TypeGarden")
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
      ?: return
    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
  }

  private fun saveToMediaStoreDownloads(
    context: Context,
    fileName: String,
    mimeType: String,
    bytes: ByteArray,
  ) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
    val values = ContentValues().apply {
      put(MediaStore.Downloads.DISPLAY_NAME, fileName)
      put(MediaStore.Downloads.MIME_TYPE, mimeType)
      put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/TypeGarden")
    }
    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
      ?: return
    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
  }

  suspend fun exportPng(
    context: Context,
    bitmap: Bitmap,
    baseName: String,
    chooserTitle: String,
  ): String = withContext(Dispatchers.IO) {
    val fileName = "$baseName.png"
    val baos = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
    bitmap.recycle()
    val bytes = baos.toByteArray()

    runCatching { saveToMediaStorePictures(context, fileName, bytes) }
    val outFile = File(exportCacheDir(context), fileName)
    FileOutputStream(outFile).use { it.write(bytes) }

    withContext(Dispatchers.Main) {
      shareFile(context, outFile, "image/png", chooserTitle)
    }
    fileName
  }

  suspend fun exportSvg(
    context: Context,
    svgContent: String,
    baseName: String,
    chooserTitle: String,
  ): String = withContext(Dispatchers.IO) {
    val fileName = "$baseName.svg"
    val bytes = svgContent.toByteArray(Charsets.UTF_8)

    runCatching { saveToMediaStoreDownloads(context, fileName, "image/svg+xml", bytes) }
    val outFile = File(exportCacheDir(context), fileName)
    FileOutputStream(outFile).use { it.write(bytes) }

    withContext(Dispatchers.Main) {
      shareFile(context, outFile, "image/svg+xml", chooserTitle)
    }
    fileName
  }

  suspend fun exportPosterFramesZip(
    context: Context,
    engine: GardenEngine,
    baseName: String,
    chooserTitle: String,
    onProgress: (Int) -> Unit,
  ): Int = withContext(Dispatchers.Default) {
    val durationMs = engine.currentPosterDurationMs()
    val totalFrames = ((durationMs / 1000.0) * 30.0).toInt().coerceAtLeast(1)
    val fileName = "$baseName-frames.zip"
    val outFile = File(exportCacheDir(context), fileName)
    val pngBuf = ByteArrayOutputStream(256 * 1024)

    ZipOutputStream(FileOutputStream(outFile)).use { zos ->
      for (i in 0 until totalFrames) {
        val timeMs = i * (1000.0 / 30.0)
        val bmp = engine.renderPosterBitmap(timeMs)
        pngBuf.reset()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, pngBuf)
        bmp.recycle()

        val entryName = "frame_%04d.png".format(i + 1)
        zos.putNextEntry(ZipEntry(entryName))
        zos.write(pngBuf.toByteArray())
        zos.closeEntry()

        if (i % 5 == 0 || i == totalFrames - 1) {
          val pct = (((i + 1).toFloat() / totalFrames) * 100f).toInt()
          withContext(Dispatchers.Main) { onProgress(pct) }
        }
      }
    }

    withContext(Dispatchers.IO) {
      runCatching {
        saveToMediaStoreDownloads(context, fileName, "application/zip", outFile.readBytes())
      }
    }

    withContext(Dispatchers.Main) {
      shareFile(context, outFile, "application/zip", chooserTitle)
    }
    totalFrames
  }
}
