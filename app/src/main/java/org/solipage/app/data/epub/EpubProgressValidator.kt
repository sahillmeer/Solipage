package org.solipage.app.data.epub

import org.json.JSONObject
import org.readium.r2.shared.publication.Locator

/**
 * Validation helpers for EPUB reading positions stored in Room.
 *
 * Ensures malformed locator JSON or out-of-range progressions are rejected cleanly
 * rather than persisted or silently fabricated.
 */
object EpubProgressValidator {

    private val HREF_FIELD = Regex(""""href"\s*:\s*"([^"]+)"""")
    private val TYPE_FIELD = Regex(""""type"\s*:\s*"([^"]+)"""")

    /**
     * Returns true strictly for finite floats within `[0.0, 1.0]`.
     */
    fun isValidProgression(value: Float): Boolean {
        return value.isFinite() && value in 0f..1f
    }

    /**
     * Returns the value if finite and in `[0.0, 1.0]`, otherwise null (never clamps or fabricates).
     */
    fun sanitizeProgression(value: Float?): Float? {
        return value?.takeIf { isValidProgression(it) }
    }

    /**
     * Pure-Kotlin structural guard usable both on Android and in JVM unit tests
     * where `org.json.JSONObject` is stubbed.
     *
     * Verifies the string is a balanced JSON object containing non-empty `"href"` and `"type"`
     * string fields (the minimum required fields of a Readium [Locator]).
     */
    fun hasValidLocatorStructure(rawJson: String?): Boolean {
        if (rawJson.isNullOrBlank()) return false
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return false
        if (!hasBalancedBracesAndQuotes(trimmed)) return false

        val hrefMatch = HREF_FIELD.find(trimmed) ?: return false
        val typeMatch = TYPE_FIELD.find(trimmed) ?: return false
        return hrefMatch.groupValues[1].isNotBlank() && typeMatch.groupValues[1].isNotBlank()
    }

    /**
     * Parses a Readium [Locator] from JSON on Android runtime, returning null on any malformed input.
     */
    fun parseLocatorOrNull(rawJson: String?): Locator? {
        if (!hasValidLocatorStructure(rawJson)) return null
        return runCatching {
            Locator.fromJSON(JSONObject(rawJson!!))
        }.getOrNull()
    }

    private fun hasBalancedBracesAndQuotes(json: String): Boolean {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in json.indices) {
            val ch = json[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth < 0) return false
                        if (depth == 0 && i < json.lastIndex) return false
                    }
                }
            }
        }
        return !inString && depth == 0
    }
}
