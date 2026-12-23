package org.solipage.app.data.stats

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Persistence boundary for [ReadingSessionCoordinator], allowing deterministic JVM tests
 * without requiring an Android SQLite database.
 */
interface ReadingSessionStore {
    suspend fun insertActive(snapshot: ReadingSessionSnapshot): Long
    suspend fun checkpointActive(sessionId: Long, snapshot: ReadingSessionSnapshot)
    suspend fun finalize(sessionId: Long, snapshot: ReadingSessionSnapshot)
    suspend fun delete(sessionId: Long)
}

/**
 * Serializes reading-session lifecycle writes (`start`, `checkpoint`, `finish`) using a
 * [Mutex] and per-reader generation tokens.
 *
 * Guarantees:
 * - A `start` or `checkpoint` arriving after `finish` for the same [ReadingSessionSnapshot.sessionToken]
 *   is strictly ignored, preventing orphaned `isActive = 1` rows on rapid open/close.
 * - Switching documents before the previous reader's `finish` arrives finalizes the previous
 *   row using its last valid checkpoint (never deleting recorded data >= [minPersistSeconds]).
 * - Sessions shorter than [minPersistSeconds] are deleted cleanly on finish.
 */
class ReadingSessionCoordinator(
    private val store: ReadingSessionStore,
    private val minPersistSeconds: Long = 3L,
    private val maxRememberedFinishedTokens: Int = 64
) {
    private val mutex = Mutex()
    private var activeRowId: Long? = null
    private var activeToken: Long = 0L
    private var activeDocId: Long? = null
    private var activeLastCheckpoint: ReadingSessionSnapshot? = null
    private val finishedTokens = LinkedHashSet<Long>()

    suspend fun start(snapshot: ReadingSessionSnapshot) {
        mutex.withLock {
            val token = snapshot.sessionToken
            if (token != 0L && token in finishedTokens) {
                return@withLock
            }

            val previousRowId = activeRowId
            if (previousRowId != null) {
                if (activeDocId == snapshot.documentId && (token == 0L || token == activeToken)) {
                    return@withLock
                }
                // Document switched (or new reader instance opened for same doc) before old finish ran:
                // finalize the prior session using its last valid checkpoint instead of deleting it.
                val previousToken = activeToken
                finalizeActiveLocked(previousRowId, activeLastCheckpoint)
                if (previousToken != 0L) {
                    markFinishedLocked(previousToken)
                }
            }

            val newId = runCatching { store.insertActive(snapshot) }.getOrNull()
            if (newId != null && newId > 0L) {
                activeRowId = newId
                activeToken = token
                activeDocId = snapshot.documentId
                activeLastCheckpoint = snapshot
            }
        }
    }

    suspend fun checkpoint(snapshot: ReadingSessionSnapshot) {
        mutex.withLock {
            val token = snapshot.sessionToken
            if (token != 0L && token in finishedTokens) {
                return@withLock
            }

            val rowId = activeRowId
            if (rowId == null) {
                val created = runCatching { store.insertActive(snapshot) }.getOrNull()
                if (created != null && created > 0L) {
                    activeRowId = created
                    activeToken = token
                    activeDocId = snapshot.documentId
                    activeLastCheckpoint = snapshot
                }
                return@withLock
            }

            if (activeDocId == snapshot.documentId && (token == 0L || token == activeToken)) {
                runCatching { store.checkpointActive(rowId, snapshot) }
                activeLastCheckpoint = snapshot
            }
        }
    }

    suspend fun finish(snapshot: ReadingSessionSnapshot?) {
        mutex.withLock {
            val token = snapshot?.sessionToken ?: 0L
            if (token != 0L && token in finishedTokens) {
                return@withLock
            }
            if (token != 0L) {
                markFinishedLocked(token)
            }

            val rowId = activeRowId
            if (rowId != null && (token == 0L || token == activeToken)) {
                val effective = chooseBestFinalSnapshot(snapshot, activeLastCheckpoint)
                finalizeActiveLocked(rowId, effective)
                return@withLock
            }

            // If finish arrived before start (or after a switch), record valid completed session once
            // without touching a different currently-active document's session.
            if (snapshot != null && snapshot.durationSeconds >= minPersistSeconds) {
                val inserted = runCatching { store.insertActive(snapshot) }.getOrNull()
                if (inserted != null && inserted > 0L) {
                    runCatching { store.finalize(inserted, snapshot) }
                }
            }
        }
    }

    private suspend fun finalizeActiveLocked(rowId: Long, snapshot: ReadingSessionSnapshot?) {
        if (snapshot == null || snapshot.durationSeconds < minPersistSeconds) {
            runCatching { store.delete(rowId) }
        } else {
            runCatching { store.finalize(rowId, snapshot) }
        }
        activeRowId = null
        activeToken = 0L
        activeDocId = null
        activeLastCheckpoint = null
    }

    private fun chooseBestFinalSnapshot(
        incoming: ReadingSessionSnapshot?,
        lastCheckpoint: ReadingSessionSnapshot?
    ): ReadingSessionSnapshot? {
        if (incoming == null) return lastCheckpoint
        if (lastCheckpoint == null) return incoming
        return if (incoming.durationSeconds >= lastCheckpoint.durationSeconds) incoming else lastCheckpoint
    }

    private fun markFinishedLocked(token: Long) {
        finishedTokens.add(token)
        while (finishedTokens.size > maxRememberedFinishedTokens) {
            val oldest = finishedTokens.iterator().next()
            finishedTokens.remove(oldest)
        }
    }
}
