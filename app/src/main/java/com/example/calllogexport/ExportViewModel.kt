package com.example.calllogexport

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class ExportViewModel : ViewModel() {
    var pendingExport: ExportSnapshot? = null
    var fromDate: Long? by mutableStateOf(null)
    var toDate: Long? by mutableStateOf(null)
}
