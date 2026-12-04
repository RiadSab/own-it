package dev.sabti.againandagain.ui.cards

import dev.sabti.againandagain.ui.TestWheel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

@OptIn(ExperimentalCoroutinesApi::class)
class AllCardsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val testWheel = TestWheel(dispatcher)
    private val refreshSignals = MutableSharedFlow<Unit>()

    @BeforeTest
    fun setMain() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        testWheel.close()
    }

    @Test
    fun listsEveryCardNewestFirstWithItsStatus() = runTest(dispatcher) {
        testWheel.add("SQL")
        testWheel.advanceBy(2.days)
        testWheel.add("Kotlin")
        val viewModel =
            AllCardsViewModel(testWheel.wheel, utcOffset = { Duration.ZERO }, refreshSignals = refreshSignals)
        advanceUntilIdle()

        val cards = viewModel.uiState.value.cards
        assertEquals(listOf("Kotlin", "SQL"), cards.map { it.topic })
        assertEquals(listOf("joins tomorrow", "due now"), cards.map { it.status })
        assertEquals(listOf(false, true), cards.map { it.isDue })
    }

    @Test
    fun reloadsOnARefreshSignal() = runTest(dispatcher) {
        val viewModel =
            AllCardsViewModel(testWheel.wheel, utcOffset = { Duration.ZERO }, refreshSignals = refreshSignals)
        advanceUntilIdle()

        testWheel.add("SQL")
        refreshSignals.emit(Unit)
        advanceUntilIdle()

        assertEquals(listOf("SQL"), viewModel.uiState.value.cards.map { it.topic })
    }
}
