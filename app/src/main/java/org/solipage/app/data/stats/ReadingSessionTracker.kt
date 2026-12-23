package org.solipage.app.data.stats

import org.solipage.app.domain.DocumentFormat

import java.util.concurrent.atomic.AtomicLong

/**
 * Immutable snapshot of an active or completed reading session for persistence
 * and process-death checkpointing.
 */
data class ReadingSessionSnapshot(
    val documentId: Long,
    val format: DocumentFormat,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val durationSeconds: Long,
    val startPage: Int?,
    val endPage: Int?,
    val pagesRead: Int?,
    val startProgression: Float?,
    val endProgression: Float?,
    val progressionDelta: Float?,
    val isActive: Boolean,
    val sessionToken: Long = 0L
)

/**
 * Pure-Kotlin lifecycle-safe reading session stopwatch and progress tracker.
 *
 * Guarantees:
 * - Never counts time before the document is ready or while the app is paused/backgrounded.
 * - Prevents duplicate or overlapping sessions for the same tracker instance.
 * - Ignores backwards clock adjustments so durations never become negative.
 * - Computes honest PDF pages-viewed counts and non-negative EPUB progression deltas.
 * - Supports periodic checkpointing so unexpected process death preserves recorded reading time.
 */
class ReadingSessionTracker(
    private val minPersistSeconds: Long = 3L,
    val sessionToken: Long = nextSessionToken()
) {
    enum class State {
        IDLE,
        RUNNING,
        PAUSED,
        ENDED
    }

    var state: State = State.IDLE
        private set

    private var documentId: Long = -1L
    private var format: DocumentFormat = DocumentFormat.OTHER
    private var startedAtMillis: Long = 0L
    private var runningSinceMillis: Long = 0L
    private var accumulatedActiveMillis: Long = 0L
    private var lastEventMillis: Long = 0L

    private var startPage: Int? = null
    private var endPage: Int? = null
    private val visitedPages = HashSet<Int>()

    private var startProgression: Float? = null
    private var endProgression: Float? = null
    private var maxProgression: Float? = null

    /**
     * Starts tracking once the document has finished loading and is visible.
     * Ignored if a session is already active/paused to prevent duplicate sessions.
     *
     * @return `true` if a new session started, `false` if ignored as duplicate.
     */
    fun start(
        documentId: Long,
        format: DocumentFormat,
        nowMillis: Long,
        initialPage: Int? = null,
        initialProgression: Float? = null
    ): Boolean {
        if (documentId <= 0L) return false
        if (state == State.RUNNING || state == State.PAUSED) return false

        this.documentId = documentId
        this.format = format
        this.startedAtMillis = nowMillis
        this.runningSinceMillis = nowMillis
        this.accumulatedActiveMillis = 0L
        this.lastEventMillis = nowMillis

        this.visitedPages.clear()
        this.startPage = null
        this.endPage = null
        this.startProgression = null
        this.endProgression = null
        this.maxProgression = null

        if (format == DocumentFormat.PDF && initialPage != null && initialPage > 0) {
            startPage = initialPage
            endPage = initialPage
            visitedPages.add(initialPage)
        }
        val validInitialProg = initialProgression?.takeIf { it.isFinite() && it in 0f..1f }
        if (format == DocumentFormat.EPUB && validInitialProg != null) {
            startProgression = validInitialProg
            endProgression = validInitialProg
            maxProgression = validInitialProg
        }

        state = State.RUNNING
        return true
    }

    /**
     * Pauses active timing when the app enters the background (`ON_PAUSE` / `ON_STOP`).
     * Returns a checkpoint snapshot if the session was running, or `null` otherwise.
     */
    fun pause(nowMillis: Long): ReadingSessionSnapshot? {
        if (state != State.RUNNING) return null
        val elapsed = (nowMillis - runningSinceMillis).coerceAtLeast(0L)
        accumulatedActiveMillis += elapsed
        lastEventMillis = maxOf(lastEventMillis, nowMillis)
        state = State.PAUSED
        return buildSnapshot(endedAtMillis = lastEventMillis, isActive = true)
    }

    /**
     * Resumes timing when the app returns to the foreground (`ON_RESUME`).
     * Background wall-clock time between [pause] and [resume] is never counted.
     */
    fun resume(nowMillis: Long): Boolean {
        if (state != State.PAUSED) return false
        runningSinceMillis = nowMillis
        lastEventMillis = maxOf(lastEventMillis, nowMillis)
        state = State.RUNNING
        return true
    }

    fun recordPage(pageOneBased: Int) {
        if (format != DocumentFormat.PDF || pageOneBased <= 0) return
        if (state != State.RUNNING && state != State.PAUSED) return
        if (startPage == null) {
            startPage = pageOneBased
        }
        endPage = pageOneBased
        visitedPages.add(pageOneBased)
    }

    fun recordProgression(progression: Float?) {
        if (format != DocumentFormat.EPUB) return
        if (state != State.RUNNING && state != State.PAUSED) return
        val valid = progression?.takeIf { it.isFinite() && it in 0f..1f } ?: return
        if (startProgression == null) {
            startProgression = valid
        }
        endProgression = valid
        val prevMax = maxProgression
        if (prevMax == null || valid > prevMax) {
            maxProgression = valid
        }
    }

    /**
     * Produces a live checkpoint snapshot without ending the session.
     * Safe to persist periodically to recover cleanly from unexpected process death.
     */
    fun checkpoint(nowMillis: Long): ReadingSessionSnapshot? {
        if (state != State.RUNNING && state != State.PAUSED) return null
        val effectiveEnd = maxOf(lastEventMillis, nowMillis)
        return buildSnapshot(endedAtMillis = effectiveEnd, isActive = true, sampleNowMillis = nowMillis)
    }

    /**
     * Ends the session cleanly. Returns `null` if the session was never started, already ended,
     * or shorter than [minPersistSeconds].
     */
    fun end(nowMillis: Long): ReadingSessionSnapshot? {
        if (state != State.RUNNING && state != State.PAUSED) return null
        if (state == State.RUNNING) {
            accumulatedActiveMillis += (nowMillis - runningSinceMillis).coerceAtLeast(0L)
        }
        lastEventMillis = maxOf(lastEventMillis, nowMillis)
        state = State.ENDED

        val snapshot = buildSnapshot(endedAtMillis = lastEventMillis, isActive = false)
        return snapshot.takeIf { it.durationSeconds >= minPersistSeconds }
    }

    /**
     * Ends the session and always returns a disposition snapshot carrying [sessionToken]
     * (even when shorter than [minPersistSeconds] or never started) so lifecycle coordinators
     * can safely ignore late-arriving `start`/`checkpoint` calls from a disposed reader.
     */
    fun endWithDisposition(nowMillis: Long, fallbackDocumentId: Long): ReadingSessionSnapshot {
        val wasActive = state == State.RUNNING || state == State.PAUSED
        if (state == State.RUNNING) {
            accumulatedActiveMillis += (nowMillis - runningSinceMillis).coerceAtLeast(0L)
        }
        if (wasActive) {
            lastEventMillis = maxOf(lastEventMillis, nowMillis)
            state = State.ENDED
            return buildSnapshot(endedAtMillis = lastEventMillis, isActive = false)
        }
        state = State.ENDED
        return ReadingSessionSnapshot(
            documentId = if (documentId > 0L) documentId else fallbackDocumentId,
            format = format,
            startedAtMillis = if (startedAtMillis > 0L) startedAtMillis else nowMillis,
            endedAtMillis = nowMillis,
            durationSeconds = 0L,
            startPage = null,
            endPage = null,
            pagesRead = null,
            startProgression = null,
            endProgression = null,
            progressionDelta = null,
            isActive = false,
            sessionToken = sessionToken
        )
    }

    fun hasPersistableDuration(nowMillis: Long): Boolean {
        if (state != State.RUNNING && state != State.PAUSED) return false
        return computeDurationSeconds(nowMillis) >= minPersistSeconds
    }

    fun reset() {
        state = State.IDLE
        documentId = -1L
        format = DocumentFormat.OTHER
        startedAtMillis = 0L
        runningSinceMillis = 0L
        accumulatedActiveMillis = 0L
        lastEventMillis = 0L
        startPage = null
        endPage = null
        visitedPages.clear()
        startProgression = null
        endProgression = null
        maxProgression = null
    }

    private fun computeDurationSeconds(sampleNowMillis: Long?): Long {
        val extra = if (state == State.RUNNING && sampleNowMillis != null) {
            (sampleNowMillis - runningSinceMillis).coerceAtLeast(0L)
        } else {
            0L
        }
        return (accumulatedActiveMillis + extra) / 1000L
    }

    private fun buildSnapshot(
        endedAtMillis: Long,
        isActive: Boolean,
        sampleNowMillis: Long? = null
    ): ReadingSessionSnapshot {
        val pagesRead = if (format == DocumentFormat.PDF && visitedPages.isNotEmpty()) {
            visitedPages.size
        } else {
            null
        }
        val progDelta = if (format == DocumentFormat.EPUB && startProgression != null && maxProgression != null) {
            (maxProgression!! - startProgression!!).coerceIn(0f, 1f)
        } else {
            null
        }
        return ReadingSessionSnapshot(
            documentId = documentId,
            format = format,
            startedAtMillis = startedAtMillis,
            endedAtMillis = endedAtMillis,
            durationSeconds = computeDurationSeconds(sampleNowMillis),
            startPage = startPage,
            endPage = endPage,
            pagesRead = pagesRead,
            startProgression = startProgression,
            endProgression = endProgression,
            progressionDelta = progDelta,
            isActive = isActive,
            sessionToken = sessionToken
        )
    }

    companion object {
        private val tokenGenerator = AtomicLong(1L)

        fun nextSessionToken(): Long = tokenGenerator.getAndIncrement()
    }
}
