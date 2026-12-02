package dev.sabti.againandagain.core.card

import dev.sabti.againandagain.core.wheel.NewCardResult
import dev.sabti.againandagain.core.wheel.Scheduler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CardDuplicatesTest {
    @Test
    fun identicalContentIgnoresOuterWhitespaceButPreservesCodeCaseAndPunctuation() {
        val saved = card("1", question = "What does Foo() do?", answer = "Returns C++ code.")
        assertEquals(saved, listOf(saved).duplicateOf(saved.copy(question = " ${saved.question} ")))
        assertNull(listOf(saved).duplicateOf(saved.copy(question = "What does foo() do?")))
        assertNull(listOf(saved).duplicateOf(saved.copy(answer = "Returns C code.")))
    }

    @Test
    fun whitespaceInsideTechnicalExamplesIsNotDiscardedForAutomaticReuse() {
        val saved = card("1", answer = "Return the string 'a  b'.")
        assertNull(listOf(saved).duplicateOf(saved.copy(answer = "Return the string 'a b'.")))
        assertEquals(listOf(saved), listOf(saved).relatedTo(saved.copy(answer = "Return the string 'a b'.")))
    }

    @Test
    fun relatedCandidatesIgnoreCaseAndSpacingWithoutTreatingDifferentTopicsAsEqual() {
        val saved = card("1")
        assertEquals(
            listOf(saved),
            listOf(saved).relatedTo(saved.copy(topic = " SPRING\n  TRANSACTIONS ", question = "New?")),
        )
        assertEquals(
            listOf(saved),
            listOf(saved).relatedTo(saved.copy(topic = "Another", question = saved.question.uppercase())),
        )
        assertEquals(emptyList(), listOf(saved).relatedTo(saved.copy(topic = "SQL", question = "Index?")))
    }

    @Test
    fun matchingIsDeterministicWhenOldDuplicatesHaveEqualCreationTimes() {
        val second = card("b")
        val first = card("a")
        assertEquals(first, listOf(second, first).duplicateOf(card("new")))
        assertEquals(listOf(first, second), listOf(second, first).relatedTo(card("new")))
    }

    @Test
    fun identicalGenericQuestionsUnderDifferentTopicsNeedComparisonInsteadOfAutomaticReuse() {
        val saved = card("1", question = "Is it optional?", answer = "Yes.")
        val anotherContext = saved.copy(topic = "SQL")
        assertNull(listOf(saved).duplicateOf(anotherContext))
        assertEquals(listOf(saved), listOf(saved).relatedTo(anotherContext))
    }

    private fun card(
        id: String,
        question: String = "What does REQUIRES_NEW do?",
        answer: String = "Starts an independent transaction.",
    ): Card = (
        Scheduler().create(
            sampleNewCard(question = question, answer = answer),
            id,
            DAY_ONE,
        ) as NewCardResult.Created
        ).card
}
