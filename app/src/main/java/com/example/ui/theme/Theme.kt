package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColorScheme =
  lightColorScheme(
    primary = OxfordNavy,
    onPrimary = Color.White,
    primaryContainer = OxfordNavyLight,
    onPrimaryContainer = Color.White,
    secondary = AmberGold,
    onSecondary = Color.White,
    secondaryContainer = AmberSoftContainer,
    onSecondaryContainer = AmberOnContainer,
    tertiary = EmeraldPass,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldSoft,
    onTertiaryContainer = EmeraldPass,
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = CrimsonSoft,
    onErrorContainer = CrimsonAlert,
    background = WarmPaper,
    onBackground = SlateInk,
    surface = WarmPaper,
    onSurface = SlateInk,
    surfaceVariant = WarmCreamSurface,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = WarmCardWhite,
    surfaceContainerLow = WarmCreamSurface,
    surfaceContainer = WarmCreamSurface,
    outline = OutlineWarm,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = DarkAmberPrimary,
    onPrimary = OxfordNavy,
    primaryContainer = DarkBlueContainer,
    onPrimaryContainer = DarkIceText,
    secondary = DarkBlueAccent,
    onSecondary = OxfordNavy,
    secondaryContainer = DarkNavySurfaceHigh,
    onSecondaryContainer = DarkAmberPrimary,
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color(0xFF052E16),
    tertiaryContainer = Color(0xFF14532D),
    onTertiaryContainer = Color(0xFFBBF7D0),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = DarkSlateBg,
    onBackground = DarkIceText,
    surface = DarkSlateBg,
    onSurface = DarkIceText,
    surfaceVariant = DarkNavySurface,
    onSurfaceVariant = DarkMutedText,
    surfaceContainerLowest = DarkNavySurface,
    surfaceContainerLow = DarkNavySurface,
    surfaceContainer = DarkNavySurfaceHigh,
    outline = Color(0xFF334155),
  )

val ExamForgeShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun ExamForgeTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = ExamForgeTypography,
    shapes = ExamForgeShapes,
    content = content,
  )
}
