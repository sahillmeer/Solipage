package org.solipage.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.ui.theme.LiteraryClothPalettes
import org.solipage.app.ui.theme.SolipageSerif

/**
 * Typographic clothbound cover generated locally from document metadata.
 * No network fetches and no artificial placeholder imagery.
 */
@Composable
fun BookCover(
    title: String,
    format: DocumentFormat,
    hueIndex: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    cornerRadius: Dp = 8.dp
) {
    val palette = LiteraryClothPalettes[hueIndex.mod(LiteraryClothPalettes.size)]
    val shape = RoundedCornerShape(
        topStart = 3.dp,
        bottomStart = 3.dp,
        topEnd = cornerRadius,
        bottomEnd = cornerRadius
    )

    Box(
        modifier = modifier
            .aspectRatio(0.71f)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.cloth, palette.cloth.copy(alpha = 0.92f))
                )
            )
            .border(
                width = 0.6.dp,
                color = Color.White.copy(alpha = 0.12f),
                shape = shape
            )
    ) {
        // Subtle clothbound spine edge
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(if (compact) 7.dp else 10.dp)
                .background(palette.spine)
        )
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(start = if (compact) 7.dp else 10.dp)
                .width(1.dp)
                .background(Color.White.copy(alpha = 0.12f))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (compact) 13.dp else 18.dp,
                    end = if (compact) 8.dp else 12.dp,
                    top = if (compact) 9.dp else 14.dp,
                    bottom = if (compact) 8.dp else 12.dp
                ),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Subtle foil top rule
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.38f)
                    .height(1.dp)
                    .background(palette.foil.copy(alpha = 0.65f))
            )

            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = SolipageSerif,
                    fontWeight = FontWeight.Normal,
                    fontSize = if (compact) 10.sp else 13.5.sp,
                    lineHeight = if (compact) 13.sp else 17.5.sp
                ),
                color = palette.ink,
                maxLines = if (compact) 3 else 4,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = format.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (compact) 7.5.sp else 9.sp,
                        letterSpacing = 1.sp
                    ),
                    color = palette.foil
                )
                if (!compact) {
                    Spacer(
                        modifier = Modifier
                            .width(10.dp)
                            .height(1.dp)
                            .background(palette.foil.copy(alpha = 0.45f))
                    )
                }
            }
        }
    }
}
