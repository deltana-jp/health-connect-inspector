package jp.co.deltana.hcinspector.healthconnect

import androidx.health.connect.client.HealthConnectClient
import jp.co.deltana.hcinspector.util.catching
import jp.co.deltana.hcinspector.util.summary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HealthStatus(
    val sdkStatus: Int? = null,
    val provider: ProviderInfo? = null,
    val granted: Set<String>? = null,
    val loading: Boolean = true,
    val error: String? = null,
) {
    val sdkAvailable: Boolean get() = sdkStatus == HealthConnectClient.SDK_AVAILABLE
    val grantedCount: Int? get() = granted?.size
}

class HealthStatusStore(
    private val healthConnect: HealthConnect,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(HealthStatus())
    val state: StateFlow<HealthStatus> = _state.asStateFlow()
    private var job: Job? = null

    /** Re-reads SDK status, provider and grants. A newer call cancels an older one, so the last call wins. */
    fun refresh() {
        job?.cancel()
        job = null
        val status = healthConnect.sdkStatus()
        val provider = healthConnect.provider()
        if (status != HealthConnectClient.SDK_AVAILABLE) {
            _state.value = HealthStatus(sdkStatus = status, provider = provider, loading = false)
            return
        }
        // Keep the previous grants visible while reloading.
        _state.update { HealthStatus(sdkStatus = status, provider = provider, granted = it.granted, loading = true) }
        job = scope.launch {
            val result = catching { healthConnect.grantedPermissions() }
            ensureActive()
            _state.update { current ->
                result.fold(
                    onSuccess = { current.copy(granted = it, loading = false, error = null) },
                    onFailure = { current.copy(granted = null, loading = false, error = it.summary()) },
                )
            }
        }
    }
}
