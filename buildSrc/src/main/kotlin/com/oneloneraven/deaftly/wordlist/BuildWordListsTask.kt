package com.oneloneraven.deaftly.wordlist

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

abstract class BuildWordListsTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val scowlDir: DirectoryProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val varconDir: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val extraWords: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun build() {
        val out = outputDir.get().asFile.resolve(ASSET_DIR)
        out.deleteRecursively()
        val scowl = scowlDir.get().asFile
        val varcon = varconDir.get().asFile
        val extra = readExtraWords(extraWords.get().asFile)
        val varconLines = varcon.resolve("varcon.txt").readLines(Charsets.ISO_8859_1)
        VARIETIES.forEach { variety ->
            val words = withoutHouseReplaced(wordLevels(scowl.resolve("final"), variety.scowlCategories))
            writeTable(out.resolve("${variety.name}-words.tsv"), withExtraWords(words, extra, variety.name))
            writeTable(
                out.resolve("${variety.name}-spelling.tsv"),
                withHouseSpellings(spellingConversions(varconLines, variety.varconColumn, words.keys)),
            )
        }
        writeLines(out.resolve("cased-words.txt"), withExtraForms(casedWords(scowl.resolve("final")), extra))
        writeLines(out.resolve("initialisms.txt"), initialisms(scowl.resolve("final")))
        scowl.resolve("Copyright").copyTo(out.resolve("SCOWL-NOTICE.txt"))
        varcon.resolve("README").copyTo(out.resolve("VARCON-NOTICE.txt"))
    }

    private companion object {
        const val ASSET_DIR = "wordlist"
    }
}
