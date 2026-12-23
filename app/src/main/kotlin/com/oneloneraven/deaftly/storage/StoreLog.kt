package com.oneloneraven.deaftly.storage

import android.util.Log

private const val TAG = "TemplateStore"
private const val KEPT_CHATS_TAG = "KeptChats"
private const val OPEN_CHAT_TAG = "OpenChat"

fun describeFailure(failure: Throwable): String = generateSequence(failure) { it.cause }.joinToString(" <- ") { it.javaClass.simpleName }

fun logCorruption(failure: Throwable) {
    Log.w(TAG, "Template store damaged, restored built-in templates: ${describeFailure(failure)}")
}

fun logStoreFailure(failure: Throwable) {
    Log.w(TAG, "Template store read or write failed: ${describeFailure(failure)}")
}

fun logKeptChatSaveFailure(failure: Throwable) {
    Log.w(KEPT_CHATS_TAG, "Kept chat not saved: ${describeFailure(failure)}")
}

fun logOpenChatFailure(failure: Throwable) {
    Log.w(OPEN_CHAT_TAG, "Open chat storage failed: ${describeFailure(failure)}")
}
