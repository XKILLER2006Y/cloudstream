package com.lagradost.cloudstream3.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import com.lagradost.cloudstream4.theme.LiquidGlassConfig
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Fast cached reader & live-change dispatcher for Liquid Glass Studio parameters
 * stored in Android DefaultSharedPreferences (matching DevicePreferenceStore keys).
 */
object LiquidGlassRuntimeConfig {
    private const val KEY_ENABLED = "ios_liquid_glass_ui_key"
    private const val KEY_SHADER = "liquid_glass_shader_engine_key"
    private const val KEY_BLUR = "liquid_glass_blur_radius_key"
    private const val KEY_REF_STRENGTH = "liquid_glass_refraction_strength_key"
    private const val KEY_REF_DEPTH = "liquid_glass_refraction_depth_key"
    private const val KEY_CHROMA = "liquid_glass_chroma_key"
    private const val KEY_CORNER = "liquid_glass_corner_pct_key"
    private const val KEY_TINT = "liquid_glass_tint_opacity_key"
    private const val KEY_RIM = "liquid_glass_rim_intensity_key"
    private const val KEY_SAT = "liquid_glass_saturation_key"
    private const val KEY_SHADOW = "liquid_glass_shadow_depth_key"
    private const val KEY_STRETCH = "liquid_glass_stretch_key"
    private const val KEY_WOBBLE = "liquid_glass_wobble_key"
    private const val KEY_HAPTIC = "liquid_glass_haptic_key"
    private const val KEY_DIALOG_BLUR = "liquid_glass_dialog_blur_key"

    fun interface Listener {
        fun onLiquidGlassConfigChanged(config: LiquidGlassConfig)
    }

    @Volatile
    private var cached: LiquidGlassConfig? = null
    private val listeners = CopyOnWriteArraySet<Listener>()

    fun get(context: Context?): LiquidGlassConfig {
        cached?.let { return it }
        if (context == null) return LiquidGlassConfig()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        return readFromPrefs(prefs).also { cached = it }
    }

    fun invalidate(context: Context? = null) {
        if (context == null) {
            cached = null
            return
        }
        val prefs = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        val fresh = readFromPrefs(prefs)
        cached = fresh
        GlassHelper.setCachedEnabled(fresh.enabled)
        for (listener in listeners) {
            try {
                listener.onLiquidGlassConfigChanged(fresh)
            } catch (_: Throwable) {}
        }
    }

    fun addListener(listener: Listener) {
        listeners.add(listener)
    }

    fun removeListener(listener: Listener) {
        listeners.remove(listener)
    }

    private fun readFromPrefs(prefs: SharedPreferences): LiquidGlassConfig = LiquidGlassConfig(
        enabled = prefs.getBoolean(KEY_ENABLED, true),
        useShaderEngine = prefs.getBoolean(KEY_SHADER, true),
        blurRadius = prefs.getInt(KEY_BLUR, 18).coerceIn(4, 36),
        refractionStrength = prefs.getInt(KEY_REF_STRENGTH, 55).coerceIn(0, 100),
        refractionDepth = prefs.getInt(KEY_REF_DEPTH, 45).coerceIn(10, 100),
        chromaticAberration = prefs.getInt(KEY_CHROMA, 35).coerceIn(0, 100),
        cornerRadiusPct = prefs.getInt(KEY_CORNER, 100).coerceIn(35, 100),
        tintOpacity = prefs.getInt(KEY_TINT, 34).coerceIn(5, 85),
        rimIntensity = prefs.getInt(KEY_RIM, LiquidGlassConfig.DEFAULT_RIM).coerceIn(0, 100),
        saturationBoost = prefs.getInt(KEY_SAT, LiquidGlassConfig.DEFAULT_SAT).coerceIn(0, 80),
        shadowDepth = prefs.getInt(KEY_SHADOW, LiquidGlassConfig.DEFAULT_SHADOW).coerceIn(0, 100),
        jellyStretch = prefs.getInt(KEY_STRETCH, LiquidGlassConfig.DEFAULT_STRETCH).coerceIn(0, 100),
        wobbleEnabled = prefs.getBoolean(KEY_WOBBLE, true),
        hapticEnabled = prefs.getBoolean(KEY_HAPTIC, true),
        dialogBackdropBlur = prefs.getBoolean(KEY_DIALOG_BLUR, true),
    )
}
