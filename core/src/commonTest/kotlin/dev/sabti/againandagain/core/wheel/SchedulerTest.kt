package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.card.NewCardProblem
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.card.Review
import dev.sabti.againandagain.core.card.sampleNewCard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class SchedulerTest {
    private val scheduler = Scheduler()

    @Test
    fun defaultsMatchTheAgreedRules() {
        assertEquals(1.days, Scheduler.DEFAULT_JOIN_DELAY)
        assertEquals(30.days, Scheduler.MAX_JOIN_DELAY)
        assertEquals(listOf(3.days, 7.days, 14.days, 30.days, 60.days), scheduler.gaps)
        assertEquals(1.days, scheduler.gapAfterForgetting)
    }

    @Test
    fun ladderNeedsAtLeastOneGap() {
        assertFailsWith<IllegalArgumentException> { Scheduler(gaps = emptyList()) }
    }

    @Test
    fun newCardJoinsTheWheelAfterTheDelayAndIsDueThen() {
        val card = newCard()

        assertEquals(DAY_ONE, card.createdAt)
        assertEquals(DAY_ONE + 1.days, card.joinsWheelAt)
        assertEquals(CardSchedule.Active(nextReviewAt = DAY_ONE + 1.days, ladderStep = 0), card.schedule)
        assertEquals(emptyList(), card.reviews)
    }

    @Test
    fun joinDelayComesFromTheSettings() {
        val card = scheduler.create(sampleNewCard(), id = "card-1", now = DAY_ONE, joinDelay = 3.days)

        assertEquals(DAY_ONE + 3.days, assertIs<NewCardResult.Created>(card).card.joinsWheelAt)
    }

    @Test
    fun newCardTextsAreTrimmed() {
        val result = scheduler.create(sampleNewCard(topic = "  Spring transactions "), id = "card-1", now = DAY_ONE)

        assertEquals("Spring transactions", assertIs<NewCardResult.Created>(result).card.topic)
    }

    @Test
    fun invalidNewCardIsRejectedWithItsProblems() {
        val result = scheduler.create(sampleNewCard(question = " "), id = "card-1", now = DAY_ONE)

        assertEquals(NewCardResult.Invalid(listOf(NewCardProblem.BLANK_QUESTION)), result)
    }

    @Test
    fun eachRememberedReviewClimbsOneStepOfTheLadder() {
        var card = newCard()
        var reviewedAt = DAY_ONE + 1.days
        val gapsSeen = mutableListOf<Long>()

        repeat(5) {
            card = scheduler.review(card, Recall.REMEMBERED, reviewedAt)
            val next = assertIs<CardSchedule.Active>(card.schedule).nextReviewAt
            gapsSeen += (next - reviewedAt).inWholeDays
            reviewedAt = next
        }

        assertEquals(listOf(3L, 7L, 14L, 30L, 60L), gapsSeen)
        assertEquals(5, assertIs<CardSchedule.Active>(card.schedule).ladderStep)
    }

    @Test
    fun rememberingTheCardAtTheEndOfTheLongestGapMakesItLearned() {
        val learnedAt = DAY_ONE + 200.days

        val card = scheduler.review(cardOnStep(5), Recall.REMEMBERED, learnedAt)

        assertEquals(CardSchedule.Learned(learnedAt), card.schedule)
    }

    @Test
    fun forgettingBringsTheCardBackNextDayAtTheBottomOfTheLadder() {
        val reviewedAt = DAY_ONE + 20.days

        val card = scheduler.review(cardOnStep(3), Recall.FORGOT, reviewedAt)

        assertEquals(CardSchedule.Active(nextReviewAt = reviewedAt + 1.days, ladderStep = 0), card.schedule)
    }

    @Test
    fun linkedReadingRepeatsTheCurrentIntervalAndKeepsTheStep() {
        val reviewedAt = DAY_ONE + 100.days
        for ((step, days) in listOf(0 to 3, 1 to 3, 2 to 7, 5 to 60)) {
            val card = scheduler.review(cardOnStep(step), Recall.REVISED, reviewedAt)
            assertEquals(CardSchedule.Active(reviewedAt + days.days, step), card.schedule)
            assertEquals(Review(reviewedAt, Recall.REVISED, step), card.reviews.last())
        }
    }

    @Test
    fun rememberingAfterForgettingStartsTheLadderAgain() {
        val forgotten = scheduler.review(cardOnStep(4), Recall.FORGOT, DAY_ONE + 30.days)
        val reviewedAt = DAY_ONE + 31.days

        val card = scheduler.review(forgotten, Recall.REMEMBERED, reviewedAt)

        assertEquals(CardSchedule.Active(nextReviewAt = reviewedAt + 3.days, ladderStep = 1), card.schedule)
    }

    @Test
    fun lateReviewCountsTheGapFromTheReviewNotFromTheDueTime() {
        // Due on 12 December with a 14-day gap next, reviewed three days late on 15 December.
        val due = Instant.parse("2026-12-12T10:00:00Z")
        val card = cardOnStep(2).copy(schedule = CardSchedule.Active(nextReviewAt = due, ladderStep = 2))
        val reviewedAt = Instant.parse("2026-12-15T10:00:00Z")

        val reviewed = scheduler.review(card, Recall.REMEMBERED, reviewedAt)

        assertEquals(
            Instant.parse("2026-12-29T10:00:00Z"),
            assertIs<CardSchedule.Active>(reviewed.schedule).nextReviewAt,
        )
    }

    @Test
    fun reviewIsAddedToTheHistoryWithTheStepBeforeIt() {
        val reviewedAt = DAY_ONE + 10.days

        val card = scheduler.review(cardOnStep(2), Recall.FORGOT, reviewedAt)

        assertEquals(listOf(Review(reviewedAt, Recall.FORGOT, ladderStepBefore = 2)), card.reviews)
    }

    @Test
    fun reviewBeforeTheCardJoinedMakesItJoin() {
        val reviewedAt = DAY_ONE + 2.hours

        val card = scheduler.review(newCard(), Recall.REMEMBERED, reviewedAt)

        assertEquals(reviewedAt, card.joinsWheelAt)
        assertEquals(CardSchedule.Active(nextReviewAt = reviewedAt + 3.days, ladderStep = 1), card.schedule)
    }

    @Test
    fun reviewAfterJoiningKeepsTheJoinTime() {
        val card = scheduler.review(newCard(), Recall.REMEMBERED, DAY_ONE + 5.days)

        assertEquals(DAY_ONE + 1.days, card.joinsWheelAt)
    }

    @Test
    fun reviewOfALearnedCardBringsItBackFirst() {
        val learned = newCard().copy(schedule = CardSchedule.Learned(DAY_ONE + 100.days))
        val reviewedAt = DAY_ONE + 150.days

        val card = scheduler.review(learned, Recall.REMEMBERED, reviewedAt)

        assertEquals(CardSchedule.Active(nextReviewAt = reviewedAt + 3.days, ladderStep = 1), card.schedule)
        assertEquals(0, card.reviews.last().ladderStepBefore)
    }

    @Test
    fun bringingBackALearnedCardMakesItDueNowAtTheBottomOfTheLadder() {
        val learned = newCard().copy(schedule = CardSchedule.Learned(DAY_ONE + 100.days))
        val now = DAY_ONE + 150.days

        val result = scheduler.bringBack(learned, now)

        assertEquals(
            CardSchedule.Active(nextReviewAt = now, ladderStep = 0),
            assertIs<BringBackResult.BroughtBack>(result).card.schedule,
        )
    }

    @Test
    fun bringingBackACardThatIsStillOnTheWheelChangesNothing() {
        val card = cardOnStep(2)

        assertEquals(BringBackResult.AlreadyOnWheel(card), scheduler.bringBack(card, DAY_ONE + 150.days))
    }

    @Test
    fun correctingToForgotReschedulesFromTheDateOfThatReview() {
        val reviewedAt = DAY_ONE + 10.days
        val graded = scheduler.review(cardOnStep(2), Recall.REMEMBERED, reviewedAt)

        val result = scheduler.correctLastReview(graded, Recall.FORGOT)

        val card = assertIs<CorrectionResult.Corrected>(result).card
        assertEquals(CardSchedule.Active(nextReviewAt = reviewedAt + 1.days, ladderStep = 0), card.schedule)
        assertEquals(listOf(Review(reviewedAt, Recall.FORGOT, ladderStepBefore = 2)), card.reviews)
    }

    @Test
    fun correctingToRememberedClimbsFromTheStepBeforeThatReview() {
        val reviewedAt = DAY_ONE + 10.days
        val graded = scheduler.review(cardOnStep(2), Recall.FORGOT, reviewedAt)

        val card = assertIs<CorrectionResult.Corrected>(scheduler.correctLastReview(graded, Recall.REMEMBERED)).card

        assertEquals(CardSchedule.Active(nextReviewAt = reviewedAt + 14.days, ladderStep = 3), card.schedule)
    }

    @Test
    fun correctingAReviewThatMadeTheCardLearnedPutsItBackOnTheWheel() {
        val reviewedAt = DAY_ONE + 200.days
        val learned = scheduler.review(cardOnStep(5), Recall.REMEMBERED, reviewedAt)

        val card = assertIs<CorrectionResult.Corrected>(scheduler.correctLastReview(learned, Recall.FORGOT)).card

        assertEquals(CardSchedule.Active(nextReviewAt = reviewedAt + 1.days, ladderStep = 0), card.schedule)
    }

    @Test
    fun correctingOnlyChangesTheLastReview() {
        val first = scheduler.review(newCard(), Recall.FORGOT, DAY_ONE + 1.days)
        val second = scheduler.review(first, Recall.REMEMBERED, DAY_ONE + 2.days)

        val card = assertIs<CorrectionResult.Corrected>(scheduler.correctLastReview(second, Recall.FORGOT)).card

        assertEquals(listOf(Recall.FORGOT, Recall.FORGOT), card.reviews.map { it.recall })
    }

    @Test
    fun correctingWithTheSameAnswerKeepsTheCardAsItIs() {
        val graded = scheduler.review(cardOnStep(1), Recall.REMEMBERED, DAY_ONE + 5.days)

        assertEquals(CorrectionResult.Corrected(graded), scheduler.correctLastReview(graded, Recall.REMEMBERED))
    }

    @Test
    fun cardWithoutReviewsHasNothingToCorrect() {
        assertEquals(CorrectionResult.NoReview, scheduler.correctLastReview(newCard(), Recall.FORGOT))
    }

    @Test
    fun editReplacesTheTextsAndKeepsTheScheduleAndReviews() {
        val reviewed = scheduler.review(cardOnStep(2), Recall.REMEMBERED, DAY_ONE + 3.days)
        val texts =
            sampleNewCard(topic = " Spring ", question = "What does REQUIRES_NEW suspend?", answer = "The outer one.")

        val edited = assertIs<EditResult.Edited>(scheduler.edit(reviewed, texts)).card

        assertEquals("Spring", edited.topic)
        assertEquals("What does REQUIRES_NEW suspend?", edited.question)
        assertEquals("The outer one.", edited.answer)
        assertEquals(reviewed.schedule, edited.schedule)
        assertEquals(reviewed.reviews, edited.reviews)
        assertEquals(reviewed.createdAt, edited.createdAt)
    }

    @Test
    fun editWithBlankTextsIsRejected() {
        val result = scheduler.edit(newCard(), sampleNewCard(topic = "", answer = " "))

        assertEquals(EditResult.Invalid(listOf(NewCardProblem.BLANK_TOPIC, NewCardProblem.BLANK_ANSWER)), result)
    }

    @Test
    fun joinDelayMayBeZeroUpToThirtyDays() {
        assertTrue(scheduler.isValidJoinDelay(Duration.ZERO))
        assertTrue(scheduler.isValidJoinDelay(30.days))
        assertFalse(scheduler.isValidJoinDelay(30.days + 1.hours))
        assertFalse(scheduler.isValidJoinDelay((-1).hours))
    }

    private fun newCard(): Card =
        assertIs<NewCardResult.Created>(scheduler.create(sampleNewCard(), id = "card-1", now = DAY_ONE)).card

    private fun cardOnStep(ladderStep: Int): Card =
        newCard().copy(schedule = CardSchedule.Active(nextReviewAt = DAY_ONE + 1.days, ladderStep = ladderStep))
}
