package org.solipage.app.ui.screens.reader

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.solipage.app.data.epub.EpubHighlightDraft
import org.solipage.app.data.epub.EpubOpenError
import org.solipage.app.data.epub.EpubOpenResult
import org.solipage.app.data.epub.EpubPreferenceMapper
import org.solipage.app.data.epub.EpubProgressTracker
import org.solipage.app.data.epub.EpubProgressValidator
import org.solipage.app.data.epub.EpubPublicationLoader
import org.solipage.app.data.epub.EpubTocItem
import org.solipage.app.data.epub.EpubTocNavigator
import org.solipage.app.data.epub.EpubTypographySettings
import org.solipage.app.data.pdf.PdfAppearanceTheme
import org.solipage.app.data.pdf.PdfHighlightDraft
import org.solipage.app.data.pdf.PdfHighlightMath
import org.solipage.app.data.pdf.PdfHighlightMode
import org.solipage.app.data.pdf.PdfOpenError
import org.solipage.app.data.pdf.PdfOpenResult
import org.solipage.app.data.pdf.PdfRendererDocument
import org.solipage.app.data.pdf.PdfTransitionPolicy
import org.solipage.app.data.pdf.ReaderNavigationMath
import org.solipage.app.data.pdf.ReaderScrollMode
import org.solipage.app.data.pdf.ReadingProgressTracker
import org.solipage.app.data.prefs.UserPreferences
import org.solipage.app.data.reader.PageTurnDuration
import org.solipage.app.data.stats.ReadingSessionSnapshot
import org.solipage.app.data.stats.ReadingSessionTracker
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.DocumentItem
import org.solipage.app.domain.HighlightColor
import org.solipage.app.domain.HighlightItem
import org.solipage.app.domain.PageTransitionStyle
import org.solipage.app.domain.ReaderOrientation
import org.solipage.app.domain.ReaderSurfaceTone
import org.solipage.app.domain.ReadingPreset
import org.solipage.app.domain.ReadingPresets
import org.solipage.app.ui.theme.SolipageSerif
import org.solipage.app.ui.theme.SolipageTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private sealed interface PdfLoadState {
    data object Idle : PdfLoadState
    data object Loading : PdfLoadState
    data class Ready(val document: PdfRendererDocument) : PdfLoadState
    data class Failed(val error: PdfOpenError) : PdfLoadState
}

private sealed interface EpubLoadState {
    data object Idle : EpubLoadState
    data object Loading : EpubLoadState
    data class Ready(val publication: Publication, val initialLocator: Locator?) : EpubLoadState
    data class Failed(val error: EpubOpenError) : EpubLoadState
}

/**
 * Full-screen immersive reading experience.
 *
 * - Floating bottom navigation dock is completely hidden while active.
 * - PDF documents render natively via Android [android.graphics.pdf.PdfRenderer].
 * - EPUB documents render via Readium Kotlin Toolkit 3.1.2 ([EpubNavigatorFragment]).
 * - Other formats retain the honest preview state until their engines arrive in later milestones.
 */
@Composable
fun ReaderScreen(
    document: DocumentItem?,
    preferences: UserPreferences,
    hasPersistedPermission: Boolean,
    onBack: () -> Unit,
    onSessionEnded: (documentId: Long, startedAtMillis: Long, durationSeconds: Long) -> Unit,
    onReadingProgressChanged: (documentId: Long, lastPage: Int, totalPages: Int) -> Unit,
    onEpubProgressChanged: (documentId: Long, locatorJson: String?, progression: Float?) -> Unit,
    onSelectPageTransition: (PageTransitionStyle) -> Unit,
    onSelectPageTurnDuration: (PageTurnDuration) -> Unit = {},
    onSelectScrollMode: (ReaderScrollMode) -> Unit,
    onSelectPdfAppearanceTheme: (PdfAppearanceTheme) -> Unit,
    onSelectSurfaceTone: (ReaderSurfaceTone) -> Unit,
    onToggleShowPageNumber: (Boolean) -> Unit,
    onToggleShowStatusIndicators: (Boolean) -> Unit,
    onToggleShowClock: (Boolean) -> Unit = {},
    onToggleShowBattery: (Boolean) -> Unit = {},
    onSelectOrientation: (ReaderOrientation) -> Unit = {},
    onToggleVolumeKeyNavigation: (Boolean) -> Unit = {},
    onToggleAutoHideControls: (Boolean) -> Unit = {},
    onApplyPreset: (ReadingPreset, isPdf: Boolean) -> Unit = { _, _ -> },
    onToggleKeepScreenOn: (Boolean) -> Unit,
    epubHighlights: List<HighlightItem> = emptyList(),
    onAddEpubHighlight: (documentId: Long, locatorJson: String, color: HighlightColor, selectedText: String, annotation: String) -> Unit = { _, _, _, _, _ -> },
    onUpdateHighlight: (highlightId: Long, color: HighlightColor, annotation: String) -> Unit = { _, _, _ -> },
    onDeleteHighlight: (highlightId: Long) -> Unit = {},
    onHighlightError: (String) -> Unit = {},
    pdfHighlights: List<HighlightItem> = emptyList(),
    onAddPdfHighlight: (documentId: Long, pageIndex: Int, rects: List<org.solipage.app.domain.PdfNormalizedRect>, color: HighlightColor, selectedText: String, annotation: String) -> Unit = { _, _, _, _, _, _ -> },
    initialHighlightId: Long? = null,
    targetHighlightId: Long? = null,
    targetHighlightToken: Int = 0,
    onTargetHighlightHandled: () -> Unit = {},
    onStartReadingSession: ((ReadingSessionSnapshot) -> Unit)? = null,
    onCheckpointReadingSession: ((ReadingSessionSnapshot) -> Unit)? = null,
    onFinishReadingSession: ((ReadingSessionSnapshot?) -> Unit)? = null,
    onUpdateEpubTypography: (EpubTypographySettings) -> Unit = {}
) {
    val reducedMotion = SolipageTheme.isReducedMotion
    val view = LocalView.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val readerScope = rememberCoroutineScope()

    val docId = document?.id
    val docUri = document?.contentUri
    val isPdf = document?.format == DocumentFormat.PDF
    val isEpub = document?.format == DocumentFormat.EPUB
    val transitionResolution = remember(preferences.pageTransitionStyle, preferences.readerScrollMode, reducedMotion) {
        PdfTransitionPolicy.resolve(
            style = preferences.pageTransitionStyle,
            reducedMotion = reducedMotion,
            scrollMode = preferences.readerScrollMode
        )
    }

    var controlsVisible by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var jumpDialogOpen by remember { mutableStateOf(false) }
    var retryToken by remember { mutableIntStateOf(0) }

    var pdfLoadState by remember(docId, docUri, retryToken) {
        mutableStateOf<PdfLoadState>(if (isPdf) PdfLoadState.Loading else PdfLoadState.Idle)
    }
    var epubLoadState by remember(docId, docUri, retryToken) {
        mutableStateOf<EpubLoadState>(if (isEpub) EpubLoadState.Loading else EpubLoadState.Idle)
    }
    var epubHandle by remember(docId) { mutableStateOf<EpubReaderHandle?>(null) }
    var epubSelectionHandle by remember(docId) { mutableStateOf<EpubSelectionHandle?>(null) }
    var epubSelecting by remember(docId) { mutableStateOf(false) }
    var epubActiveColor by remember(docId) { mutableStateOf(HighlightColor.AMBER) }
    var pendingHighlightDraft by remember(docId) { mutableStateOf<EpubHighlightDraft?>(null) }
    var editingHighlight by remember(docId) { mutableStateOf<HighlightItem?>(null) }
    var highlightsSheetOpen by remember(docId) { mutableStateOf(false) }
    var pdfHighlightMode by remember(docId) { mutableStateOf<PdfHighlightMode?>(null) }
    var pdfActiveColor by remember(docId) { mutableStateOf(HighlightColor.AMBER) }
    var pdfDraftHighlight by remember(docId) { mutableStateOf<PdfHighlightDraft?>(null) }
    var pdfPendingAnnotationDraft by remember(docId) { mutableStateOf<PdfHighlightDraft?>(null) }
    var pdfEditingHighlight by remember(docId) { mutableStateOf<HighlightItem?>(null) }
    var epubLocatorJson by remember(docId) { mutableStateOf(document?.lastLocatorJson) }
    var epubProgression by remember(docId) { mutableStateOf(document?.readingProgression) }
    var epubChapterTitle by remember(docId) { mutableStateOf<String?>(null) }
    var epubCurrentHref by remember(docId) { mutableStateOf<String?>(null) }
    var epubTocItems by remember(docId) { mutableStateOf<List<EpubTocItem>>(emptyList()) }
    var epubTocLinks by remember(docId) { mutableStateOf<List<Link>>(emptyList()) }
    var epubTypographyOpen by remember(docId) { mutableStateOf(false) }
    var epubTocOpen by remember(docId) { mutableStateOf(false) }
    var epubPreJumpLocatorJson by remember(docId) { mutableStateOf<String?>(null) }

    val currentTocIndex = remember(epubTocItems, epubCurrentHref) {
        EpubTocNavigator.findCurrentChapterIndex(epubTocItems, epubCurrentHref)
    }
    val resolvedEpubChapterTitle = remember(epubTocItems, epubCurrentHref, epubChapterTitle) {
        epubChapterTitle?.takeIf { it.isNotBlank() }
            ?: EpubTocNavigator.currentChapterTitle(epubTocItems, epubCurrentHref)
    }
    val jumpToEpubTocItem: (EpubTocItem) -> Unit = { item ->
        val link = epubTocLinks.getOrNull(item.index)
        if (link != null) {
            if (!epubLocatorJson.isNullOrBlank()) {
                epubPreJumpLocatorJson = epubLocatorJson
            }
            epubHandle?.goToLink(link)
            epubTocOpen = false
        }
    }

    val epubLoader = remember(context) { EpubPublicationLoader(context) }
    val epubProgressTracker = remember(docId) { EpubProgressTracker(minIntervalMillis = 800L) }
    val currentOnEpubProgress by rememberUpdatedState(onEpubProgressChanged)

    var currentPage by remember(docId) {
        mutableIntStateOf((document?.lastPage ?: 1).coerceAtLeast(1))
    }
    var totalPages by remember(docId) {
        mutableIntStateOf(document?.totalPages ?: 0)
    }
    var currentZoom by remember(docId) { mutableFloatStateOf(1f) }
    var scrubbingPage by remember(docId) { mutableStateOf<Int?>(null) }
    var readerHandle by remember(docId) { mutableStateOf<PdfReaderHandle?>(null) }

    val progressTracker = remember(docId) { ReadingProgressTracker(minIntervalMillis = 800L) }
    val currentOnProgress by rememberUpdatedState(onReadingProgressChanged)
    val normalizedInitialHighlightId = initialHighlightId?.takeIf { it > 0L }
    var pendingNavHighlightId by rememberSaveable(docId, normalizedInitialHighlightId) {
        mutableStateOf(targetHighlightId?.takeIf { it > 0L } ?: normalizedInitialHighlightId)
    }
    var pendingNavHighlightToken by rememberSaveable(docId, normalizedInitialHighlightId) {
        mutableIntStateOf(
            when {
                targetHighlightId != null && targetHighlightId > 0L -> targetHighlightToken.coerceAtLeast(1)
                normalizedInitialHighlightId != null -> 1
                else -> 0
            }
        )
    }
    LaunchedEffect(targetHighlightId, targetHighlightToken) {
        if (targetHighlightId != null && targetHighlightId > 0L) {
            pendingNavHighlightId = targetHighlightId
            pendingNavHighlightToken = targetHighlightToken.coerceAtLeast(pendingNavHighlightToken + 1)
        }
    }
    val markTargetHandled: () -> Unit = {
        pendingNavHighlightId = null
        onTargetHighlightHandled()
    }

    val flushProgress: (Boolean) -> Unit = { force ->
        if (docId != null && totalPages > 0) {
            val now = System.currentTimeMillis()
            if (progressTracker.shouldPersist(currentPage, totalPages, now, force = force)) {
                progressTracker.markPersisted(currentPage, totalPages, now)
                currentOnProgress(docId, currentPage, totalPages)
            }
        }
    }

    val flushEpubProgress: (Boolean) -> Unit = { force ->
        if (docId != null) {
            val locator = epubLocatorJson
            val prog = epubProgression
            val now = System.currentTimeMillis()
            if (epubProgressTracker.shouldPersist(locator, prog, now, force = force)) {
                epubProgressTracker.markPersisted(locator!!, prog, now)
                currentOnEpubProgress(docId, locator, prog)
            }
        }
    }

    // Open EPUB via Readium 3.1.2 offline loader off the main thread
    LaunchedEffect(isEpub, document?.contentUri, retryToken) {
        if (!isEpub) {
            epubLoadState = EpubLoadState.Idle
            return@LaunchedEffect
        }
        val activeDoc = document ?: run {
            epubLoadState = EpubLoadState.Idle
            return@LaunchedEffect
        }
        epubLoadState = EpubLoadState.Loading
        when (val result = epubLoader.openFromUri(activeDoc.contentUri)) {
            is EpubOpenResult.Success -> {
                if (!coroutineContext.isActive) {
                    runCatching { result.publication.close() }
                    return@LaunchedEffect
                }
                val targetHl = pendingNavHighlightId?.let { id ->
                    epubHighlights.find { it.id == id && it.documentId == activeDoc.id }
                }
                val initialLocator = EpubProgressValidator.parseLocatorOrNull(targetHl?.locatorJson)
                    ?: EpubProgressValidator.parseLocatorOrNull(activeDoc.lastLocatorJson)
                epubProgressTracker.seed(activeDoc.lastLocatorJson, activeDoc.readingProgression)
                epubLoadState = EpubLoadState.Ready(
                    publication = result.publication,
                    initialLocator = initialLocator
                )
            }
            is EpubOpenResult.Failure -> {
                if (!coroutineContext.isActive) return@LaunchedEffect
                epubLoadState = EpubLoadState.Failed(result.error)
            }
        }
    }

    val readyEpub = epubLoadState as? EpubLoadState.Ready
    DisposableEffect(readyEpub?.publication) {
        val pub = readyEpub?.publication
        onDispose {
            if (pub != null) {
                flushEpubProgress(true)
                runCatching { pub.close() }
            }
        }
    }

    // Debounced EPUB locator persistence while reading
    LaunchedEffect(epubLocatorJson, epubProgression, readyEpub != null) {
        if (readyEpub != null && epubLocatorJson != null) {
            delay(850L)
            flushEpubProgress(false)
        }
    }

    // Open real PDF via SAF ParcelFileDescriptor off the main thread
    LaunchedEffect(isPdf, document?.contentUri, retryToken) {
        if (!isPdf) {
            pdfLoadState = PdfLoadState.Idle
            return@LaunchedEffect
        }
        val activeDoc = document ?: run {
            pdfLoadState = PdfLoadState.Idle
            return@LaunchedEffect
        }
        pdfLoadState = PdfLoadState.Loading
        when (val result = PdfRendererDocument.openFromUri(context, activeDoc.contentUri)) {
            is PdfOpenResult.Success -> {
                if (!coroutineContext.isActive) {
                    result.document.close()
                    return@LaunchedEffect
                }
                val opened = result.document
                val clampedInitial = activeDoc.lastPage.coerceIn(1, opened.pageCount)
                currentPage = clampedInitial
                totalPages = opened.pageCount
                progressTracker.seed(initialPage = activeDoc.lastPage, initialTotal = activeDoc.totalPages ?: -1)
                pdfLoadState = PdfLoadState.Ready(opened)
                // Record actual totalPages immediately on first open
                if (activeDoc.totalPages != opened.pageCount) {
                    flushProgress(true)
                }
            }
            is PdfOpenResult.Failure -> {
                if (!coroutineContext.isActive) return@LaunchedEffect
                pdfLoadState = PdfLoadState.Failed(result.error)
            }
        }
    }

    // Deterministic cleanup of native PdfRenderer & ParcelFileDescriptor
    val readyDoc = (pdfLoadState as? PdfLoadState.Ready)?.document
    DisposableEffect(readyDoc) {
        onDispose {
            if (readyDoc != null) {
                flushProgress(true)
                readyDoc.close()
            }
        }
    }

    // Debounced progress persistence while paging / scrolling
    LaunchedEffect(currentPage, totalPages, readyDoc != null) {
        if (readyDoc != null && totalPages > 0) {
            delay(850L)
            flushProgress(false)
        }
    }

    val currentOnStartSession by rememberUpdatedState(onStartReadingSession)
    val currentOnCheckpointSession by rememberUpdatedState(onCheckpointReadingSession)
    val currentOnFinishSession by rememberUpdatedState(onFinishReadingSession)
    val currentOnSessionEnded by rememberUpdatedState(onSessionEnded)
    val sessionTracker = remember(docId) { ReadingSessionTracker(minPersistSeconds = 3L) }

    // Flush progress cleanly & manage lifecycle-accurate session tracking (no background time counted)
    val isReaderReady = readyDoc != null || readyEpub != null
    LaunchedEffect(isReaderReady, docId) {
        if (!isReaderReady || docId == null) return@LaunchedEffect
        val format = document?.format ?: return@LaunchedEffect
        val now = System.currentTimeMillis()
        val started = sessionTracker.start(
            documentId = docId,
            format = format,
            nowMillis = now,
            initialPage = if (format == DocumentFormat.PDF) currentPage else null,
            initialProgression = if (format == DocumentFormat.EPUB) epubProgression else null
        )
        if (started) {
            sessionTracker.checkpoint(now)?.let { snap ->
                currentOnStartSession?.invoke(snap)
            }
        }
    }

    LaunchedEffect(currentPage, readyDoc != null) {
        if (readyDoc != null) {
            sessionTracker.recordPage(currentPage)
        }
    }

    LaunchedEffect(epubProgression, readyEpub != null) {
        if (readyEpub != null) {
            sessionTracker.recordProgression(epubProgression)
        }
    }

    // Periodic foreground checkpoint so unexpected process death preserves reading duration
    LaunchedEffect(isReaderReady, docId) {
        if (!isReaderReady || docId == null || currentOnCheckpointSession == null) return@LaunchedEffect
        while (true) {
            delay(15_000L)
            if (sessionTracker.state == ReadingSessionTracker.State.RUNNING) {
                sessionTracker.checkpoint(System.currentTimeMillis())?.let { snap ->
                    currentOnCheckpointSession?.invoke(snap)
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, docId, readyDoc, readyEpub) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    if (readyDoc != null) {
                        flushProgress(true)
                    }
                    if (readyEpub != null) {
                        flushEpubProgress(true)
                    }
                    sessionTracker.pause(System.currentTimeMillis())?.let { snap ->
                        currentOnCheckpointSession?.invoke(snap)
                    }
                }

                Lifecycle.Event.ON_RESUME -> {
                    sessionTracker.resume(System.currentTimeMillis())
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val deviceStatus = rememberReaderDeviceStatus()

    val surfaceTone = preferences.readerSurfaceTone
    // Gently harmonize the surrounding reading canvas when Dark Reading or Warm Paper is active for PDFs
    val effectiveCanvasBg = when {
        isPdf && preferences.pdfAppearanceTheme == PdfAppearanceTheme.DARK_READING -> Color(0xFF151311)
        isPdf && preferences.pdfAppearanceTheme == PdfAppearanceTheme.WARM_PAPER -> Color(0xFFEBE2CF)
        else -> Color(surfaceTone.backgroundHex)
    }
    val pageBackground = effectiveCanvasBg
    val isDarkTone = (isPdf && preferences.pdfAppearanceTheme == PdfAppearanceTheme.DARK_READING) ||
        (!isPdf || preferences.pdfAppearanceTheme == PdfAppearanceTheme.ORIGINAL) && surfaceTone == ReaderSurfaceTone.SLATE
    val pageInk = if (isPdf && preferences.pdfAppearanceTheme == PdfAppearanceTheme.DARK_READING) {
        Color(0xFFE9E1D2)
    } else if (isPdf && preferences.pdfAppearanceTheme == PdfAppearanceTheme.WARM_PAPER) {
        Color(0xFF241F19)
    } else {
        Color(surfaceTone.inkHex)
    }
    val pageMutedInk = if (isPdf && preferences.pdfAppearanceTheme == PdfAppearanceTheme.DARK_READING) {
        Color(0xFF9C9385)
    } else if (isPdf && preferences.pdfAppearanceTheme == PdfAppearanceTheme.WARM_PAPER) {
        Color(0xFF6B5F4E)
    } else {
        Color(surfaceTone.mutedInkHex)
    }

    // Finalize real reading session when leaving the reader
    DisposableEffect(docId) {
        onDispose {
            if (docId != null) {
                val disposition = sessionTracker.endWithDisposition(System.currentTimeMillis(), docId)
                if (currentOnFinishSession != null) {
                    currentOnFinishSession?.invoke(disposition)
                } else if (disposition.durationSeconds >= 3L) {
                    currentOnSessionEnded(disposition.documentId, disposition.startedAtMillis, disposition.durationSeconds)
                }
            }
        }
    }

    // Apply requested screen orientation strictly while reading and restore on exit
    DisposableEffect(context, preferences.readerOrientation) {
        val activity = context as? Activity
        if (activity != null) {
            activity.requestedOrientation = when (preferences.readerOrientation) {
                ReaderOrientation.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                ReaderOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                ReaderOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Wire volume-button page navigation strictly while reader is active
    DisposableEffect(context, preferences.volumeKeyNavigation, readyDoc, readyEpub, currentPage, totalPages) {
        val mainActivity = context as? org.solipage.app.MainActivity
        if (mainActivity != null && preferences.volumeKeyNavigation && (readyDoc != null || readyEpub != null)) {
            mainActivity.volumeKeyPageHandler = { forward ->
                when {
                    readyDoc != null && totalPages > 0 -> {
                        val target = if (forward) {
                            ReaderNavigationMath.zeroBasedToOneBased(
                                ReaderNavigationMath.nextPageIndex(currentPage - 1, totalPages),
                                totalPages
                            )
                        } else {
                            ReaderNavigationMath.zeroBasedToOneBased(
                                ReaderNavigationMath.previousPageIndex(currentPage - 1, totalPages),
                                totalPages
                            )
                        }
                        readerHandle?.goToPage(target, instant = false)
                        true
                    }
                    readyEpub != null -> {
                        if (forward) epubHandle?.goForward() else epubHandle?.goBackward()
                        true
                    }
                    else -> false
                }
            }
        } else {
            mainActivity?.volumeKeyPageHandler = null
        }
        onDispose {
            mainActivity?.volumeKeyPageHandler = null
        }
    }

    // Automatically hide reader controls after a calm delay when enabled and no sheet/dialog is open
    val anyReaderOverlayOpen = settingsOpen || jumpDialogOpen || epubTypographyOpen || epubTocOpen ||
        highlightsSheetOpen || pdfHighlightMode != null || epubSelecting || pendingHighlightDraft != null ||
        editingHighlight != null || pdfPendingAnnotationDraft != null || pdfEditingHighlight != null
    LaunchedEffect(controlsVisible, preferences.autoHideReaderControls, anyReaderOverlayOpen) {
        if (controlsVisible && preferences.autoHideReaderControls && !anyReaderOverlayOpen) {
            delay(4_000L)
            controlsVisible = false
        }
    }

    // Manage immersive system bar hiding & keep-screen-on cleanly
    DisposableEffect(view, controlsVisible, preferences.keepScreenOnWhileReading, isDarkTone) {
        val activity = context as? Activity
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.isAppearanceLightStatusBars = !isDarkTone
            controller.isAppearanceLightNavigationBars = !isDarkTone
            if (controlsVisible) {
                controller.show(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
            if (preferences.keepScreenOnWhileReading) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose { }
    }

    DisposableEffect(Unit) {
        onDispose {
            val activity = context as? Activity
            val window = activity?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.show(WindowInsetsCompat.Type.systemBars())
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackground)
    ) {
        when {
            document == null -> {
                NonPdfCanvas(
                    document = null,
                    preferences = preferences,
                    hasPersistedPermission = false,
                    pageInk = pageInk,
                    pageMutedInk = pageMutedInk,
                    onToggleControls = { controlsVisible = !controlsVisible }
                )
            }

            isPdf -> {
                when (val state = pdfLoadState) {
                    PdfLoadState.Idle, PdfLoadState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { controlsVisible = !controlsVisible }
                        ) {
                            PdfLoadingState(
                                title = document.title,
                                pageInk = pageInk,
                                pageMutedInk = pageMutedInk
                            )
                        }
                    }

                    is PdfLoadState.Failed -> {
                        PdfErrorState(
                            error = state.error,
                            pageInk = pageInk,
                            pageMutedInk = pageMutedInk,
                            onBack = onBack,
                            onRetry = { retryToken++ }
                        )
                    }

                    is PdfLoadState.Ready -> {
                        PdfDocumentViewer(
                            pdfDocument = state.document,
                            initialPageOneBased = currentPage,
                            scrollMode = preferences.readerScrollMode,
                            appearanceTheme = preferences.pdfAppearanceTheme,
                            transition = transitionResolution,
                            pageMutedInk = pageMutedInk,
                            reducedMotion = reducedMotion,
                            onCurrentPageChanged = { currentPage = it },
                            onZoomChanged = { currentZoom = it },
                            controlsVisible = controlsVisible,
                            onSetControlsVisible = { controlsVisible = it },
                            onHandleReady = { readerHandle = it },
                            documentId = document.id,
                            highlights = pdfHighlights,
                            highlightMode = pdfHighlightMode,
                            activeHighlightColor = pdfActiveColor,
                            draftHighlight = pdfDraftHighlight,
                            onDraftHighlightChanged = { pdfDraftHighlight = it },
                            onHighlightTapped = { item -> pdfEditingHighlight = item },
                            targetHighlightId = pendingNavHighlightId,
                            targetHighlightToken = pendingNavHighlightToken,
                            onTargetHighlightHandled = markTargetHandled,
                            pageTurnDurationMs = preferences.pageTurnDuration.durationMs
                        )
                    }
                }
            }

            isEpub -> {
                when (val state = epubLoadState) {
                    EpubLoadState.Idle, EpubLoadState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { controlsVisible = !controlsVisible }
                        ) {
                            EpubLoadingState(
                                title = document.title,
                                pageInk = pageInk,
                                pageMutedInk = pageMutedInk
                            )
                        }
                    }

                    is EpubLoadState.Failed -> {
                        EpubErrorState(
                            error = state.error,
                            pageInk = pageInk,
                            pageMutedInk = pageMutedInk,
                            onBack = onBack,
                            onRetry = { retryToken++ }
                        )
                    }

                    is EpubLoadState.Ready -> {
                        EpubDocumentViewer(
                            documentId = document.id,
                            publication = state.publication,
                            initialLocator = state.initialLocator,
                            highlights = epubHighlights,
                            scrollMode = preferences.readerScrollMode,
                            surfaceTone = surfaceTone,
                            reducedMotion = reducedMotion,
                            onLocatorChanged = { locatorJson, progression, chapterTitle ->
                                epubLocatorJson = locatorJson
                                epubProgression = progression
                                epubChapterTitle = chapterTitle
                            },
                            onToggleControls = { controlsVisible = !controlsVisible },
                            onHandleReady = { epubHandle = it },
                            onSelectionStateChanged = { selecting ->
                                epubSelecting = selecting
                            },
                            onSelectionHandleReady = { epubSelectionHandle = it },
                            onHighlightTapped = { item ->
                                editingHighlight = item
                            },
                            targetHighlightId = pendingNavHighlightId,
                            targetHighlightToken = pendingNavHighlightToken,
                            onTargetHighlightHandled = markTargetHandled,
                            epubTypography = preferences.epubTypography,
                            onTocReady = { items, links ->
                                epubTocItems = items
                                epubTocLinks = links
                            },
                            onCurrentHrefChanged = { href ->
                                epubCurrentHref = href
                            },
                            pageTransitionStyle = preferences.pageTransitionStyle,
                            pageTurnDuration = preferences.pageTurnDuration
                        )
                    }
                }
            }

            else -> {
                NonPdfCanvas(
                    document = document,
                    preferences = preferences,
                    hasPersistedPermission = hasPersistedPermission,
                    pageInk = pageInk,
                    pageMutedInk = pageMutedInk,
                    onToggleControls = { controlsVisible = !controlsVisible }
                )
            }
        }

        // Subtle bottom edge status bar (clock, optional page number, battery)
        if (preferences.showReaderClock || preferences.showReaderBattery || preferences.showReaderPageNumber) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (preferences.showReaderClock) {
                    Text(
                        text = deviceStatus.formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = pageMutedInk.copy(alpha = 0.72f)
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                if (preferences.showReaderPageNumber && document != null) {
                    val pageText = when {
                        isEpub -> EpubPreferenceMapper.formatProgressPercent(epubProgression)
                        totalPages > 0 -> "$currentPage / $totalPages"
                        else -> "Page ${document.lastPage}"
                    }
                    if (pageText != null) {
                        Text(
                            text = pageText,
                            style = MaterialTheme.typography.labelSmall,
                            color = pageMutedInk.copy(alpha = 0.72f),
                            modifier = if (readyDoc != null && totalPages > 1) {
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { jumpDialogOpen = true }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            } else {
                                Modifier
                            }
                        )
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                if (preferences.showReaderBattery && deviceStatus.batteryPercent != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (deviceStatus.isCharging) Icons.Outlined.BatteryChargingFull
                            else Icons.Outlined.BatteryStd,
                            contentDescription = "Battery level",
                            tint = pageMutedInk.copy(alpha = 0.65f),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${deviceStatus.batteryPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = pageMutedInk.copy(alpha = 0.72f)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
            }
        }

        // Minimal tap-revealed top reading bar
        val barEnterDuration = if (reducedMotion) 0 else 150
        val barExitDuration = if (reducedMotion) 0 else 110
        AnimatedVisibility(
            visible = controlsVisible,
            enter = if (reducedMotion) fadeIn(tween(0))
            else slideInVertically(tween(barEnterDuration, easing = FastOutSlowInEasing)) { -it } + fadeIn(tween(barEnterDuration)),
            exit = if (reducedMotion) fadeOut(tween(0))
            else slideOutVertically(tween(barExitDuration)) { -it } + fadeOut(tween(barExitDuration)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = pageBackground.copy(alpha = 0.96f),
                border = BorderStroke(0.5.dp, pageInk.copy(alpha = 0.10f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Close reader",
                            tint = pageInk
                        )
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                        Text(
                            text = document?.title ?: "Reader",
                            style = MaterialTheme.typography.titleSmall,
                            color = pageInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (document != null) {
                            val subtitle = when {
                                readyDoc != null && totalPages > 0 ->
                                    "${document.format.label} · Page $currentPage of $totalPages"
                                readyEpub != null -> {
                                    val pct = EpubPreferenceMapper.formatProgressPercent(epubProgression)
                                    val chapter = epubChapterTitle
                                    listOfNotNull(document.format.label, chapter, pct).joinToString(" · ")
                                }
                                else -> "${document.format.label} · Reader preview"
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = pageMutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (readyDoc != null && currentZoom > 1.05f) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { readerHandle?.resetZoom() },
                            shape = RoundedCornerShape(10.dp),
                            color = pageInk.copy(alpha = 0.08f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FitScreen,
                                    contentDescription = "Fit to width",
                                    tint = pageInk,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${String.format(Locale.ROOT, "%.1f", currentZoom)}×",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = pageInk
                                )
                            }
                        }
                    }
                    if (readyDoc != null || readyEpub != null) {
                        IconButton(onClick = { highlightsSheetOpen = true }) {
                            Icon(
                                imageVector = Icons.Outlined.Bookmarks,
                                contentDescription = "Book highlights",
                                tint = pageInk
                            )
                        }
                    }
                    if (readyDoc != null) {
                        IconButton(
                            onClick = {
                                pdfDraftHighlight = null
                                pdfHighlightMode = if (pdfHighlightMode == null) {
                                    controlsVisible = false
                                    PdfHighlightMath.defaultHighlightMode(readyDoc.selectionCapability)
                                } else {
                                    null
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BorderColor,
                                contentDescription = "Highlight mode",
                                tint = if (pdfHighlightMode != null) MaterialTheme.colorScheme.primary else pageInk
                            )
                        }
                    }
                    if (readyEpub != null) {
                        IconButton(onClick = { epubTocOpen = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.FormatListBulleted,
                                contentDescription = "Table of contents",
                                tint = pageInk
                            )
                        }
                        IconButton(onClick = { epubTypographyOpen = true }) {
                            Icon(
                                imageVector = Icons.Outlined.TextFields,
                                contentDescription = "Typography settings",
                                tint = pageInk
                            )
                        }
                    }
                    IconButton(onClick = { settingsOpen = true }) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "Reading preferences",
                            tint = pageInk
                        )
                    }
                }
            }
        }

        // Compact floating selection toolbar for active EPUB text selections
        AnimatedVisibility(
            visible = readyEpub != null && epubSelecting && pendingHighlightDraft == null && editingHighlight == null,
            enter = if (reducedMotion) fadeIn(tween(0))
            else slideInVertically(tween(barEnterDuration, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(barEnterDuration)),
            exit = if (reducedMotion) fadeOut(tween(0))
            else slideOutVertically(tween(barExitDuration)) { it } + fadeOut(tween(barExitDuration)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            EpubSelectionToolbar(
                pageBackground = pageBackground,
                pageInk = pageInk,
                pageMutedInk = pageMutedInk,
                isDarkTone = isDarkTone,
                onPickColor = { color ->
                    val activeDocId = docId ?: return@EpubSelectionToolbar
                    val selHandle = epubSelectionHandle ?: return@EpubSelectionToolbar
                    epubActiveColor = color
                    readerScope.launch {
                        val draft = selHandle.captureDraft()
                        if (draft == null) {
                            onHighlightError("Unable to highlight this selection")
                        } else {
                            onAddEpubHighlight(activeDocId, draft.locatorJson, color, draft.selectedText, "")
                            selHandle.clearSelection()
                        }
                    }
                },
                onAddAnnotation = {
                    val selHandle = epubSelectionHandle ?: return@EpubSelectionToolbar
                    readerScope.launch {
                        val draft = selHandle.captureDraft()
                        if (draft == null) {
                            onHighlightError("Unable to annotate this selection")
                        } else {
                            pendingHighlightDraft = draft
                        }
                    }
                },
                onCancel = {
                    epubSelectionHandle?.clearSelection()
                }
            )
        }

        // Minimal tap-revealed bottom navigation bar for loaded EPUBs
        AnimatedVisibility(
            visible = controlsVisible && readyEpub != null && !epubSelecting,
            enter = if (reducedMotion) fadeIn(tween(0))
            else slideInVertically(tween(barEnterDuration, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(barEnterDuration)),
            exit = if (reducedMotion) fadeOut(tween(0))
            else slideOutVertically(tween(barExitDuration)) { it } + fadeOut(tween(barExitDuration)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 34.dp),
                shape = RoundedCornerShape(22.dp),
                color = pageBackground.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, pageInk.copy(alpha = 0.12f)),
                shadowElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    if (!resolvedEpubChapterTitle.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { epubTocOpen = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = resolvedEpubChapterTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = pageMutedInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { epubHandle?.goBackward() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                contentDescription = "Previous page",
                                tint = pageInk
                            )
                        }
                        Text(
                            text = buildString {
                                append(preferences.readerScrollMode.label)
                                EpubPreferenceMapper.formatProgressPercent(epubProgression)?.let { pct ->
                                    append(" · ")
                                    append(pct)
                                }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = pageInk
                        )
                        IconButton(onClick = { epubHandle?.goForward() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = "Next page",
                                tint = pageInk
                            )
                        }
                    }
                }
            }
        }

        // Compact floating toolbar for PDF text/region highlight mode
        AnimatedVisibility(
            visible = readyDoc != null && pdfHighlightMode != null && pdfPendingAnnotationDraft == null && pdfEditingHighlight == null,
            enter = if (reducedMotion) fadeIn(tween(0))
            else slideInVertically(tween(barEnterDuration, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(barEnterDuration)),
            exit = if (reducedMotion) fadeOut(tween(0))
            else slideOutVertically(tween(barExitDuration)) { it } + fadeOut(tween(barExitDuration)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val activeDoc = readyDoc ?: return@AnimatedVisibility
            val activeMode = pdfHighlightMode ?: return@AnimatedVisibility
            PdfHighlightToolbar(
                capability = activeDoc.selectionCapability,
                mode = activeMode,
                activeColor = pdfActiveColor,
                draft = pdfDraftHighlight,
                pageBackground = pageBackground,
                pageInk = pageInk,
                pageMutedInk = pageMutedInk,
                isDarkTone = isDarkTone,
                onSelectMode = { next ->
                    pdfHighlightMode = next
                    pdfDraftHighlight = null
                },
                onSelectColor = { color ->
                    pdfActiveColor = color
                },
                onSaveDraft = {
                    val activeDocId = docId ?: return@PdfHighlightToolbar
                    val draft = pdfDraftHighlight ?: return@PdfHighlightToolbar
                    onAddPdfHighlight(
                        activeDocId,
                        draft.pageIndex,
                        draft.rects,
                        pdfActiveColor,
                        draft.selectedText,
                        ""
                    )
                    pdfDraftHighlight = null
                },
                onAnnotateDraft = {
                    pdfPendingAnnotationDraft = pdfDraftHighlight
                },
                onClearDraft = {
                    pdfDraftHighlight = null
                },
                onExit = {
                    pdfDraftHighlight = null
                    pdfHighlightMode = null
                }
            )
        }

        // Minimal tap-revealed bottom navigation bar for loaded PDFs
        AnimatedVisibility(
            visible = controlsVisible && readyDoc != null && totalPages > 0 && pdfHighlightMode == null,
            enter = if (reducedMotion) fadeIn(tween(0))
            else slideInVertically(tween(barEnterDuration, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(barEnterDuration)),
            exit = if (reducedMotion) fadeOut(tween(0))
            else slideOutVertically(tween(barExitDuration)) { it } + fadeOut(tween(barExitDuration)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 34.dp),
                shape = RoundedCornerShape(22.dp),
                color = pageBackground.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, pageInk.copy(alpha = 0.12f)),
                shadowElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                val target = ReaderNavigationMath.zeroBasedToOneBased(
                                    ReaderNavigationMath.previousPageIndex(currentPage - 1, totalPages),
                                    totalPages
                                )
                                readerHandle?.goToPage(target, instant = false)
                            },
                            enabled = currentPage > 1
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                contentDescription = "Previous page",
                                tint = if (currentPage > 1) pageInk else pageMutedInk.copy(alpha = 0.35f)
                            )
                        }

                        if (totalPages > 1) {
                            Slider(
                                value = (scrubbingPage ?: currentPage).toFloat().coerceIn(1f, totalPages.toFloat()),
                                onValueChange = { value ->
                                    scrubbingPage = value.roundToInt().coerceIn(1, totalPages)
                                },
                                onValueChangeFinished = {
                                    val target = scrubbingPage ?: currentPage
                                    scrubbingPage = null
                                    currentPage = target
                                    readerHandle?.goToPage(target, instant = true)
                                },
                                valueRange = 1f..totalPages.toFloat(),
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = pageInk.copy(alpha = 0.14f)
                                )
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        IconButton(
                            onClick = {
                                val target = ReaderNavigationMath.zeroBasedToOneBased(
                                    ReaderNavigationMath.nextPageIndex(currentPage - 1, totalPages),
                                    totalPages
                                )
                                readerHandle?.goToPage(target, instant = false)
                            },
                            enabled = currentPage < totalPages
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = "Next page",
                                tint = if (currentPage < totalPages) pageInk else pageMutedInk.copy(alpha = 0.35f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = org.solipage.app.data.reader.PageTurnPolicy.formatBadgeLabel(
                                scrollMode = preferences.readerScrollMode,
                                requested = transitionResolution.requested,
                                effective = transitionResolution.effective,
                                isFallback = transitionResolution.isFallback,
                                reducedMotion = reducedMotion
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = pageMutedInk
                        )

                        val shownPage = scrubbingPage ?: currentPage
                        Text(
                            text = "Page $shownPage of $totalPages",
                            style = MaterialTheme.typography.labelMedium,
                            color = pageInk,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = totalPages > 1) { jumpDialogOpen = true }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }

    if (jumpDialogOpen && totalPages > 1) {
        PageJumpDialog(
            currentPage = currentPage,
            totalPages = totalPages,
            onDismiss = { jumpDialogOpen = false },
            onJump = { page ->
                readerHandle?.goToPage(page, instant = true)
                jumpDialogOpen = false
            }
        )
    }

    if (settingsOpen) {
        ReaderSettingsSheet(
            preferences = preferences,
            isPdf = isPdf,
            isZoomed = currentZoom > 1.05f,
            onResetZoom = {
                readerHandle?.resetZoom()
                settingsOpen = false
            },
            onSelectScrollMode = onSelectScrollMode,
            onSelectPdfAppearanceTheme = onSelectPdfAppearanceTheme,
            onSelectPageTransition = onSelectPageTransition,
            onSelectPageTurnDuration = onSelectPageTurnDuration,
            onSelectSurfaceTone = onSelectSurfaceTone,
            onToggleShowPageNumber = onToggleShowPageNumber,
            onToggleShowClock = onToggleShowClock,
            onToggleShowBattery = onToggleShowBattery,
            onSelectOrientation = onSelectOrientation,
            onToggleVolumeKeyNavigation = onToggleVolumeKeyNavigation,
            onToggleAutoHideControls = onToggleAutoHideControls,
            onApplyPreset = { preset -> onApplyPreset(preset, isPdf) },
            onToggleKeepScreenOn = onToggleKeepScreenOn,
            onDismiss = { settingsOpen = false }
        )
    }

    ReaderOverlaySheets(
        docId = docId,
        bookTitle = document?.title ?: "Contents",
        isEpubReady = readyEpub != null,
        pageBackground = pageBackground,
        pageInk = pageInk,
        pageMutedInk = pageMutedInk,
        isDarkTone = isDarkTone,
        epubActiveColor = epubActiveColor,
        pendingEpubDraft = pendingHighlightDraft,
        editingEpubHighlight = editingHighlight,
        onSaveNewEpubHighlight = { targetDocId, locatorJson, color, selectedText, annotation ->
            epubActiveColor = color
            onAddEpubHighlight(targetDocId, locatorJson, color, selectedText, annotation)
            epubSelectionHandle?.clearSelection()
            pendingHighlightDraft = null
        },
        onDismissPendingEpubDraft = { pendingHighlightDraft = null },
        onDismissEditingEpubHighlight = { editingHighlight = null },
        pdfActiveColor = pdfActiveColor,
        pendingPdfDraft = pdfPendingAnnotationDraft,
        editingPdfHighlight = pdfEditingHighlight,
        onSaveNewPdfHighlight = { targetDocId, pageIndex, rects, color, selectedText, annotation ->
            onAddPdfHighlight(targetDocId, pageIndex, rects, color, selectedText, annotation)
            pdfDraftHighlight = null
            pdfPendingAnnotationDraft = null
        },
        onDismissPendingPdfDraft = { pdfPendingAnnotationDraft = null },
        onDismissEditingPdfHighlight = { pdfEditingHighlight = null },
        onUpdateHighlight = onUpdateHighlight,
        onDeleteHighlight = onDeleteHighlight,
        epubTypographyOpen = epubTypographyOpen,
        epubTypographySettings = preferences.epubTypography,
        onUpdateEpubTypography = onUpdateEpubTypography,
        onDismissTypography = { epubTypographyOpen = false },
        epubTocOpen = epubTocOpen,
        epubTocItems = epubTocItems,
        epubCurrentHref = epubCurrentHref,
        currentTocIndex = currentTocIndex,
        epubPreJumpLocatorJson = epubPreJumpLocatorJson,
        onJumpToTocItem = jumpToEpubTocItem,
        onReturnToLocator = { json ->
            val prevLocator = EpubProgressValidator.parseLocatorOrNull(json)
            if (prevLocator != null) {
                epubHandle?.goToLocator(prevLocator)
            }
            epubPreJumpLocatorJson = null
            epubTocOpen = false
        },
        onDismissToc = { epubTocOpen = false },
        highlightsSheetOpen = highlightsSheetOpen,
        bookHighlights = if (readyDoc != null) pdfHighlights else epubHighlights,
        onJumpToHighlight = { item ->
            highlightsSheetOpen = false
            controlsVisible = false
            pendingNavHighlightId = item.id
            pendingNavHighlightToken += 1
        },
        onEditHighlightFromList = { item ->
            highlightsSheetOpen = false
            if (readyDoc != null) {
                pdfEditingHighlight = item
            } else {
                editingHighlight = item
            }
        },
        onDismissHighlightsSheet = { highlightsSheetOpen = false }
    )
}

@Composable
private fun NonPdfCanvas(
    document: DocumentItem?,
    preferences: UserPreferences,
    hasPersistedPermission: Boolean,
    pageInk: Color,
    pageMutedInk: Color,
    onToggleControls: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(interactionSource = interaction, indication = null, onClick = onToggleControls)
            .padding(horizontal = 32.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (document == null) {
            Text(
                text = "Document not found",
                style = MaterialTheme.typography.headlineSmall,
                color = pageInk
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Tap the screen to show controls and return to your library.",
                style = MaterialTheme.typography.bodyMedium,
                color = pageMutedInk,
                textAlign = TextAlign.Center
            )
        } else {
            Text(
                text = document.format.label,
                style = MaterialTheme.typography.labelMedium,
                color = pageMutedInk
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = document.title,
                style = MaterialTheme.typography.displaySmall.copy(fontFamily = SolipageSerif),
                color = pageInk,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(1.dp)
                    .background(pageMutedInk.copy(alpha = 0.4f))
            )
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "${document.format.label} engine scheduled for a later milestone",
                style = MaterialTheme.typography.titleSmall,
                color = pageInk.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Native PDF rendering is now active. Support for ${document.format.label} documents will be integrated in an upcoming milestone.",
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SolipageSerif),
                color = pageMutedInk,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(28.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = pageInk.copy(alpha = 0.045f),
                border = BorderStroke(1.dp, pageInk.copy(alpha = 0.10f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetaLine("File", document.fileName, pageInk, pageMutedInk)
                    MetaLine("Size", document.readableSize, pageInk, pageMutedInk)
                    MetaLine(
                        "Access",
                        if (hasPersistedPermission) "Persisted SAF permission" else "Session URI access",
                        pageInk,
                        pageMutedInk
                    )
                    MetaLine(
                        "Transition",
                        preferences.pageTransitionStyle.label,
                        pageInk,
                        pageMutedInk
                    )
                    document.lastOpenedAtMillis?.let { opened ->
                        MetaLine(
                            "Opened",
                            SimpleDateFormat("d MMM · HH:mm", Locale.getDefault()).format(Date(opened)),
                            pageInk,
                            pageMutedInk
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PageJumpDialog(
    currentPage: Int,
    totalPages: Int,
    onDismiss: () -> Unit,
    onJump: (Int) -> Unit
) {
    val ext = SolipageTheme.colors
    var input by remember { mutableStateOf(currentPage.toString()) }
    val validPage = ReaderNavigationMath.parsePageJumpInput(input, totalPages)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Jump to page",
                style = MaterialTheme.typography.headlineSmall,
                color = ext.inkPrimary
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = input,
                    onValueChange = { raw ->
                        if (raw.all { it.isDigit() } && raw.length <= 6) {
                            input = raw
                        }
                    },
                    label = { Text("Page (1–$totalPages)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = input.isNotBlank() && validPage == null,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = ext.hairline
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { validPage?.let(onJump) },
                enabled = validPage != null,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Go")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ext.inkSecondary)
            }
        }
    )
}

@Composable
private fun MetaLine(
    label: String,
    value: String,
    ink: Color,
    mutedInk: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = mutedInk,
            modifier = Modifier.padding(end = 16.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = ink,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderSettingsSheet(
    preferences: UserPreferences,
    isPdf: Boolean,
    isZoomed: Boolean,
    onResetZoom: () -> Unit,
    onSelectScrollMode: (ReaderScrollMode) -> Unit,
    onSelectPdfAppearanceTheme: (PdfAppearanceTheme) -> Unit,
    onSelectPageTransition: (PageTransitionStyle) -> Unit,
    onSelectPageTurnDuration: (PageTurnDuration) -> Unit,
    onSelectSurfaceTone: (ReaderSurfaceTone) -> Unit,
    onToggleShowPageNumber: (Boolean) -> Unit,
    onToggleShowClock: (Boolean) -> Unit,
    onToggleShowBattery: (Boolean) -> Unit,
    onSelectOrientation: (ReaderOrientation) -> Unit,
    onToggleVolumeKeyNavigation: (Boolean) -> Unit,
    onToggleAutoHideControls: (Boolean) -> Unit,
    onApplyPreset: (ReadingPreset) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = SolipageTheme.colors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = "Reading settings",
                style = MaterialTheme.typography.headlineMedium,
                color = ext.inkPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Stored locally on your device",
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkSecondary
            )

            // Four built-in format-scoped reading presets
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = if (isPdf) "PDF PRESETS" else "EPUB PRESETS",
                style = MaterialTheme.typography.labelSmall,
                color = ext.inkTertiary
            )
            Spacer(modifier = Modifier.height(8.dp))
            val activePreset = ReadingPresets.matchingPreset(preferences, isPdf)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReadingPreset.entries.forEach { preset ->
                    val selected = activePreset == preset
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onApplyPreset(preset) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else ext.hairlineSubtle
                        )
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.primary else ext.inkSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            maxLines = 1
                        )
                    }
                }
            }
            if (activePreset != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = activePreset.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkSecondary
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "NAVIGATION MODE",
                style = MaterialTheme.typography.labelSmall,
                color = ext.inkTertiary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReaderScrollMode.entries.forEach { mode ->
                    val selected = preferences.readerScrollMode == mode
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectScrollMode(mode) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else ext.hairlineSubtle
                        )
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.primary else ext.inkSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
            }

            if (isPdf && isZoomed) {
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(onClick = onResetZoom) {
                    Icon(
                        imageVector = Icons.Outlined.FitScreen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reset zoom to fit width")
                }
            }

            if (isPdf) {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "PDF APPEARANCE",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkTertiary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PdfAppearanceTheme.entries.forEach { theme ->
                        val selected = preferences.pdfAppearanceTheme == theme
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectPdfAppearanceTheme(theme) },
                            shape = RoundedCornerShape(14.dp),
                            color = Color(theme.pageBackgroundHex),
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else ext.hairline
                            )
                        ) {
                            Text(
                                text = when (theme) {
                                    PdfAppearanceTheme.ORIGINAL -> "Original"
                                    PdfAppearanceTheme.WARM_PAPER -> "Warm"
                                    PdfAppearanceTheme.DARK_READING -> "Dark"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (theme == PdfAppearanceTheme.DARK_READING) Color(0xFFE9E1D2)
                                else Color(0xFF241F19),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = preferences.pdfAppearanceTheme.description +
                        if (preferences.pdfAppearanceTheme != PdfAppearanceTheme.ORIGINAL) {
                            ". Scanned pages or photos may differ slightly."
                        } else {
                            "."
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkSecondary
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "DESK TONE",
                style = MaterialTheme.typography.labelSmall,
                color = ext.inkTertiary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReaderSurfaceTone.entries.forEach { tone ->
                    val selected = preferences.readerSurfaceTone == tone
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectSurfaceTone(tone) },
                        shape = RoundedCornerShape(14.dp),
                        color = Color(tone.backgroundHex),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else ext.hairline
                        )
                    ) {
                        Text(
                            text = tone.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(tone.inkHex),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "PAGE TRANSITION",
                style = MaterialTheme.typography.labelSmall,
                color = ext.inkTertiary
            )
            if (SolipageTheme.isReducedMotion) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Reduced motion is active — transitions currently jump instantly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkSecondary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            PageTransitionStyle.entries.forEach { style ->
                val selected = preferences.pageTransitionStyle == style
                val detail = when (style) {
                    PageTransitionStyle.INSTANT -> "Jumps immediately without motion"
                    PageTransitionStyle.SLIDE -> "Smooth horizontal sheet glide"
                    PageTransitionStyle.PAGE_CURL -> if (isPdf) {
                        "Cylindrical paper curl on drag and page buttons"
                    } else {
                        "Cylindrical curl on page buttons; WebView swipes use Slide"
                    }
                    PageTransitionStyle.FLIP_3D -> if (isPdf) {
                        "Perspective 3D leaf rotation on drag and page buttons"
                    } else {
                        "3D leaf flip on page buttons; WebView swipes use Slide"
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectPageTransition(style) }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (selected) Icons.Outlined.RadioButtonChecked
                        else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else ext.inkTertiary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = style.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = ext.inkPrimary
                        )
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkSecondary
                        )
                    }
                }
            }

            if (preferences.pageTransitionStyle != PageTransitionStyle.INSTANT && !SolipageTheme.isReducedMotion) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "TURN SPEED",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkTertiary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PageTurnDuration.entries.forEach { option ->
                        val selected = preferences.pageTurnDuration == option
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectPageTurnDuration(option) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else ext.hairlineSubtle
                            )
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary else ext.inkSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = ext.hairlineSubtle)
            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "ORIENTATION",
                style = MaterialTheme.typography.labelSmall,
                color = ext.inkTertiary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReaderOrientation.entries.forEach { orientation ->
                    val selected = preferences.readerOrientation == orientation
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectOrientation(orientation) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else ext.hairlineSubtle
                        )
                    ) {
                        Text(
                            text = orientation.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.primary else ext.inkSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = ext.hairlineSubtle)
            Spacer(modifier = Modifier.height(12.dp))

            SettingSwitchRow(
                title = "Volume-button navigation",
                subtitle = "Use volume keys to turn pages while reading",
                checked = preferences.volumeKeyNavigation,
                onCheckedChange = onToggleVolumeKeyNavigation
            )
            Spacer(modifier = Modifier.height(10.dp))
            SettingSwitchRow(
                title = "Auto-hide controls",
                subtitle = "Fade toolbars away after 4 seconds of inactivity",
                checked = preferences.autoHideReaderControls,
                onCheckedChange = onToggleAutoHideControls
            )
            Spacer(modifier = Modifier.height(10.dp))
            SettingSwitchRow(
                title = "Show page / progress",
                subtitle = "Subtle footer indicator while reading",
                checked = preferences.showReaderPageNumber,
                onCheckedChange = onToggleShowPageNumber
            )
            Spacer(modifier = Modifier.height(10.dp))
            SettingSwitchRow(
                title = "Show clock",
                subtitle = "Quiet time indicator at the bottom edge",
                checked = preferences.showReaderClock,
                onCheckedChange = onToggleShowClock
            )
            Spacer(modifier = Modifier.height(10.dp))
            SettingSwitchRow(
                title = "Show battery",
                subtitle = "Quiet battery level at the bottom edge",
                checked = preferences.showReaderBattery,
                onCheckedChange = onToggleShowBattery
            )
            Spacer(modifier = Modifier.height(10.dp))
            SettingSwitchRow(
                title = "Keep screen awake",
                subtitle = "Prevent dimming while reading long chapters",
                checked = preferences.keepScreenOnWhileReading,
                onCheckedChange = onToggleKeepScreenOn
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val ext = SolipageTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = ext.inkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}
