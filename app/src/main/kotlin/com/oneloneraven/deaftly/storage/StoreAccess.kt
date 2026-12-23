package com.oneloneraven.deaftly.storage

import androidx.datastore.core.DataStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import java.io.IOException

private const val READ_RETRY_MILLIS = 5_000L

/** The store's content. While it can't be read, this gives [fallback] once and keeps trying. */
internal fun DataStore<StoreDocument>.readable(fallback: () -> StoreDocument): Flow<StoreDocument> =
    flow {
        var shown = false
        emitAll(
            data.onEach { shown = true }.retryWhen { failure, _ ->
                if (failure !is IOException) return@retryWhen false
                if (!shown) {
                    logStoreFailure(failure)
                    emit(fallback())
                    shown = true
                }
                delay(READ_RETRY_MILLIS)
                true
            },
        )
    }

internal suspend fun DataStore<StoreDocument>.saveQuietly(change: suspend (StoreDocument) -> StoreDocument): Boolean =
    try {
        updateData(change)
        true
    } catch (failure: IOException) {
        logStoreFailure(failure)
        false
    }

internal suspend fun DataStore<StoreDocument>.save(
    notices: StorageNotices,
    notice: StorageNotice = StorageNotice.ChangeNotSaved,
    change: suspend (StoreDocument) -> StoreDocument,
): Boolean = saveQuietly(change).also { saved -> if (!saved) notices.report(notice) }
