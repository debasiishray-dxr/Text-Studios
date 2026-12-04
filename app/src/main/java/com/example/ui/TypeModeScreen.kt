package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.garden.GardenViewModel
import com.example.garden.TypeGardenUiState
import com.example.ui.theme.DmMonoFontFamily
import com.example.ui.theme.NoirBlack
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirBorderStrong
import com.example.ui.theme.NoirBorderSubtle
import com.example.ui.theme.NoirMuted
import com.example.ui.theme.NoirPanel
import com.example.ui.theme.NoirSubtle
import kotlin.math.hypot

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TypeModeScreen(
  uiState: TypeGardenUiState,
  viewModel: GardenViewModel,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val focusRequester = remember { FocusRequester() }
  val density = LocalDensity.current
  val isImeOpen = WindowInsets.ime.getBottom(density) > 0

  var frameTick by remember { mutableLongStateOf(0L) }
  var fieldValue by remember {
    mutableStateOf(
      TextFieldValue(
        text = GardenViewModel.SENTINEL,
        selection = TextRange(GardenViewModel.SENTINEL.length),
      ),
    )
  }

  LaunchedEffect(Unit) {
    while (true) {
      withFrameNanos { nanos ->
        frameTick = nanos
      }
    }
  }

  val palette = uiState.palette
  val canvasCd = stringResource(R.string.cd_type_canvas)
  val doubleTapDistPx = with(density) { 44.dp.toPx() }
  val tapSlopPx = with(density) { 14.dp.toPx() }

  // Outer studio matte surround; keyboard always rises directly beneath the 4:3 screen & controls
  Column(
    modifier = modifier
      .fillMaxSize()
      .background(Color(0xFF0E0E11))
      .navigationBarsPadding()
      .imePadding(),
  ) {
    // Hidden input field capturing soft + hardware keyboard strokes
    BasicTextField(
      value = fieldValue,
      onValueChange = { incoming ->
        val reset = viewModel.onTextFieldChanged(incoming.text)
        fieldValue = TextFieldValue(text = reset, selection = TextRange(reset.length))
      },
      modifier = Modifier
        .size(1.dp)
        .alpha(0f)
        .focusRequester(focusRequester)
        .onPreviewKeyEvent { ev ->
          if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
          when (ev.key) {
            Key.Backspace -> {
              viewModel.onHardwareBackspace()
              true
            }
            Key.Enter, Key.NumPadEnter -> {
              viewModel.onHardwareEnter()
              true
            }
            else -> false
          }
        }
        .testTag("hidden_garden_input"),
      keyboardOptions = KeyboardOptions(
        capitalization = KeyboardCapitalization.None,
        autoCorrectEnabled = false,
        keyboardType = KeyboardType.Text,
        imeAction = ImeAction.Done,
      ),
      keyboardActions = KeyboardActions(
        onDone = { viewModel.onHardwareEnter() },
      ),
    )

    // Center studio monitor stage holding ONLY the clean 4:3 lyric animation screen
    BoxWithConstraints(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = if (isImeOpen) 8.dp else 16.dp),
      contentAlignment = Alignment.Center,
    ) {
      val containerRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 4f / 3f
      val stageModifier = if (containerRatio > 4f / 3f) {
        Modifier
          .fillMaxHeight()
          .aspectRatio(4f / 3f, matchHeightConstraintsFirst = true)
      } else {
        Modifier
          .fillMaxWidth()
          .aspectRatio(4f / 3f, matchHeightConstraintsFirst = false)
      }

      var lastTapTime by remember { mutableLongStateOf(0L) }
      var lastTapX by remember { mutableStateOf(0f) }
      var lastTapY by remember { mutableStateOf(0f) }
      var lastPlantTime by remember { mutableLongStateOf(0L) }

      Box(
        modifier = stageModifier
          .border(1.dp, NoirBorderStrong, RectangleShape)
          .clip(RectangleShape)
          .background(palette.bg)
          .testTag("lyric_stage_4_3"),
      ) {
        Canvas(
          modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { sz ->
              viewModel.engine.onViewportSizeChanged(sz.width.toFloat(), sz.height.toFloat())
            }
            .pointerInput(Unit) {
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val startX = down.position.x
                val startY = down.position.y
                var moved = false
                viewModel.engine.updatePointer(startX, startY)

                while (true) {
                  val event = awaitPointerEvent()
                  val change = event.changes.firstOrNull { it.id == down.id } ?: break
                  if (!change.pressed) {
                    viewModel.engine.updatePointer(null, null)
                    if (!moved) {
                      val now = System.currentTimeMillis()
                      val isDoubleTap =
                        (now - lastTapTime) < 340L &&
                          hypot(startX - lastTapX, startY - lastTapY) < doubleTapDistPx &&
                          (now - lastPlantTime) > 1500L

                      if (isDoubleTap) {
                        lastPlantTime = now
                        lastTapTime = 0L
                        viewModel.engine.plantGiftRose(startX, startY)
                      } else {
                        lastTapTime = now
                        lastTapX = startX
                        lastTapY = startY
                        viewModel.cancelIntro()
                        viewModel.engine.spawnButterfly(startX, startY)
                        runCatching { focusRequester.requestFocus() }
                        keyboardController?.show()
                      }
                    }
                    break
                  } else {
                    val p = change.position
                    if (hypot(p.x - startX, p.y - startY) > tapSlopPx) {
                      moved = true
                    }
                    viewModel.engine.updatePointer(p.x, p.y)
                  }
                }
              }
            }
            .semantics { contentDescription = canvasCd }
            .testTag("type_garden_canvas"),
        ) {
          @Suppress("UNUSED_EXPRESSION")
          frameTick
          drawIntoCanvas { composeCanvas ->
            viewModel.engine.stepAndDrawType(composeCanvas.nativeCanvas, showCaret = true)
          }
        }
      }
    }

    // Export feedback toast strictly outside the 4:3 stage
    AnimatedVisibility(
      visible = uiState.typeToast.isNotEmpty(),
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier
        .align(Alignment.CenterHorizontally)
        .padding(bottom = 6.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = NoirBlack,
        border = androidx.compose.foundation.BorderStroke(1.dp, NoirBorder),
      ) {
        Text(
          text = uiState.typeToast,
          color = Color.White,
          fontFamily = DmMonoFontFamily,
          fontSize = 11.sp,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
      }
    }

    HorizontalDivider(thickness = 1.dp, color = NoirBorderSubtle)

    // Outer settings & controls dock (sits cleanly beneath the 4:3 stage and directly above the keyboard)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(NoirPanel)
        .padding(
          horizontal = 14.dp,
          vertical = if (isImeOpen) 8.dp else 12.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(if (isImeOpen) 6.dp else 10.dp),
    ) {
      if (!isImeOpen) {
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = stringResource(R.string.hint_tap_to_type),
            color = NoirSubtle,
            fontFamily = DmMonoFontFamily,
            fontSize = 11.sp,
            letterSpacing = 0.4.sp,
          )
          Text(
            text = stringResource(R.string.hint_space_cuts),
            color = NoirSubtle,
            fontFamily = DmMonoFontFamily,
            fontSize = 11.sp,
            letterSpacing = 0.4.sp,
          )
          Text(
            text = stringResource(R.string.hint_backspace_withers),
            color = NoirSubtle,
            fontFamily = DmMonoFontFamily,
            fontSize = 11.sp,
            letterSpacing = 0.4.sp,
          )
          Text(
            text = stringResource(R.string.hint_return_clears),
            color = NoirSubtle,
            fontFamily = DmMonoFontFamily,
            fontSize = 11.sp,
            letterSpacing = 0.4.sp,
          )
        }
      }

      // Row 1: Palette selector in outer dock
      PaletteSwatchStrip(
        selectedIndex = uiState.paletteIndex,
        activePalette = palette,
        onSelectPalette = { viewModel.selectPalette(it) },
        modifier = Modifier.fillMaxWidth(),
      )

      // Row 2: Keyboard, Clear, Tune, PNG, SVG, MP4 (all outside the 4:3 stage)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // Keyboard toggle/focus button
        val kbCd = stringResource(R.string.cd_keyboard_button)
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (isImeOpen) Color(0xFF1A1A1F) else Color.Transparent)
            .border(1.dp, if (isImeOpen) Color.White else NoirBorderStrong, CircleShape)
            .clickable(role = Role.Button) {
              viewModel.cancelIntro()
              if (isImeOpen) {
                keyboardController?.hide()
              } else {
                runCatching { focusRequester.requestFocus() }
                keyboardController?.show()
              }
            }
            .semantics { contentDescription = kbCd }
            .testTag("keyboard_toggle_button"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Keyboard,
            contentDescription = null,
            tint = if (isImeOpen) Color.White else NoirMuted,
            modifier = Modifier.size(18.dp),
          )
        }

        // Clear verse button
        val clearCd = stringResource(R.string.cd_clear_button)
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .border(1.dp, NoirBorderStrong, CircleShape)
            .clickable(role = Role.Button) { viewModel.onHardwareEnter() }
            .semantics { contentDescription = clearCd }
            .testTag("clear_stage_button"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.DeleteSweep,
            contentDescription = null,
            tint = NoirMuted,
            modifier = Modifier.size(18.dp),
          )
        }

        // Tune physics button
        val tuneCd = stringResource(R.string.cd_tune_button)
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .border(1.dp, NoirBorderStrong, CircleShape)
            .clickable(role = Role.Button) { viewModel.toggleTuneSheet(true) }
            .semantics { contentDescription = tuneCd }
            .testTag("tune_button"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Tune,
            contentDescription = null,
            tint = NoirMuted,
            modifier = Modifier.size(18.dp),
          )
        }

        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))

        ActionOutlinePill(
          label = stringResource(R.string.btn_png),
          textColor = NoirMuted,
          borderColor = NoirBorderStrong,
          enabled = !uiState.exportBusy,
          onClick = { viewModel.exportTypePng(context) },
          testTag = "export_png_button",
        )

        ActionOutlinePill(
          label = stringResource(R.string.btn_svg),
          textColor = NoirMuted,
          borderColor = NoirBorderStrong,
          enabled = !uiState.exportBusy,
          onClick = { viewModel.exportTypeSvg(context) },
          testTag = "export_svg_button",
        )

        ActionOutlinePill(
          label = stringResource(R.string.btn_mp4),
          textColor = Color.White,
          borderColor = Color.White,
          enabled = !uiState.exportBusy,
          onClick = {
            keyboardController?.hide()
            viewModel.openVideoExport()
          },
          testTag = "export_mp4_button",
        )
      }
    }
  }
}
