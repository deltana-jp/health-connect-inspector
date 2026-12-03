package jp.co.deltana.hcinspector.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import jp.co.deltana.hcinspector.R
import jp.co.deltana.hcinspector.export.ExportFormat
import jp.co.deltana.hcinspector.export.Exporter
import jp.co.deltana.hcinspector.ui.theme.InspectorTheme

/** Semantic color role for [StatusPill]. */
enum class Tone { Success, Warning, Error, Neutral, Tertiary }

private data class ToneColors(val container: Color, val content: Color)

@Composable
@ReadOnlyComposable
private fun Tone.colors(): ToneColors {
    val status = InspectorTheme.statusColors
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        Tone.Success -> ToneColors(status.successContainer, status.onSuccessContainer)
        Tone.Warning -> ToneColors(status.warningContainer, status.onWarningContainer)
        Tone.Error -> ToneColors(scheme.errorContainer, scheme.onErrorContainer)
        Tone.Neutral -> ToneColors(scheme.surfaceContainerHighest, scheme.onSurfaceVariant)
        Tone.Tertiary -> ToneColors(scheme.tertiaryContainer, scheme.onTertiaryContainer)
    }
}

@Composable
fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.action_back))
    }
}

/** Small label that indicates a status. */
@Composable
fun StatusPill(
    text: String,
    tone: Tone,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
) {
    val colors = tone.colors()
    Surface(color = colors.container, contentColor = colors.content, shape = CircleShape, modifier = modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(14.dp))
            }
            Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
fun ExperimentalTag() {
    StatusPill(stringResource(R.string.label_experimental), Tone.Tertiary)
}

@Composable
fun ErrorBanner(message: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(painterResource(R.drawable.ic_error), contentDescription = null, modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.error_with_detail, message), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 16.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(
                trailing,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun CopyIconButton(onClick: () -> Unit, contentDescription: String, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            painterResource(R.drawable.ic_copy),
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Export menu for the top app bar (JSON / CSV × Save / Share). */
@Composable
fun ExportMenuButton(exporter: Exporter, enabled: Boolean) {
    var expanded by remember { mutableStateOf(false) }
    IconButton(onClick = { expanded = true }, enabled = enabled) {
        Icon(painterResource(R.drawable.ic_download), contentDescription = stringResource(R.string.action_export))
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        ExportFormat.entries.forEachIndexed { index, format ->
            if (index > 0) HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.export_save_as, format.label)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_download), contentDescription = null) },
                onClick = {
                    expanded = false
                    exporter.save(format)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.export_share_as, format.label)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_share), contentDescription = null) },
                onClick = {
                    expanded = false
                    exporter.share(format)
                },
            )
        }
    }
}
