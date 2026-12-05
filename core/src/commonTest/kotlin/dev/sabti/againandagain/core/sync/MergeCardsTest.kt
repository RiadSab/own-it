package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardDeletion
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.card.Review
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

class MergeCardsTest {
    @Test
    fun newCardsOnEitherSideAreKeptInStableOrder() {
        val first = changes(card("b"))
        val second = changes(card("a"))
        assertEquals(changes(card("a"), card("b")), mergeCardChanges(first, second))
        assertEquals(mergeCardChanges(first, second), mergeCardChanges(second, first))
    }

    @Test
    fun joiningAChapterTravelsWithTheScheduleSoANewerEditKeepsIt() {
        val initial = card()
        val joined = initial.copy(chapterId = "chapter", scheduleChangedAt = DAY_ONE + 8.hours)
        val edited = initial.copy(answer = "Suspends the outer transaction.", textsChangedAt = DAY_ONE + 9.hours)

        val merged = mergeCardChanges(changes(joined), changes(edited)).cards.single()

        assertEquals("chapter", merged.chapterId)
        assertEquals("Suspends the outer transaction.", merged.answer)
        assertEquals(merged, mergeCardChanges(changes(edited), changes(joined)).cards.single())
    }

    @Test
    fun newerTextsAndAnEarlierReviewBothSurvive() {
        val initial = card()
        val edited = initial.copy(
            topic = "Transactions",
            answer = "Suspends the outer transaction.",
            source = CardSource.Link("https://docs.spring.io"),
            textsChangedAt = DAY_ONE + 9.hours,
        )
        val reviewed = initial.copy(
            joinsWheelAt = DAY_ONE + 8.hours,
            schedule = CardSchedule.Active(DAY_ONE + 3.days, 1),
            reviews = listOf(Review(DAY_ONE + 8.hours, Recall.REMEMBERED, 0)),
            scheduleChangedAt = DAY_ONE + 8.hours,
        )
        val expected = edited.copy(
            joinsWheelAt = reviewed.joinsWheelAt,
            schedule = reviewed.schedule,
            reviews = reviewed.reviews,
            scheduleChangedAt = reviewed.scheduleChangedAt,
        )
        assertEquals(changes(expected), mergeCardChanges(changes(edited), changes(reviewed)))
        assertEquals(changes(expected), mergeCardChanges(changes(reviewed), changes(edited)))
    }

    @Test
    fun newestScheduleIncludesItsWholeHistoryInsteadOfCombiningTwoBranches() {
        val first = card().copy(
            schedule = CardSchedule.Active(DAY_ONE + 3.days, 1),
            reviews = listOf(Review(DAY_ONE + 8.hours, Recall.REMEMBERED, 0)),
            scheduleChangedAt = DAY_ONE + 8.hours,
        )
        val second = card().copy(
            schedule = CardSchedule.Active(DAY_ONE + 1.days),
            reviews = listOf(Review(DAY_ONE + 9.hours, Recall.FORGOT, 0)),
            scheduleChangedAt = DAY_ONE + 9.hours,
        )
        assertEquals(changes(second), mergeCardChanges(changes(first), changes(second)))
    }

    @Test
    fun correctionWinsByChangeTimeEvenThoughTheReviewTimeIsUnchanged() {
        val original = card().copy(
            schedule = CardSchedule.Learned(DAY_ONE + 8.hours),
            reviews = listOf(Review(DAY_ONE + 8.hours, Recall.REMEMBERED, 5)),
            scheduleChangedAt = DAY_ONE + 8.hours,
        )
        val corrected = original.copy(
            schedule = CardSchedule.Active(DAY_ONE + 1.days),
            reviews = original.reviews.map { it.copy(recall = Recall.FORGOT) },
            scheduleChangedAt = DAY_ONE + 9.hours,
        )
        assertEquals(changes(corrected), mergeCardChanges(changes(original), changes(corrected)))
    }

    @Test
    fun deletionOnEitherSideWinsEvenAgainstANewerEdit() {
        val deletion = CardChanges(deletions = listOf(CardDeletion("a", DAY_ONE)))
        val newer = changes(card().copy(textsChangedAt = DAY_ONE + 2.days))
        assertEquals(deletion, mergeCardChanges(deletion, newer))
        assertEquals(deletion, mergeCardChanges(newer, deletion))
    }

    @Test
    fun newestDeletionMarkIsKeptAndUnknownDeletionsAreKept() {
        val first = CardChanges(deletions = listOf(CardDeletion("a", DAY_ONE)))
        val second = CardChanges(deletions = listOf(CardDeletion("a", DAY_ONE + 1.days), CardDeletion("b", DAY_ONE)))
        assertEquals(second, mergeCardChanges(first, second))
    }

    @Test
    fun equalTimesConvergeAndRepeatedSyncIsIdempotent() {
        val first = changes(card().copy(answer = "Answer A", reviews = listOf(Review(DAY_ONE, Recall.FORGOT, 0))))
        val second = changes(card().copy(answer = "Answer B", schedule = CardSchedule.Learned(DAY_ONE)))
        val merged = mergeCardChanges(first, second)
        assertEquals(merged, mergeCardChanges(second, first))
        assertEquals(merged, mergeCardChanges(merged, first))
        assertEquals(merged, mergeCardChanges(merged, second))
        assertEquals(merged, mergeCardChanges(merged, merged))
    }

    @Test
    fun duplicateAndUnorderedChangesProduceTheSameResult() {
        val a = changes(card())
        val b = changes(card().copy(question = "B?"))
        val c = changes(card().copy(answer = "C", textsChangedAt = DAY_ONE + 1.hours))
        assertEquals(mergeCardChanges(mergeCardChanges(a, b), c), mergeCardChanges(a, mergeCardChanges(b, c)))
        assertEquals(mergeCardChanges(a, c), mergeCardChanges(CardChanges(a.cards + a.cards), c))
    }

    private fun changes(vararg cards: Card): CardChanges = CardChanges(cards.toList())

    private fun card(id: String = "a"): Card = Card(
        id,
        "Spring",
        "What does REQUIRES_NEW do?",
        "An independent transaction.",
        CardSource.Chat,
        DAY_ONE,
        DAY_ONE + 1.days,
        CardSchedule.Active(DAY_ONE + 1.days),
    )
}
