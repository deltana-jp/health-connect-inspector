package jp.co.deltana.hcinspector.feature.catalog

import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.time.TimeRangeFilter
import jp.co.deltana.hcinspector.healthconnect.HealthConnect
import jp.co.deltana.hcinspector.healthconnect.ProviderInfo
import jp.co.deltana.hcinspector.healthconnect.RecordPage
import jp.co.deltana.hcinspector.healthconnect.RecordType
import jp.co.deltana.hcinspector.healthconnect.RecordTypes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val steps = RecordTypes.find("Steps")!!
    private val latestTime = Instant.parse("2026-12-01T09:30:00Z")
    private val probedAt = Instant.parse("2026-12-02T10:50:00Z")
    private val latestSteps = StepsRecord(
        startTime = latestTime.minusSeconds(60),
        startZoneOffset = null,
        endTime = latestTime,
        endZoneOffset = null,
        count = 10,
        metadata = Metadata.manualEntry(),
    )
    private val hasSteps = ProbeResult.HasData(latestTime, latestSteps.metadata.dataOrigin.packageName)
    private val cache = MutableStateFlow<Map<RecordType, ProbeSnapshot>>(emptyMap())

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the catalog distinguishes missing permission, empty data, and available data`() = runTest(dispatcher) {
        val distance = RecordTypes.find("Distance")!!
        val weight = RecordTypes.find("Weight")!!
        val healthConnect = FakeHealthConnect(
            permissions = setOf(steps.readPermission, distance.readPermission),
            records = mapOf(steps to latestSteps),
        )
        var nextProbeTime = probedAt
        val viewModel = CatalogViewModel(healthConnect, cache) {
            nextProbeTime.also { nextProbeTime = it.plusSeconds(1) }
        }
        runCurrent()

        val results = viewModel.probeResults.value
        assertEquals(ProbeResult.NoPermission, results[weight]?.result)
        assertEquals(ProbeResult.Empty, results[distance]?.result)
        assertEquals(hasSteps, results[steps]?.result)
        assertEquals(
            RecordTypes.all.mapIndexed { index, type -> type to probedAt.plusSeconds(index.toLong()) }.toMap(),
            results.mapValues { it.value.probedAt },
        )
    }

    @Test
    fun `reopening the catalog probes a record type after permission is granted`() = runTest(dispatcher) {
        val stepsPermissionTypes = RecordTypes.all.filter { it.readPermission == steps.readPermission }
        val healthConnect = FakeHealthConnect(records = mapOf(steps to latestSteps))
        val firstViewModel = CatalogViewModel(healthConnect, cache) { probedAt }
        runCurrent()
        assertEquals(ProbeSnapshot(ProbeResult.NoPermission, probedAt), firstViewModel.probeResults.value[steps])
        assertEquals(emptyList<RecordType>(), healthConnect.latestRequests)

        healthConnect.permissions = setOf(steps.readPermission)
        val reprobedAt = probedAt.plusSeconds(60)
        val reopenedViewModel = CatalogViewModel(healthConnect, cache) { reprobedAt }
        runCurrent()

        assertEquals(ProbeSnapshot(hasSteps, reprobedAt), reopenedViewModel.probeResults.value[steps])
        val weight = RecordTypes.find("Weight")!!
        assertEquals(ProbeSnapshot(ProbeResult.NoPermission, probedAt), reopenedViewModel.probeResults.value[weight])
        assertEquals(stepsPermissionTypes, healthConnect.latestRequests)
    }

    @Test
    fun `reopening the catalog clears cached data after permission is revoked`() = runTest(dispatcher) {
        val stepsPermissionTypes = RecordTypes.all.filter { it.readPermission == steps.readPermission }
        val healthConnect = FakeHealthConnect(
            permissions = setOf(steps.readPermission),
            records = mapOf(steps to latestSteps),
        )
        val firstViewModel = CatalogViewModel(healthConnect, cache) { probedAt }
        runCurrent()
        assertEquals(ProbeSnapshot(hasSteps, probedAt), firstViewModel.probeResults.value[steps])

        healthConnect.permissions = emptySet()
        val reprobedAt = probedAt.plusSeconds(60)
        val reopenedViewModel = CatalogViewModel(healthConnect, cache) { reprobedAt }
        runCurrent()

        assertEquals(ProbeSnapshot(ProbeResult.NoPermission, reprobedAt), reopenedViewModel.probeResults.value[steps])
        assertEquals(stepsPermissionTypes, healthConnect.latestRequests)
    }

    @Test
    fun `a forced probe refreshes timestamps even when results are unchanged`() = runTest(dispatcher) {
        val healthConnect = FakeHealthConnect(records = emptyMap())
        var current = probedAt
        val viewModel = CatalogViewModel(healthConnect, cache) { current }
        runCurrent()
        val before = viewModel.probeResults.value

        current = probedAt.plusSeconds(60)
        viewModel.probeAll(force = true)
        runCurrent()

        assertEquals(before.mapValues { it.value.copy(probedAt = current) }, viewModel.probeResults.value)
        assertTrue(healthConnect.latestRequests.isEmpty())
    }

    private class FakeHealthConnect(
        var permissions: Set<String> = emptySet(),
        private val records: Map<RecordType, Record>,
    ) : HealthConnect {
        val latestRequests = mutableListOf<RecordType>()

        override fun sdkStatus(): Int = error("Unexpected SDK status check")

        override fun provider(): ProviderInfo? = error("Unexpected provider lookup")

        override suspend fun grantedPermissions(): Set<String> = permissions

        override suspend fun latest(type: RecordType): Record? {
            latestRequests += type
            if (type.readPermission !in permissions) throw SecurityException("Missing read permission")
            return records[type]
        }

        override suspend fun page(
            type: RecordType,
            range: TimeRangeFilter,
            token: String?,
            pageSize: Int,
        ): RecordPage = error("Unexpected page request")
    }
}
