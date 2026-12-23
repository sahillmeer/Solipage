package org.solipage.app

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

/**
 * Generates minimal spec-valid PDF 1.4 documents for unit tests without external assets.
 */
object TestPdfFixtures {

    fun buildMinimalPdf(pageCount: Int, widthPt: Int = 612, heightPt: Int = 792): ByteArray {
        require(pageCount > 0) { "pageCount must be positive" }
        val out = ByteArrayOutputStream()
        val offsets = mutableListOf(0)

        fun writeAscii(text: String) {
            out.write(text.toByteArray(StandardCharsets.US_ASCII))
        }

        fun writeObject(id: Int, body: String) {
            offsets.add(out.size())
            writeAscii("$id 0 obj\n$body\nendobj\n")
        }

        writeAscii("%PDF-1.4\n")
        // Object 1: Catalog
        writeObject(1, "<< /Type /Catalog /Pages 2 0 R >>")
        // Object 2: Pages root
        val kids = (0 until pageCount).joinToString(" ") { "${3 + it} 0 R" }
        writeObject(2, "<< /Type /Pages /Kids [$kids] /Count $pageCount >>")
        // Objects 3..(2+pageCount): Pages
        for (i in 0 until pageCount) {
            writeObject(
                3 + i,
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $widthPt $heightPt] >>"
            )
        }

        val xrefStart = out.size()
        val totalObjs = offsets.size
        writeAscii("xref\n0 $totalObjs\n")
        writeAscii("0000000000 65535 f \n")
        for (i in 1 until totalObjs) {
            writeAscii(String.format("%010d 00000 n \n", offsets[i]))
        }
        writeAscii("trailer\n<< /Size $totalObjs /Root 1 0 R >>\n")
        writeAscii("startxref\n$xrefStart\n%%EOF\n")
        return out.toByteArray()
    }

    fun buildEncryptedMarkerPdf(): ByteArray {
        val base = buildMinimalPdf(pageCount = 1).decodeToString(throwOnInvalidSequence = false)
        return base.replace(
            "/Root 1 0 R",
            "/Root 1 0 R /Encrypt << /Filter /Standard /V 1 /R 2 >>"
        ).toByteArray(StandardCharsets.US_ASCII)
    }

    fun buildInvalidBytes(): ByteArray =
        "Not a PDF document at all".toByteArray(StandardCharsets.UTF_8)
}
