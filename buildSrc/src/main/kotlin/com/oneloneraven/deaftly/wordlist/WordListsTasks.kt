package com.oneloneraven.deaftly.wordlist

import com.oneloneraven.deaftly.nativelibs.FetchArchiveTask
import org.gradle.api.Project
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register

fun Project.registerWordLists(): TaskProvider<BuildWordListsTask> {
    val fetchScowl =
        tasks.register<FetchArchiveTask>("fetchScowl") {
            url.set("https://downloads.sourceforge.net/wordlist/scowl-2020.12.07.tar.gz")
            sha256.set("5587667caa20c4891390c2d42dbb4d5c4c3f41bee77af1457ece3ba23fb859cc")
            includes.set(listOf("*/final/**", "*/Copyright"))
            outputDir.set(layout.buildDirectory.dir("wordListSources/scowl"))
        }

    val fetchVarcon =
        tasks.register<FetchArchiveTask>("fetchVarcon") {
            url.set("https://downloads.sourceforge.net/wordlist/varcon-2020.12.07.tar.gz")
            sha256.set("3b0720c5718008f37c02658a83d51d5598dd86531f0a2206d410c854006cb184")
            includes.set(listOf("*/varcon.txt", "*/README"))
            outputDir.set(layout.buildDirectory.dir("wordListSources/varcon"))
        }

    return tasks.register<BuildWordListsTask>("buildWordLists") {
        scowlDir.set(fetchScowl.flatMap { it.outputDir })
        varconDir.set(fetchVarcon.flatMap { it.outputDir })
        extraWords.set(layout.projectDirectory.file("wordlists/extra-words.tsv"))
        outputDir.set(layout.buildDirectory.dir("generated/wordLists"))
    }
}
