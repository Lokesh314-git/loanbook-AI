package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color

private val DarkColorScheme =
  darkColorScheme(
    primary = Emerald80,
    secondary = Slate80,
    tertiary = Gold80,
    background = DeepSlateBg,
    surface = CardSurfaceDark,
    onPrimary = DeepSlateBg,
    onSecondary = DeepSlateBg,
    onTertiary = DeepSlateBg,
    onBackground = Color.White,
    onSurface = Color.White
  )

private val LightColorScheme =
  lightColorScheme(
    primary = ProfPrimary,
    secondary = ProfSecondary,
    tertiary = ProfTertiary,
    outline = ProfCardBorder,
    background = LightBg,
    surface = CardSurfaceLight,
    onPrimary = ProfOnPrimary,
    onSecondary = ProfOnPrimary,
    onTertiary = ProfOnPrimary,
    onBackground = ProfTextDark,
    onSurface = ProfOnSurface
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Dynamic color is available on Android 12+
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

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
