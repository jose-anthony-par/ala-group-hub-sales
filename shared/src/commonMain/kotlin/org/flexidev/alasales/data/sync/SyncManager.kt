package org.flexidev.alasales.data.sync

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.flexidev.alasales.data.local.AlaSalesRepository
import org.flexidev.alasales.data.remote.AlaSalesApi

sealed class SyncState {
    object Idle : SyncState()
    object Syncing : SyncState()
    data class Success(val message: String) : SyncState()
    data class Error(val error: String) : SyncState()
}

class SyncManager(
    private val api: AlaSalesApi,
    private val repository: AlaSalesRepository
) {
    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    @NativeCoroutinesState
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    @NativeCoroutines
    suspend fun performFullSync() {
        _syncState.value = SyncState.Syncing
        try {
            val session = repository.currentSession.value
            val branchId = session?.user?.branchId
            val salespersonId = session?.user?.salespersonId

            // 1. Push pending offline mutations
            val pending = repository.outbox.value
            if (pending.isNotEmpty()) {
                val pushResult = api.pushSync(pending)
                // In production, clear processed outbox items
            }

            // 2. Pull delta updates
            val pullResult = api.pullSync(
                since = repository.lastSyncTimestamp,
                branchId = branchId,
                salespersonId = salespersonId
            )

            // 3. Apply to local database
            repository.applyPullDelta(pullResult)

            _syncState.value = SyncState.Success("Sync completed successfully.")
        } catch (ex: Exception) {
            _syncState.value = SyncState.Error("Sync failed: " + (ex.message ?: "Network error"))
        }
    }
}
