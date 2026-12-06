package dev.sabti.againandagain.relay

import dev.sabti.againandagain.core.card.NewCard
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.createSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.sync.DesktopCertificate
import dev.sabti.againandagain.core.sync.DesktopRelay
import dev.sabti.againandagain.core.sync.KtorSyncTransport
import dev.sabti.againandagain.core.sync.LocalSyncServer
import dev.sabti.againandagain.core.sync.PairingOffer
import dev.sabti.againandagain.core.sync.PhonePairingResult
import dev.sabti.againandagain.core.sync.PhoneSync
import dev.sabti.againandagain.core.sync.RelayWire
import dev.sabti.againandagain.core.sync.SyncIdentity
import dev.sabti.againandagain.core.sync.SyncSettings
import dev.sabti.againandagain.core.sync.newRelayCredential
import dev.sabti.againandagain.core.wheel.AddCardResult
import dev.sabti.againandagain.core.wheel.RevisionWheel
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.header
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.ServerSocket
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Clock

class RelayIntegrationTest {
    @OptIn(ExperimentalPathApi::class)
    @Test
    fun relayOnlyPairingTransfersCardsAndSurvivesReopen() = runBlocking {
        withTimeout(35_000) {
            val folder = createTempDirectory("own-it-relay-test")
            try {
                createSqlDriver(folder.resolve("desktop.db")).use { desktopDriver ->
                    createSqlDriver(folder.resolve("phone.db")).use { phoneDriver ->
                        val desktopDatabase = WheelDatabase(desktopDriver)
                        val phoneDatabase = WheelDatabase(phoneDriver)
                        val desktopRepository = CardRepository(desktopDatabase, Dispatchers.IO)
                        val phoneRepository = CardRepository(phoneDatabase, Dispatchers.IO)
                        val desktopSettings = SettingRepository(desktopDatabase, Dispatchers.IO)
                        val mobileSettings = SettingRepository(phoneDatabase, Dispatchers.IO)
                        val settings = SyncSettings(mobileSettings)
                        val desktopWheel = RevisionWheel(desktopRepository, desktopSettings, Clock.System)
                        val phoneWheel = RevisionWheel(phoneRepository, mobileSettings, Clock.System)
                        val certificate = DesktopCertificate.create()
                        val identity = SyncIdentity("desktop", newRelayCredential())
                        val port = ServerSocket(0).use { it.localPort }
                        val desktop = LocalSyncServer(desktopRepository, identity, certificate, Clock.System, port)
                        val edge = embeddedServer(Netty, host = "127.0.0.1", port = 0) { relayModule() }.start()
                        try {
                            desktop.start()
                            val origin = "ws://127.0.0.1:" + edge.engine.resolvedConnectors().first().port
                            val desktopKey = newRelayCredential()
                            val phoneKey = newRelayCredential()
                            val registration = DesktopRelay(origin, port, desktopKey, phoneKey)
                            var job = launch { registration.run() }
                            try {
                                registration.connected.first { it }
                                verifyRouting(origin, registration.route.room)
                                val card = assertIs<AddCardResult.Added>(
                                    desktopWheel.add(NewCard("SQL", "Question only inside TLS?", "Answer inside TLS")),
                                ).card
                                val offer = PairingOffer(
                                    emptyList(),
                                    identity,
                                    certificate.sha256,
                                    version = 3,
                                    relay = registration.route,
                                )
                                KtorSyncTransport().use { transport ->
                                    val phone = PhoneSync(phoneRepository, settings, transport, Clock.System, origin)
                                    val badPin = offer.copy(certificateSha256 = "f".repeat(64))
                                    assertEquals(PhonePairingResult.CODE_NOT_ACCEPTED, phone.pairQr(badPin.toJson()))
                                    val withUnreachableLan = offer.copy(addresses = listOf("https://127.0.0.1:1"))
                                    assertEquals(PhonePairingResult.PAIRED, phone.pairQr(withUnreachableLan.toJson()))
                                    assertEquals(PhonePairingResult.PAIRED, phone.pairQr(offer.toJson()))
                                    assertEquals("", settings.phonePairing()?.address)
                                    assertEquals(card, phoneWheel.find(card.id))
                                    assertEquals(true, phone.state.value.viaRelay)
                                }
                                job.cancelAndJoin()
                                val restarted = DesktopRelay(origin, port, desktopKey, phoneKey)
                                job = launch { restarted.run() }
                                restarted.connected.first { it }
                                KtorSyncTransport().use { transport ->
                                    val reopened = PhoneSync(phoneRepository, settings, transport, Clock.System, origin)
                                    reopened.restore()
                                    phoneWheel.review(card.id, Recall.REMEMBERED)
                                    reopened.syncNow()
                                    reopened.syncNow()
                                    assertEquals(phoneWheel.find(card.id), desktopWheel.find(card.id))
                                    assertEquals(1, desktopWheel.find(card.id)?.reviews?.size)
                                    assertEquals(true, reopened.state.value.viaRelay)
                                }
                            } finally {
                                job.cancelAndJoin()
                            }
                        } finally {
                            desktop.close()
                            edge.stop(0, 1_000)
                        }
                    }
                }
            } finally {
                folder.deleteRecursively()
            }
        }
    }

    private suspend fun verifyRouting(origin: String, room: String) {
        HttpClient(CIO) { install(WebSockets) }.use { client ->
            client.webSocket("$origin/v1/desktop/$room", request = {
                bearerAuth(newRelayCredential())
                header("X-Own-It-Phone-Verifier", "f".repeat(64))
            }) { assertEquals(RelayWire.DENIED, assertIs<Frame.Text>(incoming.receive()).readText()) }
            client.webSocket("$origin/v1/phone/$room", request = { bearerAuth(newRelayCredential()) }) {
                assertEquals(RelayWire.DENIED, assertIs<Frame.Text>(incoming.receive()).readText())
            }
            client.webSocket("$origin/v1/phone/${"f".repeat(64)}", request = { bearerAuth(newRelayCredential()) }) {
                assertEquals(RelayWire.OFFLINE, assertIs<Frame.Text>(incoming.receive()).readText())
            }
        }
    }
}
