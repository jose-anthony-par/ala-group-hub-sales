package org.flexidev.alasales.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.flexidev.alasales.data.local.AlaSalesRepository
import org.flexidev.alasales.data.model.Vehicle
import org.flexidev.alasales.data.model.VehicleCatalogueMaster
import org.flexidev.alasales.data.remote.AlaSalesApi

data class LoanCalculation(
    val srp: Double,
    val downPaymentPercent: Double,
    val downPaymentAmount: Double,
    val amountFinanced: Double,
    val termMonths: Int,
    val monthlyAmortization: Double
)

class CatalogueViewModel(
    private val repository: AlaSalesRepository,
    private val api: AlaSalesApi
) : ViewModel() {

    val vehicles: StateFlow<List<Vehicle>> = repository.vehicles
    val catalogueMaster: StateFlow<List<VehicleCatalogueMaster>> = repository.catalogueMaster

    private val _selectedMake = MutableStateFlow<String?>(null)
    val selectedMake: StateFlow<String?> = _selectedMake.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        loadCatalogue()
    }

    fun loadCatalogue(make: String? = null) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val res = api.fetchCatalogueMaster(make)
                if (res.success && res.catalogue.isNotEmpty()) {
                    repository.setCatalogueMaster(res.catalogue)
                }
            } catch (e: Exception) {
                // If offline, repository.catalogueMaster preserves local cache
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun selectMake(make: String?) {
        _selectedMake.value = make
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun getApiBaseUrl(): String {
        return api.baseUrl
    }

    // Auto loan calculator for field sales consultation
    fun calculateLoan(srp: Double, downPaymentPercent: Double, termMonths: Int, annualInterestRate: Double = 0.09): LoanCalculation {
        val dpAmount = srp * (downPaymentPercent / 100.0)
        val principal = srp - dpAmount
        val totalInterest = principal * (annualInterestRate * (termMonths / 12.0))
        val totalAmount = principal + totalInterest
        val monthly = totalAmount / termMonths

        return LoanCalculation(
            srp = srp,
            downPaymentPercent = downPaymentPercent,
            downPaymentAmount = dpAmount,
            amountFinanced = principal,
            termMonths = termMonths,
            monthlyAmortization = monthly
        )
    }
}
