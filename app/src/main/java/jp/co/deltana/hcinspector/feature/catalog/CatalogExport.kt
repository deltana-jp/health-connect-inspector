package jp.co.deltana.hcinspector.feature.catalog

import jp.co.deltana.hcinspector.export.Csv
import jp.co.deltana.hcinspector.export.Json
import jp.co.deltana.hcinspector.healthconnect.RecordType
import java.time.Instant

/** One row of the catalog export. [result] is null for types that have not been probed yet. */
data class CatalogEntry(
    val info: RecordType,
    val result: ProbeResult?,
    val probedAt: Instant? = null,
)

/** Converts catalog probe results to JSON / CSV. */
object CatalogExport {

    fun catalogToJson(entries: List<CatalogEntry>, exportedAt: Instant): String {
        val statuses = entries.map { statusOf(it.result) }
        return Json.write(
            linkedMapOf(
                "exportedAt" to exportedAt.toString(),
                "summary" to linkedMapOf(
                    "total" to entries.size,
                    "probed" to statuses.count { it != STATUS_NOT_PROBED },
                    "hasData" to statuses.count { it == STATUS_HAS_DATA },
                    "empty" to statuses.count { it == STATUS_EMPTY },
                    "noPermission" to statuses.count { it == STATUS_NO_PERMISSION },
                    "errors" to statuses.count { it == STATUS_ERROR },
                ),
                "recordTypes" to entries.map { entry ->
                    val result = entry.result
                    linkedMapOf(
                        "recordType" to entry.info.displayName,
                        "category" to entry.info.category.name,
                        "experimental" to entry.info.isExperimental,
                        "readPermission" to entry.info.readPermission,
                        "status" to statusOf(result),
                        "probedAt" to entry.probedAt?.toString(),
                        "latestTime" to (result as? ProbeResult.HasData)?.latestTime?.toString(),
                        "latestOrigin" to (result as? ProbeResult.HasData)?.latestOrigin,
                        "error" to (result as? ProbeResult.Error)?.message,
                    )
                },
            ),
        )
    }

    fun catalogToCsv(entries: List<CatalogEntry>): String = Csv.write(
        listOf(
            "recordType", "category", "experimental", "readPermission",
            "status", "probedAt", "latestTime", "latestOrigin", "error",
        ),
        entries.map { entry ->
            val result = entry.result
            listOf(
                entry.info.displayName,
                entry.info.category.name,
                entry.info.isExperimental.toString(),
                entry.info.readPermission,
                statusOf(result),
                entry.probedAt?.toString().orEmpty(),
                (result as? ProbeResult.HasData)?.latestTime?.toString().orEmpty(),
                (result as? ProbeResult.HasData)?.latestOrigin.orEmpty(),
                (result as? ProbeResult.Error)?.message.orEmpty(),
            )
        },
    )

    /** Exported statuses are fixed, non-localized values so they are easy to process by machine. */
    fun statusOf(result: ProbeResult?): String = when (result) {
        null -> STATUS_NOT_PROBED
        ProbeResult.NoPermission -> STATUS_NO_PERMISSION
        ProbeResult.Empty -> STATUS_EMPTY
        is ProbeResult.HasData -> STATUS_HAS_DATA
        is ProbeResult.Error -> STATUS_ERROR
    }

    const val STATUS_NOT_PROBED = "NOT_PROBED"
    const val STATUS_NO_PERMISSION = "NO_PERMISSION"
    const val STATUS_EMPTY = "EMPTY"
    const val STATUS_HAS_DATA = "HAS_DATA"
    const val STATUS_ERROR = "ERROR"
}
