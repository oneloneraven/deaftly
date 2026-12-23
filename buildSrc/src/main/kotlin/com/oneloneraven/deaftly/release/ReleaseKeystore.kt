package com.oneloneraven.deaftly.release

import org.gradle.api.Project

class ReleaseKeystore(
    val path: String,
    val password: String,
    val keyAlias: String,
    val keyPassword: String,
)

fun Project.releaseKeystore(): ReleaseKeystore? {
    fun env(name: String): String =
        requireNotNull(providers.environmentVariable(name).orNull) { "$name must be set when ANDROID_KEYSTORE_PATH is" }

    val path = providers.environmentVariable("ANDROID_KEYSTORE_PATH").orNull ?: return null
    return ReleaseKeystore(path, env("ANDROID_KEYSTORE_PASSWORD"), env("ANDROID_KEY_ALIAS"), env("ANDROID_KEY_PASSWORD"))
}
