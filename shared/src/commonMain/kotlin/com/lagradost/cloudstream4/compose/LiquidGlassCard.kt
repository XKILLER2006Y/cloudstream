package com.lagradost.cloudstream4.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.theme.GlassSurfaceRole
import com.lagradost.cloudstream4.theme.frostedGlassSurface

/**
 * Optical Frosted Glass Card with Decoupled Backdrop Blur and Specular Depth.
 *
 * Uses live KMP Haze backdrop blur when [com.lagradost.cloudstream4.theme.LocalHazeState] is provided,
 * and falls back cleanly to themed frosted translucency otherwise.
 * Foreground content is never blurred, guaranteeing crisp text and accessible contrast.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.frostedGlassSurface(
            role = GlassSurfaceRole.FrostedCard,
            shape = shape,
        )
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Box(
                modifier = Modifier.padding(16.dp),
                content = content
            )
        }
    }
}
