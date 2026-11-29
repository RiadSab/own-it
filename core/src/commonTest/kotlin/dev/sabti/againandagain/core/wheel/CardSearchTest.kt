package dev.sabti.againandagain.core.wheel

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.DAY_ONE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days

class CardSearchTest {
    private val propagation = card(
        id = "propagation",
        topic = "Spring transactions",
        question = "What does REQUIRES_NEW do when a transaction is already running?",
        answer = "It suspends the outer transaction and starts an independent one.",
        createdDay = 1,
    )
    private val readOnly = card(
        id = "read-only",
        topic = "Spring transactions",
        question = "What does readOnly = true change?",
        answer = "It is a hint: the driver may optimize, and Hibernate skips dirty checking.",
        createdDay = 2,
    )
    private val index = card(
        id = "index",
        topic = "SQL",
        question = "What does a covering index avoid?",
        answer = "Reading the table rows.",
        createdDay = 3,
    )
    private val cards = listOf(propagation, readOnly, index)

    @Test
    fun keywordFoundInTheTopicQuestionOrAnswerMatchesIgnoringCase() {
        assertEquals(listOf("index"), cards.matching(listOf("COVERING")).ids())
        assertEquals(listOf("propagation"), cards.matching(listOf("independent")).ids())
        assertEquals(listOf("index"), cards.matching(listOf("sql")).ids())
    }

    @Test
    fun synonymsFindTheCardAskedInOtherWords() {
        // "Nested transaction" is not on the card, but "suspends" is, so the synonym list still finds it.
        assertEquals(
            listOf("propagation"),
            cards.matching(listOf("nested transaction", "suspends", "propagation")).ids(),
        )
    }

    @Test
    fun cardsMatchingMoreKeywordsComeFirstThenTheMostRecent() {
        // "propagation" matches two keywords; "read-only" and "index" match one each, and "index" is newer.
        val result = cards.matching(listOf("transaction", "requires_new", "rows"))

        assertEquals(listOf("propagation", "index", "read-only"), result.ids())
    }

    @Test
    fun sameScoreIsOrderedNewestFirst() {
        assertEquals(listOf("read-only", "propagation"), cards.matching(listOf("spring")).ids())
    }

    @Test
    fun blankShortAndRepeatedKeywordsAreIgnored() {
        assertEquals(emptyList(), cards.matching(listOf(" ", "a", "")).ids())
        assertEquals(listOf("index"), cards.matching(listOf(" Covering ", "covering")).ids())
    }

    @Test
    fun noMatchGivesAnEmptyList() {
        assertEquals(emptyList(), cards.matching(listOf("kubernetes")))
        assertEquals(emptyList(), cards.matching(emptyList()))
    }

    @Test
    fun resultIsLimited() {
        val many = (1..30).map { card(id = "card-$it", topic = "Kotlin", createdDay = it) }

        assertEquals(MAX_CANDIDATES, many.matching(listOf("kotlin")).size)
        assertEquals(listOf("card-30", "card-29"), many.matching(listOf("kotlin"), limit = 2).ids())
    }

    private fun List<Card>.ids(): List<String> = map { it.id }

    private fun card(
        id: String,
        topic: String,
        question: String = "Question $id",
        answer: String = "Answer $id",
        createdDay: Int,
    ): Card = Card(
        id = id,
        topic = topic,
        question = question,
        answer = answer,
        source = CardSource.Chat,
        createdAt = DAY_ONE + createdDay.days,
        joinsWheelAt = DAY_ONE + (createdDay + 1).days,
        schedule = CardSchedule.Active(nextReviewAt = DAY_ONE + (createdDay + 1).days),
    )
}
