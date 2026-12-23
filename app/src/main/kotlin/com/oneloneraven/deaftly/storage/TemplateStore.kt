package com.oneloneraven.deaftly.storage

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import com.oneloneraven.deaftly.core.template.Template
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

const val TEMPLATE_STORE_FILE = "templates.json"
const val DAMAGED_STORE_FILE = "templates.damaged.json"

fun createTemplateStore(
    file: File,
    builtIns: List<Template>,
    scope: CoroutineScope,
    onCorruption: (Throwable) -> Unit = ::logCorruption,
    migrator: StoreMigrator = StoreMigrator(),
): DataStore<StoreDocument> {
    val seed = StoreDocument.seeded(builtIns)
    return DataStoreFactory.create(
        serializer = TemplateStoreSerializer(seed, migrator),
        corruptionHandler =
            ReplaceFileCorruptionHandler { failure ->
                keepDamaged(file, failure)
                onCorruption(failure)
                seed
            },
        migrations = listOf(BuiltInReconciliation(builtIns)),
        scope = scope,
        produceFile = { file },
    )
}

fun createTemplateStore(
    context: Context,
    builtIns: List<Template>,
    notices: StorageNotices,
): DataStore<StoreDocument> {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    return createTemplateStore(
        context.dataStoreFile(TEMPLATE_STORE_FILE),
        builtIns,
        scope,
        onCorruption = { failure ->
            logCorruption(failure)
            notices.report(StorageNotice.StoreDamaged)
        },
    )
}

// A move needs no free space, unlike a copy. If it fails, the damaged file must not be written over.
private fun keepDamaged(
    file: File,
    failure: CorruptionException,
) {
    if (!file.renameTo(File(file.parentFile, DAMAGED_STORE_FILE))) throw failure
}
