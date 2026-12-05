package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.createTestSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.wheel.TestClock
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.post
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.net.ServerSocket
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

// A real HTTPS round trip: the Netty server with a generated certificate and the pinned CIO client (D-085).
class HttpsSyncTest {
    private val driver = createTestSqlDriver()
    private val repository = CardRepository(WheelDatabase(driver), Dispatchers.IO)
    private val identity = SyncIdentity("test-database", "a".repeat(64))
    private val certificate = DesktopCertificate.create()
    private val port = ServerSocket(0).use { it.localPort }
    private val address = "https://localhost:$port"
    private val server = LocalSyncServer(repository, identity, certificate, Clock.System, port = port)
    private val transport = KtorSyncTransport()

    @AfterTest
    fun stop() {
        transport.close()
        server.close()
        driver.close()
    }

    @Test
    fun thePinnedClientPairsAndSyncsOverHttps() = runBlocking {
        server.start()
        server.pairing.open("ABCD2345")

        val paired = assertIs<SyncNetworkResult.Success<PairedComputer>>(
            transport.pair(address, credential = "ABCD2345", certificateSha256 = certificate.sha256),
        )
        val reply = transport.exchange(address, identity.secret, certificate.sha256, SyncRequest(identity.databaseId))

        assertEquals(PairedComputer(identity, certificate.sha256), paired.value)
        assertEquals(identity.databaseId, assertIs<SyncNetworkResult.Success<SyncReply>>(reply).value.databaseId)
    }

    @Test
    fun typedPairingLearnsTheCertificateAndAnotherPinIsRefused() = runBlocking {
        server.start()
        server.pairing.open("ABCD2345")

        val firstUse = assertIs<SyncNetworkResult.Success<PairedComputer>>(
            transport.pair(address, credential = identity.secret, certificateSha256 = null),
        )
        val otherPin = "f".repeat(64)

        assertEquals(certificate.sha256, firstUse.value.certificateSha256)
        assertEquals(SyncNetworkResult.Unauthorized, transport.pair(address, identity.secret, otherPin))
        assertEquals(
            SyncNetworkResult.Unauthorized,
            transport.exchange(address, identity.secret, otherPin, SyncRequest(identity.databaseId)),
        )
    }

    @Test
    fun plainHttpIsNotServed() = runBlocking {
        server.start()

        HttpClient(CIO).use { client ->
            assertFailsWith<Exception> { client.post("http://localhost:$port/sync") }
        }
        Unit
    }

    @Test
    fun theCertificateIsStrongLongLivedAndSurvivesStorage() = runBlocking {
        val leaf = certificate.certificate
        val settings = SyncSettings(SettingRepository(WheelDatabase(driver), Dispatchers.IO))
        val clock = TestClock(DAY_ONE)

        assertEquals("SHA256withRSA", leaf.sigAlgName)
        assertTrue((leaf.publicKey as java.security.interfaces.RSAPublicKey).modulus.bitLength() >= 2048)
        assertTrue(leaf.subjectAlternativeNames.orEmpty().any { it[1] == SYNC_CERTIFICATE_NAME })
        assertEquals(certificate.sha256, DesktopCertificate.decode(certificate.encode())?.sha256)
        assertEquals(null, DesktopCertificate.decode("not a key store"))

        val stored = DesktopCertificate.load(settings, Clock.System)
        assertEquals(stored.sha256, DesktopCertificate.load(settings, Clock.System).sha256)
        assertTrue(stored.isUsableAt(clock.now()))
        assertTrue(!stored.isUsableAt(clock.now() + 3650.days))
        assertNotEquals(certificate.sha256, stored.sha256)
    }
}
