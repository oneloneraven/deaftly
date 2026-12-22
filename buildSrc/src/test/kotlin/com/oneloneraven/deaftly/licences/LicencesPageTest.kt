package com.oneloneraven.deaftly.licences

import org.junit.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LicencesPageTest {
    @Test
    fun wrappedLinesBecomeOneParagraph() {
        assertEquals("One two three.\n\nFour.", plainTextAsMarkdown("  One two\n  three.\n\n  Four."))
    }

    @Test
    fun listItemsStayApartAndKeepTheirNumbers() {
        assertEquals("3\\. First\n\n5\\. Second item", plainTextAsMarkdown("3. First\n5. Second\n   item"))
    }

    @Test
    fun markdownSyntaxIsShownNotApplied() {
        assertEquals("\\* a \\<b@example.com\\> \\[c\\]", plainTextAsMarkdown("* a <b@example.com> [c]"))
    }

    @Test
    fun aHeadingInCapitalsStaysApartFromItsText() {
        assertEquals("DEFINITIONS\n\nThe terms.", plainTextAsMarkdown("DEFINITIONS\nThe terms."))
    }

    @Test
    fun eachCopyrightLineStaysOnItsOwn() {
        assertEquals("By A\n\nCopyright (c) 2011 B", plainTextAsMarkdown("By A\nCopyright (c) 2011 B"))
    }

    @Test
    fun rulesAreLeftOut() {
        assertEquals("Terms:\n\nText", plainTextAsMarkdown("Terms:\n-------\nText"))
    }

    @Test
    fun aTextWithoutATitleIsRefused() {
        assertFailsWith<IllegalArgumentException> { LicenceText("a.txt", "Copyright") }
    }

    @Test
    fun aSharedLicenceIsShownOnceAndEveryNoticeIsShown() {
        val components =
            listOf(
                LicensedComponent("B", "L", "https://b.example", emptyList(), emptyList()),
                LicensedComponent("A", "L", "https://a.example", listOf("n.txt"), emptyList()),
            )
        val texts =
            mapOf(
                "L.txt" to LicenceText("L.txt", "title: Shared\n\nTerms"),
                "n.txt" to LicenceText("n.txt", "title: A notice\n\nBy A"),
            )
        val page = licencesPage(components, texts, "# Own\n\nSee [Notices](#notices) and `LICENSE-SCHEDULE.md`.")

        assertContains(page, "- [A](https://a.example): Shared; A notice\n- [B](https://b.example): Shared\n")
        assertEquals(1, Regex("### Shared").findAll(page).count())
        assertContains(page, "### A notice\n\nBy A")
        assertContains(
            page,
            "See Notices and [LICENSE-SCHEDULE.md](https://github.com/oneloneraven/deaftly/blob/main/LICENSE-SCHEDULE.md).",
        )
    }
}
