package jp.co.deltana.hcinspector.feature.records

import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Metadata
import jp.co.deltana.hcinspector.feature.records.RecordExport.FetchedRecordNodes
import jp.co.deltana.hcinspector.inspect.FieldNode
import jp.co.deltana.hcinspector.inspect.FieldNode.Branch.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class RecordExportTest {

    private val exportedAt: Instant = Instant.parse("2026-12-02T10:55:00Z")
    private val fetchedAt: Instant = Instant.parse("2026-12-02T10:50:00Z")
    private val laterFetchedAt: Instant = Instant.parse("2026-12-02T10:52:00Z")
    private val start: Instant = Instant.parse("2026-12-01T09:00:00Z")
    private val end: Instant = Instant.parse("2026-12-01T09:30:00Z")

    private fun leaf(name: String, value: String) = FieldNode.Leaf(name, value, "String")

    private fun obj(name: String, vararg children: FieldNode) =
        FieldNode.Branch(name, "Obj", Kind.OBJECT, children.toList())

    private fun list(name: String, vararg children: FieldNode) =
        FieldNode.Branch(name, "ArrayList", Kind.LIST, children.toList())

    private fun steps(count: Long) = StepsRecord(
        startTime = start,
        startZoneOffset = ZoneOffset.UTC,
        endTime = end,
        endZoneOffset = ZoneOffset.UTC,
        count = count,
        metadata = Metadata.manualEntry(),
    )

    @Test
    fun `field nodes preserve numbers, booleans, strings, and nulls in JSON`() {
        val nodes = listOf(
            FieldNode.Leaf("count", 1234L, "Long"),
            FieldNode.Leaf("ratio", 0.5, "Double"),
            FieldNode.Leaf("big", 1.0E10, "Double"),
            FieldNode.Leaf("flag", true, "Boolean"),
            leaf("title", "42"),
            FieldNode.Leaf(
                "recordingMethod",
                Metadata.RECORDING_METHOD_MANUAL_ENTRY,
                "Int",
                label = "3 (MANUAL_ENTRY)",
            ),
            FieldNode.Leaf("nan", Double.NaN, "Double"),
            FieldNode.Leaf("missing", null, null),
            leaf("literalNull", "null"),
            list("empty"),
            FieldNode.Branch("map", "LinkedHashMap", Kind.MAP, listOf(leaf("k", "v"))),
            FieldNode.Branch("emptyMap", "EmptyMap", Kind.MAP, emptyList()),
            FieldNode.Unreadable("broken", "IllegalStateException"),
        )
        val json = RecordExport.nodesToJson("Test", listOf(FetchedRecordNodes(nodes, fetchedAt)), exportedAt)
        val expected = """
            {
              "recordType": "Test",
              "exportedAt": "2026-12-02T10:55:00Z",
              "count": 1,
              "records": [
                {
                  "count": 1234,
                  "ratio": 0.5,
                  "big": 1.0E10,
                  "flag": true,
                  "title": "42",
                  "recordingMethod": "3 (MANUAL_ENTRY)",
                  "nan": "NaN",
                  "missing": null,
                  "literalNull": "null",
                  "empty": [],
                  "map": {
                    "k": "v"
                  },
                  "emptyMap": {},
                  "broken": "<unavailable: IllegalStateException>",
                  "fetchedAt": "2026-12-02T10:50:00Z"
                }
              ]
            }
        """.trimIndent()
        assertEquals(expected, json)
    }

    @Test
    fun `JSON preserves existing fetchedAt values including null`() {
        val records = listOf(
            FetchedRecordNodes(listOf(leaf("fetchedAt", "record value")), fetchedAt),
            FetchedRecordNodes(listOf(FieldNode.Leaf("fetchedAt", null, null)), laterFetchedAt),
        )
        val json = RecordExport.nodesToJson("Test", records, exportedAt)
        assertEquals(
            listOf("      \"fetchedAt\": \"record value\"", "      \"fetchedAt\": null"),
            json.lineSequence().filter { it.trimStart().startsWith("\"fetchedAt\":") }.toList(),
        )
    }

    @Test
    fun `JSON export writes an empty array when there are no records`() {
        val expected = """
            {
              "recordType": "Steps",
              "exportedAt": "2026-12-02T10:55:00Z",
              "count": 0,
              "records": []
            }
        """.trimIndent()
        assertEquals(expected, RecordExport.recordsToJson("Steps", emptyList(), exportedAt))
    }

    @Test
    fun `JSON export includes nested record metadata`() {
        val json = RecordExport.recordsToJson("Steps", listOf(FetchedRecord(steps(1234), fetchedAt)), exportedAt)

        assertTrue(json, json.contains("\"fetchedAt\": \"$fetchedAt\""))
        assertTrue(json, json.contains("\"count\": 1234"))
        assertTrue(json, json.contains("\"startTime\": \"2026-12-01T09:00:00Z\""))
        assertTrue(json, json.contains("\"metadata\": {"))
        assertTrue(json, json.contains("\"dataOrigin\": {"))
        assertTrue(json, json.contains("MANUAL_ENTRY"))
    }

    @Test
    fun `JSON exports empty sleep stages as an empty array`() {
        val record = SleepSessionRecord(
            startTime = start,
            startZoneOffset = ZoneOffset.UTC,
            endTime = end,
            endZoneOffset = ZoneOffset.UTC,
            metadata = Metadata.manualEntry(),
        )
        val json = RecordExport.recordToJson(record)
        assertTrue(json, json.contains("\"stages\": []"))
        assertFalse(json, json.contains("\"fetchedAt\""))
    }

    @Test
    fun `CSV combines record columns, flattens metadata, and writes lists as compact JSON`() {
        val first = listOf(
            FieldNode.Leaf("count", 10L, "Long"),
            leaf("title", "a,b"),
            list("samples", obj("[0]", FieldNode.Leaf("bpm", 61L, "Long"))),
            obj(
                "metadata",
                leaf("id", "id1"),
                obj("dataOrigin", leaf("packageName", "com.a")),
                FieldNode.Leaf("device", null, null),
            ),
        )
        val second = listOf(
            FieldNode.Leaf("count", 20L, "Long"),
            leaf("title", "say \"hi\"\nbye"),
            leaf("notes", "x"),
            obj("metadata", leaf("id", "id2"), obj("dataOrigin", leaf("packageName", "com.b"))),
        )

        val csv = RecordExport.nodesToCsv(
            listOf(FetchedRecordNodes(first, fetchedAt), FetchedRecordNodes(second, laterFetchedAt)),
        )

        val expected = listOf(
            "count,title,samples,metadata.id,metadata.dataOrigin.packageName,metadata.device,notes,fetchedAt",
            "10,\"a,b\",\"[{\"\"bpm\"\":61}]\",id1,com.a,,,$fetchedAt",
            "20,\"say \"\"hi\"\"\nbye\",,id2,com.b,,x,$laterFetchedAt",
        ).joinToString(separator = "\r\n", postfix = "\r\n")
        assertEquals(expected, csv)
    }

    @Test
    fun `CSV writes ordinary nested objects as JSON in one cell`() {
        val nodes = listOf(obj("energy", FieldNode.Leaf("value", 1.5, "Double")))
        assertEquals(
            "energy,fetchedAt\r\n\"{\"\"value\"\":1.5}\",$fetchedAt\r\n",
            RecordExport.nodesToCsv(listOf(FetchedRecordNodes(nodes, fetchedAt))),
        )
    }

    @Test
    fun `CSV preserves existing fetchedAt cells and fills rows without the field`() {
        val rows = listOf(
            FetchedRecordNodes(listOf(leaf("fetchedAt", "record value"), leaf("count", "10")), fetchedAt),
            FetchedRecordNodes(listOf(leaf("count", "20")), laterFetchedAt),
            FetchedRecordNodes(listOf(leaf("count", "30"), FieldNode.Leaf("fetchedAt", null, null)), laterFetchedAt),
        )

        assertEquals(
            "count,fetchedAt\r\n10,record value\r\n20,$laterFetchedAt\r\n30,\r\n",
            RecordExport.nodesToCsv(rows),
        )
    }

    @Test
    fun `CSV export returns an empty string when there are no records`() {
        assertEquals("", RecordExport.recordsToCsv(emptyList()))
    }

    @Test
    fun `CSV export includes a header and one row per record`() {
        val csv = RecordExport.recordsToCsv(
            listOf(FetchedRecord(steps(100), fetchedAt), FetchedRecord(steps(200), laterFetchedAt)),
        )
        val lines = csv.removeSuffix("\r\n").split("\r\n")

        assertEquals(3, lines.size)
        val header = lines[0].split(",")
        assertTrue(header.toString(), "count" in header)
        assertTrue(header.toString(), "metadata.dataOrigin.packageName" in header)
        assertTrue(header.toString(), header.none { it == "metadata" })
        assertEquals("fetchedAt", header.last())
        val countIndex = header.indexOf("count")
        assertEquals("100", lines[1].split(",")[countIndex])
        assertEquals("200", lines[2].split(",")[countIndex])
        assertEquals(
            listOf(fetchedAt.toString(), laterFetchedAt.toString()),
            lines.drop(1).map { it.substringAfterLast(",") },
        )
    }

    @Test
    fun `clipboard export returns display values for leaves and unreadable fields`() {
        assertEquals("1234", RecordExport.nodeToClipboard(FieldNode.Leaf("count", 1234L, "Long")))
        assertEquals("null", RecordExport.nodeToClipboard(FieldNode.Leaf("missing", null, null)))
        assertEquals(
            "<unavailable: IllegalStateException>",
            RecordExport.nodeToClipboard(FieldNode.Unreadable("broken", "IllegalStateException")),
        )
        val recordingMethod = FieldNode.Leaf(
            "recordingMethod",
            Metadata.RECORDING_METHOD_MANUAL_ENTRY,
            "Int",
            label = "3 (MANUAL_ENTRY)",
        )
        assertEquals("3 (MANUAL_ENTRY)", RecordExport.nodeToClipboard(recordingMethod))
    }

    @Test
    fun `clipboard export serializes branches as JSON`() {
        val origin = obj("dataOrigin", leaf("packageName", "com.a"))
        assertEquals("{\n  \"packageName\": \"com.a\"\n}", RecordExport.nodeToClipboard(origin))
        assertEquals("[]", RecordExport.nodeToClipboard(list("samples")))
    }

    @Test
    fun `text export indents fields like the tree view`() {
        val nodes = listOf(
            FieldNode.Leaf("count", 10L, "Long"),
            obj("metadata", obj("dataOrigin", leaf("packageName", "com.a"))),
        )
        val expected = """
            count = 10  : Long
            metadata  : Obj
              dataOrigin  : Obj
                packageName = com.a  : String
        """.trimIndent()
        assertEquals(expected, RecordExport.nodesToText(nodes))
    }
}
