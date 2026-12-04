package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val TypeGardenDarkColorScheme = darkColorScheme(
  primary = NoirWhite,
  onPrimary = NoirBlack,
  secondary = RoseNoirRed,
  onSecondary = NoirWhite,
  tertiary = RoseNoirBlue,
  onTertiary = NoirWhite,
  background = NoirBlack,
  onBackground = NoirOffWhite,
  surface = NoirPanel,
  onSurface = NoirOffWhite,
  surfaceVariant = NoirCardActive,
  onSurfaceVariant = NoirSubtle,
  outline = NoirBorder,
  outlineVariant = NoirBorderSubtle,
)

@Composable
fun TypeGardenTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = TypeGardenDarkColorScheme,
    typography = TypeGardenTypography,
    content = content,
  )
}
