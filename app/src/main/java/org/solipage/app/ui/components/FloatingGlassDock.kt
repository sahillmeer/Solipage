package org.solipage.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.solipage.app.ui.navigation.SolipageDestination
import org.solipage.app.ui.theme.SolipageTheme
import kotlin.math.abs

/**
 * Pure swipe navigation math shared with JVM unit tests.
 *
 * Convention matches horizontal paging:
 * - Swiping left (`dragDeltaPx < 0`) moves toward the next destination (`index + 1`).
 * - Swiping right (`dragDeltaPx > 0`) moves toward the previous destination (`index - 1`).
 * - Clamps strictly to at most ±1 step per gesture to prevent accidental skips.
 */
object DockSwipeMath {
    const val SWIPE_THRESHOLD_FRACTION = 0.30f
    const val EDGE_RESISTANCE = 0.22f

    fun dragProgress(
        startIndex: Int,
        totalCount: Int,
        totalDragPx: Float,
        tabWidthPx: Float
    ): Float {
        if (totalCount <= 1 || tabWidthPx <= 0f) return 0f
        val maxIndex = (totalCount - 1).toFloat()
        // Negative finger X (swipe left) progresses positively toward next tab
        val raw = startIndex.toFloat() - (totalDragPx / tabWidthPx)
        // Limit visual travel to ±1.25 tabs around the gesture start for calm control
        val clampedStep = raw.coerceIn(startIndex - 1.25f, startIndex + 1.25f)
        return when {
            clampedStep < 0f -> clampedStep * EDGE_RESISTANCE
            clampedStep > maxIndex -> maxIndex + (clampedStep - maxIndex) * EDGE_RESISTANCE
            else -> clampedStep
        }
    }

    fun resolveTargetIndex(
        startIndex: Int,
        totalCount: Int,
        totalDragPx: Float,
        tabWidthPx: Float
    ): Int {
        if (totalCount <= 1 || tabWidthPx <= 0f) return 0
        val thresholdPx = tabWidthPx * SWIPE_THRESHOLD_FRACTION
        val target = when {
            totalDragPx <= -thresholdPx -> startIndex + 1
            totalDragPx >= thresholdPx -> startIndex - 1
            else -> startIndex
        }
        return target.coerceIn(0, totalCount - 1)
    }
}

private val DockOuterShape = RoundedCornerShape(30.dp)
private val DockPillShape = RoundedCornerShape(24.dp)

/**
 * Floating translucent glass-style bottom navigation dock with horizontal swipe navigation.
 *
 * Performance choices:
 * - Zero `BoxWithConstraints` subcomposition; captures track width via `onSizeChanged`.
 * - Active pill translation and icon scale run strictly inside `graphicsLayer` (draw/layer
 *   phase), preventing per-frame layout passes and full-dock recompositions.
 * - Shapes and gradient brushes are cached with `remember` to avoid per-frame allocations.
 * - Intentionally avoids expensive continuous offscreen backdrop blur passes.
 */
@Composable
fun FloatingGlassDock(
    destinations: List<SolipageDestination>,
    currentDestination: SolipageDestination,
    onNavigate: (SolipageDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = SolipageTheme.colors
    val reducedMotion = SolipageTheme.isReducedMotion
    val scope = rememberCoroutineScope()

    val tabCount = destinations.size.coerceAtLeast(1)
    val selectedIndex = destinations.indexOf(currentDestination).coerceAtLeast(0)

    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnNavigate by rememberUpdatedState(onNavigate)
    val currentDestinations by rememberUpdatedState(destinations)
    val currentReducedMotion by rememberUpdatedState(reducedMotion)

    // Continuous float index driving pill translation strictly in graphicsLayer
    val indicatorProgress = remember { Animatable(selectedIndex.toFloat()) }
    var trackWidthPx by remember { mutableIntStateOf(0) }

    val indicatorSpring = remember {
        spring<Float>(
            dampingRatio = 0.88f,
            stiffness = Spring.StiffnessMedium
        )
    }

    LaunchedEffect(selectedIndex, reducedMotion) {
        val target = selectedIndex.toFloat()
        if (abs(indicatorProgress.value - target) > 0.001f) {
            if (reducedMotion) {
                indicatorProgress.snapTo(target)
            } else {
                indicatorProgress.animateTo(target, indicatorSpring)
            }
        }
    }

    val sheenBrush = remember(ext.glassSheenTop, ext.glassSheenBottom) {
        Brush.verticalGradient(
            colors = listOf(
                ext.glassSheenTop,
                Color.Transparent,
                ext.glassSheenBottom
            )
        )
    }
    val borderBrush = remember(ext.glassBorderTop, ext.glassBorderBottom) {
        Brush.verticalGradient(
            colors = listOf(ext.glassBorderTop, ext.glassBorderBottom)
        )
    }
    val pillColor = remember(ext.glassPill, ext.isDark) {
        ext.glassPill.copy(alpha = if (ext.isDark) 0.92f else 0.88f)
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val pillBorderColor = remember(ext.isDark, primaryColor) {
        if (ext.isDark) Color.White.copy(alpha = 0.08f)
        else primaryColor.copy(alpha = 0.12f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .height(66.dp)
                .shadow(
                    elevation = if (ext.isDark) 12.dp else 9.dp,
                    shape = DockOuterShape,
                    ambientColor = ext.dockShadow,
                    spotColor = ext.dockShadow,
                    clip = false
                )
                .clip(DockOuterShape)
                .background(ext.glassSurface)
                .drawBehind {
                    drawRoundRect(
                        brush = sheenBrush,
                        cornerRadius = CornerRadius(30.dp.toPx(), 30.dp.toPx())
                    )
                }
                .border(
                    width = 1.dp,
                    brush = borderBrush,
                    shape = DockOuterShape
                )
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .onSizeChanged { trackWidthPx = it.width }
                    .pointerInput(tabCount) {
                        var startIndex = 0
                        var totalDragPx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = {
                                startIndex = currentSelectedIndex
                                totalDragPx = 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                totalDragPx += dragAmount
                                val widthPx = trackWidthPx.toFloat() / tabCount
                                if (widthPx > 0f) {
                                    val nextProgress = DockSwipeMath.dragProgress(
                                        startIndex = startIndex,
                                        totalCount = tabCount,
                                        totalDragPx = totalDragPx,
                                        tabWidthPx = widthPx
                                    )
                                    scope.launch {
                                        indicatorProgress.snapTo(nextProgress)
                                    }
                                }
                            },
                            onDragEnd = {
                                val widthPx = trackWidthPx.toFloat() / tabCount
                                val targetIndex = DockSwipeMath.resolveTargetIndex(
                                    startIndex = startIndex,
                                    totalCount = tabCount,
                                    totalDragPx = totalDragPx,
                                    tabWidthPx = widthPx
                                )
                                val targetDest = currentDestinations.getOrNull(targetIndex)
                                scope.launch {
                                    if (currentReducedMotion) {
                                        indicatorProgress.snapTo(targetIndex.toFloat())
                                    } else {
                                        indicatorProgress.animateTo(
                                            targetValue = targetIndex.toFloat(),
                                            animationSpec = indicatorSpring
                                        )
                                    }
                                }
                                if (targetDest != null && targetIndex != startIndex) {
                                    currentOnNavigate(targetDest)
                                }
                            },
                            onDragCancel = {
                                val restore = startIndex.toFloat()
                                scope.launch {
                                    if (currentReducedMotion) {
                                        indicatorProgress.snapTo(restore)
                                    } else {
                                        indicatorProgress.animateTo(restore, indicatorSpring)
                                    }
                                }
                            }
                        )
                    }
            ) {
                // Sliding translucent active pill — translated purely on the RenderNode layer
                Box(
                    modifier = Modifier
                        .fillMaxWidth(1f / tabCount)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = indicatorProgress.value * size.width
                        }
                        .padding(horizontal = 2.dp)
                        .clip(DockPillShape)
                        .background(pillColor)
                        .border(
                            width = 0.5.dp,
                            color = pillBorderColor,
                            shape = DockPillShape
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    destinations.forEach { dest ->
                        val isSelected = dest == currentDestination
                        DockTabItem(
                            destination = dest,
                            isSelected = isSelected,
                            reducedMotion = reducedMotion,
                            activeColor = primaryColor,
                            inactiveColor = ext.inkSecondary,
                            onClick = { onNavigate(dest) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockTabItem(
    destination: SolipageDestination,
    isSelected: Boolean,
    reducedMotion: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconTint by animateColorAsState(
        targetValue = if (isSelected) activeColor else inactiveColor,
        animationSpec = tween(if (reducedMotion) 0 else 150),
        label = "dockTabTint"
    )
    val iconScale = animateFloatAsState(
        targetValue = if (isSelected && !reducedMotion) 1.07f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "dockTabScale"
    )
    val interaction = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(DockPillShape)
            .semantics {
                selected = isSelected
                contentDescription = destination.label
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier
                .size(21.dp)
                .graphicsLayer {
                    val s = iconScale.value
                    scaleX = s
                    scaleY = s
                }
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = destination.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                letterSpacing = 0.2.sp
            ),
            color = iconTint,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
    }
}
