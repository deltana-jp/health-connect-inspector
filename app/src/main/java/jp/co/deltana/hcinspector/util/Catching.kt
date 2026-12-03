package jp.co.deltana.hcinspector.util

import kotlin.coroutines.cancellation.CancellationException

/** Runs [block], rethrowing cancellation and wrapping any other [Exception] in a failed [Result]. */
inline fun <T> catching(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}

/** Short error text for the UI, e.g. `SecurityException: ...`. */
fun Throwable.summary(): String = "${javaClass.simpleName}: $message"
