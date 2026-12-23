package com.oneloneraven.deaftly.nativelibs

import org.gradle.api.Project
import org.gradle.api.file.Directory
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register

fun Project.registerNativeTests(ndkDirectory: Provider<Directory>): TaskProvider<RunNativeTestsTask> =
    tasks.register<RunNativeTestsTask>("runNativeTests") {
        group = "verification"
        description = "Tests the parts of our C++ that need no model."
        sources.from("src/main/cpp/line_text.cpp", "src/main/cpp/text_boxes.cpp", fileTree("src/test/cpp") { include("*.cpp") })
        headers.from("src/main/cpp/line_text.h", "src/main/cpp/text_boxes.h")
        // Configuring CMake is what installs the NDK on a machine that doesn't have it.
        dependsOn(tasks.named { it.startsWith("configureCMakeRelWithDebInfo") })
        ndk.set(ndkDirectory)
        report.set(layout.buildDirectory.file("reports/nativeTests/result.txt"))
    }
