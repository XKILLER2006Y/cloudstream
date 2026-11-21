package com.lagradost.cloudstream4.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Optical Liquid Glass Card with Decoupled Optical Translucency and Specular Depth.
 *
 * Strict Decoupling Rule:
 * The background layer contains the translucent slate mesh and specular rim border.
 * The foreground content layer is NEVER blurred or degraded, guaranteeing 100% crisp text
 * and accessible contrast.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier) {
        // 1. Optical Glass Background Layer
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(shape)
                .background(Color(0xFF141722).copy(alpha = 0.65f))
                .border(
                    width = 1.2.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.25f), Color.White.copy(alpha = 0.05f))
                    ),
                    shape = shape
                )
        )
        // 2. Crisp Foreground Content Layer (Never Blurred)
        Box(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}
