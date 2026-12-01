package dev.sabti.againandagain.ui.editor

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CardDraftTest {
    @Test
    fun sharedLinkGoesToTheLinkAndItsSubjectToTheTopic() {
        assertEquals(
            CardDraft(
                topic = "Transaction Management :: Spring Framework",
                sourceUrl = "https://docs.spring.io/tx.html",
            ),
            cardDraftFromShare(
                text = " https://docs.spring.io/tx.html ",
                subject = "Transaction Management :: Spring Framework",
            ),
        )
    }

    @Test
    fun sharedTextGoesToTheAnswer() {
        val text = "REQUIRES_NEW suspends the current transaction and creates a new one."

        assertEquals(CardDraft(answer = text), cardDraftFromShare(text = text, subject = null))
    }

    @Test
    fun titleFollowedByALinkWithoutASubjectGivesTheTopic() {
        assertEquals(
            CardDraft(topic = "Use the index, Luke", sourceUrl = "https://use-the-index-luke.com/"),
            cardDraftFromShare(text = "Use the index, Luke https://use-the-index-luke.com/", subject = null),
        )
    }

    @Test
    fun longTextEndingWithALinkKeepsTheTextAsTheAnswer() {
        val text = "A covering index holds every column the query reads,\nso the table is never touched."

        assertEquals(
            CardDraft(topic = "Covering index", answer = text, sourceUrl = "https://sqlite.org/queryplanner.html"),
            cardDraftFromShare(text = "$text https://sqlite.org/queryplanner.html", subject = "Covering index"),
        )
    }

    @Test
    fun longSubjectIsCutToATopic() {
        val draft = cardDraftFromShare(text = "https://example.org/a", subject = "x".repeat(200))

        assertEquals(80, draft?.topic?.length)
    }

    @Test
    fun nothingSharedGivesNoDraft() {
        assertNull(cardDraftFromShare(text = null, subject = null))
        assertNull(cardDraftFromShare(text = "  ", subject = " "))
    }

    @Test
    fun onlyASubjectGivesATopic() {
        assertEquals(CardDraft(topic = "Kotlin"), cardDraftFromShare(text = null, subject = "Kotlin"))
    }

    @Test
    fun textThatOnlyLooksLikeALinkIsText() {
        assertEquals(CardDraft(answer = "see http://"), cardDraftFromShare(text = "see http://", subject = null))
    }
}
