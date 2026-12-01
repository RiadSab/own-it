package dev.sabti.againandagain.ui.text

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.NewCardProblem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class LabelsTest {
    private val now = Instant.parse("2026-12-01T09:00:00Z")

    @Test
    fun relativeDayCountsCalendarDays() {
        assertEquals("now", relativeDay(now, now, Duration.ZERO))
        assertEquals("now", relativeDay(now, now - 2.days, Duration.ZERO))
        assertEquals("later today", relativeDay(now, now + 10.hours, Duration.ZERO))
        assertEquals("tomorrow", relativeDay(now, now + 16.hours, Duration.ZERO))
        assertEquals("in 3 days", relativeDay(now, now + 3.days, Duration.ZERO))
    }

    @Test
    fun relativeDayFollowsTheTimeZone() {
        // 23:00 UTC on 1 December is already 2 December in Paris.
        assertEquals("later today", relativeDay(now, Instant.parse("2026-12-01T23:00:00Z"), Duration.ZERO))
        assertEquals("tomorrow", relativeDay(now, Instant.parse("2026-12-01T23:00:00Z"), 1.hours))
    }

    @Test
    fun statusLabelForEachStatus() {
        assertEquals("joins tomorrow", statusLabel(card(joinsIn = 1.days, dueIn = 1.days), now, Duration.ZERO))
        assertEquals("due now", statusLabel(card(joinsIn = -2.days, dueIn = -1.hours), now, Duration.ZERO))
        assertEquals("next review in 3 days", statusLabel(card(joinsIn = -2.days, dueIn = 3.days), now, Duration.ZERO))
        val learned = card(joinsIn = -90.days, dueIn = 0.days).copy(schedule = CardSchedule.Learned(now))
        assertEquals("learned", statusLabel(learned, now, Duration.ZERO))
    }

    @Test
    fun joinDelayLabels() {
        assertEquals(
            listOf("Right away", "1 hour", "6 hours", "1 day", "2 days", "3 days", "1 week", "36 hours"),
            listOf(Duration.ZERO, 1.hours, 6.hours, 1.days, 2.days, 3.days, 7.days, 36.hours).map(::joinDelayLabel),
        )
    }

    @Test
    fun timeOfDayHasTwoDigitsEach() {
        assertEquals(listOf("00:00", "07:05", "09:00", "20:30"), listOf(0, 425, 540, 1230).map(::timeOfDayLabel))
    }

    @Test
    fun reminderTextCountsTheDueCards() {
        assertEquals(null, reminderText(0))
        assertEquals("1 card to revise", reminderText(1))
        assertEquals("3 cards to revise", reminderText(3))
    }

    @Test
    fun everyProblemHasItsOwnText() {
        val texts = NewCardProblem.entries.map(::problemText)

        assertEquals(texts.size, texts.toSet().size)
        assertTrue(texts.all { it.endsWith(".") })
    }

    private fun card(joinsIn: Duration, dueIn: Duration): Card = Card(
        id = "card-1",
        topic = "Kotlin",
        question = "What does `reified` allow?",
        answer = "Using the type argument at runtime in an inline function.",
        source = CardSource.Chat,
        createdAt = now + joinsIn - 1.days,
        joinsWheelAt = now + joinsIn,
        schedule = CardSchedule.Active(nextReviewAt = now + dueIn),
    )
}
