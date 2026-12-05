package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.createTestSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Clock

class SyncHttpTest {
    @Test
    fun sharedHttpClientPairsAndExchangesWithTheServerAdapter() = testApplication {
        createTestSqlDriver().use { driver ->
            val repository = CardRepository(WheelDatabase(driver), Dispatchers.IO)
            val identity = SyncIdentity("test-database", "a".repeat(64))
            val pairing = PairingSession(identity, Clock.System)
            application { syncRoutes(SyncService(repository, pairing)) }
            pairing.open("ABCD2345")
            // The test engine has no TLS, so the client reports the certificate that a real handshake would see.
            val transport = KtorSyncTransport { trust ->
                trust.accept(PIN)
                createClient {}
            }
            val paired = assertIs<SyncNetworkResult.Success<PairedComputer>>(
                transport.pair(address = "https://localhost:80", credential = "ABCD2345", certificateSha256 = null),
            )
            assertEquals(PairedComputer(identity, PIN), paired.value)
            val reply = assertIs<SyncNetworkResult.Success<SyncReply>>(
                transport.exchange(
                    address = "https://localhost:80",
                    secret = identity.secret,
                    certificateSha256 = PIN,
                    request = SyncRequest(identity.databaseId),
                ),
            )
            assertEquals(identity.databaseId, reply.value.databaseId)
            assertEquals(
                SyncNetworkResult.Unauthorized,
                transport.exchange(
                    address = "https://localhost:80",
                    secret = "wrong",
                    certificateSha256 = PIN,
                    request = SyncRequest(identity.databaseId),
                ),
            )
        }
    }

    @Test
    fun httpRejectsMissingAndWrongSecretsAndExchangesValidJson() = testApplication {
        createTestSqlDriver().use { driver ->
            val repository = CardRepository(WheelDatabase(driver), Dispatchers.IO)
            val pairing = PairingSession(SyncIdentity("test-database", "test-secret"), Clock.System)
            application { syncRoutes(SyncService(repository, pairing)) }
            assertEquals(HttpStatusCode.Unauthorized, client.post("/sync") { setBody("not json") }.status)
            assertEquals(HttpStatusCode.Unauthorized, client.post("/pair").status)
            assertEquals(
                HttpStatusCode.Unauthorized,
                client.post("/sync") {
                    header("Authorization", "Bearer wrong")
                }.status,
            )
            pairing.open("ABCD2345")
            val paired = client.post("/pair") { header("Authorization", "Bearer ABCD2345") }
            assertEquals(HttpStatusCode.OK, paired.status)
            val response = client.post("/sync") {
                header("Authorization", "Bearer test-secret")
                setBody(SyncJson.encodeRequest(SyncRequest("test-database")))
            }
            assertEquals(HttpStatusCode.OK, response.status)
            assertIs<SyncDecode.Valid<SyncReply>>(SyncJson.decodeReply(response.bodyAsText()))
        }
    }

    private companion object {
        val PIN = "a".repeat(64)
    }
}
