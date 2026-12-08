package jp.co.deltana.hcinspector.feature.records

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.records.Record
import jp.co.deltana.hcinspector.R
import jp.co.deltana.hcinspector.export.CopyAction
import jp.co.deltana.hcinspector.export.ExportFormat
import jp.co.deltana.hcinspector.export.rememberCopyAction
import jp.co.deltana.hcinspector.export.rememberExporter
import jp.co.deltana.hcinspector.healthconnect.primaryTime
import jp.co.deltana.hcinspector.inspect.FieldNode
import jp.co.deltana.hcinspector.inspect.FieldTree
import jp.co.deltana.hcinspector.inspect.displayType
import jp.co.deltana.hcinspector.inspect.displayValue
import jp.co.deltana.hcinspector.ui.BackButton
import jp.co.deltana.hcinspector.ui.CopyIconButton
import jp.co.deltana.hcinspector.ui.ErrorBanner
import jp.co.deltana.hcinspector.ui.ExportMenuButton
import jp.co.deltana.hcinspector.ui.formatLocal
import jp.co.deltana.hcinspector.ui.theme.CodeStyle
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordListScreen(
    onBack: () -> Unit,
    viewModel: RecordListViewModel,
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val copy = rememberCopyAction(snackbarHostState, sensitive = true)
    // Export only the records currently shown (already loaded, with the source app filter applied).
    val typeName = viewModel.type.displayName
    val exporter = rememberExporter(typeName, snackbarHostState) { format ->
        val current = state
        val snapshot = current.visibleRecords.toList()
        val fetchedAt = current.fetchedAt
        val exportedAt = Instant.now()
        return@rememberExporter {
            when (format) {
                ExportFormat.JSON -> RecordExport.recordsToJson(typeName, snapshot, exportedAt, fetchedAt)
                ExportFormat.CSV -> RecordExport.recordsToCsv(snapshot, fetchedAt)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        typeName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = { BackButton(onBack) },
                actions = { ExportMenuButton(exporter, enabled = state.visibleRecords.isNotEmpty()) },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "filters") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (preset in RangePreset.entries) {
                            FilterChip(
                                selected = state.preset == preset,
                                onClick = { viewModel.setPreset(preset) },
                                label = { Text(stringResource(preset.labelRes)) },
                            )
                        }
                    }
                    // Source app filter (built from the records loaded so far)
                    if (state.origins.size > 1 || state.originFilter != null) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = state.originFilter == null,
                                onClick = { viewModel.setOriginFilter(null) },
                                label = { Text(stringResource(R.string.records_all_origins)) },
                            )
                            for (origin in state.origins) {
                                FilterChip(
                                    selected = state.originFilter == origin,
                                    onClick = { viewModel.setOriginFilter(origin) },
                                    label = { Text(origin, style = CodeStyle) },
                                )
                            }
                        }
                    }
                }
            }

            item(key = "status") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (state.loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    state.error?.let { ErrorBanner(it) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            pluralStringResource(
                                R.plurals.records_count,
                                state.visibleRecords.size,
                                state.visibleRecords.size,
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        if (state.nextPageToken != null) {
                            Text(
                                stringResource(R.string.records_more_available),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (!state.loading && state.error == null && state.visibleRecords.isEmpty()) {
                        Text(
                            stringResource(R.string.records_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                }
            }

            items(state.visibleRecords, key = { it.metadata.id }) { record ->
                RecordCard(record, copy = copy)
            }

            if (state.nextPageToken != null) {
                item(key = "load-more") {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        OutlinedButton(
                            onClick = { viewModel.loadMore() },
                            enabled = !state.loading,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        ) {
                            Text(stringResource(R.string.records_load_more))
                        }
                        Text(
                            stringResource(R.string.records_export_loaded_only),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordCard(record: Record, copy: CopyAction) {
    var expanded by rememberSaveable(record.metadata.id) { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(if (expanded) R.string.action_collapse else R.string.action_expand)) {
                    expanded = !expanded
                }
                .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    record.primaryTime()?.formatLocal() ?: stringResource(R.string.records_no_time),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    record.metadata.dataOrigin.packageName,
                    style = CodeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            CopyIconButton(
                onClick = { copy { RecordExport.recordToJson(record) } },
                contentDescription = stringResource(R.string.action_copy_record),
            )
            Icon(
                painterResource(if (expanded) R.drawable.ic_expand_less else R.drawable.ic_expand_more),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
        if (expanded) {
            val nodes = remember(record) { FieldTree.dump(record) }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    nodes.forEach { FieldNodeRow(it, indent = 0, copy = copy) }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.records_tap_to_copy_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { copy { RecordExport.nodesToText(nodes) } }) {
                    Icon(painterResource(R.drawable.ic_copy), contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.action_copy_text), modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun FieldNodeRow(node: FieldNode, indent: Int, copy: CopyAction) {
    val nameColor = MaterialTheme.colorScheme.primary
    val typeColor = MaterialTheme.colorScheme.onSurfaceVariant
    val text = remember(node, nameColor, typeColor) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = nameColor)) { append(node.name) }
            node.displayValue()?.let { append(" = $it") }
            node.displayType()?.let { withStyle(SpanStyle(color = typeColor)) { append("  : $it") } }
        }
    }
    Text(
        text,
        style = CodeStyle,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.action_copy_field)) {
                copy { RecordExport.nodeToClipboard(node) }
            }
            .padding(start = (12 + indent * 14).dp, end = 12.dp, top = 2.dp, bottom = 2.dp),
    )
    if (node is FieldNode.Branch) node.children.forEach { FieldNodeRow(it, indent + 1, copy) }
}
