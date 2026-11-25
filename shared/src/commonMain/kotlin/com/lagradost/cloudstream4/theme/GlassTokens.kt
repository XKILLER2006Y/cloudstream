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
    private val DarkFrostedBase = Color(0xFF101624)
    private val DarkChromeBase = Color(0xFF0B1526)
    private val LightFrostedBase = Color(0xFFF4F6FA)
    private val LightChromeBase = Color(0xFFFFFFFF)

    fun forRole(
        role: GlassSurfaceRole,
        isLight: Boolean,
        accentColor: Color = CloudStreamPalette.Primary,
    ): GlassSurfaceTokens {
        return if (isLight) {
            when (role) {
                GlassSurfaceRole.FrostedCard -> GlassSurfaceTokens(
                    fillColor = LightFrostedBase.copy(alpha = 0.82f),
                    meniscusTopColor = Color.White.copy(alpha = 0.35f),
                    rimTopColor = Color.White.copy(alpha = 0.72f),
                    rimBottomColor = Color.Black.copy(alpha = 0.10f),
                    rimWidth = 1.dp,
                    blurRadius = 18.dp,
                )

                GlassSurfaceRole.FrostedSheet -> GlassSurfaceTokens(
                    fillColor = LightFrostedBase.copy(alpha = 0.88f),
                    meniscusTopColor = Color.White.copy(alpha = 0.40f),
                    rimTopColor = Color.White.copy(alpha = 0.75f),
                    rimBottomColor = Color.Black.copy(alpha = 0.12f),
                    rimWidth = 1.2.dp,
                    blurRadius = 24.dp,
                )

                GlassSurfaceRole.FrostedPill -> GlassSurfaceTokens(
                    fillColor = LightFrostedBase.copy(alpha = 0.78f),
                    meniscusTopColor = Color.White.copy(alpha = 0.30f),
                    rimTopColor = Color.White.copy(alpha = 0.65f),
                    rimBottomColor = Color.Black.copy(alpha = 0.10f),
                    rimWidth = 0.8.dp,
                    blurRadius = 14.dp,
                )

                GlassSurfaceRole.LiquidFloatingChrome -> GlassSurfaceTokens(
                    fillColor = LightChromeBase.copy(alpha = 0.76f),
                    meniscusTopColor = Color.White.copy(alpha = 0.55f),
                    rimTopColor = Color.White.copy(alpha = 0.90f),
                    rimBottomColor = accentColor.copy(alpha = 0.35f),
                    rimWidth = 1.2.dp,
                    blurRadius = 20.dp,
                )
            }
        } else {
            when (role) {
                GlassSurfaceRole.FrostedCard -> GlassSurfaceTokens(
                    fillColor = DarkFrostedBase.copy(alpha = 0.74f),
                    meniscusTopColor = Color.White.copy(alpha = 0.12f),
                    rimTopColor = Color.White.copy(alpha = 0.28f),
                    rimBottomColor = Color.White.copy(alpha = 0.10f),
                    rimWidth = 1.dp,
                    blurRadius = 18.dp,
                )

                GlassSurfaceRole.FrostedSheet -> GlassSurfaceTokens(
                    fillColor = DarkFrostedBase.copy(alpha = 0.82f),
                    meniscusTopColor = Color.White.copy(alpha = 0.16f),
                    rimTopColor = Color.White.copy(alpha = 0.32f),
                    rimBottomColor = Color.White.copy(alpha = 0.12f),
                    rimWidth = 1.2.dp,
                    blurRadius = 24.dp,
                )

                GlassSurfaceRole.FrostedPill -> GlassSurfaceTokens(
                    fillColor = DarkFrostedBase.copy(alpha = 0.72f),
                    meniscusTopColor = Color.White.copy(alpha = 0.14f),
                    rimTopColor = Color.White.copy(alpha = 0.30f),
                    rimBottomColor = Color.White.copy(alpha = 0.14f),
                    rimWidth = 0.8.dp,
                    blurRadius = 14.dp,
                )

                GlassSurfaceRole.LiquidFloatingChrome -> GlassSurfaceTokens(
                    fillColor = DarkChromeBase.copy(alpha = 0.58f),
                    meniscusTopColor = Color.White.copy(alpha = 0.24f),
                    rimTopColor = Color.White.copy(alpha = 0.50f),
                    rimBottomColor = accentColor.copy(alpha = 0.28f),
                    rimWidth = 1.2.dp,
                    blurRadius = 20.dp,
                )
            }
        }
    }
}

val LocalGlassEnabled = staticCompositionLocalOf { true }

val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }
