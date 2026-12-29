package com.aioa.finance.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AioaColors(
  val canvas: Color,
  val surface: Color,
  val surfaceMuted: Color,
  val border: Color,
  val ink: Color,
  val onInk: Color,
  val muted: Color,
  val sageSurface: Color,
  val sageInk: Color,
  val sageRule: Color,
  val income: Color,
  val incomeBg: Color,
  val expense: Color,
  val expenseBg: Color,
  val isDark: Boolean,
)

val LightAioaColors = AioaColors(
  canvas = Color(0xFFF7F7F4),
  surface = Color(0xFFFFFFFF),
  surfaceMuted = Color(0xFFEFEFE9),
  border = Color(0xFFE2E4DD),
  ink = Color(0xFF0F110E),
  onInk = Color(0xFFF2F4EF),
  muted = Color(0xFF5C6158),
  sageSurface = Color(0xFFD4E2B8),
  sageInk = Color(0xFF3F5524),
  sageRule = Color(0xFFD4E2B8),
  income = Color(0xFF1B6B3A),
  incomeBg = Color(0xFFE8F5EC),
  expense = Color(0xFFB42318),
  expenseBg = Color(0xFFFEECEB),
  isDark = false,
)

val DarkAioaColors = AioaColors(
  canvas = Color(0xFF0E100D),
  surface = Color(0xFF151813),
  surfaceMuted = Color(0xFF1D211A),
  border = Color(0xFF2B3028),
  ink = Color(0xFFF2F4EF),
  onInk = Color(0xFF0F110E),
  muted = Color(0xFF9CA396),
  sageSurface = Color(0xFF212B17),
  sageInk = Color(0xFFBDD19B),
  sageRule = Color(0xFFBDD19B),
  income = Color(0xFF6EE7A8),
  incomeBg = Color(0xFF11291D),
  expense = Color(0xFFFCA5A5),
  expenseBg = Color(0xFF2D1414),
  isDark = true,
)

val LocalAioaColors = staticCompositionLocalOf { LightAioaColors }
