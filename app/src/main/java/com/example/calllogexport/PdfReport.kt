package com.example.calllogexport

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.text.DateFormat
import java.util.Date
import java.util.TimeZone

object PdfReport {
    private const val PAGE_WIDTH = 612
    private const val PAGE_HEIGHT = 792
    private const val MARGIN = 40f
    private const val DETAIL_X = 375f
    private const val DETAIL_WIDTH = PAGE_WIDTH - MARGIN - DETAIL_X

    fun write(
        document: PdfDocument,
        numberTitle: String,
        calls: List<CallLogEntry>,
        fromMillis: Long?,
        toExclusiveMillis: Long?,
        reportTitle: String,
        displayName: String,
        zone: TimeZone = TimeZone.getDefault(),
    ) {
        val heading = textPaint(18f, bold = true)
        val regular = textPaint(9.5f)
        val small = textPaint(8.5f)
        val bold = textPaint(9.5f, bold = true)
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD1D8.toInt()
            strokeWidth = 0.7f
            style = Paint.Style.STROKE
        }

        var pageNumber = 0
        var page: PdfDocument.Page? = null
        var canvas = null as android.graphics.Canvas?
        var y = 0f

        fun startPage(first: Boolean) {
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page!!.canvas
            y = MARGIN
            if (first) {
                canvas!!.drawText(reportTitle.ifBlank { "Call Log Record" }, MARGIN, y + 18f, heading)
                y += 38f
                canvas!!.drawText(
                    "Call log between ${displayName.ifBlank { "Me" }} and $numberTitle",
                    MARGIN,
                    y,
                    regular,
                )
                y += 22f
                val dateRange = when {
                    fromMillis == null && toExclusiveMillis == null -> "All dates"
                    else -> "${fromMillis?.let { formatDate(it, zone) } ?: "Beginning"} to " +
                        "${toExclusiveMillis?.let { formatDate(it - 1, zone) } ?: "Present"}"
                }
                listOf(
                    "Contact               $numberTitle",
                    "Date range            $dateRange",
                    "Calls                 ${calls.size}",
                    "Total duration        ${formatDuration(totalDurationSeconds(calls))}",
                    "Times shown in        ${zone.id}",
                    "Generated             ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date())}",
                    "Coverage              Call log records exposed by Android",
                ).forEach { line ->
                    canvas!!.drawText(line, MARGIN, y, regular)
                    y += 15f
                }
                y += 10f
            }
            drawTableHeader(canvas!!, y, bold, rulePaint)
            y += 18f
        }

        fun finishPage() {
            val footer = small
            canvas!!.drawLine(MARGIN, PAGE_HEIGHT - 34f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 34f, rulePaint)
            canvas!!.drawText(
                "Prepared from the call log selected on this device. Check against the original.",
                MARGIN,
                PAGE_HEIGHT - 20f,
                footer,
            )
            canvas!!.drawText("Page $pageNumber", PAGE_WIDTH - MARGIN - 42f, PAGE_HEIGHT - 20f, footer)
            document.finishPage(page!!)
        }

        startPage(first = true)
        calls.forEachIndexed { index, call ->
            val date = DateFormat.getDateInstance(DateFormat.MEDIUM).apply { timeZone = zone }
                .format(Date(call.timestamp))
            val time = DateFormat.getTimeInstance(DateFormat.SHORT).apply { timeZone = zone }
                .format(Date(call.timestamp))
            val dateLines = wrap("$date\n$time", 150f, small)
            val typeLines = wrap(call.type.label, 88f, bold)
            val durationLines = wrap(call.durationLabel(), 70f, regular)
            val details = call.location?.takeIf { it.isNotBlank() } ?: " "
            val detailLines = wrap(details, DETAIL_WIDTH, regular)
            val lineCount = maxOf(dateLines.size, typeLines.size, durationLines.size, detailLines.size)
            var lineOffset = 0
            while (lineOffset < lineCount) {
                if (y + 24f > PAGE_HEIGHT - 45f) {
                    finishPage()
                    startPage(first = false)
                }
                val availableLines = ((PAGE_HEIGHT - 45f - y - 12f) / 12f).toInt().coerceAtLeast(1)
                val linesThisPage = minOf(availableLines, lineCount - lineOffset)
                if (lineOffset == 0) {
                    val indexPaint = small.apply { textAlign = Paint.Align.RIGHT }
                    canvas!!.drawText((index + 1).toString(), 36f, y + 10f, indexPaint)
                    indexPaint.textAlign = Paint.Align.LEFT
                    dateLines.forEachIndexed { line, value ->
                        canvas!!.drawText(value, 48f, y + 10f + line * 12f, small)
                    }
                    typeLines.forEachIndexed { line, value ->
                        canvas!!.drawText(value, 205f, y + 10f + line * 12f, bold)
                    }
                    durationLines.forEachIndexed { line, value ->
                        canvas!!.drawText(value, 300f, y + 10f + line * 12f, regular)
                    }
                }
                for (line in lineOffset until lineOffset + linesThisPage) {
                    detailLines.getOrNull(line)?.let {
                        canvas!!.drawText(it, DETAIL_X, y + 10f + (line - lineOffset) * 12f, regular)
                    }
                }
                y += linesThisPage * 12f + 12f
                canvas!!.drawLine(MARGIN, y - 3f, PAGE_WIDTH - MARGIN, y - 3f, rulePaint)
                lineOffset += linesThisPage
            }
        }
        finishPage()
    }

    private fun drawTableHeader(canvas: android.graphics.Canvas, y: Float, paint: Paint, rule: Paint) {
        canvas.drawRect(
            MARGIN,
            y - 12f,
            PAGE_WIDTH - MARGIN,
            y + 5f,
            Paint().apply { color = 0xFFF0F2F5.toInt() },
        )
        canvas.drawText("#", 44f, y, paint)
        canvas.drawText("Date and time", 48f, y, paint)
        canvas.drawText("Type", 205f, y, paint)
        canvas.drawText("Duration", 300f, y, paint)
        canvas.drawText("Location / notes", DETAIL_X, y, paint)
        canvas.drawLine(MARGIN, y + 7f, PAGE_WIDTH - MARGIN, y + 7f, rule)
    }

    private fun textPaint(size: Float, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        color = 0xFF20242A.toInt()
        typeface = if (bold) {
            Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        } else {
            Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
    }

    private fun wrap(text: String, width: Float, paint: Paint): List<String> {
        val result = mutableListOf<String>()
        text.split('\n').forEach { paragraph ->
            if (paragraph.isEmpty()) {
                result += " "
            } else {
                var remaining = paragraph
                while (remaining.isNotEmpty()) {
                    val count = paint.breakText(remaining, true, width, null).coerceAtLeast(1)
                    var end = count
                    if (count < remaining.length) {
                        val space = remaining.lastIndexOf(' ', count - 1)
                        if (space > 0) end = space
                    }
                    result += remaining.substring(0, end).trimEnd()
                    remaining = remaining.substring(end).trimStart()
                }
            }
        }
        return result.ifEmpty { listOf("") }
    }

    private fun formatDate(millis: Long, zone: TimeZone): String =
        DateFormat.getDateInstance(DateFormat.MEDIUM).apply { timeZone = zone }.format(Date(millis))
}
