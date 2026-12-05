package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardDeletion
import dev.sabti.againandagain.core.card.CardKind
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.card.Review
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.days

class SyncJsonTest {
    @Test
    fun requestAndReplyRoundTripEveryDomainField() {
        val active = Card(
            "a", "SQL \"indexes\"", "Why?\nHow?", "Café & 日本語", CardSource.Link("https://example.org"),
            DAY_ONE, DAY_ONE + 1.days, CardSchedule.Active(DAY_ONE + 4.days, 1),
            listOf(Review(DAY_ONE + 1.days, Recall.REMEMBERED, 0)), DAY_ONE + 2.days, DAY_ONE + 1.days,
        )
        val learned = active.copy(
            id = "b",
            source = CardSource.Chat,
            schedule = CardSchedule.Learned(DAY_ONE + 100.days),
        )
        val changes = CardChanges(listOf(active, learned), listOf(CardDeletion("c", DAY_ONE)))
        val reading = active.copy(reviews = listOf(Review(DAY_ONE, Recall.REVISED, 0)))
        val revised = CardChanges(listOf(reading))
        val readingRequest = SyncRequest("database", 43, revised)
        val readingReply = SyncReply("database", 44, revised)
        val json = SyncJson.encodeRequest(readingRequest)
        assertEquals(true, json.contains("\"version\":2"))
        assertEquals(SyncDecode.Valid(readingRequest), SyncJson.decodeRequest(json))
        assertEquals(SyncDecode.Valid(readingReply), SyncJson.decodeReply(SyncJson.encodeReply(readingReply)))
        assertEquals(SyncDecode.Invalid, SyncJson.decodeRequest(json.replace("\"version\":2", "\"version\":1")))
        val request = SyncRequest("database", 42, changes)
        assertEquals(true, SyncJson.encodeRequest(request).contains("\"version\":1"))
        val reply = SyncReply("database", 43, changes)
        assertEquals(
            request,
            assertIs<SyncDecode.Valid<SyncRequest>>(SyncJson.decodeRequest(SyncJson.encodeRequest(request))).value,
        )
        assertEquals(
            reply,
            assertIs<SyncDecode.Valid<SyncReply>>(SyncJson.decodeReply(SyncJson.encodeReply(reply))).value,
        )
    }

    @Test
    fun chaptersRoundTripAsVersionThree() {
        val chapter = Card(
            "chapter", "Systole architecture", "", "", CardSource.Chat,
            DAY_ONE, DAY_ONE, CardSchedule.Active(DAY_ONE + 1.days, 0), kind = CardKind.CHAPTER,
        )
        val part = Card(
            "part", "Systole", "What does the gateway do?", "Routes requests.", CardSource.Chat,
            DAY_ONE, DAY_ONE, CardSchedule.Active(DAY_ONE + 1.days, 0), chapterId = "chapter",
        )
        val request = SyncRequest("database", 1, CardChanges(listOf(chapter, part)))
        val json = SyncJson.encodeRequest(request)

        assertEquals(true, json.contains("\"version\":3"))
        assertEquals(SyncDecode.Valid(request), SyncJson.decodeRequest(json))
        assertEquals(SyncDecode.Invalid, SyncJson.decodeRequest(json.replace("\"version\":3", "\"version\":2")))
        val nested = CardChanges(listOf(chapter.copy(chapterId = "other")))
        assertEquals(SyncDecode.Invalid, SyncJson.decodeRequest(SyncJson.encodeRequest(SyncRequest("d", 0, nested))))
        val unnamed = CardChanges(listOf(chapter.copy(topic = " ")))
        assertEquals(SyncDecode.Invalid, SyncJson.decodeRequest(SyncJson.encodeRequest(SyncRequest("d", 0, unnamed))))
    }

    @Test
    fun rejectsMalformedMessagesAndUnsupportedVersions() {
        assertEquals(SyncDecode.Invalid, SyncJson.decodeRequest("not json"))
        assertEquals(SyncDecode.Invalid, SyncJson.decodeRequest("{}"))
        assertEquals(SyncDecode.Invalid, SyncJson.decodeRequest("{\"databaseId\":\"d\",\"cursor\":-1}"))
        assertEquals(
            SyncDecode.UnsupportedVersion,
            SyncJson.decodeRequest("{\"version\":4,\"databaseId\":\"d\",\"cursor\":0}"),
        )
    }

    @Test
    fun invalidCardsRejectTheWholeBatch() {
        val invalid = Card(
            "a",
            "SQL",
            "Why?",
            "Answer",
            CardSource.Chat,
            DAY_ONE,
            DAY_ONE,
            CardSchedule.Active(DAY_ONE, -1),
        )
        val request = SyncRequest("database", changes = CardChanges(listOf(invalid)))
        assertEquals(SyncDecode.Invalid, SyncJson.decodeRequest(SyncJson.encodeRequest(request)))
    }

    @Test
    fun settingsNeverAppearOnTheWire() {
        val json = SyncJson.encodeRequest(SyncRequest("database"))
        assertEquals(false, json.contains("setting"))
        assertEquals(false, json.contains("reminder"))
        assertIs<SyncDecode.Valid<SyncRequest>>(SyncJson.decodeRequest(json.dropLast(1) + ",\"futureField\":true}"))
    }
}
