package com.lagradost.cloudstream4.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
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
        return this.background(MaterialTheme.colorScheme.surfaceContainer, shape)
    }

    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val accentColor = MaterialTheme.colorScheme.primary
    val tokens = CloudStreamGlassTokens.forRole(
        role = role,
        isLight = isLight,
        accentColor = accentColor,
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
        val meniscusHeight = (size.height * 0.38f).coerceAtLeast(1f)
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
                style = Stroke(width = strokePx * 2f),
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
