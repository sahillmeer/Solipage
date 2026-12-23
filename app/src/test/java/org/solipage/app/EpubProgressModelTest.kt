package org.solipage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.solipage.app.data.db.DocumentEntity
import org.solipage.app.data.db.SolipageDatabase
import org.solipage.app.data.epub.EpubProgressValidator
import org.solipage.app.domain.DocumentFormat
import org.solipage.app.domain.DocumentItem

class EpubProgressModelTest {

    @Test
    fun progressionValidationAcceptsZeroToOneAndRejectsInvalidValues() {
        assertTrue(EpubProgressValidator.isValidProgression(0f))
        assertTrue(EpubProgressValidator.isValidProgression(0.42f))
        assertTrue(EpubProgressValidator.isValidProgression(1f))

        assertFalse(EpubProgressValidator.isValidProgression(-0.001f))
        assertFalse(EpubProgressValidator.isValidProgression(1.001f))
        assertFalse(EpubProgressValidator.isValidProgression(Float.NaN))
        assertFalse(EpubProgressValidator.isValidProgression(Float.POSITIVE_INFINITY))
        assertFalse(EpubProgressValidator.isValidProgression(Float.NEGATIVE_INFINITY))

        assertEquals(0.5f, EpubProgressValidator.sanitizeProgression(0.5f))
        assertNull(EpubProgressValidator.sanitizeProgression(null))
        assertNull(EpubProgressValidator.sanitizeProgression(-1f))
        assertNull(EpubProgressValidator.sanitizeProgression(1.5f))
        assertNull(EpubProgressValidator.sanitizeProgression(Float.NaN))
    }

    @Test
    fun locatorStructureValidationAcceptsValidJsonAndRejectsMalformed() {
        val valid = """{"href":"chapter1.xhtml","type":"application/xhtml+xml","locations":{"progression":0.25}}"""
        assertTrue(EpubProgressValidator.hasValidLocatorStructure(valid))

        assertFalse(EpubProgressValidator.hasValidLocatorStructure(null))
        assertFalse(EpubProgressValidator.hasValidLocatorStructure(""))
        assertFalse(EpubProgressValidator.hasValidLocatorStructure("   "))
        assertFalse(EpubProgressValidator.hasValidLocatorStructure("not json"))
        assertFalse(EpubProgressValidator.hasValidLocatorStructure("""["href","type"]"""))
        assertFalse(EpubProgressValidator.hasValidLocatorStructure("""{"href":"chapter1.xhtml"}"""))
        assertFalse(EpubProgressValidator.hasValidLocatorStructure("""{"type":"application/xhtml+xml"}"""))
        assertFalse(EpubProgressValidator.hasValidLocatorStructure("""{"href":"","type":"application/xhtml+xml"}"""))
        assertFalse(EpubProgressValidator.hasValidLocatorStructure("""{"href":"ch1.xhtml","type":"application/xhtml+xml""""))
        assertFalse(EpubProgressValidator.hasValidLocatorStructure("""{"href":"ch1.xhtml","type":"application/xhtml+xml"}{"x":1}"""))
    }

    @Test
    fun documentItemPreservesPdfProgressAndSupportsValidatedEpubProgression() {
        val pdf = DocumentItem(
            id = 1L,
            contentUri = "content://pdf/1",
            title = "Optics",
            fileName = "optics.pdf",
            format = DocumentFormat.PDF,
            mimeType = "application/pdf",
            sizeBytes = 2048L,
            addedAtMillis = 100L,
            lastPage = 12,
            totalPages = 48,
            lastLocatorJson = null,
            readingProgression = null
        )
        assertEquals(0.25f, pdf.progressFraction!!, 0.0001f)
        assertNull(pdf.lastLocatorJson)
        assertNull(pdf.readingProgression)

        val epub = DocumentItem(
            id = 2L,
            contentUri = "content://epub/2",
            title = "Meditations",
            fileName = "meditations.epub",
            format = DocumentFormat.EPUB,
            mimeType = "application/epub+zip",
            sizeBytes = 4096L,
            addedAtMillis = 200L,
            lastLocatorJson = """{"href":"text/ch2.xhtml","type":"application/xhtml+xml"}""",
            readingProgression = 0.6f
        )
        assertEquals(0.6f, epub.progressFraction!!, 0.0001f)

        // Invalid progression never fabricates progressFraction
        val epubInvalid = epub.copy(readingProgression = 2.5f)
        assertNull(epubInvalid.progressFraction)
    }

    @Test
    fun documentEntityDefaultsNewEpubFieldsToNull() {
        val entity = DocumentEntity(
            contentUri = "content://legacy/1",
            title = "Legacy PDF",
            fileName = "legacy.pdf",
            format = "PDF",
            mimeType = "application/pdf",
            sizeBytes = 1000L,
            addedAtMillis = 50L
        )
        assertNull(entity.lastLocatorJson)
        assertNull(entity.readingProgression)
        assertEquals(1, entity.lastPage)
    }

    @Test
    fun migration1To2DefinesNonDestructiveNullableAlterStatements() {
        assertEquals(1, SolipageDatabase.MIGRATION_1_2.startVersion)
        assertEquals(2, SolipageDatabase.MIGRATION_1_2.endVersion)
        assertEquals(
            "ALTER TABLE `documents` ADD COLUMN `lastLocatorJson` TEXT DEFAULT NULL",
            SolipageDatabase.SQL_ADD_LAST_LOCATOR_JSON
        )
        assertEquals(
            "ALTER TABLE `documents` ADD COLUMN `readingProgression` REAL DEFAULT NULL",
            SolipageDatabase.SQL_ADD_READING_PROGRESSION
        )
    }
}
