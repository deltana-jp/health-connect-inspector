package jp.co.deltana.hcinspector.feature.records

import androidx.annotation.StringRes
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import jp.co.deltana.hcinspector.R
import jp.co.deltana.hcinspector.healthconnect.HealthConnect
import jp.co.deltana.hcinspector.healthconnect.RecordType
import jp.co.deltana.hcinspector.util.catching
import jp.co.deltana.hcinspector.util.summary
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

data class FetchedRecord(val record: Record, val fetchedAt: Instant)

enum class RangePreset(@param:StringRes val labelRes: Int) {
    H24(R.string.range_24h),
    D7(R.string.range_7d),
    D30(R.string.range_30d),
    ALL(R.string.range_all);

    fun toFilter(now: Instant): TimeRangeFilter = when (this) {
        H24 -> TimeRangeFilter.between(now.minus(Duration.ofHours(24)), now)
        D7 -> TimeRangeFilter.between(now.minus(Duration.ofDays(7)), now)
        D30 -> TimeRangeFilter.between(now.minus(Duration.ofDays(30)), now)
        ALL -> TimeRangeFilter.after(Instant.EPOCH)
    }
}

class RecordListViewModel(
    val type: RecordType,
    private val healthConnect: HealthConnect,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {

    data class UiState(
        val preset: RangePreset = RangePreset.D7,
        val records: List<FetchedRecord> = emptyList(),
        val nextPageToken: String? = null,
        val loading: Boolean = false,
        val error: String? = null,
        val originFilter: String? = null,
    ) {
        val origins: List<String>
            get() = records.map { it.record.metadata.dataOrigin.packageName }.distinct().sorted()

        val visibleRecords: List<FetchedRecord>
            get() = originFilter?.let { origin ->
                records.filter { it.record.metadata.dataOrigin.packageName == origin }
            } ?: records
    }

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state
    private var job: Job? = null
    private var timeRange: TimeRangeFilter? = null

    init { loadFirst() }

    fun setPreset(preset: RangePreset) {
        if (preset == _state.value.preset) return
        _state.update { it.copy(preset = preset) }
        loadFirst()
    }

    fun setOriginFilter(origin: String?) {
        _state.update { it.copy(originFilter = origin) }
    }

    fun loadFirst() {
        // A page token is only valid with the same time range as the first request, so pin it here.
        val range = _state.value.preset.toFilter(now())
        timeRange = range
        _state.update {
            it.copy(records = emptyList(), nextPageToken = null, loading = true, error = null)
        }
        load(range, token = null)
    }

    fun loadMore() {
        if (_state.value.loading) return
        val token = _state.value.nextPageToken ?: return
        val range = timeRange ?: return
        _state.update { it.copy(loading = true, error = null) }
        load(range, token)
    }

    private fun load(range: TimeRangeFilter, token: String?) {
        job?.cancel()
        job = viewModelScope.launch {
            val result = catching { healthConnect.page(type, range, token = token) }
            // Drop results that arrive after cancellation, even if the reader ignored it.
            ensureActive()
            result.fold(
                onSuccess = { page ->
                    val fetchedAt = now()
                    val fetchedRecords = page.records.map { FetchedRecord(it, fetchedAt) }
                    _state.update { current ->
                        current.copy(
                            records = if (token == null) fetchedRecords else current.records + fetchedRecords,
                            nextPageToken = page.nextPageToken,
                            loading = false,
                        )
                    }
                },
                onFailure = { error ->
                    _state.update { it.copy(loading = false, error = error.summary()) }
                },
            )
        }
    }
}
