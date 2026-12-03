package com.example.calllogexport

import android.content.ContentResolver
import android.content.Context
import android.provider.CallLog
import android.provider.ContactsContract
import android.telephony.PhoneNumberUtils

class CallLogRepository(private val resolver: ContentResolver, private val context: Context) {
    fun numbers(): List<CallNumber> {
        val groups = LinkedHashMap<String, MutableNumberGroup>()
        readCalls().forEach { entry ->
            val key = normalizedKey(entry.number)
            if (key.isBlank()) return@forEach
            val group = groups.getOrPut(key) {
                MutableNumberGroup(
                    normalizedNumber = key,
                    displayNumber = entry.number,
                    cachedName = entry.cachedName,
                    latestDate = entry.timestamp,
                    latestType = entry.type,
                )
            }
            group.callCount++
            if (entry.timestamp >= group.latestDate) {
                group.latestDate = entry.timestamp
                group.latestType = entry.type
                group.displayNumber = entry.number
            }
            if (group.cachedName.isNullOrBlank() && !entry.cachedName.isNullOrBlank()) {
                group.cachedName = entry.cachedName
            }
        }
        return groups.values
            .map { group ->
                CallNumber(
                    normalizedNumber = group.normalizedNumber,
                    displayNumber = group.displayNumber,
                    cachedName = group.cachedName,
                    callCount = group.callCount,
                    latestDate = group.latestDate,
                    latestType = group.latestType,
                )
            }
            .sortedByDescending { it.latestDate }
    }

    fun calls(normalizedNumber: String): List<CallLogEntry> = readCalls()
        .filter { normalizedKey(it.number) == normalizedNumber }
        .sortedWith(compareBy<CallLogEntry> { it.timestamp }.thenBy { it.id })

    fun contactNames(addresses: Collection<String>): Map<String, String> {
        if (addresses.isEmpty()) return emptyMap()
        val phoneContacts = mutableListOf<Pair<String, String>>()
        resolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ),
            null,
            null,
            null,
        )?.use { cursor ->
            val numberCol = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val nameCol = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val number = cursor.getString(numberCol).orEmpty()
                val name = cursor.getString(nameCol).orEmpty()
                if (number.isNotBlank() && name.isNotBlank()) phoneContacts += number to name
            }
        }
        val namesByNormalizedNumber = phoneContacts.associateBy(
            keySelector = { PhoneNumberUtils.normalizeNumber(it.first) },
            valueTransform = { it.second },
        )
        return addresses.distinct().mapNotNull { address ->
            val normalized = PhoneNumberUtils.normalizeNumber(address)
            val name = namesByNormalizedNumber[normalized]
                ?: phoneContacts.firstOrNull { PhoneNumberUtils.compare(context, address, it.first) }?.second
            name?.let { address to it }
        }.toMap()
    }

    private fun readCalls(): List<CallLogEntry> {
        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION,
            CallLog.Calls.TYPE,
            CallLog.Calls.GEOCODED_LOCATION,
        )
        val result = mutableListOf<CallLogEntry>()
        resolver.query(
            CallLog.Calls.CONTENT_URI,
            projection,
            null,
            null,
            "${CallLog.Calls.DATE} DESC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(CallLog.Calls._ID)
            val numberCol = cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
            val nameCol = cursor.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
            val dateCol = cursor.getColumnIndexOrThrow(CallLog.Calls.DATE)
            val durationCol = cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION)
            val typeCol = cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE)
            val locationCol = cursor.getColumnIndex(CallLog.Calls.GEOCODED_LOCATION)
            while (cursor.moveToNext()) {
                val number = cursor.getString(numberCol).orEmpty()
                if (number.isBlank()) continue
                result += CallLogEntry(
                    id = cursor.getLong(idCol),
                    number = number,
                    cachedName = cursor.getString(nameCol)?.takeIf { it.isNotBlank() },
                    timestamp = cursor.getLong(dateCol),
                    durationSeconds = cursor.getLong(durationCol),
                    type = mapCallType(cursor.getInt(typeCol)),
                    location = if (locationCol >= 0) {
                        cursor.getString(locationCol)?.takeIf { it.isNotBlank() }
                    } else {
                        null
                    },
                )
            }
        }
        return result
    }

    private fun normalizedKey(number: String): String {
        val normalized = PhoneNumberUtils.normalizeNumber(number)
        return normalized.ifBlank { number.trim() }
    }

    private class MutableNumberGroup(
        val normalizedNumber: String,
        var displayNumber: String,
        var cachedName: String?,
        var callCount: Int = 0,
        var latestDate: Long,
        var latestType: CallType,
    )
}
