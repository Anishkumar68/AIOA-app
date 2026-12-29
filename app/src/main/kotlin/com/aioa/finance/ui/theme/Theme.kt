package com.aioa.finance.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

object AioaThemeTokens {
  val colors: AioaColors
    @Composable
    @ReadOnlyComposable
    get() = LocalAioaColors.current
}

@Composable
fun AIOATheme(
  darkTheme: Boolean = false,
  content: @Composable () -> Unit,
) {
  val palette = if (darkTheme) DarkAioaColors else LightAioaColors
  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      val controller = WindowCompat.getInsetsController(window, view)
      controller.isAppearanceLightStatusBars = !darkTheme
      controller.isAppearanceLightNavigationBars = !darkTheme
    }
  }

  val materialScheme = if (darkTheme) {
    darkColorScheme(
      primary = palette.ink,
      onPrimary = palette.onInk,
      primaryContainer = palette.sageSurface,
      onPrimaryContainer = palette.sageInk,
      background = palette.canvas,
      onBackground = palette.ink,
      surface = palette.surface,
      onSurface = palette.ink,
      surfaceVariant = palette.surfaceMuted,
      onSurfaceVariant = palette.muted,
      outline = palette.border,
      error = palette.expense,
    )
  } else {
    lightColorScheme(
      primary = palette.ink,
      onPrimary = palette.onInk,
      primaryContainer = palette.sageSurface,
      onPrimaryContainer = palette.sageInk,
      background = palette.canvas,
      onBackground = palette.ink,
      surface = palette.surface,
      onSurface = palette.ink,
      surfaceVariant = palette.surfaceMuted,
      onSurfaceVariant = palette.muted,
      outline = palette.border,
      error = palette.expense,
    )
  }

  CompositionLocalProvider(LocalAioaColors provides palette) {
    MaterialTheme(
      colorScheme = materialScheme,
      typography = AioaTypography,
      content = content,
    )
  }
}
