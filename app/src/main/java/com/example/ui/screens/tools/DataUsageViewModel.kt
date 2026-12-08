package com.example.ui.screens.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.UsageRepository
import com.example.domain.model.VpnSessionRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

enum class UsageChartRange { DAILY, WEEKLY }

data class ChartBucket(
    val label: String,
    val totalBytes: Long
)

data class DataUsageUiState(
    val range: UsageChartRange = UsageChartRange.DAILY,
    val buckets: List<ChartBucket> = emptyList(),
    val sessions: List<VpnSessionRecord> = emptyList(),
    val totalBytes: Long = 0L
)

sealed interface DataUsageEvent {
    data class SelectRange(val range: UsageChartRange) : DataUsageEvent
    data object ClearHistory : DataUsageEvent
}

@HiltViewModel
class DataUsageViewModel @Inject constructor(
    private val usageRepository: UsageRepository
) : ViewModel() {

    private val _range = MutableStateFlow(UsageChartRange.DAILY)

    val uiState: StateFlow<DataUsageUiState> = combine(
        _range,
        usageRepository.sessions
    ) { range, sessions ->
        val buckets = buildBuckets(range, sessions)
        val total = sessions.sumOf { it.downloadBytes + it.uploadBytes }
        DataUsageUiState(
            range = range,
            buckets = buckets,
            sessions = sessions,
            totalBytes = total
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DataUsageUiState())

    fun onEvent(event: DataUsageEvent) {
        when (event) {
            is DataUsageEvent.SelectRange -> _range.value = event.range
            DataUsageEvent.ClearHistory -> viewModelScope.launch { usageRepository.clearHistory() }
        }
    }

    private fun buildBuckets(range: UsageChartRange, sessions: List<VpnSessionRecord>): List<ChartBucket> {
        val cal = Calendar.getInstance()
        return when (range) {
            UsageChartRange.DAILY -> {
                val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
                (6 downTo 0).map { daysAgo ->
                    val c = cal.clone() as Calendar
                    c.add(Calendar.DAY_OF_YEAR, -daysAgo)
                    c.set(Calendar.HOUR_OF_DAY, 0)
                    c.set(Calendar.MINUTE, 0)
                    c.set(Calendar.SECOND, 0)
                    val start = c.timeInMillis
                    val end = start + 86_400_000L
                    val sum = sessions.filter { it.startedAtMillis in start until end }
                        .sumOf { it.downloadBytes + it.uploadBytes }
                    ChartBucket(dayFmt.format(Date(start)), sum)
                }
            }
            UsageChartRange.WEEKLY -> {
                (3 downTo 0).map { weeksAgo ->
                    val c = cal.clone() as Calendar
                    c.add(Calendar.WEEK_OF_YEAR, -weeksAgo)
                    val end = c.timeInMillis
                    val start = end - 7L * 86_400_000L
                    val sum = sessions.filter { it.startedAtMillis in start..end }
                        .sumOf { it.downloadBytes + it.uploadBytes }
                    ChartBucket("W${4 - weeksAgo}", sum)
                }
            }
        }
    }
}
