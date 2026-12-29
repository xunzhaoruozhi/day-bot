package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Day OS Fresh Tech Palette (Emerald Teal + Glacier Sky Blue + Pure White)
val MintPrimary = Color(0xFF00B87C)
val MintDeep = Color(0xFF049A6A)
val MintBright = Color(0xFF22D39A)
val MintSoft = Color(0xFFE6FAF3)
val MintTint = Color(0xFFD1F5E8)

val SkyAccent = Color(0xFF0EA5E9)
val SkyDeep = Color(0xFF0284C7)
val SkySoft = Color(0xFFEAF6FF)
val SkyMist = Color(0xFFF0F9FF)

val TwilightStart = Color(0xFF2B2D6E)
val TwilightMid = Color(0xFF4338CA)
val TwilightEnd = Color(0xFF6366F1)

val CanvasWhite = Color(0xFFF4F8FB)
val CardWhite = Color(0xFFFFFFFF)
val CardBorder = Color(0xFFE5EFF5)
val SurfaceMuted = Color(0xFFF1F5F9)

val TextPrimary = Color(0xFF0F172A)
val TextSecondary = Color(0xFF52637A)
val TextMuted = Color(0xFF94A3B8)

// Semantic Status Colors
val StatusSuccess = Color(0xFF10B981)
val StatusSuccessBg = Color(0xFFDCFCE7)
val StatusWarn = Color(0xFFF59E0B)
val StatusWarnBg = Color(0xFFFEF3C7)
val StatusDanger = Color(0xFFEF4444)
val StatusDangerBg = Color(0xFFFEE2E2)
val StatusInfo = Color(0xFF0284C7)
val StatusInfoBg = Color(0xFFE0F2FE)
val StatusPurple = Color(0xFF7C3AED)
val StatusPurpleBg = Color(0xFFF3E8FF)

// Reusable Brand Brushes
val DayOsPrimaryGradient = Brush.horizontalGradient(
    colors = listOf(MintPrimary, Color(0xFF00C49A), SkyAccent)
)

val DayOsHeroGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF00B87C), Color(0xFF06B6A4), Color(0xFF0EA5E9))
)

val DayOsSoftHeaderGradient = Brush.verticalGradient(
    colors = listOf(Color(0xFFE4FBF3), Color(0xFFEBF6FF), CanvasWhite)
)

val DayOsAiCardGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFFE6FAF3), Color(0xFFEAF6FF))
)
