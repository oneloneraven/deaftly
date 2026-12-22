package com.oneloneraven.deaftly.licences

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

@DisableCachingByDefault(because = "Writes one small file")
abstract class UpdateLicencesPageTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val licenceList: RegularFileProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val texts: ConfigurableFileCollection

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val ownLicence: RegularFileProperty

    @get:OutputFile
    abstract val page: RegularFileProperty

    @TaskAction
    fun update() {
        val components = parseLicenceList(licenceList.get().asFile.readText())
        page.get().asFile.writeText(licencesPage(components, readTexts(texts), ownLicence.get().asFile.readText()))
    }
}
