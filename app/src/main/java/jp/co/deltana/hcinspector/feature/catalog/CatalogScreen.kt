package jp.co.deltana.hcinspector.feature.catalog

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import jp.co.deltana.hcinspector.R
import jp.co.deltana.hcinspector.export.ExportFormat
import jp.co.deltana.hcinspector.export.rememberCopyAction
import jp.co.deltana.hcinspector.export.rememberExporter
import jp.co.deltana.hcinspector.healthconnect.RecordCategory
import jp.co.deltana.hcinspector.healthconnect.RecordType
import jp.co.deltana.hcinspector.healthconnect.RecordTypes
import jp.co.deltana.hcinspector.ui.BackButton
import jp.co.deltana.hcinspector.ui.ErrorBanner
import jp.co.deltana.hcinspector.ui.ExperimentalTag
import jp.co.deltana.hcinspector.ui.ExportMenuButton
import jp.co.deltana.hcinspector.ui.SectionHeader
import jp.co.deltana.hcinspector.ui.StatusPill
import jp.co.deltana.hcinspector.ui.Tone
import jp.co.deltana.hcinspector.ui.formatLocal
import jp.co.deltana.hcinspector.ui.theme.CodeStyle
import jp.co.deltana.hcinspector.ui.theme.InspectorTheme
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    onBack: () -> Unit,
    onOpenType: (RecordType) -> Unit,
    viewModel: CatalogViewModel,
) {
    val state by viewModel.state.collectAsState()
    val results by viewModel.probeResults.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val copy = rememberCopyAction(snackbarHostState, sensitive = true)
    val exporter = rememberExporter("catalog", snackbarHostState) { format ->
        val snapshot = results
        val exportedAt = Instant.now()
        val entries = RecordTypes.all.map { info ->
            val probe = snapshot[info]
            CatalogEntry(info, probe?.result, probe?.probedAt)
        }
        return@rememberExporter {
            when (format) {
                ExportFormat.JSON -> CatalogExport.catalogToJson(entries, exportedAt)
                ExportFormat.CSV -> CatalogExport.catalogToCsv(entries)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.catalog_title))
                        Text(
                            pluralStringResource(
                                R.plurals.catalog_subtitle,
                                RecordTypes.all.size,
                                RecordTypes.all.size,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    IconButton(onClick = { viewModel.probeAll(force = true) }, enabled = !state.probing) {
                        Icon(
                            painterResource(R.drawable.ic_play),
                            contentDescription = stringResource(R.string.action_run_probe),
                        )
                    }
                    ExportMenuButton(exporter, enabled = results.isNotEmpty())
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "summary") {
                SummaryBar(results.values.map { it.result }, total = RecordTypes.all.size)
            }
            if (state.probing) {
                item(key = "progress") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val progress = state.progress
                        Text(
                            progress?.let { stringResource(R.string.catalog_probing_progress, it.first, it.second) }
                                ?: stringResource(R.string.catalog_probing),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress.first.toFloat() / progress.second },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
            state.error?.let { error ->
                item(key = "error") { ErrorBanner(error) }
            }

            for (category in RecordCategory.entries) {
                val infos = RecordTypes.byCategory[category].orEmpty()
                if (infos.isEmpty()) continue
                item(key = "header-${category.name}") {
                    SectionHeader(
                        title = stringResource(category.labelRes),
                        trailing = infos.size.toString(),
                    )
                }
                items(infos, key = { it.displayName }) { info ->
                    val probe = results[info]?.result
                    TypeCard(
                        info = info,
                        probe = probe,
                        onClick = { onOpenType(info) },
                        onLongClick = { copy { probeSummary(info, probe) } },
                    )
                }
            }
        }
    }
}

/** One-line summary copied on long press. Not localized, since it is meant for searching and pasting. */
private fun probeSummary(info: RecordType, probe: ProbeResult?): String = buildString {
    append(info.displayName).append(": ").append(CatalogExport.statusOf(probe))
    when (probe) {
        is ProbeResult.HasData -> {
            append(", latest=").append(probe.latestTime?.toString() ?: "-")
            append(", origin=").append(probe.latestOrigin)
        }
        is ProbeResult.Error -> append(", error=").append(probe.message)
        else -> Unit
    }
}

@Composable
private fun SummaryBar(results: Collection<ProbeResult>, total: Int) {
    val statusColors = InspectorTheme.statusColors
    val errors = results.count { it is ProbeResult.Error }
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            Stat(
                stringResource(R.string.catalog_stat_probed),
                stringResource(R.string.count_of_total, results.size, total),
            )
            Stat(
                stringResource(R.string.catalog_stat_has_data),
                results.count { it is ProbeResult.HasData }.toString(),
                statusColors.success,
            )
            Stat(
                stringResource(R.string.catalog_stat_empty),
                results.count { it == ProbeResult.Empty }.toString(),
            )
            Stat(
                stringResource(R.string.catalog_stat_errors),
                errors.toString(),
                if (errors > 0) MaterialTheme.colorScheme.error else Color.Unspecified,
            )
        }
    }
}

@Composable
private fun RowScope.Stat(
    label: String,
    value: String,
    valueColor: Color = Color.Unspecified,
) {
    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = valueColor)
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TypeCard(
    info: RecordType,
    probe: ProbeResult?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onLongClickLabel = stringResource(R.string.catalog_copy_probe),
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        info.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (info.isExperimental) ExperimentalTag()
                }
                ProbeBadge(probe)
            }
            when (probe) {
                is ProbeResult.HasData -> {
                    Text(
                        stringResource(R.string.catalog_latest, probe.latestTime?.formatLocal() ?: "–"),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        probe.latestOrigin,
                        style = CodeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                is ProbeResult.Error -> Text(
                    probe.message,
                    style = CodeStyle,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                else -> Unit
            }
        }
    }
}

@Composable
private fun ProbeBadge(probe: ProbeResult?) {
    when (probe) {
        null -> StatusPill(stringResource(R.string.probe_not_probed), Tone.Neutral)
        ProbeResult.NoPermission ->
            StatusPill(stringResource(R.string.probe_no_permission), Tone.Warning, icon = R.drawable.ic_block)
        ProbeResult.Empty -> StatusPill(stringResource(R.string.probe_empty), Tone.Neutral)
        is ProbeResult.HasData ->
            StatusPill(stringResource(R.string.probe_has_data), Tone.Success, icon = R.drawable.ic_check_circle)
        is ProbeResult.Error ->
            StatusPill(stringResource(R.string.probe_error), Tone.Error, icon = R.drawable.ic_error)
    }
}
