package org.solipage.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.solipage.app.SolipageApplication
import org.solipage.app.data.epub.EpubTypographySettings
import org.solipage.app.data.pdf.PdfAppearanceTheme
import org.solipage.app.data.pdf.ReaderScrollMode
import org.solipage.app.data.prefs.UserPreferences
import org.solipage.app.data.reader.PageTurnDuration
import org.solipage.app.data.saf.DocumentImportResult
import org.solipage.app.data.saf.DocumentImporter
import org.solipage.app.data.stats.ReadingSessionCoordinator
import org.solipage.app.data.stats.ReadingSessionSnapshot
import org.solipage.app.data.stats.ReadingSessionStore
import org.solipage.app.domain.AccentColor
import org.solipage.app.domain.ActivityDateRange
import org.solipage.app.domain.ActivityViewMode
import org.solipage.app.domain.AnimationPreference
import org.solipage.app.domain.CollectionItem
import org.solipage.app.domain.CrossFormatHighlightNavigator
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.DocumentItem
import org.solipage.app.domain.HighlightColor
import org.solipage.app.domain.HighlightItem
import org.solipage.app.domain.HighlightNavigationTarget
import org.solipage.app.domain.InterfaceDensity
import org.solipage.app.domain.InterfaceFont
import org.solipage.app.domain.LibrarySortOption
import org.solipage.app.domain.LibraryViewMode
import org.solipage.app.domain.NoteItem
import org.solipage.app.domain.NoteKind
import org.solipage.app.domain.NotesContentTab
import org.solipage.app.domain.PageTransitionStyle
import org.solipage.app.domain.PdfNormalizedRect
import org.solipage.app.domain.ReaderOrientation
import org.solipage.app.domain.ReaderSurfaceTone
import org.solipage.app.domain.ReadingPreset
import org.solipage.app.domain.ReadingPresets
import org.solipage.app.domain.ReadingSessionItem
import org.solipage.app.domain.ThemeMode

class SolipageViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SolipageApplication
    private val repository = app.repository
    private val preferencesStore = app.preferences

    val preferences: StateFlow<UserPreferences> = preferencesStore.state

    val documents: StateFlow<List<DocumentItem>> = repository.documents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val collections: StateFlow<List<CollectionItem>> = repository.collections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val collectionDocumentMap: StateFlow<Map<Long, Set<Long>>> = repository.collectionDocumentMap
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val notes: StateFlow<List<NoteItem>> = repository.notes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val highlights: StateFlow<List<HighlightItem>> = repository.highlights
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val readingSessions: StateFlow<List<ReadingSessionItem>> = repository.readingSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _libraryQuery = MutableStateFlow("")
    val libraryQuery: StateFlow<String> = _libraryQuery.asStateFlow()

    private val _libraryFormatFilter = MutableStateFlow<DocumentFormat?>(null)
    val libraryFormatFilter: StateFlow<DocumentFormat?> = _libraryFormatFilter.asStateFlow()

    private val _librarySort = MutableStateFlow(LibrarySortOption.RECENTLY_OPENED)
    val librarySort: StateFlow<LibrarySortOption> = _librarySort.asStateFlow()

    private val _notesQuery = MutableStateFlow("")
    val notesQuery: StateFlow<String> = _notesQuery.asStateFlow()

    private val _notesKindFilter = MutableStateFlow<NoteKind?>(null)
    val notesKindFilter: StateFlow<NoteKind?> = _notesKindFilter.asStateFlow()

    private val _notesTab = MutableStateFlow(NotesContentTab.ALL)
    val notesTab: StateFlow<NotesContentTab> = _notesTab.asStateFlow()

    private val _highlightDocFilter = MutableStateFlow<Long?>(null)
    val highlightDocFilter: StateFlow<Long?> = _highlightDocFilter.asStateFlow()

    private val _highlightColorFilter = MutableStateFlow<HighlightColor?>(null)
    val highlightColorFilter: StateFlow<HighlightColor?> = _highlightColorFilter.asStateFlow()

    private val _highlightFormatFilter = MutableStateFlow<DocumentFormat?>(null)
    val highlightFormatFilter: StateFlow<DocumentFormat?> = _highlightFormatFilter.asStateFlow()

    private val _activityViewMode = MutableStateFlow(ActivityViewMode.DAILY)
    val activityViewMode: StateFlow<ActivityViewMode> = _activityViewMode.asStateFlow()

    private val _activityDateRange = MutableStateFlow(ActivityDateRange.DAYS_30)
    val activityDateRange: StateFlow<ActivityDateRange> = _activityDateRange.asStateFlow()

    private val sessionCoordinator = ReadingSessionCoordinator(
        store = object : ReadingSessionStore {
            override suspend fun insertActive(snapshot: ReadingSessionSnapshot): Long =
                repository.startReadingSession(snapshot)

            override suspend fun checkpointActive(sessionId: Long, snapshot: ReadingSessionSnapshot) {
                repository.checkpointReadingSession(sessionId, snapshot)
            }

            override suspend fun finalize(sessionId: Long, snapshot: ReadingSessionSnapshot) {
                repository.finalizeReadingSession(sessionId, snapshot)
            }

            override suspend fun delete(sessionId: Long) {
                repository.finalizeReadingSession(sessionId, null)
            }
        }
    )

    init {
        // Safely finalize or discard any sessions left active after an unexpected process kill
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.recoverStaleActiveSessions() }
        }
    }

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun setLibraryQuery(query: String) {
        _libraryQuery.value = query
    }

    fun setLibraryFormatFilter(format: DocumentFormat?) {
        _libraryFormatFilter.value = format
    }

    fun setLibrarySort(option: LibrarySortOption) {
        _librarySort.value = option
    }

    fun setLibraryViewMode(mode: LibraryViewMode) {
        preferencesStore.updateLibraryViewMode(mode)
    }

    fun setNotesQuery(query: String) {
        _notesQuery.value = query
    }

    fun setNotesKindFilter(kind: NoteKind?) {
        _notesKindFilter.value = kind
    }

    fun setNotesTab(tab: NotesContentTab) {
        _notesTab.value = tab
    }

    fun setHighlightDocFilter(documentId: Long?) {
        _highlightDocFilter.value = documentId
    }

    fun setHighlightColorFilter(color: HighlightColor?) {
        _highlightColorFilter.value = color
    }

    fun setHighlightFormatFilter(format: DocumentFormat?) {
        _highlightFormatFilter.value = format
    }

    fun clearHighlightFilters() {
        _highlightDocFilter.value = null
        _highlightColorFilter.value = null
        _highlightFormatFilter.value = null
    }

    fun resetNotesAndHighlightFilters() {
        _notesQuery.value = ""
        _notesKindFilter.value = null
        clearHighlightFilters()
    }

    fun resolveHighlightNavigationTarget(highlight: HighlightItem): HighlightNavigationTarget? {
        val target = CrossFormatHighlightNavigator.resolveTarget(highlight, documents.value)
        if (target == null) {
            _messages.tryEmit("Document or highlight location is no longer available")
        }
        return target
    }

    fun setThemeMode(mode: ThemeMode) {
        preferencesStore.updateThemeMode(mode)
    }

    fun setAccentColor(color: AccentColor) {
        preferencesStore.updateAccentColor(color)
    }

    fun setInterfaceFont(font: InterfaceFont) {
        preferencesStore.updateInterfaceFont(font)
    }

    fun setAnimationPreference(pref: AnimationPreference) {
        preferencesStore.updateAnimationPreference(pref)
    }

    fun setHapticsEnabled(enabled: Boolean) {
        preferencesStore.updateHapticsEnabled(enabled)
    }

    fun setInterfaceDensity(density: InterfaceDensity) {
        preferencesStore.updateInterfaceDensity(density)
    }

    fun setReaderOrientation(orientation: ReaderOrientation) {
        preferencesStore.updateReaderOrientation(orientation)
    }

    fun setVolumeKeyNavigation(enabled: Boolean) {
        preferencesStore.updateVolumeKeyNavigation(enabled)
    }

    fun setAutoHideReaderControls(enabled: Boolean) {
        preferencesStore.updateAutoHideReaderControls(enabled)
    }

    fun setShowReaderClock(show: Boolean) {
        preferencesStore.updateShowReaderClock(show)
    }

    fun setShowReaderBattery(show: Boolean) {
        preferencesStore.updateShowReaderBattery(show)
    }

    fun applyReadingPreset(preset: ReadingPreset, isPdf: Boolean) {
        val updated = ReadingPresets.apply(preferencesStore.state.value, preset, isPdf)
        preferencesStore.applyUserPreferences(updated)
    }

    fun setForceReducedMotion(enabled: Boolean) {
        preferencesStore.updateForceReducedMotion(enabled)
    }

    fun setPageTransitionStyle(style: PageTransitionStyle) {
        preferencesStore.updatePageTransitionStyle(style)
    }

    fun setPageTurnDuration(duration: PageTurnDuration) {
        preferencesStore.updatePageTurnDuration(duration)
    }

    fun setReaderScrollMode(mode: ReaderScrollMode) {
        preferencesStore.updateReaderScrollMode(mode)
    }

    fun setPdfAppearanceTheme(theme: PdfAppearanceTheme) {
        preferencesStore.updatePdfAppearanceTheme(theme)
    }

    fun setReaderSurfaceTone(tone: ReaderSurfaceTone) {
        preferencesStore.updateReaderSurfaceTone(tone)
    }

    fun setShowReaderPageNumber(show: Boolean) {
        preferencesStore.updateShowReaderPageNumber(show)
    }

    fun setShowReaderStatusIndicators(show: Boolean) {
        preferencesStore.updateShowReaderStatusIndicators(show)
    }

    fun setKeepScreenOnWhileReading(keepOn: Boolean) {
        preferencesStore.updateKeepScreenOnWhileReading(keepOn)
    }

    fun setEpubTypography(settings: EpubTypographySettings) {
        preferencesStore.updateEpubTypography(settings)
    }

    fun importDocuments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            var importedCount = 0
            var failedCount = 0
            uris.forEach { uri ->
                val result = runCatching { DocumentImporter.extractMetadataResult(app, uri) }
                    .getOrElse { err ->
                        DocumentImportResult.Failure(err.localizedMessage ?: "Unreadable document")
                    }
                when (result) {
                    is DocumentImportResult.Success -> {
                        val saved = runCatching { repository.importDocument(result.meta) }
                        if (saved.isSuccess) importedCount++ else failedCount++
                    }
                    is DocumentImportResult.Failure -> failedCount++
                }
            }
            val message = DocumentImporter.formatBatchImportMessage(importedCount, failedCount)
            if (message.isNotEmpty()) {
                _messages.tryEmit(message)
            }
        }
    }

    fun onDocumentOpened(documentId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.markDocumentOpened(documentId)
        }
    }

    fun updateReadingProgress(documentId: Long, lastPage: Int, totalPages: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateReadingProgress(documentId, lastPage, totalPages)
        }
    }

    fun updateEpubProgress(documentId: Long, locatorJson: String?, progression: Float?) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateEpubProgress(documentId, locatorJson, progression)
        }
    }

    fun observeHighlightsForDocument(documentId: Long): Flow<List<HighlightItem>> {
        return repository.observeHighlightsForDocument(documentId)
    }

    fun addPdfHighlight(
        documentId: Long,
        pageIndex: Int,
        rects: List<PdfNormalizedRect>,
        color: HighlightColor,
        selectedText: String,
        annotation: String = ""
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val insertedId = repository.addPdfHighlight(
                documentId = documentId,
                pageIndex = pageIndex,
                rects = rects,
                color = color,
                selectedText = selectedText,
                annotation = annotation
            )
            _messages.tryEmit(
                if (insertedId != null) "Highlight saved"
                else "Unable to save highlight for this region"
            )
        }
    }

    fun addEpubHighlight(
        documentId: Long,
        locatorJson: String,
        color: HighlightColor,
        selectedText: String,
        annotation: String = ""
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val insertedId = repository.addEpubHighlight(
                documentId = documentId,
                locatorJson = locatorJson,
                color = color,
                selectedText = selectedText,
                annotation = annotation
            )
            _messages.tryEmit(
                if (insertedId != null) "Highlight saved"
                else "Unable to save highlight for this passage"
            )
        }
    }

    fun updateHighlight(
        highlightId: Long,
        color: HighlightColor,
        annotation: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateHighlight(highlightId, color, annotation)
            _messages.tryEmit("Highlight updated")
        }
    }

    fun deleteHighlight(highlightId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteHighlight(highlightId)
            _messages.tryEmit("Highlight removed")
        }
    }

    fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    fun removeDocument(documentId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteDocument(documentId)
            _messages.tryEmit("Removed from library")
        }
    }

    fun createCollection(name: String, description: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.createCollection(cleanName, description)
            _messages.tryEmit("Created \"$cleanName\"")
        }
    }

    fun deleteCollection(collectionId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteCollection(collectionId)
            _messages.tryEmit("Collection removed")
        }
    }

    fun toggleDocumentInCollection(collectionId: Long, documentId: Long, isMember: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.toggleDocumentInCollection(collectionId, documentId, isMember)
        }
    }

    fun addNote(
        documentId: Long?,
        kind: NoteKind,
        excerpt: String,
        body: String,
        pageLabel: String
    ) {
        if (body.trim().isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.addNote(documentId, kind, excerpt, body, pageLabel)
            _messages.tryEmit(if (kind == NoteKind.HIGHLIGHT) "Highlight saved" else "Note saved")
        }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteNote(noteId)
            _messages.tryEmit("Entry removed")
        }
    }

    fun setActivityViewMode(mode: ActivityViewMode) {
        _activityViewMode.value = mode
    }

    fun setActivityDateRange(range: ActivityDateRange) {
        _activityDateRange.value = range
    }

    fun startReadingSession(snapshot: ReadingSessionSnapshot) {
        viewModelScope.launch(Dispatchers.IO) {
            sessionCoordinator.start(snapshot)
        }
    }

    fun checkpointReadingSession(snapshot: ReadingSessionSnapshot) {
        viewModelScope.launch(Dispatchers.IO) {
            sessionCoordinator.checkpoint(snapshot)
        }
    }

    fun finishReadingSession(snapshot: ReadingSessionSnapshot?) {
        viewModelScope.launch(Dispatchers.IO) {
            sessionCoordinator.finish(snapshot)
        }
    }

    fun recordReadingSession(documentId: Long, startedAtMillis: Long, durationSeconds: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.recordReadingSession(documentId, startedAtMillis, durationSeconds)
        }
    }

    fun clearReadingHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearReadingHistory()
            _messages.tryEmit("Activity log cleared")
        }
    }

    fun hasPersistedPermission(uriString: String): Boolean =
        DocumentImporter.hasPersistedReadPermission(app, uriString)
}
