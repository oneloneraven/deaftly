package com.oneloneraven.deaftly.speech

import com.oneloneraven.deaftly.nativelibs.FetchArchiveTask
import org.gradle.api.Project
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register

private const val DOWNLOADS = "https://github.com/oneloneraven/deaftly/releases/download"

fun Project.registerSpeechModel(): TaskProvider<FetchArchiveTask> =
    tasks.register<FetchArchiveTask>("fetchSpeechModel") {
        url.set(
            "$DOWNLOADS/speech-model-libri-giga-2023-04-04/speech-model-libri-giga-2023-04-04.zip",
        )
        sha256.set("f2fcb07c3971fd49730ab1d0ab6c5228ef44f962a2dfa8cfa9a93767ee01704a")
        stripFirstDir.set(false)
        prefix.set("speech")
        outputDir.set(layout.buildDirectory.dir("generated/speechModel"))
    }

fun Project.registerSpeechBenchmarkClips(): TaskProvider<FetchArchiveTask> =
    tasks.register<FetchArchiveTask>("fetchSpeechBenchmarkClips") {
        url.set(
            "$DOWNLOADS/speech-benchmark-clips-2026-12-05/speech-benchmark-clips-2026-12-05.zip",
        )
        sha256.set("5b9eb47959fe93dbdf3b50e04900e0b935da9d7c32938e758f8d5ac51966ef6f")
        stripFirstDir.set(false)
        outputDir.set(layout.buildDirectory.dir("generated/speechBenchmark"))
    }
