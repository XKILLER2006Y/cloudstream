package com.lagradost.cloudstream4.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import kotlin.math.max

@Composable
fun GlassAuroraBackdrop(
    enabled: Boolean = LocalGlassEnabled.current,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            CompositionLocalProvider(
                LocalHazeState provides null,
                LocalContentColor provides MaterialTheme.colorScheme.onBackground,
            ) {
                content()
            }
        }
        return
    }

    val hazeState = remember { HazeState() }
    val baseBg = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val isLight = baseBg.luminance() > 0.5f
    val zenithAlpha = if (isLight) 0.16f else 0.035f
    val accentAlpha = if (isLight) 0.025f else 0.03f

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
                .drawBehind {
                    drawRect(color = baseBg)
                    val radiusZenith = max(size.width, size.height) * 0.78f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = zenithAlpha), Color.Transparent),
                            center = Offset(size.width * 0.50f, -size.height * 0.05f),
                            radius = radiusZenith,
                        ),
                        radius = radiusZenith,
                        center = Offset(size.width * 0.50f, -size.height * 0.05f),
                    )
                    val radiusAccent = max(size.width, size.height) * 0.70f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(primary.copy(alpha = accentAlpha), Color.Transparent),
                            center = Offset(size.width * 0.82f, size.height * 0.14f),
                            radius = radiusAccent,
                        ),
                        radius = radiusAccent,
                        center = Offset(size.width * 0.82f, size.height * 0.14f),
                    )
                }
        )
        CompositionLocalProvider(
            LocalHazeState provides hazeState,
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
        ) {
            content()
        }
    }
}

@Composable
fun Modifier.glassBackdropSource(
    hazeState: HazeState,
    enabled: Boolean = LocalGlassEnabled.current,
): Modifier = if (enabled) this.hazeSource(state = hazeState) else this

@Composable
fun Modifier.frostedGlassSurface(
    role: GlassSurfaceRole = GlassSurfaceRole.FrostedCard,
    shape: Shape = RoundedCornerShape(16.dp),
    enabled: Boolean = LocalGlassEnabled.current,
    hazeState: HazeState? = LocalHazeState.current,
): Modifier {
    if (!enabled) {
        return this
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow, shape)
    }

    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val accentColor = MaterialTheme.colorScheme.primary
    val glassConfig = LocalLiquidGlassConfig.current
    val tokens = CloudStreamGlassTokens.forRole(
        role = role,
        isLight = isLight,
        accentColor = accentColor,
        config = glassConfig,
    )

    val clipped = this.clip(shape)
    val blurredBase = if (hazeState != null) {
        val blurStyle = remember(tokens.blurRadius, tokens.fillColor) {
            HazeBlurStyle {
                blurRadius(tokens.blurRadius)
                colorEffects(listOf(HazeColorEffect.tint(tokens.fillColor)))
            }
        }
        clipped.hazeBlur(
            input = HazeInput.Sources(hazeState),
            style = blurStyle,
        )
    } else {
        clipped
    }

    val drawSolidFill = hazeState == null
    return blurredBase.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val strokePx = tokens.rimWidth.toPx()
        val meniscusHeight = (size.height * 0.24f).coerceAtMost(28.dp.toPx()).coerceAtLeast(1f)
        val meniscusBrush = Brush.verticalGradient(
            colors = listOf(tokens.meniscusTopColor, Color.Transparent),
            startY = 0f,
            endY = meniscusHeight,
        )
        val rimBrush = Brush.verticalGradient(
            colors = listOf(tokens.rimTopColor, tokens.rimBottomColor),
            startY = 0f,
            endY = size.height.coerceAtLeast(1f),
        )

        onDrawBehind {
            if (drawSolidFill) {
                drawOutline(outline = outline, color = tokens.fillColor)
            }
            drawRect(brush = meniscusBrush, size = Size(size.width, meniscusHeight))
            drawOutline(
                outline = outline,
                brush = rimBrush,
                style = Stroke(width = strokePx),
            )
        }
    }
}

@Composable
fun Modifier.liquidGlassChrome(
    shape: Shape = CircleShape,
    enabled: Boolean = LocalGlassEnabled.current,
    hazeState: HazeState? = LocalHazeState.current,
): Modifier = frostedGlassSurface(
    role = GlassSurfaceRole.LiquidFloatingChrome,
    shape = shape,
    enabled = enabled,
    hazeState = hazeState,
)
