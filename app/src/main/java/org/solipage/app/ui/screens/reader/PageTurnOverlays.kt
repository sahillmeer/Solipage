package org.solipage.app.ui.screens.reader

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.View
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import org.solipage.app.data.reader.PageTurnDirection
import org.solipage.app.data.reader.PageTurnMath
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private const val CURL_MESH_COLS = 28
private const val CURL_MESH_ROWS = 1

/**
 * Genuine cylindrical Page Curl renderer backed by Android's native hardware-accelerated
 * `Canvas.drawBitmapMesh`. Draws cast shadow, curved front face, curled underside leaf,
 * crest highlight, and crease shadow with zero extra bitmap allocations per frame.
 */
@Composable
fun PageCurlOverlay(
    bitmap: Bitmap,
    progress: Float,
    direction: PageTurnDirection,
    backPaperColorInt: Int,
    isDarkSurface: Boolean,
    modifier: Modifier = Modifier
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val vertexCount = (CURL_MESH_COLS + 1) * (CURL_MESH_ROWS + 1)
    val verts = remember { FloatArray(vertexCount * 2) }
    val shadowPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val backLeafPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val crestPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val edgePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 1.5f; style = Paint.Style.STROKE } }
    val backPath = remember { Path() }

    ComposeCanvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f || bitmap.isRecycled) return@ComposeCanvas

        val foldX = PageTurnMath.curlFoldX(clampedProgress, w, direction)
        val radius = PageTurnMath.curlCylinderRadius(clampedProgress, w)
        val backWidth = PageTurnMath.curlBackLeafWidth(clampedProgress, w)
        val castShadowAlpha = (PageTurnMath.curlCastShadowAlpha(clampedProgress) * 255f).roundToInt()
        val crestAlpha = (PageTurnMath.curlCrestHighlightAlpha(clampedProgress) * 255f).roundToInt()

        // Build reusable 28x1 cylindrical mesh vertices
        var vi = 0
        for (row in 0..CURL_MESH_ROWS) {
            val v = row.toFloat() / CURL_MESH_ROWS.toFloat()
            for (col in 0..CURL_MESH_COLS) {
                val u = col.toFloat() / CURL_MESH_COLS.toFloat()
                val (vx, vy) = PageTurnMath.curlMeshVertex(u, v, w, h, clampedProgress, direction)
                verts[vi++] = vx
                verts[vi++] = vy
            }
        }

        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas

            // 1. Cast drop shadow on the revealed incoming page underneath the lifted leaf
            if (castShadowAlpha > 2) {
                val shadowSpread = max(18f, radius * 0.95f)
                val (sStart, sEnd) = when (direction) {
                    PageTurnDirection.FORWARD -> foldX to (foldX + shadowSpread)
                    PageTurnDirection.BACKWARD -> (foldX - shadowSpread) to foldX
                }
                shadowPaint.shader = LinearGradient(
                    sStart, 0f, sEnd, 0f,
                    intArrayOf(
                        android.graphics.Color.argb(castShadowAlpha, 0, 0, 0),
                        android.graphics.Color.argb(castShadowAlpha / 3, 0, 0, 0),
                        android.graphics.Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                native.drawRect(
                    minOf(sStart, sEnd).coerceAtLeast(0f),
                    0f,
                    maxOf(sStart, sEnd).coerceAtMost(w),
                    h,
                    shadowPaint
                )
            }

            // 2. Curved front face of the turning page
            native.drawBitmapMesh(
                bitmap,
                CURL_MESH_COLS,
                CURL_MESH_ROWS,
                verts,
                0,
                null,
                0,
                null
            )

            // 3. Curled back-side underside leaf + cylindrical lighting
            if (clampedProgress > 0.005f && clampedProgress < 0.995f && backWidth > 1f) {
                val edgeLift = (radius * 0.14f).coerceAtMost(h * 0.03f)
                val backLeft: Float
                val backRight: Float
                when (direction) {
                    PageTurnDirection.FORWARD -> {
                        backLeft = (foldX - backWidth * 0.72f).coerceAtLeast(0f)
                        backRight = foldX + backWidth * 0.28f
                    }
                    PageTurnDirection.BACKWARD -> {
                        backLeft = foldX - backWidth * 0.28f
                        backRight = (foldX + backWidth * 0.72f).coerceAtMost(w)
                    }
                }

                backPath.reset()
                if (direction == PageTurnDirection.FORWARD) {
                    backPath.moveTo(backLeft, -edgeLift * 0.25f)
                    backPath.quadTo(foldX, edgeLift * 0.65f, backRight, 0f)
                    backPath.lineTo(backRight, h)
                    backPath.quadTo(foldX, h - edgeLift * 0.65f, backLeft, h + edgeLift * 0.25f)
                } else {
                    backPath.moveTo(backRight, -edgeLift * 0.25f)
                    backPath.quadTo(foldX, edgeLift * 0.65f, backLeft, 0f)
                    backPath.lineTo(backLeft, h)
                    backPath.quadTo(foldX, h - edgeLift * 0.65f, backRight, h + edgeLift * 0.25f)
                }
                backPath.close()

                val r = android.graphics.Color.red(backPaperColorInt)
                val g = android.graphics.Color.green(backPaperColorInt)
                val b = android.graphics.Color.blue(backPaperColorInt)
                val darkR = (r * (if (isDarkSurface) 0.72f else 0.84f)).roundToInt().coerceIn(0, 255)
                val darkG = (g * (if (isDarkSurface) 0.72f else 0.83f)).roundToInt().coerceIn(0, 255)
                val darkB = (b * (if (isDarkSurface) 0.72f else 0.81f)).roundToInt().coerceIn(0, 255)
                val lightR = (r + if (isDarkSurface) 24 else 16).coerceIn(0, 255)
                val lightG = (g + if (isDarkSurface) 22 else 14).coerceIn(0, 255)
                val lightB = (b + if (isDarkSurface) 20 else 10).coerceIn(0, 255)

                val shadeColors = if (direction == PageTurnDirection.FORWARD) {
                    intArrayOf(
                        android.graphics.Color.argb(242, darkR, darkG, darkB),
                        android.graphics.Color.argb(248, lightR, lightG, lightB),
                        android.graphics.Color.argb(232, darkR, darkG, darkB)
                    )
                } else {
                    intArrayOf(
                        android.graphics.Color.argb(232, darkR, darkG, darkB),
                        android.graphics.Color.argb(248, lightR, lightG, lightB),
                        android.graphics.Color.argb(242, darkR, darkG, darkB)
                    )
                }

                backLeafPaint.shader = LinearGradient(
                    backLeft, 0f, backRight, 0f,
                    shadeColors,
                    floatArrayOf(0f, 0.56f, 1f),
                    Shader.TileMode.CLAMP
                )
                native.drawPath(backPath, backLeafPaint)

                // 4. Specular highlight sheen along cylinder crest
                if (crestAlpha > 2) {
                    val crestHalf = max(8f, backWidth * 0.25f)
                    crestPaint.shader = LinearGradient(
                        foldX - crestHalf, 0f, foldX + crestHalf, 0f,
                        intArrayOf(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.argb(crestAlpha, 255, 255, 255),
                            android.graphics.Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    native.drawRect(foldX - crestHalf, 0f, foldX + crestHalf, h, crestPaint)
                }

                // 5. Crisp subtle hairline along lifted leaf edge
                edgePaint.color = if (isDarkSurface) {
                    android.graphics.Color.argb(95, 255, 255, 255)
                } else {
                    android.graphics.Color.argb(72, 40, 32, 24)
                }
                native.drawPath(backPath, edgePaint)
            }
        }
    }
}

/**
 * Genuine vertical-axis 3D Flip overlay using hardware-accelerated perspective rotation,
 * spine-anchored pivot, directional shading, and soft cast shadow on the incoming page.
 */
@Composable
fun Flip3DOverlay(
    bitmap: Bitmap,
    progress: Float,
    direction: PageTurnDirection,
    isDarkSurface: Boolean,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val p = progress.coerceIn(0f, 1f)
    val angleDeg = PageTurnMath.flipRotationDegrees(p, direction)
    val shadeAlpha = PageTurnMath.flipShadeAlpha(p)
    val underShadowAlpha = PageTurnMath.flipUnderlyingShadowAlpha(p)
    val spineOrigin = if (direction == PageTurnDirection.FORWARD) {
        TransformOrigin(0f, 0.5f)
    } else {
        TransformOrigin(1f, 0.5f)
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Underlying revealed-page directional shadow fading as the leaf lifts away
        if (underShadowAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = if (direction == PageTurnDirection.FORWARD) {
                                listOf(
                                    Color.Black.copy(alpha = underShadowAlpha),
                                    Color.Black.copy(alpha = underShadowAlpha * 0.35f),
                                    Color.Transparent
                                )
                            } else {
                                listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = underShadowAlpha * 0.35f),
                                    Color.Black.copy(alpha = underShadowAlpha)
                                )
                            }
                        )
                    )
            )
        }

        // Rotating outgoing page leaf
        if (PageTurnMath.isOutgoingFrontVisible(angleDeg) && !bitmap.isRecycled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        transformOrigin = spineOrigin
                        rotationY = angleDeg
                        cameraDistance = 12f * density
                    }
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
                // Directional light attenuation as the page rotates away from viewer
                val spineShade = sin(abs(Math.toRadians(angleDeg.toDouble()))).toFloat()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = if (direction == PageTurnDirection.FORWARD) {
                                    listOf(
                                        Color.Black.copy(alpha = (0.10f * spineShade).coerceAtMost(0.18f)),
                                        Color.Black.copy(alpha = shadeAlpha * (if (isDarkSurface) 1.15f else 1f))
                                    )
                                } else {
                                    listOf(
                                        Color.Black.copy(alpha = shadeAlpha * (if (isDarkSurface) 1.15f else 1f)),
                                        Color.Black.copy(alpha = (0.10f * spineShade).coerceAtMost(0.18f))
                                    )
                                }
                            )
                        )
                )
            }
        }
    }
}

/**
 * Safely captures a single bounded-memory outgoing snapshot of an Android [View]
 * (used for EPUB WebView Page Curl / 3D Flip button turns). Never throws or exceeds [maxDimensionPx].
 */
fun captureViewSnapshot(view: View?, maxDimensionPx: Int = 1280): Bitmap? {
    if (view == null || view.width <= 0 || view.height <= 0 || !view.isAttachedToWindow) {
        return null
    }
    return runCatching {
        val srcW = view.width
        val srcH = view.height
        val longest = max(srcW, srcH)
        val scale = if (longest > maxDimensionPx) maxDimensionPx.toFloat() / longest.toFloat() else 1f
        val dstW = (srcW * scale).roundToInt().coerceAtLeast(1)
        val dstH = (srcH * scale).roundToInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)
        view.draw(canvas)
        bitmap
    }.getOrNull()
}
