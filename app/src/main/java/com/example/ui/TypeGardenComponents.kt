package com.example.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.garden.AppMode
import com.example.garden.GardenPalette
import com.example.garden.GardenPalettes
import com.example.garden.GardenSettings
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NoirBlack
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirBorderStrong
import com.example.ui.theme.NoirMuted
import com.example.ui.theme.NoirOffWhite
import com.example.ui.theme.NoirPanel
import com.example.ui.theme.NoirSubtle
import com.example.ui.theme.NoirWhite
import com.example.ui.theme.PlayfairDisplayFontFamily
import kotlin.math.roundToInt

@Composable
fun ModeSwitcherPill(
  currentMode: AppMode,
  onSelectMode: (AppMode) -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.testTag("mode_switcher"),
    shape = CircleShape,
    color = NoirBlack,
    border = BorderStroke(1.dp, NoirBorder),
  ) {
    Row(
      modifier = Modifier.padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ModeTabButton(
        label = stringResource(R.string.mode_type),
        selected = currentMode == AppMode.TYPE,
        onClick = { onSelectMode(AppMode.TYPE) },
        testTag = "mode_type_button",
      )
      ModeTabButton(
        label = stringResource(R.string.mode_poster),
        selected = currentMode == AppMode.POSTER,
        onClick = { onSelectMode(AppMode.POSTER) },
        testTag = "mode_poster_button",
      )
    }
  }
}

@Composable
private fun ModeTabButton(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Box(
    modifier = Modifier
      .defaultMinSize(minHeight = 36.dp)
      .clip(CircleShape)
      .background(if (selected) NoirWhite else Color.Transparent)
      .clickable(role = Role.Tab, onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 8.dp)
      .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      color = if (selected) NoirBlack else NoirMuted,
      fontFamily = DmMonoFontFamily,
      fontSize = 12.sp,
      letterSpacing = 0.5.sp,
    )
  }
}

@Composable
fun PaletteSwatchStrip(
  selectedIndex: Int,
  activePalette: GardenPalette,
  onSelectPalette: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.testTag("palette_strip"),
    shape = CircleShape,
    color = NoirBlack,
    border = BorderStroke(1.dp, NoirBorderStrong),
  ) {
    Row(
      modifier = Modifier
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 6.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      GardenPalettes.ALL.forEachIndexed { idx, pal ->
        val selected = idx == selectedIndex
        val scale by animateFloatAsState(
          targetValue = if (selected) 1.12f else 1f,
          label = "swatch_scale",
        )
        val ringColor = when {
          selected -> NoirWhite
          pal.bgInt == 0xFF000000.toInt() -> NoirBorderStrong
          else -> Color.Transparent
        }
        val swatchCd = stringResource(R.string.cd_palette_swatch, pal.name)
        Box(
          modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .clickable(role = Role.RadioButton) { onSelectPalette(idx) }
            .semantics { contentDescription = swatchCd }
            .testTag("palette_swatch_$idx"),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier = Modifier
              .scale(scale)
              .size(22.dp)
              .clip(CircleShape)
              .background(pal.bg)
              .border(1.5.dp, ringColor, CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(pal.flower),
            )
          }
        }
      }
    }
  }
}

@Composable
fun ActionOutlinePill(
  label: String,
  textColor: Color,
  borderColor: Color,
  enabled: Boolean = true,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .defaultMinSize(minHeight = 40.dp)
      .clip(CircleShape)
      .border(1.dp, borderColor, CircleShape)
      .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
      .padding(horizontal = 13.dp, vertical = 8.dp)
      .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      color = if (enabled) textColor else textColor.copy(alpha = 0.45f),
      fontFamily = DmMonoFontFamily,
      fontSize = 12.sp,
      letterSpacing = 0.5.sp,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TuneGardenSheet(
  settings: GardenSettings,
  onSettingsChange: (GardenSettings) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = NoirPanel,
    contentColor = NoirOffWhite,
    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 24.dp, vertical = 8.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.tune_title),
          fontFamily = PlayfairDisplayFontFamily,
          fontSize = 24.sp,
          color = NoirWhite,
        )
        IconButton(
          onClick = onDismiss,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("tune_close_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.cd_close),
            tint = NoirMuted,
          )
        }
      }

      // Line Boil toggle
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = stringResource(R.string.tune_boil),
            style = MaterialTheme.typography.bodyLarge,
            color = NoirWhite,
          )
          Text(
            text = stringResource(R.string.tune_boil_sub),
            style = MaterialTheme.typography.bodySmall,
            color = NoirSubtle,
          )
        }
        Switch(
          checked = settings.boil,
          onCheckedChange = { onSettingsChange(settings.copy(boil = it)) },
          modifier = Modifier.testTag("tune_boil_switch"),
          colors = SwitchDefaults.colors(
            checkedThumbColor = NoirBlack,
            checkedTrackColor = NoirWhite,
            uncheckedThumbColor = NoirMuted,
            uncheckedTrackColor = NoirBorder,
          ),
        )
      }

      // Density slider
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = stringResource(R.string.tune_density),
            style = MaterialTheme.typography.bodyLarge,
            color = NoirWhite,
          )
          Text(
            text = String.format("%.1fx", settings.density),
            style = MaterialTheme.typography.bodyMedium,
            color = NoirSubtle,
          )
        }
        Slider(
          value = settings.density,
          onValueChange = { onSettingsChange(settings.copy(density = (it * 10f).roundToInt() / 10f)) },
          valueRange = 0.5f..1.6f,
          steps = 10,
          modifier = Modifier.testTag("tune_density_slider"),
          colors = SliderDefaults.colors(
            thumbColor = NoirWhite,
            activeTrackColor = NoirWhite,
            inactiveTrackColor = NoirBorder,
          ),
        )
      }

      // Recoil slider
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = stringResource(R.string.tune_recoil),
            style = MaterialTheme.typography.bodyLarge,
            color = NoirWhite,
          )
          Text(
            text = "${settings.recoil.roundToInt()} px",
            style = MaterialTheme.typography.bodyMedium,
            color = NoirSubtle,
          )
        }
        Slider(
          value = settings.recoil,
          onValueChange = { onSettingsChange(settings.copy(recoil = it.roundToInt().toFloat())) },
          valueRange = 0f..80f,
          modifier = Modifier.testTag("tune_recoil_slider"),
          colors = SliderDefaults.colors(
            thumbColor = NoirWhite,
            activeTrackColor = NoirWhite,
            inactiveTrackColor = NoirBorder,
          ),
        )
      }

      Spacer(Modifier.height(4.dp))
    }
  }
}
