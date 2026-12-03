package jp.co.deltana.hcinspector.healthconnect

import androidx.health.connect.client.records.Record
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import kotlin.reflect.KProperty1
import kotlin.reflect.full.memberProperties

data class ProviderInfo(
    val packageName: String,
    val versionName: String?,
)

data class RecordPage(
    val records: List<Record>,
    val nextPageToken: String?,
)

/** Everything this app asks Health Connect. Tests can supply a single fake. */
interface HealthConnect {
    fun sdkStatus(): Int

    fun provider(): ProviderInfo?

    suspend fun grantedPermissions(): Set<String>

    /** The newest record of [type], or null if there is none. Throws SecurityException without permission. */
    suspend fun latest(type: RecordType): Record?

    /** One page of [type] in [range], newest first. [token] must come from a page read with the same [range]. */
    suspend fun page(
        type: RecordType,
        range: TimeRangeFilter,
        token: String? = null,
        pageSize: Int = 100,
    ): RecordPage
}

/**
 * The record's representative time: `endTime` for interval records, `time` for instantaneous ones.
 * connect-client marks IntervalRecord / InstantaneousRecord as `@PublishedApi internal`, so the app
 * cannot type-check against them and has to read these properties via reflection.
 */
fun Record.primaryTime(): Instant? {
    val props = this::class.memberProperties
    @Suppress("UNCHECKED_CAST")
    val property = (props.firstOrNull { it.name == "endTime" } ?: props.firstOrNull { it.name == "time" })
        as? KProperty1<Record, *> ?: return null
    return try {
        property.get(this) as? Instant
    } catch (e: Throwable) {
        null
    }
}
