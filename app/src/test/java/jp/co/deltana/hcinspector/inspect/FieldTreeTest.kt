package jp.co.deltana.hcinspector.inspect

import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import jp.co.deltana.hcinspector.inspect.FieldNode.Branch.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class FieldTreeTest {

    private val start: Instant = Instant.parse("2026-08-01T00:00:00Z")
    private val end: Instant = Instant.parse("2026-08-01T01:00:00Z")

    private fun List<FieldNode>.node(name: String): FieldNode =
        firstOrNull { it.name == name } ?: error("field '$name' not found in ${map { it.name }}")

    @Test
    fun `steps expose scalar fields and nested metadata`() {
        val record = StepsRecord(
            startTime = start,
            startZoneOffset = ZoneOffset.UTC,
            endTime = end,
            endZoneOffset = ZoneOffset.UTC,
            count = 1234,
            metadata = Metadata.manualEntry(),
        )

        val nodes = FieldTree.dump(record)

        assertEquals(FieldNode.Leaf("count", 1234L, "Long"), nodes.node("count"))
        assertEquals(FieldNode.Leaf("startTime", start, "Instant"), nodes.node("startTime"))
        assertEquals(FieldNode.Leaf("endTime", end, "Instant"), nodes.node("endTime"))

        val metadata = nodes.node("metadata") as FieldNode.Branch
        assertEquals(Kind.OBJECT, metadata.kind)
        assertTrue(metadata.children.isNotEmpty())
        val recordingMethod = metadata.children.node("recordingMethod")
        assertEquals(
            FieldNode.Leaf(
                "recordingMethod",
                Metadata.RECORDING_METHOD_MANUAL_ENTRY,
                "Int",
                label = "3 (MANUAL_ENTRY)",
            ),
            recordingMethod,
        )
        assertEquals("3 (MANUAL_ENTRY)", recordingMethod.displayValue())
    }

    @Test
    fun `heart rate samples and device metadata expand into nested fields`() {
        val record = HeartRateRecord(
            startTime = start,
            startZoneOffset = ZoneOffset.UTC,
            endTime = end,
            endZoneOffset = ZoneOffset.UTC,
            samples = listOf(
                HeartRateRecord.Sample(time = start, beatsPerMinute = 61),
                HeartRateRecord.Sample(time = end, beatsPerMinute = 65),
            ),
            metadata = Metadata.autoRecorded(
                device = Device(manufacturer = "Google", model = "Pixel Watch 4", type = Device.TYPE_WATCH),
            ),
        )

        val nodes = FieldTree.dump(record)

        val samples = nodes.node("samples") as FieldNode.Branch
        assertEquals(Kind.LIST, samples.kind)
        assertEquals(2, samples.children.size)
        val first = samples.children.node("[0]") as FieldNode.Branch
        val second = samples.children.node("[1]") as FieldNode.Branch
        assertEquals(Kind.OBJECT, first.kind)
        assertEquals(Kind.OBJECT, second.kind)
        assertEquals(FieldNode.Leaf("beatsPerMinute", 61L, "Long"), first.children.node("beatsPerMinute"))
        assertEquals(FieldNode.Leaf("beatsPerMinute", 65L, "Long"), second.children.node("beatsPerMinute"))

        val metadata = nodes.node("metadata") as FieldNode.Branch
        val device = metadata.children.node("device") as FieldNode.Branch
        assertEquals(Kind.OBJECT, device.kind)
        assertEquals(FieldNode.Leaf("model", "Pixel Watch 4", "String"), device.children.node("model"))
        assertEquals(
            FieldNode.Leaf("type", Device.TYPE_WATCH, "Int", label = "${Device.TYPE_WATCH} (WATCH)"),
            device.children.node("type"),
        )
    }

    @Test
    fun `sleep sessions expose the title and expand sleep stages`() {
        val record = SleepSessionRecord(
            startTime = start,
            startZoneOffset = ZoneOffset.UTC,
            endTime = end,
            endZoneOffset = ZoneOffset.UTC,
            metadata = Metadata.unknownRecordingMethod(),
            title = "Sample sleep session",
            stages = listOf(
                SleepSessionRecord.Stage(start, end, SleepSessionRecord.STAGE_TYPE_DEEP),
            ),
        )

        val nodes = FieldTree.dump(record)

        assertEquals(FieldNode.Leaf("title", "Sample sleep session", "String"), nodes.node("title"))
        val stages = nodes.node("stages") as FieldNode.Branch
        assertEquals(Kind.LIST, stages.kind)
        assertEquals(1, stages.children.size)
        val stage = stages.children.node("[0]") as FieldNode.Branch
        assertEquals(Kind.OBJECT, stage.kind)
        assertEquals(
            FieldNode.Leaf("stage", SleepSessionRecord.STAGE_TYPE_DEEP, "Integer"),
            stage.children.node("stage"),
        )
    }

    @Test
    fun `empty lists are represented as list nodes`() {
        val record = SleepSessionRecord(
            startTime = start,
            startZoneOffset = ZoneOffset.UTC,
            endTime = end,
            endZoneOffset = ZoneOffset.UTC,
            metadata = Metadata.unknownRecordingMethod(),
        )

        val stages = FieldTree.dump(record).node("stages") as FieldNode.Branch

        assertEquals(Kind.LIST, stages.kind)
        assertEquals(emptyList<FieldNode>(), stages.children)
        assertEquals("size=0", stages.displayValue())
    }

    @Test
    fun `null properties are leaves without a type`() {
        val nodes = FieldTree.dump(Nested(null))
        val child = nodes.node("child")

        assertEquals(FieldNode.Leaf("child", value = null, type = null), child)
        assertEquals("null", child.displayValue())
    }

    @Test
    fun `properties that throw are marked as unavailable`() {
        val nodes = FieldTree.dump(Throwing())

        assertEquals(FieldNode.Leaf("fine", "ok", "String"), nodes.node("fine"))
        // Reflection can wrap the original exception in InvocationTargetException.
        val broken = nodes.node("broken") as FieldNode.Unreadable
        assertTrue(broken.reason, broken.reason.isNotBlank())
        assertEquals("<unavailable: ${broken.reason}>", broken.displayValue())
    }

    @Test
    fun `nested objects at the depth limit become string leaves`() {
        var root = Nested(null)
        repeat(7) { root = Nested(root) }

        var node = FieldTree.dump(root).node("child")
        repeat(6) {
            val branch = node as FieldNode.Branch
            assertEquals(Kind.OBJECT, branch.kind)
            node = branch.children.node("child")
        }

        assertEquals(FieldNode.Leaf("child", "nested value", "Nested"), node)
    }

    class Nested(val child: Nested?) {
        override fun toString(): String = "nested value"
    }

    @Suppress("unused")
    class Throwing {
        val fine: String = "ok"
        val broken: String get() = throw IllegalStateException("boom")
    }
}
