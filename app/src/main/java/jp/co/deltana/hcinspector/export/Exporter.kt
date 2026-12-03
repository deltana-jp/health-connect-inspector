package jp.co.deltana.hcinspector.export

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import jp.co.deltana.hcinspector.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStreamWriter
import java.time.LocalDateTime
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

enum class ExportFormat(val label: String, val mimeType: String, val extension: String) {
    JSON("JSON", "application/json", "json"),
    CSV("CSV", "text/csv", "csv"),
}

class Exporter(
    val save: (ExportFormat) -> Unit,
    val share: (ExportFormat) -> Unit,
)

/**
 * Writing to a confirmed SAF document (and deleting it on failure) must run to completion,
 * even if the screen is rotated or left.
 */
private val exportScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/** Holds the content builder while the SAF picker is open. Survives Activity recreation, not process death. */
internal class PendingExportViewModel : ViewModel() {
    var pending: (() -> String)? = null
}

private data class CreateDocumentRequest(val fileName: String, val mimeType: String)

/** Like ActivityResultContracts.CreateDocument, but takes the MIME type per launch so one launcher serves all formats. */
private class CreateDocumentContract : ActivityResultContract<CreateDocumentRequest, Uri?>() {
    override fun createIntent(context: Context, input: CreateDocumentRequest): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(input.mimeType)
            .putExtra(Intent.EXTRA_TITLE, input.fileName)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent.takeIf { resultCode == Activity.RESULT_OK }?.data
}

/**
 * Combines saving to the device (SAF) and sharing with other apps (FileProvider).
 *
 * [captureContent] is called on the UI thread the moment Save/Share is tapped. It must return a pure
 * string builder that captures immutable data as of that moment; the actual serialization and I/O
 * run in the background.
 */
@Composable
fun rememberExporter(
    fileStem: String,
    snackbarHostState: SnackbarHostState,
    captureContent: (ExportFormat) -> () -> String,
): Exporter {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val currentCapture by rememberUpdatedState(captureContent)
    val currentStem by rememberUpdatedState(fileStem)
    val pendingVm: PendingExportViewModel = viewModel()

    fun failureMessage(e: Exception) = resources.getString(R.string.export_failed, e.message ?: e.javaClass.simpleName)

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun onDocumentCreated(uri: Uri?) {
        val builder = pendingVm.pending
        pendingVm.pending = null
        if (uri == null) return // The user cancelled.
        val appContext = context.applicationContext
        if (builder == null) {
            // The snapshot was lost (e.g. process recreation): don't leave an empty file; ask the user to retry.
            exportScope.launch(Dispatchers.IO) { deleteDocumentQuietly(appContext, uri) }
            showMessage(resources.getString(R.string.export_retry_required))
            return
        }
        val savedMessage = resources.getString(R.string.export_saved)
        exportScope.launch {
            var written = false
            val message = try {
                val content = builder()
                withContext(Dispatchers.IO) {
                    val stream = appContext.contentResolver.openOutputStream(uri)
                        ?: error("Cannot open $uri")
                    OutputStreamWriter(stream, Charsets.UTF_8).buffered().use { it.write(content) }
                    written = true
                }
                savedMessage
            } catch (e: CancellationException) {
                if (!written) withContext(Dispatchers.IO) { deleteDocumentQuietly(appContext, uri) }
                throw e
            } catch (e: Exception) {
                if (!written) withContext(Dispatchers.IO) { deleteDocumentQuietly(appContext, uri) }
                failureMessage(e)
            }
            showMessage(message)
        }
    }

    val launcher = rememberLauncherForActivityResult(CreateDocumentContract(), ::onDocumentCreated)

    fun fileName(format: ExportFormat) =
        FileName.forExport(currentStem, format.extension, LocalDateTime.now())

    return Exporter(
        save = { format ->
            if (pendingVm.pending == null) {
                pendingVm.pending = currentCapture(format)
                try {
                    launcher.launch(CreateDocumentRequest(fileName(format), format.mimeType))
                } catch (e: ActivityNotFoundException) {
                    pendingVm.pending = null
                    showMessage(failureMessage(e))
                }
            }
        },
        share = { format ->
            val builder = currentCapture(format)
            scope.launch {
                val message = try {
                    val name = fileName(format)
                    val content = withContext(Dispatchers.Default) { builder() }
                    val file = withContext(Dispatchers.IO) { writeShareFile(context, name, content) }
                    startShare(context, file, format)
                    null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failureMessage(e)
                }
                message?.let { snackbarHostState.showSnackbar(it) }
            }
        },
    )
}

private const val EXPORT_DIR = "exports"
private const val STALE_EXPORT_MILLIS = 24L * 60 * 60 * 1000

private fun deleteDocumentQuietly(context: Context, uri: Uri) {
    try {
        DocumentsContract.deleteDocument(context.contentResolver, uri)
    } catch (_: Exception) {
        // Ignore providers that don't support deletion.
    }
}

private fun writeShareFile(context: Context, name: String, content: String): File {
    val root = File(context.cacheDir, EXPORT_DIR).apply { mkdirs() }
    // Share targets may read the file later, so keep recent files and delete only stale ones.
    val threshold = System.currentTimeMillis() - STALE_EXPORT_MILLIS
    root.listFiles()?.filter { it.lastModified() < threshold }?.forEach { it.deleteRecursively() }
    // Write to a fresh directory each time so re-sharing with the same file name never overwrites
    // the content behind a previously shared URI.
    val uniqueDir = File(root, UUID.randomUUID().toString()).apply { mkdirs() }
    return File(uniqueDir, name).apply { writeText(content, Charsets.UTF_8) }
}

private fun startShare(context: Context, file: File, format: ExportFormat) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = format.mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, file.name)
        // Also set ClipData so the read grant reaches the target even when launched via the chooser.
        clipData = ClipData.newRawUri(file.name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.export_share_title)))
}
