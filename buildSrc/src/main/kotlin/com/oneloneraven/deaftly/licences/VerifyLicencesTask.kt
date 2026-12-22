package com.oneloneraven.deaftly.licences

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.FileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

@CacheableTask
abstract class VerifyLicencesTask : DefaultTask() {
    @get:Input
    abstract val shippedModules: SetProperty<String>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val licenceList: RegularFileProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val texts: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val ownLicence: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val page: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val components = parseLicenceList(licenceList.get().asFile.readText())
        val violations = licenceViolations(components, shippedModules.get(), texts.files.map { it.name }.toSet())
        if (violations.isNotEmpty()) {
            throw GradleException(
                "$LICENCE_LIST_PATH doesn't match what the release ships. Check each library's licence, then update the list:\n" +
                    violations.joinToString("\n") { "  - $it" },
            )
        }
        if (page.get().asFile.readText() != licencesPage(components, readTexts(texts), ownLicence.get().asFile.readText())) {
            throw GradleException("$LICENCES_PAGE_PATH is out of date. Run ./gradlew updateLicencesPage and commit it.")
        }
        report.get().asFile.writeText("ok\n")
    }
}

internal fun readTexts(files: FileCollection) = files.files.associate { it.name to LicenceText(it.name, it.readText()) }
