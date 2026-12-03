package jp.co.deltana.hcinspector.export

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class FileNameTest {

    @Test
    fun `file names use kebab case record type names and a timestamp`() {
        val time = LocalDateTime.of(2026, 12, 2, 19, 55, 30)
        assertEquals("hc-steps-20261202-195530.json", FileName.forExport("Steps", "json", time))
        assertEquals(
            "hc-heart-rate-variability-rmssd-20261202-195530.csv",
            FileName.forExport("HeartRateVariabilityRmssd", "csv", time),
        )
        assertEquals("hc-vo2-max-20261202-195530.csv", FileName.forExport("Vo2Max", "csv", time))
        assertEquals("hc-catalog-20261202-195530.json", FileName.forExport("catalog", "json", time))
    }
}
