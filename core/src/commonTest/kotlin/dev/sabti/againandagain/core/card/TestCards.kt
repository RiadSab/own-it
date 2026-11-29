package dev.sabti.againandagain.core.card

import kotlin.time.Instant

/** Monday 1 December 2026, 10:00 UTC: the moment most test cards are saved. */
val DAY_ONE: Instant = Instant.parse("2026-12-01T10:00:00Z")

/** A valid card as an assistant would save it from a chat. */
fun sampleNewCard(
    topic: String = "Spring transactions",
    question: String = "What does REQUIRES_NEW do when a transaction is already running?",
    answer: String = "It suspends the running transaction and starts a new, independent one.",
    source: CardSource = CardSource.Chat,
): NewCard = NewCard(topic = topic, question = question, answer = answer, source = source)
