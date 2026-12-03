package jp.co.deltana.hcinspector.export

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object FileName {

    private val fileTimestamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

    /** Example: `HeartRateVariabilityRmssd` → `hc-heart-rate-variability-rmssd-20261202-195530.json` */
    fun forExport(stem: String, extension: String, time: LocalDateTime): String {
        val kebab = stem.replace(Regex("([a-z0-9])([A-Z])"), "$1-$2").lowercase()
        return "hc-$kebab-${fileTimestamp.format(time)}.$extension"
    }
}
