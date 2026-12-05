package dev.sabti.againandagain.core.wheel

import app.cash.sqldelight.db.SqlDriver
import dev.sabti.againandagain.core.card.CardKind
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.ChapterProblem
import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.card.sampleNewCard
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.createTestSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days

class ChapterWheelTest {
    private val driver: SqlDriver = createTestSqlDriver()
    private val clock = TestClock(DAY_ONE)
    private var lastId = 0

    @AfterTest
    fun closeDriver() {
        driver.close()
    }

    @Test
    fun aChapterReplacesItsCardsOnTheWheelAndStartsFromTheirProgress() = runChapterTest { wheel ->
        val gateway = add(wheel, "Systole architecture", "What does the gateway do?")
        val ledger = add(wheel, "Systole architecture", "Where is the ledger kept?")
        val other = add(wheel, "SQL", "What is a covering index?")
        clock.advanceBy(2.days)
        wheel.review(gateway, Recall.REMEMBERED)

        val chapter = assertIs<MakeChapterResult.Made>(
            wheel.makeChapter("  Systole architecture ", listOf(gateway, ledger)),
        ).chapter

        assertEquals(CardKind.CHAPTER, chapter.kind)
        assertEquals("Systole architecture", chapter.topic)
        assertEquals(listOf(gateway, ledger), chapter.parts.map { it.id })
        // Due when the earliest card is due (the ledger, never reviewed), at the lowest ladder step.
        assertEquals(CardSchedule.Active(DAY_ONE + 1.days, 0), chapter.schedule)
        assertEquals(setOf(chapter.id, other), wheel.cards().map { it.id }.toSet())
        // Both are due at the same time; the card saved first comes first.
        assertEquals(listOf(other, chapter.id), wheel.due().map { it.id })
        assertEquals(chapter.id, wheel.find(gateway)?.chapterId)
        assertEquals(1, wheel.find(gateway)?.reviews?.size, "a card keeps its own history inside the chapter")
    }

    @Test
    fun reviewingAPartReviewsItsChapterOnce() = runChapterTest { wheel ->
        val ids = listOf(add(wheel, "Systole", "Q1"), add(wheel, "Systole", "Q2"))
        clock.advanceBy(1.days)
        val chapter = assertIs<MakeChapterResult.Made>(wheel.makeChapter("Systole", ids)).chapter

        val reviewed = assertIs<ReviewResult.Reviewed>(wheel.review(ids[1], Recall.REMEMBERED)).card

        assertEquals(chapter.id, reviewed.id)
        assertEquals(1, reviewed.reviews.size)
        assertEquals(CardSchedule.Active(clock.now() + 3.days, 1), reviewed.schedule)
        assertEquals(emptyList(), wheel.find(ids[1])?.reviews, "the part's own history is unchanged")
        assertEquals(ReviewDueResult.NotDue, wheel.reviewDue(ids[0], Recall.FORGOT))
    }

    @Test
    fun splittingAChapterReturnsItsCardsWithTheChapterSchedule() = runChapterTest { wheel ->
        val ids = listOf(add(wheel, "Systole", "Q1"), add(wheel, "Systole", "Q2"))
        clock.advanceBy(1.days)
        val chapter = assertIs<MakeChapterResult.Made>(wheel.makeChapter("Systole", ids)).chapter
        val reviewed = assertIs<ReviewResult.Reviewed>(wheel.review(chapter.id, Recall.REMEMBERED)).card

        val cards = assertIs<SplitChapterResult.Split>(wheel.splitChapter(chapter.id)).cards

        assertEquals(ids.toSet(), cards.map { it.id }.toSet())
        assertTrue(cards.all { it.chapterId == null && it.schedule == reviewed.schedule })
        assertEquals(ids.toSet(), wheel.cards().map { it.id }.toSet())
        assertNull(wheel.find(chapter.id))
        assertEquals(SplitChapterResult.NotAChapter, wheel.splitChapter(ids[0]))
        assertEquals(SplitChapterResult.CardNotFound, wheel.splitChapter(chapter.id))
    }

    @Test
    fun deletingAChapterDeletesItsCards() = runChapterTest { wheel ->
        val ids = listOf(add(wheel, "Systole", "Q1"), add(wheel, "Systole", "Q2"))
        val keep = add(wheel, "SQL", "Q3")
        val chapter = assertIs<MakeChapterResult.Made>(wheel.makeChapter("Systole", ids)).chapter

        assertEquals(DeleteCardResult.Deleted, wheel.delete(chapter.id))

        assertEquals(listOf(keep), wheel.cards().map { it.id })
        assertNull(wheel.find(ids[0]))
    }

    @Test
    fun aChapterIsRenamedAndFoundThroughItsParts() = runChapterTest { wheel ->
        val ids = listOf(add(wheel, "Systole", "What does the gateway do?"), add(wheel, "Systole", "Q2"))
        val chapter = assertIs<MakeChapterResult.Made>(wheel.makeChapter("Systole", ids)).chapter

        val renamed = assertIs<RenameChapterResult.Renamed>(wheel.renameChapter(chapter.id, "Systole design")).chapter

        assertEquals("Systole design", renamed.topic)
        assertEquals(RenameChapterResult.Invalid, wheel.renameChapter(chapter.id, " "))
        assertEquals(RenameChapterResult.Invalid, wheel.renameChapter(ids[0], "Not a chapter"))
        assertEquals(listOf(chapter.id), wheel.search(listOf("gateway")).map { it.id })
        assertEquals(2, wheel.search(listOf("gateway")).single().parts.size)
    }

    @Test
    fun invalidChaptersChangeNothing() = runChapterTest { wheel ->
        val ids = listOf(add(wheel, "Systole", "Q1"), add(wheel, "Systole", "Q2"), add(wheel, "Systole", "Q3"))
        val chapter = assertIs<MakeChapterResult.Made>(wheel.makeChapter("Systole", ids.take(2))).chapter

        assertEquals(MakeChapterResult.Invalid(ChapterProblem.BLANK_TITLE), wheel.makeChapter(" ", ids))
        assertEquals(MakeChapterResult.Invalid(ChapterProblem.TOO_FEW_CARDS), wheel.makeChapter("A", listOf(ids[2])))
        assertEquals(
            MakeChapterResult.Invalid(ChapterProblem.UNKNOWN_CARD),
            wheel.makeChapter("A", listOf(ids[2], "missing")),
        )
        assertEquals(
            MakeChapterResult.Invalid(ChapterProblem.NOT_A_SINGLE_CARD),
            wheel.makeChapter("A", listOf(ids[0], ids[2])),
        )
        assertEquals(
            MakeChapterResult.Invalid(ChapterProblem.NOT_A_SINGLE_CARD),
            wheel.makeChapter("A", listOf(chapter.id, ids[2])),
        )
        assertEquals(2, wheel.cards().size)
    }

    @Test
    fun cardsSharingATopicAreSuggestedUntilDismissed() = runChapterTest { wheel ->
        val ids = listOf(add(wheel, "Systole architecture", "Q1"), add(wheel, "systole  Architecture", "Q2"))
        add(wheel, "SQL", "Q3")

        val suggestion = wheel.chapterSuggestions().single()

        assertEquals("Systole architecture", suggestion.title)
        assertEquals(ids, suggestion.cardIds)
        assertNull(suggestion.assistantSuggestionId)
        wheel.dismissChapterSuggestion(suggestion)
        assertEquals(emptyList(), wheel.chapterSuggestions())
        // A new card in the group makes a different group, which is suggested again.
        val third = add(wheel, "Systole architecture", "Q4")
        assertEquals(ids + third, wheel.chapterSuggestions().single().cardIds)
    }

    @Test
    fun anAssistantSuggestionComesFirstAndIsClearedWhenAccepted() = runChapterTest { wheel ->
        val gateway = add(wheel, "Gateway", "Q1")
        val ledger = add(wheel, "Ledger", "Q2")
        add(wheel, "SQL", "Q3")
        add(wheel, "SQL", "Q4")

        val stored = assertIs<SuggestChapterResult.Suggested>(
            wheel.suggestChapter("Systole architecture", listOf(gateway, ledger)),
        ).suggestion

        assertEquals(listOf("Systole architecture", "SQL"), wheel.chapterSuggestions().map { it.title })
        assertEquals(stored, wheel.chapterSuggestions().first())
        assertEquals(
            SuggestChapterResult.Invalid(ChapterProblem.TOO_FEW_CARDS),
            wheel.suggestChapter("A", listOf(gateway)),
        )
        wheel.makeChapter(stored.title, stored.cardIds)
        assertEquals(listOf("SQL"), wheel.chapterSuggestions().map { it.title })
    }

    @Test
    fun anAssistantSuggestionWhoseCardsLeftIsDropped() = runChapterTest { wheel ->
        val ids = listOf(add(wheel, "Gateway", "Q1"), add(wheel, "Ledger", "Q2"))
        wheel.suggestChapter("Systole", ids)

        wheel.delete(ids[0])

        assertEquals(emptyList(), wheel.chapterSuggestions())
    }

    private suspend fun add(wheel: RevisionWheel, topic: String, question: String): String =
        assertIs<AddCardResult.Added>(wheel.add(sampleNewCard(topic = topic, question = question))).card.id

    private fun runChapterTest(block: suspend TestScope.(RevisionWheel) -> Unit) = runTest {
        val database = WheelDatabase(driver)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val wheel = RevisionWheel(
            CardRepository(database, dispatcher),
            SettingRepository(database, dispatcher),
            clock,
            newId = { "card-${++lastId}" },
        )
        wheel.setJoinDelay(1.days)
        block(wheel)
    }
}
