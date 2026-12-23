package com.oneloneraven.deaftly.ui.chat

import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.Draft
import com.oneloneraven.deaftly.core.chat.Editing
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.Quote
import com.oneloneraven.deaftly.core.chat.SpanStyle
import com.oneloneraven.deaftly.core.chat.StyleRange
import kotlin.test.Test
import kotlin.test.assertEquals

class ChatCodecTest {
    @Test
    fun anEditingDraftWithItsSetAsideDraftSurvivesARoundTrip() {
        val resume =
            Draft(
                Composition(FormattedText("Half typed", listOf(StyleRange(0, 4, SpanStyle.Italic))), 4, 4),
                Quote(0, "Hello"),
            )
        val draft =
            Draft(
                Composition(FormattedText("Wednesday", listOf(StyleRange(0, 3, SpanStyle.Bold)))),
                Quote(1, "Tuesday"),
                Editing(2, resume),
            )

        assertEquals(draft, ChatCodec.decodeDraft(ChatCodec.encodeDraft(draft)))
    }

    @Test
    fun roundTripsADraftWithFormattingSelectionPendingStylesAndQuote() {
        val draft =
            Draft(
                Composition(FormattedText("Hello world", listOf(StyleRange(0, 5, SpanStyle.Bold))), 2, 7, setOf(SpanStyle.Highlight)),
                Quote(3, "spicy or mild?"),
            )

        assertEquals(draft, ChatCodec.decodeDraft(ChatCodec.encodeDraft(draft)))
    }

    @Test
    fun anEmptyDraftRoundTrips() {
        assertEquals(Draft(), ChatCodec.decodeDraft(ChatCodec.encodeDraft(Draft())))
    }

    @Test
    fun anUnreadableDraftDecodesToAnEmptyOne() {
        assertEquals(Draft(), ChatCodec.decodeDraft(null))
        assertEquals(Draft(), ChatCodec.decodeDraft("not json"))
        assertEquals(Draft(), ChatCodec.decodeDraft("""{"text":"ab","ranges":[{"start":0,"end":9,"style":"Bold"}]}"""))
    }
}
