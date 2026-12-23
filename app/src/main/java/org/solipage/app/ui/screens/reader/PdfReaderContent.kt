package org.solipage.app.ui.screens.reader

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.solipage.app.data.pdf.EffectivePageTransition
import org.solipage.app.data.pdf.PdfAppearanceTheme
import org.solipage.app.data.pdf.PdfHighlightDraft
import org.solipage.app.data.pdf.PdfHighlightMath
import org.solipage.app.data.pdf.PdfHighlightMode
import org.solipage.app.data.pdf.PdfOpenError
import org.solipage.app.data.pdf.PdfPageScreenBounds
import org.solipage.app.data.pdf.PdfPageSize
import org.solipage.app.data.pdf.PdfRendererDocument
import org.solipage.app.data.pdf.ReaderNavigationMath
import org.solipage.app.data.pdf.ReaderScrollMode
import org.solipage.app.data.pdf.TransitionResolution
import org.solipage.app.data.reader.PageTurnCoordinator
import org.solipage.app.data.reader.PageTurnDirection
import org.solipage.app.data.reader.PageTurnDuration
import org.solipage.app.data.reader.PageTurnMath
import org.solipage.app.domain.HighlightColor
import org.solipage.app.domain.HighlightItem
import org.solipage.app.domain.PdfNormalizedRect
import org.solipage.app.ui.theme.SolipageSerif
import kotlin.math.abs

class PdfReaderHandle(
    val pageCount: Int,
    private val onGoToPage: (zeroBasedIndex: Int, instant: Boolean) -> Unit,
    private val onResetZoom: () -> Unit
) {
    fun goToPage(oneBasedPage: Int, instant: Boolean) {
        onGoToPage(ReaderNavigationMath.oneBasedToZeroBased(oneBasedPage, pageCount), instant)
    }

    fun resetZoom() {
        onResetZoom()
    }
}

@Composable
fun PdfLoadingState(
    title: String,
    pageInk: Color,
    pageMutedInk: Color
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            strokeWidth = 2.dp,
            color = pageMutedInk
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = SolipageSerif),
            color = pageInk,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Opening PDF locally…",
            style = MaterialTheme.typography.bodySmall,
            color = pageMutedInk
        )
    }
}

@Composable
fun PdfErrorState(
    error: PdfOpenError,
    pageInk: Color,
    pageMutedInk: Color,
    onBack: () -> Unit,
    onRetry: () -> Unit
) {
    val icon = when (error) {
        is PdfOpenError.PasswordProtected -> Icons.Outlined.Lock
        is PdfOpenError.FileNotFound, is PdfOpenError.EmptyDocument -> Icons.Outlined.Description
        else -> Icons.Outlined.ErrorOutline
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(56.dp),
            shape = RoundedCornerShape(18.dp),
            color = pageInk.copy(alpha = 0.06f),
            border = BorderStroke(1.dp, pageInk.copy(alpha = 0.12f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = pageInk.copy(alpha = 0.85f),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = error.title,
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = SolipageSerif),
            color = pageInk,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = error.message,
            style = MaterialTheme.typography.bodyMedium,
            color = pageMutedInk,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        if (error.canRetry) {
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Try again")
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
        OutlinedButton(
            onClick = onBack,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, pageInk.copy(alpha = 0.22f))
        ) {
            Text("Back to library", color = pageInk)
        }
    }
}

@Composable
fun PdfDocumentViewer(
    pdfDocument: PdfRendererDocument,
    initialPageOneBased: Int,
    scrollMode: ReaderScrollMode,
    appearanceTheme: PdfAppearanceTheme,
    transition: TransitionResolution,
    pageMutedInk: Color,
    reducedMotion: Boolean,
    onCurrentPageChanged: (oneBasedPage: Int) -> Unit,
    onZoomChanged: (Float) -> Unit,
    controlsVisible: Boolean,
    onSetControlsVisible: (Boolean) -> Unit,
    onHandleReady: (PdfReaderHandle) -> Unit,
    documentId: Long = -1L,
    highlights: List<HighlightItem> = emptyList(),
    highlightMode: PdfHighlightMode? = null,
    activeHighlightColor: HighlightColor = HighlightColor.AMBER,
    draftHighlight: PdfHighlightDraft? = null,
    onDraftHighlightChanged: (PdfHighlightDraft?) -> Unit = {},
    onHighlightTapped: (HighlightItem) -> Unit = {},
    targetHighlightId: Long? = null,
    targetHighlightToken: Int = 0,
    onTargetHighlightHandled: () -> Unit = {},
    pageTurnDurationMs: Int = PageTurnDuration.NORMAL.durationMs
) {
    val pageCount = pdfDocument.pageCount
    val initialIndex = remember(pdfDocument) {
        ReaderNavigationMath.oneBasedToZeroBased(initialPageOneBased, pageCount)
    }

    val scope = rememberCoroutineScope()
    val currentTransition by rememberUpdatedState(transition)
    val currentControlsVisible by rememberUpdatedState(controlsVisible)
    val currentOnSetControlsVisible by rememberUpdatedState(onSetControlsVisible)
    val currentOnZoomChanged by rememberUpdatedState(onZoomChanged)
    val currentHighlightMode by rememberUpdatedState(highlightMode)
    val currentOnHighlightTapped by rememberUpdatedState(onHighlightTapped)
    val currentOnDraftChanged by rememberUpdatedState(onDraftHighlightChanged)

    // Pre-group highlights by zero-based page index for O(1) lookup without per-frame DB work
    val highlightsByPage = remember(documentId, highlights, pageCount) {
        PdfHighlightMath.groupHighlightsByPage(documentId, highlights, pageCount)
    }
    val currentHighlightsByPage by rememberUpdatedState(highlightsByPage)
    val pageBoundsMap = remember(pdfDocument) { mutableStateMapOf<Int, PdfPageScreenBounds>() }
    var containerRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var activeTargetHighlightId by remember(pdfDocument) { mutableStateOf<Long?>(null) }
    val targetPulseAnim = remember(pdfDocument) { Animatable(0f) }

    var zoom by remember(pdfDocument) { mutableFloatStateOf(ReaderNavigationMath.MIN_ZOOM) }
    var panOffset by remember(pdfDocument) { mutableStateOf(Offset.Zero) }

    val turnCoordinator = remember(pdfDocument) { PageTurnCoordinator() }
    val turnAnim = remember(pdfDocument) { Animatable(0f) }
    var turnOutgoingBitmap by remember(pdfDocument) { mutableStateOf<Bitmap?>(null) }
    var turnOutgoingAspect by remember(pdfDocument) { mutableFloatStateOf(PdfPageSize.DEFAULT_ASPECT_RATIO) }
    var turnDirection by remember { mutableStateOf(PageTurnDirection.FORWARD) }
    var turnEffect by remember { mutableStateOf<EffectivePageTransition?>(null) }
    var activeDragScrollJob by remember(pdfDocument) { mutableStateOf<Job?>(null) }
    var activeDragSnapJob by remember(pdfDocument) { mutableStateOf<Job?>(null) }
    var activeDragSettleJob by remember(pdfDocument) { mutableStateOf<Job?>(null) }
    var activeButtonTurnJob by remember(pdfDocument) { mutableStateOf<Job?>(null) }
    var activeTurnGeneration by remember(pdfDocument) { mutableStateOf(0L) }
    val currentTurnDurationMs by rememberUpdatedState(pageTurnDurationMs)
    val currentReducedMotion by rememberUpdatedState(reducedMotion)
    val currentAppearanceTheme by rememberUpdatedState(appearanceTheme)

    val useCustomPageTurn = scrollMode == ReaderScrollMode.HORIZONTAL &&
        (transition.effective == EffectivePageTransition.PAGE_CURL ||
            transition.effective == EffectivePageTransition.FLIP_3D) &&
        !reducedMotion

    DisposableEffect(pdfDocument, useCustomPageTurn, scrollMode) {
        onDispose {
            activeDragSnapJob?.cancel()
            activeDragScrollJob?.cancel()
            activeDragSettleJob?.cancel()
            activeButtonTurnJob?.cancel()
            activeDragSnapJob = null
            activeDragScrollJob = null
            activeDragSettleJob = null
            activeButtonTurnJob = null
            activeTurnGeneration++
            turnOutgoingBitmap = null
            turnEffect = null
            turnCoordinator.cancel()
        }
    }

    LaunchedEffect(zoom) {
        currentOnZoomChanged(zoom)
    }

    val resetZoom: () -> Unit = {
        zoom = ReaderNavigationMath.MIN_ZOOM
        panOffset = Offset.Zero
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val viewportWidthPx = remember(constraints.maxWidth) { constraints.maxWidth.coerceAtLeast(1) }
        val viewportHeightPx = remember(constraints.maxHeight) { constraints.maxHeight.coerceAtLeast(1) }
        val currentViewportWidthPx by rememberUpdatedState(viewportWidthPx)
        val currentViewportHeightPx by rememberUpdatedState(viewportHeightPx)
        val currentScrollMode by rememberUpdatedState(scrollMode)

        val pagerState = rememberPagerState(
            initialPage = initialIndex,
            pageCount = { pageCount }
        )
        val listState = rememberLazyListState(
            initialFirstVisibleItemIndex = initialIndex
        )

        // Synchronize page index when switching between Paged (Horizontal) and Scroll (Vertical)
        var lastScrollMode by remember { mutableStateOf(scrollMode) }
        LaunchedEffect(scrollMode) {
            if (scrollMode != lastScrollMode) {
                val targetIndex = when (lastScrollMode) {
                    ReaderScrollMode.HORIZONTAL -> pagerState.currentPage
                    ReaderScrollMode.VERTICAL -> listState.firstVisibleItemIndex
                }
                val clamped = ReaderNavigationMath.clampPageIndex(targetIndex, pageCount)
                if (scrollMode == ReaderScrollMode.HORIZONTAL) {
                    pagerState.scrollToPage(clamped)
                } else {
                    listState.scrollToItem(clamped)
                }
                resetZoom()
                lastScrollMode = scrollMode
            }
        }

        // Report current 1-based page from whichever mode is active
        val horizontalPage by remember {
            derivedStateOf { ReaderNavigationMath.zeroBasedToOneBased(pagerState.currentPage, pageCount) }
        }
        val verticalPage by remember {
            derivedStateOf {
                val layoutInfo = listState.layoutInfo
                val visible = layoutInfo.visibleItemsInfo
                if (visible.isEmpty()) {
                    ReaderNavigationMath.zeroBasedToOneBased(listState.firstVisibleItemIndex, pageCount)
                } else {
                    val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                    val centered = visible.minByOrNull { item ->
                        abs((item.offset + item.size / 2) - viewportCenter)
                    }
                    ReaderNavigationMath.zeroBasedToOneBased(centered?.index ?: listState.firstVisibleItemIndex, pageCount)
                }
            }
        }

        val activePage = if (scrollMode == ReaderScrollMode.HORIZONTAL) horizontalPage else verticalPage
        LaunchedEffect(activePage) {
            onCurrentPageChanged(activePage)
        }

        // Reset zoom gently when switching pages in horizontal mode
        LaunchedEffect(pagerState.currentPage, scrollMode) {
            if (scrollMode == ReaderScrollMode.HORIZONTAL && zoom > ReaderNavigationMath.MIN_ZOOM) {
                resetZoom()
            }
        }

        // Expose navigation & zoom handle to ReaderScreen chrome
        DisposableEffect(pdfDocument, scrollMode, pagerState, listState) {
            onHandleReady(
                PdfReaderHandle(
                    pageCount = pageCount,
                    onGoToPage = { zeroBased, instant ->
                        val target = ReaderNavigationMath.clampPageIndex(zeroBased, pageCount)
                        val activeEff = currentTransition.effective
                        val useInstant = instant || activeEff == EffectivePageTransition.INSTANT || currentReducedMotion
                        val isCustom = scrollMode == ReaderScrollMode.HORIZONTAL &&
                            !useInstant &&
                            (activeEff == EffectivePageTransition.PAGE_CURL ||
                                activeEff == EffectivePageTransition.FLIP_3D)
                        // Preempt any in-flight drag or button animation cleanly so rapid taps never drop or deadlock.
                        activeDragSnapJob?.cancel()
                        activeDragScrollJob?.cancel()
                        activeDragSettleJob?.cancel()
                        activeButtonTurnJob?.cancel()
                        activeDragSnapJob = null
                        activeDragScrollJob = null
                        activeDragSettleJob = null
                        val gen = ++activeTurnGeneration
                        turnOutgoingBitmap = null
                        turnEffect = null
                        turnCoordinator.cancel()

                        activeButtonTurnJob = scope.launch {
                            resetZoom()
                            if (scrollMode == ReaderScrollMode.HORIZONTAL) {
                                if (useInstant) {
                                    pagerState.scrollToPage(target)
                                } else if (isCustom) {
                                    val from = pagerState.currentPage
                                    if (target == from) return@launch
                                    val dir = if (target > from) PageTurnDirection.FORWARD else PageTurnDirection.BACKWARD
                                    turnCoordinator.replaceStart(dir, from, target)
                                    var movedPager = false
                                    try {
                                        val reqWidth = currentViewportWidthPx
                                        val reqTheme = currentAppearanceTheme
                                        val cached = pdfDocument.getCachedBitmap(from, reqWidth, reqTheme)
                                            ?.takeUnless { it.isRecycled }
                                            ?: pdfDocument.renderPage(
                                                pageIndex = from,
                                                viewportWidthPx = reqWidth,
                                                zoomFactor = 1f,
                                                theme = reqTheme
                                            )?.takeUnless { it.isRecycled }
                                        if (cached == null) {
                                            movedPager = true
                                            pagerState.animateScrollToPage(target)
                                            return@launch
                                        }
                                        val fromSize = pdfDocument.getCachedPageSize(from) ?: PdfPageSize.DEFAULT_LETTER
                                        turnOutgoingAspect = fromSize.aspectRatio
                                        turnOutgoingBitmap = cached
                                        turnDirection = dir
                                        turnEffect = activeEff
                                        turnAnim.snapTo(0f)
                                        movedPager = true
                                        pagerState.scrollToPage(target)
                                        val dur = currentTurnDurationMs.coerceIn(160, 900)
                                        turnAnim.animateTo(
                                            targetValue = 1f,
                                            animationSpec = tween(durationMillis = dur, easing = LinearEasing)
                                        )
                                    } finally {
                                        if (activeTurnGeneration == gen) {
                                            turnOutgoingBitmap = null
                                            turnEffect = null
                                            activeButtonTurnJob = null
                                            turnCoordinator.finish()
                                        } else if (!movedPager && pagerState.currentPage != target) {
                                            // Ensure no accepted navigation is ever silently lost on preemption.
                                            // (The newer turn job already owns the target page.)
                                        }
                                    }
                                } else {
                                    pagerState.animateScrollToPage(target)
                                }
                            } else {
                                if (useInstant) listState.scrollToItem(target)
                                else listState.animateScrollToItem(target)
                            }
                        }
                    },
                    onResetZoom = resetZoom
                )
            )
            onDispose { }
        }

        // Smooth scale factor for double-tap transitions while keeping pinch immediate
        var animateZoomStep by remember { mutableStateOf(false) }
        val displayedZoom by animateFloatAsState(
            targetValue = zoom,
            animationSpec = if (animateZoomStep && !reducedMotion) tween(190) else tween(0),
            finishedListener = { animateZoomStep = false },
            label = "pdfZoom"
        )

        val currentZoomState by rememberUpdatedState(zoom)
        val currentPanState by rememberUpdatedState(panOffset)

        // Jump to target highlight and pulse subtly (respecting reduced motion)
        LaunchedEffect(targetHighlightId, targetHighlightToken, highlights) {
            val target = PdfHighlightMath.findTargetHighlight(highlights, targetHighlightId)
                ?: return@LaunchedEffect
            val targetPage = target.pageIndex ?: return@LaunchedEffect
            if (targetPage !in 0 until pageCount) return@LaunchedEffect
            val useInstant = reducedMotion || currentTransition.effective == EffectivePageTransition.INSTANT
            resetZoom()
            if (scrollMode == ReaderScrollMode.HORIZONTAL) {
                if (useInstant) pagerState.scrollToPage(targetPage)
                else pagerState.animateScrollToPage(targetPage)
            } else {
                if (useInstant) listState.scrollToItem(targetPage)
                else listState.animateScrollToItem(targetPage)
            }
            activeTargetHighlightId = target.id
            onTargetHighlightHandled()
            if (reducedMotion) {
                targetPulseAnim.snapTo(1f)
                delay(1400L)
                targetPulseAnim.snapTo(0f)
            } else {
                targetPulseAnim.snapTo(0f)
                targetPulseAnim.animateTo(1f, tween(220))
                targetPulseAnim.animateTo(0.25f, tween(260))
                targetPulseAnim.animateTo(1f, tween(240))
                targetPulseAnim.animateTo(0f, tween(450))
            }
            if (activeTargetHighlightId == target.id) {
                activeTargetHighlightId = null
            }
        }

        // Single unified pointerInput keyed on Unit so system-bar inset animations or
        // layout resizes never cancel an active tap gesture.
        // Observes PointerEventPass.Initial without consuming single-finger taps or 1x drags,
        // firing single-tap immediately on pointer-up (0 ms delay) while preserving double-tap
        // zoom, multi-touch pinch, zoomed pan, and native HorizontalPager/LazyColumn scrolling.
        val gestureModifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                containerRootOrigin = coords.positionInRoot()
            }
            .pointerInput(Unit) {
                val tapClassifier = PdfTapGestureClassifier(
                    doubleTapTimeoutMs = viewConfiguration.doubleTapTimeoutMillis,
                    doubleTapMinTimeMs = viewConfiguration.doubleTapMinTimeMillis,
                    doubleTapSlopPx = (viewConfiguration.touchSlop * 4f).coerceAtLeast(64f)
                )
                val touchSlopPx = viewConfiguration.touchSlop

                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    // While in highlight creation mode, let the per-page drag selector own gestures.
                    if (currentHighlightMode != null) {
                        tapClassifier.reset()
                        return@awaitEachGesture
                    }
                    val downPos = down.position
                    val downTimeMs = down.uptimeMillis
                    val wasScrollingAtDown = when (currentScrollMode) {
                        ReaderScrollMode.HORIZONTAL -> pagerState.isScrollInProgress
                        ReaderScrollMode.VERTICAL -> listState.isScrollInProgress
                    }
                    var multiTouchSeen = false
                    var dragExceededSlop = false
                    var lastReleasePos = downPos
                    var lastReleaseTimeMs = downTimeMs
                    var endedWithRelease = false

                    do {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val pressedPointers = event.changes.count { it.pressed }

                        if (pressedPointers >= 2) {
                            multiTouchSeen = true
                            tapClassifier.reset()
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                animateZoomStep = false
                                val newZoom = ReaderNavigationMath.clampZoom(currentZoomState * zoomChange)
                                zoom = newZoom
                                if (newZoom <= 1.001f) {
                                    panOffset = Offset.Zero
                                } else {
                                    panOffset = Offset(
                                        x = ReaderNavigationMath.clampPanOffset(
                                            currentPanState.x + panChange.x,
                                            currentViewportWidthPx.toFloat(),
                                            newZoom
                                        ),
                                        y = ReaderNavigationMath.clampPanOffset(
                                            currentPanState.y + panChange.y,
                                            currentViewportHeightPx.toFloat(),
                                            newZoom
                                        )
                                    )
                                }
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        } else if (pressedPointers == 1) {
                            val active = event.changes.firstOrNull { it.pressed }
                            if (active != null && !dragExceededSlop) {
                                val dist = (active.position - downPos).getDistance()
                                if (dist > touchSlopPx) {
                                    dragExceededSlop = true
                                }
                            }
                            if (!multiTouchSeen && currentZoomState > 1.01f && dragExceededSlop) {
                                val panChange = event.calculatePan()
                                if (panChange != Offset.Zero) {
                                    animateZoomStep = false
                                    panOffset = Offset(
                                        x = ReaderNavigationMath.clampPanOffset(
                                            currentPanState.x + panChange.x,
                                            currentViewportWidthPx.toFloat(),
                                            currentZoomState
                                        ),
                                        y = ReaderNavigationMath.clampPanOffset(
                                            currentPanState.y + panChange.y,
                                            currentViewportHeightPx.toFloat(),
                                            currentZoomState
                                        )
                                    )
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            }
                        } else {
                            // All pointers lifted; distinguish normal Release from system Cancel
                            endedWithRelease = event.type == PointerEventType.Release
                            val released = event.changes.firstOrNull()
                            if (released != null) {
                                lastReleasePos = released.position
                                lastReleaseTimeMs = released.uptimeMillis
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (!endedWithRelease) {
                        tapClassifier.reset()
                        return@awaitEachGesture
                    }

                    when (
                        val action = tapClassifier.classifyRelease(
                            downTimeMs = downTimeMs,
                            upTimeMs = lastReleaseTimeMs,
                            x = lastReleasePos.x,
                            y = lastReleasePos.y,
                            dragExceededSlop = dragExceededSlop,
                            multiTouchSeen = multiTouchSeen,
                            wasScrollingAtDown = wasScrollingAtDown,
                            currentControlsVisible = currentControlsVisible
                        )
                    ) {
                        is PdfTapAction.SingleTap -> {
                            val hit = if (currentHighlightMode == null && currentHighlightsByPage.isNotEmpty()) {
                                val rootX = containerRootOrigin.x + lastReleasePos.x
                                val rootY = containerRootOrigin.y + lastReleasePos.y
                                var matched: HighlightItem? = null
                                for ((pageIdx, pageList) in currentHighlightsByPage) {
                                    val bounds = pageBoundsMap[pageIdx] ?: continue
                                    val norm = PdfHighlightMath.screenToNormalizedPoint(rootX, rootY, bounds)
                                        ?: continue
                                    val candidate = PdfHighlightMath.hitTest(pageList, norm.x, norm.y)
                                    if (candidate != null) {
                                        matched = candidate
                                        break
                                    }
                                }
                                matched
                            } else {
                                null
                            }
                            if (hit != null) {
                                tapClassifier.reset()
                                currentOnHighlightTapped(hit)
                            } else {
                                currentOnSetControlsVisible(action.targetControlsVisible)
                            }
                        }
                        is PdfTapAction.DoubleTap -> {
                            currentOnSetControlsVisible(action.revertControlsTo)
                            animateZoomStep = true
                            val nextZoom = ReaderNavigationMath.toggleDoubleTapZoom(currentZoomState)
                            zoom = nextZoom
                            if (nextZoom <= 1.001f) {
                                panOffset = Offset.Zero
                            }
                        }
                        PdfTapAction.Ignored -> Unit
                    }
                }
            }

        val customDragModifier = if (useCustomPageTurn && zoom <= 1.01f && highlightMode == null) {
            Modifier.pointerInput(pdfDocument, transition.effective, viewportWidthPx, appearanceTheme) {
                var dragAccum = 0f
                var activeDragStarted = false
                var dragFrom = 0
                var dragTarget = 0
                var dragDir = PageTurnDirection.FORWARD

                detectHorizontalDragGestures(
                    onDragStart = {
                        dragAccum = 0f
                        activeDragStarted = false
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        dragAccum += dragAmount
                        val w = viewportWidthPx.toFloat().coerceAtLeast(1f)

                        if (!activeDragStarted && abs(dragAccum) > viewConfiguration.touchSlop) {
                            val from = pagerState.currentPage
                            val dir = if (dragAccum < 0f) PageTurnDirection.FORWARD else PageTurnDirection.BACKWARD
                            val target = if (dir == PageTurnDirection.FORWARD) from + 1 else from - 1
                            if (target !in 0 until pageCount) return@detectHorizontalDragGestures
                            val cached = pdfDocument.getCachedBitmap(from, viewportWidthPx, appearanceTheme)
                                ?: return@detectHorizontalDragGestures
                            if (cached.isRecycled) return@detectHorizontalDragGestures
                            activeDragSnapJob?.cancel()
                            activeDragSettleJob?.cancel()
                            activeDragScrollJob?.cancel()
                            activeButtonTurnJob?.cancel()
                            activeTurnGeneration++
                            turnCoordinator.replaceStart(dir, from, target)
                            activeDragStarted = true
                            dragFrom = from
                            dragTarget = target
                            dragDir = dir
                            val fromSize = pdfDocument.getCachedPageSize(from) ?: PdfPageSize.DEFAULT_LETTER
                            turnOutgoingAspect = fromSize.aspectRatio
                            turnOutgoingBitmap = cached
                            turnDirection = dir
                            turnEffect = transition.effective
                            activeDragScrollJob = scope.launch {
                                pagerState.scrollToPage(target)
                            }
                        }

                        if (activeDragStarted) {
                            change.consume()
                            val rawProgress = if (dragDir == PageTurnDirection.FORWARD) {
                                (-dragAccum / (w * 0.85f)).coerceIn(0f, 1f)
                            } else {
                                (dragAccum / (w * 0.85f)).coerceIn(0f, 1f)
                            }
                            turnCoordinator.updateProgress(rawProgress)
                            activeDragSnapJob?.cancel()
                            activeDragSnapJob = scope.launch { turnAnim.snapTo(rawProgress) }
                        }
                    },
                    onDragCancel = {
                        if (activeDragStarted) {
                            activeDragStarted = false
                            val gen = activeTurnGeneration
                            val pendingSnap = activeDragSnapJob
                            val pendingScroll = activeDragScrollJob
                            val cancelFrom = dragFrom
                            activeDragSnapJob = null
                            activeDragScrollJob = null
                            activeDragSettleJob?.cancel()
                            activeDragSettleJob = scope.launch {
                                try {
                                    pendingSnap?.cancelAndJoin()
                                    pendingScroll?.cancelAndJoin()
                                    turnAnim.animateTo(0f, tween(180))
                                    pagerState.scrollToPage(cancelFrom)
                                } finally {
                                    if (activeTurnGeneration == gen) {
                                        turnOutgoingBitmap = null
                                        turnEffect = null
                                        turnCoordinator.cancel()
                                    }
                                }
                            }
                        }
                    },
                    onDragEnd = {
                        if (activeDragStarted) {
                            activeDragStarted = false
                            val gen = activeTurnGeneration
                            val commit = PageTurnCoordinator.shouldCommitDragTurn(turnCoordinator.progress)
                            val settlePage = if (commit) dragTarget else dragFrom
                            val startProgress = turnCoordinator.progress
                            val pendingSnap = activeDragSnapJob
                            val pendingScroll = activeDragScrollJob
                            activeDragSnapJob = null
                            activeDragScrollJob = null
                            activeDragSettleJob?.cancel()
                            activeDragSettleJob = scope.launch {
                                try {
                                    pendingSnap?.cancelAndJoin()
                                    pendingScroll?.cancelAndJoin()
                                    val baseDur = currentTurnDurationMs.coerceIn(160, 900)
                                    if (commit) {
                                        val remaining = ((1f - startProgress) * baseDur).toInt().coerceIn(90, baseDur)
                                        turnAnim.snapTo(startProgress)
                                        turnAnim.animateTo(1f, tween(remaining, easing = LinearEasing))
                                    } else {
                                        val backDur = (startProgress * baseDur).toInt().coerceIn(90, 260)
                                        turnAnim.snapTo(startProgress)
                                        turnAnim.animateTo(0f, tween(backDur, easing = LinearEasing))
                                    }
                                    pagerState.scrollToPage(settlePage)
                                } finally {
                                    if (activeTurnGeneration == gen) {
                                        turnOutgoingBitmap = null
                                        turnEffect = null
                                        turnCoordinator.finish()
                                    }
                                }
                            }
                        }
                    }
                )
            }
        } else {
            Modifier
        }

        Box(modifier = gestureModifier.then(customDragModifier)) {
            if (scrollMode == ReaderScrollMode.HORIZONTAL) {
                HorizontalPdfPager(
                    pdfDocument = pdfDocument,
                    pagerState = pagerState,
                    viewportWidthPx = viewportWidthPx,
                    zoom = displayedZoom,
                    renderZoom = zoom,
                    appearanceTheme = appearanceTheme,
                    panOffset = panOffset,
                    pageMutedInk = pageMutedInk,
                    isZoomed = zoom > 1.01f,
                    isCustomPageTurn = useCustomPageTurn,
                    isInstantTransition = transition.effective == EffectivePageTransition.INSTANT,
                    highlightsByPage = highlightsByPage,
                    highlightMode = highlightMode,
                    activeHighlightColor = activeHighlightColor,
                    draftHighlight = draftHighlight,
                    targetHighlightId = activeTargetHighlightId,
                    targetPulseAlpha = targetPulseAnim.value,
                    onPageBoundsUpdated = { idx, bounds ->
                        if (bounds != null) pageBoundsMap[idx] = bounds else pageBoundsMap.remove(idx)
                    },
                    onDraftHighlightChanged = currentOnDraftChanged
                )

                val outBmp = turnOutgoingBitmap
                val activeTurnEff = turnEffect
                if (outBmp != null && activeTurnEff != null && !outBmp.isRecycled) {
                    val easedProgress = PageTurnMath.easeInOutCubic(turnAnim.value)
                    val isDarkPage = appearanceTheme == PdfAppearanceTheme.DARK_READING
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(modifier = Modifier.aspectRatio(turnOutgoingAspect)) {
                            when (activeTurnEff) {
                                EffectivePageTransition.PAGE_CURL -> PageCurlOverlay(
                                    bitmap = outBmp,
                                    progress = easedProgress,
                                    direction = turnDirection,
                                    backPaperColorInt = appearanceTheme.pageBackgroundHex.toInt(),
                                    isDarkSurface = isDarkPage
                                )
                                EffectivePageTransition.FLIP_3D -> Flip3DOverlay(
                                    bitmap = outBmp,
                                    progress = easedProgress,
                                    direction = turnDirection,
                                    isDarkSurface = isDarkPage
                                )
                                else -> Unit
                            }
                        }
                    }
                }
            } else {
                val horizontalMarginPx = with(density) { 12.dp.roundToPx() * 2 }
                val pageViewportWidthPx = (viewportWidthPx - horizontalMarginPx).coerceAtLeast(180)
                VerticalPdfScroller(
                    pdfDocument = pdfDocument,
                    listState = listState,
                    viewportWidthPx = pageViewportWidthPx,
                    zoom = displayedZoom,
                    renderZoom = zoom,
                    appearanceTheme = appearanceTheme,
                    panOffset = panOffset,
                    pageMutedInk = pageMutedInk,
                    isZoomed = zoom > 1.01f,
                    highlightsByPage = highlightsByPage,
                    highlightMode = highlightMode,
                    activeHighlightColor = activeHighlightColor,
                    draftHighlight = draftHighlight,
                    targetHighlightId = activeTargetHighlightId,
                    targetPulseAlpha = targetPulseAnim.value,
                    onPageBoundsUpdated = { idx, bounds ->
                        if (bounds != null) pageBoundsMap[idx] = bounds else pageBoundsMap.remove(idx)
                    },
                    onDraftHighlightChanged = currentOnDraftChanged
                )
            }
        }
    }
}

@Composable
private fun HorizontalPdfPager(
    pdfDocument: PdfRendererDocument,
    pagerState: PagerState,
    viewportWidthPx: Int,
    zoom: Float,
    renderZoom: Float,
    appearanceTheme: PdfAppearanceTheme,
    panOffset: Offset,
    pageMutedInk: Color,
    isZoomed: Boolean,
    isCustomPageTurn: Boolean,
    isInstantTransition: Boolean,
    highlightsByPage: Map<Int, List<HighlightItem>>,
    highlightMode: PdfHighlightMode?,
    activeHighlightColor: HighlightColor,
    draftHighlight: PdfHighlightDraft?,
    targetHighlightId: Long?,
    targetPulseAlpha: Float,
    onPageBoundsUpdated: (Int, PdfPageScreenBounds?) -> Unit,
    onDraftHighlightChanged: (PdfHighlightDraft?) -> Unit
) {
    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapAnimationSpec = if (isInstantTransition) snap() else spring(stiffness = 400f)
    )
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = !isZoomed && highlightMode == null && !isCustomPageTurn,
        flingBehavior = flingBehavior,
        beyondViewportPageCount = 1,
        key = { it }
    ) { pageIndex ->
        val isActivePage = pagerState.currentPage == pageIndex
        val pageZoom = if (isActivePage) zoom else 1f
        val pageRenderZoom = if (isActivePage) renderZoom else 1f
        val pagePan = if (isActivePage) panOffset else Offset.Zero

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            PdfPageSurface(
                pdfDocument = pdfDocument,
                pageIndex = pageIndex,
                viewportWidthPx = viewportWidthPx,
                renderZoom = pageRenderZoom,
                appearanceTheme = appearanceTheme,
                pageMutedInk = pageMutedInk,
                fillWidth = false,
                pageHighlights = highlightsByPage[pageIndex].orEmpty(),
                highlightMode = highlightMode,
                activeHighlightColor = activeHighlightColor,
                draftRects = if (draftHighlight?.pageIndex == pageIndex) draftHighlight.rects else emptyList(),
                targetHighlightId = targetHighlightId,
                targetPulseAlpha = targetPulseAlpha,
                onPageBoundsUpdated = onPageBoundsUpdated,
                onDraftHighlightChanged = onDraftHighlightChanged,
                modifier = Modifier.graphicsLayer {
                    scaleX = pageZoom
                    scaleY = pageZoom
                    translationX = pagePan.x
                    translationY = pagePan.y
                }
            )
        }
    }
}

@Composable
private fun VerticalPdfScroller(
    pdfDocument: PdfRendererDocument,
    listState: LazyListState,
    viewportWidthPx: Int,
    zoom: Float,
    renderZoom: Float,
    appearanceTheme: PdfAppearanceTheme,
    panOffset: Offset,
    pageMutedInk: Color,
    isZoomed: Boolean,
    highlightsByPage: Map<Int, List<HighlightItem>>,
    highlightMode: PdfHighlightMode?,
    activeHighlightColor: HighlightColor,
    draftHighlight: PdfHighlightDraft?,
    targetHighlightId: Long?,
    targetPulseAlpha: Float,
    onPageBoundsUpdated: (Int, PdfPageScreenBounds?) -> Unit,
    onDraftHighlightChanged: (PdfHighlightDraft?) -> Unit
) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                translationX = panOffset.x
                translationY = panOffset.y
            },
        userScrollEnabled = !isZoomed && highlightMode == null,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(
            count = pdfDocument.pageCount,
            key = { it }
        ) { pageIndex ->
            PdfPageSurface(
                pdfDocument = pdfDocument,
                pageIndex = pageIndex,
                viewportWidthPx = viewportWidthPx,
                renderZoom = renderZoom,
                appearanceTheme = appearanceTheme,
                pageMutedInk = pageMutedInk,
                fillWidth = true,
                pageHighlights = highlightsByPage[pageIndex].orEmpty(),
                highlightMode = highlightMode,
                activeHighlightColor = activeHighlightColor,
                draftRects = if (draftHighlight?.pageIndex == pageIndex) draftHighlight.rects else emptyList(),
                targetHighlightId = targetHighlightId,
                targetPulseAlpha = targetPulseAlpha,
                onPageBoundsUpdated = onPageBoundsUpdated,
                onDraftHighlightChanged = onDraftHighlightChanged,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PdfPageSurface(
    pdfDocument: PdfRendererDocument,
    pageIndex: Int,
    viewportWidthPx: Int,
    renderZoom: Float,
    appearanceTheme: PdfAppearanceTheme,
    pageMutedInk: Color,
    fillWidth: Boolean,
    pageHighlights: List<HighlightItem>,
    highlightMode: PdfHighlightMode?,
    activeHighlightColor: HighlightColor,
    draftRects: List<PdfNormalizedRect>,
    targetHighlightId: Long?,
    targetPulseAlpha: Float,
    onPageBoundsUpdated: (Int, PdfPageScreenBounds?) -> Unit,
    onDraftHighlightChanged: (PdfHighlightDraft?) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var pageSize by remember(pdfDocument, pageIndex) {
        mutableStateOf(pdfDocument.getCachedPageSize(pageIndex) ?: PdfPageSize.DEFAULT_LETTER)
    }
    var surfaceSize by remember { mutableStateOf(IntSize.Zero) }
    var liveDragRect by remember(pageIndex, highlightMode) { mutableStateOf<PdfNormalizedRect?>(null) }

    val zoomBucket = ReaderNavigationMath.renderZoomBucket(renderZoom)
    val sheetBgColor = remember(appearanceTheme) { Color(appearanceTheme.pageBackgroundHex) }

    var bitmap by remember(pdfDocument, pageIndex, viewportWidthPx, zoomBucket, appearanceTheme) {
        mutableStateOf(
            pdfDocument.getCachedBitmap(pageIndex, (viewportWidthPx * zoomBucket).toInt(), appearanceTheme)
        )
    }

    LaunchedEffect(pdfDocument, pageIndex, viewportWidthPx, zoomBucket, appearanceTheme) {
        val measured = pdfDocument.getPageSize(pageIndex)
        pageSize = measured
        val rendered = pdfDocument.renderPage(
            pageIndex = pageIndex,
            viewportWidthPx = viewportWidthPx,
            zoomFactor = zoomBucket,
            theme = appearanceTheme
        )
        if (rendered != null) {
            bitmap = rendered
        }
    }

    DisposableEffect(pageIndex) {
        onDispose {
            onPageBoundsUpdated(pageIndex, null)
        }
    }

    val currentHighlightMode by rememberUpdatedState(highlightMode)
    val currentOnDraftChanged by rememberUpdatedState(onDraftHighlightChanged)

    val trackingModifier = Modifier.onGloballyPositioned { coords ->
        surfaceSize = coords.size
        if (pageHighlights.isNotEmpty()) {
            val b = coords.boundsInRoot()
            onPageBoundsUpdated(
                pageIndex,
                PdfPageScreenBounds(
                    pageIndex = pageIndex,
                    left = b.left,
                    top = b.top,
                    right = b.right,
                    bottom = b.bottom
                )
            )
        } else {
            onPageBoundsUpdated(pageIndex, null)
        }
    }

    val selectionDragModifier = if (highlightMode != null) {
        Modifier.pointerInput(pdfDocument, pageIndex, highlightMode) {
            var dragStart = Offset.Zero
            var dragEnd = Offset.Zero
            detectDragGestures(
                onDragStart = { start ->
                    dragStart = start
                    dragEnd = start
                    liveDragRect = null
                },
                onDrag = { change, _ ->
                    change.consume()
                    dragEnd = change.position
                    val w = surfaceSize.width.toFloat()
                    val h = surfaceSize.height.toFloat()
                    liveDragRect = PdfHighlightMath.normalizeDragRect(
                        startX = dragStart.x,
                        startY = dragStart.y,
                        endX = dragEnd.x,
                        endY = dragEnd.y,
                        pageWidthPx = w,
                        pageHeightPx = h,
                        minNormalizedSpan = 0.008f
                    )
                },
                onDragCancel = {
                    liveDragRect = null
                },
                onDragEnd = {
                    val w = surfaceSize.width.toFloat()
                    val h = surfaceSize.height.toFloat()
                    val regionRect = PdfHighlightMath.normalizeDragRect(
                        startX = dragStart.x,
                        startY = dragStart.y,
                        endX = dragEnd.x,
                        endY = dragEnd.y,
                        pageWidthPx = w,
                        pageHeightPx = h
                    )
                    liveDragRect = null
                    if (regionRect == null || w <= 0f || h <= 0f) return@detectDragGestures

                    val activeMode = currentHighlightMode ?: return@detectDragGestures
                    if (activeMode == PdfHighlightMode.REGION || !pdfDocument.selectionCapability.supportsNativeTextSelection) {
                        currentOnDraftChanged(
                            PdfHighlightDraft(
                                pageIndex = pageIndex,
                                rects = listOf(regionRect),
                                selectedText = "",
                                usedRegionFallback = false
                            )
                        )
                    } else {
                        val sNormX = (dragStart.x / w).coerceIn(0f, 1f)
                        val sNormY = (dragStart.y / h).coerceIn(0f, 1f)
                        val eNormX = (dragEnd.x / w).coerceIn(0f, 1f)
                        val eNormY = (dragEnd.y / h).coerceIn(0f, 1f)
                        scope.launch {
                            val result = pdfDocument.selectText(pageIndex, sNormX, sNormY, eNormX, eNormY)
                            if (result != null && result.normalizedRects.isNotEmpty()) {
                                currentOnDraftChanged(
                                    PdfHighlightDraft(
                                        pageIndex = pageIndex,
                                        rects = result.normalizedRects,
                                        selectedText = result.selectedText,
                                        usedRegionFallback = false
                                    )
                                )
                            } else {
                                // Graceful fallback for scanned PDFs or areas without embedded text
                                currentOnDraftChanged(
                                    PdfHighlightDraft(
                                        pageIndex = pageIndex,
                                        rects = listOf(regionRect),
                                        selectedText = "",
                                        usedRegionFallback = true
                                    )
                                )
                            }
                        }
                    }
                }
            )
        }
    } else {
        Modifier
    }

    val sizeModifier = if (fillWidth) {
        modifier
            .fillMaxWidth()
            .aspectRatio(pageSize.aspectRatio)
            .then(trackingModifier)
    } else {
        modifier
            .aspectRatio(pageSize.aspectRatio)
            .then(trackingModifier)
    }

    Surface(
        modifier = sizeModifier,
        shape = RoundedCornerShape(4.dp),
        color = sheetBgColor,
        border = BorderStroke(
            0.5.dp,
            if (appearanceTheme == PdfAppearanceTheme.DARK_READING) Color.White.copy(alpha = 0.08f)
            else Color.Black.copy(alpha = 0.08f)
        ),
        shadowElevation = if (appearanceTheme == PdfAppearanceTheme.DARK_READING) 0.dp else 2.dp
    ) {
        Box(modifier = Modifier.fillMaxSize().then(selectionDragModifier)) {
            val bmp: Bitmap? = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Page ${pageIndex + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(sheetBgColor),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 1.6.dp,
                            color = pageMutedInk.copy(alpha = 0.45f)
                        )
                        Spacer(modifier = Modifier.width(1.dp).height(6.dp))
                        Text(
                            text = "${pageIndex + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = pageMutedInk.copy(alpha = 0.45f)
                        )
                    }
                }
            }

            PdfHighlightOverlayCanvas(
                pageHighlights = pageHighlights,
                appearanceTheme = appearanceTheme,
                draftRects = draftRects,
                draftColor = activeHighlightColor,
                liveDragRect = liveDragRect,
                targetHighlightId = targetHighlightId,
                targetPulseAlpha = targetPulseAlpha
            )
        }
    }
}
