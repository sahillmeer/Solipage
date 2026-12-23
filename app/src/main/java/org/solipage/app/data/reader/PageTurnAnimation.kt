package org.solipage.app.data.reader

import org.solipage.app.data.pdf.EffectivePageTransition
import org.solipage.app.data.pdf.ReaderScrollMode
import org.solipage.app.domain.PageTransitionStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class PageTurnDuration(
    val label: String,
    val durationMs: Int
) {
    FAST("Fast", 260),
    NORMAL("Normal", 420),
    SLOW("Slow", 620)
}

enum class PageTurnDirection {
    FORWARD,
    BACKWARD
}

enum class PageTurnFormat {
    PDF,
    EPUB
}

data class PageTurnResolution(
    val requested: PageTransitionStyle,
    val effective: EffectivePageTransition,
    val durationMs: Int,
    val isFallback: Boolean,
    val fallbackReason: String? = null
)

/**
 * Shared transition resolver across PDF and EPUB.
 * Respects reduced-motion settings, continuous vertical scroll mode, and hardware capability.
 */
object PageTurnPolicy {
    fun resolve(
        style: PageTransitionStyle,
        duration: PageTurnDuration = PageTurnDuration.NORMAL,
        scrollMode: ReaderScrollMode = ReaderScrollMode.HORIZONTAL,
        reducedMotion: Boolean = false,
        format: PageTurnFormat = PageTurnFormat.PDF,
        supportsAdvancedEffects: Boolean = true
    ): PageTurnResolution {
        if (reducedMotion) {
            return PageTurnResolution(
                requested = style,
                effective = EffectivePageTransition.INSTANT,
                durationMs = 0,
                isFallback = false,
                fallbackReason = null
            )
        }

        if (style == PageTransitionStyle.INSTANT) {
            return PageTurnResolution(
                requested = style,
                effective = EffectivePageTransition.INSTANT,
                durationMs = 0,
                isFallback = false
            )
        }

        // Continuous vertical scroll has no discrete page leaves to curl or flip.
        if (scrollMode == ReaderScrollMode.VERTICAL) {
            return PageTurnResolution(
                requested = style,
                effective = EffectivePageTransition.SLIDE,
                durationMs = duration.durationMs,
                isFallback = style != PageTransitionStyle.SLIDE,
                fallbackReason = if (style != PageTransitionStyle.SLIDE) {
                    "Continuous scroll mode"
                } else {
                    null
                }
            )
        }

        if (style == PageTransitionStyle.SLIDE) {
            return PageTurnResolution(
                requested = style,
                effective = EffectivePageTransition.SLIDE,
                durationMs = duration.durationMs,
                isFallback = false
            )
        }

        if (!supportsAdvancedEffects) {
            return PageTurnResolution(
                requested = style,
                effective = EffectivePageTransition.SLIDE,
                durationMs = duration.durationMs,
                isFallback = true,
                fallbackReason = "Fallback to Slide on this device"
            )
        }

        val mapped = when (style) {
            PageTransitionStyle.PAGE_CURL -> EffectivePageTransition.PAGE_CURL
            PageTransitionStyle.FLIP_3D -> EffectivePageTransition.FLIP_3D
            PageTransitionStyle.INSTANT -> EffectivePageTransition.INSTANT
            PageTransitionStyle.SLIDE -> EffectivePageTransition.SLIDE
        }
        return PageTurnResolution(
            requested = style,
            effective = mapped,
            durationMs = duration.durationMs,
            isFallback = false,
            fallbackReason = if (format == PageTurnFormat.EPUB) {
                "Button turns use ${style.label}; WebView swipes use Slide"
            } else {
                null
            }
        )
    }

    /**
     * Human-readable transition badge used in the reader bottom bar.
     * Avoids raw enum names and accurately reflects scroll-mode and reduced-motion overrides.
     */
    fun formatBadgeLabel(
        scrollMode: ReaderScrollMode,
        requested: PageTransitionStyle,
        effective: EffectivePageTransition,
        isFallback: Boolean,
        reducedMotion: Boolean
    ): String {
        val effectiveLabel = when (effective) {
            EffectivePageTransition.INSTANT -> "Instant"
            EffectivePageTransition.SLIDE -> "Slide"
            EffectivePageTransition.PAGE_CURL -> "Page curl"
            EffectivePageTransition.FLIP_3D -> "3D flip"
        }
        return when {
            reducedMotion && requested != PageTransitionStyle.INSTANT ->
                "${scrollMode.label} · Instant (reduced motion)"
            isFallback ->
                "${scrollMode.label} · ${requested.label} → $effectiveLabel"
            else ->
                "${scrollMode.label} · $effectiveLabel"
        }
    }
}

/**
 * Pure-Kotlin navigation lock & animation state guard preventing overlapping turns,
 * corrupt snapshots, or stuck states under rapid repeated taps.
 */
class PageTurnCoordinator {
    var isAnimating: Boolean = false
        private set
    var direction: PageTurnDirection = PageTurnDirection.FORWARD
        private set
    var progress: Float = 0f
        private set
    var fromPageIndex: Int = 0
        private set
    var toPageIndex: Int = 0
        private set

    fun tryStart(
        direction: PageTurnDirection,
        fromPageIndex: Int,
        toPageIndex: Int
    ): Boolean {
        if (isAnimating) return false
        this.isAnimating = true
        this.direction = direction
        this.fromPageIndex = fromPageIndex
        this.toPageIndex = toPageIndex
        this.progress = 0f
        return true
    }

    /**
     * Atomically replaces any in-flight turn so rapid consecutive navigation taps
     * never get silently dropped or leave the coordinator stuck in an animating state.
     */
    fun replaceStart(
        direction: PageTurnDirection,
        fromPageIndex: Int,
        toPageIndex: Int
    ) {
        this.isAnimating = true
        this.direction = direction
        this.fromPageIndex = fromPageIndex
        this.toPageIndex = toPageIndex
        this.progress = 0f
    }

    fun updateProgress(rawProgress: Float) {
        if (!isAnimating) return
        progress = rawProgress.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: progress
    }

    fun finish() {
        isAnimating = false
        progress = 0f
    }

    fun cancel() {
        isAnimating = false
        progress = 0f
    }

    companion object {
        fun shouldCommitDragTurn(
            dragProgress: Float,
            velocityPxPerSec: Float = 0f,
            distanceThreshold: Float = 0.28f,
            velocityThresholdPxPerSec: Float = 750f
        ): Boolean {
            if (!dragProgress.isFinite()) return false
            if (velocityPxPerSec.isFinite() && velocityPxPerSec >= velocityThresholdPxPerSec && dragProgress > 0.06f) {
                return true
            }
            return dragProgress >= distanceThreshold
        }
    }
}

/**
 * Pure-Kotlin math powering genuine cylindrical Page Curl mesh curvature/shading
 * and spine-anchored 3D Flip perspective rotation/shading.
 */
object PageTurnMath {

    /**
     * Smooth ease-in-out curve so turns accelerate off the desk and settle calmly.
     */
    fun easeInOutCubic(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return if (c < 0.5f) {
            4f * c * c * c
        } else {
            val inv = -2f * c + 2f
            1f - (inv * inv * inv) / 2f
        }
    }

    /**
     * Spine-anchored vertical-axis rotation angle in degrees:
     * - Forward leaf flip: `0° -> -95°` around left edge (book leaf peeling leftward).
     * - Backward leaf flip: `0° -> +95°` around right edge (book leaf turning rightward).
     */
    fun flipRotationDegrees(progress: Float, direction: PageTurnDirection): Float {
        val p = progress.coerceIn(0f, 1f)
        val maxDeg = 95f
        return when (direction) {
            PageTurnDirection.FORWARD -> -maxDeg * p
            PageTurnDirection.BACKWARD -> maxDeg * p
        }
    }

    /**
     * Outgoing front face stays visible until just past edge-on (~90°).
     */
    fun isOutgoingFrontVisible(angleDegrees: Float): Boolean = abs(angleDegrees) < 90f

    /**
     * Darkening veil opacity applied to the rotating page face as it turns away from light.
     */
    fun flipShadeAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val rad = p * (PI.toFloat() * 0.5f)
        return (sin(rad) * 0.42f).coerceIn(0f, 0.42f)
    }

    /**
     * Soft shadow opacity cast onto the revealed incoming page directly beneath the turning leaf.
     */
    fun flipUnderlyingShadowAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return ((1f - p) * 0.34f).coerceIn(0f, 0.34f)
    }

    /**
     * Horizontal coordinate of the cylindrical curl fold crest in `[0, widthPx]`.
     */
    fun curlFoldX(progress: Float, widthPx: Float, direction: PageTurnDirection): Float {
        val p = progress.coerceIn(0f, 1f)
        val w = widthPx.coerceAtLeast(1f)
        return when (direction) {
            PageTurnDirection.FORWARD -> w * (1f - p)
            PageTurnDirection.BACKWARD -> w * p
        }
    }

    /**
     * Cylinder radius swells naturally mid-turn and flattens cleanly at 0% and 100%.
     */
    fun curlCylinderRadius(progress: Float, widthPx: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val arc = sin(p * PI.toFloat()).coerceIn(0f, 1f)
        return (widthPx.coerceAtLeast(1f) * 0.13f * arc).coerceAtLeast(0f)
    }

    /**
     * Width of the visible peeled-back underside strip on the cylinder crest.
     */
    fun curlBackLeafWidth(progress: Float, widthPx: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        val w = widthPx.coerceAtLeast(1f)
        val edgeEnvelope = sin(p * PI.toFloat()).coerceIn(0f, 1f)
        return w * (0.04f + 0.14f * edgeEnvelope)
    }

    /**
     * Computes curved horizontal vertex coordinate & subtle vertical perspective lift
     * for one column of the `drawBitmapMesh` cylindrical curl.
     */
    fun curlMeshVertex(
        normalizedU: Float,
        normalizedV: Float,
        widthPx: Float,
        heightPx: Float,
        progress: Float,
        direction: PageTurnDirection
    ): Pair<Float, Float> {
        val u = normalizedU.coerceIn(0f, 1f)
        val v = normalizedV.coerceIn(0f, 1f)
        val p = progress.coerceIn(0f, 1f)
        val w = widthPx.coerceAtLeast(1f)
        val h = heightPx.coerceAtLeast(1f)

        val foldX = curlFoldX(p, w, direction)
        val radius = curlCylinderRadius(p, w)
        val rawX = u * w
        val liftBias = (0.5f - v) * 2f // -1 at bottom, +1 at top

        return when (direction) {
            PageTurnDirection.FORWARD -> {
                if (rawX <= foldX || radius <= 0.5f) {
                    rawX to (v * h)
                } else {
                    val past = rawX - foldX
                    val theta = (past / (radius * 1.4f)).coerceIn(0f, PI.toFloat() * 0.92f)
                    val curledX = foldX + sin(theta) * radius * 0.55f - (1f - cos(theta)) * radius * 0.38f
                    val liftY = (1f - cos(theta)) * radius * 0.16f * (-liftBias)
                    curledX.coerceIn(-w * 0.08f, w) to (v * h + liftY)
                }
            }

            PageTurnDirection.BACKWARD -> {
                if (rawX >= foldX || radius <= 0.5f) {
                    rawX to (v * h)
                } else {
                    val past = foldX - rawX
                    val theta = (past / (radius * 1.4f)).coerceIn(0f, PI.toFloat() * 0.92f)
                    val curledX = foldX - sin(theta) * radius * 0.55f + (1f - cos(theta)) * radius * 0.38f
                    val liftY = (1f - cos(theta)) * radius * 0.16f * (-liftBias)
                    curledX.coerceIn(0f, w * 1.08f) to (v * h + liftY)
                }
            }
        }
    }

    /**
     * Normalized drop-shadow opacity cast onto the revealed page underneath the curl fold.
     */
    fun curlCastShadowAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return (sin(p * PI.toFloat()) * 0.38f).coerceIn(0f, 0.38f)
    }

    /**
     * Subtle highlight sheen across the curved crest of the paper.
     */
    fun curlCrestHighlightAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return (sin(p * PI.toFloat()) * 0.28f).coerceIn(0f, 0.28f)
    }
}
