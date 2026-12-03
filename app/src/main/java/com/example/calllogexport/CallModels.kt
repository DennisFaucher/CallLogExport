package com.example.calllogexport

import java.util.Locale

enum class CallType(val label: String) {
    INCOMING("Incoming"),
    OUTGOING("Outgoing"),
    MISSED("Missed"),
    VOICEMAIL("Voicemail"),
    REJECTED("Rejected"),
    BLOCKED("Blocked"),
    ANSWERED_EXTERNALLY("Answered elsewhere"),
    UNKNOWN("Unknown"),
}

data class CallLogEntry(
    val id: Long,
    val number: String,
    val cachedName: String?,
    val timestamp: Long,
    val durationSeconds: Long,
    val type: CallType,
    val location: String? = null,
)

data class CallNumber(
    val normalizedNumber: String,
    val displayNumber: String,
    val cachedName: String?,
    val callCount: Int,
    val latestDate: Long,
    val latestType: CallType,
)

data class ExportSnapshot(
    val number: CallNumber,
    val numberTitle: String,
    val calls: List<CallLogEntry>,
    val fromInclusive: Long?,
    val toExclusive: Long?,
    val reportTitle: String,
    val displayName: String,
)

fun mapCallType(rawType: Int): CallType = when (rawType) {
    1 -> CallType.INCOMING
    2 -> CallType.OUTGOING
    3 -> CallType.MISSED
    4 -> CallType.VOICEMAIL
    5 -> CallType.REJECTED
    6 -> CallType.BLOCKED
    7 -> CallType.ANSWERED_EXTERNALLY
    else -> CallType.UNKNOWN
}

fun filterCalls(
    calls: List<CallLogEntry>,
    fromInclusive: Long?,
    toExclusive: Long?,
): List<CallLogEntry> = calls
    .asSequence()
    .filter { fromInclusive == null || it.timestamp >= fromInclusive }
    .filter { toExclusive == null || it.timestamp < toExclusive }
    .sortedWith(compareBy<CallLogEntry> { it.timestamp }.thenBy { it.id })
    .toList()

fun createExportSnapshot(
    number: CallNumber,
    numberTitle: String,
    calls: List<CallLogEntry>,
    fromInclusive: Long?,
    toExclusive: Long?,
    reportTitle: String,
    displayName: String,
): ExportSnapshot = ExportSnapshot(
    number = number,
    numberTitle = numberTitle,
    calls = filterCalls(calls, fromInclusive, toExclusive),
    fromInclusive = fromInclusive,
    toExclusive = toExclusive,
    reportTitle = reportTitle,
    displayName = displayName,
)

fun formatDuration(totalSeconds: Long): String {
    val seconds = totalSeconds.coerceAtLeast(0)
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return when {
        hours > 0 -> "%dh %02dm %02ds".format(Locale.US, hours, minutes, secs)
        minutes > 0 -> "%dm %02ds".format(Locale.US, minutes, secs)
        else -> "%ds".format(Locale.US, secs)
    }
}

fun CallLogEntry.durationLabel(): String =
    if (durationSeconds > 0) formatDuration(durationSeconds) else "—"

fun totalDurationSeconds(calls: List<CallLogEntry>): Long =
    calls.sumOf { it.durationSeconds.coerceAtLeast(0) }

fun callNumberTitle(number: CallNumber, contactNames: Map<String, String>): String =
    contactNames[number.displayNumber]?.takeIf { it.isNotBlank() }
        ?: number.cachedName?.takeIf { it.isNotBlank() }
        ?: number.displayNumber.ifBlank { "Unknown number" }
