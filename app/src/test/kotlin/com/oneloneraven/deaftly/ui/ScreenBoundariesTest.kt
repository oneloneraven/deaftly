package com.oneloneraven.deaftly.ui

import org.junit.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val UI = "com.oneloneraven.deaftly.ui"
private val uiImports = Regex("""^import com\.oneloneraven\.deaftly\.ui\.([a-z]+)\.""", RegexOption.MULTILINE)
private val sharedPackages = setOf("components", "conversation", "icons", "permissions", "theme")

// The tour's pictures are the app's own screens, so that they always match it.
private const val TOUR = "onboarding/TourIllustrations.kt"

class ScreenBoundariesTest {
    private val root = File("src/main/kotlin", UI.replace('.', '/'))
    private val screenFiles =
        root
            .walk()
            .filter { it.extension == "kt" && it.parentFile != root }
            .associateBy { it.relativeTo(root).invariantSeparatorsPath }

    @Test
    fun noScreenImportsFromAnotherScreen() {
        assertTrue(screenFiles.size > 100, "Found only ${screenFiles.size} files")

        val crossings = (screenFiles - TOUR).flatMap { (path, file) -> crossings(path, file.readText()) }

        assertEquals(emptyList(), crossings)
    }

    @Test
    fun anImportFromAnotherScreenIsFound() {
        val source = "import $UI.theme.Deaftly\nimport $UI.settings.SettingsScreen\nimport $UI.hub.HubScreen\n"

        assertEquals(listOf("hub/HubScreen.kt imports from settings"), crossings("hub/HubScreen.kt", source))
        assertEquals(
            listOf("components/Cards.kt imports from settings", "components/Cards.kt imports from hub"),
            crossings("components/Cards.kt", source),
        )
    }

    private fun crossings(
        path: String,
        source: String,
    ) = uiImports
        .findAll(source)
        .map { it.groupValues[1] }
        .filter { it != path.substringBefore('/') && it !in sharedPackages }
        .distinct()
        .map { "$path imports from $it" }
        .toList()
}
