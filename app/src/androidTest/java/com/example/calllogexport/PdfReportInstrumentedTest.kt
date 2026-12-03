package com.example.calllogexport

import android.graphics.pdf.PdfDocument
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

@RunWith(AndroidJUnit4::class)
class PdfReportInstrumentedTest {
    @Test
    fun longCallListRendersAcrossPdfPages() {
        val longLocation = "Synthetic location for call log pagination testing. ".repeat(30)
        val calls = (1..120).map { index ->
            CallLogEntry(
                id = index.toLong(),
                number = "+15550000000",
                cachedName = "Test contact",
                timestamp = 1_700_000_000_000L + index * 60_000L,
                durationSeconds = index.toLong(),
                type = when {
                    index % 3 == 0 -> CallType.MISSED
                    index % 3 == 1 -> CallType.INCOMING
                    else -> CallType.OUTGOING
                },
                location = if (index % 2 == 0) longLocation else null,
            )
        }
        val pdf = PdfDocument()
        try {
            PdfReport.write(
                document = pdf,
                numberTitle = "Test contact",
                calls = calls,
                fromMillis = null,
                toExclusiveMillis = null,
                reportTitle = "Synthetic PDF Test",
                displayName = "Me",
            )
            val output = ByteArrayOutputStream()
            pdf.writeTo(output)

            val pdfText = output.toByteArray().toString(Charsets.ISO_8859_1)
            val pageCount = Regex("/Type /Page\\b").findAll(pdfText).count()
            assertTrue("Expected a valid PDF header", pdfText.startsWith("%PDF-"))
            assertTrue("Long call list should span multiple pages", pageCount >= 2)
        } finally {
            pdf.close()
        }
    }
}
