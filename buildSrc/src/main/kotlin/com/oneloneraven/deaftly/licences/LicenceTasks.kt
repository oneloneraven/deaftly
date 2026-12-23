package com.oneloneraven.deaftly.licences

import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register

class LicenceTasks(
    private val project: Project,
) {
    private val root = project.rootProject.layout.projectDirectory
    private val list = root.file("licences/components.txt")
    private val licenceTexts = project.fileTree(root.dir("licences/texts"))
    private val own = root.file("LICENSE.md")
    private val helpPage = root.file("help/licences.md")

    val updatePage: TaskProvider<UpdateLicencesPageTask> =
        project.tasks.register<UpdateLicencesPageTask>("updateLicencesPage") {
            description = "Rebuilds the Licences help page from the licences folder."
            licenceList.set(list)
            texts.from(licenceTexts)
            ownLicence.set(own)
            page.set(helpPage)
        }

    fun registerVerify(modules: Provider<Set<String>>): TaskProvider<VerifyLicencesTask> =
        project.tasks.register<VerifyLicencesTask>("verifyLicences") {
            shippedModules.set(modules)
            licenceList.set(list)
            texts.from(licenceTexts)
            ownLicence.set(own)
            page.set(helpPage)
            mustRunAfter(updatePage)
            report.set(project.layout.buildDirectory.file("reports/verifyLicences/result.txt"))
        }
}
