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
            try {
                val res = repository.api.scheduleFollowUp(followUp)
                if (res.success) {
                    repository.scheduleFollowUpOffline(followUp.copy(id = res.id, isSynced = true))
                    onDone?.invoke(true, res.message ?: "Follow-up scheduled successfully!")
                } else {
                    onDone?.invoke(false, res.message ?: "Failed to schedule follow-up")
                }
            } catch (e: Exception) {
                repository.scheduleFollowUpOffline(followUp.copy(isSynced = false))
                onDone?.invoke(true, "Follow-up saved offline (pending sync)")
            }
        }
    }

    fun completeFollowUp(id: Long, resultNotes: String, onDone: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            try {
                var synced = false
                try {
                    repository.api.completeFollowUp(id, resultNotes)
                    synced = true
                } catch (ignored: Exception) {}
                repository.completeFollowUpOffline(id, resultNotes, synced = synced)
                onDone?.invoke(true)
            } catch (e: Exception) {
                onDone?.invoke(false)
            }
        }
    }
}
