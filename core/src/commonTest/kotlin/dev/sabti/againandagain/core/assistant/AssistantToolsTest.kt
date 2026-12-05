package dev.sabti.againandagain.core.assistant

import app.cash.sqldelight.db.SqlDriver
import dev.sabti.againandagain.core.card.CardSchedule
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.createTestSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.wheel.MakeChapterResult
import dev.sabti.againandagain.core.wheel.RevisionWheel
import dev.sabti.againandagain.core.wheel.TestClock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

class AssistantToolsTest {
    private val driver: SqlDriver = createTestSqlDriver()
    private val clock = TestClock(DAY_ONE)
    private var lastId = 0

    @AfterTest
    fun closeDriver() {
        driver.close()
    }

    @Test
    fun toolsAreListedWithTheirRequiredArguments() = runToolsTest { tools, _ ->
        assertEquals(
            listOf("remember", "asked_before", "due_today", "record_answer", "suggest_chapter"),
            tools.tools.map { it.name },
        )
        val byName = tools.tools.associateBy { it.name }
        assertEquals(listOf("topic", "question", "answer"), byName.getValue("remember").required)
        assertEquals(listOf("keywords"), byName.getValue("asked_before").required)
        assertEquals(listOf("card_id", "remembered"), byName.getValue("record_answer").required)
        assertEquals(listOf("title", "card_ids"), byName.getValue("suggest_chapter").required)
        assertEquals(listOf("asked_before", "due_today"), tools.tools.filter { it.readOnly }.map { it.name })
        tools.tools.forEach { tool ->
            tool.required.forEach { assertTrue(it in tool.properties, "${tool.name} lists no schema for $it") }
            assertTrue(tool.description.length > 100, "${tool.name} needs a description that says when to call it")
        }
    }

    @Test
    fun instructionsNameEveryTool() = runToolsTest { tools, _ ->
        tools.tools.forEach { tool -> assertContains(tools.instructions, tool.name) }
        assertContains(tools.instructions, "Before you answer a technical question")
    }

    @Test
    fun rememberSavesACardFromTheChat() = runToolsTest { tools, wheel ->
        val reply = tools.call("remember", rememberArguments())

        assertFalse(reply.isError)
        assertEquals(
            "Saved card card-1 under \"Spring transactions\". Its first review is tomorrow, on 2026-12-02.",
            reply.text,
        )
        val card = wheel.cards().single()
        assertEquals("What does REQUIRES_NEW do?", card.question)
        assertEquals(CardSource.Chat, card.source)
    }

    @Test
    fun rememberKeepsTheSourceUrl() = runToolsTest { tools, wheel ->
        tools.call("remember", rememberArguments(sourceUrl = "https://docs.spring.io/spring-framework/reference/"))

        assertEquals(
            CardSource.Link("https://docs.spring.io/spring-framework/reference/"),
            wheel.cards().single().source,
        )
    }

    @Test
    fun rememberRejectsBlankTexts() = runToolsTest { tools, wheel ->
        val reply = tools.call("remember", rememberArguments(answer = " "))

        assertTrue(reply.isError)
        assertEquals("The card was not saved: the answer is empty.", reply.text)
        assertEquals(emptyList(), wheel.cards())
    }

    @Test
    fun rememberRetriesReuseTheOriginalCardAndSayNothingWasCreated() = runToolsTest { tools, wheel ->
        tools.call("remember", rememberArguments())
        val original = wheel.cards().single()
        repeat(2) {
            val reply = tools.call("remember", rememberArguments())
            assertFalse(reply.isError)
            assertContains(reply.text, "Already saved as card ${original.id}")
            assertContains(reply.text, "No new card was created")
        }
        assertEquals(listOf(original), wheel.cards())
    }

    @Test
    fun rewordedQuestionsReturnExistingContentForComparisonWithoutSaving() = runToolsTest { tools, wheel ->
        tools.call("remember", rememberArguments())
        val reply = tools.call("remember", rememberArguments(question = "How does propagation REQUIRES_NEW behave?"))
        assertTrue(reply.isError)
        assertContains(reply.text, "Nothing was saved")
        assertContains(reply.text, "Card card-1")
        assertContains(reply.text, "What does REQUIRES_NEW do?")
        assertContains(reply.text, "It suspends the outer transaction")
        assertContains(reply.text, "distinct_from")
        assertEquals(1, wheel.cards().size)
    }

    @Test
    fun aDifferentConceptNeedsBothComparedIdsAndAnExplanation() = runToolsTest { tools, wheel ->
        tools.call("remember", rememberArguments())
        val different = rememberArguments(
            question = "Which exceptions trigger rollback?",
            answer = "Unchecked exceptions by default.",
            distinctFrom = listOf("card-1"),
        )
        assertTrue(tools.call("remember", different).isError)
        assertEquals(1, wheel.cards().size)
        val reply = tools.call(
            "remember",
            JsonObject(different + ("distinction" to JsonPrimitive("Rollback rules, not propagation."))),
        )
        assertFalse(reply.isError)
        assertContains(reply.text, "Saved card")
        assertEquals(2, wheel.cards().size)
        assertFalse(
            tools.call("remember", JsonObject(different + ("distinction" to JsonPrimitive("Rollback rules.")))).isError,
        )
        assertEquals(2, wheel.cards().size)
    }

    @Test
    fun malformedComparisonIdsCannotBypassTheGuard() = runToolsTest { tools, wheel ->
        tools.call("remember", rememberArguments())
        for (ids in listOf(JsonPrimitive(true), JsonPrimitive("card-1"), JsonPrimitive(1))) {
            val arguments = JsonObject(rememberArguments(question = "Another?") + ("distinct_from" to ids))
            val reply = tools.call("remember", arguments)
            assertTrue(reply.isError)
            assertContains(reply.text, "distinct_from")
        }
        assertEquals(1, wheel.cards().size)
    }

    @Test
    fun comparisonRepliesAreBoundedAndAcceptPreviouslyComparedBatches() = runToolsTest { tools, wheel ->
        repeat(22) {
            wheel.add(dev.sabti.againandagain.core.card.NewCard("SQL", "Question $it?", "Answer $it."))
        }
        val proposed = rememberArguments(topic = "SQL", question = "A new SQL concept?")
        val first = tools.call("remember", proposed)
        assertTrue(first.isError)
        assertContains(first.text, "Showing 20 of 22")
        val compared = wheel.cards().take(20).map { it.id }
        val second = tools.call(
            "remember",
            rememberArguments(
                topic = "SQL",
                question = "A new SQL concept?",
                distinctFrom = compared,
                distinction = "A separate SQL rule.",
            ),
        )
        assertTrue(second.isError)
        assertContains(second.text, "Showing 2 of 2")
        assertEquals(22, wheel.cards().size)
    }

    @Test
    fun missingArgumentIsAnError() = runToolsTest { tools, _ ->
        val reply = tools.call("remember", buildJsonObject { put("topic", "Kotlin") })

        assertEquals(ToolReply("The argument \"question\" is missing or invalid.", isError = true), reply)
    }

    @Test
    fun unknownToolIsAnError() = runToolsTest { tools, _ ->
        assertTrue(tools.call("forget_everything", null).isError)
    }

    @Test
    fun askedBeforeFindsTheCardAskedInOtherWordsWithoutHidingItsAnswerFromTheAssistant() = runToolsTest { tools, _ ->
        tools.call("remember", rememberArguments())
        clock.advanceBy(8.days)

        val reply = tools.call("asked_before", keywords("propagation", "requires_new", "nested transaction"))

        assertFalse(reply.isError)
        assertContains(reply.text, "Found 1 saved card that may cover this question")
        assertContains(reply.text, "Card card-1")
        assertContains(reply.text, "Question: What does REQUIRES_NEW do?")
        assertContains(
            reply.text,
            "Saved answer (do not show before the user tries): It suspends the outer transaction",
        )
        assertContains(reply.text, "Saved on: 2026-12-01")
        assertContains(reply.text, "Status: due now")
        assertContains(reply.text, "Reviews: 0")
    }

    @Test
    fun askedBeforeWithoutAMatchTellsTheAssistantToSaveTheNewQuestion() = runToolsTest { tools, _ ->
        tools.call("remember", rememberArguments())

        val reply = tools.call("asked_before", keywords("kubernetes", "pod"))

        assertContains(reply.text, "No saved card matches")
        assertContains(reply.text, "remember")
    }

    @Test
    fun askedBeforeAcceptsKeywordsAsOneCommaSeparatedString() = runToolsTest { tools, _ ->
        tools.call("remember", rememberArguments())

        val reply = tools.call("asked_before", buildJsonObject { put("keywords", "isolation, REQUIRES_NEW") })

        assertContains(reply.text, "Card card-1")
    }

    @Test
    fun dueTodayListsCardsDueBeforeTheEndOfTheLocalDay() = runToolsTest(utcOffsetHours = 1) { tools, _ ->
        tools.call("remember", rememberArguments())
        // 2 December, 08:00 in Paris: the card is due at 11:00 Paris time, later today.
        clock.advanceBy(21.hours)

        val reply = tools.call("due_today", null)

        assertContains(reply.text, "1 card due today")
        assertContains(reply.text, "Card card-1")
        assertContains(reply.text, "Status: waiting, joins the wheel on 2026-12-02")
    }

    @Test
    fun dueTodayWithNothingDueGivesTheNextReviewDate() = runToolsTest { tools, _ ->
        tools.call("remember", rememberArguments())

        assertEquals(
            "No card is due today. The next review is tomorrow, on 2026-12-02.",
            tools.call("due_today", null).text,
        )
    }

    @Test
    fun dueTodayOnAnEmptyWheel() = runToolsTest { tools, _ ->
        assertEquals(
            "No card is due today. The wheel has no card waiting for review.",
            tools.call("due_today", null).text,
        )
    }

    @Test
    fun recordAnswerReschedulesTheCard() = runToolsTest { tools, wheel ->
        tools.call("remember", rememberArguments())
        clock.advanceBy(1.days)

        val reply = tools.call("record_answer", answer("card-1", remembered = true))

        assertEquals("Recorded: remembered. Next review in 3 days, on 2026-12-05.", reply.text)
        assertEquals(Recall.REMEMBERED, wheel.find("card-1")?.reviews?.single()?.recall)
    }

    @Test
    fun forgottenAnswerComesBackTomorrow() = runToolsTest { tools, _ ->
        tools.call("remember", rememberArguments())
        clock.advanceBy(1.days)

        assertEquals(
            "Recorded: forgot. Next review tomorrow, on 2026-12-03.",
            tools.call("record_answer", answer("card-1", remembered = false)).text,
        )
    }

    @Test
    fun correctionReplacesTheLastReview() = runToolsTest { tools, wheel ->
        tools.call("remember", rememberArguments())
        clock.advanceBy(1.days)
        tools.call("record_answer", answer("card-1", remembered = true))

        val reply = tools.call("record_answer", answer("card-1", remembered = false, correction = true))

        assertEquals("Corrected the last review to forgot. Next review tomorrow, on 2026-12-03.", reply.text)
        assertEquals(listOf(Recall.FORGOT), wheel.find("card-1")?.reviews?.map { it.recall })
    }

    @Test
    fun correctionWithoutAReviewIsAnError() = runToolsTest { tools, _ ->
        tools.call("remember", rememberArguments())

        val reply = tools.call("record_answer", answer("card-1", remembered = false, correction = true))

        assertTrue(reply.isError)
        assertContains(reply.text, "no review to correct")
    }

    @Test
    fun answerForAnUnknownCardIsAnError() = runToolsTest { tools, _ ->
        val reply = tools.call("record_answer", answer("missing", remembered = true))

        assertTrue(reply.isError)
        assertContains(reply.text, "No card has the id missing")
    }

    @Test
    fun rememberedAtTheEndOfTheLadderTheCardIsLearned() = runToolsTest { tools, wheel ->
        tools.call("remember", rememberArguments())
        repeat(5) {
            tools.call("record_answer", answer("card-1", remembered = true))
        }

        val reply = tools.call("record_answer", answer("card-1", remembered = true))

        assertEquals("Recorded: remembered. The card is learned and leaves the wheel.", reply.text)
        assertIs<CardSchedule.Learned>(wheel.find("card-1")?.schedule)
    }

    @Test
    fun answerForALearnedCardPutsItBackOnTheWheel() = runToolsTest { tools, wheel ->
        tools.call("remember", rememberArguments())
        repeat(6) { tools.call("record_answer", answer("card-1", remembered = true)) }
        assertContains(tools.call("asked_before", keywords("requires_new")).text, "Status: learned on 2026-12-01")

        val reply = tools.call("record_answer", answer("card-1", remembered = true))

        assertEquals("Recorded: remembered. Next review in 3 days, on 2026-12-04.", reply.text)
        assertIs<CardSchedule.Active>(wheel.find("card-1")?.schedule)
    }

    @Test
    fun booleansSentAsTextAreAccepted() = runToolsTest { tools, _ ->
        tools.call("remember", rememberArguments())
        val arguments = buildJsonObject {
            put("card_id", "card-1")
            put("remembered", "false")
        }

        assertContains(tools.call("record_answer", arguments).text, "Recorded: forgot.")
    }

    @Test
    fun schemaDescribesKeywordsAsAListOfStrings() = runToolsTest { tools, _ ->
        val keywords = tools.tools.single { it.name == "asked_before" }.properties.getValue("keywords").jsonObject

        assertEquals(JsonPrimitive("array"), keywords["type"])
        assertEquals(JsonPrimitive("string"), keywords.getValue("items").jsonObject["type"])
    }

    @Test
    fun suggestChapterWaitsForTheUserInTheApp() = runToolsTest { tools, wheel ->
        tools.call("remember", rememberArguments())
        tools.call("remember", systoleArguments("What does the ledger store?", "Every transfer, in order."))

        val reply = tools.call("suggest_chapter", chapterArguments("Systole architecture", "card-1", "card-2"))

        assertFalse(reply.isError)
        assertContains(reply.text, "Suggested the chapter \"Systole architecture\" with 2 cards")
        assertEquals(listOf("Systole architecture"), wheel.chapterSuggestions().map { it.title })
        assertEquals(2, wheel.cards().size, "nothing changes on the wheel until the user accepts")
        val invalid = tools.call("suggest_chapter", chapterArguments("Systole", "card-1", "missing"))
        assertTrue(invalid.isError)
        assertContains(invalid.text, "does not exist")
    }

    @Test
    fun aChapterIsAskedAsAWholeAndGradedOnceThroughAnyOfItsCards() = runToolsTest { tools, wheel ->
        tools.call("remember", systoleArguments("What does the gateway do?", "Routes requests to services."))
        tools.call("remember", systoleArguments("What does the ledger store?", "Every transfer, in order."))
        val chapter = assertIs<MakeChapterResult.Made>(
            wheel.makeChapter("Systole architecture", listOf("card-1", "card-2")),
        ).chapter
        clock.advanceBy(1.days)

        val found = tools.call("asked_before", keywords("ledger"))
        assertContains(found.text, "Chapter ${chapter.id}")
        assertContains(found.text, "Title: Systole architecture")
        assertContains(found.text, "1. Question: What does the gateway do?")
        assertContains(found.text, "2. Question: What does the ledger store?")
        assertContains(found.text, "record_answer once with the chapter id")
        assertContains(tools.call("due_today", null).text, "1 card due today")

        val recorded = tools.call("record_answer", answer("card-2", remembered = true))

        assertEquals("Recorded: remembered. Next review in 3 days, on 2026-12-05.", recorded.text)
        assertEquals(1, wheel.find(chapter.id)?.reviews?.size)
    }

    private fun systoleArguments(question: String, answer: String) = buildJsonObject {
        put("topic", "Systole")
        put("question", question)
        put("answer", answer)
        if (question.contains("ledger")) putJsonArray("distinct_from") { add("card-1") }
        if (question.contains("ledger")) put("distinction", "The ledger, not the gateway.")
    }

    private fun chapterArguments(title: String, vararg ids: String) = buildJsonObject {
        put("title", title)
        putJsonArray("card_ids") { ids.forEach { add(it) } }
    }

    private fun rememberArguments(
        answer: String = "It suspends the outer transaction and starts a new one.",
        sourceUrl: String? = null,
        topic: String = "Spring transactions",
        question: String = "What does REQUIRES_NEW do?",
        distinctFrom: List<String>? = null,
        distinction: String? = null,
    ) = buildJsonObject {
        put("topic", topic)
        put("question", question)
        put("answer", answer)
        sourceUrl?.let { put("source_url", it) }
        distinctFrom?.let { putJsonArray("distinct_from") { it.forEach { id -> add(id) } } }
        distinction?.let { put("distinction", it) }
    }

    private fun keywords(vararg values: String): JsonObject = buildJsonObject {
        putJsonArray("keywords") { values.forEach { add(it) } }
    }

    private fun answer(cardId: String, remembered: Boolean, correction: Boolean = false): JsonObject = buildJsonObject {
        put("card_id", cardId)
        put("remembered", remembered)
        if (correction) put("correction", true)
    }

    private fun runToolsTest(
        utcOffsetHours: Int = 0,
        block: suspend TestScope.(AssistantTools, RevisionWheel) -> Unit,
    ) = runTest {
        val database = WheelDatabase(driver)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val wheel = RevisionWheel(
            CardRepository(database, dispatcher),
            SettingRepository(database, dispatcher),
            clock,
            newId = { "card-${++lastId}" },
        )
        block(AssistantTools(wheel, utcOffset = { utcOffsetHours.hours }), wheel)
    }
}
