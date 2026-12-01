package dev.sabti.againandagain.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class DestinationTest {
    @Test
    fun backFromAnOpenedCardLeadsToTheCardList() {
        assertEquals(Destination.AllCards, Destination.EditCard(cardId = "card-1", visit = 3).previous())
    }

    @Test
    fun backFromEveryOtherScreenLeadsToTheWheel() {
        listOf(Destination.AddCard(visit = 1), Destination.AllCards, Destination.Settings, Destination.Wheel).forEach {
            assertEquals(Destination.Wheel, it.previous(), "back from $it")
        }
    }
}
