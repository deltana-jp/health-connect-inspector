package jp.co.deltana.hcinspector.healthconnect

import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Mass
import jp.co.deltana.hcinspector.healthconnect.primaryTime
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class PrimaryTimeTest {

    @Test
    fun `primary time is the end time for an interval record`() {
        val start = Instant.parse("2026-12-01T09:00:00Z")
        val end = start.plusSeconds(60)
        val record = StepsRecord(
            startTime = start,
            startZoneOffset = ZoneOffset.UTC,
            endTime = end,
            endZoneOffset = ZoneOffset.UTC,
            count = 10,
            metadata = Metadata.manualEntry(),
        )

        assertEquals(end, record.primaryTime())
    }

    @Test
    fun `primary time is the measurement time for an instantaneous record`() {
        val time = Instant.parse("2026-12-01T09:00:00Z")
        val record = WeightRecord(
            time = time,
            zoneOffset = ZoneOffset.UTC,
            weight = Mass.kilograms(70.0),
            metadata = Metadata.manualEntry(),
        )

        assertEquals(time, record.primaryTime())
    }
}
