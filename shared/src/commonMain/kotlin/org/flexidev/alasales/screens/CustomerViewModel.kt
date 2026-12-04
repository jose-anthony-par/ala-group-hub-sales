package org.flexidev.alasales.screens

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.rickclephas.kmp.observableviewmodel.launch
import org.flexidev.alasales.data.local.AlaSalesRepository
import org.flexidev.alasales.data.model.*

class CustomerViewModel(
    val repository: AlaSalesRepository
) : ViewModel() {

    @NativeCoroutinesState
    val customers: StateFlow<List<Customer>> = repository.customers
        .stateIn(viewModelScope, SharingStarted.Eagerly, repository.customers.value)

    @NativeCoroutinesState
    val catalogueMaster: StateFlow<List<VehicleCatalogueMaster>> = repository.catalogueMaster
        .stateIn(viewModelScope, SharingStarted.Eagerly, repository.catalogueMaster.value)

    private val _selectedCustomer = MutableStateFlow<Customer?>(viewModelScope, null)
    @NativeCoroutinesState
    val selectedCustomer: StateFlow<Customer?> = _selectedCustomer.asStateFlow()

    private val _customerVehicles = MutableStateFlow<List<Vehicle>>(viewModelScope, emptyList())
    @NativeCoroutinesState
    val customerVehicles: StateFlow<List<Vehicle>> = _customerVehicles.asStateFlow()

    private val _customerDocuments = MutableStateFlow<List<CustomerDocument>>(viewModelScope, emptyList())
    @NativeCoroutinesState
    val customerDocuments: StateFlow<List<CustomerDocument>> = _customerDocuments.asStateFlow()

    private val _isLoadingDetails = MutableStateFlow(viewModelScope, false)
    @NativeCoroutinesState
    val isLoadingDetails: StateFlow<Boolean> = _isLoadingDetails.asStateFlow()

    private val _searchQuery = MutableStateFlow(viewModelScope, "")
    @NativeCoroutinesState
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _salespersonDirectory = MutableStateFlow<List<SalespersonDirectoryItem>>(viewModelScope, emptyList())
    @NativeCoroutinesState
    val salespersonDirectory: StateFlow<List<SalespersonDirectoryItem>> = _salespersonDirectory.asStateFlow()

    private val _myHandlingRequests = MutableStateFlow<List<HandlingRequestItem>>(viewModelScope, emptyList())
    @NativeCoroutinesState
    val myHandlingRequests: StateFlow<List<HandlingRequestItem>> = _myHandlingRequests.asStateFlow()

    private val _duplicateConflict = MutableStateFlow<DuplicateCustomerConflict?>(viewModelScope, null)
    @NativeCoroutinesState
    val duplicateConflict: StateFlow<DuplicateCustomerConflict?> = _duplicateConflict.asStateFlow()

    init {
        loadCatalogueMaster()
    }

    fun clearDuplicateConflict() {
        _duplicateConflict.value = null
    }

    fun loadSalespersonDirectory() {
        viewModelScope.launch {
            try {
                _salespersonDirectory.value = repository.api.fetchSalespersonDirectory()
            } catch (_: Exception) {
                // Keep cached list if offline
            }
        }
    }

    fun loadMyHandlingRequests() {
        viewModelScope.launch {
            try {
                _myHandlingRequests.value = repository.api.fetchMyHandlingRequests()
            } catch (_: Exception) {
                // Keep cached list if offline
            }
        }
    }

    fun endorseCustomer(
        customerId: Long,
        targetSalesperson: SalespersonDirectoryItem,
        notes: String?,
        onDone: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val res = repository.api.endorseCustomer(customerId, targetSalesperson.id, notes)
                if (res.success) {
                    repository.markCustomerHandedOverLocally(customerId, targetSalesperson.fullName)
                    _selectedCustomer.value?.let { current ->
                        if (current.id == customerId) {
                            val updated = current.copy(
                                accessLevel = "HISTORICAL_READ_ONLY",
                                ownerName = targetSalesperson.fullName,
                                handedOverToName = targetSalesperson.fullName
                            )
                            _selectedCustomer.value = updated
                            loadCustomerDetails(updated)
                        }
                    }
                    onDone(true, res.message ?: "Customer endorsed to ${targetSalesperson.fullName}.")
                } else {
                    onDone(false, res.error ?: "Failed to endorse customer.")
                }
            } catch (e: Exception) {
                onDone(false, e.message ?: "Network error while endorsing customer.")
            }
        }
    }

    fun submitHandlingRequest(
        customerId: Long,
        reason: String,
        matchedPhone: String?,
        onDone: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val res = repository.api.submitHandlingRequest(customerId, reason, matchedPhone)
                if (res.success) {
                    _duplicateConflict.value = null
                    loadMyHandlingRequests()
                    onDone(true, res.message ?: "Handling request submitted for admin approval.")
                } else {
                    onDone(false, res.error ?: "Failed to submit handling request.")
                }
            } catch (e: Exception) {
                onDone(false, e.message ?: "Network error while submitting request.")
            }
        }
    }

    fun loadCatalogueMaster() {
        viewModelScope.launch {
            try {
                val res = repository.api.fetchCatalogueMaster(null)
                if (res.success && res.catalogue.isNotEmpty()) {
                    repository.setCatalogueMaster(res.catalogue)
                }
            } catch (_: Exception) {
                // Keep local cache if offline
            }
        }
    }

    fun onSearchChange(query: String) {
        _searchQuery.value = query
    }

    fun selectCustomer(customer: Customer) {
        _selectedCustomer.value = customer
        loadCustomerDetails(customer)
        if (catalogueMaster.value.isEmpty()) {
            loadCatalogueMaster()
        }
    }

    fun clearSelectedCustomer() {
        _selectedCustomer.value = null
        _customerVehicles.value = emptyList()
        _customerDocuments.value = emptyList()
    }

    fun loadCustomerDetails(customer: Customer) {
        val cid = customer.id ?: return
        viewModelScope.launch {
            _isLoadingDetails.value = true
            try {
                // Fetch vehicles
                val vList = try {
                    repository.api.getCustomerVehicles(cid)
                } catch (_: Exception) {
                    emptyList()
                }
                _customerVehicles.value = vList

                // Fetch documents
                val dList = try {
                    repository.api.getCustomerDocuments(cid)
                } catch (_: Exception) {
                    emptyList()
                }
                _customerDocuments.value = dList
            } finally {
                _isLoadingDetails.value = false
            }
        }
    }

    suspend fun ensureCustomerSavedSync(customer: Customer): Customer {
        if (customer.id != null && customer.id > 0) {
            return customer
        }
        return try {
            val res = repository.api.createCustomer(customer)
            if (res.success && res.id != null) {
                val saved = customer.copy(
                    id = res.id,
                    idCode = res.idCode ?: customer.idCode,
                    isSynced = true
                )
                repository.updateCustomerOffline(saved)
                if (_selectedCustomer.value?.localTempId == customer.localTempId ||
                    _selectedCustomer.value?.fullName == customer.fullName) {
                    _selectedCustomer.value = saved
                }
                saved
            } else {
                customer
            }
        } catch (_: Exception) {
            customer
        }
    }

    fun saveCustomer(
        customer: Customer,
        onConflict: ((DuplicateCustomerConflict) -> Unit)? = null,
        onDone: ((Customer) -> Unit)? = null
    ) {
        viewModelScope.launch {
            if (customer.id != null && customer.id > 0) {
                repository.updateCustomerOffline(customer)
                onDone?.invoke(customer)
            } else {
                // Fast local duplicate check against own active cache
                val localDup = repository.findLocalDuplicateByPhone(customer.contactNumber)
                if (localDup != null && localDup.id != null) {
                    val conflict = DuplicateCustomerConflict(
                        existingCustomerId = localDup.id,
                        matchedPhone = customer.contactNumber,
                        message = if (localDup.isReadOnlyHistorical) {
                            "This customer (${localDup.fullName}) was previously handed over to another salesperson. You can file a Request for Handling for admin approval."
                        } else {
                            "You already have a customer with this phone number in your universe (${localDup.fullName})."
                        },
                        canRequestHandling = localDup.isReadOnlyHistorical
                    )
                    _duplicateConflict.value = conflict
                    onConflict?.invoke(conflict)
                    return@launch
                }

                try {
                    val res = repository.api.createCustomer(customer)
                    if (res.code == "DUPLICATE_CUSTOMER_OWNED" || res.code == "DUPLICATE_IN_OWN_UNIVERSE") {
                        val conflict = DuplicateCustomerConflict(
                            existingCustomerId = res.existingCustomerId ?: 0L,
                            matchedPhone = res.matchedPhone ?: customer.contactNumber,
                            message = res.error ?: "This customer is already handled by another salesperson.",
                            canRequestHandling = res.canRequestHandling
                        )
                        _duplicateConflict.value = conflict
                        onConflict?.invoke(conflict)
                        return@launch
                    }
                    if (res.success && res.id != null) {
                        val saved = customer.copy(
                            id = res.id,
                            idCode = res.idCode ?: customer.idCode,
                            accessLevel = res.accessLevel ?: "ACTIVE_OWNER",
                            isSynced = true
                        )
                        repository.addCustomerOffline(saved)
                        if (_selectedCustomer.value?.localTempId == customer.localTempId ||
                            _selectedCustomer.value?.fullName == customer.fullName) {
                            _selectedCustomer.value = saved
                        }
                        onDone?.invoke(saved)
                        return@launch
                    }
                } catch (_: Exception) {
                    // Fall back to offline local save only on network failure
                }
                val localSaved = repository.addCustomerOffline(customer)
                onDone?.invoke(localSaved)
            }
        }
    }

    fun recordSale(request: VehicleSaleRequest, onDone: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            try {
                val res = repository.api.recordVehicleSale(request)
                if (res.success) {
                    _selectedCustomer.value?.let { current ->
                        val updated = current.copy(
                            pipelineStage = "SALES_FINAL",
                            approvalStatus = "APPROVED"
                        )
                        _selectedCustomer.value = updated
                        repository.updateCustomerOffline(updated)
                        loadCustomerDetails(updated)
                    }
                    onDone(true, res.message ?: "Sale recorded successfully!")
                } else {
                    onDone(false, res.message ?: "Failed to record sale")
                }
            } catch (e: Exception) {
                onDone(false, e.message ?: "Error connecting to server")
            }
        }
    }

    fun updatePipeline(
        customerId: Long,
        pipelineStage: String? = null,
        approvalStatus: String? = null,
        approvalNotes: String? = null,
        interestedVehicle: String? = null,
        financingBank: String? = null,
        contactSource: String? = null,
        onDone: ((Boolean, String?) -> Unit)? = null
    ) {
        viewModelScope.launch {
            try {
                val res = repository.api.updateCustomerPipeline(
                    customerId, pipelineStage, approvalStatus, approvalNotes, interestedVehicle, financingBank, contactSource
                )
                if (res.success) {
                    _selectedCustomer.value?.let { current ->
                        val updated = current.copy(
                            pipelineStage = res.pipelineStage ?: pipelineStage ?: current.pipelineStage,
                            approvalStatus = res.approvalStatus ?: approvalStatus ?: current.approvalStatus,
                            interestedVehicle = interestedVehicle ?: current.interestedVehicle,
                            financingBank = financingBank ?: current.financingBank,
                            contactSource = contactSource ?: current.contactSource,
                            approvalNotes = if (approvalNotes != null) ((current.approvalNotes?.let { "$it\n$approvalNotes" }) ?: approvalNotes) else current.approvalNotes
                        )
                        _selectedCustomer.value = updated
                        repository.updateCustomerOffline(updated)
                    }
                    onDone?.invoke(true, res.message ?: "Pipeline stage updated!")
                } else {
                    onDone?.invoke(false, res.message ?: "Failed to update pipeline")
                }
            } catch (e: IllegalStateException) {
                onDone?.invoke(false, e.message ?: "Server rejected pipeline update")
            } catch (_: Exception) {
                _selectedCustomer.value?.let { current ->
                    val updated = current.copy(
                        pipelineStage = pipelineStage ?: current.pipelineStage,
                        approvalStatus = approvalStatus ?: current.approvalStatus,
                        interestedVehicle = interestedVehicle ?: current.interestedVehicle,
                        financingBank = financingBank ?: current.financingBank,
                        contactSource = contactSource ?: current.contactSource,
                        approvalNotes = if (approvalNotes != null) ((current.approvalNotes?.let { "$it\n$approvalNotes" }) ?: approvalNotes) else current.approvalNotes,
                        isSynced = false
                    )
                    _selectedCustomer.value = updated
                    repository.updateCustomerOffline(updated)
                }
                onDone?.invoke(true, "Pipeline updated locally (offline)")
            }
        }
    }

    fun updatePipelineForCustomer(
        customer: Customer,
        pipelineStage: String? = null,
        approvalStatus: String? = null,
        approvalNotes: String? = null,
        interestedVehicle: String? = null,
        financingBank: String? = null,
        contactSource: String? = null,
        onDone: ((Boolean, String?) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val validCust = ensureCustomerSavedSync(customer)
            val cid = validCust.id
            if (cid != null && cid > 0) {
                updatePipeline(cid, pipelineStage, approvalStatus, approvalNotes, interestedVehicle, financingBank, contactSource, onDone)
            } else {
                val updated = validCust.copy(
                    pipelineStage = pipelineStage ?: validCust.pipelineStage,
                    approvalStatus = approvalStatus ?: validCust.approvalStatus,
                    interestedVehicle = interestedVehicle ?: validCust.interestedVehicle,
                    financingBank = financingBank ?: validCust.financingBank,
                    contactSource = contactSource ?: validCust.contactSource,
                    approvalNotes = if (approvalNotes != null) ((validCust.approvalNotes?.let { "$it\n$approvalNotes" }) ?: approvalNotes) else validCust.approvalNotes,
                    isSynced = false
                )
                _selectedCustomer.value = updated
                repository.updateCustomerOffline(updated)
                onDone?.invoke(true, "Pipeline stage updated locally")
            }
        }
    }

    fun reviewApplication(
        customerId: Long,
        approvalStatus: String,
        notes: String?,
        onDone: ((Boolean, String?) -> Unit)? = null
    ) {
        viewModelScope.launch {
            try {
                val ok = repository.api.reviewCustomerApplication(customerId, approvalStatus, notes)
                if (ok) {
                    _selectedCustomer.value?.let { current ->
                        val nextStage = if (approvalStatus == "APPROVED") "OFFICE_REVIEW" else current.pipelineStage
                        val updated = current.copy(
                            pipelineStage = nextStage,
                            approvalStatus = approvalStatus,
                            approvalNotes = (current.approvalNotes?.let { "$it\n[Office Review - $approvalStatus]: ${notes ?: ""}" }) ?: "[Office Review - $approvalStatus]: ${notes ?: ""}"
                        )
                        _selectedCustomer.value = updated
                        repository.updateCustomerOffline(updated)
                    }
                    onDone?.invoke(true, "Review submitted: $approvalStatus")
                } else {
                    onDone?.invoke(false, "Failed to submit review")
                }
            } catch (e: IllegalStateException) {
                onDone?.invoke(false, e.message ?: "Server rejected review")
            } catch (_: Exception) {
                _selectedCustomer.value?.let { current ->
                    val updated = current.copy(
                        approvalStatus = approvalStatus,
                        approvalNotes = (current.approvalNotes?.let { "$it\n[Office Review - $approvalStatus]: ${notes ?: ""}" }) ?: "[Office Review - $approvalStatus]: ${notes ?: ""}",
                        isSynced = false
                    )
                    _selectedCustomer.value = updated
                    repository.updateCustomerOffline(updated)
                }
                onDone?.invoke(true, "Review saved locally (offline)")
            }
        }
    }

    fun updateInsurance(
        vehicleId: Long,
        insurance: String,
        insuranceDate: String?,
        insuranceExpiry: String?,
        onDone: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val ok = repository.api.updateVehicleInsurance(vehicleId, insurance, insuranceDate, insuranceExpiry)
                if (ok) {
                    selectedCustomer.value?.let { loadCustomerDetails(it) }
                    onDone(true, "Insurance details updated!")
                } else {
                    onDone(false, "Failed to update insurance.")
                }
            } catch (e: Exception) {
                onDone(false, e.message ?: "Error connecting to server")
            }
        }
    }

    fun uploadDocument(
        customerId: Long,
        vehicleId: Long?,
        docType: String,
        fileName: String,
        fileBytes: ByteArray,
        onDone: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val ok = repository.api.uploadDocument(customerId, vehicleId, docType, fileName, fileBytes)
                if (ok) {
                    selectedCustomer.value?.let { loadCustomerDetails(it) }
                    onDone(true, "Document uploaded successfully!")
                } else {
                    onDone(false, "Failed to upload document.")
                }
            } catch (e: Exception) {
                onDone(false, e.message ?: "Error uploading document")
            }
        }
    }

    fun uploadDocumentForCustomer(
        customer: Customer,
        vehicleId: Long?,
        docType: String,
        fileName: String,
        fileBytes: ByteArray,
        onDone: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            val validCust = ensureCustomerSavedSync(customer)
            val cid = validCust.id
            if (cid == null || cid <= 0) {
                onDone(false, "Please connect to the network to register this lead before uploading documents.")
                return@launch
            }
            try {
                val ok = repository.api.uploadDocument(cid, vehicleId, docType, fileName, fileBytes)
                if (ok) {
                    loadCustomerDetails(validCust)
                    onDone(true, "Document uploaded successfully!")
                } else {
                    onDone(false, "Failed to upload document.")
                }
            } catch (e: Exception) {
                onDone(false, e.message ?: "Error uploading document")
            }
        }
    }

    fun scheduleFollowUp(
        customerId: Long,
        scheduledDate: String,
        followUpType: String,
        notes: String?,
        onDone: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            if (customerId <= 0L) {
                onDone(false, "Please select an active client before scheduling a follow-up.")
                return@launch
            }
            val fu = SalesFollowUp(
                customerId = customerId,
                customerName = selectedCustomer.value?.fullName,
                scheduledDate = scheduledDate,
                followUpType = followUpType,
                notes = notes
            )
            try {
                val res = repository.api.scheduleFollowUp(fu)
                if (res.success) {
                    repository.scheduleFollowUpOffline(
                        fu.copy(
                            id = res.id,
                            scheduledDate = res.scheduledDate ?: fu.scheduledDate,
                            isSynced = true
                        )
                    )
                    onDone(true, res.message ?: "Follow-up scheduled successfully!")
                } else {
                    onDone(false, res.error ?: res.message ?: "Failed to schedule follow-up")
                }
            } catch (e: IllegalStateException) {
                onDone(false, e.message ?: "Server rejected follow-up schedule")
            } catch (_: Exception) {
                repository.scheduleFollowUpOffline(fu.copy(isSynced = false))
                onDone(true, "Follow-up saved offline (pending sync)")
            }
        }
    }

    fun scheduleFollowUpForCustomer(
        customer: Customer,
        scheduledDate: String,
        followUpType: String,
        notes: String?,
        onDone: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            val validCust = ensureCustomerSavedSync(customer)
            val fu = SalesFollowUp(
                customerId = validCust.id ?: 0L,
                customerLocalTempId = if (validCust.id == null) validCust.localTempId else null,
                customerName = validCust.fullName,
                scheduledDate = scheduledDate,
                followUpType = followUpType,
                notes = notes
            )
            try {
                if (validCust.id != null && validCust.id > 0) {
                    val res = repository.api.scheduleFollowUp(fu)
                    if (res.success) {
                        repository.scheduleFollowUpOffline(
                            fu.copy(
                                id = res.id,
                                scheduledDate = res.scheduledDate ?: fu.scheduledDate,
                                isSynced = true
                            )
                        )
                        onDone(true, res.message ?: "Follow-up scheduled successfully!")
                    } else {
                        onDone(false, res.error ?: res.message ?: "Failed to schedule follow-up")
                    }
                    return@launch
                }
                repository.scheduleFollowUpOffline(fu.copy(isSynced = false))
                onDone(true, "Follow-up saved offline (pending sync)")
            } catch (e: IllegalStateException) {
                onDone(false, e.message ?: "Server rejected follow-up schedule")
            } catch (_: Exception) {
                repository.scheduleFollowUpOffline(fu.copy(isSynced = false))
                onDone(true, "Follow-up saved offline (pending sync)")
            }
        }
    }
}
