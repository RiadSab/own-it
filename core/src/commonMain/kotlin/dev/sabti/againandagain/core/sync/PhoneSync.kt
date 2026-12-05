package dev.sabti.againandagain.core.sync

import dev.sabti.againandagain.core.storage.CardRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Coordinates the phone's pairing and exchanges. Network calls never hold a database transaction.
 * Local changes made during a request stay pending after the upload cursor captured before it (D-056).
 */
class PhoneSync(
    private val repository: CardRepository,
    private val settings: SyncSettings,
    private val transport: SyncTransport,
    private val clock: Clock,
) {
    private val lock = Mutex()
    private val _state = MutableStateFlow(PhoneSyncState())
    private var pairing: PhonePairing? = null
    private val manualRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Current status, including the last successful sync even while the computer is offline. */
    val state = _state.asStateFlow()

    /** Requests a manual exchange in the visible app's scope. With the app stopped, no request is started or queued. */
    fun requestSync() {
        manualRequests.tryEmit(Unit)
    }

    /**
     * Runs only in the visible app's lifecycle: on open, after three quiet seconds following a change,
     * and every minute. Cancelling the caller stops both collectors and any request in progress (D-052).
     */
    @OptIn(FlowPreview::class)
    suspend fun runWhileOpen(): Nothing = supervisorScope {
        restore()
        launch {
            repository.changes.drop(1).debounce(3.seconds).collect { syncNow() }
        }
        launch { manualRequests.collect { syncNow() } }
        launch {
            while (isActive) {
                syncNow()
                delay(1.minutes)
            }
        }
        awaitCancellation()
    }

    /** Restores the saved pairing without making a network request. */
    suspend fun restore() = lock.withLock {
        try {
            pairing = settings.phonePairing()
            _state.value = pairing?.toState(SyncPhase.READY) ?: PhoneSyncState()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            _state.value = _state.value.copy(phase = SyncPhase.STORAGE_UNAVAILABLE)
        }
    }

    /** Pairs using an address and the desktop's typed code, then performs the first exchange. */
    suspend fun pair(address: String, code: String): PhonePairingResult {
        val normalized = normalizeSyncAddress(address) ?: return PhonePairingResult.INVALID_ADDRESS
        val credential = code.trim().let { if (it.length == 8) it.uppercase() else it }
        val result = lock.withLock { pairAt(address = normalized, credential = credential, certificateSha256 = null) }
        if (result == PhonePairingResult.PAIRED) syncNow()
        return result
    }

    /** Tries each local address in a validated QR offer, without requiring network discovery. */
    suspend fun pairQr(text: String): PhonePairingResult {
        val offer =
            (PairingOffer.decode(text) as? SyncDecode.Valid<PairingOffer>)?.value
                ?: return PhonePairingResult.INVALID_QR
        for (address in offer.addresses) {
            val result = lock.withLock {
                pairAt(
                    address = address,
                    credential = offer.identity.secret,
                    certificateSha256 = offer.certificateSha256,
                    expectedDatabaseId = offer.identity.databaseId,
                )
            }
            if (result == PhonePairingResult.PAIRED) {
                syncNow()
                return result
            }
            if (result != PhonePairingResult.UNREACHABLE) return result
        }
        return PhonePairingResult.UNREACHABLE
    }

    /** Sends pending changes and receives the desktop's changes in one request. Safe to retry after interruption. */
    suspend fun syncNow() = lock.withLock {
        try {
            val peer = pairing ?: settings.phonePairing()?.also { pairing = it } ?: return@withLock
            _state.value = peer.toState(SyncPhase.SYNCING)
            val upload = repository.changesSince(peer.sentThrough)
            when (
                val result = transport.exchange(
                    peer.address,
                    peer.identity.secret,
                    peer.certificateSha256,
                    SyncRequest(peer.identity.databaseId, peer.receivedThrough, upload.changes),
                )
            ) {
                is SyncNetworkResult.Success -> {
                    val reply = result.value
                    if (reply.databaseId != peer.identity.databaseId || reply.through < peer.receivedThrough) {
                        _state.value = peer.toState(SyncPhase.PAIR_AGAIN)
                        return@withLock
                    }
                    repository.exchange(reply.changes)
                    val saved = peer.copy(
                        sentThrough = upload.through,
                        receivedThrough = reply.through,
                        lastSyncedAtMillis = clock.now().toEpochMilliseconds(),
                    )
                    settings.savePhonePairing(saved)
                    pairing = saved
                    _state.value = saved.toState(SyncPhase.READY)
                }

                SyncNetworkResult.Unreachable -> _state.value = peer.toState(SyncPhase.UNREACHABLE)

                SyncNetworkResult.Unauthorized -> _state.value = peer.toState(SyncPhase.PAIR_AGAIN)

                SyncNetworkResult.Invalid -> _state.value = peer.toState(SyncPhase.INVALID_PROTOCOL)

                SyncNetworkResult.TooLarge -> _state.value = peer.toState(SyncPhase.TOO_LARGE)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            _state.value = _state.value.copy(phase = SyncPhase.STORAGE_UNAVAILABLE)
        }
    }

    private suspend fun pairAt(
        address: String,
        credential: String,
        certificateSha256: String?,
        expectedDatabaseId: String? = null,
    ): PhonePairingResult {
        return try {
            when (val result = transport.pair(address, credential, certificateSha256)) {
                is SyncNetworkResult.Success -> {
                    val computer = result.value
                    if (expectedDatabaseId != null && computer.identity.databaseId != expectedDatabaseId) {
                        return PhonePairingResult.CODE_NOT_ACCEPTED
                    }
                    val address = normalizeSyncAddress(address) ?: return PhonePairingResult.INVALID_ADDRESS
                    val peer = PhonePairing(address, computer.identity, computer.certificateSha256)
                    settings.savePhonePairing(peer)
                    pairing = peer
                    _state.value = peer.toState(SyncPhase.READY)
                    PhonePairingResult.PAIRED
                }

                SyncNetworkResult.Unreachable -> PhonePairingResult.UNREACHABLE

                SyncNetworkResult.Unauthorized, SyncNetworkResult.Invalid, SyncNetworkResult.TooLarge ->
                    PhonePairingResult.CODE_NOT_ACCEPTED
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            PhonePairingResult.STORAGE_UNAVAILABLE
        }
    }
}

private fun PhonePairing.toState(phase: SyncPhase): PhoneSyncState = PhoneSyncState(
    phase,
    address,
    lastSyncedAtMillis?.let(Instant::fromEpochMilliseconds),
)
