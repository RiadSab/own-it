package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.wheel.TestClock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

class PairingSessionTest {
    private val clock = TestClock(DAY_ONE)
    private val pairing = PairingSession(SyncIdentity("test-database", "test-secret"), clock)

    @Test
    fun everySyncRequiresThePersistentSecret() = runTest {
        pairing.open("ABCD2345")
        assertFalse(pairing.acceptsSync(null))
        assertFalse(pairing.acceptsSync("Bearer ABCD2345"))
        assertFalse(pairing.acceptsSync("Bearer wrong"))
        assertTrue(pairing.acceptsSync("Bearer test-secret"))
    }

    @Test
    fun typedCodeOnlyWorksOnceWhileTheWindowIsOpen() = runTest {
        assertFalse(pairing.acceptsPairing("Bearer ABCD2345"))
        pairing.open("ABCD2345")
        assertTrue(pairing.acceptsPairing("Bearer ABCD2345"))
        assertFalse(pairing.acceptsPairing("Bearer ABCD2345"))
        assertTrue(pairing.acceptsPairing("Bearer test-secret"))
        pairing.close()
        assertFalse(pairing.acceptsPairing("Bearer ABCD2345"))
        assertTrue(pairing.acceptsSync("Bearer test-secret"))
    }

    @Test
    fun codeExpiresAfterFiveMinutesAndCanBeRenewed() = runTest {
        pairing.open("ABCD2345")
        clock.advanceBy(5.minutes)
        assertFalse(pairing.acceptsPairing("Bearer ABCD2345"))
        pairing.open("EFGH6789")
        assertTrue(pairing.acceptsPairing("Bearer EFGH6789"))
    }

    @Test
    fun tenWrongCodesCloseTheCurrentWindow() = runTest {
        pairing.open("ABCD2345")
        repeat(10) { assertFalse(pairing.acceptsPairing("Bearer wrong")) }
        assertFalse(pairing.acceptsPairing("Bearer ABCD2345"))
        assertTrue(pairing.acceptsPairing("Bearer test-secret"))
    }
}
