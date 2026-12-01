package com.lagradost.cloudstream4.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Runtime configuration for the InstaZen-inspired iOS 26 Liquid Glass system.
 * Pure Kotlin Multiplatform data model shared across Android Views, Compose, and Desktop.
 */
@Immutable
data class LiquidGlassConfig(
    val enabled: Boolean = true,
    val useShaderEngine: Boolean = true,
    val blurRadius: Int = 18,
    val refractionStrength: Int = 55,
    val refractionDepth: Int = 45,
    val chromaticAberration: Int = 35,
    val cornerRadiusPct: Int = 100,
    val tintOpacity: Int = 34,
    val rimIntensity: Int = DEFAULT_RIM,
    val saturationBoost: Int = DEFAULT_SAT,
    val shadowDepth: Int = DEFAULT_SHADOW,
    val jellyStretch: Int = DEFAULT_STRETCH,
    val wobbleEnabled: Boolean = true,
    val hapticEnabled: Boolean = true,
    val dialogBackdropBlur: Boolean = true,
) {
    fun blurRadiusNormalized(): Float = blurRadius.coerceIn(4, 36).toFloat()
    fun refractionAmountNormalized(): Float = (refractionStrength.coerceIn(0, 100) / 100f)
    fun refractionDepthNormalized(): Float = (refractionDepth.coerceIn(10, 100) / 100f)
    fun chromaticNormalized(): Float = (chromaticAberration.coerceIn(0, 100) / 100f)
    fun cornerScaleNormalized(): Float = (cornerRadiusPct.coerceIn(35, 100) / 100f)
    fun tintAlphaNormalized(): Float = (tintOpacity.coerceIn(5, 85) / 100f)
    fun rimNormalized(): Float = (rimIntensity.coerceIn(0, 100) / 100f)
    fun saturationFactor(): Float = 1f + (saturationBoost.coerceIn(0, 80) / 100f)
    fun shadowNormalized(): Float = (shadowDepth.coerceIn(0, 100) / 100f)
    fun stretchNormalized(): Float = (jellyStretch.coerceIn(0, 100) / 100f)

    companion object {
        const val DEFAULT_RIM = 60
        const val DEFAULT_SAT = 25
        const val DEFAULT_SHADOW = 60
        const val DEFAULT_STRETCH = 25
    }
}

enum class LiquidGlassPreset(val displayName: String) {
    LIQUID_CLEAR("Liquid Clear"),
    IOS_FROSTED("iOS Frosted"),
    VIBRANT_PRISM("Vibrant Prism"),
    SUBTLE_MINIMAL("Subtle Minimal"),
    ULTRA_CRYSTAL("Ultra Crystal");

    fun toConfig(
        enabled: Boolean = true,
        wobbleEnabled: Boolean = true,
        hapticEnabled: Boolean = true,
        dialogBackdropBlur: Boolean = true,
    ): LiquidGlassConfig = when (this) {
        LIQUID_CLEAR -> LiquidGlassConfig(
            enabled = enabled,
            useShaderEngine = true,
            blurRadius = 18,
            refractionStrength = 55,
            refractionDepth = 45,
            chromaticAberration = 35,
            cornerRadiusPct = 100,
            tintOpacity = 34,
            rimIntensity = 60,
            saturationBoost = 25,
            shadowDepth = 60,
            jellyStretch = 25,
            wobbleEnabled = wobbleEnabled,
            hapticEnabled = hapticEnabled,
            dialogBackdropBlur = dialogBackdropBlur,
        )

        IOS_FROSTED -> LiquidGlassConfig(
            enabled = enabled,
            useShaderEngine = false,
            blurRadius = 24,
            refractionStrength = 35,
            refractionDepth = 35,
            chromaticAberration = 15,
            cornerRadiusPct = 100,
            tintOpacity = 52,
            rimIntensity = 55,
            saturationBoost = 20,
            shadowDepth = 55,
            jellyStretch = 20,
            wobbleEnabled = wobbleEnabled,
            hapticEnabled = hapticEnabled,
            dialogBackdropBlur = dialogBackdropBlur,
        )

        VIBRANT_PRISM -> LiquidGlassConfig(
            enabled = enabled,
            useShaderEngine = true,
            blurRadius = 16,
            refractionStrength = 80,
            refractionDepth = 65,
            chromaticAberration = 72,
            cornerRadiusPct = 100,
            tintOpacity = 26,
            rimIntensity = 85,
            saturationBoost = 48,
            shadowDepth = 70,
            jellyStretch = 42,
            wobbleEnabled = wobbleEnabled,
            hapticEnabled = hapticEnabled,
            dialogBackdropBlur = dialogBackdropBlur,
        )

        SUBTLE_MINIMAL -> LiquidGlassConfig(
            enabled = enabled,
            useShaderEngine = true,
            blurRadius = 14,
            refractionStrength = 28,
            refractionDepth = 25,
            chromaticAberration = 10,
            cornerRadiusPct = 90,
            tintOpacity = 42,
            rimIntensity = 38,
            saturationBoost = 12,
            shadowDepth = 35,
            jellyStretch = 14,
            wobbleEnabled = wobbleEnabled,
            hapticEnabled = hapticEnabled,
            dialogBackdropBlur = dialogBackdropBlur,
        )

        ULTRA_CRYSTAL -> LiquidGlassConfig(
            enabled = enabled,
            useShaderEngine = true,
            blurRadius = 12,
            refractionStrength = 92,
            refractionDepth = 78,
            chromaticAberration = 55,
            cornerRadiusPct = 100,
            tintOpacity = 18,
            rimIntensity = 95,
            saturationBoost = 35,
            shadowDepth = 72,
            jellyStretch = 35,
            wobbleEnabled = wobbleEnabled,
            hapticEnabled = hapticEnabled,
            dialogBackdropBlur = dialogBackdropBlur,
        )
    }

    fun matches(config: LiquidGlassConfig): Boolean {
        val target = toConfig(
            enabled = config.enabled,
            wobbleEnabled = config.wobbleEnabled,
            hapticEnabled = config.hapticEnabled,
            dialogBackdropBlur = config.dialogBackdropBlur,
        )
        return config == target
    }
}

val LocalLiquidGlassConfig = staticCompositionLocalOf { LiquidGlassConfig() }
