package org.solipage.app.ui.screens.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.solipage.app.ui.components.SolipageLogoMark
import org.solipage.app.ui.theme.SolipageSerif
import org.solipage.app.ui.theme.SolipageTheme

/**
 * Brief, calm Solipage entrance sequence featuring a subtle Y-axis folio page turn.
 * Immediately settles without motion when reduced-motion is active.
 */
@Composable
fun BrandEntrance(
    onFinished: () -> Unit
) {
    val reducedMotion = SolipageTheme.isReducedMotion
    val ext = SolipageTheme.colors

    val turnAngle = remember { Animatable(if (reducedMotion) 0f else -54f) }
    val markAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val wordAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val wordOffsetY = remember { Animatable(if (reducedMotion) 0f else 10f) }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            delay(320)
            onFinished()
            return@LaunchedEffect
        }
        launch {
            markAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            turnAngle.animateTo(0f, tween(560, easing = FastOutSlowInEasing))
        }
        delay(180)
        launch {
            wordAlpha.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        }
        launch {
            wordOffsetY.animateTo(0f, tween(380, easing = FastOutSlowInEasing))
        }
        delay(680)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            SolipageLogoMark(
                size = 64.dp,
                modifier = Modifier.graphicsLayer {
                    alpha = markAlpha.value
                    rotationY = turnAngle.value
                    cameraDistance = 14f * density
                }
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Solipage",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = SolipageSerif,
                    fontSize = 31.sp,
                    letterSpacing = 0.6.sp
                ),
                color = ext.inkPrimary,
                modifier = Modifier.graphicsLayer {
                    alpha = wordAlpha.value
                    translationY = wordOffsetY.value * density
                }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Quiet reading for every page",
                style = MaterialTheme.typography.bodySmall.copy(letterSpacing = 0.5.sp),
                color = ext.inkTertiary,
                modifier = Modifier.graphicsLayer {
                    alpha = wordAlpha.value * 0.85f
                    translationY = wordOffsetY.value * density
                }
            )
        }
    }
}
