package dev.sabti.againandagain.ui.text

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.ChapterProblem
import dev.sabti.againandagain.core.card.NewCardProblem
import dev.sabti.againandagain.core.wheel.CardStatus
import dev.sabti.againandagain.core.wheel.localDaysBetween
import dev.sabti.againandagain.core.wheel.statusAt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

// The texts the screens show for times, statuses and problems. Days are counted in the user's time zone.

/** Says when [instant] is, seen from [now]: "now", "later today", "tomorrow" or "in 3 days". */
fun relativeDay(now: Instant, instant: Instant, utcOffset: Duration): String {
    val days = localDaysBetween(from = now, to = instant, utcOffset = utcOffset)
    return when {
        instant <= now -> "now"
        days <= 0 -> "later today"
        days == 1L -> "tomorrow"
        else -> "in $days days"
    }
}

/** Says where a card stands, for example "due now", "joins tomorrow", "next review in 3 days" or "learned". */
fun statusLabel(card: Card, now: Instant, utcOffset: Duration): String = when (card.statusAt(now)) {
    CardStatus.WAITING -> "joins ${relativeDay(now, card.joinsWheelAt, utcOffset)}"

    CardStatus.DUE -> "due now"

    CardStatus.SCHEDULED -> {
        val nextReviewAt = (card.schedule as CardSchedule.Active).nextReviewAt
        "next review ${relativeDay(now, nextReviewAt, utcOffset)}"
    }

    CardStatus.LEARNED -> "learned"
}

/** Names a join delay the way the settings show it, for example "Right away", "6 hours" or "1 day". */
fun joinDelayLabel(delay: Duration): String = when {
    delay == Duration.ZERO -> "Right away"
    delay < 1.days -> plural(delay.inWholeHours, "hour")
    delay == 7.days -> "1 week"
    delay.inWholeHours % 24 == 0L -> plural(delay.inWholeDays, "day")
    else -> plural((delay / 1.hours).toLong(), "hour")
}

/** Explains a problem with a card's texts next to the field it concerns. */
fun problemText(problem: NewCardProblem): String = when (problem) {
    NewCardProblem.BLANK_TOPIC -> "Give the card a topic."
    NewCardProblem.BLANK_QUESTION -> "Write the question to ask at each review."
    NewCardProblem.BLANK_ANSWER -> "Write the answer to remember."
    NewCardProblem.BLANK_SOURCE_URL -> "Write the link, or leave the field empty."
}

/** Shows a time of day given in minutes after midnight, for example "09:00" or "20:30". */
fun timeOfDayLabel(minuteOfDay: Int): String =
    "${(minuteOfDay / 60).toString().padStart(2, '0')}:${(minuteOfDay % 60).toString().padStart(2, '0')}"

/** The text of the daily reminder, for example "3 cards to revise", or `null` when nothing is due. */
fun reminderText(dueCount: Int): String? = when {
    dueCount <= 0 -> null
    dueCount == 1 -> "1 card to revise"
    else -> "$dueCount cards to revise"
}

private fun plural(count: Long, word: String): String = if (count == 1L) "1 $word" else "$count ${word}s"

/** Explains why a card can be reviewed now or when its next review becomes available. */
fun reviewStatusLabel(card: Card, now: Instant, utcOffset: Duration): String = when (card.statusAt(now)) {
    CardStatus.WAITING -> "First review ${relativeDay(now, card.joinsWheelAt, utcOffset)}"

    CardStatus.DUE -> "Due now"

    CardStatus.LEARNED -> "Learned · No reviews scheduled"

    CardStatus.SCHEDULED -> {
        val last = card.reviews.lastOrNull()
        val reviewed = last?.let {
            if (localDaysBetween(it.reviewedAt, now, utcOffset) == 0L) {
                "Reviewed today"
            } else {
                "Reviewed on ${(it.reviewedAt + utcOffset).toString().substringBefore('T')}"
            }
        }
        val next = "Next review ${relativeDay(now, (card.schedule as CardSchedule.Active).nextReviewAt, utcOffset)}"
        if (reviewed == null) next else "$reviewed · $next"
    }
}

/** Explains why cards cannot become a chapter (D-078). */
fun chapterProblemText(problem: ChapterProblem): String = when (problem) {
    ChapterProblem.BLANK_TITLE -> "Give the chapter a name."
    ChapterProblem.TOO_FEW_CARDS -> "Keep at least two cards in the chapter."
    ChapterProblem.UNKNOWN_CARD -> "One of these cards was deleted. Close this and try again."
    ChapterProblem.NOT_A_SINGLE_CARD -> "One of these cards is already in a chapter. Close this and try again."
}
