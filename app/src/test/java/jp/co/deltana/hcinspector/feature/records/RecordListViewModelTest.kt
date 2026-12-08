package jp.co.deltana.hcinspector.feature.records

import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.time.TimeRangeFilter
import jp.co.deltana.hcinspector.healthconnect.HealthConnect
import jp.co.deltana.hcinspector.healthconnect.ProviderInfo
import jp.co.deltana.hcinspector.healthconnect.RecordPage
import jp.co.deltana.hcinspector.healthconnect.RecordType
import jp.co.deltana.hcinspector.healthconnect.RecordTypes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import kotlin.coroutines.Continuation
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine
import kotlin.reflect.full.primaryConstructor

@OptIn(ExperimentalCoroutinesApi::class)
class RecordListViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val now = Instant.parse("2026-10-13T00:00:00Z")

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class Pending(
        val range: TimeRangeFilter,
        val token: String?,
        val job: Job,
        val continuation: Continuation<RecordPage>,
    ) {
        fun complete(vararg records: Record, next: String? = null) =
            continuation.resume(RecordPage(records.toList(), next))
    }

    private class FakeHealthConnect : HealthConnect {
        val requests = mutableListOf<Pending>()

        override fun sdkStatus(): Int = error("Unexpected SDK status check")

        override fun provider(): ProviderInfo? = error("Unexpected provider lookup")

        override suspend fun grantedPermissions(): Set<String> = error("Unexpected permission check")

        override suspend fun latest(type: RecordType): Record? = error("Unexpected latest record request")

        override suspend fun page(
            type: RecordType,
            range: TimeRangeFilter,
            token: String?,
            pageSize: Int,
        ): RecordPage {
            val job = coroutineContext[Job]!!
            // Simulate an SDK request that can respond after cancellation.
            return suspendCoroutine { requests += Pending(range, token, job, it) }
        }
    }

    private fun record(count: Long, metadata: Metadata = Metadata.manualEntry()) = StepsRecord(
        startTime = now.minusSeconds(60),
        startZoneOffset = null,
        endTime = now,
        endZoneOffset = null,
        count = count,
        metadata = metadata,
    )

    private fun recordFrom(count: Long, packageName: String): StepsRecord {
        // Health Connect sets the origin when reading a record. Its public factories use an empty origin.
        val metadata = Metadata::class.primaryConstructor!!.call(
            Metadata.RECORDING_METHOD_MANUAL_ENTRY,
            "steps-$count",
            DataOrigin(packageName),
            now,
            null,
            0L,
            null,
        )
        return record(count, metadata)
    }

    @Test
    fun `the origin list is sorted and unique and the filter can be cleared`() = runTest(dispatcher) {
        val healthConnect = FakeHealthConnect()
        val vm = RecordListViewModel(RecordTypes.find("Steps")!!, healthConnect) { now }
        val first = recordFrom(10, "com.example.z")
        val second = recordFrom(20, "com.example.a")
        val third = recordFrom(30, "com.example.z")
        val allRecords = listOf(first, second, third)
        val origins = listOf("com.example.a", "com.example.z")
        runCurrent()
        healthConnect.requests.single().complete(first, second, third)
        runCurrent()

        assertEquals(origins, vm.state.value.origins)
        assertEquals(allRecords, vm.state.value.visibleRecords)

        vm.setOriginFilter("com.example.z")

        assertEquals(listOf(first, third), vm.state.value.visibleRecords)
        assertEquals(origins, vm.state.value.origins)
        assertEquals(allRecords, vm.state.value.records)

        vm.setOriginFilter(null)

        assertEquals(allRecords, vm.state.value.visibleRecords)
    }

    @Test
    fun `changing the range cancels the old request and ignores its late result`() = runTest(dispatcher) {
        val healthConnect = FakeHealthConnect()
        var current = now
        val vm = RecordListViewModel(RecordTypes.find("Steps")!!, healthConnect) { current }
        runCurrent()

        vm.setPreset(RangePreset.D30)
        runCurrent()
        assertTrue(healthConnect.requests[0].job.isCancelled)

        val expected = record(30)
        val fetchedAt = now.plusSeconds(5)
        current = fetchedAt
        healthConnect.requests[1].complete(expected)
        runCurrent()
        current = now.plusSeconds(10)
        healthConnect.requests[0].complete(record(7))
        runCurrent()

        assertEquals(RangePreset.D30, vm.state.value.preset)
        assertEquals(listOf(expected), vm.state.value.records)
        assertEquals(fetchedAt, vm.state.value.fetchedAt)
        assertFalse(vm.state.value.loading)
    }

    @Test
    fun `repeated load more calls fetch one page using the original range`() = runTest(dispatcher) {
        val healthConnect = FakeHealthConnect()
        var current = now
        val vm = RecordListViewModel(RecordTypes.find("Steps")!!, healthConnect) { current }
        runCurrent()
        assertNull(vm.state.value.fetchedAt)
        val first = record(1)
        val firstFetchedAt = now.plusSeconds(5)
        current = firstFetchedAt
        healthConnect.requests[0].complete(first, next = "page2")
        runCurrent()
        assertEquals(firstFetchedAt, vm.state.value.fetchedAt)

        current = now.plusSeconds(3600)
        vm.loadMore()
        vm.loadMore()
        runCurrent()
        assertEquals(2, healthConnect.requests.size)
        assertSame(healthConnect.requests[0].range, healthConnect.requests[1].range)
        assertEquals("page2", healthConnect.requests[1].token)
        assertEquals(firstFetchedAt, vm.state.value.fetchedAt)

        val second = record(2)
        val secondFetchedAt = current.plusSeconds(5)
        current = secondFetchedAt
        healthConnect.requests[1].complete(second)
        runCurrent()

        assertEquals(listOf(first, second), vm.state.value.records)
        assertNull(vm.state.value.nextPageToken)
        assertEquals(secondFetchedAt, vm.state.value.fetchedAt)
    }

    @Test
    fun `changing the range clears old records and ignores a late pagination error`() = runTest(dispatcher) {
        val healthConnect = FakeHealthConnect()
        val vm = RecordListViewModel(RecordTypes.find("Steps")!!, healthConnect) { now }
        runCurrent()
        healthConnect.requests[0].complete(record(1), next = "page2")
        runCurrent()
        vm.loadMore()
        runCurrent()

        vm.setPreset(RangePreset.H24)
        assertNull(vm.state.value.fetchedAt)
        runCurrent()
        healthConnect.requests[1].continuation.resumeWithException(IllegalStateException("Previous page request failed"))
        runCurrent()

        assertTrue(vm.state.value.loading)
        assertNull(vm.state.value.error)
        assertTrue(vm.state.value.records.isEmpty())
        assertNull(vm.state.value.fetchedAt)

        val expected = record(24)
        healthConnect.requests[2].complete(expected)
        runCurrent()
        assertEquals(listOf(expected), vm.state.value.records)
    }

    @Test
    fun `a failed page request can be retried with the same token`() = runTest(dispatcher) {
        val healthConnect = FakeHealthConnect()
        var current = now
        val vm = RecordListViewModel(RecordTypes.find("Steps")!!, healthConnect) { current }
        runCurrent()
        healthConnect.requests[0].complete(record(1), next = "page2")
        runCurrent()
        vm.loadMore()
        runCurrent()
        current = now.plusSeconds(5)
        healthConnect.requests[1].continuation.resumeWithException(IllegalStateException("Page request failed"))
        runCurrent()

        assertFalse(vm.state.value.loading)
        assertNotNull(vm.state.value.error)
        assertEquals(now, vm.state.value.fetchedAt)

        vm.loadMore()
        runCurrent()
        assertEquals("page2", healthConnect.requests[2].token)
        healthConnect.requests[2].complete(record(2))
        runCurrent()

        assertEquals(2, vm.state.value.records.size)
        assertNull(vm.state.value.error)
        assertEquals(current, vm.state.value.fetchedAt)
    }

    @Test
    fun `refresh clears the fetch time even if the first page fails`() = runTest(dispatcher) {
        val healthConnect = FakeHealthConnect()
        val vm = RecordListViewModel(RecordTypes.find("Steps")!!, healthConnect) { now }
        runCurrent()
        healthConnect.requests[0].complete()
        runCurrent()
        assertEquals(now, vm.state.value.fetchedAt)

        vm.loadFirst()
        assertNull(vm.state.value.fetchedAt)
        runCurrent()
        healthConnect.requests[1].continuation.resumeWithException(IllegalStateException("Refresh failed"))
        runCurrent()

        assertNotNull(vm.state.value.error)
        assertNull(vm.state.value.fetchedAt)
    }
}
