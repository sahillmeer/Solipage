package org.solipage.app.ui.screens.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WifiOff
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.commitNow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.readium.r2.navigator.DecorableNavigator
import org.readium.r2.navigator.Decoration
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.preferences.Color as ReadiumColor
import org.readium.r2.navigator.preferences.FontFamily as ReadiumFontFamily
import org.readium.r2.navigator.preferences.TextAlign as ReadiumTextAlign
import org.readium.r2.navigator.preferences.Theme as ReadiumTheme
import org.readium.r2.navigator.util.BaseActionModeCallback
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.AbsoluteUrl
import org.solipage.app.data.epub.EpubDecorationSyncTracker
import org.solipage.app.data.epub.EpubFontOption
import org.solipage.app.data.epub.EpubFragmentLifecyclePolicy
import org.solipage.app.data.epub.EpubHighlightDraft
import org.solipage.app.data.epub.EpubHighlightSupport
import org.solipage.app.data.epub.EpubOpenError
import org.solipage.app.data.epub.EpubPreferenceMapper
import org.solipage.app.data.epub.EpubProgressValidator
import org.solipage.app.data.epub.EpubTextAlignOption
import org.solipage.app.data.epub.EpubTocItem
import org.solipage.app.data.epub.EpubTocNavigator
import org.solipage.app.data.epub.EpubTocSourceNode
import org.solipage.app.data.epub.EpubTypographySettings
import org.solipage.app.data.pdf.EffectivePageTransition
import org.solipage.app.data.pdf.ReaderScrollMode
import org.solipage.app.data.reader.PageTurnCoordinator
import org.solipage.app.data.reader.PageTurnDirection
import org.solipage.app.data.reader.PageTurnDuration
import org.solipage.app.data.reader.PageTurnFormat
import org.solipage.app.data.reader.PageTurnMath
import org.solipage.app.data.reader.PageTurnPolicy
import org.solipage.app.domain.HighlightItem
import org.solipage.app.domain.PageTransitionStyle
import org.solipage.app.domain.ReaderSurfaceTone
import org.solipage.app.ui.theme.SolipageSerif

private const val MENU_ID_COPY = 1001

class EpubReaderHandle(
    private val onPrevious: () -> Unit,
    private val onNext: () -> Unit,
    private val onGoToLink: (Link) -> Unit = {},
    private val onGoToLocator: (Locator) -> Unit = {}
) {
    fun goBackward() = onPrevious()
    fun goForward() = onNext()
    fun goToLink(link: Link) = onGoToLink(link)
    fun goToLocator(locator: Locator) = onGoToLocator(locator)
}

class EpubSelectionHandle(
    private val onCaptureDraft: suspend () -> EpubHighlightDraft?,
    private val onClearSelection: () -> Unit
) {
    suspend fun captureDraft(): EpubHighlightDraft? = onCaptureDraft()
    fun clearSelection() = onClearSelection()
}

@Composable
fun EpubLoadingState(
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
            text = "Opening EPUB locally…",
            style = MaterialTheme.typography.bodySmall,
            color = pageMutedInk
        )
    }
}

@Composable
fun EpubErrorState(
    error: EpubOpenError,
    pageInk: Color,
    pageMutedInk: Color,
    onBack: () -> Unit,
    onRetry: () -> Unit
) {
    val icon = when (error) {
        is EpubOpenError.DrmProtected -> Icons.Outlined.Lock
        is EpubOpenError.NetworkDisabled -> Icons.Outlined.WifiOff
        is EpubOpenError.FileNotFound, is EpubOpenError.UnsupportedFormat -> Icons.Outlined.Description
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

/**
 * Hosts Readium 3.1.2's [EpubNavigatorFragment] safely inside Compose.
 *
 * Lifecycle rules:
 * - Uses a single stable container ID and deterministic tag per [documentId] to avoid
 *   duplicate fragment creation across recompositions.
 * - Installs the temporary [EpubNavigatorFactory] FragmentFactory strictly around
 *   fragment instantiation, restoring the host FragmentManager's previous factory in `finally`.
 * - Removes the fragment cleanly on dispose (handling post-saveState safely).
 * - Uses [OfflineHttpClient]-backed publications only and ignores external HTTP links.
 */
@OptIn(ExperimentalReadiumApi::class)
@Composable
fun EpubDocumentViewer(
    documentId: Long,
    publication: Publication,
    initialLocator: Locator?,
    highlights: List<HighlightItem>,
    scrollMode: ReaderScrollMode,
    surfaceTone: ReaderSurfaceTone,
    reducedMotion: Boolean,
    onLocatorChanged: (locatorJson: String, progression: Float?, chapterTitle: String?) -> Unit,
    onToggleControls: () -> Unit,
    onHandleReady: (EpubReaderHandle) -> Unit,
    onSelectionStateChanged: (isSelecting: Boolean) -> Unit,
    onSelectionHandleReady: (EpubSelectionHandle) -> Unit,
    onHighlightTapped: (HighlightItem) -> Unit,
    targetHighlightId: Long? = null,
    targetHighlightToken: Int = 0,
    onTargetHighlightHandled: () -> Unit = {},
    epubTypography: EpubTypographySettings = EpubTypographySettings(),
    onTocReady: (items: List<EpubTocItem>, links: List<Link>) -> Unit = { _, _ -> },
    onCurrentHrefChanged: (String) -> Unit = {},
    pageTransitionStyle: PageTransitionStyle = PageTransitionStyle.SLIDE,
    pageTurnDuration: PageTurnDuration = PageTurnDuration.NORMAL
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val fragmentManager = activity?.supportFragmentManager
    val coroutineScope = rememberCoroutineScope()

    if (fragmentManager == null) {
        EpubErrorState(
            error = EpubOpenError.Unknown("EPUB viewer requires a FragmentActivity host."),
            pageInk = Color(surfaceTone.inkHex),
            pageMutedInk = Color(surfaceTone.mutedInkHex),
            onBack = {},
            onRetry = {}
        )
        return
    }

    val currentOnToggleControls by rememberUpdatedState(onToggleControls)
    val currentOnLocatorChanged by rememberUpdatedState(onLocatorChanged)
    val currentReducedMotion by rememberUpdatedState(reducedMotion)
    val currentHighlights by rememberUpdatedState(highlights)
    val currentOnSelectionStateChanged by rememberUpdatedState(onSelectionStateChanged)
    val currentOnHighlightTapped by rememberUpdatedState(onHighlightTapped)
    val currentOnTargetHighlightHandled by rememberUpdatedState(onTargetHighlightHandled)
    val currentOnCurrentHrefChanged by rememberUpdatedState(onCurrentHrefChanged)
    val currentPageTransitionStyle by rememberUpdatedState(pageTransitionStyle)
    val currentPageTurnDuration by rememberUpdatedState(pageTurnDuration)
    val currentScrollMode by rememberUpdatedState(scrollMode)
    val isDarkSurface = surfaceTone == ReaderSurfaceTone.SLATE
    var activeTargetHighlightId by remember(documentId, publication) { mutableStateOf<Long?>(null) }

    val turnCoordinator = remember(documentId, publication) { PageTurnCoordinator() }
    val turnAnim = remember(documentId, publication) { Animatable(0f) }
    var turnSnapshot by remember(documentId, publication) { mutableStateOf<Bitmap?>(null) }
    var turnDirection by remember { mutableStateOf(PageTurnDirection.FORWARD) }
    var turnEffect by remember { mutableStateOf<EffectivePageTransition?>(null) }
    var activeTurnJob by remember(documentId, publication) { mutableStateOf<Job?>(null) }
    var activeTurnGeneration by remember(documentId, publication) { mutableStateOf(0L) }

    val containerId = remember(documentId, publication) { View.generateViewId() }
    val fragmentTag = remember(documentId) { EpubFragmentLifecyclePolicy.tagForDocument(documentId) }
    val initialPrefs = remember(publication) { buildReadiumPreferences(surfaceTone, scrollMode, epubTypography) }

    // Flatten EPUB table of contents once per publication (with readingOrder fallback)
    LaunchedEffect(publication) {
        val flattenedLinks = ArrayList<Link>()
        fun collectLinks(links: List<Link>) {
            for (link in links) {
                flattenedLinks.add(link)
                if (link.children.isNotEmpty()) collectLinks(link.children)
            }
        }
        val sourceLinks = if (publication.tableOfContents.isNotEmpty()) {
            publication.tableOfContents
        } else {
            publication.readingOrder
        }
        collectLinks(sourceLinks)
        fun toSourceNodes(links: List<Link>): List<EpubTocSourceNode> = links.map { link ->
            EpubTocSourceNode(
                title = link.title,
                href = link.href.toString(),
                children = toSourceNodes(link.children)
            )
        }
        val tocItems = EpubTocNavigator.flatten(
            tocNodes = toSourceNodes(publication.tableOfContents),
            readingOrderFallback = toSourceNodes(publication.readingOrder)
        )
        onTocReady(tocItems, flattenedLinks)
    }

    var attachedFragment by remember(documentId, publication) {
        mutableStateOf<EpubNavigatorFragment?>(null)
    }
    val currentAttachedFragment by rememberUpdatedState(attachedFragment)

    // Scoped per fragment instance so recreated fragments always re-apply saved highlights
    val decorationSyncTracker = remember(attachedFragment) { EpubDecorationSyncTracker() }

    val navigatorListener = remember(documentId, publication) {
        object : EpubNavigatorFragment.Listener {
            override fun onExternalLinkActivated(url: AbsoluteUrl) {
                // Offline-first commitment: never open external remote URLs automatically.
            }
        }
    }

    val tapListener = remember(documentId, publication) {
        object : InputListener {
            override fun onTap(event: TapEvent): Boolean {
                currentOnToggleControls()
                return true
            }
        }
    }

    val decorationListener = remember(documentId, publication) {
        object : DecorableNavigator.Listener {
            override fun onDecorationActivated(event: DecorableNavigator.OnActivatedEvent): Boolean {
                if (event.group != EpubHighlightSupport.HIGHLIGHT_GROUP) return false
                val highlightId = EpubHighlightSupport.parseHighlightId(event.decoration.id)
                    ?: return false
                val item = currentHighlights.find { it.id == highlightId } ?: return false
                currentOnHighlightTapped(item)
                return true
            }
        }
    }

    // Minimal selection ActionMode callback keeping Android selection handles alive
    // while surfacing Solipage's compact highlight toolbar at the bottom of the screen.
    val selectionActionModeCallback = remember(documentId, publication) {
        object : BaseActionModeCallback() {
            private var activeMode: ActionMode? = null

            override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
                activeMode = mode
                menu?.clear()
                menu?.add(Menu.NONE, MENU_ID_COPY, Menu.NONE, "Copy")
                currentOnSelectionStateChanged(true)
                return true
            }

            override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
                if (item.itemId == MENU_ID_COPY) {
                    val fragment = currentAttachedFragment ?: return true
                    coroutineScope.launch {
                        val text = runCatching { fragment.currentSelection()?.locator?.text?.highlight }
                            .getOrNull()
                            ?.takeIf { it.isNotBlank() }
                        if (text != null) {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText("Solipage excerpt", text))
                        }
                        runCatching { fragment.clearSelection() }
                    }
                    return true
                }
                return false
            }

            override fun onDestroyActionMode(mode: ActionMode) {
                if (activeMode === mode) {
                    activeMode = null
                    currentOnSelectionStateChanged(false)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                FragmentContainerView(ctx).apply {
                    id = containerId
                }
            },
            update = { container ->
                if (attachedFragment == null && !fragmentManager.isStateSaved) {
                    val existing = fragmentManager.findFragmentByTag(fragmentTag) as? EpubNavigatorFragment
                    if (existing != null && existing.id == container.id) {
                        attachedFragment = existing
                    } else {
                        if (existing != null) {
                            fragmentManager.commitNow { remove(existing) }
                        }
                        val navigatorFactory = EpubNavigatorFactory(publication)
                        val previousFactory = fragmentManager.fragmentFactory
                        try {
                            fragmentManager.fragmentFactory = navigatorFactory.createFragmentFactory(
                                initialLocator = initialLocator,
                                initialPreferences = initialPrefs,
                                listener = navigatorListener,
                                configuration = EpubNavigatorFragment.Configuration(
                                    shouldApplyInsetsPadding = true,
                                    selectionActionModeCallback = selectionActionModeCallback
                                )
                            )
                            val fragment = fragmentManager.fragmentFactory.instantiate(
                                container.context.classLoader,
                                EpubNavigatorFragment::class.java.name
                            ) as EpubNavigatorFragment

                            fragmentManager.commitNow {
                                replace(container.id, fragment, fragmentTag)
                            }
                            attachedFragment = fragment
                        } finally {
                            fragmentManager.fragmentFactory = previousFactory
                        }
                    }
                }
            }
        )

        val snap = turnSnapshot
        val activeTurnEff = turnEffect
        if (snap != null && activeTurnEff != null && !snap.isRecycled) {
            val eased = PageTurnMath.easeInOutCubic(turnAnim.value)
            when (activeTurnEff) {
                EffectivePageTransition.PAGE_CURL -> PageCurlOverlay(
                    bitmap = snap,
                    progress = eased,
                    direction = turnDirection,
                    backPaperColorInt = surfaceTone.backgroundHex.toInt(),
                    isDarkSurface = isDarkSurface
                )
                EffectivePageTransition.FLIP_3D -> Flip3DOverlay(
                    bitmap = snap,
                    progress = eased,
                    direction = turnDirection,
                    isDarkSurface = isDarkSurface
                )
                else -> Unit
            }
        }
    }

    // Register tap & decoration listeners, expose navigation and selection handles
    val activeFragment = attachedFragment
    DisposableEffect(activeFragment) {
        val supportsHighlights = activeFragment?.supportsDecorationStyle(Decoration.Style.Highlight::class) == true
        if (activeFragment != null) {
            activeFragment.addInputListener(tapListener)
            if (supportsHighlights) {
                activeFragment.addDecorationListener(
                    EpubHighlightSupport.HIGHLIGHT_GROUP,
                    decorationListener
                )
            }
            fun runEpubTurn(direction: PageTurnDirection) {
                val resolved = PageTurnPolicy.resolve(
                    style = currentPageTransitionStyle,
                    duration = currentPageTurnDuration,
                    scrollMode = currentScrollMode,
                    reducedMotion = currentReducedMotion,
                    format = PageTurnFormat.EPUB
                )
                val step = { animated: Boolean ->
                    if (direction == PageTurnDirection.FORWARD) {
                        activeFragment.goForward(animated = animated)
                    } else {
                        activeFragment.goBackward(animated = animated)
                    }
                }
                when (resolved.effective) {
                    EffectivePageTransition.INSTANT -> {
                        activeTurnJob?.cancel()
                        activeTurnJob = null
                        activeTurnGeneration++
                        turnSnapshot = null
                        turnEffect = null
                        turnCoordinator.cancel()
                        step(false)
                    }
                    EffectivePageTransition.SLIDE -> {
                        activeTurnJob?.cancel()
                        activeTurnJob = null
                        activeTurnGeneration++
                        turnSnapshot = null
                        turnEffect = null
                        turnCoordinator.cancel()
                        step(true)
                    }
                    EffectivePageTransition.PAGE_CURL,
                    EffectivePageTransition.FLIP_3D -> {
                        // Cancel any in-flight snapshot animation cleanly so consecutive taps never get dropped.
                        activeTurnJob?.cancel()
                        activeTurnJob = null
                        val gen = ++activeTurnGeneration
                        turnSnapshot = null
                        turnEffect = null
                        turnCoordinator.replaceStart(direction, 0, 0)

                        val captured = captureViewSnapshot(activeFragment.publicationView, maxDimensionPx = 1280)
                        if (captured == null) {
                            turnCoordinator.cancel()
                            step(true)
                            return
                        }
                        activeTurnJob = coroutineScope.launch {
                            try {
                                turnSnapshot = captured
                                turnDirection = direction
                                turnEffect = resolved.effective
                                turnAnim.snapTo(0f)
                                val moved = step(false)
                                if (!moved) {
                                    return@launch
                                }
                                // Allow one frame for Readium's WebView to present the target page underneath
                                withFrameNanos { }
                                turnAnim.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(
                                        durationMillis = resolved.durationMs.coerceIn(160, 900),
                                        easing = LinearEasing
                                    )
                                )
                            } finally {
                                if (activeTurnGeneration == gen) {
                                    turnSnapshot = null
                                    turnEffect = null
                                    activeTurnJob = null
                                    turnCoordinator.finish()
                                }
                            }
                        }
                    }
                }
            }
            onHandleReady(
                EpubReaderHandle(
                    onPrevious = { runEpubTurn(PageTurnDirection.BACKWARD) },
                    onNext = { runEpubTurn(PageTurnDirection.FORWARD) },
                    onGoToLink = { link ->
                        activeFragment.go(link, animated = !currentReducedMotion)
                    },
                    onGoToLocator = { locator ->
                        activeFragment.go(locator, animated = !currentReducedMotion)
                    }
                )
            )
            onSelectionHandleReady(
                EpubSelectionHandle(
                    onCaptureDraft = {
                        val selection = runCatching { activeFragment.currentSelection() }.getOrNull()
                        val json = runCatching { selection?.locator?.toJSON()?.toString() }.getOrNull()
                        val text = selection?.locator?.text?.highlight
                        EpubHighlightSupport.validateDraft(json, text)
                    },
                    onClearSelection = {
                        runCatching { activeFragment.clearSelection() }
                    }
                )
            )
        }
        onDispose {
            activeTurnJob?.cancel()
            activeTurnJob = null
            activeTurnGeneration++
            turnSnapshot = null
            turnEffect = null
            turnCoordinator.cancel()
            activeFragment?.removeInputListener(tapListener)
            if (activeFragment != null && supportsHighlights) {
                activeFragment.removeDecorationListener(decorationListener)
            }
            currentOnSelectionStateChanged(false)
        }
    }

    // Restore and synchronize persistent highlight decorations only when visual state actually changes
    LaunchedEffect(activeFragment, highlights, isDarkSurface, activeTargetHighlightId) {
        val fragment = activeFragment ?: return@LaunchedEffect
        if (!fragment.supportsDecorationStyle(Decoration.Style.Highlight::class)) {
            return@LaunchedEffect
        }
        val specs = EpubHighlightSupport.buildDecorationSpecs(
            documentId = documentId,
            highlights = highlights,
            isDarkSurface = isDarkSurface,
            activeHighlightId = activeTargetHighlightId
        )
        if (!decorationSyncTracker.shouldApply(specs)) {
            return@LaunchedEffect
        }
        val decorations = specs.mapNotNull { spec ->
            val locator = EpubProgressValidator.parseLocatorOrNull(spec.locatorJson) ?: return@mapNotNull null
            Decoration(
                id = spec.id,
                locator = locator,
                style = Decoration.Style.Highlight(
                    tint = spec.tintColorInt,
                    isActive = spec.isActive
                )
            )
        }
        fragment.applyDecorations(decorations, EpubHighlightSupport.HIGHLIGHT_GROUP)
        decorationSyncTracker.markApplied(specs)
    }

    // Navigate to a pending cross-format highlight target only after fragment attachment and highlight load.
    // Skips redundant `fragment.go()` when the fragment was already opened directly to that highlight's locator.
    val initialLocatorJsonKey = remember(documentId, publication) {
        runCatching { initialLocator?.toJSON()?.toString()?.trim() }.getOrNull()
    }
    var lastHandledJumpKey by remember(activeFragment) { mutableStateOf<String?>(null) }
    LaunchedEffect(activeFragment, targetHighlightId, targetHighlightToken, highlights) {
        val fragment = activeFragment ?: return@LaunchedEffect
        val targetId = targetHighlightId?.takeIf { it > 0L } ?: return@LaunchedEffect
        val jumpKey = "$targetId:$targetHighlightToken"
        if (jumpKey == lastHandledJumpKey) return@LaunchedEffect

        val target = highlights.find { it.id == targetId && it.documentId == documentId } ?: return@LaunchedEffect
        val locator = EpubProgressValidator.parseLocatorOrNull(target.locatorJson) ?: return@LaunchedEffect

        val isAlreadyAtInitial = lastHandledJumpKey == null &&
            initialLocatorJsonKey != null &&
            target.locatorJson?.trim() == initialLocatorJsonKey
        lastHandledJumpKey = jumpKey
        if (!isAlreadyAtInitial) {
            fragment.go(locator, animated = !currentReducedMotion)
        }
        activeTargetHighlightId = target.id
        currentOnTargetHighlightHandled()
        if (currentReducedMotion) {
            delay(1400L)
        } else {
            delay(450L)
            activeTargetHighlightId = null
            delay(250L)
            activeTargetHighlightId = target.id
            delay(750L)
        }
        if (activeTargetHighlightId == target.id) {
            activeTargetHighlightId = null
        }
    }

    LaunchedEffect(activeFragment) {
        val fragment = activeFragment ?: return@LaunchedEffect
        fragment.currentLocator.collect { locator ->
            val json = runCatching { locator.toJSON().toString() }.getOrNull() ?: return@collect
            val rawProgression = locator.locations.totalProgression?.toFloat()
            val validProgression = EpubProgressValidator.sanitizeProgression(rawProgression)
            val title = locator.title?.takeIf { it.isNotBlank() }
            currentOnCurrentHrefChanged(locator.href.toString())
            currentOnLocatorChanged(json, validProgression, title)
        }
    }

    // Apply live Solipage theme, scroll-mode, and typography updates without recreating the fragment
    LaunchedEffect(activeFragment, surfaceTone, scrollMode, epubTypography) {
        val fragment = activeFragment ?: return@LaunchedEffect
        fragment.submitPreferences(buildReadiumPreferences(surfaceTone, scrollMode, epubTypography))
    }

    // Deterministic fragment removal on dispose (prevents leaked WebViews & stale fragments)
    DisposableEffect(fragmentManager, fragmentTag) {
        onDispose {
            val existing = fragmentManager.findFragmentByTag(fragmentTag)
            if (existing != null) {
                if (!fragmentManager.isStateSaved) {
                    runCatching { fragmentManager.commitNow { remove(existing) } }
                } else {
                    runCatching {
                        fragmentManager.beginTransaction()
                            .remove(existing)
                            .commitAllowingStateLoss()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalReadiumApi::class)
private fun buildReadiumPreferences(
    surfaceTone: ReaderSurfaceTone,
    scrollMode: ReaderScrollMode,
    typography: EpubTypographySettings
): EpubPreferences {
    val spec = EpubPreferenceMapper.mapToSpec(surfaceTone, scrollMode)
    val clean = typography.sanitized()
    val theme = when (surfaceTone) {
        ReaderSurfaceTone.PAPER -> ReadiumTheme.LIGHT
        ReaderSurfaceTone.SEPIA -> ReadiumTheme.SEPIA
        ReaderSurfaceTone.SLATE -> ReadiumTheme.DARK
    }

    val readiumFont = if (clean.publisherStyles) null else when (clean.fontOption) {
        EpubFontOption.PUBLISHER -> null
        EpubFontOption.SERIF -> ReadiumFontFamily.SERIF
        EpubFontOption.SANS_SERIF -> ReadiumFontFamily.SANS_SERIF
        EpubFontOption.DUOSPACE -> ReadiumFontFamily.IA_WRITER_DUOSPACE
        EpubFontOption.ACCESSIBLE_DFA -> ReadiumFontFamily.ACCESSIBLE_DFA
        EpubFontOption.OPEN_DYSLEXIC -> ReadiumFontFamily.OPEN_DYSLEXIC
    }
    val readiumAlign = if (clean.publisherStyles) null else when (clean.textAlign) {
        EpubTextAlignOption.DEFAULT -> null
        EpubTextAlignOption.START -> ReadiumTextAlign.START
        EpubTextAlignOption.JUSTIFY -> ReadiumTextAlign.JUSTIFY
    }

    return EpubPreferences(
        theme = theme,
        backgroundColor = ReadiumColor(spec.backgroundColorInt),
        textColor = ReadiumColor(spec.textColorInt),
        scroll = spec.scroll,
        publisherStyles = clean.publisherStyles,
        fontSize = clean.fontSizeScale,
        pageMargins = clean.pageMargins,
        fontFamily = readiumFont,
        lineHeight = if (clean.publisherStyles) null else clean.lineHeight,
        paragraphSpacing = if (clean.publisherStyles) null else clean.paragraphSpacing,
        textAlign = readiumAlign
    )
}
