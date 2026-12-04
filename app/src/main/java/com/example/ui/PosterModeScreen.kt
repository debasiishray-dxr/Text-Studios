package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.garden.AppMode
import com.example.garden.GardenPalette
import com.example.garden.GardenPalettes
import com.example.garden.GardenViewModel
import com.example.garden.MotionPreset
import com.example.garden.TypeGardenUiState
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NoirBlack
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirBorderStrong
import com.example.ui.theme.NoirBorderSubtle
import com.example.ui.theme.NoirCardActive
import com.example.ui.theme.NoirOffWhite
import com.example.ui.theme.NoirPanel
import com.example.ui.theme.NoirSubtle
import com.example.ui.theme.NoirWhite
import com.example.ui.theme.PlayfairDisplayFontFamily

@Composable
fun PosterModeScreen(
  uiState: TypeGardenUiState,
  viewModel: GardenViewModel,
  modifier: Modifier = Modifier,
) {
  BackHandler {
    viewModel.setMode(AppMode.TYPE)
  }

  var frameTick by remember { mutableLongStateOf(0L) }
  LaunchedEffect(Unit) {
    while (true) {
      withFrameNanos { nanos ->
        if (!uiState.exportBusy) {
          frameTick = nanos
        }
      }
    }
  }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .background(Color(0xFF0E0E11))
      .imePadding(),
  ) {
    val isWide = maxWidth >= 720.dp

    if (isWide) {
      Row(modifier = Modifier.fillMaxSize()) {
        PosterControlsPanel(
          uiState = uiState,
          viewModel = viewModel,
          modifier = Modifier
            .width(340.dp)
            .fillMaxHeight()
            .background(NoirPanel)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 20.dp),
        )
        VerticalDivider(thickness = 1.dp, color = NoirBorderSubtle)
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .navigationBarsPadding()
            .padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          PosterStageCanvas(
            frameTick = frameTick,
            viewModel = viewModel,
            modifier = Modifier
              .widthIn(max = 680.dp)
              .fillMaxWidth()
              .aspectRatio(4f / 3f),
          )
        }
      }
    } else {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState()),
      ) {
        // Framed 4:3 preview stage on top in outer dark studio surround
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 16.dp),
          contentAlignment = Alignment.Center,
        ) {
          PosterStageCanvas(
            frameTick = frameTick,
            viewModel = viewModel,
            modifier = Modifier
              .widthIn(max = 560.dp)
              .fillMaxWidth()
              .aspectRatio(4f / 3f),
          )
        }

        HorizontalDivider(thickness = 1.dp, color = NoirBorderSubtle)

        PosterControlsPanel(
          uiState = uiState,
          viewModel = viewModel,
          modifier = Modifier
            .fillMaxWidth()
            .background(NoirPanel)
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 20.dp),
        )
      }
    }
  }
}

@Composable
private fun PosterStageCanvas(
  frameTick: Long,
  viewModel: GardenViewModel,
  modifier: Modifier = Modifier,
) {
  val canvasCd = stringResource(R.string.cd_poster_canvas)
  Canvas(
    modifier = modifier
      .border(1.dp, NoirBorderStrong, RectangleShape)
      .clip(RectangleShape)
      .semantics { contentDescription = canvasCd }
      .testTag("poster_stage_canvas"),
  ) {
    @Suppress("UNUSED_EXPRESSION")
    frameTick
    drawIntoCanvas { composeCanvas ->
      viewModel.engine.drawPosterLive(composeCanvas.nativeCanvas, size.width, size.height)
    }
  }
}

@Composable
private fun PosterControlsPanel(
  uiState: TypeGardenUiState,
  viewModel: GardenViewModel,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val secLabel = "${uiState.preset.durationMs / 1000}s"

  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    // Header
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = stringResource(R.string.poster_title),
        fontFamily = PlayfairDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        color = NoirWhite,
      )
      Text(
        text = "4:3 · $secLabel loop · 30 fps",
        fontFamily = DmMonoFontFamily,
        fontSize = 12.sp,
        color = NoirSubtle,
      )
    }

    // Words input + Regrow garden
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      SectionLabel(stringResource(R.string.section_words))
      var isFocused by remember { mutableStateOf(false) }
      BasicTextField(
        value = uiState.posterText,
        onValueChange = { viewModel.updatePosterText(it) },
        singleLine = true,
        textStyle = TextStyle(
          fontFamily = PlayfairDisplayFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = 22.sp,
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
          .testTag("poster_words_input"),
      )

      Surface(
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, NoirBorder),
        modifier = Modifier
          .clip(CircleShape)
          .clickable(role = Role.Button) { viewModel.regrowPoster() }
          .testTag("poster_regrow_button"),
      ) {
        Row(
          modifier = Modifier
            .defaultMinSize(minHeight = 40.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            tint = NoirOffWhite,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = stringResource(R.string.btn_regrow_garden),
            fontFamily = DmMonoFontFamily,
            fontSize = 12.sp,
            color = NoirOffWhite,
          )
        }
      }
    }

    // Motion Presets (2-column grid matching Type Garden)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      SectionLabel(stringResource(R.string.section_motion))
      val presets = MotionPreset.entries
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.chunked(2).forEach { rowPresets ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            rowPresets.forEach { preset ->
              val active = uiState.preset == preset
              PresetCard(
                preset = preset,
                active = active,
                onClick = { viewModel.selectPreset(preset) },
                modifier = Modifier.weight(1f),
              )
            }
            if (rowPresets.size == 1) {
              Spacer(Modifier.weight(1f))
            }
          }
        }
      }
    }

    // Palettes (2-column cards with Aa preview)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      SectionLabel(stringResource(R.string.section_palette))
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GardenPalettes.ALL.chunked(2).forEachIndexed { rowIdx, rowPals ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            rowPals.forEachIndexed { colIdx, pal ->
              val idx = rowIdx * 2 + colIdx
              PaletteCard(
                palette = pal,
                selected = uiState.paletteIndex == idx,
                onClick = { viewModel.selectPalette(idx) },
                testTag = "poster_palette_$idx",
                modifier = Modifier.weight(1f),
              )
            }
            if (rowPals.size == 1) {
              Spacer(Modifier.weight(1f))
            }
          }
        }
      }
    }

    // Export section
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      HorizontalDivider(thickness = 1.dp, color = NoirBorderSubtle)
      Spacer(Modifier.height(4.dp))
      SectionLabel(stringResource(R.string.section_export))

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = 48.dp)
          .clip(CircleShape)
          .background(if (uiState.exportBusy) NoirWhite.copy(alpha = 0.6f) else NoirWhite)
          .clickable(enabled = !uiState.exportBusy, role = Role.Button) {
            viewModel.openVideoExport()
          }
          .padding(horizontal = 16.dp, vertical = 12.dp)
          .testTag("poster_export_mp4_button"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = stringResource(R.string.btn_export_mp4_studio),
          fontFamily = DmMonoFontFamily,
          fontWeight = FontWeight.Medium,
          fontSize = 12.sp,
          color = NoirBlack,
        )
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = 48.dp)
          .clip(CircleShape)
          .border(1.dp, NoirBorderStrong, CircleShape)
          .clickable(enabled = !uiState.exportBusy, role = Role.Button) {
            viewModel.exportPosterPng(context)
          }
          .padding(horizontal = 16.dp, vertical = 12.dp)
          .testTag("poster_export_png_button"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = stringResource(R.string.btn_export_poster_png),
          fontFamily = DmMonoFontFamily,
          fontSize = 12.sp,
          color = if (uiState.exportBusy) NoirSubtle else NoirOffWhite,
        )
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = 48.dp)
          .clip(CircleShape)
          .border(1.dp, NoirBorderStrong, CircleShape)
          .clickable(enabled = !uiState.exportBusy, role = Role.Button) {
            viewModel.exportPosterFramesZip(context)
          }
          .padding(horizontal = 16.dp, vertical = 12.dp)
          .testTag("poster_export_zip_button"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = stringResource(R.string.btn_export_frames_zip),
          fontFamily = DmMonoFontFamily,
          fontSize = 12.sp,
          color = if (uiState.exportBusy) NoirSubtle else NoirOffWhite,
        )
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = 48.dp)
          .clip(CircleShape)
          .border(1.dp, NoirBorder, CircleShape)
          .clickable(enabled = !uiState.exportBusy, role = Role.Button) {
            viewModel.exportPosterSvg(context)
          }
          .padding(horizontal = 16.dp, vertical = 12.dp)
          .testTag("poster_export_svg_button"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = stringResource(R.string.btn_export_poster_svg),
          fontFamily = DmMonoFontFamily,
          fontSize = 12.sp,
          color = if (uiState.exportBusy) NoirSubtle else NoirOffWhite,
        )
      }

      if (uiState.statusMessage.isNotEmpty()) {
        Text(
          text = uiState.statusMessage,
          fontFamily = DmMonoFontFamily,
          fontSize = 11.sp,
          color = NoirSubtle,
          modifier = Modifier
            .padding(top = 2.dp)
            .testTag("poster_export_status"),
        )
      }
    }
  }
}

@Composable
private fun SectionLabel(text: String) {
  Text(
    text = text,
    fontFamily = DmMonoFontFamily,
    fontSize = 11.sp,
    letterSpacing = 0.9.sp,
    color = NoirSubtle,
  )
}

@Composable
private fun PresetCard(
  preset: MotionPreset,
  active: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .defaultMinSize(minHeight = 58.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(if (active) NoirCardActive else Color.Transparent)
      .border(1.dp, if (active) NoirWhite else NoirBorder, RoundedCornerShape(10.dp))
      .clickable(role = Role.RadioButton, onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 10.dp)
      .testTag("preset_${preset.id}"),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(
      text = preset.label,
      fontFamily = DmMonoFontFamily,
      fontSize = 13.sp,
      color = NoirWhite,
    )
    Text(
      text = preset.sub,
      fontFamily = DmMonoFontFamily,
      fontSize = 11.sp,
      color = NoirSubtle,
    )
  }
}

@Composable
private fun PaletteCard(
  palette: GardenPalette,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  val cd = stringResource(R.string.cd_palette_swatch, palette.name)
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .border(1.dp, if (selected) NoirWhite else NoirBorder, RoundedCornerShape(12.dp))
      .clickable(role = Role.RadioButton, onClick = onClick)
      .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 8.dp)
      .semantics { contentDescription = cd }
      .testTag(testTag),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(44.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(palette.bg),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(18.dp)
          .clip(CircleShape)
          .background(palette.flower),
      )
      Box(
        modifier = Modifier
          .offset(x = (-4).dp)
          .size(12.dp)
          .clip(CircleShape)
          .background(palette.stem),
      )
      Spacer(Modifier.width(4.dp))
      Text(
        text = "Aa",
        fontFamily = PlayfairDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        color = palette.text,
      )
    }
    Text(
      text = palette.name,
      fontFamily = DmMonoFontFamily,
      fontSize = 12.sp,
      color = NoirOffWhite,
      modifier = Modifier.padding(horizontal = 4.dp),
    )
  }
}
