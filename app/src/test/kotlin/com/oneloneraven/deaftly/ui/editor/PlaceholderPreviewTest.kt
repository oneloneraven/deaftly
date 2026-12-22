package com.oneloneraven.deaftly.ui.editor

import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.template.Join
import com.oneloneraven.deaftly.core.template.PersonalField
import com.oneloneraven.deaftly.core.template.RenderedPart
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaceholderPreviewTest {
    private val examples =
        PreviewExamples(
            type = PreviewExample("Book {value}, please.", listOf("Tuesday", "Thursday")),
            list = PreviewExample("Could I have {value}?", listOf("tea", "coffee")),
            scan = PreviewExample("I'd like {value}.", listOf("soup", "salad")),
            nameSentence = "My name is {value}.",
            names = listOf(PersonalNames("Keisha", "Grant"), PersonalNames("Yusuf", "Ali")),
        )

    private fun preview(
        body: String,
        names: PersonalNames = PersonalNames(),
        setUp: (DraftPlaceholder) -> DraftPlaceholder,
    ): String {
        val draft = EditorDraft(body = body).select("x").updateSelected(setUp)
        return text(placeholderPreview(draft, names, examples))
    }

    private fun text(parts: List<RenderedPart>) =
        parts.joinToString("") {
            when (it) {
                is RenderedPart.Text -> it.text
                is RenderedPart.Value -> it.text
                is RenderedPart.Unfilled -> it.label
            }
        }

    private fun list(vararg options: String) =
        { p: DraftPlaceholder -> p.filledBy(FillMethod.PickFromList).copy(options = options.toList()) }

    @Test
    fun typedAndScannedPlaceholdersShowAnExample() {
        assertEquals("Book Tuesday, please.", preview("Hi {x}") { it })
        assertEquals("I'd like soup.", preview("Hi {x}") { it.filledBy(FillMethod.Scan) })
    }

    @Test
    fun moreThanOneValueIsJoinedWithTheChosenWord() {
        assertEquals("Book Tuesday and Thursday, please.", preview("Hi {x}") { it.copy(repeatable = true) })
        assertEquals("Book Tuesday or Thursday, please.", preview("Hi {x}") { it.copy(repeatable = true, join = Join.Or) })
    }

    @Test
    fun aListShowsItsOwnChoicesInTheSentenceTheyBelongTo() {
        val body = "Hi! I'm {who}. It costs 3.50, could I have {x} please? Thanks."
        assertEquals("It costs 3.50, could I have water please?", preview(body, setUp = list("water", "a chair")))
        assertEquals("I'm {who}".replace("{who}", "who") + " and x.", preview("Hi! I'm {who} and {x}.", setUp = list("x")))
    }

    @Test
    fun aListWithoutChoicesOrWordsAroundItUsesTheExample() {
        assertEquals("Could I have tea?", preview("Please may I have {x}", setUp = list("", " ")))
        assertEquals("Could I have water?", preview("{x}.", setUp = list("water")))
    }

    @Test
    fun aNameShowsTheSavedNameOrAnExample() {
        val saved = PersonalNames("Amara", "Okafor")
        val mine = { p: DraftPlaceholder -> p.copy(fillsWith = PersonalField.FirstName) }
        assertEquals("I am Amara", preview("I am {x}", saved, mine))
        assertEquals("I am Keisha", preview("I am {x}", setUp = mine))
        assertEquals("My name is Amara Okafor.", preview("{x}", saved) { it.filledBy(FillMethod.MyName) })
    }

    @Test
    fun aPlaceholderBeingAddedShowsWhereItWillGo() {
        val draft =
            EditorDraft(body = "I need  now. {value}", selectionStart = 7, selectionEnd = 7)
                .startPlaceholder()
                .updateSelected(list("help"))

        assertEquals("I need help now.", text(placeholderPreview(draft, PersonalNames(), examples)))
    }
}
