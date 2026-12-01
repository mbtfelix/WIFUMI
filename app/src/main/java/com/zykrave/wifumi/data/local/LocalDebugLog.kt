package com.zykrave.wifumi.data.local

import com.zykrave.wifumi.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DebugLogEntry(
    val timestamp: String,
    val tag: String,
    val message: String
)

/**
 * Strictly local on-device debug log ring buffer viewable & exportable by the user only.
 * Never uploaded anywhere.
 */
object LocalDebugLog {
    private const val MAX_ENTRIES = 250
    private val formatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val _entries = MutableStateFlow<List<DebugLogEntry>>(emptyList())
    val entries: StateFlow<List<DebugLogEntry>> = _entries.asStateFlow()

    fun log(tag: String, message: String) {
        if (!BuildConfig.DEBUG && tag == "VERBOSE") return
        val entry = DebugLogEntry(
            timestamp = formatter.format(Date()),
            tag = tag,
            message = message
        )
        val next = (_entries.value + entry).takeLast(MAX_ENTRIES)
        _entries.value = next
    }

    fun clear() {
        _entries.value = emptyList()
    }

    fun exportText(): String {
        return _entries.value.joinToString("\n") { "[${it.timestamp}] [${it.tag}] ${it.message}" }
    }
}
