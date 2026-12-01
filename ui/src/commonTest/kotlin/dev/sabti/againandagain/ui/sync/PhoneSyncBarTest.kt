package dev.sabti.againandagain.ui.sync

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.sabti.againandagain.core.sync.PhoneSyncState
import dev.sabti.againandagain.core.sync.SyncPhase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

@OptIn(ExperimentalTestApi::class)
class PhoneSyncBarTest {
    @Test
    fun offlineStatusKeepsLastSuccessAndOffersSyncAndPairing() = runComposeUiTest {
        var syncs = 0
        var pairs = 0
        setContent {
            MaterialTheme {
                PhoneSyncBar(
                    PhoneSyncState(
                        SyncPhase.UNREACHABLE,
                        lastSyncedAt = Instant.parse("2026-12-01T09:42:00Z"),
                    ),
                    1.hours,
                    onSync = { syncs++ },
                    onPair = { pairs++ },
                )
            }
        }
        onNodeWithText("Computer not reachable, last synced 2026-12-01 10:42").assertIsDisplayed()
        onNodeWithText("Sync now").performClick()
        onNodeWithText("Pair again").performClick()
        assertEquals(1, syncs)
        assertEquals(1, pairs)
    }

    @Test
    fun syncingDisablesTheManualButton() = runComposeUiTest {
        setContent {
            MaterialTheme { PhoneSyncBar(PhoneSyncState(SyncPhase.SYNCING), Duration.ZERO, {}, {}) }
        }
        onNodeWithText("Sync now").assertIsNotEnabled()
    }
}
