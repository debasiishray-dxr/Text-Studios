package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.garden.GardenVideoTimeline
import com.example.garden.GardenViewModel
import com.example.garden.TypeGardenUiState
import com.example.garden.VideoAnimationMode
import com.example.garden.VideoFrameRate
import com.example.garden.VideoResolution
import com.example.garden.VideoTimingMode
import kotlin.math.roundToInt
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NoirBlack
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirBorderStrong
import com.example.ui.theme.NoirCardActive
import com.example.ui.theme.NoirMuted
import com.example.ui.theme.NoirOffWhite
import com.example.ui.theme.NoirPanel
import com.example.ui.theme.NoirSubtle
import com.example.ui.theme.NoirWhite
import com.example.ui.theme.PlayfairDisplayFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoExportSheet(
  uiState: TypeGardenUiState,
  viewModel: GardenViewModel,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val ve = uiState.videoExport
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  // Deterministic preview timeline matching the exact exported video geometry & animations
  val previewTimeline = remember(
    ve.text,
    ve.mode,
    ve.seed,
    ve.timingMode,
    ve.speedMultiplier,
    ve.targetLengthSec,
    uiState.paletteIndex,
    uiState.settings,
  ) {
    GardenVideoTimeline(
      rawText = ve.text.ifBlank { "DXR" },
      mode = ve.mode,
      seed = ve.seed,
      palette = uiState.palette,
      settings = uiState.settings,
      typeface = viewModel.engine.typeface,
      width = 1280f,
      height = 720f,
      timingMode = ve.timingMode,
      speedMultiplier = ve.speedMultiplier,
      targetLengthSec = ve.targetLengthSec,
    )
  }

  var replayNonce by remember { mutableIntStateOf(0) }
  var previewTimeMs by remember { mutableDoubleStateOf(0.0) }

  // Real-time looping preview driven by display refresh
  LaunchedEffect(previewTimeline, replayNonce, ve.exporting) {
    if (ve.exporting) return@LaunchedEffect
    var startNanos = -1L
    while (true) {
      withFrameNanos { nanos ->
        if (startNanos < 0L) startNanos = nanos
        val elapsed = (nanos - startNanos) / 1_000_000.0
        previewTimeMs = elapsed % previewTimeline.durationMs.coerceAtLeast(100.0)
      }
    }
  }

  ModalBottomSheet(
    onDismissRequest = { if (!ve.exporting) onDismiss() },
    sheetState = sheetState,
    containerColor = NoirPanel,
    contentColor = NoirOffWhite,
    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 6.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = stringResource(R.string.video_export_title),
            fontFamily = PlayfairDisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            color = NoirWhite,
          )
          val durSec = String.format("%.1fs", previewTimeline.durationMs / 1000.0)
          Text(
            text = "${ve.resolution.width}×${ve.resolution.height} · ${ve.frameRate.label} · $durSec",
            fontFamily = DmMonoFontFamily,
            fontSize = 11.sp,
            color = NoirSubtle,
          )
        }
        IconButton(
          onClick = { if (!ve.exporting) onDismiss() },
          enabled = !ve.exporting,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("video_export_close_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.cd_close),
            tint = NoirMuted,
          )
        }
      }

      // Live 16:9 Animation Preview Stage
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.video_preview_label),
            fontFamily = DmMonoFontFamily,
            fontSize = 11.sp,
            letterSpacing = 0.9.sp,
            color = NoirSubtle,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallPillButton(
              label = stringResource(R.string.video_btn_replay),
              icon = Icons.Rounded.Replay,
              enabled = !ve.exporting,
              onClick = { replayNonce++ },
              testTag = "video_preview_replay_button",
            )
            SmallPillButton(
              label = "Regrow",
              icon = Icons.Rounded.Refresh,
              enabled = !ve.exporting,
              onClick = { viewModel.regrowVideoSeed() },
              testTag = "video_regrow_button",
            )
          }
        }

        val previewCd = stringResource(R.string.cd_video_preview)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .border(1.dp, NoirBorderStrong, RectangleShape)
            .clip(RectangleShape)
            .background(uiState.palette.bg)
            .testTag("video_preview_stage"),
        ) {
          Canvas(
            modifier = Modifier
              .fillMaxSize()
              .semantics { contentDescription = previewCd },
          ) {
            drawIntoCanvas { composeCanvas ->
              val native = composeCanvas.nativeCanvas
              native.save()
              val sx = size.width / previewTimeline.width
              val sy = size.height / previewTimeline.height
              native.scale(sx, sy)
              previewTimeline.drawFrame(native, previewTimeMs)
              native.restore()
            }
          }

          // Subtle playback progress line at bottom edge of preview
          val frac = (previewTimeMs / previewTimeline.durationMs.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
          LinearProgressIndicator(
            progress = { frac },
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .fillMaxWidth()
              .height(2.dp),
            color = uiState.palette.flower,
            trackColor = Color.Transparent,
          )
        }
      }

      // Text input (existing editor text or custom sentence)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.video_section_text),
            fontFamily = DmMonoFontFamily,
            fontSize = 11.sp,
            letterSpacing = 0.9.sp,
            color = NoirSubtle,
          )
          Text(
            text = stringResource(R.string.video_use_editor_text),
            fontFamily = DmMonoFontFamily,
            fontSize = 11.sp,
            color = if (ve.exporting) NoirSubtle else NoirOffWhite,
            modifier = Modifier
              .clip(CircleShape)
              .border(1.dp, NoirBorder, CircleShape)
              .clickable(enabled = !ve.exporting, role = Role.Button) {
                viewModel.useEditorTextForVideo()
              }
              .padding(horizontal = 10.dp, vertical = 5.dp)
              .testTag("video_use_editor_text_button"),
          )
        }

        var isFocused by remember { mutableStateOf(false) }
        BasicTextField(
          value = ve.text,
          onValueChange = { if (!ve.exporting) viewModel.updateVideoText(it) },
          enabled = !ve.exporting,
          singleLine = true,
          textStyle = TextStyle(
            fontFamily = PlayfairDisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = NoirWhite,
          ),
          cursorBrush = SolidColor(NoirWhite),
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(NoirBlack)
            .border(
              width = 1.dp,
              color = if (isFocused) NoirWhite else NoirBorder,
              shape = RoundedCornerShape(10.dp),
            )
            .onFocusChanged { isFocused = it.isFocused }
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag("video_text_input"),
        )
      }

      // Animation Mode (Writing / Backspace)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(R.string.video_section_mode),
          fontFamily = DmMonoFontFamily,
          fontSize = 11.sp,
          letterSpacing = 0.9.sp,
          color = NoirSubtle,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          VideoAnimationMode.entries.forEach { mode ->
            val selected = ve.mode == mode
            Column(
              modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 56.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) NoirCardActive else Color.Transparent)
                .border(1.dp, if (selected) NoirWhite else NoirBorder, RoundedCornerShape(10.dp))
                .clickable(enabled = !ve.exporting, role = Role.RadioButton) {
                  viewModel.selectVideoMode(mode)
                }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("video_mode_${mode.id}"),
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Text(
                text = mode.label,
                fontFamily = DmMonoFontFamily,
                fontSize = 13.sp,
                color = NoirWhite,
              )
              Text(
                text = mode.subtitle,
                fontFamily = DmMonoFontFamily,
                fontSize = 10.sp,
                color = NoirSubtle,
              )
            }
          }
        }
      }

      // Speed / Video Length Mode
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = stringResource(R.string.video_section_timing),
          fontFamily = DmMonoFontFamily,
          fontSize = 11.sp,
          letterSpacing = 0.9.sp,
          color = NoirSubtle,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          VideoTimingMode.entries.forEach { tMode ->
            OptionChip(
              label = tMode.label,
              selected = ve.timingMode == tMode,
              enabled = !ve.exporting,
              onClick = { viewModel.selectVideoTimingMode(tMode) },
              testTag = "video_timing_${tMode.id}",
              modifier = Modifier.weight(1f),
            )
          }
        }

        if (ve.timingMode == VideoTimingMode.SPEED) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Playback speed",
                fontFamily = DmMonoFontFamily,
                fontSize = 12.sp,
                color = NoirOffWhite,
              )
              Text(
                text = String.format("%.2fx · %.1fs", ve.speedMultiplier, previewTimeline.durationMs / 1000.0),
                fontFamily = DmMonoFontFamily,
                fontSize = 12.sp,
                color = NoirSubtle,
              )
            }
            Slider(
              value = ve.speedMultiplier,
              onValueChange = { raw ->
                val snapped = (raw * 20f).roundToInt() / 20f
                viewModel.updateVideoSpeed(snapped)
              },
              valueRange = 0.5f..2.5f,
              enabled = !ve.exporting,
              modifier = Modifier.testTag("video_speed_slider"),
              colors = SliderDefaults.colors(
                thumbColor = NoirWhite,
                activeTrackColor = NoirWhite,
                inactiveTrackColor = NoirBorder,
              ),
            )
          }
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Target duration",
                fontFamily = DmMonoFontFamily,
                fontSize = 12.sp,
                color = NoirOffWhite,
              )
              Text(
                text = String.format("%.1fs", ve.targetLengthSec),
                fontFamily = DmMonoFontFamily,
                fontSize = 12.sp,
                color = NoirSubtle,
              )
            }
            Slider(
              value = ve.targetLengthSec,
              onValueChange = { raw ->
                val snapped = (raw * 2f).roundToInt() / 2f
                viewModel.updateVideoTargetLength(snapped)
              },
              valueRange = 2f..15f,
              enabled = !ve.exporting,
              modifier = Modifier.testTag("video_length_slider"),
              colors = SliderDefaults.colors(
                thumbColor = NoirWhite,
                activeTrackColor = NoirWhite,
                inactiveTrackColor = NoirBorder,
              ),
            )
          }
        }
      }

      // Garden Physics (Density & Cut Recoil)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(R.string.video_section_physics),
          fontFamily = DmMonoFontFamily,
          fontSize = 11.sp,
          letterSpacing = 0.9.sp,
          color = NoirSubtle,
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(R.string.tune_density),
              fontFamily = DmMonoFontFamily,
              fontSize = 12.sp,
              color = NoirOffWhite,
            )
            Text(
              text = String.format("%.1fx", uiState.settings.density),
              fontFamily = DmMonoFontFamily,
              fontSize = 12.sp,
              color = NoirSubtle,
            )
          }
          Slider(
            value = uiState.settings.density,
            onValueChange = {
              val snapped = (it * 10f).roundToInt() / 10f
              viewModel.updateSettings(uiState.settings.copy(density = snapped))
            },
            valueRange = 0.5f..1.6f,
            steps = 10,
            enabled = !ve.exporting,
            modifier = Modifier.testTag("video_density_slider"),
            colors = SliderDefaults.colors(
              thumbColor = NoirWhite,
              activeTrackColor = NoirWhite,
              inactiveTrackColor = NoirBorder,
            ),
          )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(R.string.tune_recoil),
              fontFamily = DmMonoFontFamily,
              fontSize = 12.sp,
              color = NoirOffWhite,
            )
            Text(
              text = "${uiState.settings.recoil.roundToInt()} px",
              fontFamily = DmMonoFontFamily,
              fontSize = 12.sp,
              color = NoirSubtle,
            )
          }
          Slider(
            value = uiState.settings.recoil,
            onValueChange = {
              viewModel.updateSettings(uiState.settings.copy(recoil = it.roundToInt().toFloat()))
            },
            valueRange = 0f..80f,
            enabled = !ve.exporting,
            modifier = Modifier.testTag("video_recoil_slider"),
            colors = SliderDefaults.colors(
              thumbColor = NoirWhite,
              activeTrackColor = NoirWhite,
              inactiveTrackColor = NoirBorder,
            ),
          )
        }
      }

      // Resolution & Frame Rate Settings
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = stringResource(R.string.video_section_resolution),
            fontFamily = DmMonoFontFamily,
            fontSize = 11.sp,
            letterSpacing = 0.9.sp,
            color = NoirSubtle,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            VideoResolution.entries.forEach { res ->
              val selected = ve.resolution == res
              OptionChip(
                label = res.label,
                selected = selected,
                enabled = !ve.exporting,
                onClick = { viewModel.selectVideoResolution(res) },
                testTag = "video_res_${res.tag}",
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = stringResource(R.string.video_section_fps),
            fontFamily = DmMonoFontFamily,
            fontSize = 11.sp,
            letterSpacing = 0.9.sp,
            color = NoirSubtle,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            VideoFrameRate.entries.forEach { fr ->
              val selected = ve.frameRate == fr
              OptionChip(
                label = "${fr.fps} FPS",
                selected = selected,
                enabled = !ve.exporting,
                onClick = { viewModel.selectVideoFrameRate(fr) },
                testTag = "video_fps_${fr.fps}",
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }

      // Encoding progress bar
      if (ve.exporting) {
        LinearProgressIndicator(
          progress = { (ve.progressPct / 100f).coerceIn(0f, 1f) },
          modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape),
          color = NoirWhite,
          trackColor = NoirBorder,
        )
      }

      // Export MP4 CTA
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = 48.dp)
          .clip(CircleShape)
          .background(if (ve.exporting) NoirWhite.copy(alpha = 0.55f) else NoirWhite)
          .clickable(enabled = !ve.exporting, role = Role.Button) {
            viewModel.exportAnimationMp4(context)
          }
          .padding(horizontal = 16.dp, vertical = 12.dp)
          .testTag("video_export_start_button"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Rounded.Movie,
          contentDescription = null,
          tint = NoirBlack,
          modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.size(8.dp))
        Text(
          text = if (ve.exporting) "Encoding ${ve.progressPct}%…" else stringResource(R.string.video_btn_export),
          fontFamily = DmMonoFontFamily,
          fontWeight = FontWeight.Medium,
          fontSize = 12.sp,
          color = NoirBlack,
        )
      }

      // Share button after successful save
      if (ve.lastExportedPath != null && !ve.exporting) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .clip(CircleShape)
            .border(1.dp, NoirBorderStrong, CircleShape)
            .clickable(role = Role.Button) { viewModel.shareLastExportedMp4(context) }
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("video_export_share_button"),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.Share,
            contentDescription = null,
            tint = NoirOffWhite,
            modifier = Modifier.size(15.dp),
          )
          Spacer(Modifier.size(8.dp))
          Text(
            text = stringResource(R.string.video_btn_share),
            fontFamily = DmMonoFontFamily,
            fontSize = 12.sp,
            color = NoirOffWhite,
          )
        }
      }

      if (ve.statusMessage.isNotEmpty()) {
        Text(
          text = ve.statusMessage,
          fontFamily = DmMonoFontFamily,
          fontSize = 11.sp,
          color = NoirSubtle,
          modifier = Modifier.testTag("video_export_status"),
        )
      }
    }
  }
}

@Composable
private fun OptionChip(
  label: String,
  selected: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .defaultMinSize(minHeight = 42.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(if (selected) NoirCardActive else Color.Transparent)
      .border(1.dp, if (selected) NoirWhite else NoirBorder, RoundedCornerShape(10.dp))
      .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 10.dp)
      .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      fontFamily = DmMonoFontFamily,
      fontSize = 12.sp,
      color = if (selected) NoirWhite else NoirMuted,
    )
  }
}

@Composable
private fun SmallPillButton(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  enabled: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    shape = CircleShape,
    color = Color.Transparent,
    border = BorderStroke(1.dp, NoirBorder),
    modifier = Modifier
      .clip(CircleShape)
      .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
      .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = NoirMuted,
        modifier = Modifier.size(13.dp),
      )
      Text(
        text = label,
        fontFamily = DmMonoFontFamily,
        fontSize = 11.sp,
        color = NoirMuted,
      )
    }
  }
}
