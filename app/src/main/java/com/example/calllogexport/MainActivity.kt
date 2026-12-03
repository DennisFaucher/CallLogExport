package com.example.calllogexport

import android.Manifest
import android.app.DatePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CallLogExportApp() }
    }
}

@Composable
private fun CallLogExportApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportViewModel: ExportViewModel = viewModel()
    val repository = remember { CallLogRepository(context.contentResolver, context.applicationContext) }
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var hasContactsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var askedPermission by remember { mutableStateOf(false) }
    var canRequestPermission by remember { mutableStateOf(true) }
    var askedContactsPermission by rememberSaveable { mutableStateOf(false) }
    var canRequestContactsPermission by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var didLoadNumbers by rememberSaveable { mutableStateOf(false) }
    var contactsLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val numbers = remember { mutableStateListOf<CallNumber>() }
    var contactNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var selected by remember { mutableStateOf<CallNumber?>(null) }
    var calls by remember { mutableStateOf<List<CallLogEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    val fromDate = exportViewModel.fromDate
    val toDate = exportViewModel.toDate
    var reportTitle by rememberSaveable { mutableStateOf("Call Log Record") }
    var displayName by rememberSaveable { mutableStateOf("Me") }
    var savedMessage by remember { mutableStateOf<String?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    fun loadContactNames(source: List<CallNumber>) {
        val addresses = source.map { it.displayNumber }.distinct()
        if (addresses.isEmpty()) {
            contactNames = emptyMap()
            return
        }
        contactsLoading = true
        scope.launch {
            try {
                contactNames = withContext(Dispatchers.IO) { repository.contactNames(addresses) }
            } catch (_: Exception) {
                contactNames = emptyMap()
            } finally {
                contactsLoading = false
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) ==
                    PackageManager.PERMISSION_GRANTED
                val contactsGranted =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
                        PackageManager.PERMISSION_GRANTED
                if (contactsGranted && !hasContactsPermission) loadContactNames(numbers.toList())
                if (!contactsGranted) contactNames = emptyMap()
                hasContactsPermission = contactsGranted
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun loadNumbers() {
        loading = true
        error = null
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { repository.numbers() }
                val resolvedNames = if (hasContactsPermission) {
                    withContext(Dispatchers.IO) {
                        repository.contactNames(result.map { it.displayNumber }.distinct())
                    }
                } else {
                    emptyMap()
                }
                numbers.clear()
                numbers.addAll(result)
                contactNames = resolvedNames
            } catch (_: SecurityException) {
                error = "Call log access is unavailable. Check the app permission in Settings."
            } catch (_: Exception) {
                error = "Couldn't read the call log from this device."
            } finally {
                loading = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        askedPermission = true
        canRequestPermission = (context as? android.app.Activity)
            ?.shouldShowRequestPermissionRationale(Manifest.permission.READ_CALL_LOG) ?: false
        if (!granted) error = "Call log access is needed to read and export calls."
    }
    val contactsPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasContactsPermission = granted
        askedContactsPermission = true
        canRequestContactsPermission = (context as? android.app.Activity)
            ?.shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS) ?: false
        if (granted) loadContactNames(numbers.toList()) else contactNames = emptyMap()
    }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri: Uri? ->
        val snapshot = exportViewModel.pendingExport
        if (uri == null) {
            exportViewModel.pendingExport = null
        } else if (snapshot == null) {
            error = "Export details were lost. Please select the number and date range again."
        } else if (snapshot.calls.isEmpty()) {
            exportViewModel.pendingExport = null
            error = "There are no calls in that date range."
        } else {
            error = null
            loading = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            val pdf = android.graphics.pdf.PdfDocument()
                            try {
                                PdfReport.write(
                                    document = pdf,
                                    numberTitle = snapshot.numberTitle,
                                    calls = snapshot.calls,
                                    fromMillis = snapshot.fromInclusive,
                                    toExclusiveMillis = snapshot.toExclusive,
                                    reportTitle = snapshot.reportTitle,
                                    displayName = snapshot.displayName,
                                )
                                pdf.writeTo(output)
                            } finally {
                                pdf.close()
                            }
                        } ?: throw java.io.IOException("Unable to open the selected file location.")
                    }
                    savedMessage = "PDF saved."
                } catch (_: Exception) {
                    error = "Couldn't save the PDF. Choose another location and try again."
                } finally {
                    exportViewModel.pendingExport = null
                    loading = false
                }
            }
        }
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission && (!didLoadNumbers || numbers.isEmpty()) && !loading) {
            didLoadNumbers = true
            loadNumbers()
        } else if (!hasPermission) {
            didLoadNumbers = false
        }
    }

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (!hasPermission) {
                PermissionScreen(
                    requested = askedPermission,
                    canRequest = canRequestPermission,
                    message = error,
                    onContinue = {
                        error = null
                        if (canRequestPermission) {
                            permissionLauncher.launch(Manifest.permission.READ_CALL_LOG)
                        } else {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                },
                            )
                        }
                    },
                )
            } else if (selected == null) {
                NumberScreen(
                    numbers = numbers.filter {
                        it.displayNumber.contains(query, true) ||
                            callNumberTitle(it, contactNames).contains(query, true) ||
                            it.cachedName?.contains(query, true) == true
                    },
                    query = query,
                    loading = loading,
                    contactsLoading = contactsLoading,
                    contactNames = contactNames,
                    contactsPermissionGranted = hasContactsPermission,
                    contactsPermissionAsked = askedContactsPermission,
                    canRequestContactsPermission = canRequestContactsPermission,
                    error = error,
                    onQueryChange = { query = it },
                    onReload = ::loadNumbers,
                    onShowContactNames = {
                        if (canRequestContactsPermission) {
                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                        } else {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                },
                            )
                        }
                    },
                    onSelect = { number ->
                        exportViewModel.fromDate = null
                        exportViewModel.toDate = null
                        calls = emptyList()
                        savedMessage = null
                        error = null
                        selected = number
                        loading = true
                        scope.launch {
                            try {
                                calls = withContext(Dispatchers.IO) {
                                    repository.calls(number.normalizedNumber)
                                }
                            } catch (_: Exception) {
                                error = "Couldn't load this phone number's call log."
                                selected = null
                            } finally {
                                loading = false
                            }
                        }
                    },
                )
            } else if (loading && calls.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("Loading calls for ${callNumberTitle(selected!!, contactNames)}…")
                }
            } else {
                ExportScreen(
                    number = selected!!,
                    numberTitle = callNumberTitle(selected!!, contactNames),
                    calls = calls,
                    fromDate = fromDate,
                    toDate = toDate,
                    reportTitle = reportTitle,
                    displayName = displayName,
                    loading = loading,
                    error = error,
                    savedMessage = savedMessage,
                    onFromDate = { exportViewModel.fromDate = it },
                    onToDate = { exportViewModel.toDate = it },
                    onTitle = { reportTitle = it },
                    onDisplayName = { displayName = it },
                    onPickNumber = {
                        selected = null
                        calls = emptyList()
                        error = null
                    },
                    onExport = { snapshot ->
                        exportViewModel.pendingExport = snapshot
                        val fileBase =
                            "CallLogExport-${snapshot.numberTitle.take(30).replace(Regex("[^A-Za-z0-9_-]"), "_")}"
                        saveLauncher.launch("$fileBase.pdf")
                    },
                )
            }
        }
    }
}

@Composable
private fun PermissionScreen(requested: Boolean, canRequest: Boolean, message: String?, onContinue: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("CallLogExport", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text(
            "Export a phone number's call log to PDF",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "CallLogExport reads your call history on this phone so you can pick a number and create a PDF. " +
                "Your call log is not uploaded.",
        )
        Spacer(Modifier.height(20.dp))
        if (message != null) Text(message, color = MaterialTheme.colorScheme.error)
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
            Text(
                when {
                    !canRequest && requested -> "Open app settings"
                    requested -> "Try permission again"
                    else -> "Continue"
                },
            )
        }
        Spacer(Modifier.height(10.dp))
        Text("Call log access is only used for this export workflow.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun NumberScreen(
    numbers: List<CallNumber>,
    query: String,
    loading: Boolean,
    contactsLoading: Boolean,
    contactNames: Map<String, String>,
    contactsPermissionGranted: Boolean,
    contactsPermissionAsked: Boolean,
    canRequestContactsPermission: Boolean,
    error: String?,
    onQueryChange: (String) -> Unit,
    onReload: () -> Unit,
    onShowContactNames: () -> Unit,
    onSelect: (CallNumber) -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 24.dp)) {
        Text("CallLogExport", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text("Pick a phone number", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            "Reads the call history exposed by Android.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Search names or numbers") },
            singleLine = true,
        )
        if (contactsPermissionGranted) {
            if (contactsLoading) Text("Matching saved contact names…", style = MaterialTheme.typography.bodySmall)
        } else {
            Text(
                if (contactsPermissionAsked) {
                    "Showing phone numbers. Contact access is optional."
                } else {
                    "Phone numbers are shown by default. Contact access is optional."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = onShowContactNames) {
                Text(
                    if (contactsPermissionAsked && !canRequestContactsPermission) {
                        "Enable names in app settings"
                    } else {
                        "Show contact names"
                    },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        if (loading) CircularProgressIndicator()
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
        if (!loading && numbers.isEmpty()) {
            Text(if (query.isBlank()) "No phone numbers were found in the call log." else "No numbers match your search.")
            if (error != null) OutlinedButton(onClick = onReload) { Text("Try again") }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(numbers, key = { it.normalizedNumber }) { number ->
                NumberRow(number, callNumberTitle(number, contactNames), onSelect)
            }
        }
    }
}

@Composable
private fun NumberRow(number: CallNumber, title: String, onSelect: (CallNumber) -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable { onSelect(number) }.padding(vertical = 14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(number.latestDate)),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (title != number.displayNumber) {
            Spacer(Modifier.height(2.dp))
            Text(number.displayNumber, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "${number.callCount} calls · Last: ${number.latestType.label}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        HorizontalDivider()
    }
}

@Composable
private fun ExportScreen(
    number: CallNumber,
    numberTitle: String,
    calls: List<CallLogEntry>,
    fromDate: Long?,
    toDate: Long?,
    reportTitle: String,
    displayName: String,
    loading: Boolean,
    error: String?,
    savedMessage: String?,
    onFromDate: (Long?) -> Unit,
    onToDate: (Long?) -> Unit,
    onTitle: (String) -> Unit,
    onDisplayName: (String) -> Unit,
    onPickNumber: () -> Unit,
    onExport: (ExportSnapshot) -> Unit,
) {
    val context = LocalContext.current
    val start = fromDate?.let(::startOfDay)
    val endExclusive = toDate?.let(::nextDayStart)
    val filtered = remember(calls, start, endExclusive) { filterCalls(calls, start, endExclusive) }
    val dateRangeLabel = if (start == null && endExclusive == null) {
        "All dates"
    } else {
        "${start?.let { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it)) } ?: "Beginning"}–" +
            "${endExclusive?.let { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it - 1)) } ?: "Present"}"
    }
    val availableRangeLabel = if (calls.isEmpty()) {
        "No accessible records"
    } else {
        val oldest = calls.minOf { it.timestamp }
        val newest = calls.maxOf { it.timestamp }
        "${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(oldest))}–" +
            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(newest))
    }
    LazyColumn(Modifier.fillMaxSize().padding(20.dp)) {
        item {
            Text(
                "Your call history stays on this phone. The PDF is created here; nothing is uploaded.",
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Includes call log records exposed by Android.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("STEP 1  Your calls are in", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Text(numberTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (numberTitle != number.displayNumber) {
                        Text(number.displayNumber, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Read on this phone. Nothing was uploaded.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onPickNumber) { Text("Pick a different phone number") }
                    Spacer(Modifier.height(10.dp))
                    Text("${calls.size} call records available from Android.")
                }
            }
            Spacer(Modifier.height(16.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("STEP 2  Pick the dates", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    DateField("From date (optional)", fromDate, context, onFromDate)
                    Spacer(Modifier.height(8.dp))
                    DateField("To date (optional)", toDate, context, onToDate)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = reportTitle,
                        onValueChange = onTitle,
                        label = { Text("Report title") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    )
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = onDisplayName,
                        label = { Text("Your name in the report") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    if (fromDate != null && toDate != null && startOfDay(toDate) < startOfDay(fromDate)) {
                        Text("The end date must be on or after the start date.", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("STEP 3  Download your PDF", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Text("PDF will contain ${filtered.size} of ${calls.size} available calls.")
                    Text("Date range: $dateRangeLabel", style = MaterialTheme.typography.bodySmall)
                    Text("Accessible call records span: $availableRangeLabel", style = MaterialTheme.typography.bodySmall)
                    if (filtered.isNotEmpty()) {
                        Text(
                            "Total call time in range: ${formatDuration(totalDurationSeconds(filtered))}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    filtered.take(8).forEach { call ->
                        Text(
                            "${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(call.timestamp))} · " +
                                "${call.type.label} · ${call.durationLabel()}",
                            maxLines = 2,
                        )
                        if (!call.location.isNullOrBlank()) {
                            Text(call.location, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    if (filtered.isEmpty()) {
                        Text("No call records are available in this date range.")
                    }
                    if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
                    if (savedMessage != null) Text(savedMessage, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onExport(
                                createExportSnapshot(
                                    number = number,
                                    numberTitle = numberTitle,
                                    calls = calls,
                                    fromInclusive = start,
                                    toExclusive = endExclusive,
                                    reportTitle = reportTitle,
                                    displayName = displayName,
                                ),
                            )
                        },
                        enabled = !loading && filtered.isNotEmpty() &&
                            !(fromDate != null && toDate != null && startOfDay(toDate) < startOfDay(fromDate)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (loading) "Working…" else "Save all ${filtered.size} calls to PDF")
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun DateField(label: String, value: Long?, context: android.content.Context, onDate: (Long?) -> Unit) {
    Column {
        Text(label)
        Spacer(Modifier.height(4.dp))
        OutlinedButton(
            onClick = {
                val calendar = Calendar.getInstance().apply { if (value != null) timeInMillis = value }
                DatePickerDialog(
                    context,
                    { _, year, month, day ->
                        val chosen = Calendar.getInstance().apply {
                            set(year, month, day, 0, 0, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        onDate(chosen.timeInMillis)
                    },
                    calendar.get(Calendar.YEAR),
                    calendar.get(Calendar.MONTH),
                    calendar.get(Calendar.DAY_OF_MONTH),
                ).show()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                value?.let { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it)) }
                    ?: "No date selected",
                modifier = Modifier.weight(1f),
            )
            if (value != null) Text("×", Modifier.clickable { onDate(null) })
        }
    }
}

private fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = millis
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun nextDayStart(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = startOfDay(millis)
    add(Calendar.DAY_OF_MONTH, 1)
}.timeInMillis
