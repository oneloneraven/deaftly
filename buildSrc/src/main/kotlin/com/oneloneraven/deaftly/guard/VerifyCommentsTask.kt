package com.oneloneraven.deaftly.guard

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

private val HASH_COMMENTS = setOf("yml", "pro", "properties", "txt")

@CacheableTask
abstract class VerifyCommentsTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:Internal
    abstract val root: DirectoryProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val rootDirectory = root.get().asFile
        val found =
            sources.files.sorted().flatMap { file ->
                val marker = if (file.extension in HASH_COMMENTS) "#" else "//"
                longComments(file.readText(), marker).map { "${file.relativeTo(rootDirectory)}:$it" }
            }
        report.get().asFile.writeText(found.joinToString("\n"))
        if (found.isNotEmpty()) {
            throw GradleException(
                "A comment is one line that says why (docs/coding-standards.md). These are longer:\n" + found.joinToString("\n"),
            )
        }
    }
}
