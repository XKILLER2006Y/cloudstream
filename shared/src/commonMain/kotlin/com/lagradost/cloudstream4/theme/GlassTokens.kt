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
    private val DarkFrostedBase = Color(0xFF131418)
    private val DarkChromeBase = Color(0xFF0C0D11)
    private val LightFrostedBase = Color(0xFFFFFFFF)
    private val LightChromeBase = Color(0xFFF8F9FB)
    private val LightHairlineInk = Color(0xFF0F1117)

    fun forRole(
        role: GlassSurfaceRole,
        isLight: Boolean,
        accentColor: Color = CloudStreamPalette.Primary,
        config: LiquidGlassConfig = LiquidGlassConfig(),
    ): GlassSurfaceTokens {
        // Scale alpha, rim sheen, and blur dynamically from InstaZen-derived config while preserving contrast floors
        val tintScale = (config.tintAlphaNormalized() / 0.34f).coerceIn(0.65f, 1.45f)
        val rimScale = (config.rimNormalized() / 0.60f).coerceIn(0.45f, 1.45f)
        val blurScale = (config.blurRadiusNormalized() / 18f).coerceIn(0.6f, 1.6f)

        return if (isLight) {
            when (role) {
                GlassSurfaceRole.FrostedCard -> GlassSurfaceTokens(
                    fillColor = LightFrostedBase.copy(alpha = (0.95f * tintScale).coerceIn(0.90f, 0.99f)),
                    meniscusTopColor = Color.White.copy(alpha = (0.14f * rimScale).coerceIn(0.06f, 0.24f)),
                    rimTopColor = Color.White.copy(alpha = 0.96f),
                    rimBottomColor = LightHairlineInk.copy(alpha = (0.15f * rimScale).coerceIn(0.10f, 0.22f)),
                    rimWidth = 0.85.dp,
                    blurRadius = (22f * blurScale).dp,
                )

                GlassSurfaceRole.FrostedSheet -> GlassSurfaceTokens(
                    fillColor = LightFrostedBase.copy(alpha = (0.96f * tintScale).coerceIn(0.92f, 0.99f)),
                    meniscusTopColor = Color.White.copy(alpha = (0.12f * rimScale).coerceIn(0.06f, 0.22f)),
                    rimTopColor = LightHairlineInk.copy(alpha = 0.14f),
                    rimBottomColor = LightHairlineInk.copy(alpha = 0.16f),
                    rimWidth = 0.85.dp,
                    blurRadius = (26f * blurScale).dp,
                )

                GlassSurfaceRole.FrostedPill -> GlassSurfaceTokens(
                    fillColor = LightFrostedBase.copy(alpha = (0.94f * tintScale).coerceIn(0.88f, 0.98f)),
                    meniscusTopColor = Color.White.copy(alpha = (0.14f * rimScale).coerceIn(0.06f, 0.22f)),
                    rimTopColor = Color.White.copy(alpha = (0.85f * rimScale).coerceIn(0.50f, 0.96f)),
                    rimBottomColor = LightHairlineInk.copy(alpha = (0.16f * rimScale).coerceIn(0.10f, 0.24f)),
                    rimWidth = 0.8.dp,
                    blurRadius = (16f * blurScale).dp,
                )

                GlassSurfaceRole.LiquidFloatingChrome -> GlassSurfaceTokens(
                    fillColor = LightChromeBase.copy(alpha = (0.90f * tintScale).coerceIn(0.82f, 0.96f)),
                    meniscusTopColor = Color.White.copy(alpha = (0.24f * rimScale).coerceIn(0.10f, 0.40f)),
                    rimTopColor = Color.White.copy(alpha = (0.92f * rimScale).coerceIn(0.55f, 0.98f)),
                    rimBottomColor = LightHairlineInk.copy(alpha = 0.18f),
                    rimWidth = 0.9.dp,
                    blurRadius = (20f * blurScale).dp,
                )
            }
        } else {
            when (role) {
                GlassSurfaceRole.FrostedCard -> GlassSurfaceTokens(
                    fillColor = DarkFrostedBase.copy(alpha = (0.86f * tintScale).coerceIn(0.74f, 0.94f)),
                    meniscusTopColor = Color.White.copy(alpha = (0.04f * rimScale).coerceIn(0.02f, 0.08f)),
                    rimTopColor = Color.White.copy(alpha = (0.12f * rimScale).coerceIn(0.06f, 0.20f)),
                    rimBottomColor = Color.White.copy(alpha = (0.03f * rimScale).coerceIn(0.01f, 0.06f)),
                    rimWidth = 0.75.dp,
                    blurRadius = (22f * blurScale).dp,
                )

                GlassSurfaceRole.FrostedSheet -> GlassSurfaceTokens(
                    fillColor = DarkFrostedBase.copy(alpha = (0.90f * tintScale).coerceIn(0.80f, 0.96f)),
                    meniscusTopColor = Color.White.copy(alpha = (0.05f * rimScale).coerceIn(0.02f, 0.10f)),
                    rimTopColor = Color.White.copy(alpha = (0.16f * rimScale).coerceIn(0.08f, 0.26f)),
                    rimBottomColor = Color.White.copy(alpha = (0.04f * rimScale).coerceIn(0.01f, 0.08f)),
                    rimWidth = 0.8.dp,
                    blurRadius = (26f * blurScale).dp,
                )

                GlassSurfaceRole.FrostedPill -> GlassSurfaceTokens(
                    fillColor = DarkFrostedBase.copy(alpha = (0.82f * tintScale).coerceIn(0.68f, 0.92f)),
                    meniscusTopColor = Color.White.copy(alpha = (0.05f * rimScale).coerceIn(0.02f, 0.10f)),
                    rimTopColor = Color.White.copy(alpha = (0.16f * rimScale).coerceIn(0.08f, 0.24f)),
                    rimBottomColor = Color.White.copy(alpha = (0.04f * rimScale).coerceIn(0.01f, 0.08f)),
                    rimWidth = 0.7.dp,
                    blurRadius = (16f * blurScale).dp,
                )

                GlassSurfaceRole.LiquidFloatingChrome -> GlassSurfaceTokens(
                    fillColor = DarkChromeBase.copy(alpha = (0.64f * tintScale).coerceIn(0.46f, 0.84f)),
                    meniscusTopColor = Color.White.copy(alpha = (0.12f * rimScale).coerceIn(0.06f, 0.22f)),
                    rimTopColor = Color.White.copy(alpha = (0.28f * rimScale).coerceIn(0.14f, 0.45f)),
                    rimBottomColor = Color.White.copy(alpha = (0.08f * rimScale).coerceIn(0.03f, 0.16f)),
                    rimWidth = 0.9.dp,
                    blurRadius = (20f * blurScale).dp,
                )
            }
        }
    }
}

val LocalGlassEnabled = staticCompositionLocalOf { true }

val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }
