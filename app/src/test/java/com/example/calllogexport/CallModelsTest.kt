package com.example.calllogexport

import org.junit.Assert.assertEquals
import org.junit.Test

class CallModelsTest {
    private val calls = listOf(
        CallLogEntry(3, "+15550000000", null, 300, 0, CallType.MISSED),
        CallLogEntry(1, "+15550000000", null, 100, 30, CallType.INCOMING),
        CallLogEntry(2, "+15550000000", null, 200, 125, CallType.OUTGOING),
    )

    private val number = CallNumber(
        normalizedNumber = "+15550000000",
        displayNumber = "+15550000000",
        cachedName = null,
        callCount = 3,
        latestDate = 300,
        latestType = CallType.MISSED,
    )

    @Test
    fun filtersStartInclusiveAndEndExclusiveAndSortsChronologically() {
        val result = filterCalls(calls, fromInclusive = 100, toExclusive = 300)
        assertEquals(listOf(1L, 2L), result.map { it.id })
    }

    @Test
    fun nullBoundsKeepAllCallsChronologically() {
        assertEquals(listOf(1L, 2L, 3L), filterCalls(calls, null, null).map { it.id })
    }

    @Test
    fun snapshotFiltersBeforeSaveAndRetainsRange() {
        val snapshot = createExportSnapshot(
            number = number,
            numberTitle = "Alex Example",
            calls = calls,
            fromInclusive = 150,
            toExclusive = 301,
            reportTitle = "Filtered calls",
            displayName = "Dennis",
        )

        assertEquals(listOf(2L, 3L), snapshot.calls.map { it.id })
        assertEquals("Alex Example", snapshot.numberTitle)
        assertEquals(150L, snapshot.fromInclusive)
        assertEquals(301L, snapshot.toExclusive)
    }

    @Test
    fun formatsDurations() {
        assertEquals("0s", formatDuration(0))
        assertEquals("45s", formatDuration(45))
        assertEquals("2m 05s", formatDuration(125))
        assertEquals("1h 01m 01s", formatDuration(3661))
    }

    @Test
    fun durationLabelHidesZeroDuration() {
        assertEquals("—", calls[0].durationLabel())
        assertEquals("30s", calls[1].durationLabel())
    }

    @Test
    fun sumsOnlyMatchesForTotalDuration() {
        assertEquals(155L, totalDurationSeconds(calls))
        assertEquals(125L, totalDurationSeconds(filterCalls(calls, fromInclusive = 150, toExclusive = 300)))
    }

    @Test
    fun mapsAndroidCallTypes() {
        assertEquals(CallType.INCOMING, mapCallType(1))
        assertEquals(CallType.OUTGOING, mapCallType(2))
        assertEquals(CallType.MISSED, mapCallType(3))
        assertEquals(CallType.VOICEMAIL, mapCallType(4))
        assertEquals(CallType.REJECTED, mapCallType(5))
        assertEquals(CallType.BLOCKED, mapCallType(6))
        assertEquals(CallType.ANSWERED_EXTERNALLY, mapCallType(7))
        assertEquals(CallType.UNKNOWN, mapCallType(99))
    }

    @Test
    fun resolvesNumberTitlePreferringContactThenCachedThenNumber() {
        val withCached = number.copy(cachedName = "Cached Name")
        assertEquals("Contact Name", callNumberTitle(withCached, mapOf("+15550000000" to "Contact Name")))
        assertEquals("Cached Name", callNumberTitle(withCached, emptyMap()))
        assertEquals("+15550000000", callNumberTitle(number, emptyMap()))
    }
}
