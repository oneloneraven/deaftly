package com.oneloneraven.deaftly.screenshots

import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import java.io.File

private const val WEBSITE_PACKAGE = "com.oneloneraven.deaftly.ui.website"

fun Project.registerCaptureTasks() {
    val requestedOutDir = providers.gradleProperty("outDir")

    registerCapture(
        "captureMarketingScreens",
        "Renders the marketing screens, and the website's in light and dark as website-*.png, to -PoutDir; not part of check.",
        requestedOutDir.map { File(it).absolutePath },
        "$WEBSITE_PACKAGE.MarketingScreenshotTest",
        "$WEBSITE_PACKAGE.WebsiteScreenshotTest",
        "$WEBSITE_PACKAGE.DarkWebsiteScreenshotTest",
    )

    registerCapture(
        "capturePlayScreens",
        "Renders the Google Play screenshots to -PoutDir/play for the brand kit; not part of check.",
        requestedOutDir.map { File(it, "play").absolutePath },
        "$WEBSITE_PACKAGE.PlayScreenshotTest",
    )
}

private fun Project.registerCapture(
    name: String,
    description: String,
    outDir: Provider<String>,
    vararg tests: String,
) = tasks.register<Test>(name) {
    val unitTest = tasks.named<Test>("testDebugUnitTest").get()
    this.description = description
    group = "verification"
    testClassesDirs = unitTest.testClassesDirs
    classpath = unitTest.classpath
    jvmArgumentProviders.addAll(unitTest.jvmArgumentProviders)
    jvmArgs(unitTest.jvmArgs.orEmpty())
    tests.forEach(filter::includeTestsMatching)
    inputs.property("outDir", outDir)
    outDir.orNull?.let { systemProperty("deaftly.captureDir", it) }
    systemProperty("roborazzi.test.record", "true")
    outputs.upToDateWhen { false }
}
