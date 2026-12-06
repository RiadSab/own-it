package dev.sabti.againandagain.core.card

import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

/**
 * A card to try the wheel with before saving your own (D-093), and how long after it is added it becomes due.
 *
 * @property dueAfter the join delay of this card: zero for the card to review right away.
 */
data class SampleCard(val card: NewCard, val dueAfter: Duration)

/**
 * Three sample cards: the first is due at once, so the first review takes a minute, and the others join one and three
 * days later, so the wheel shows reviews spread over time.
 */
val SAMPLE_CARDS: List<SampleCard> = listOf(
    SampleCard(
        NewCard(
            topic = "Kotlin Multiplatform",
            question = "Where does the code that every platform shares live in a Kotlin Multiplatform module?",
            answer = "In the commonMain source set. Platform source sets such as androidMain or iosMain hold only " +
                "what differs.",
        ),
        dueAfter = Duration.ZERO,
    ),
    SampleCard(
        NewCard(
            topic = "Kotlin Multiplatform",
            question = "What do expect and actual declarations do?",
            answer = "Common code declares an API with expect, and each platform source set provides it with actual.",
        ),
        dueAfter = 1.days,
    ),
    SampleCard(
        NewCard(
            topic = "SQL",
            question = "What does COUNT(*) count, compared with COUNT(column)?",
            answer = "COUNT(*) counts every row; COUNT(column) skips rows where that column is NULL.",
        ),
        dueAfter = 3.days,
    ),
)
