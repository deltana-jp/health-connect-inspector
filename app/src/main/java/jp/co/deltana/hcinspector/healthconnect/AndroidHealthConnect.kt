package jp.co.deltana.hcinspector.healthconnect

import android.content.Context
import android.content.pm.PackageManager
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant

/** [HealthConnect] backed by the real SDK. The client is created on first use. */
class AndroidHealthConnect(context: Context) : HealthConnect {

    private val appContext = context.applicationContext
    private val client: HealthConnectClient by lazy { HealthConnectClient.getOrCreate(appContext) }

    override fun sdkStatus(): Int = HealthConnectClient.getSdkStatus(appContext)

    override fun provider(): ProviderInfo? = try {
        val info = appContext.packageManager.getPackageInfo(PROVIDER_PACKAGE, 0)
        ProviderInfo(info.packageName, info.versionName)
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    override suspend fun grantedPermissions(): Set<String> =
        client.permissionController.getGrantedPermissions()

    override suspend fun latest(type: RecordType): Record? =
        client.readRecords(
            ReadRecordsRequest(
                recordType = type.kClass,
                timeRangeFilter = TimeRangeFilter.after(Instant.EPOCH),
                ascendingOrder = false,
                pageSize = 1,
            )
        ).records.firstOrNull()

    override suspend fun page(
        type: RecordType,
        range: TimeRangeFilter,
        token: String?,
        pageSize: Int,
    ): RecordPage {
        val response = client.readRecords(
            ReadRecordsRequest(
                recordType = type.kClass,
                timeRangeFilter = range,
                ascendingOrder = false,
                pageSize = pageSize,
                pageToken = token,
            )
        )
        return RecordPage(response.records, response.pageToken)
    }

    companion object {
        const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"
    }
}
