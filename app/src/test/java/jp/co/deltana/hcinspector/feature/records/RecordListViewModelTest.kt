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
        val allRecords = listOf(first, second, third).map { FetchedRecord(it, now) }
        val origins = listOf("com.example.a", "com.example.z")
        runCurrent()
        healthConnect.requests.single().complete(first, second, third)
        runCurrent()

        assertEquals(origins, vm.state.value.origins)
        assertEquals(allRecords, vm.state.value.visibleRecords)

        vm.setOriginFilter("com.example.z")

        assertEquals(listOf(FetchedRecord(first, now), FetchedRecord(third, now)), vm.state.value.visibleRecords)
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
        assertEquals(listOf(FetchedRecord(expected, fetchedAt)), vm.state.value.records)
        assertFalse(vm.state.value.loading)
    }

    @Test
    fun `repeated load more calls fetch one page using the original range`() = runTest(dispatcher) {
        val healthConnect = FakeHealthConnect()
        var current = now
        val vm = RecordListViewModel(RecordTypes.find("Steps")!!, healthConnect) { current }
        runCurrent()
        assertTrue(vm.state.value.records.isEmpty())
        val first = record(1)
        val firstFetchedAt = now.plusSeconds(5)
        current = firstFetchedAt
        healthConnect.requests[0].complete(first, next = "page2")
        runCurrent()
        val firstEntry = FetchedRecord(first, firstFetchedAt)
        assertEquals(listOf(firstEntry), vm.state.value.records)

        current = now.plusSeconds(3600)
        vm.loadMore()
        vm.loadMore()
        runCurrent()
        assertEquals(2, healthConnect.requests.size)
        assertSame(healthConnect.requests[0].range, healthConnect.requests[1].range)
        assertEquals("page2", healthConnect.requests[1].token)
        assertEquals(listOf(firstEntry), vm.state.value.records)

        val second = record(2)
        val secondFetchedAt = current.plusSeconds(5)
        current = secondFetchedAt
        healthConnect.requests[1].complete(second)
        runCurrent()

        assertEquals(listOf(firstEntry, FetchedRecord(second, secondFetchedAt)), vm.state.value.records)
        assertNull(vm.state.value.nextPageToken)
    }

    @Test
    fun `exports retain each page's fetch time before and after origin filtering`() = runTest(dispatcher) {
        val healthConnect = FakeHealthConnect()
        val firstFetchedAt = now.plusSeconds(3600)
        val secondFetchedAt = firstFetchedAt.plusSeconds(3600)
        val clock = listOf(now, firstFetchedAt, secondFetchedAt).iterator()
        val vm = RecordListViewModel(RecordTypes.find("Steps")!!, healthConnect) { clock.next() }
        val first = recordFrom(10, "com.example.a")
        val excluded = recordFrom(20, "com.example.b")
        val second = recordFrom(30, "com.example.a")

        runCurrent()
        healthConnect.requests[0].complete(first, excluded, next = "page2")
        runCurrent()
        vm.loadMore()
        runCurrent()
        healthConnect.requests[1].complete(second)
        runCurrent()

        val firstEntry = FetchedRecord(first, firstFetchedAt)
        val excludedEntry = FetchedRecord(excluded, firstFetchedAt)
        val secondEntry = FetchedRecord(second, secondFetchedAt)
        assertEquals(listOf(firstEntry, excludedEntry, secondEntry), vm.state.value.records)
        val exportedAt = secondFetchedAt.plusSeconds(60)
        assertExportTimes(
            vm.state.value.visibleRecords,
            exportedAt,
            10L to firstFetchedAt,
            20L to firstFetchedAt,
            30L to secondFetchedAt,
        )

        vm.setOriginFilter("com.example.a")

        assertEquals(listOf(firstEntry, secondEntry), vm.state.value.visibleRecords)
        assertExportTimes(vm.state.value.visibleRecords, exportedAt, 10L to firstFetchedAt, 30L to secondFetchedAt)
    }

    private fun assertExportTimes(
        records: List<FetchedRecord>,
        exportedAt: Instant,
        vararg expected: Pair<Long, Instant>,
    ) {
        val json = RecordExport.recordsToJson("Steps", records, exportedAt)
        val jsonFields = json.lineSequence().filter {
            it.startsWith("      \"count\":") || it.startsWith("      \"fetchedAt\":")
        }.toList()
        assertEquals(expected.flatMap { (count, time) ->
            listOf("      \"count\": $count,", "      \"fetchedAt\": \"$time\"")
        }, jsonFields)

        val csvRows = RecordExport.recordsToCsv(records).removeSuffix("\r\n").split("\r\n")
        val header = csvRows.first().split(",")
        assertEquals("fetchedAt", header.last())
        val countIndex = header.indexOf("count")
        assertEquals(expected.map { (count, time) -> count.toString() to time.toString() }, csvRows.drop(1).map { row ->
            val fields = row.split(",")
            fields[countIndex] to fields.last()
        })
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
        assertTrue(vm.state.value.records.isEmpty())
        runCurrent()
        healthConnect.requests[1].continuation.resumeWithException(IllegalStateException("Previous page request failed"))
        runCurrent()

        assertTrue(vm.state.value.loading)
        assertNull(vm.state.value.error)
        assertTrue(vm.state.value.records.isEmpty())

        val expected = record(24)
        healthConnect.requests[2].complete(expected)
        runCurrent()
        assertEquals(listOf(FetchedRecord(expected, now)), vm.state.value.records)
    }

    @Test
    fun `a failed page request can be retried with the same token`() = runTest(dispatcher) {
        val healthConnect = FakeHealthConnect()
        var current = now
        val vm = RecordListViewModel(RecordTypes.find("Steps")!!, healthConnect) { current }
        runCurrent()
        val first = record(1)
        healthConnect.requests[0].complete(first, next = "page2")
        runCurrent()
        vm.loadMore()
        runCurrent()
        current = now.plusSeconds(5)
        healthConnect.requests[1].continuation.resumeWithException(IllegalStateException("Page request failed"))
        runCurrent()

        assertFalse(vm.state.value.loading)
        assertNotNull(vm.state.value.error)
        val firstEntry = FetchedRecord(first, now)
        assertEquals(listOf(firstEntry), vm.state.value.records)

        vm.loadMore()
        runCurrent()
        assertEquals("page2", healthConnect.requests[2].token)
        val second = record(2)
        healthConnect.requests[2].complete(second)
        runCurrent()

        assertEquals(listOf(firstEntry, FetchedRecord(second, current)), vm.state.value.records)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `refresh clears fetched records even if the first page fails`() = runTest(dispatcher) {
        val healthConnect = FakeHealthConnect()
        val vm = RecordListViewModel(RecordTypes.find("Steps")!!, healthConnect) { now }
        runCurrent()
        val first = record(1)
        healthConnect.requests[0].complete(first)
        runCurrent()
        assertEquals(listOf(FetchedRecord(first, now)), vm.state.value.records)

        vm.loadFirst()
        assertTrue(vm.state.value.records.isEmpty())
        runCurrent()
        healthConnect.requests[1].continuation.resumeWithException(IllegalStateException("Refresh failed"))
        runCurrent()

        assertNotNull(vm.state.value.error)
        assertTrue(vm.state.value.records.isEmpty())
    }
}
