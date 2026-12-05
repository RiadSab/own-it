package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.CardSource

/**
 * Merges two sets of changes, independently taking the newest texts and schedule of each card (D-049).
 * A deletion always wins. Equal times use the contents as a stable tie-break, so both devices converge.
 * The result is ordered by id, independent of the order or side from which a change arrived.
 */
fun mergeCardChanges(first: CardChanges, second: CardChanges): CardChanges {
    val deletions = (first.deletions + second.deletions).groupBy { it.id }
        .mapValues { (_, marks) -> marks.maxBy { it.deletedAt } }
    val cards = (first.cards + second.cards).filter { it.id !in deletions }.groupBy { it.id }
        .map { (_, versions) -> versions.reduce(::mergeCard) }.sortedBy { it.id }
    return CardChanges(cards, deletions.values.sortedBy { it.id })
}

private fun mergeCard(first: Card, second: Card): Card {
    val texts = maxOf(
        first,
        second,
        compareBy<Card> { it.textsChangedAt }
            .thenBy { it.topic }.thenBy { it.question }.thenBy { it.answer }
            .thenBy { (it.source as? CardSource.Link)?.url.orEmpty() },
    )
    val schedule = maxOf(first, second, compareBy<Card> { it.scheduleChangedAt }.thenBy { it.scheduleKey() })
    return texts.copy(
        createdAt = minOf(first.createdAt, second.createdAt),
        joinsWheelAt = schedule.joinsWheelAt,
        schedule = schedule.schedule,
        reviews = schedule.reviews,
        scheduleChangedAt = schedule.scheduleChangedAt,
        // Joining or leaving a chapter moves a card on or off the wheel, so it travels with the schedule (D-078).
        chapterId = schedule.chapterId,
    )
}

private fun Card.scheduleKey(): String = buildString {
    append(joinsWheelAt.toEpochMilliseconds())
    append("|${chapterId.orEmpty()}")
    when (val schedule = schedule) {
        is CardSchedule.Active -> append(
            "|active|${schedule.nextReviewAt.toEpochMilliseconds()}|${schedule.ladderStep}",
        )

        is CardSchedule.Learned -> append("|learned|${schedule.learnedAt.toEpochMilliseconds()}")
    }
    reviews.forEach { append("|${it.reviewedAt.toEpochMilliseconds()}|${it.recall.name}|${it.ladderStepBefore}") }
}
