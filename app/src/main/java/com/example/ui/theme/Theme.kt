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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
  primary = BordePrimaryLight,
  onPrimary = BordeOnPrimaryLight,
  primaryContainer = BordePrimaryContainerLight,
  onPrimaryContainer = BordeOnPrimaryContainerLight,
  secondary = BordeSecondaryLight,
  onSecondary = BordeOnSecondaryLight,
  secondaryContainer = BordeSecondaryContainerLight,
  onSecondaryContainer = BordeOnSecondaryContainerLight,
  tertiary = BordeTertiaryLight,
  onTertiary = BordeOnTertiaryLight,
  tertiaryContainer = BordeTertiaryContainerLight,
  onTertiaryContainer = BordeOnTertiaryContainerLight,
  background = BordeBackgroundLight,
  onBackground = BordeOnBackgroundLight,
  surface = BordeSurfaceLight,
  onSurface = BordeOnSurfaceLight,
  surfaceVariant = BordeSurfaceVariantLight,
  onSurfaceVariant = BordeOnSurfaceVariantLight,
  surfaceContainerLowest = BordeSurfaceContainerLowestLight,
  surfaceContainerLow = BordeSurfaceContainerLowLight,
  surfaceContainer = BordeSurfaceContainerLight,
  surfaceContainerHigh = BordeSurfaceContainerHighLight,
  surfaceContainerHighest = BordeSurfaceContainerHighestLight,
  outline = BordeOutlineLight,
  outlineVariant = BordeOutlineVariantLight,
)

private val DarkColorScheme = darkColorScheme(
  primary = BordePrimaryDark,
  onPrimary = BordeOnPrimaryDark,
  primaryContainer = BordePrimaryContainerDark,
  onPrimaryContainer = BordeOnPrimaryContainerDark,
  secondary = BordeSecondaryDark,
  onSecondary = BordeOnSecondaryDark,
  secondaryContainer = BordeSecondaryContainerDark,
  onSecondaryContainer = BordeOnSecondaryContainerDark,
  tertiary = BordeTertiaryDark,
  onTertiary = BordeOnTertiaryDark,
  tertiaryContainer = BordeTertiaryContainerDark,
  onTertiaryContainer = BordeOnTertiaryContainerDark,
  background = BordeBackgroundDark,
  onBackground = BordeOnBackgroundDark,
  surface = BordeSurfaceDark,
  onSurface = BordeOnSurfaceDark,
  surfaceVariant = BordeSurfaceVariantDark,
  onSurfaceVariant = BordeOnSurfaceVariantDark,
  surfaceContainerLowest = BordeSurfaceContainerLowestDark,
  surfaceContainerLow = BordeSurfaceContainerLowDark,
  surfaceContainer = BordeSurfaceContainerDark,
  surfaceContainerHigh = BordeSurfaceContainerHighDark,
  surfaceContainerHighest = BordeSurfaceContainerHighestDark,
  outline = BordeOutlineDark,
  outlineVariant = BordeOutlineVariantDark,
)

val BordeShapes = Shapes(
  extraSmall = RoundedCornerShape(12.dp),
  small = RoundedCornerShape(16.dp),
  medium = RoundedCornerShape(22.dp),
  large = RoundedCornerShape(28.dp),
  extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun BordeTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  dynamicColor: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = when {
    dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      val context = LocalContext.current
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    darkTheme -> DarkColorScheme
    else -> LightColorScheme
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = BordeTypography,
    shapes = BordeShapes,
    content = content,
  )
}
