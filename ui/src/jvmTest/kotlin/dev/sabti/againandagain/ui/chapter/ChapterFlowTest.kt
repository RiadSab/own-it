package dev.sabti.againandagain.ui.chapter

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.wheel.MakeChapterResult
import dev.sabti.againandagain.ui.App
import dev.sabti.againandagain.ui.AppDependencies
import dev.sabti.againandagain.ui.TestWheel
import dev.sabti.againandagain.ui.editor.CardEditorUiEvent
import dev.sabti.againandagain.ui.editor.CardEditorViewModel
import dev.sabti.againandagain.ui.wheel.WheelUiEvent
import dev.sabti.againandagain.ui.wheel.WheelViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ChapterFlowTest {
    @Test
    fun aSuggestedChapterIsMadeOnTheWheelAndReviewedAsAWhole() = runSkikoComposeUiTest(size = Size(1000f, 760f)) {
        TestWheel(Dispatchers.IO).use { testWheel ->
            runBlocking {
                testWheel.add("Systole architecture", "What does the gateway do?", "Routes requests.")
                testWheel.add("Systole architecture", "Where is the ledger kept?", "In Postgres, append only.")
            }
            testWheel.advanceBy(1.days)
            setContent { App(AppDependencies(testWheel.wheel, emptyFlow(), { Duration.ZERO })) }
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithTag("chapter-suggestion").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("2 cards about “Systole architecture” could be revised together as one item.")
                .assertIsDisplayed()

            onNodeWithText("Review chapter").performClick()
            onNodeWithTag("chapter-dialog").assertIsDisplayed()
            onNodeWithText("Create chapter").performClick()

            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Chapter · 2 questions").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithTag("chapter-suggestion").assertDoesNotExist()
            onNodeWithText("1. What does the gateway do?").assertIsDisplayed()
            onNodeWithText("2. Where is the ledger kept?").assertIsDisplayed()
            onNodeWithText("Show answer").performClick()
            onNodeWithText("In Postgres, append only.").assertIsDisplayed()
            onNodeWithText("Remembered").performClick()

            waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("caught-up").fetchSemanticsNodes().isNotEmpty() }
            val chapter = runBlocking { testWheel.wheel.cards() }.single()
            assertTrue(chapter.isChapter)
            assertEquals(listOf(Recall.REMEMBERED), chapter.reviews.map { it.recall })
        }
    }

    @Test
    fun aDismissedSuggestionStaysAwayAndAChapterNeedsTwoCards() =
        runTest(StandardTestDispatcher().also(Dispatchers::setMain)) {
            val testWheel = TestWheel(StandardTestDispatcher(testScheduler))
            try {
                testWheel.add("Systole", "Q1")
                testWheel.add("Systole", "Q2")
                val viewModel = WheelViewModel(testWheel.wheel, { Duration.ZERO }, emptyFlow())
                advanceUntilIdle()
                assertEquals(ChapterSuggestionUi("Systole", 2), viewModel.uiState.value.chapterSuggestion)

                viewModel.onUiEvent(WheelUiEvent.Chapter(ChapterUiEvent.Review))
                val draft = assertNotNull(viewModel.uiState.value.chapterDraft)
                viewModel.onUiEvent(WheelUiEvent.Chapter(ChapterUiEvent.ToggleCard(draft.cards.first().cardId)))
                viewModel.onUiEvent(WheelUiEvent.Chapter(ChapterUiEvent.Create))
                advanceUntilIdle()
                assertEquals("Keep at least two cards in the chapter.", viewModel.uiState.value.chapterDraft?.problem)

                viewModel.onUiEvent(WheelUiEvent.Chapter(ChapterUiEvent.Cancel))
                viewModel.onUiEvent(WheelUiEvent.Chapter(ChapterUiEvent.Dismiss))
                advanceUntilIdle()
                assertNull(viewModel.uiState.value.chapterDraft)
                assertNull(viewModel.uiState.value.chapterSuggestion)
                assertEquals(2, testWheel.wheel.cards().size)
            } finally {
                testWheel.close()
                Dispatchers.resetMain()
            }
        }

    @Test
    fun theSuggestionFollowsTheSelectedCard() = runTest(StandardTestDispatcher().also(Dispatchers::setMain)) {
        val testWheel = TestWheel(StandardTestDispatcher(testScheduler))
        try {
            testWheel.add("Systole", "Q1")
            testWheel.add("SQL", "Q2")
            testWheel.add("Systole", "Q3")
            testWheel.add("SQL", "Q4")
            testWheel.add("Git", "Q5")
            testWheel.advanceBy(1.days)
            val viewModel = WheelViewModel(testWheel.wheel, { Duration.ZERO }, emptyFlow())
            advanceUntilIdle()

            val shown = (0 until 5).associate { index ->
                viewModel.onUiEvent(WheelUiEvent.Select(index))
                advanceUntilIdle()
                val state = viewModel.uiState.value
                state.selectedCard?.card?.topic to state.chapterSuggestion?.title
            }

            assertEquals(mapOf<String?, String?>("Systole" to "Systole", "SQL" to "SQL", "Git" to null), shown)
            viewModel.onUiEvent(WheelUiEvent.Select(0))
            advanceUntilIdle()
            viewModel.onUiEvent(WheelUiEvent.Chapter(ChapterUiEvent.Review))
            val draft = assertNotNull(viewModel.uiState.value.chapterDraft)
            assertEquals(viewModel.uiState.value.selectedCard?.card?.topic, draft.title)
        } finally {
            testWheel.close()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun theEditorRenamesAndSplitsAChapter() = runTest(StandardTestDispatcher().also(Dispatchers::setMain)) {
        val testWheel = TestWheel(StandardTestDispatcher(testScheduler))
        try {
            val ids = listOf(testWheel.add("Systole", "Q1"), testWheel.add("Systole", "Q2"))
            val chapterId = (
                testWheel.wheel.makeChapter("Systole", ids) as
                    dev.sabti.againandagain.core.wheel.MakeChapterResult.Made
                ).chapter.id
            val editor = CardEditorViewModel(testWheel.wheel, cardId = chapterId)
            advanceUntilIdle()
            assertEquals(listOf("Q1", "Q2"), editor.uiState.value.chapterQuestions)

            editor.onUiEvent(CardEditorUiEvent.TopicChanged("Systole design"))
            editor.onUiEvent(CardEditorUiEvent.Save)
            advanceUntilIdle()
            assertEquals("Systole design", testWheel.wheel.find(chapterId)?.topic)

            val splitter = CardEditorViewModel(testWheel.wheel, cardId = chapterId)
            advanceUntilIdle()
            splitter.onUiEvent(CardEditorUiEvent.Split)
            advanceUntilIdle()
            assertTrue(splitter.uiState.value.isDone)
            assertEquals(ids.toSet(), testWheel.wheel.cards().map { it.id }.toSet())
        } finally {
            testWheel.close()
            Dispatchers.resetMain()
        }
    }
}
