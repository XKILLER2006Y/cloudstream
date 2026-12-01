package com.lagradost.cloudstream4.compose

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lagradost.cloudstream4.theme.GlassSurfaceRole
import com.lagradost.cloudstream4.theme.LiquidGlassConfig
import com.lagradost.cloudstream4.theme.LocalLiquidGlassConfig
import com.lagradost.cloudstream4.theme.frostedGlassSurface
import kotlin.math.roundToInt

/**
 * iOS 26 / InstaZen-inspired Liquid Glass Switch with spring-animated thumb,
 * jelly press stretch, and translucent crystal lens rim.
 */
@Composable
fun LiquidGlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val config = LocalLiquidGlassConfig.current
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val accent = MaterialTheme.colorScheme.primary
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current

    val thumbFraction by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(
            dampingRatio = if (config.wobbleEnabled) 0.62f else 0.95f,
            stiffness = 520f,
        ),
        label = "LiquidSwitchPos",
    )
    val stretchDp by animateDpAsState(
        targetValue = if (pressed && config.wobbleEnabled) 6.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
        label = "LiquidSwitchStretch",
    )
    val trackColor by animateColorAsState(
        targetValue = when {
            checked -> accent.copy(alpha = if (enabled) 0.90f else 0.42f)
            isLight -> Color(0xFFD6DAE2).copy(alpha = if (enabled) 0.92f else 0.45f)
            else -> Color(0xFF282A31).copy(alpha = if (enabled) 0.92f else 0.45f)
        },
        label = "LiquidSwitchTrack",
    )
    val trackBorderColor = if (checked) {
        Color.White.copy(alpha = 0.22f)
    } else if (isLight) {
        Color(0x1F0F1117)
    } else {
        Color.White.copy(alpha = 0.12f)
    }

    val clickableMod = if (onCheckedChange != null && enabled) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Switch,
        ) {
            if (config.hapticEnabled) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onCheckedChange(!checked)
        }
    } else {
        Modifier
    }

    // 48dp minimum touch wrapper around 52x30dp pill track
    Box(
        modifier = modifier
            .size(width = 58.dp, height = 48.dp)
            .then(clickableMod),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 30.dp)
                .clip(CircleShape)
                .background(trackColor)
                .border(0.75.dp, trackBorderColor, CircleShape)
                .padding(horizontal = 3.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val thumbWidth = 24.dp + stretchDp
            val travelPx = with(LocalDensity.current) { (52.dp - 6.dp - thumbWidth).toPx() }.coerceAtLeast(0f)
            Box(
                modifier = Modifier
                    .offset { IntOffset((travelPx * thumbFraction).roundToInt(), 0) }
                    .size(width = thumbWidth, height = 24.dp)
                    .shadow(3.dp, CircleShape, spotColor = Color(0x40000000))
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            if (pressed) {
                                listOf(Color(0xFFFFFFFF), Color(0xFFE5E7EB))
                            } else {
                                listOf(Color(0xFFFFFFFF), Color(0xFFF3F4F6))
                            }
                        )
                    )
                    .border(
                        width = 0.75.dp,
                        brush = Brush.verticalGradient(
                            listOf(Color.White, Color.White.copy(alpha = 0.28f))
                        ),
                        shape = CircleShape,
                    )
            )
        }
    }
}

/**
 * iOS 26 / InstaZen-inspired Liquid Glass Slider with elastic refractive pill thumb
 * that inflates and clarifies during active scrubbing.
 */
@Composable
fun LiquidGlassSlider(
    value: Int,
    valueRange: IntProgression,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val config = LocalLiquidGlassConfig.current
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val accent = MaterialTheme.colorScheme.primary
    val haptics = LocalHapticFeedback.current
    val minVal = valueRange.first
    val maxVal = valueRange.last.coerceAtLeast(minVal + 1)
    val span = (maxVal - minVal).toFloat()

    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember(value) {
        mutableFloatStateOf(((value - minVal) / span).coerceIn(0f, 1f))
    }
    var lastHapticValue by remember { mutableIntStateOf(value) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    val activeFraction = if (dragging) dragFraction else ((value - minVal) / span).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = activeFraction,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "LiquidSliderFrac",
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (dragging) 1.24f else 1f,
        animationSpec = spring(
            dampingRatio = if (config.wobbleEnabled) 0.58f else 0.92f,
            stiffness = 500f,
        ),
        label = "LiquidSliderThumb",
    )

    fun updateFromX(xPx: Float) {
        val frac = (xPx / trackWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        dragFraction = frac
        val snapped = (minVal + (frac * span).roundToInt()).coerceIn(minVal, maxVal)
        if (snapped != lastHapticValue) {
            lastHapticValue = snapped
            if (config.hapticEnabled) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onValueChange(snapped)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(enabled, minVal, maxVal) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    updateFromX(offset.x)
                }
            }
            .pointerInput(enabled, minVal, maxVal) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        updateFromX(offset.x)
                    },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        updateFromX(change.position.x)
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        // Frosted track
        val trackBg = if (isLight) Color(0x1F0F1117) else Color(0x29FFFFFF)
        val trackBorder = if (isLight) Color(0x140F1117) else Color(0x1FFFFFFF)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(trackBg)
                .border(0.6.dp, trackBorder, CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(accent.copy(alpha = 0.85f), accent)
                        )
                    )
            )
        }

        // Floating crystal pill thumb
        val thumbW = (28f * thumbScale).dp
        val thumbH = (18f * thumbScale).dp
        val thumbWpx = with(LocalDensity.current) { thumbW.toPx() }
        val offsetX = ((trackWidthPx - thumbWpx).coerceAtLeast(0f) * animatedFraction).roundToInt()

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX, 0) }
                .size(width = thumbW, height = thumbH)
                .shadow(if (dragging) 8.dp else 3.dp, CircleShape, spotColor = Color(0x4D000000))
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        if (dragging) {
                            listOf(Color(0xCCFFFFFF), Color(0x99F3F4F6))
                        } else {
                            listOf(Color(0xFFFFFFFF), Color(0xFFF3F4F6))
                        }
                    )
                )
                .border(
                    width = 0.8.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.90f), Color.White.copy(alpha = 0.28f))
                    ),
                    shape = CircleShape,
                )
        )
    }
}

/**
 * Spring-animated segmented glass capsule ported from InstaZen's GlassSegment.
 */
@Composable
fun LiquidGlassSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val config = LocalLiquidGlassConfig.current
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val accent = MaterialTheme.colorScheme.primary
    val haptics = LocalHapticFeedback.current

    val clampedIndex = selectedIndex.coerceIn(0, options.lastIndex)
    val animatedIndex by animateFloatAsState(
        targetValue = clampedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = if (config.wobbleEnabled) 0.66f else 0.94f,
            stiffness = 460f,
        ),
        label = "GlassSegmentIndex",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .frostedGlassSurface(role = GlassSurfaceRole.FrostedPill, shape = CircleShape)
            .padding(3.dp),
    ) {
        val segWidth = maxWidth / options.size
        val segWidthPx = with(LocalDensity.current) { segWidth.toPx() }
        val pillOffsetX = (animatedIndex * segWidthPx).roundToInt()

        // Sliding neutral crystal lens thumb
        Box(
            modifier = Modifier
                .offset { IntOffset(pillOffsetX, 0) }
                .width(segWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        if (isLight) {
                            listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF3F4F6).copy(alpha = 0.92f))
                        } else {
                            listOf(Color.White.copy(alpha = 0.15f), Color.White.copy(alpha = 0.09f))
                        }
                    )
                )
                .border(
                    width = 0.75.dp,
                    brush = Brush.verticalGradient(
                        if (isLight) {
                            listOf(Color.Black.copy(alpha = 0.08f), Color.Black.copy(alpha = 0.04f))
                        } else {
                            listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.06f))
                        }
                    ),
                    shape = CircleShape,
                )
        )

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { index, label ->
                val isSelected = index == clampedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable {
                            if (config.hapticEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSelect(index)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Interactive live preview stage modeled on InstaZen's GlassPreviewView:
 * displays 3 selectable vibrant bokeh/aurora scenes with a live draggable 5-tab
 * Liquid Glass dock pill reflecting all current optical & physics settings.
 */
@Composable
fun LiquidGlassPreviewStage(
    config: LiquidGlassConfig,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var sceneIndex by remember { mutableIntStateOf(0) }
    var activeTab by remember { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var dockWidthPx by remember { mutableFloatStateOf(1f) }
    val tabLabels = remember { listOf("Home", "Search", "Library", "Saves", "Setup") }

    val targetFraction = (activeTab + 0.5f) / tabLabels.size.toFloat()
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = if (config.wobbleEnabled) 0.58f else 0.92f,
            stiffness = 480f,
        ),
        label = "PreviewPillX",
    )
    val pillScale by animateFloatAsState(
        targetValue = if (dragging) 1.14f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "PreviewPillScale",
    )

    val sceneNames = remember { listOf("Obsidian Cinema", "Amber Film", "Silver Mist") }
    val sceneColors = when (sceneIndex) {
        1 -> listOf(Color(0xFF140E0B), Color(0xFFB45309), Color(0xFF9F1239), Color(0xFFD97706))
        2 -> listOf(Color(0xFF111318), Color(0xFF475569), Color(0xFF94A3B8), Color(0xFFCBD5E1))
        else -> listOf(Color(0xFF0A0B0E), Color(0xFF1E222A), Color(0xFFD97706), Color(0xFF475569))
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
                .clip(RoundedCornerShape(20.dp))
                .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                .semantics { contentDescription = "Interactive Liquid Glass Preview" },
        ) {
            // Editorial cinema backdrop behind the dock preview
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.verticalGradient(listOf(sceneColors[0], sceneColors[1].copy(alpha = 0.42f))),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(sceneColors[2].copy(alpha = 0.46f), Color.Transparent),
                        center = Offset(size.width * 0.24f, size.height * 0.32f),
                        radius = size.width * 0.45f,
                    ),
                    center = Offset(size.width * 0.24f, size.height * 0.32f),
                    radius = size.width * 0.45f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(sceneColors[3].copy(alpha = 0.44f), Color.Transparent),
                        center = Offset(size.width * 0.78f, size.height * 0.68f),
                        radius = size.width * 0.42f,
                    ),
                    center = Offset(size.width * 0.78f, size.height * 0.68f),
                    radius = size.width * 0.42f,
                )
                // Simulated media poster tiles passing behind the glass dock
                val cardW = size.width * 0.19f
                for (i in 0 until 4) {
                    val left = size.width * (0.06f + i * 0.23f)
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.10f),
                        topLeft = Offset(left, size.height * 0.26f),
                        size = Size(cardW, size.height * 0.64f),
                        cornerRadius = CornerRadius(20f, 20f),
                    )
                }
            }

            // Scene switcher badge (top-right)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(CircleShape)
                    .background(Color(0x990D0E12))
                    .border(0.75.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                    .clickable { sceneIndex = (sceneIndex + 1) % sceneNames.size }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = sceneNames[sceneIndex],
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            // Interactive floating glass dock inside preview
            val cornerDp = (28f * config.cornerScaleNormalized()).dp
            val dockShape = RoundedCornerShape(cornerDp)
            val tintAlpha = config.tintAlphaNormalized().coerceIn(0.18f, 0.80f)
            val rimAlpha = (0.16f + config.rimNormalized() * 0.34f).coerceIn(0.12f, 0.56f)
            val shadowDp = (14f * config.shadowNormalized()).dp

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .fillMaxWidth()
                    .height(52.dp)
                    .shadow(shadowDp, dockShape, spotColor = Color(0x88000000))
                    .clip(dockShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF0F1014).copy(alpha = tintAlpha),
                                Color(0xFF090A0D).copy(alpha = (tintAlpha + 0.14f).coerceAtMost(0.90f)),
                            )
                        )
                    )
                    .border(
                        width = 0.85.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = rimAlpha),
                                Color.White.copy(alpha = rimAlpha * 0.28f),
                            )
                        ),
                        shape = dockShape,
                    )
                    .onSizeChanged { dockWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                    .pointerInput(tabLabels.size, config.hapticEnabled) {
                        detectTapGestures { offset ->
                            val idx = ((offset.x / dockWidthPx) * tabLabels.size).toInt().coerceIn(0, tabLabels.lastIndex)
                            if (idx != activeTab && config.hapticEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            activeTab = idx
                        }
                    }
                    .pointerInput(tabLabels.size, config.hapticEnabled) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragging = true },
                            onDragEnd = { dragging = false },
                            onDragCancel = { dragging = false },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val idx = ((change.position.x / dockWidthPx) * tabLabels.size).toInt().coerceIn(0, tabLabels.lastIndex)
                                if (idx != activeTab) {
                                    activeTab = idx
                                    if (config.hapticEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            },
                        )
                    },
            ) {
                // Chromatic edge & subtle top meniscus overlay
                val chromaAlpha = config.chromaticNormalized() * 0.24f
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.10f * config.rimNormalized()), Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.35f,
                        )
                    )
                    if (chromaAlpha > 0.02f && config.useShaderEngine) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color.White.copy(alpha = chromaAlpha),
                                    Color.Transparent,
                                    Color(0xFFE2E8F0).copy(alpha = chromaAlpha),
                                )
                            ),
                            cornerRadius = CornerRadius(size.height * 0.5f, size.height * 0.5f),
                            style = Stroke(width = 1.8f),
                        )
                    }
                }

                // Floating refractive pill lens
                val tabW = dockWidthPx / tabLabels.size
                val lensWpx = (tabW * 0.84f * pillScale)
                val lensCenterX = animatedFraction * dockWidthPx
                val lensLeftPx = (lensCenterX - lensWpx * 0.5f).coerceIn(4f, (dockWidthPx - lensWpx - 4f).coerceAtLeast(4f))
                val lensW = with(LocalDensity.current) { lensWpx.toDp() }
                val lensH = (38f * pillScale).coerceAtMost(44f).dp

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset { IntOffset(lensLeftPx.roundToInt(), 0) }
                        .size(width = lensW, height = lensH)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                if (config.useShaderEngine) {
                                    listOf(
                                        Color.White.copy(alpha = 0.22f),
                                        Color.White.copy(alpha = 0.10f),
                                    )
                                } else {
                                    listOf(
                                        Color.White.copy(alpha = 0.18f),
                                        Color.White.copy(alpha = 0.08f),
                                    )
                                }
                            )
                        )
                        .border(
                            width = 0.75.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = rimAlpha),
                                    Color.White.copy(alpha = rimAlpha * 0.28f),
                                )
                            ),
                            shape = CircleShape,
                        )
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabLabels.forEachIndexed { idx, label ->
                        val selected = idx == activeTab
                        val iconTint = if (selected) Color.White else Color.White.copy(alpha = 0.56f)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .semantics { contentDescription = label },
                            contentAlignment = Alignment.Center,
                        ) {
                            PreviewDockIcon(tabIndex = idx, tint = iconTint)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}

@Composable
private fun PreviewDockIcon(tabIndex: Int, tint: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (tabIndex) {
            0 -> { // Home
                val path = Path().apply {
                    moveTo(w * 0.16f, h * 0.44f)
                    lineTo(w * 0.50f, h * 0.16f)
                    lineTo(w * 0.84f, h * 0.44f)
                    lineTo(w * 0.84f, h * 0.84f)
                    lineTo(w * 0.16f, h * 0.84f)
                    close()
                }
                drawPath(path, color = tint, style = stroke)
            }
            1 -> { // Search
                val r = w * 0.27f
                val cx = w * 0.43f
                val cy = h * 0.43f
                drawCircle(color = tint, radius = r, center = Offset(cx, cy), style = stroke)
                drawLine(
                    color = tint,
                    start = Offset(cx + r * 0.72f, cy + r * 0.72f),
                    end = Offset(w * 0.85f, h * 0.85f),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round,
                )
            }
            2 -> { // Library
                val path = Path().apply {
                    moveTo(w * 0.24f, h * 0.16f)
                    lineTo(w * 0.76f, h * 0.16f)
                    lineTo(w * 0.76f, h * 0.84f)
                    lineTo(w * 0.50f, h * 0.64f)
                    lineTo(w * 0.24f, h * 0.84f)
                    close()
                }
                drawPath(path, color = tint, style = stroke)
            }
            3 -> { // Downloads
                drawLine(
                    color = tint,
                    start = Offset(w * 0.50f, h * 0.16f),
                    end = Offset(w * 0.50f, h * 0.64f),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round,
                )
                val arrow = Path().apply {
                    moveTo(w * 0.30f, h * 0.46f)
                    lineTo(w * 0.50f, h * 0.66f)
                    lineTo(w * 0.70f, h * 0.46f)
                }
                drawPath(arrow, color = tint, style = stroke)
                val tray = Path().apply {
                    moveTo(w * 0.18f, h * 0.72f)
                    lineTo(w * 0.18f, h * 0.84f)
                    lineTo(w * 0.82f, h * 0.84f)
                    lineTo(w * 0.82f, h * 0.72f)
                }
                drawPath(tray, color = tint, style = stroke)
            }
            else -> { // Settings
                drawCircle(color = tint, radius = w * 0.16f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
                drawCircle(color = tint, radius = w * 0.34f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
            }
        }
    }
}
