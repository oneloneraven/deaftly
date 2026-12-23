package com.oneloneraven.deaftly.storage

import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Message
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.Quote
import com.oneloneraven.deaftly.core.chat.RichText
import com.oneloneraven.deaftly.core.chat.Span
import com.oneloneraven.deaftly.core.chat.SpanStyle
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.chat.correctWord
import com.oneloneraven.deaftly.ui.chat.orderingConversation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ChatFormatTest {
    @Test
    fun roundTripsParticipantsTurnStyledMessagesAndQuotes() {
        val conversation = orderingConversation()

        assertEquals(conversation, decode(encode(conversation)))
    }

    @Test
    fun roundTripsWordMarksAndCorrections() {
        val conversation =
            Conversation(Participant.defaultA(), Participant.defaultB())
                .appendTranscribed("I can bouque a nite table", listOf(WordMark(6, 12, listOf("book")), WordMark(15, 19, listOf("night"))))
                .correctWord(0, 6, "book")

        assertEquals(conversation, decode(encode(conversation)))
    }

    @Test
    fun marksOutsideTheTextAreDroppedRatherThanLosingTheChat() {
        val encoded =
            encode(Conversation(Participant.defaultA(), Participant.defaultB()).appendTranscribed("Hello"))
                .replace("\"voiceTyped\":true", "\"voiceTyped\":true,\"marks\":[{\"start\":2,\"end\":40},{\"start\":0,\"end\":5}]")

        assertEquals(
            listOf(WordMark(0, 5)),
            decode(encoded)
                .messages
                .single()
                .marks,
        )
    }

    @Test
    fun roundTripsAnEmptyConversationWithUnnamedParticipants() {
        val conversation = Conversation(Participant.defaultA(), Participant.defaultB())

        assertEquals(conversation, decode(encode(conversation)))
    }

    @Test
    fun aChatWhereBothPeopleShareAColourSurvivesARoundTrip() {
        val conversation =
            Conversation(Participant(ParticipantId.A, ColourRole.Gold, "Amira"), Participant(ParticipantId.B, ColourRole.Gold))

        assertEquals(conversation, decode(encode(conversation)))
    }

    @Test
    fun transcribedSurvivesARoundTrip() {
        val conversation = Conversation(Participant.defaultA(), Participant.defaultB()).appendTranscribed("Tuesday")

        assertEquals(conversation, decode(encode(conversation)))
    }

    @Test
    fun messagesWithoutTheFieldReadAsTyped() {
        val encoded =
            """{"a":{"colour":"Red"},"b":{"colour":"Blue"},"turn":"A","messages":[{"author":"A","spans":[{"text":"Hi"}]}]}"""

        assertEquals(
            false,
            decode(encoded)
                .messages
                .single()
                .transcribed,
        )
    }

    @Test
    fun editedSurvivesARoundTrip() {
        val conversation =
            Conversation(Participant.defaultA(), Participant.defaultB())
                .append(RichText.spans("Tuesday"))
                .replaceMessage(0, RichText.spans("Wednesday"), null)

        assertEquals(conversation, decode(encode(conversation)))
        assertEquals(
            true,
            decode(encode(conversation))
                .messages
                .single()
                .edited,
        )
    }

    @Test
    fun messagesWithoutEditedReadAsUnedited() {
        val encoded =
            """{"a":{"colour":"Red"},"b":{"colour":"Blue"},"turn":"A","messages":[{"author":"A","spans":[{"text":"Hi"}]}]}"""

        assertEquals(
            false,
            decode(encoded)
                .messages
                .single()
                .edited,
        )
    }

    @Test
    fun theCommittedVersionOneFileStillReads() {
        val chat = checkNotNull(decodeSavedChat("id", example))

        val expected =
            Conversation(
                participantA = Participant(ParticipantId.A, ColourRole.Indigo, "Amira"),
                participantB = Participant(ParticipantId.B, ColourRole.Orange, "Kwame"),
                messages =
                    listOf(
                        Message(
                            id = 0,
                            author = ParticipantId.A,
                            spans =
                                listOf(
                                    Span("I'm "),
                                    Span("allergic", setOf(SpanStyle.Bold, SpanStyle.Highlight)),
                                    Span(" to nuts", setOf(SpanStyle.Italic)),
                                ),
                            edited = true,
                        ),
                        Message(
                            id = 1,
                            author = ParticipantId.B,
                            spans = listOf(Span("I can bouque a table")),
                            quote = Quote(0, "to nuts"),
                            transcribed = true,
                            marks = listOf(WordMark(6, 12, listOf("book", "back"))),
                        ),
                    ),
                turn = ParticipantId.B,
            )
        assertEquals(SavedChat("id", expected, 1_766_502_000_000), chat)
    }

    @Test
    fun aVersionItDoesNotKnowIsUnreadableRatherThanGuessedAt() {
        assertNull(decodeSavedChat("id", example.replace("\"version\": 1", "\"version\": 2")))

        val open = encode(StoredChat("id", ChatScreenKind.Transcribe, 1, 2, OpenChat(orderingConversation()))).decodeToString()
        assertNotNull(decodeStoredChat("id", open.toByteArray()))
        assertNull(decodeStoredChat("id", open.replace("\"version\":1", "\"version\":2").toByteArray()))
    }

    @Test
    fun everyStoredValueKeepsItsNameOnFile() {
        assertEquals(
            mapOf("A" to ParticipantId.A, "B" to ParticipantId.B),
            names(ParticipantId.entries, ChatSideDto.serializer()) {
                it.toSideDto()
            },
        )
        assertEquals(
            mapOf(
                "Red" to ColourRole.Red,
                "Orange" to ColourRole.Orange,
                "Gold" to ColourRole.Gold,
                "Green" to ColourRole.Green,
                "Blue" to ColourRole.Blue,
                "Indigo" to ColourRole.Indigo,
            ),
            names(ColourRole.entries, ChatColourDto.serializer()) { it.toChatDto() },
        )
        assertEquals(
            mapOf("Bold" to SpanStyle.Bold, "Italic" to SpanStyle.Italic, "Highlight" to SpanStyle.Highlight),
            names(SpanStyle.entries, ChatStyleDto.serializer()) { it.toDto() },
        )
        assertEquals(
            mapOf(
                "SideBySide" to ChatScreenKind.SideBySide,
                "FaceToFace" to ChatScreenKind.FaceToFace,
                "Transcribe" to ChatScreenKind.Transcribe,
            ),
            names(ChatScreenKind.entries, ChatScreenDto.serializer()) { it.toDto() },
        )
    }

    private val example = checkNotNull(javaClass.getResource("/chats/saved-chat-v1.json")).readText()

    private fun <T, D> names(
        values: List<T>,
        serializer: KSerializer<D>,
        toDto: (T) -> D,
    ): Map<String, T> = values.associateBy { json.encodeToString(serializer, toDto(it)).trim('"') }
}

private val json = Json { ignoreUnknownKeys = true }

private fun encode(conversation: Conversation) = json.encodeToString(ConversationDto.serializer(), conversation.toDto())

private fun decode(encoded: String) = json.decodeFromString(ConversationDto.serializer(), encoded).toDomain()
