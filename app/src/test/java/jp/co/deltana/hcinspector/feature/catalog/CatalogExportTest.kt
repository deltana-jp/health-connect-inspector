package jp.co.deltana.hcinspector.feature.catalog

import jp.co.deltana.hcinspector.healthconnect.RecordTypes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class CatalogExportTest {

    private val exportedAt: Instant = Instant.parse("2026-12-02T10:55:00Z")
    private val probedAt: Instant = Instant.parse("2026-12-02T10:50:00Z")
    private val latestTime: Instant = Instant.parse("2026-12-01T09:30:00Z")

    private fun catalogEntries() = listOf(
        CatalogEntry(
            RecordTypes.find("Steps")!!,
            ProbeResult.HasData(latestTime = latestTime, latestOrigin = "com.example.fit"),
            probedAt,
        ),
        CatalogEntry(
            RecordTypes.find("HeartRate")!!,
            ProbeResult.Error("RemoteException: bad, \"quoted\""),
            probedAt,
        ),
        CatalogEntry(RecordTypes.find("Weight")!!, result = null, probedAt = null),
        CatalogEntry(RecordTypes.find("Height")!!, ProbeResult.NoPermission, probedAt),
        CatalogEntry(RecordTypes.find("Distance")!!, ProbeResult.Empty, probedAt),
        CatalogEntry(RecordTypes.find("MindfulnessSession")!!, ProbeResult.HasData(null, "com.x"), probedAt),
    )

    @Test
    fun `catalog export produces RFC 4180 CSV`() {
        val expected = listOf(
            "recordType,category,experimental,readPermission,status,probedAt,latestTime,latestOrigin,error",
            "Steps,ACTIVITY,false,android.permission.health.READ_STEPS,HAS_DATA,$probedAt,$latestTime,com.example.fit,",
            "HeartRate,VITALS,false,android.permission.health.READ_HEART_RATE,ERROR,$probedAt,,," +
                "\"RemoteException: bad, \"\"quoted\"\"\"",
            "Weight,BODY,false,android.permission.health.READ_WEIGHT,NOT_PROBED,,,,",
            "Height,BODY,false,android.permission.health.READ_HEIGHT,NO_PERMISSION,$probedAt,,,",
            "Distance,ACTIVITY,false,android.permission.health.READ_DISTANCE,EMPTY,$probedAt,,,",
            "MindfulnessSession,WELLNESS,true,android.permission.health.READ_MINDFULNESS,HAS_DATA,$probedAt,,com.x,",
        ).joinToString(separator = "\r\n", postfix = "\r\n")
        assertEquals(expected, CatalogExport.catalogToCsv(catalogEntries()))
    }

    @Test
    fun `catalog JSON includes summary counts and probe results`() {
        val json = CatalogExport.catalogToJson(catalogEntries(), exportedAt)

        val summary = """
            |  "summary": {
            |    "total": 6,
            |    "probed": 5,
            |    "hasData": 2,
            |    "empty": 1,
            |    "noPermission": 1,
            |    "errors": 1
            |  },
        """.trimMargin()
        assertTrue(json, json.contains(summary))
        val steps = """
            |    {
            |      "recordType": "Steps",
            |      "category": "ACTIVITY",
            |      "experimental": false,
            |      "readPermission": "android.permission.health.READ_STEPS",
            |      "status": "HAS_DATA",
            |      "probedAt": "2026-12-02T10:50:00Z",
            |      "latestTime": "2026-12-01T09:30:00Z",
            |      "latestOrigin": "com.example.fit",
            |      "error": null
            |    }
        """.trimMargin()
        assertTrue(json, json.contains(steps))
        val statuses = Regex(""""status": "([A-Z_]+)"""")
            .findAll(json)
            .map { it.groupValues[1] }
            .toList()
        assertEquals(listOf("HAS_DATA", "ERROR", "NOT_PROBED", "NO_PERMISSION", "EMPTY", "HAS_DATA"), statuses)
        assertTrue(json, json.contains("\"status\": \"NOT_PROBED\",\n      \"probedAt\": null,"))
        assertTrue(json, json.contains("\"status\": \"NO_PERMISSION\",\n      \"probedAt\": \"$probedAt\","))
        assertTrue(json, json.contains("\"error\": \"RemoteException: bad, \\\"quoted\\\"\""))
        assertTrue(json, json.startsWith("{\n  \"exportedAt\": \"2026-12-02T10:55:00Z\","))
    }

    @Test
    fun `empty catalog exports include a CSV header and a JSON summary`() {
        assertEquals(
            "recordType,category,experimental,readPermission,status,probedAt,latestTime,latestOrigin,error\r\n",
            CatalogExport.catalogToCsv(emptyList()),
        )
        val json = CatalogExport.catalogToJson(emptyList(), exportedAt)
        val expected = """
            {
              "exportedAt": "2026-12-02T10:55:00Z",
              "summary": {
                "total": 0,
                "probed": 0,
                "hasData": 0,
                "empty": 0,
                "noPermission": 0,
                "errors": 0
              },
              "recordTypes": []
            }
        """.trimIndent()
        assertEquals(expected, json)
    }
}
