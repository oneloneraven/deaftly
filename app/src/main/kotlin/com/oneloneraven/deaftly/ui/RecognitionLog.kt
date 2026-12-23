package com.oneloneraven.deaftly.ui

import android.util.Log
import com.oneloneraven.deaftly.storage.describeFailure
import kotlin.coroutines.cancellation.CancellationException

private const val TAG = "Recognition"

inline fun <T> tryRecognition(
    what: String,
    block: () -> T,
): Result<T> = runCatching(block).onFailure { logRecognitionFailure(what, it) }

fun logRecognitionFailure(
    what: String,
    failure: Throwable,
) {
    if (failure is CancellationException) throw failure
    Log.w(TAG, "$what failed: ${describeFailure(failure)}")
}
