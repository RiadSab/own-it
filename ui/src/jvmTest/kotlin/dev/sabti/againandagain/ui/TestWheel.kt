package dev.sabti.againandagain.ui

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.NewCard
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.wheel.AddCardResult
import dev.sabti.againandagain.core.wheel.RevisionWheel
import kotlinx.coroutines.CoroutineDispatcher
import java.util.Properties
import kotlin.test.assertIs
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/** A wheel on an in-memory database with a clock that only moves when the test moves it. */
class TestWheel(dispatcher: CoroutineDispatcher) : AutoCloseable {
    private val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties(), WheelDatabase.Schema)
    private var lastId = 0

    /** The current time of the wheel. */
    var now: Instant = Instant.parse("2026-12-01T10:00:00Z")

    val wheel: RevisionWheel = WheelDatabase(driver).let { database ->
        RevisionWheel(
            CardRepository(database, dispatcher),
            SettingRepository(database, dispatcher),
            clock = object : Clock {
                override fun now(): Instant = now
            },
            newId = { "card-${++lastId}" },
        )
    }

    /** Moves the clock forward. */
    fun advanceBy(duration: Duration) {
        now += duration
    }

    /** Saves a card and returns its id. */
    suspend fun add(
        topic: String,
        question: String = "Question about $topic",
        answer: String = "Answer about $topic",
        source: CardSource = CardSource.Chat,
    ): String {
        val draft = NewCard(topic = topic, question = question, answer = answer, source = source)
        return assertIs<AddCardResult.Added>(wheel.add(draft)).card.id
    }

    override fun close() {
        driver.close()
    }
}
