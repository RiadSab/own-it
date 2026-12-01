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
}
