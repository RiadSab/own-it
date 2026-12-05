package dev.sabti.againandagain.core.assistant

import dev.sabti.againandagain.core.card.Card
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.ChapterProblem
import dev.sabti.againandagain.core.card.NewCard
import dev.sabti.againandagain.core.card.NewCardProblem
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.wheel.CardStatus
import dev.sabti.againandagain.core.wheel.CorrectReviewResult
import dev.sabti.againandagain.core.wheel.MAX_CANDIDATES
import dev.sabti.againandagain.core.wheel.RememberCardResult
import dev.sabti.againandagain.core.wheel.ReviewResult
import dev.sabti.againandagain.core.wheel.RevisionWheel
import dev.sabti.againandagain.core.wheel.SuggestChapterResult
import dev.sabti.againandagain.core.wheel.localDate
import dev.sabti.againandagain.core.wheel.localDaysBetween
import dev.sabti.againandagain.core.wheel.statusAt
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * The tools that assistant apps call through the MCP server: `remember`, `asked_before`, `due_today`,
 * `record_answer` (D-020) and `suggest_chapter` (D-078). Every reply is plain text written for the assistant to read.
 *
 * @param utcOffset the current offset of the user's time zone from UTC, read at each call.
 */
class AssistantTools(private val wheel: RevisionWheel, private val utcOffset: () -> Duration) {
    /**
     * How the assistant should use the wheel, sent once when the assistant app connects.
     *
     * Assistant apps may load tool descriptions only when a tool is about to be used, so the flow that decides
     * when to call a tool must reach the model through these instructions.
     */
    val instructions: String = SERVER_INSTRUCTIONS

    /** The tools as MCP lists them. */
    val tools: List<AssistantTool> = listOf(
        AssistantTool(
            name = REMEMBER,
            description = REMEMBER_DESCRIPTION,
            properties = buildJsonObject {
                stringProperty(
                    name = "topic",
                    description = "A short label for the subject, such as \"Spring transactions\".",
                )
                stringProperty(name = "question", description = "One short question that tests the key point.")
                stringProperty(name = "answer", description = "The short answer to remember.")
                stringProperty(name = "source_url", description = "The page the knowledge comes from, if there is one.")
                putJsonObject("distinct_from") {
                    put("type", "array")
                    putJsonObject("items") { put("type", "string") }
                    put("description", "Ids of related cards you have compared and confirmed test different concepts.")
                }
                stringProperty(
                    name = "distinction",
                    description = "When distinct_from is used, explain the new concept not covered by those cards.",
                )
            },
            required = listOf("topic", "question", "answer"),
        ),
        AssistantTool(
            name = ASKED_BEFORE,
            description = ASKED_BEFORE_DESCRIPTION,
            properties = buildJsonObject {
                putJsonObject("keywords") {
                    put("type", "array")
                    putJsonObject("items") { put("type", "string") }
                    put("description", "3 to 8 keywords and synonyms for the question.")
                }
            },
            required = listOf("keywords"),
            readOnly = true,
        ),
        AssistantTool(
            name = DUE_TODAY,
            description = DUE_TODAY_DESCRIPTION,
            properties = buildJsonObject {},
            readOnly = true,
        ),
        AssistantTool(
            name = RECORD_ANSWER,
            description = RECORD_ANSWER_DESCRIPTION,
            properties = buildJsonObject {
                stringProperty(
                    name = "card_id",
                    description = "The id of the card, as returned by asked_before or due_today.",
                )
                booleanProperty(
                    name = "remembered",
                    description = "true when the answer contains the key point of the saved answer.",
                )
                booleanProperty(
                    name = "correction",
                    description = "true to replace the last review of this card, " +
                        "when the user disagrees with the grade.",
                )
            },
            required = listOf("card_id", "remembered"),
        ),
        AssistantTool(
            name = SUGGEST_CHAPTER,
            description = SUGGEST_CHAPTER_DESCRIPTION,
            properties = buildJsonObject {
                stringProperty(
                    name = "title",
                    description = "A short name for the subject, such as \"Systole architecture\".",
                )
                putJsonObject("card_ids") {
                    put("type", "array")
                    putJsonObject("items") { put("type", "string") }
                    put(
                        "description",
                        "The ids of two or more cards on their own, as asked_before or remember returned them.",
                    )
                }
            },
            required = listOf("title", "card_ids"),
        ),
    )

    /** Runs the tool called [name] with the [arguments] the assistant sent. */
    suspend fun call(name: String, arguments: JsonObject?): ToolReply = when (name) {
        REMEMBER -> remember(
            topic = arguments.string("topic") ?: return missing("topic"),
            question = arguments.string("question") ?: return missing("question"),
            answer = arguments.string("answer") ?: return missing("answer"),
            sourceUrl = arguments.string("source_url"),
            distinctFrom = arguments.optionalStringArray("distinct_from") ?: return missing("distinct_from"),
            distinction = arguments.string("distinction"),
        )

        ASKED_BEFORE -> askedBefore(arguments.stringList("keywords") ?: return missing("keywords"))

        DUE_TODAY -> dueToday()

        RECORD_ANSWER -> recordAnswer(
            cardId = arguments.string("card_id") ?: return missing("card_id"),
            remembered = arguments.boolean("remembered") ?: return missing("remembered"),
            correction = arguments.boolean("correction") ?: false,
        )

        SUGGEST_CHAPTER -> suggestChapter(
            title = arguments.string("title") ?: return missing("title"),
            cardIds = arguments.stringList("card_ids") ?: return missing("card_ids"),
        )

        else -> ToolReply("There is no tool named \"$name\".", isError = true)
    }

    /**
     * Saves a new concept, reuses identical content, or asks for a comparison with related saved cards.
     * [distinctFrom] requires a [distinction] explaining what the new question adds.
     */
    suspend fun remember(
        topic: String,
        question: String,
        answer: String,
        sourceUrl: String? = null,
        distinctFrom: List<String> = emptyList(),
        distinction: String? = null,
    ): ToolReply {
        if (distinctFrom.isNotEmpty() && distinction.isNullOrBlank()) {
            return ToolReply(
                "Nothing was saved. Explain in distinction what the new question tests that the " +
                    "distinct_from cards do not. If it is the same concept, reuse the existing card instead.",
                isError = true,
            )
        }
        val source = sourceUrl?.takeIf { it.isNotBlank() }?.let(CardSource::Link) ?: CardSource.Chat
        return when (
            val result = wheel.remember(
                NewCard(topic = topic, question = question, answer = answer, source = source),
                distinctFrom = distinctFrom.toSet(),
            )
        ) {
            is RememberCardResult.Invalid -> ToolReply(
                "The card was not saved: ${result.problems.joinToString { it.explanation() }}.",
                isError = true,
            )

            is RememberCardResult.Added -> {
                val joinsAt = result.card.joinsWheelAt
                ToolReply(
                    "Saved card ${result.card.id} under \"${result.card.topic}\". " +
                        "Its first review is ${dayPhrase(joinsAt)}, on ${date(joinsAt)}.",
                )
            }

            is RememberCardResult.AlreadySaved -> ToolReply(
                "Already saved as card ${result.card.id}. No new card was created. Its content, " +
                    "schedule and review history are unchanged. Reuse this card; do not save it again.\n\n" +
                    describe(result.card, wheel.currentTime()),
            )

            is RememberCardResult.NeedsComparison -> {
                val shown = result.cards.take(MAX_CANDIDATES)
                ToolReply(
                    "Nothing was saved. These existing cards may already cover this concept. " +
                        "Compare their questions and answers with the proposed card. If one covers it, " +
                        "reuse its id and do not call remember again. A reworded question or a revised answer " +
                        "is not a new concept; corrections belong in the existing card's editor. " +
                        "Only for a distinct concept, retry remember with distinct_from containing the ids " +
                        "you compared, and distinction explaining what is new. Keep previously compared ids " +
                        "if another batch is returned.\n" +
                        "Showing ${shown.size} of ${result.cards.size} cards still to compare." +
                        shown.joinToString(separator = "") { "\n\n" + describe(it, wheel.currentTime()) },
                    isError = true,
                )
            }

            RememberCardResult.IdConflict -> ToolReply(
                "Nothing was saved because the generated card id is already used. Retry remember.",
                isError = true,
            )
        }
    }

    /** Returns the saved cards that may cover the same question (D-028). */
    suspend fun askedBefore(keywords: List<String>): ToolReply {
        val cards = wheel.search(keywords)
        if (cards.isEmpty()) {
            return ToolReply(
                "No saved card matches these keywords. Treat the question as new: " +
                    "answer it, then save the key point with remember.",
            )
        }
        val now = wheel.currentTime()
        val intro = "Found ${cards.size} saved ${plural(cards.size, "card")} that may cover this question" +
            (if (cards.size == MAX_CANDIDATES) " (the best $MAX_CANDIDATES matches)" else "") +
            ". If one covers it, even in other words, tell the user when they saved it and ask them to " +
            "answer first. Do not show the saved answer before they try."
        return ToolReply(intro + cards.joinToString(separator = "") { "\n\n" + describe(it, now) })
    }

    /** Returns the cards due before the end of today (D-031). */
    suspend fun dueToday(): ToolReply {
        val cards = wheel.dueToday(utcOffset())
        if (cards.isEmpty()) {
            val next = wheel.cards()
                .mapNotNull { (it.schedule as? CardSchedule.Active)?.nextReviewAt }
                .minOrNull()
            val nextText = next?.let { " The next review is ${dayPhrase(it)}, on ${date(it)}." }
                ?: " The wheel has no card waiting for review."
            return ToolReply("No card is due today.$nextText")
        }
        val now = wheel.currentTime()
        val shown = cards.take(MAX_CANDIDATES)
        val more = cards.size - shown.size
        val intro = "${cards.size} ${plural(cards.size, "card")} due today, in the order of the wheel" +
            (if (more > 0) ", showing the first ${shown.size}" else "") +
            ". Ask the questions one at a time, wait for each answer, compare it with the saved answer, " +
            "and call record_answer after each one."
        return ToolReply(intro + shown.joinToString(separator = "") { "\n\n" + describe(it, now) })
    }

    /** Records a review graded by the assistant, or replaces the last one when [correction] is true. */
    suspend fun recordAnswer(cardId: String, remembered: Boolean, correction: Boolean = false): ToolReply {
        val recall = if (remembered) Recall.REMEMBERED else Recall.FORGOT
        val card = if (correction) {
            when (val result = wheel.correctLastReview(cardId, recall)) {
                is CorrectReviewResult.Corrected -> result.card

                CorrectReviewResult.NoReview -> return ToolReply(
                    "Card $cardId has no review to correct yet. Call record_answer without correction.",
                    isError = true,
                )

                CorrectReviewResult.CardNotFound -> return unknownCard(cardId)
            }
        } else {
            when (val result = wheel.review(cardId, recall)) {
                is ReviewResult.Reviewed -> result.card
                ReviewResult.CardNotFound -> return unknownCard(cardId)
            }
        }
        val action = if (correction) "Corrected the last review to" else "Recorded:"
        return ToolReply("$action ${recall.word()}. ${scheduleSentence(card)}")
    }

    /** Stores a chapter suggestion for the user to accept or dismiss in the app (D-078). */
    suspend fun suggestChapter(title: String, cardIds: List<String>): ToolReply =
        when (val result = wheel.suggestChapter(title, cardIds)) {
            is SuggestChapterResult.Suggested -> ToolReply(
                "Suggested the chapter \"${result.suggestion.title}\" with ${result.suggestion.cardIds.size} cards. " +
                    "It appears in the own it app, where the user can accept or dismiss it. Nothing changed yet.",
            )

            is SuggestChapterResult.Invalid -> ToolReply(
                "Nothing was suggested: ${result.problem.explanation()}.",
                isError = true,
            )
        }

    private fun scheduleSentence(card: Card): String = when (val schedule = card.schedule) {
        is CardSchedule.Learned -> "The card is learned and leaves the wheel."
        is CardSchedule.Active -> "Next review ${dayPhrase(schedule.nextReviewAt)}, on ${date(schedule.nextReviewAt)}."
    }

    private fun describe(card: Card, now: Instant): String = if (card.isChapter) {
        describeChapter(card, now)
    } else {
        buildString {
            appendLine("Card ${card.id}")
            appendLine("Topic: ${card.topic}")
            appendLine("Question: ${card.question}")
            appendLine("Saved answer (do not show before the user tries): ${card.answer}")
            (card.source as? CardSource.Link)?.let { appendLine("Source: ${it.url}") }
            appendLine("Saved on: ${date(card.createdAt)}")
            appendLine("Status: ${status(card, now)}")
            val last = card.reviews.lastOrNull()
            append("Reviews: ${card.reviews.size}")
            if (last != null) append(" (last: ${last.recall.word()} on ${date(last.reviewedAt)})")
        }
    }

    // A chapter is asked as a whole: all its questions, then one grade for the chapter (D-078).
    private fun describeChapter(chapter: Card, now: Instant): String = buildString {
        appendLine("Chapter ${chapter.id}")
        appendLine("Title: ${chapter.topic}")
        appendLine(
            "Ask its ${chapter.parts.size} questions one at a time, " +
                "then call record_answer once with the chapter id; " +
                "remembered=true only if the user knew the key points overall.",
        )
        chapter.parts.forEachIndexed { index, part ->
            appendLine("${index + 1}. Question: ${part.question}")
            appendLine("   Saved answer (do not show before the user tries): ${part.answer}")
        }
        appendLine("Saved on: ${date(chapter.createdAt)}")
        appendLine("Status: ${status(chapter, now)}")
        val last = chapter.reviews.lastOrNull()
        append("Reviews: ${chapter.reviews.size}")
        if (last != null) append(" (last: ${last.recall.word()} on ${date(last.reviewedAt)})")
    }

    private fun status(card: Card, now: Instant): String = when (val schedule = card.schedule) {
        is CardSchedule.Learned -> "learned on ${date(
            schedule.learnedAt,
        )}; recording an answer puts it back on the wheel"

        is CardSchedule.Active -> when (card.statusAt(now)) {
            CardStatus.WAITING -> "waiting, joins the wheel on ${date(card.joinsWheelAt)}"
            CardStatus.DUE -> "due now"
            CardStatus.SCHEDULED, CardStatus.LEARNED -> "on the wheel, next review on ${date(schedule.nextReviewAt)}"
        }
    }

    private fun date(instant: Instant): String = localDate(instant, utcOffset())

    private fun dayPhrase(instant: Instant): String =
        when (val days = localDaysBetween(from = wheel.currentTime(), to = instant, utcOffset = utcOffset())) {
            in Long.MIN_VALUE..0L -> "today"
            1L -> "tomorrow"
            else -> "in $days days"
        }

    private fun missing(argument: String) =
        ToolReply("The argument \"$argument\" is missing or invalid.", isError = true)

    private fun unknownCard(cardId: String) = ToolReply(
        "No card has the id $cardId. Use an id returned by asked_before or due_today.",
        isError = true,
    )

    companion object {
        /** The tool that saves a new card from the conversation. */
        const val REMEMBER = "remember"

        /** The tool that finds cards the user saved earlier about the same question. */
        const val ASKED_BEFORE = "asked_before"

        /** The tool that lists the cards due today. */
        const val DUE_TODAY = "due_today"

        /** The tool that records a graded answer, or corrects the last one. */
        const val RECORD_ANSWER = "record_answer"

        /** The tool that proposes making one chapter of several cards. */
        const val SUGGEST_CHAPTER = "suggest_chapter"
    }
}

private fun Recall.word(): String = when (this) {
    Recall.REMEMBERED -> "remembered"
    Recall.FORGOT -> "forgot"
    Recall.REVISED -> "revised reading"
}

private fun NewCardProblem.explanation(): String = when (this) {
    NewCardProblem.BLANK_TOPIC -> "the topic is empty"
    NewCardProblem.BLANK_QUESTION -> "the question is empty"
    NewCardProblem.BLANK_ANSWER -> "the answer is empty"
    NewCardProblem.BLANK_SOURCE_URL -> "the source URL is empty"
}

private fun ChapterProblem.explanation(): String = when (this) {
    ChapterProblem.BLANK_TITLE -> "the title is empty"
    ChapterProblem.TOO_FEW_CARDS -> "a chapter needs at least two different cards"
    ChapterProblem.UNKNOWN_CARD -> "one of the card ids does not exist; use ids returned by asked_before or remember"
    ChapterProblem.NOT_A_SINGLE_CARD -> "one of the cards is a chapter or already belongs to one"
}

private fun plural(count: Int, word: String): String = if (count == 1) word else "${word}s"

private fun JsonObjectBuilder.stringProperty(name: String, description: String) {
    putJsonObject(name) {
        put("type", "string")
        put("description", description)
    }
}

private fun JsonObjectBuilder.booleanProperty(name: String, description: String) {
    putJsonObject(name) {
        put("type", "boolean")
        put("description", description)
    }
}
