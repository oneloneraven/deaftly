package com.oneloneraven.deaftly.storage

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Draft
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.RichText
import com.oneloneraven.deaftly.ui.chat.FakeOpenChatFiles
import com.oneloneraven.deaftly.ui.chat.storedChat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class OpenChatsTest {
    private val empty = Conversation(Participant.defaultA(), Participant.defaultB())

    private fun chat(vararg lines: String) = OpenChat(lines.fold(empty) { chat, line -> chat.append(RichText.spans(line)) })

    private var now = 1_000L

    private fun TestScope.chats(files: FakeOpenChatFiles) = OpenChats(files, backgroundScope) { now }.also { runCurrent() }

    @Test
    fun theFirstMessageIsWrittenStraightAway() =
        runTest {
            val files = FakeOpenChatFiles()
            chats(files).session(ChatScreenKind.SideBySide).update(chat("Hello"))
            runCurrent()

            assertEquals(chat("Hello"), files.stored?.content)
        }

    @Test
    fun changesInQuickSuccessionAreWrittenTogetherShortlyAfter() =
        runTest {
            val files = FakeOpenChatFiles()
            val session = chats(files).session(ChatScreenKind.SideBySide)
            session.update(chat("One"))
            runCurrent()
            session.update(chat("One", "Two"))
            session.update(chat("One", "Two", "Three"))
            runCurrent()
            assertEquals(chat("One"), files.stored?.content)

            advanceTimeBy(600)

            assertEquals(chat("One", "Two", "Three"), files.stored?.content)
        }

    @Test
    fun endingDeletesTheFileWithoutWaiting() =
        runTest {
            val files = FakeOpenChatFiles()
            val chats = chats(files)
            val session = chats.session(ChatScreenKind.SideBySide)
            session.update(chat("Hello"))
            runCurrent()
            val id = assertNotNull(files.stored).id

            session.end()
            runCurrent()

            assertEquals(listOf(id), files.deleted)
            assertNull(files.stored)
            assertNull(chats.unfinished.value)
        }

    @Test
    fun aFailedWriteIsTriedAgainEvenIfNothingElseIsSaid() =
        runTest {
            val files = FakeOpenChatFiles(failSaves = true)
            chats(files).session(ChatScreenKind.SideBySide).update(chat("One"))
            runCurrent()
            assertNull(files.stored)

            files.failSaves = false
            advanceTimeBy(6_000)

            assertEquals(chat("One"), files.stored?.content)
        }

    @Test
    fun aChatEndedWhileItsWritesFailIsNotWrittenLater() =
        runTest {
            val files = FakeOpenChatFiles(failSaves = true)
            val session = chats(files).session(ChatScreenKind.SideBySide)
            session.update(chat("One"))
            runCurrent()

            session.end()
            files.failSaves = false
            advanceTimeBy(6_000)

            assertNull(files.stored)
        }

    @Test
    fun aBlankChatIsNeverWrittenAndClearingOneRemovesIt() =
        runTest {
            val files = FakeOpenChatFiles()
            val chats = chats(files)
            val session = chats.session(ChatScreenKind.SideBySide)
            session.update(OpenChat(empty, mapOf(ParticipantId.A to Draft())))
            runCurrent()
            assertNull(files.stored)

            session.update(OpenChat(empty, mapOf(ParticipantId.A to Draft(Composition(FormattedText("Hi"))))))
            runCurrent()
            assertNotNull(files.stored)

            session.update(OpenChat(empty, mapOf(ParticipantId.A to Draft())))
            runCurrent()
            assertNull(files.stored)
        }

    @Test
    fun aChatFromBeforeTheAppClosedIsRecoveredUntilItsScreenPicksItUp() =
        runTest {
            val chats = chats(FakeOpenChatFiles(storedChat(chat("Hello").conversation, screen = ChatScreenKind.Transcribe)))
            assertTrue(assertNotNull(chats.unfinished.value).recovered)

            assertNull(chats.session(ChatScreenKind.SideBySide).resume())
            assertEquals(chat("Hello"), chats.session(ChatScreenKind.Transcribe).resume())

            assertFalse(assertNotNull(chats.unfinished.value).recovered)
        }

    @Test
    fun changesKeepTheTimeItStartedAndNoteTheLastOne() =
        runTest {
            val chats = chats(FakeOpenChatFiles())
            val session = chats.session(ChatScreenKind.SideBySide)
            session.update(chat("One"))
            now = 5_000L
            session.update(chat("One", "Two"))

            val stored = assertNotNull(chats.unfinished.value)
            assertEquals(1_000L, stored.startedAt)
            assertEquals(5_000L, stored.changedAt)
        }

    @Test
    fun continuingKeepsTheSameChatAndTheScreenItLeftCanNoLongerChangeIt() =
        runTest {
            val chats = chats(FakeOpenChatFiles())
            val transcribe = chats.session(ChatScreenKind.Transcribe)
            transcribe.update(chat("Hello"))
            val id = assertNotNull(chats.unfinished.value).id

            transcribe.continueSideBySide(chat("Hello", "And"))
            transcribe.update(chat("Too late"))

            val carried = assertNotNull(chats.unfinished.value)
            assertEquals(id, carried.id)
            assertEquals(ChatScreenKind.SideBySide, carried.screen)
            assertEquals(chat("Hello", "And"), chats.session(ChatScreenKind.SideBySide).resume())
        }

    @Test
    fun aSecondScreenCannotOverwriteAnUnfinishedChat() =
        runTest {
            val chats = chats(FakeOpenChatFiles())
            chats.session(ChatScreenKind.Transcribe).update(chat("Important"))

            val other = chats.session(ChatScreenKind.SideBySide)
            other.update(chat("Other"))
            other.end()

            assertEquals(chat("Important"), chats.unfinished.value?.content)
        }

    @Test
    fun aChatThatWaitedBlankBehindAnotherIsKeptOnceTheOtherEnds() =
        runTest {
            val chats = chats(FakeOpenChatFiles())
            val behind = chats.session(ChatScreenKind.SideBySide)
            behind.update(OpenChat(empty))
            chats.session(ChatScreenKind.Transcribe).run {
                update(chat("Hello"))
                end()
            }

            behind.update(chat("Now me"))

            assertEquals(chat("Now me"), chats.unfinished.value?.content)
        }

    @Test
    fun discardingStopsItsScreenBringingItBackAndTheNextChatIsANewOne() =
        runTest {
            val files = FakeOpenChatFiles()
            val chats = chats(files)
            val session = chats.session(ChatScreenKind.Transcribe)
            session.update(chat("Hello"))
            runCurrent()
            val id = assertNotNull(files.stored).id

            chats.discard()
            session.update(chat("Hello", "Late"))
            chats.session(ChatScreenKind.SideBySide).update(chat("New"))
            advanceTimeBy(600)

            assertEquals(listOf(id), files.deleted)
            assertNotEquals(id, files.stored?.id)
            assertEquals(chat("New"), files.stored?.content)
        }

    @Test
    fun aLostChatIsReportedUntilAcknowledged() =
        runTest {
            val chats = chats(FakeOpenChatFiles(lostOne = true))
            assertTrue(chats.lost.value)

            chats.acknowledgeLost()

            assertFalse(chats.lost.value)
        }
}
