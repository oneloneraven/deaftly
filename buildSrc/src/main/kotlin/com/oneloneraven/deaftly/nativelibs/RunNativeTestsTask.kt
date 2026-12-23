package com.oneloneraven.deaftly.nativelibs

import org.gradle.api.DefaultTask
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
import org.gradle.process.ExecOperations
import javax.inject.Inject

@CacheableTask
abstract class RunNativeTestsTask
    @Inject
    constructor(
        private val processes: ExecOperations,
    ) : DefaultTask() {
        @get:InputFiles
        @get:PathSensitive(PathSensitivity.RELATIVE)
        abstract val sources: ConfigurableFileCollection

        @get:InputFiles
        @get:PathSensitive(PathSensitivity.RELATIVE)
        abstract val headers: ConfigurableFileCollection

        @get:Internal
        abstract val ndk: DirectoryProperty

        @get:OutputFile
        abstract val report: RegularFileProperty

        @TaskAction
        fun run() {
            val program = temporaryDir.resolve("native-tests")
            processes.exec {
                executable(ndk.file("toolchains/llvm/prebuilt/linux-x86_64/bin/clang++").get().asFile)
                args(FLAGS)
                args(
                    headers.files
                        .map { it.parentFile }
                        .distinct()
                        .map { "-I$it" },
                )
                args(sources.files)
                args("-o", program)
            }
            report.get().asFile.outputStream().use { output ->
                processes
                    .exec {
                        executable(program)
                        standardOutput = output
                        isIgnoreExitValue = true
                    }.let { result ->
                        output.flush()
                        check(result.exitValue == 0) { "Native tests failed:\n${report.get().asFile.readText()}" }
                    }
            }
        }

        private companion object {
            // A static Android x86_64 program runs on any x86_64 Linux machine, so no second compiler is needed.
            val FLAGS =
                listOf(
                    "--target=x86_64-linux-android26",
                    "-static",
                    "-std=c++17",
                    "-O1",
                    "-g",
                    "-Wall",
                    "-Wextra",
                    "-Werror",
                    "-fsanitize=undefined",
                    "-fsanitize-trap=undefined",
                    "-D_LIBCPP_HARDENING_MODE=_LIBCPP_HARDENING_MODE_EXTENSIVE",
                )
        }
    }
