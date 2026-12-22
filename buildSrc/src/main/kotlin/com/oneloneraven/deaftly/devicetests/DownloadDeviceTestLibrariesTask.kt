package com.oneloneraven.deaftly.devicetests

import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.TaskProvider
import org.gradle.work.DisableCachingByDefault

private const val TEST_PLATFORM_PREFIX = "unified-test-platform"

@DisableCachingByDefault(because = "It only downloads files into Gradle's own cache")
abstract class DownloadDeviceTestLibrariesTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val libraries: ConfigurableFileCollection

    // Finding the APK under test reads the metadata of all the app's libraries, but not the libraries themselves.
    @get:Input
    @get:Optional
    abstract val testedApp: Property<ResolvedComponentResult>

    @TaskAction
    fun download() {
        logger.info("{} device test libraries are in Gradle's cache", libraries.files.size)
    }
}

/** Registers a task that downloads the libraries [variant]'s device tests need, and the ones Android's test runner needs. */
fun Project.registerDeviceTestLibraries(variant: String): TaskProvider<DownloadDeviceTestLibrariesTask> {
    val names = setOf("${variant}CompileClasspath", "${variant}RuntimeClasspath")
    val needed = configurations.matching { it.isCanBeResolved && (it.name in names || it.name.startsWith(TEST_PLATFORM_PREFIX)) }
    return tasks.register("downloadDeviceTestLibraries", DownloadDeviceTestLibrariesTask::class.java) {
        description = "Downloads the libraries the device tests need, so CI's cache holds them."
        libraries.from(
            provider {
                needed.map { it.incoming.artifactView { componentFilter { id -> id is ModuleComponentIdentifier } }.files }
            },
        )
        testedApp.set(
            provider { configurations.findByName("${variant}TestedApks") }.flatMap { it.incoming.resolutionResult.rootComponent },
        )
    }
}
