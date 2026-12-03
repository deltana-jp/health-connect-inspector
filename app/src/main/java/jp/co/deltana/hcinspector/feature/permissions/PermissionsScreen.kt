package jp.co.deltana.hcinspector.feature.permissions

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.LifecycleResumeEffect
import jp.co.deltana.hcinspector.R
import jp.co.deltana.hcinspector.healthconnect.HealthStatusStore
import jp.co.deltana.hcinspector.healthconnect.RecordCategory
import jp.co.deltana.hcinspector.healthconnect.RecordTypes
import jp.co.deltana.hcinspector.ui.BackButton
import jp.co.deltana.hcinspector.ui.ErrorBanner
import jp.co.deltana.hcinspector.ui.ExperimentalTag
import jp.co.deltana.hcinspector.ui.SectionHeader
import jp.co.deltana.hcinspector.ui.StatusPill
import jp.co.deltana.hcinspector.ui.Tone
import jp.co.deltana.hcinspector.ui.theme.CodeStyle

/** One row in the list. The permission name is shown as the raw SDK constant. */
private data class PermissionItem(
    val title: String,
    val permission: String,
    val description: String? = null,
    val experimental: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsScreen(
    statusStore: HealthStatusStore,
    onBack: () -> Unit,
) {
    val state by statusStore.state.collectAsState()
    val granted = state.granted.orEmpty()

    val launcher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) {
        // LifecycleResumeEffect refreshes when returning from the permission dialog.
    }

    LifecycleResumeEffect(Unit) {
        statusStore.refresh()
        onPauseOrDispose {}
    }

    val total = RecordTypes.allReadPermissions.size
    val grantedCount = RecordTypes.allReadPermissions.count { it in granted }

    val specialItems = listOf(
        PermissionItem(
            title = stringResource(R.string.permission_history_title),
            permission = RecordTypes.PERMISSION_READ_HISTORY,
            description = stringResource(R.string.permission_history_description),
        ),
        PermissionItem(
            title = stringResource(R.string.permission_background_title),
            permission = RecordTypes.PERMISSION_READ_BACKGROUND,
            description = stringResource(R.string.permission_background_description),
        ),
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.permissions_title)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            item(key = "summary") {
                SummaryCard(
                    granted = grantedCount,
                    total = total,
                    loading = state.loading && state.granted == null,
                    requestEnabled = state.sdkAvailable,
                    onRequestAll = {
                        try {
                            launcher.launch(RecordTypes.allReadPermissions)
                        } catch (_: ActivityNotFoundException) {
                            statusStore.refresh()
                        }
                    },
                )
            }
            state.error?.let { error ->
                item(key = "error") { ErrorBanner(error, modifier = Modifier.padding(top = 12.dp)) }
            }

            item(key = "special") {
                PermissionSection(
                    title = stringResource(R.string.permissions_special),
                    items = specialItems,
                    granted = granted,
                )
            }
            for (category in RecordCategory.entries) {
                val infos = RecordTypes.byCategory[category].orEmpty()
                if (infos.isEmpty()) continue
                item(key = "category-${category.name}") {
                    PermissionSection(
                        title = stringResource(category.labelRes),
                        items = infos.map {
                            PermissionItem(it.displayName, it.readPermission, experimental = it.isExperimental)
                        },
                        granted = granted,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(
    granted: Int,
    total: Int,
    loading: Boolean,
    requestEnabled: Boolean,
    onRequestAll: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.home_granted_permissions),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    if (loading) "…" else stringResource(R.string.count_of_total, granted, total),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(progress = { granted.toFloat() / total }, modifier = Modifier.fillMaxWidth())
            }
            Button(
                onClick = onRequestAll,
                enabled = requestEnabled,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.permissions_request_all))
            }
        }
    }
}

@Composable
private fun PermissionSection(title: String, items: List<PermissionItem>, granted: Set<String>) {
    Column {
        SectionHeader(
            title = title,
            trailing = stringResource(R.string.count_of_total, items.count { it.permission in granted }, items.size),
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            items.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                PermissionRow(item, item.permission in granted)
            }
        }
    }
}

@Composable
private fun PermissionRow(item: PermissionItem, granted: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.experimental) ExperimentalTag()
            }
            item.description?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                item.permission.removePrefix("android.permission.health."),
                style = CodeStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        GrantedPill(granted)
    }
}

@Composable
private fun GrantedPill(granted: Boolean) {
    if (granted) {
        StatusPill(stringResource(R.string.status_granted), Tone.Success, icon = R.drawable.ic_check_circle)
    } else {
        StatusPill(stringResource(R.string.status_not_granted), Tone.Neutral, icon = R.drawable.ic_block)
    }
}
