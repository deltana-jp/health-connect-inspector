package jp.co.deltana.hcinspector.feature.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import jp.co.deltana.hcinspector.healthconnect.HealthConnect
import jp.co.deltana.hcinspector.healthconnect.RecordType
import jp.co.deltana.hcinspector.healthconnect.RecordTypes
import jp.co.deltana.hcinspector.healthconnect.primaryTime
import jp.co.deltana.hcinspector.util.catching
import jp.co.deltana.hcinspector.util.summary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

sealed interface ProbeResult {
    data object NoPermission : ProbeResult
    data object Empty : ProbeResult

    data class HasData(
        val latestTime: Instant?,
        val latestOrigin: String,
    ) : ProbeResult

    data class Error(val message: String) : ProbeResult
}

data class ProbeSnapshot(val result: ProbeResult, val probedAt: Instant)

class CatalogViewModel(
    private val healthConnect: HealthConnect,
    private val probeCache: MutableStateFlow<Map<RecordType, ProbeSnapshot>>,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {

    data class UiState(
        val probing: Boolean = false,
        val progress: Pair<Int, Int>? = null,
        val error: String? = null,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    /** Backed by the app-wide [probeCache], so results survive navigation. */
    val probeResults: StateFlow<Map<RecordType, ProbeSnapshot>> = probeCache.asStateFlow()

    init {
        probeAll(force = false)
    }

    fun probeAll(force: Boolean) {
        if (_state.value.probing) return
        _state.value = UiState(probing = true)
        viewModelScope.launch {
            val granted = catching { healthConnect.grantedPermissions() }.getOrElse { e ->
                _state.value = UiState(error = e.summary())
                return@launch
            }
            val cached = probeCache.value
            val targets = RecordTypes.all.filter { info ->
                if (force) return@filter true
                val prev = cached[info] ?: return@filter true
                val wasDenied = prev.result == ProbeResult.NoPermission
                val isDenied = info.readPermission !in granted
                // Re-probe entries whose cached result no longer matches current permission state.
                wasDenied != isDenied
            }
            targets.forEachIndexed { index, info ->
                _state.value = _state.value.copy(progress = (index + 1) to targets.size)
                val result = if (info.readPermission !in granted) {
                    ProbeResult.NoPermission
                } else {
                    probe(info)
                }
                val snapshot = ProbeSnapshot(result, now())
                probeCache.update { it + (info to snapshot) }
            }
            _state.value = UiState(probing = false)
        }
    }

    private suspend fun probe(type: RecordType): ProbeResult =
        catching { healthConnect.latest(type) }.fold(
            onSuccess = { record ->
                if (record == null) {
                    ProbeResult.Empty
                } else {
                    ProbeResult.HasData(record.primaryTime(), record.metadata.dataOrigin.packageName)
                }
            },
            onFailure = { e -> if (e is SecurityException) ProbeResult.NoPermission else ProbeResult.Error(e.summary()) },
        )
}
