package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.card.NewCard
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.createTestSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.wheel.AddCardResult
import dev.sabti.againandagain.core.wheel.RevisionWheel
import dev.sabti.againandagain.core.wheel.TestClock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours

@OptIn(ExperimentalCoroutinesApi::class)
class PhoneSyncTest {
    @Test
    fun manualRequestsOnlyRunInTheVisibleScope() = runSyncTest { fixture ->
        fixture.phoneSync.pair(ADDRESS, "ABCD2345")
        val initial = fixture.transport.exchanges
        fixture.phoneSync.requestSync()
        runCurrent()
        assertEquals(initial, fixture.transport.exchanges)
        val job = backgroundScope.launch { fixture.phoneSync.runWhileOpen() }
        runCurrent()
        fixture.phoneSync.requestSync()
        runCurrent()
        assertEquals(initial + 2, fixture.transport.exchanges)
        job.cancelAndJoin()
        fixture.phoneSync.requestSync()
        runCurrent()
        assertEquals(initial + 2, fixture.transport.exchanges)
    }

    @Test
    fun visibleAppSyncsOnOpenAfterChangesAndEveryMinuteAndStopsOnClose() = runSyncTest { fixture ->
        fixture.phoneSync.pair(ADDRESS, "ABCD2345")
        val initial = fixture.transport.exchanges
        val job = backgroundScope.launch { fixture.phoneSync.runWhileOpen() }
        runCurrent()
        assertEquals(initial + 1, fixture.transport.exchanges)
        fixture.phone.add(NewCard("SQL", "Why?", "Answer."))
        advanceTimeBy(2999)
        runCurrent()
        assertEquals(initial + 1, fixture.transport.exchanges)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(initial + 2, fixture.transport.exchanges)
        assertEquals(1, fixture.desktop.cards().size)
        advanceTimeBy(57000)
        runCurrent()
        assertEquals(initial + 3, fixture.transport.exchanges)
        job.cancelAndJoin()
        advanceTimeBy(120000)
        runCurrent()
        assertEquals(initial + 3, fixture.transport.exchanges)
    }

    @Test
    fun pairingPullsDesktopCardsAndPhoneReviewGoesBack() = runSyncTest { fixture ->
        val card = assertIs<AddCardResult.Added>(fixture.desktop.add(NewCard("SQL", "Why?", "Answer."))).card
        assertEquals(PhonePairingResult.PAIRED, fixture.phoneSync.pair("10.0.2.2:53217", "abcd2345"))
        assertEquals(card, fixture.phone.find(card.id))
        fixture.clock.advanceBy(1.hours)
        fixture.phone.review(card.id, Recall.REMEMBERED)
        fixture.phoneSync.syncNow()
        assertEquals(fixture.phone.find(card.id), fixture.desktop.find(card.id))
        assertEquals(1, fixture.desktop.find(card.id)?.reviews?.size)
        assertEquals(SyncPhase.READY, fixture.phoneSync.state.value.phase)
    }

    @Test
    fun lostReplyCanBeRetriedWithoutDuplicatingReviewsOrLosingChanges() = runSyncTest { fixture ->
        fixture.phoneSync.pair(ADDRESS, "ABCD2345")
        val card = assertIs<AddCardResult.Added>(fixture.phone.add(NewCard("SQL", "Why?", "Answer."))).card
        fixture.phone.review(card.id, Recall.FORGOT)
        fixture.transport.loseNextReply = true
        fixture.phoneSync.syncNow()
        assertEquals(SyncPhase.UNREACHABLE, fixture.phoneSync.state.value.phase)
        assertEquals(1, fixture.desktop.find(card.id)?.reviews?.size)
        fixture.phoneSync.syncNow()
        assertEquals(fixture.phone.find(card.id), fixture.desktop.find(card.id))
        assertEquals(1, fixture.desktop.find(card.id)?.reviews?.size)
    }

    @Test
    fun changesMadeDuringTheRequestAreSentOnTheNextSync() = runSyncTest { fixture ->
        fixture.phoneSync.pair(ADDRESS, "ABCD2345")
        val card = assertIs<AddCardResult.Added>(fixture.phone.add(NewCard("SQL", "Why?", "Answer."))).card
        fixture.transport.duringExchange = {
            fixture.clock.advanceBy(1.hours)
            fixture.phone.edit(card.id, NewCard("SQL", "Why?", "An edit made during the request."))
        }
        fixture.phoneSync.syncNow()
        assertEquals("Answer.", fixture.desktop.find(card.id)?.answer)
        fixture.phoneSync.syncNow()
        assertEquals("An edit made during the request.", fixture.desktop.find(card.id)?.answer)
    }

    @Test
    fun offlineStatusKeepsTheLastSuccessAndCursorsSurviveReopening() = runSyncTest { fixture ->
        fixture.phoneSync.pair(ADDRESS, "ABCD2345")
        val saved = assertNotNull(fixture.settings.phonePairing())
        val reopened = PhoneSync(fixture.phoneRepository, fixture.settings, fixture.transport, fixture.clock)
        reopened.restore()
        fixture.transport.offline = true
        reopened.syncNow()
        assertEquals(SyncPhase.UNREACHABLE, reopened.state.value.phase)
        assertEquals(DAY_ONE, reopened.state.value.lastSyncedAt)
        assertEquals(saved, fixture.settings.phonePairing())
    }

    @Test
    fun invalidAddressOrCredentialsDoNotReplaceTheSavedComputer() = runSyncTest { fixture ->
        assertEquals(PhonePairingResult.INVALID_ADDRESS, fixture.phoneSync.pair("https://example.org", "ABCD2345"))
        assertEquals(PhonePairingResult.CODE_NOT_ACCEPTED, fixture.phoneSync.pair(ADDRESS, "WRONG123"))
        assertNull(fixture.settings.phonePairing())
        fixture.phoneSync.pair(ADDRESS, "ABCD2345")
        fixture.transport.rejectSync = true
        fixture.phoneSync.syncNow()
        assertEquals(SyncPhase.PAIR_AGAIN, fixture.phoneSync.state.value.phase)
        assertNotNull(fixture.settings.phonePairing())
    }

    @Test
    fun qrTriesAnotherAddressWhenTheFirstIsUnreachable() = runSyncTest { fixture ->
        val offer = PairingOffer(listOf("https://192.168.1.99:53217", ADDRESS), fixture.identity, PIN)
        assertEquals(PhonePairingResult.PAIRED, fixture.phoneSync.pairQr(offer.toJson()))
        assertEquals(ADDRESS, fixture.settings.phonePairing()?.address)
        assertEquals(PIN, fixture.settings.phonePairing()?.certificateSha256)
        assertEquals(PhonePairingResult.INVALID_QR, fixture.phoneSync.pairQr("other QR"))
    }

    @Test
    fun aQrCodeForAnotherCertificateDoesNotPair() = runSyncTest { fixture ->
        val offer = PairingOffer(listOf(ADDRESS), fixture.identity, "b".repeat(64))

        assertEquals(PhonePairingResult.CODE_NOT_ACCEPTED, fixture.phoneSync.pairQr(offer.toJson()))
        assertNull(fixture.settings.phonePairing())
    }

    @Test
    fun typedPairingPinsTheFirstCertificateAndAChangedOneAsksToPairAgain() = runSyncTest { fixture ->
        assertEquals(PhonePairingResult.PAIRED, fixture.phoneSync.pair("10.0.2.2:53217", "ABCD2345"))
        assertEquals(PIN, fixture.settings.phonePairing()?.certificateSha256)
        assertEquals(ADDRESS, fixture.settings.phonePairing()?.address)

        fixture.transport.certificate = "c".repeat(64)
        fixture.phoneSync.syncNow()

        assertEquals(SyncPhase.PAIR_AGAIN, fixture.phoneSync.state.value.phase)
    }

    @Test
    fun aPairingSavedBeforeHttpsHasToPairAgain() = runSyncTest { fixture ->
        val plain = PhonePairing("http://10.0.2.2:53217", fixture.identity)
        fixture.settings.savePhonePairing(plain)

        assertNull(fixture.settings.phonePairing())
    }

    private fun runSyncTest(block: suspend TestScope.(Fixture) -> Unit) = runTest {
        Fixture(StandardTestDispatcher(testScheduler)).use { block(it) }
    }

    private class Fixture(dispatcher: CoroutineDispatcher) : AutoCloseable {
        private val desktopDriver = createTestSqlDriver()
        private val phoneDriver = createTestSqlDriver()
        val clock = TestClock(DAY_ONE)
        val identity = SyncIdentity("test-database", "a".repeat(64))
        val desktopRepository = CardRepository(WheelDatabase(desktopDriver), dispatcher)
        val phoneRepository = CardRepository(WheelDatabase(phoneDriver), dispatcher)
        val settings = SyncSettings(SettingRepository(WheelDatabase(phoneDriver), dispatcher))
        val desktop =
            RevisionWheel(desktopRepository, SettingRepository(WheelDatabase(desktopDriver), dispatcher), clock)
        val phone = RevisionWheel(phoneRepository, SettingRepository(WheelDatabase(phoneDriver), dispatcher), clock)
        val transport = FakeTransport(desktopRepository, identity)
        val phoneSync = PhoneSync(phoneRepository, settings, transport, clock)

        override fun close() {
            desktopDriver.close()
            phoneDriver.close()
        }
    }

    private class FakeTransport(private val desktop: CardRepository, private val identity: SyncIdentity) :
        SyncTransport {
        var exchanges = 0
        var offline = false
        var rejectSync = false
        var loseNextReply = false
        var duringExchange: (suspend () -> Unit)? = null

        var certificate = PIN

        override suspend fun pair(
            address: String,
            credential: String,
            certificateSha256: String?,
        ): SyncNetworkResult<PairedComputer> = when {
            offline || address != ADDRESS -> SyncNetworkResult.Unreachable

            certificateSha256 != null && certificateSha256 != certificate -> SyncNetworkResult.Unauthorized

            credential == "ABCD2345" || credential == identity.secret ->
                SyncNetworkResult.Success(PairedComputer(identity, certificate))

            else -> SyncNetworkResult.Unauthorized
        }

        override suspend fun exchange(
            address: String,
            secret: String,
            certificateSha256: String,
            request: SyncRequest,
        ): SyncNetworkResult<SyncReply> {
            exchanges++
            if (offline) return SyncNetworkResult.Unreachable
            if (rejectSync || certificateSha256 != certificate) return SyncNetworkResult.Unauthorized
            duringExchange?.also { duringExchange = null }?.invoke()
            val result = desktop.exchange(request.changes, request.since)
            if (loseNextReply) {
                loseNextReply = false
                return SyncNetworkResult.Unreachable
            }
            return SyncNetworkResult.Success(SyncReply(identity.databaseId, result.through, result.changes))
        }
    }

    private companion object {
        const val ADDRESS = "https://10.0.2.2:53217"
        val PIN = "a".repeat(64)
    }
}
