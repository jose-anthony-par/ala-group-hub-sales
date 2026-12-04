package org.flexidev.alasales.screens

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import com.rickclephas.kmp.observableviewmodel.launch
import org.flexidev.alasales.data.local.AlaSalesRepository
import org.flexidev.alasales.data.model.Customer
import org.flexidev.alasales.data.model.SalesFollowUp

class FollowUpViewModel(
    val repository: AlaSalesRepository
) : ViewModel() {

    @NativeCoroutinesState
    val followUps: StateFlow<List<SalesFollowUp>> = repository.followUps
        .stateIn(viewModelScope, SharingStarted.Eagerly, repository.followUps.value)

    @NativeCoroutinesState
    val customers: StateFlow<List<Customer>> = repository.customers
        .stateIn(viewModelScope, SharingStarted.Eagerly, repository.customers.value)

    fun scheduleFollowUp(followUp: SalesFollowUp, onDone: ((Boolean, String?) -> Unit)? = null) {
        viewModelScope.launch {
            if (followUp.customerId <= 0L && followUp.customerLocalTempId.isNullOrBlank()) {
                onDone?.invoke(false, "Please select an active client before scheduling a follow-up.")
                return@launch
            }
            if (followUp.customerId <= 0L) {
                repository.scheduleFollowUpOffline(followUp.copy(isSynced = false))
                onDone?.invoke(true, "Follow-up saved offline (pending client sync)")
                return@launch
            }
            try {
                val res = repository.api.scheduleFollowUp(followUp)
                if (res.success) {
                    repository.scheduleFollowUpOffline(
                        followUp.copy(
                            id = res.id,
                            scheduledDate = res.scheduledDate ?: followUp.scheduledDate,
                            isSynced = true
                        )
                    )
                    onDone?.invoke(true, res.message ?: "Follow-up scheduled successfully!")
                } else {
                    onDone?.invoke(false, res.error ?: res.message ?: "Failed to schedule follow-up")
                }
            } catch (e: IllegalStateException) {
                // Server rejected the request (e.g., 403 read-only/handed over or 400 validation)
                onDone?.invoke(false, e.message ?: "Server rejected follow-up schedule")
            } catch (_: Exception) {
                repository.scheduleFollowUpOffline(followUp.copy(isSynced = false))
                onDone?.invoke(true, "Follow-up saved offline (pending sync)")
            }
        }
    }

    fun completeFollowUp(id: Long, resultNotes: String, onDone: ((Boolean) -> Unit)? = null) {
        completeFollowUpWithStatus(id, resultNotes) { ok, _ -> onDone?.invoke(ok) }
    }

    fun completeFollowUpWithStatus(id: Long, resultNotes: String, onDone: ((Boolean, String?) -> Unit)? = null) {
        viewModelScope.launch {
            try {
                repository.api.completeFollowUp(id, resultNotes)
                repository.completeFollowUpOffline(id, resultNotes, synced = true)
                onDone?.invoke(true, "Follow-up marked as completed!")
            } catch (e: IllegalStateException) {
                onDone?.invoke(false, e.message ?: "Server rejected follow-up completion")
            } catch (_: Exception) {
                repository.completeFollowUpOffline(id, resultNotes, synced = false)
                onDone?.invoke(true, "Completed offline (pending sync)")
            }
        }
    }
}
