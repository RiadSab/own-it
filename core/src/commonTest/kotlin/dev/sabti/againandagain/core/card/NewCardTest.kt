package dev.sabti.againandagain.core.card

import kotlin.test.Test
import kotlin.test.assertEquals

class NewCardTest {
    @Test
    fun validCardHasNoProblems() {
        assertEquals(emptyList(), sampleNewCard().problems())
    }

    @Test
    fun blankTextsAreReportedTogether() {
        val card = sampleNewCard(topic = " ", question = "", answer = "\n", source = CardSource.Link("  "))

        assertEquals(
            listOf(
                NewCardProblem.BLANK_TOPIC,
                NewCardProblem.BLANK_QUESTION,
                NewCardProblem.BLANK_ANSWER,
                NewCardProblem.BLANK_SOURCE_URL,
            ),
            card.problems(),
        )
    }

    @Test
    fun trimmedRemovesSurroundingSpacesFromEveryText() {
        val card = NewCard(
            topic = "  Kotlin ",
            question = " What is a value class? ",
            answer = "\tA wrapper the compiler can inline.\n",
            source = CardSource.Link(" https://kotlinlang.org/docs/inline-classes.html "),
        )

        assertEquals(
            NewCard(
                topic = "Kotlin",
                question = "What is a value class?",
                answer = "A wrapper the compiler can inline.",
                source = CardSource.Link("https://kotlinlang.org/docs/inline-classes.html"),
            ),
            card.trimmed(),
        )
    }
}
