package dev.sabti.againandagain.core.card

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days

class ChaptersTest {
    @Test
    fun aCardWhoseChapterIsGoneIsOnItsOwnAgain() {
        val chapter = card("chapter", kind = CardKind.CHAPTER)
        val part = card("part", chapterId = "chapter")
        val orphan = card("orphan", chapterId = "deleted")

        val items = listOf(chapter, part, orphan).wheelItems()

        assertEquals(listOf("chapter", "orphan"), items.map { it.id })
        assertEquals(listOf("part"), items.first().parts.map { it.id })
    }

    @Test
    fun aChapterOfLearnedCardsIsLearnedWhenTheLastOneWas() {
        val first = card("a").copy(schedule = CardSchedule.Learned(DAY_ONE + 10.days))
        val second = card("b").copy(schedule = CardSchedule.Learned(DAY_ONE + 20.days))

        val chapter = newChapter("chapter", "Systole", listOf(first, second), DAY_ONE + 30.days)

        assertEquals(CardSchedule.Learned(DAY_ONE + 20.days), chapter.schedule)
        assertEquals(CardKind.CHAPTER, chapter.kind)
        assertEquals(DAY_ONE, chapter.joinsWheelAt)
    }

    @Test
    fun topicSuggestionsPutTheLargestGroupFirstAndLeaveChaptersAndPartsOut() {
        val cards = listOf(
            card("s1", topic = "SQL"),
            card("s2", topic = "sql"),
            card("k1", topic = "Kotlin"),
            card("k2", topic = "Kotlin"),
            card("k3", topic = "Kotlin "),
            card("c", topic = "Kotlin", kind = CardKind.CHAPTER),
            card("p", topic = "Kotlin", chapterId = "c"),
            card("alone", topic = "Git"),
        )

        val suggestions = cards.topicSuggestions()

        assertEquals(listOf(listOf("k1", "k2", "k3"), listOf("s1", "s2")), suggestions.map { it.cardIds })
        assertEquals(listOf("s1,s2"), cards.topicSuggestions(dismissed = setOf("k1,k2,k3")).map { it.key })
    }

    private fun card(
        id: String,
        topic: String = "Systole",
        kind: CardKind = CardKind.QUESTION,
        chapterId: String? = null,
    ) = Card(
        id = id,
        topic = topic,
        question = if (kind == CardKind.CHAPTER) "" else "Question $id",
        answer = if (kind == CardKind.CHAPTER) "" else "Answer $id",
        source = CardSource.Chat,
        createdAt = DAY_ONE,
        joinsWheelAt = DAY_ONE,
        schedule = CardSchedule.Active(DAY_ONE + 1.days),
        kind = kind,
        chapterId = chapterId,
    )
}
