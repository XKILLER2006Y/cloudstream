package com.lagradost.cloudstream3.ui.settings

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.utils.LiquidGlassRuntimeConfig
import com.lagradost.cloudstream4.UIPreferences
import com.lagradost.cloudstream4.compose.LiquidGlassPreviewStage
import com.lagradost.cloudstream4.compose.LiquidGlassSegmentedControl
import com.lagradost.cloudstream4.compose.LiquidGlassSlider
import com.lagradost.cloudstream4.compose.LiquidGlassSwitch
import com.lagradost.cloudstream4.theme.GlassSurfaceRole
import com.lagradost.cloudstream4.theme.LiquidGlassConfig
import com.lagradost.cloudstream4.theme.LiquidGlassPreset
import com.lagradost.cloudstream4.theme.LocalLiquidGlassConfig
import com.lagradost.cloudstream4.theme.frostedGlassSurface
import com.mihon.common.preference.PreferenceData
import com.mihon.presentation.settings.collectAsState

/**
 * Interactive Liquid Glass Studio modeled on InstaZen's LiquidGlassSettingsCard:
 * live draggable dock preview, one-tap presets, GPU Shader vs Classic Frosted engine toggle,
 * and tabbed Optics / Surface / Motion tuning sliders synced live to LiquidGlassRuntimeConfig.
 */
@Composable
fun LiquidGlassStudioSection(uiPrefs: UIPreferences) {
    val context = LocalContext.current
    val config = LocalLiquidGlassConfig.current
    var activeTab by remember { mutableIntStateOf(0) }

    fun syncRuntime(ctx: Context) {
        LiquidGlassRuntimeConfig.invalidate(ctx)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Live interactive preview stage (tap or drag across tabs)
        LiquidGlassPreviewStage(config = config)

        // Preset selector row
        Text(
            text = stringResource(R.string.liquid_glass_presets_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LiquidGlassPreset.entries.forEach { preset ->
                val selected = preset.matches(config)
                val pillBg = if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
                }
                val pillBorder = if (selected) {
                    Color.Transparent
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                }
                val pillTextColor = if (selected) {
                    MaterialTheme.colorScheme.surface
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(
                            width = 0.65.dp,
                            color = pillBorder,
                            shape = CircleShape,
                        )
                        .clickable {
                            uiPrefs.applyLiquidGlassPreset(preset)
                            syncRuntime(context)
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = preset.displayName,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = pillTextColor,
                    )
                }
            }
        }

        // Engine toggle: GPU Liquid Shader vs Classic Frosted
        val engineIndex = if (config.useShaderEngine) 0 else 1
        LiquidGlassSegmentedControl(
            options = listOf(
                stringResource(R.string.liquid_glass_engine_gpu),
                stringResource(R.string.liquid_glass_engine_frosted),
            ),
            selectedIndex = engineIndex,
            onSelect = { idx ->
                uiPrefs.glassUseShaderEngine.set(idx == 0)
                syncRuntime(context)
            },
        )

        // Category switcher: Optics / Surface / Motion
        LiquidGlassSegmentedControl(
            options = listOf(
                stringResource(R.string.liquid_glass_tab_optics),
                stringResource(R.string.liquid_glass_tab_surface),
                stringResource(R.string.liquid_glass_tab_motion),
            ),
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
        )

        when (activeTab) {
            0 -> {
                StudioSliderRow(
                    title = stringResource(R.string.liquid_glass_blur_radius),
                    unit = "dp",
                    pref = uiPrefs.glassBlurRadius,
                    range = 4..36,
                    onUpdated = { syncRuntime(context) },
                )
                StudioSliderRow(
                    title = stringResource(R.string.liquid_glass_refraction_strength),
                    unit = "%",
                    pref = uiPrefs.glassRefractionStrength,
                    range = 0..100,
                    onUpdated = { syncRuntime(context) },
                )
                StudioSliderRow(
                    title = stringResource(R.string.liquid_glass_refraction_depth),
                    unit = "%",
                    pref = uiPrefs.glassRefractionDepth,
                    range = 10..100,
                    onUpdated = { syncRuntime(context) },
                )
                StudioSliderRow(
                    title = stringResource(R.string.liquid_glass_chroma),
                    unit = "%",
                    pref = uiPrefs.glassChromaticAberration,
                    range = 0..100,
                    onUpdated = { syncRuntime(context) },
                )
                StudioSliderRow(
                    title = stringResource(R.string.liquid_glass_saturation),
                    unit = "%",
                    pref = uiPrefs.glassSaturationBoost,
                    range = 0..80,
                    onUpdated = { syncRuntime(context) },
                )
            }

            1 -> {
                StudioSliderRow(
                    title = stringResource(R.string.liquid_glass_tint_opacity),
                    unit = "%",
                    pref = uiPrefs.glassTintOpacity,
                    range = 5..85,
                    onUpdated = { syncRuntime(context) },
                )
                StudioSliderRow(
                    title = stringResource(R.string.liquid_glass_rim_light),
                    unit = "%",
                    pref = uiPrefs.glassRimIntensity,
                    range = 0..100,
                    onUpdated = { syncRuntime(context) },
                )
                StudioSliderRow(
                    title = stringResource(R.string.liquid_glass_corner_radius),
                    unit = "%",
                    pref = uiPrefs.glassCornerRadiusPct,
                    range = 35..100,
                    onUpdated = { syncRuntime(context) },
                )
                StudioSliderRow(
                    title = stringResource(R.string.liquid_glass_shadow_depth),
                    unit = "%",
                    pref = uiPrefs.glassShadowDepth,
                    range = 0..100,
                    onUpdated = { syncRuntime(context) },
                )
            }

            else -> {
                StudioSliderRow(
                    title = stringResource(R.string.liquid_glass_jelly_stretch),
                    unit = "%",
                    pref = uiPrefs.glassJellyStretch,
                    range = 0..100,
                    onUpdated = { syncRuntime(context) },
                )
                StudioSwitchRow(
                    title = stringResource(R.string.liquid_glass_wobble_title),
                    subtitle = stringResource(R.string.liquid_glass_wobble_desc),
                    pref = uiPrefs.glassWobble,
                    onUpdated = { syncRuntime(context) },
                )
                StudioSwitchRow(
                    title = stringResource(R.string.liquid_glass_haptics_title),
                    subtitle = stringResource(R.string.liquid_glass_haptics_desc),
                    pref = uiPrefs.glassHaptic,
                    onUpdated = { syncRuntime(context) },
                )
                StudioSwitchRow(
                    title = stringResource(R.string.liquid_glass_dialog_blur_title),
                    subtitle = stringResource(R.string.liquid_glass_dialog_blur_desc),
                    pref = uiPrefs.glassDialogBlur,
                    onUpdated = { syncRuntime(context) },
                )
            }
        }

        // Reset defaults pill button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .frostedGlassSurface(role = GlassSurfaceRole.FrostedPill, shape = CircleShape)
                .clickable {
                    uiPrefs.applyLiquidGlassPreset(LiquidGlassPreset.LIQUID_CLEAR)
                    uiPrefs.glassWobble.set(true)
                    uiPrefs.glassHaptic.set(true)
                    uiPrefs.glassDialogBlur.set(true)
                    syncRuntime(context)
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.liquid_glass_reset_defaults),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}

@Composable
private fun StudioSliderRow(
    title: String,
    unit: String,
    pref: PreferenceData<Int>,
    range: IntRange,
    onUpdated: () -> Unit,
) {
    val value by pref.collectAsState()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(
                    text = "$value$unit",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        LiquidGlassSlider(
            value = value,
            valueRange = range,
            onValueChange = { next ->
                pref.set(next)
                onUpdated()
            },
        )
    }
}

@Composable
private fun StudioSwitchRow(
    title: String,
    subtitle: String,
    pref: PreferenceData<Boolean>,
    onUpdated: () -> Unit,
) {
    val checked by pref.collectAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                pref.set(!checked)
                onUpdated()
            }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LiquidGlassSwitch(
            checked = checked,
            onCheckedChange = { next ->
                pref.set(next)
                onUpdated()
            },
        )
    }
}
