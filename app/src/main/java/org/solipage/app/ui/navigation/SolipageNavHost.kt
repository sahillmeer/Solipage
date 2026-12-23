package org.solipage.app.ui.navigation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import org.solipage.app.data.saf.DocumentImporter
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.HighlightItem
import org.solipage.app.ui.SolipageViewModel
import org.solipage.app.ui.components.FloatingGlassDock
import org.solipage.app.ui.components.SolipageSettingsSheet
import org.solipage.app.ui.screens.activity.ActivityScreen
import org.solipage.app.ui.screens.collections.CollectionsScreen
import org.solipage.app.ui.screens.home.HomeScreen
import org.solipage.app.ui.screens.library.LibraryScreen
import org.solipage.app.ui.screens.notes.NotesScreen
import org.solipage.app.ui.screens.reader.ReaderScreen
import org.solipage.app.ui.screens.splash.BrandEntrance
import org.solipage.app.ui.theme.SolipageTheme

private val DockDestinations: List<SolipageDestination> = SolipageDestination.entries

@Composable
fun SolipageRoot(
    viewModel: SolipageViewModel,
    systemReducedMotion: Boolean
) {
    var showSplash by rememberSaveable { mutableStateOf(true) }

    if (showSplash) {
        BrandEntrance(onFinished = { showSplash = false })
    } else {
        SolipageAppShell(
            viewModel = viewModel,
            systemReducedMotion = systemReducedMotion
        )
    }
}

@Composable
private fun SolipageAppShell(
    viewModel: SolipageViewModel,
    systemReducedMotion: Boolean
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val currentDestination = SolipageDestination.fromRoute(currentRoute)
    val inReader = currentRoute == SolipageDestination.READER_ROUTE
    val reducedMotion = SolipageTheme.isReducedMotion

    var showSettingsSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val openDocumentsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.importDocuments(uris)
        }
    }

    val launchImport = remember(openDocumentsLauncher) {
        { openDocumentsLauncher.launch(DocumentImporter.supportedMimeTypes) }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Stable remembered navigation callbacks avoid unnecessary dock/screen recompositions
    // and guard against redundant re-navigation to the currently active tab.
    val navigateToTab = remember(navController) {
        { dest: SolipageDestination ->
            val current = navController.currentDestination?.route
            if (current != dest.route) {
                navController.navigate(dest.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

    val openDocument = remember(navController, viewModel) {
        { docId: Long ->
            viewModel.onDocumentOpened(docId)
            navController.navigate(SolipageDestination.readerRoute(docId))
        }
    }

    val openHighlight = remember(navController, viewModel) {
        { highlight: HighlightItem ->
            val target = viewModel.resolveHighlightNavigationTarget(highlight)
            if (target != null) {
                viewModel.onDocumentOpened(target.documentId)
                navController.navigate(SolipageDestination.readerRoute(target.documentId, target.highlightId))
            }
        }
    }

    val openLibrary = remember(navigateToTab) { { navigateToTab(SolipageDestination.LIBRARY) } }
    val openCollections = remember(navigateToTab) { { navigateToTab(SolipageDestination.COLLECTIONS) } }
    val openNotes = remember(navigateToTab) { { navigateToTab(SolipageDestination.NOTES) } }
    val openSettings = remember { { showSettingsSheet = true } }
    val popBack = remember(navController) { { navController.popBackStack(); Unit } }

    // Asymmetric transition: brisk exit + smooth arrival keeps taps feeling immediate
    val enterDuration = if (reducedMotion) 0 else 140
    val exitDuration = if (reducedMotion) 0 else 90

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = if (inReader) 24.dp else 92.dp)
            )
        }
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            // Each destination collects ONLY the StateFlows it consumes so updates in one
            // screen (e.g. Library search or reading progress) never recompose the dock or shell.
            NavHost(
                navController = navController,
                startDestination = SolipageDestination.HOME.route,
                enterTransition = { fadeIn(tween(enterDuration, easing = FastOutSlowInEasing)) },
                exitTransition = { fadeOut(tween(exitDuration)) },
                popEnterTransition = { fadeIn(tween(enterDuration, easing = FastOutSlowInEasing)) },
                popExitTransition = { fadeOut(tween(exitDuration)) }
            ) {
                composable(SolipageDestination.HOME.route) {
                    val documents by viewModel.documents.collectAsStateWithLifecycle()
                    val collections by viewModel.collections.collectAsStateWithLifecycle()
                    val notes by viewModel.notes.collectAsStateWithLifecycle()
                    HomeScreen(
                        documents = documents,
                        collectionsCount = collections.size,
                        notesCount = notes.size,
                        onImportDocuments = launchImport,
                        onOpenDocument = openDocument,
                        onOpenLibrary = openLibrary,
                        onOpenCollections = openCollections,
                        onOpenNotes = openNotes,
                        onOpenSettings = openSettings
                    )
                }

                composable(SolipageDestination.LIBRARY.route) {
                    val documents by viewModel.documents.collectAsStateWithLifecycle()
                    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
                    val libraryQuery by viewModel.libraryQuery.collectAsStateWithLifecycle()
                    val libraryFormat by viewModel.libraryFormatFilter.collectAsStateWithLifecycle()
                    val librarySort by viewModel.librarySort.collectAsStateWithLifecycle()
                    LibraryScreen(
                        documents = documents,
                        query = libraryQuery,
                        formatFilter = libraryFormat,
                        sortOption = librarySort,
                        viewMode = preferences.libraryViewMode,
                        onQueryChange = viewModel::setLibraryQuery,
                        onFormatFilterChange = viewModel::setLibraryFormatFilter,
                        onSortChange = viewModel::setLibrarySort,
                        onViewModeChange = viewModel::setLibraryViewMode,
                        onImportDocuments = launchImport,
                        onOpenDocument = openDocument,
                        onRemoveDocument = viewModel::removeDocument
                    )
                }

                composable(SolipageDestination.COLLECTIONS.route) {
                    val collections by viewModel.collections.collectAsStateWithLifecycle()
                    val documents by viewModel.documents.collectAsStateWithLifecycle()
                    val collectionDocMap by viewModel.collectionDocumentMap.collectAsStateWithLifecycle()
                    CollectionsScreen(
                        collections = collections,
                        documents = documents,
                        collectionDocumentMap = collectionDocMap,
                        onCreateCollection = viewModel::createCollection,
                        onDeleteCollection = viewModel::deleteCollection,
                        onToggleDocumentInCollection = viewModel::toggleDocumentInCollection,
                        onOpenDocument = openDocument
                    )
                }

                composable(SolipageDestination.NOTES.route) {
                    val notes by viewModel.notes.collectAsStateWithLifecycle()
                    val highlights by viewModel.highlights.collectAsStateWithLifecycle()
                    val documents by viewModel.documents.collectAsStateWithLifecycle()
                    val notesQuery by viewModel.notesQuery.collectAsStateWithLifecycle()
                    val notesTab by viewModel.notesTab.collectAsStateWithLifecycle()
                    val highlightDocFilter by viewModel.highlightDocFilter.collectAsStateWithLifecycle()
                    val highlightColorFilter by viewModel.highlightColorFilter.collectAsStateWithLifecycle()
                    val highlightFormatFilter by viewModel.highlightFormatFilter.collectAsStateWithLifecycle()
                    NotesScreen(
                        notes = notes,
                        highlights = highlights,
                        documents = documents,
                        query = notesQuery,
                        activeTab = notesTab,
                        documentFilterId = highlightDocFilter,
                        colorFilter = highlightColorFilter,
                        formatFilter = highlightFormatFilter,
                        onQueryChange = viewModel::setNotesQuery,
                        onTabChange = viewModel::setNotesTab,
                        onDocumentFilterChange = viewModel::setHighlightDocFilter,
                        onColorFilterChange = viewModel::setHighlightColorFilter,
                        onFormatFilterChange = viewModel::setHighlightFormatFilter,
                        onClearFilters = viewModel::resetNotesAndHighlightFilters,
                        onAddNote = viewModel::addNote,
                        onDeleteNote = viewModel::deleteNote,
                        onUpdateHighlight = viewModel::updateHighlight,
                        onDeleteHighlight = viewModel::deleteHighlight,
                        onOpenHighlight = openHighlight,
                        onOpenDocument = openDocument
                    )
                }

                composable(SolipageDestination.ACTIVITY.route) {
                    val sessions by viewModel.readingSessions.collectAsStateWithLifecycle()
                    val documents by viewModel.documents.collectAsStateWithLifecycle()
                    val viewMode by viewModel.activityViewMode.collectAsStateWithLifecycle()
                    val dateRange by viewModel.activityDateRange.collectAsStateWithLifecycle()
                    ActivityScreen(
                        sessions = sessions,
                        documents = documents,
                        viewMode = viewMode,
                        dateRange = dateRange,
                        onViewModeChange = viewModel::setActivityViewMode,
                        onDateRangeChange = viewModel::setActivityDateRange,
                        onOpenDocument = openDocument,
                        onClearHistory = viewModel::clearReadingHistory
                    )
                }

                composable(
                    route = SolipageDestination.READER_ROUTE,
                    arguments = listOf(
                        navArgument("documentId") { type = NavType.LongType },
                        navArgument("highlightId") {
                            type = NavType.LongType
                            defaultValue = -1L
                        }
                    )
                ) { entry ->
                    val documents by viewModel.documents.collectAsStateWithLifecycle()
                    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
                    val docId = entry.arguments?.getLong("documentId") ?: -1L
                    val highlightIdArg = entry.arguments?.getLong("highlightId")?.takeIf { it > 0L }
                    val document = remember(documents, docId) { documents.find { it.id == docId } }
                    val hasPermission = remember(document?.contentUri) {
                        document?.let { viewModel.hasPersistedPermission(it.contentUri) } ?: false
                    }
                    val documentHighlights = if (document?.format == DocumentFormat.EPUB || document?.format == DocumentFormat.PDF) {
                        val flow = remember(document.id) { viewModel.observeHighlightsForDocument(document.id) }
                        val collected by flow.collectAsStateWithLifecycle(initialValue = emptyList())
                        collected
                    } else {
                        emptyList()
                    }
                    ReaderScreen(
                        document = document,
                        preferences = preferences,
                        hasPersistedPermission = hasPermission,
                        onBack = popBack,
                        onSessionEnded = viewModel::recordReadingSession,
                        onReadingProgressChanged = viewModel::updateReadingProgress,
                        onEpubProgressChanged = viewModel::updateEpubProgress,
                        onSelectPageTransition = viewModel::setPageTransitionStyle,
                        onSelectPageTurnDuration = viewModel::setPageTurnDuration,
                        onSelectScrollMode = viewModel::setReaderScrollMode,
                        onSelectPdfAppearanceTheme = viewModel::setPdfAppearanceTheme,
                        onSelectSurfaceTone = viewModel::setReaderSurfaceTone,
                        onToggleShowPageNumber = viewModel::setShowReaderPageNumber,
                        onToggleShowStatusIndicators = viewModel::setShowReaderStatusIndicators,
                        onToggleShowClock = viewModel::setShowReaderClock,
                        onToggleShowBattery = viewModel::setShowReaderBattery,
                        onSelectOrientation = viewModel::setReaderOrientation,
                        onToggleVolumeKeyNavigation = viewModel::setVolumeKeyNavigation,
                        onToggleAutoHideControls = viewModel::setAutoHideReaderControls,
                        onApplyPreset = viewModel::applyReadingPreset,
                        onToggleKeepScreenOn = viewModel::setKeepScreenOnWhileReading,
                        epubHighlights = if (document?.format == DocumentFormat.EPUB) documentHighlights else emptyList(),
                        onAddEpubHighlight = viewModel::addEpubHighlight,
                        onUpdateHighlight = viewModel::updateHighlight,
                        onDeleteHighlight = viewModel::deleteHighlight,
                        onHighlightError = viewModel::emitMessage,
                        pdfHighlights = if (document?.format == DocumentFormat.PDF) documentHighlights else emptyList(),
                        onAddPdfHighlight = viewModel::addPdfHighlight,
                        initialHighlightId = highlightIdArg,
                        onStartReadingSession = viewModel::startReadingSession,
                        onCheckpointReadingSession = viewModel::checkpointReadingSession,
                        onFinishReadingSession = viewModel::finishReadingSession,
                        onUpdateEpubTypography = viewModel::setEpubTypography
                    )
                }
            }

            // Floating glass dock — completely disappears in the Reader experience
            AnimatedVisibility(
                visible = !inReader && currentDestination != null,
                enter = if (reducedMotion) fadeIn(tween(0))
                else slideInVertically(tween(220)) { it / 2 } + fadeIn(tween(180)),
                exit = if (reducedMotion) fadeOut(tween(0))
                else slideOutVertically(tween(160)) { it } + fadeOut(tween(130)),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                FloatingGlassDock(
                    destinations = DockDestinations,
                    currentDestination = currentDestination ?: SolipageDestination.HOME,
                    onNavigate = navigateToTab
                )
            }
        }
    }

    if (showSettingsSheet) {
        val preferences by viewModel.preferences.collectAsStateWithLifecycle()
        SolipageSettingsSheet(
            preferences = preferences,
            systemReducedMotion = systemReducedMotion,
            onSelectThemeMode = viewModel::setThemeMode,
            onSelectAccentColor = viewModel::setAccentColor,
            onSelectInterfaceFont = viewModel::setInterfaceFont,
            onSelectAnimationPreference = viewModel::setAnimationPreference,
            onToggleHaptics = viewModel::setHapticsEnabled,
            onSelectInterfaceDensity = viewModel::setInterfaceDensity,
            onToggleForceReducedMotion = viewModel::setForceReducedMotion,
            onDismiss = { showSettingsSheet = false }
        )
    }
}
