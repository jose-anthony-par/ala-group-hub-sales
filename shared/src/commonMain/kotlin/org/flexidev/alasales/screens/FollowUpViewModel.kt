package org.flexidev.alasales.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.flexidev.alasales.data.local.AlaSalesRepository
import org.flexidev.alasales.data.model.Customer
import org.flexidev.alasales.data.model.SalesFollowUp

class FollowUpViewModel(
    val repository: AlaSalesRepository
) : ViewModel() {

    val followUps: StateFlow<List<SalesFollowUp>> = repository.followUps
    val customers: StateFlow<List<Customer>> = repository.customers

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
                try {
                    repository.api.completeFollowUp(id, resultNotes)
                } catch (ignored: Exception) {}
                repository.completeFollowUpOffline(id, resultNotes)
                onDone?.invoke(true)
            } catch (e: Exception) {
                onDone?.invoke(false)
            }
        }
    }
}
