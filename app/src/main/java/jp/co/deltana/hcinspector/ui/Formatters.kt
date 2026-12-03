package jp.co.deltana.hcinspector.ui

import androidx.annotation.StringRes
import androidx.health.connect.client.HealthConnectClient
import jp.co.deltana.hcinspector.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val localFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault())

fun Instant.formatLocal(): String = localFormatter.format(this)

/** SDK constant name. Not localized, so developers can search for it. */
fun sdkStatusName(status: Int): String = when (status) {
    HealthConnectClient.SDK_AVAILABLE -> "SDK_AVAILABLE"
    HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> "SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED"
    HealthConnectClient.SDK_UNAVAILABLE -> "SDK_UNAVAILABLE"
    else -> "UNKNOWN ($status)"
}

@StringRes
fun sdkStatusLabelRes(status: Int): Int = when (status) {
    HealthConnectClient.SDK_AVAILABLE -> R.string.sdk_status_available
    HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> R.string.sdk_status_update_required
    HealthConnectClient.SDK_UNAVAILABLE -> R.string.sdk_status_unavailable
    else -> R.string.sdk_status_unknown
}
