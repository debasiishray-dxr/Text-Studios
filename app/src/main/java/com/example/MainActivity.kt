package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.garden.AppMode
import com.example.garden.GardenViewModel
import com.example.ui.ModeSwitcherPill
import com.example.ui.PosterModeScreen
import com.example.ui.TuneGardenSheet
import com.example.ui.TypeModeScreen
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirBorderSubtle
import com.example.ui.theme.NoirMuted
import com.example.ui.theme.NoirPanel
import com.example.ui.theme.TypeGardenTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    setContent {
      TypeGardenTheme {
        TypeGardenApp()
      }
    }
  }
}

@Composable
fun TypeGardenApp(
  viewModel: GardenViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val view = LocalView.current

  // Outer studio frame is always dark matte noir so the 4:3 lyric stage pops cleanly
  SideEffect {
    val window = (view.context as? Activity)?.window ?: return@SideEffect
    val controller = WindowCompat.getInsetsController(window, view)
    controller.isAppearanceLightStatusBars = false
    controller.isAppearanceLightNavigationBars = false
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(NoirPanel),
  ) {
    // Creator credit strip above the app interface
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(NoirPanel)
        .statusBarsPadding()
        .padding(top = 8.dp, bottom = 2.dp, start = 14.dp, end = 14.dp)
        .testTag("creator_credit_header"),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(R.string.creator_label) + " ",
        color = com.example.ui.theme.NoirSubtle,
        fontFamily = DmMonoFontFamily,
        fontSize = 10.sp,
        letterSpacing = 1.6.sp,
      )
      Text(
        text = stringResource(R.string.creator_name),
        color = com.example.ui.theme.NoirWhite,
        fontFamily = DmMonoFontFamily,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 2.0.sp,
      )
    }

    // Outer studio header bar (strictly outside the 4:3 lyric stage)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(NoirPanel)
        .padding(horizontal = 14.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier
          .clip(CircleShape)
          .border(1.dp, NoirBorder, CircleShape)
          .padding(horizontal = 12.dp, vertical = 6.dp)
          .testTag("stage_aspect_badge"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(uiState.palette.flower),
        )
        Text(
          text = stringResource(R.string.stage_badge_4_3),
          color = NoirMuted,
          fontFamily = DmMonoFontFamily,
          fontSize = 11.sp,
          letterSpacing = 0.8.sp,
        )
      }

      ModeSwitcherPill(
        currentMode = uiState.mode,
        onSelectMode = { viewModel.setMode(it) },
      )
    }

    HorizontalDivider(thickness = 1.dp, color = NoirBorderSubtle)

    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
    ) {
      when (uiState.mode) {
        AppMode.TYPE -> TypeModeScreen(
          uiState = uiState,
          viewModel = viewModel,
          modifier = Modifier.fillMaxSize(),
        )

        AppMode.POSTER -> PosterModeScreen(
          uiState = uiState,
          viewModel = viewModel,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }

    if (uiState.showTuneSheet) {
      TuneGardenSheet(
        settings = uiState.settings,
        onSettingsChange = { viewModel.updateSettings(it) },
        onDismiss = { viewModel.toggleTuneSheet(false) },
      )
    }

    if (uiState.videoExport.isOpen) {
      com.example.ui.VideoExportSheet(
        uiState = uiState,
        viewModel = viewModel,
        onDismiss = { viewModel.closeVideoExport() },
      )
    }
  }
}
