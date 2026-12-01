package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.storage.CardRepository
import dev.sabti.againandagain.core.storage.SettingRepository
import dev.sabti.againandagain.core.storage.createTestSqlDriver
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.wheel.TestClock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class SyncServiceTest {
    @Test
    fun unauthorizedMalformedAndWrongDatabaseRequestsDoNotChangeStorage() = runTest {
        createTestSqlDriver().use { driver ->
            val repository = CardRepository(WheelDatabase(driver), StandardTestDispatcher(testScheduler))
            val pairing = PairingSession(SyncIdentity("database", "test-secret"), TestClock(DAY_ONE))
            val service = SyncService(repository, pairing)
            val valid = SyncJson.encodeRequest(SyncRequest("database"))
            assertEquals(401, service.sync(null, valid).status)
            assertEquals(401, service.sync("Bearer wrong", valid).status)
            assertEquals(400, service.sync("Bearer test-secret", "{}").status)
            assertEquals(409, service.sync("Bearer test-secret", SyncJson.encodeRequest(SyncRequest("other"))).status)
            assertEquals(0L, repository.changesSince().through)
            val reply = service.sync("Bearer test-secret", valid)
            assertEquals(200, reply.status)
            assertIs<SyncDecode.Valid<SyncReply>>(SyncJson.decodeReply(reply.body))
        }
    }

    @Test
    fun desktopSecretAndDatabaseIdentitySurviveReopening() = runTest {
        createTestSqlDriver().use { driver ->
            val settings = SettingRepository(WheelDatabase(driver), StandardTestDispatcher(testScheduler))
            val first = SyncSettings(settings).desktopIdentity { "a".repeat(64) }
            val reopened = SyncSettings(settings).desktopIdentity { error("Must reuse the saved secret") }
            assertEquals(first, reopened)
        }
    }
}
