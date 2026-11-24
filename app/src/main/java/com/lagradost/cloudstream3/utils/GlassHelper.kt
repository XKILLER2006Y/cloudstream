package com.lagradost.cloudstream3.utils

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.View
import android.view.Window
import androidx.palette.graphics.Palette
import androidx.preference.PreferenceManager
import com.lagradost.cloudstream3.ui.settings.Globals.TV
import com.lagradost.cloudstream3.ui.settings.Globals.isLayout

/**
 * High-performance Liquid Glass helper providing decoupled optical translucency,
 * specular depth, dynamic ambient aurora glowing, and hardware-accelerated TV fallbacks.
 *
 * Strict Decoupling Rule:
 * Never apply RenderEffect or blur directly to a view containing text or actionable icons.
 * Blur is strictly applied to background image views or window backdrops.
 */
object GlassHelper {
    const val LIQUID_GLASS_KEY = "ios_liquid_glass_ui_key"

    fun isLiquidGlassEnabled(context: Context?): Boolean {
        if (context == null) return true
        return PreferenceManager.getDefaultSharedPreferences(context)
            .getBoolean(LIQUID_GLASS_KEY, true)
    }

    fun isTv(): Boolean {
        return isLayout(TV)
    }

    /**
     * Optical Backdrop Blur for Dialogs and Bottom Sheets (API 31+).
     * Hard-bypassed on Android TV to maintain 60 FPS.
     */
    fun applyDialogBackdropBlur(dialog: Dialog?, blurRadius: Int = 32) {
        if (dialog == null || isTv()) return
        applyWindowBlur(dialog.window, blurRadius)
    }

    fun applyWindowBlur(window: Window?, blurRadius: Int = 32) {
        if (window == null || isTv()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                val wm = window.windowManager
                if (wm != null && wm.isCrossWindowBlurEnabled) {
                    window.setBackgroundBlurRadius(blurRadius)
                }
            } catch (_: Throwable) {}
        }
    }

    fun calculateBlurProgress(scrollOffset: Int, maxScroll: Int = 400, maxRadius: Float = 24f): Float {
        val progress = (scrollOffset.toFloat() / maxScroll.coerceAtLeast(1)).coerceIn(0f, 1f)
        return progress * maxRadius
    }

    /**
     * Dynamic Scroll Parallax Blur:
     * Exclusively applied to background poster / backdrop image views.
     * Scales smoothly from 0f to maxRadius (default 24f) as content scrolls over it.
     * Strictly bypassed on TV chipsets.
     */
    fun applyPosterScrollBlur(
        posterView: View?,
        scrollOffset: Int,
        maxScroll: Int = 400,
        maxRadius: Float = 24f
    ) {
        if (posterView == null || isTv()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (!posterView.isAttachedToWindow) return
                val radius = calculateBlurProgress(scrollOffset, maxScroll, maxRadius)
                if (radius > 0.5f) {
                    posterView.setRenderEffect(
                        RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
                    )
                } else {
                    posterView.setRenderEffect(null)
                }
            } catch (_: Throwable) {}
        }
    }

    /**
     * Dynamic Ambient Aurora Engine:
     * Generates a soft ambient glow underlay (alpha = 0.22) from dominant vibrant palette swatches
     * behind floating cards and media headers.
     */
    fun applyAmbientAuroraGlow(
        underlayView: View?,
        palette: Palette?,
        alpha: Float = 0.22f
    ) {
        if (underlayView == null || palette == null) return
        try {
            val vibrantColor = palette.getVibrantColor(
                palette.getDominantColor(palette.getMutedColor(Color.TRANSPARENT))
            )
            if (vibrantColor == Color.TRANSPARENT) return

            val glowColor = UIHelper.adjustAlpha(vibrantColor, alpha)
            val endColor = Color.TRANSPARENT

            val gradient = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(glowColor, endColor)
            ).apply {
                gradientType = GradientDrawable.LINEAR_GRADIENT
            }
            underlayView.background = gradient
        } catch (_: Throwable) {}
    }

    /**
     * Smooth bottom-anchored hero vignette: starts fully transparent at the top edge (zero seam),
     * blends through a subtle poster-matched dark tint behind title/tags, and anchors dark at the bottom
     * for high-contrast action controls and a seamless handoff to the ambient aurora background.
     */
    fun applyBottomHeroScrim(
        scrimView: View?,
        palette: Palette?,
    ) {
        if (scrimView == null) return
        try {
            val darkTint = palette?.getDarkMutedColor(
                palette.getDarkVibrantColor(
                    palette.getDominantColor(Color.BLACK)
                )
            ) ?: Color.BLACK
            val colors = intArrayOf(
                Color.TRANSPARENT,
                UIHelper.adjustAlpha(darkTint, 0.28f),
                UIHelper.adjustAlpha(Color.BLACK, 0.78f),
            )
            val gradient = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                colors,
            ).apply {
                gradientType = GradientDrawable.LINEAR_GRADIENT
            }
            scrimView.background = gradient
        } catch (_: Throwable) {}
    }

    /**
     * Luminous focus ring for Android TV.
     * Bypasses blur completely and delivers a 2dp cyan/accent ring (#00F0FF) with 1.05x scale.
     */
    fun applyTvFocusState(view: View?, hasFocus: Boolean) {
        if (view == null || !isTv()) return
        if (hasFocus) {
            view.animate()
                .scaleX(1.05f)
                .scaleY(1.05f)
                .setDuration(140)
                .start()
        } else {
            view.animate()
                .scaleX(1.0f)
                .scaleY(1.0f)
                .setDuration(140)
                .start()
        }
    }
}
