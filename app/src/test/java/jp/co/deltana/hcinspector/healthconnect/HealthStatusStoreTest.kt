package jp.co.deltana.hcinspector.healthconnect

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@OptIn(ExperimentalCoroutinesApi::class)
class HealthStatusStoreTest {

    @Test
    fun `an unavailable SDK skips the permission check and finishes loading`() = runTest {
        val healthConnect = FakeHealthConnect(sdkStatus = HealthConnectClient.SDK_UNAVAILABLE)
        val store = HealthStatusStore(healthConnect, this)

        store.refresh()
        runCurrent()

        assertEquals(0, healthConnect.permissionChecks)
        assertFalse(store.state.value.sdkAvailable)
        assertFalse(store.state.value.loading)
    }

    @Test
    fun `an available SDK reports the provider and granted permissions`() = runTest {
        val provider = ProviderInfo("com.example.provider", "1.0")
        val granted = setOf("android.permission.health.READ_STEPS")
        val healthConnect = FakeHealthConnect(provider = provider) { granted }
        val store = HealthStatusStore(healthConnect, this)

        store.refresh()
        runCurrent()

        assertTrue(store.state.value.sdkAvailable)
        assertEquals(provider, store.state.value.provider)
        assertEquals(granted, store.state.value.granted)
        assertFalse(store.state.value.loading)
        assertNull(store.state.value.error)
    }

    @Test
    fun `a failed permission check clears the previous grants and reports the error`() = runTest {
        val granted = setOf("android.permission.health.READ_STEPS")
        var result = Result.success(granted)
        val healthConnect = FakeHealthConnect { result.getOrThrow() }
        val store = HealthStatusStore(healthConnect, this)
        store.refresh()
        runCurrent()
        assertEquals(granted, store.state.value.granted)

        result = Result.failure(SecurityException("Permission check failed"))
        store.refresh()
        runCurrent()

        assertEquals("SecurityException: Permission check failed", store.state.value.error)
        assertNull(store.state.value.granted)
        assertFalse(store.state.value.loading)
    }

    @Test
    fun `a late permission response cannot overwrite a newer refresh`() = runTest {
        val requests = mutableListOf<Continuation<Set<String>>>()
        val healthConnect = FakeHealthConnect {
            // Simulate a permission request that can respond after cancellation.
            suspendCoroutine { requests += it }
        }
        val store = HealthStatusStore(healthConnect, this)
        store.refresh()
        runCurrent()
        val firstRequest = requests.single()

        val latestGrants = setOf("android.permission.health.READ_HEART_RATE")
        val latestState = try {
            store.refresh()
            runCurrent()
            requests[1].resume(latestGrants)
            runCurrent()
            store.state.value
        } finally {
            firstRequest.resume(setOf("android.permission.health.READ_STEPS"))
            runCurrent()
        }

        assertEquals(latestGrants, latestState.granted)
        assertFalse(latestState.loading)
        assertEquals(latestState, store.state.value)
    }

    private class FakeHealthConnect(
        private val sdkStatus: Int = HealthConnectClient.SDK_AVAILABLE,
        private val provider: ProviderInfo? = null,
        private val readPermissions: suspend () -> Set<String> = { emptySet() },
    ) : HealthConnect {
        var permissionChecks = 0
            private set

        override fun sdkStatus(): Int = sdkStatus

        override fun provider(): ProviderInfo? = provider

        override suspend fun grantedPermissions(): Set<String> {
            permissionChecks++
            return readPermissions()
        }

        override suspend fun latest(type: RecordType): Record? = error("Unexpected latest record request")

        override suspend fun page(
            type: RecordType,
            range: TimeRangeFilter,
            token: String?,
            pageSize: Int,
        ): RecordPage = error("Unexpected page request")
    }
}
