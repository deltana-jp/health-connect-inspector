package jp.co.deltana.hcinspector.export

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import jp.co.deltana.hcinspector.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.cancellation.CancellationException

private const val MAX_CLIPBOARD_BYTES = 256 * 1024

/** Copies the text built by [produce]. [produce] runs off the main thread. */
fun interface CopyAction {
    operator fun invoke(produce: () -> String)
}

/**
 * Returns an action that copies text to the clipboard and confirms with a Snackbar.
 * A new copy cancels one still in progress. Set [sensitive] to true for content such as
 * health data to hide it from the Android 13+ clipboard preview.
 */
@Composable
fun rememberCopyAction(
    snackbarHostState: SnackbarHostState,
    sensitive: Boolean = false,
): CopyAction {
    val context = LocalContext.current
    val clipLabel = stringResource(R.string.app_name)
    val copiedMessage = stringResource(R.string.copied_to_clipboard)
    val copyFailedMessage = stringResource(R.string.copy_failed)
    val copyTooLargeMessage = stringResource(R.string.copy_too_large)
    val scope = rememberCoroutineScope()
    val activeCopyJob = remember { AtomicReference<Job?>(null) }

    return remember(context, scope, snackbarHostState, sensitive, clipLabel, copiedMessage, copyFailedMessage, copyTooLargeMessage) {
        fun setClipboard(text: String): String {
            val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return copyFailedMessage
            val clip = ClipData.newPlainText(clipLabel, text)
            if (sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                clip.description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
            return try {
                clipboard.setPrimaryClip(clip)
                copiedMessage
            } catch (_: RuntimeException) {
                copyFailedMessage
            }
        }

        CopyAction { produce ->
            val job = scope.launch {
                val message = try {
                    val text = withContext(Dispatchers.Default) {
                        produce().takeIf { it.toByteArray(Charsets.UTF_8).size <= MAX_CLIPBOARD_BYTES }
                    }
                    if (text == null) copyTooLargeMessage else setClipboard(text)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    copyFailedMessage
                }
                ensureActive()
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(message)
            }
            activeCopyJob.getAndSet(job)?.cancel()
        }
    }
}
