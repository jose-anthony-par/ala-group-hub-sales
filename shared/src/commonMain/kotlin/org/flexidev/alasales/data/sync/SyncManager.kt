package org.flexidev.alasales.data.sync

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.flexidev.alasales.data.local.AlaSalesRepository
import org.flexidev.alasales.data.model.OutboxMutation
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

    @NativeCoroutinesState
    val outbox: StateFlow<List<OutboxMutation>> = repository.outbox

    private var isSyncInProgress = false

    fun resetState() {
        _syncState.value = SyncState.Idle
    }

    private suspend fun <T> withTokenRefresh(block: suspend () -> T): T {
        return try {
            block()
        } catch (ex: Exception) {
            val msg = ex.message.orEmpty()
            val isUnauthorized = msg.contains("401") || msg.contains("Unauthorized", ignoreCase = true)
            val session = repository.currentSession.value
            if (isUnauthorized && session != null && session.refreshToken.isNotBlank()) {
                val refreshed = api.refreshToken(session.refreshToken, session.user.id)
                repository.setSession(refreshed)
                block()
            } else {
                throw ex
            }
        }
    }

    @NativeCoroutines
    suspend fun performFullSync() {
        if (isSyncInProgress) return
        val session = repository.currentSession.value
        if (session == null) {
            _syncState.value = SyncState.Error("Sync failed: Please sign in first.")
            return
        }

        // Ensure authToken is populated on the API client
        if (api.authToken.isNullOrBlank()) {
            api.authToken = session.accessToken
        }

        isSyncInProgress = true
        _syncState.value = SyncState.Syncing
        try {
            val branchId = session.user.branchId?.takeIf { it > 0L }
            val salespersonId = session.user.salespersonId?.takeIf { it > 0L }

            // 1. Push pending offline mutations (do not block pullSync if push fails)
            var pushError: String? = null
            val pending = repository.outbox.value
            if (pending.isNotEmpty()) {
                try {
                    val pushResult = withTokenRefresh { api.pushSync(pending) }
                    if (pushResult.success) {
                        repository.markOutboxProcessed(pending, pushResult.idMappings)
                    } else {
                        pushError = pushResult.error ?: pushResult.message ?: "Could not push offline changes"
                    }
                } catch (ex: Exception) {
                    pushError = ex.message ?: "Could not push offline changes"
                }
            }

            // 2. Pull delta updates (force full pull if local cache is empty)
            val effectiveSince = if (repository.customers.value.isEmpty() && repository.followUps.value.isEmpty()) {
                null
            } else {
                repository.lastSyncTimestamp
            }
            val pullResult = withTokenRefresh {
                api.pullSync(
                    since = effectiveSince,
                    branchId = branchId,
                    salespersonId = salespersonId
                )
            }

            if (!pullResult.success) {
                val err = pullResult.error ?: pullResult.message ?: "Server rejected sync request"
                _syncState.value = SyncState.Error("Sync failed: $err")
                return
            }

            // 3. Apply pulled records & tombstones to local state
            repository.applyPullDelta(pullResult)

            // 4. Refresh showroom catalogue if delta pull omitted it
            if (pullResult.catalogueMaster.isEmpty()) {
                try {
                    val catRes = withTokenRefresh { api.fetchCatalogueMaster(null) }
                    if (catRes.success && catRes.catalogue.isNotEmpty()) {
                        repository.setCatalogueMaster(catRes.catalogue)
                    }
                } catch (_: Exception) {
                    // Preserve cached showroom catalogue
                }
            }

            if (pushError != null) {
                _syncState.value = SyncState.Error("Pulled updates, but offline push failed: $pushError")
            } else {
                val clientCount = repository.customers.value.size
                val fuCount = repository.followUps.value.size
                _syncState.value = SyncState.Success("Synced $clientCount clients, $fuCount follow-ups.")
            }
        } catch (ex: Exception) {
            _syncState.value = SyncState.Error("Sync failed: " + (ex.message ?: "Network error"))
        } finally {
            isSyncInProgress = false
        }
    }
}
