package com.lagradost.cloudstream4.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

enum class GlassSurfaceRole {
    FrostedCard,
    FrostedSheet,
    FrostedPill,
    LiquidFloatingChrome,
}

@Immutable
data class GlassSurfaceTokens(
    val fillColor: Color,
    val meniscusTopColor: Color,
    val rimTopColor: Color,
    val rimBottomColor: Color,
    val rimWidth: Dp,
    val blurRadius: Dp,
)

object CloudStreamGlassTokens {
    private val DarkFrostedBase = Color(0xFF141D30)
    private val DarkChromeBase = Color(0xFF0B1526)
    private val LightFrostedBase = Color(0xFFFFFFFF)
    private val LightChromeBase = Color(0xFFFFFFFF)

    fun forRole(
        role: GlassSurfaceRole,
        isLight: Boolean,
        accentColor: Color = CloudStreamPalette.Primary,
    ): GlassSurfaceTokens {
        return if (isLight) {
            when (role) {
                GlassSurfaceRole.FrostedCard -> GlassSurfaceTokens(
                    fillColor = LightFrostedBase.copy(alpha = 0.78f),
                    meniscusTopColor = Color.White.copy(alpha = 0.60f),
                    rimTopColor = Color.White.copy(alpha = 0.92f),
                    rimBottomColor = accentColor.copy(alpha = 0.22f),
                    rimWidth = 1.15.dp,
                    blurRadius = 22.dp,
                )

                GlassSurfaceRole.FrostedSheet -> GlassSurfaceTokens(
                    fillColor = LightFrostedBase.copy(alpha = 0.86f),
                    meniscusTopColor = Color.White.copy(alpha = 0.55f),
                    rimTopColor = Color.White.copy(alpha = 0.88f),
                    rimBottomColor = accentColor.copy(alpha = 0.18f),
                    rimWidth = 1.25.dp,
                    blurRadius = 26.dp,
                )

                GlassSurfaceRole.FrostedPill -> GlassSurfaceTokens(
                    fillColor = LightFrostedBase.copy(alpha = 0.76f),
                    meniscusTopColor = Color.White.copy(alpha = 0.45f),
                    rimTopColor = Color.White.copy(alpha = 0.80f),
                    rimBottomColor = accentColor.copy(alpha = 0.18f),
                    rimWidth = 0.9.dp,
                    blurRadius = 16.dp,
                )

                GlassSurfaceRole.LiquidFloatingChrome -> GlassSurfaceTokens(
                    fillColor = LightChromeBase.copy(alpha = 0.76f),
                    meniscusTopColor = Color.White.copy(alpha = 0.58f),
                    rimTopColor = Color.White.copy(alpha = 0.92f),
                    rimBottomColor = accentColor.copy(alpha = 0.35f),
                    rimWidth = 1.25.dp,
                    blurRadius = 20.dp,
                )
            }
        } else {
            when (role) {
                GlassSurfaceRole.FrostedCard -> GlassSurfaceTokens(
                    fillColor = DarkFrostedBase.copy(alpha = 0.72f),
                    meniscusTopColor = Color.White.copy(alpha = 0.22f),
                    rimTopColor = Color.White.copy(alpha = 0.46f),
                    rimBottomColor = accentColor.copy(alpha = 0.24f),
                    rimWidth = 1.15.dp,
                    blurRadius = 22.dp,
                )

                GlassSurfaceRole.FrostedSheet -> GlassSurfaceTokens(
                    fillColor = DarkFrostedBase.copy(alpha = 0.80f),
                    meniscusTopColor = Color.White.copy(alpha = 0.24f),
                    rimTopColor = Color.White.copy(alpha = 0.50f),
                    rimBottomColor = accentColor.copy(alpha = 0.22f),
                    rimWidth = 1.25.dp,
                    blurRadius = 26.dp,
                )

                GlassSurfaceRole.FrostedPill -> GlassSurfaceTokens(
                    fillColor = DarkFrostedBase.copy(alpha = 0.70f),
                    meniscusTopColor = Color.White.copy(alpha = 0.20f),
                    rimTopColor = Color.White.copy(alpha = 0.42f),
                    rimBottomColor = accentColor.copy(alpha = 0.20f),
                    rimWidth = 0.9.dp,
                    blurRadius = 16.dp,
                )

                GlassSurfaceRole.LiquidFloatingChrome -> GlassSurfaceTokens(
                    fillColor = DarkChromeBase.copy(alpha = 0.58f),
                    meniscusTopColor = Color.White.copy(alpha = 0.28f),
                    rimTopColor = Color.White.copy(alpha = 0.56f),
                    rimBottomColor = accentColor.copy(alpha = 0.32f),
                    rimWidth = 1.25.dp,
                    blurRadius = 20.dp,
                )
            }
        }
    }
}

val LocalGlassEnabled = staticCompositionLocalOf { true }

val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }
