package com.oneloneraven.deaftly.ui.chat

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Draft
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.Quote
import com.oneloneraven.deaftly.core.chat.RichText
import com.oneloneraven.deaftly.core.chat.SpanStyle
import com.oneloneraven.deaftly.core.chat.StyleRange

private fun styled(
    text: String,
    phrase: String,
    style: SpanStyle,
) = RichText.spans(text, listOf(StyleRange(text.indexOf(phrase), text.indexOf(phrase) + phrase.length, style)))

fun orderingConversation(turn: ParticipantId = ParticipantId.B): Conversation =
    Conversation(
        Participant(ParticipantId.A, ColourRole.Indigo, "Sam"),
        Participant(ParticipantId.B, ColourRole.Orange, "Waiter"),
    ).append(styled("Hi! I'm deaf. Could I have pasta arrabbiata please?", "pasta arrabbiata", SpanStyle.Bold))
        .withTurn(ParticipantId.B)
        .append(styled("Sure! Do you want it spicy or mild?", "spicy or mild", SpanStyle.Highlight))
        .withTurn(ParticipantId.A)
        .append(styled("Mild please. And no nuts, I'm allergic.", "no nuts", SpanStyle.Bold), quote = Quote(1, "spicy or mild?"))
        .withTurn(ParticipantId.B)
        .append(styled("No problem. It will take about 15 minutes.", "15 minutes", SpanStyle.Highlight))
        .withTurn(turn)

fun deafUserHasSpoken(): Conversation =
    Conversation(
        Participant(ParticipantId.A, ColourRole.Indigo, "Sam"),
        Participant(ParticipantId.B, ColourRole.Orange, "Waiter"),
    ).append(RichText.spans("Hi! I'm deaf.")).withTurn(ParticipantId.B)

fun scriptConversation(
    them: ColourRole = ColourRole.Gold,
    me: ColourRole = ColourRole.Blue,
    turn: ParticipantId = ParticipantId.A,
): Conversation =
    Conversation(
        Participant(ParticipantId.A, me, "Sam"),
        Participant(ParticipantId.B, them, "Waiter"),
    ).withTurn(ParticipantId.B)
        .append(RichText.spans("Good evening. Are you ready to order?"))
        .withTurn(ParticipantId.A)
        .append(styled("Yes please. I'm deaf, so I'll type. Could I have the pasta arrabbiata?", "pasta arrabbiata", SpanStyle.Bold))
        .withTurn(ParticipantId.B)
        .append(styled("Of course. Do you want it spicy or mild?", "spicy or mild", SpanStyle.Highlight))
        .withTurn(ParticipantId.A)
        .append(RichText.spans("Mild please. And no nuts, I'm allergic."), quote = Quote(2, "spicy or mild?"))
        .withTurn(turn)

fun formattingConversation(): Conversation {
    val everything = "Mild please. And absolutely no nuts, I'm allergic."
    val from = everything.indexOf("absolutely no nuts")
    val to = from + "absolutely no nuts".length
    val all =
        RichText.spans(
            everything,
            listOf(
                StyleRange(from, to, SpanStyle.Bold),
                StyleRange(from, to, SpanStyle.Italic),
                StyleRange(from, to, SpanStyle.Highlight),
            ),
        )
    return Conversation(
        Participant(ParticipantId.A, ColourRole.Indigo, "Sam"),
        Participant(ParticipantId.B, ColourRole.Orange, "Waiter"),
    ).append(styled("Hi! I'm deaf. Could I have pasta arrabbiata please?", "pasta arrabbiata", SpanStyle.Bold))
        .withTurn(ParticipantId.B)
        .append(styled("Sure! Do you want it spicy or mild?", "spicy or mild", SpanStyle.Highlight))
        .withTurn(ParticipantId.A)
        .append(all, quote = Quote(1, "spicy or mild?"))
        .withTurn(ParticipantId.B)
        .append(styled("Noted, with fresh basil on top.", "fresh basil", SpanStyle.Italic))
}

fun formattingDraft(): Draft =
    Draft(
        Composition(
            FormattedText("Of course, no nuts at all", listOf(StyleRange(11, 18, SpanStyle.Bold))),
            selectionStart = 18,
        ),
        Quote(2, "no nuts, I'm allergic."),
    )

val isParticipantNameField = hasSetTextAction() and hasContentDescription("Chat name")

val isMessageField =
    hasSetTextAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription) and !hasContentDescription("Chat name")

internal fun ChatViewModel.setDraft(composition: Composition) = drafts.setComposition(checkNotNull(latestConversation).turn, composition)
