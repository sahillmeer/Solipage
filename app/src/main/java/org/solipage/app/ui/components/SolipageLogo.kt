package org.solipage.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.solipage.app.ui.theme.SolipageTheme

/**
 * Solipage's geometric single-folio emblem:
 * a quiet spine crease with a turning leaf.
 */
@Composable
fun SolipageLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    folioColor: Color = MaterialTheme.colorScheme.primary,
    leafBackAlpha: Float = 0.28f,
    spineColor: Color = SolipageTheme.colors.bookmark
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Resting back leaf
        val backLeaf = Path().apply {
            moveTo(w * 0.20f, h * 0.20f)
            lineTo(w * 0.50f, h * 0.26f)
            lineTo(w * 0.50f, h * 0.84f)
            lineTo(w * 0.20f, h * 0.78f)
            close()
        }
        drawPath(path = backLeaf, color = folioColor.copy(alpha = leafBackAlpha))

        // Turning front leaf
        val frontLeaf = Path().apply {
            moveTo(w * 0.50f, h * 0.26f)
            cubicTo(
                w * 0.61f, h * 0.16f,
                w * 0.72f, h * 0.15f,
                w * 0.82f, h * 0.19f
            )
            lineTo(w * 0.82f, h * 0.75f)
            cubicTo(
                w * 0.72f, h * 0.72f,
                w * 0.61f, h * 0.74f,
                w * 0.50f, h * 0.84f
            )
            close()
        }
        drawPath(path = frontLeaf, color = folioColor)

        // Subtle bookmark spine rule
        drawLine(
            color = spineColor,
            start = Offset(w * 0.50f, h * 0.26f),
            end = Offset(w * 0.50f, h * 0.84f),
            strokeWidth = (w * 0.048f).coerceAtLeast(1.5f),
            cap = StrokeCap.Round
        )

        // Quiet hairline frame along turning outer edge
        val edge = Path().apply {
            moveTo(w * 0.82f, h * 0.19f)
            lineTo(w * 0.82f, h * 0.75f)
        }
        drawPath(
            path = edge,
            color = folioColor.copy(alpha = 0.5f),
            style = Stroke(width = (w * 0.02f).coerceAtLeast(1f), cap = StrokeCap.Round)
        )
    }
}
