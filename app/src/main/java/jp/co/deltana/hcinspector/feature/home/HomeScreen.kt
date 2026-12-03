package jp.co.deltana.hcinspector.feature.home

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.lifecycle.compose.LifecycleResumeEffect
import jp.co.deltana.hcinspector.R
import jp.co.deltana.hcinspector.export.CopyAction
import jp.co.deltana.hcinspector.export.rememberCopyAction
import jp.co.deltana.hcinspector.healthconnect.HealthStatus
import jp.co.deltana.hcinspector.healthconnect.HealthStatusStore
import jp.co.deltana.hcinspector.healthconnect.RecordTypes
import jp.co.deltana.hcinspector.ui.CopyIconButton
import jp.co.deltana.hcinspector.ui.ErrorBanner
import jp.co.deltana.hcinspector.ui.StatusPill
import jp.co.deltana.hcinspector.ui.Tone
import jp.co.deltana.hcinspector.ui.sdkStatusLabelRes
import jp.co.deltana.hcinspector.ui.sdkStatusName
import jp.co.deltana.hcinspector.ui.theme.CodeStyle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    statusStore: HealthStatusStore,
    onOpenPermissions: () -> Unit,
    onOpenCatalog: () -> Unit,
) {
    val state by statusStore.state.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copy = rememberCopyAction(snackbarHostState)
    val settingsUnavailable = stringResource(R.string.home_settings_unavailable)

    // Refresh on every resume so grants changed in Health Connect settings show up on return.
    LifecycleResumeEffect(Unit) {
        statusStore.refresh()
        onPauseOrDispose {}
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = { statusStore.refresh() }) {
                        Icon(
                            painterResource(R.drawable.ic_refresh),
                            contentDescription = stringResource(R.string.action_refresh),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatusCard(state = state, copy = copy)

            NavCard(
                icon = R.drawable.ic_list,
                title = stringResource(R.string.catalog_title),
                description = pluralStringResource(
                    R.plurals.home_catalog_description,
                    RecordTypes.all.size,
                    RecordTypes.all.size,
                ),
                onClick = onOpenCatalog,
            )
            NavCard(
                icon = R.drawable.ic_shield,
                title = stringResource(R.string.permissions_title),
                description = stringResource(R.string.home_permissions_description),
                onClick = onOpenPermissions,
            )

            OutlinedButton(
                onClick = {
                    try {
                        context.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))
                    } catch (e: ActivityNotFoundException) {
                        scope.launch { snackbarHostState.showSnackbar(settingsUnavailable) }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    painterResource(R.drawable.ic_open_in_new),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(stringResource(R.string.home_open_settings), modifier = Modifier.padding(start = 8.dp))
            }

            Text(
                stringResource(R.string.home_read_only_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun StatusCard(state: HealthStatus, copy: CopyAction) {
    val totalPermissions = RecordTypes.allReadPermissions.size
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // SDK status
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.home_sdk_status), style = MaterialTheme.typography.titleMedium)
                    Text(
                        state.sdkStatus?.let(::sdkStatusName) ?: "…",
                        style = CodeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SdkStatusPill(state.sdkStatus)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Provider
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.home_provider),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val provider = state.provider
                    if (provider == null) {
                        Text(stringResource(R.string.home_provider_builtin), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text(provider.packageName, style = CodeStyle)
                        Text(
                            stringResource(
                                R.string.home_provider_version,
                                provider.versionName ?: stringResource(R.string.value_unknown),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                state.provider?.let { provider ->
                    CopyIconButton(
                        onClick = { copy { "${provider.packageName} ${provider.versionName.orEmpty()}".trim() } },
                        contentDescription = stringResource(R.string.home_copy_provider),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Granted permissions
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.home_granted_permissions),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        state.grantedCount?.let {
                            stringResource(R.string.count_of_total, it, totalPermissions)
                        } ?: "–",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                val granted = state.grantedCount ?: 0
                LinearProgressIndicator(
                    progress = { granted.toFloat() / totalPermissions },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            state.error?.let { ErrorBanner(it) }
        }
    }
}

@Composable
private fun SdkStatusPill(status: Int?) {
    val label = stringResource(status?.let(::sdkStatusLabelRes) ?: R.string.sdk_status_checking)
    when (status) {
        null -> StatusPill(label, Tone.Neutral)
        HealthConnectClient.SDK_AVAILABLE -> StatusPill(label, Tone.Success, icon = R.drawable.ic_check_circle)
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
            StatusPill(label, Tone.Warning, icon = R.drawable.ic_error)
        else -> StatusPill(label, Tone.Error, icon = R.drawable.ic_block)
    }
}

@Composable
private fun NavCard(
    @DrawableRes icon: Int,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = CircleShape,
            ) {
                Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Icon(painterResource(icon), contentDescription = null)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
