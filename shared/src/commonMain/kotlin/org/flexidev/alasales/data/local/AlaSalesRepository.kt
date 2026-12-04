package org.flexidev.alasales.data.local

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import org.flexidev.alasales.data.model.*
import org.flexidev.alasales.data.remote.AlaSalesApi
import kotlin.random.Random

class AlaSalesRepository(
    val api: AlaSalesApi
) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    private val _customers = MutableStateFlow<List<Customer>>(emptyList())
    val customers: StateFlow<List<Customer>> = _customers.asStateFlow()

    private val _vehicles = MutableStateFlow<List<Vehicle>>(emptyList())
    val vehicles: StateFlow<List<Vehicle>> = _vehicles.asStateFlow()

    private val _catalogueMaster = MutableStateFlow<List<VehicleCatalogueMaster>>(DEFAULT_SHOWROOM_CATALOGUE)
    val catalogueMaster: StateFlow<List<VehicleCatalogueMaster>> = _catalogueMaster.asStateFlow()

    private val _followUps = MutableStateFlow<List<SalesFollowUp>>(emptyList())
    val followUps: StateFlow<List<SalesFollowUp>> = _followUps.asStateFlow()

    private val _outbox = MutableStateFlow<List<OutboxMutation>>(emptyList())
    val outbox: StateFlow<List<OutboxMutation>> = _outbox.asStateFlow()

    private val _currentSession = MutableStateFlow<AuthSession?>(null)
    val currentSession: StateFlow<AuthSession?> = _currentSession.asStateFlow()

    var lastSyncTimestamp: String? = null

    fun setSession(session: AuthSession?) {
        val previousUserId = _currentSession.value?.user?.id
        _currentSession.value = session
        api.authToken = session?.accessToken
        if (session == null || (previousUserId != null && previousUserId != session.user.id)) {
            lastSyncTimestamp = null
            _customers.value = emptyList()
            _vehicles.value = emptyList()
            _followUps.value = emptyList()
            _outbox.value = emptyList()
        }
    }

    // =========================================================================
    // Phone Normalization & Local Universe Helpers
    // =========================================================================
    fun normalizePhone(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        var digits = raw.filter { it.isDigit() }
        if (digits.length < 7) return null
        if (digits.startsWith("63") && digits.length >= 11) {
            digits = digits.substring(2)
        } else if (digits.startsWith("0") && digits.length == 11) {
            digits = digits.substring(1)
        }
        return if (digits.length > 20) digits.substring(0, 20) else digits
    }

    fun findLocalDuplicateByPhone(rawPhone: String?, excludeId: Long? = null): Customer? {
        val norm = normalizePhone(rawPhone) ?: return null
        return _customers.value.firstOrNull { c ->
            (excludeId == null || c.id != excludeId) && normalizePhone(c.contactNumber) == norm
        }
    }

    fun markCustomerHandedOverLocally(customerId: Long, targetName: String) {
        _customers.value = _customers.value.map { c ->
            if (c.id == customerId) {
                c.copy(
                    accessLevel = "HISTORICAL_READ_ONLY",
                    ownerName = targetName,
                    handedOverToName = targetName,
                    isSynced = true
                )
            } else c
        }
        // Stop active reminders on local pending follow-ups for this customer
        _followUps.value = _followUps.value.map { f ->
            if (f.customerId == customerId && f.status.equals("PENDING", ignoreCase = true)) {
                f.copy(status = "HANDED_OVER")
            } else f
        }
    }

    // =========================================================================
    // Customer Offline-First Operations
    // =========================================================================
    fun addCustomerOffline(customer: Customer): Customer {
        val user = _currentSession.value?.user
        val stamped = customer.copy(
            createdByUserId = customer.createdByUserId ?: user?.id,
            ownerUserId = customer.ownerUserId ?: user?.id,
            ownerSalespersonId = customer.ownerSalespersonId ?: user?.salespersonId,
            branchId = customer.branchId ?: user?.branchId,
            accessLevel = customer.accessLevel.ifBlank { "ACTIVE_OWNER" }
        )
        if (stamped.isSynced && stamped.id != null) {
            val filtered = _customers.value.filterNot {
                it.id == stamped.id || (stamped.localTempId != null && it.localTempId == stamped.localTempId)
            }
            _customers.value = listOf(stamped) + filtered
            return stamped
        }

        val tempId = stamped.localTempId ?: ("TEMP-CUST-" + Random.nextLong(100000, 999999))
        val localCustomer = stamped.copy(
            localTempId = tempId,
            isSynced = false
        )
        _customers.value = listOf(localCustomer) + _customers.value

        val mutation = OutboxMutation(
            tempId = tempId,
            entity = "CUSTOMER",
            action = "CREATE",
            payload = json.encodeToJsonElement(localCustomer).jsonObject,
            createdAt = 0
        )
        _outbox.value = _outbox.value + mutation
        return localCustomer
    }

    fun updateCustomerOffline(customer: Customer) {
        var matched = false
        val updatedList = _customers.value.map {
            val sameId = customer.id != null && it.id == customer.id
            val sameTemp = customer.localTempId != null && it.localTempId == customer.localTempId
            if (sameId || sameTemp) {
                matched = true
                customer
            } else it
        }
        _customers.value = if (matched) updatedList else listOf(customer) + updatedList

        if (!customer.isSynced) {
            val tempId = customer.localTempId ?: ("CUST-" + (customer.id ?: Random.nextLong(100000, 999999)))
            val mutation = OutboxMutation(
                tempId = tempId,
                entity = "CUSTOMER",
                action = if (customer.id != null) "UPDATE" else "CREATE",
                payload = json.encodeToJsonElement(customer).jsonObject,
                createdAt = 0
            )
            _outbox.value = _outbox.value.filterNot { it.tempId == tempId && it.entity == "CUSTOMER" } + mutation
        }
    }

    // =========================================================================
    // Follow-Up Offline-First Operations
    // =========================================================================
    fun scheduleFollowUpOffline(followUp: SalesFollowUp): SalesFollowUp {
        if (followUp.isSynced && followUp.id != null) {
            val filtered = _followUps.value.filterNot {
                it.id == followUp.id || (followUp.localTempId != null && it.localTempId == followUp.localTempId)
            }
            _followUps.value = listOf(followUp) + filtered
            return followUp
        }

        val tempId = followUp.localTempId ?: ("TEMP-FU-" + Random.nextLong(100000, 999999))
        val localFollowUp = followUp.copy(
            localTempId = tempId,
            isSynced = false
        )
        _followUps.value = listOf(localFollowUp) + _followUps.value

        val mutation = OutboxMutation(
            tempId = tempId,
            entity = "FOLLOW_UP",
            action = "CREATE",
            payload = json.encodeToJsonElement(localFollowUp).jsonObject,
            createdAt = 0
        )
        _outbox.value = _outbox.value + mutation
        return localFollowUp
    }

    fun completeFollowUpOffline(id: Long, resultNotes: String) {
        completeFollowUpOffline(id, resultNotes, synced = false)
    }

    fun completeFollowUpOffline(id: Long, resultNotes: String, synced: Boolean) {
        var updatedItem: SalesFollowUp? = null
        _followUps.value = _followUps.value.map {
            if (it.id == id) {
                val u = it.copy(status = "COMPLETED", resultNotes = resultNotes, isSynced = synced)
                updatedItem = u
                u
            } else it
        }
        val target = updatedItem
        if (!synced && target != null) {
            val tempId = target.localTempId ?: "FU-COMPLETE-$id"
            val mutation = OutboxMutation(
                tempId = tempId,
                entity = "FOLLOW_UP",
                action = "UPDATE",
                payload = json.encodeToJsonElement(target).jsonObject,
                createdAt = 0
            )
            _outbox.value = _outbox.value.filterNot { it.tempId == tempId && it.entity == "FOLLOW_UP" } + mutation
        }
    }

    fun markOutboxProcessed(processed: List<OutboxMutation>, idMappings: Map<String, Long>) {
        val processedTempIds = processed.map { it.tempId }.toSet()
        _outbox.value = _outbox.value.filterNot { it.tempId in processedTempIds }

        if (processedTempIds.isNotEmpty()) {
            _customers.value = _customers.value.map { c ->
                val mappedId = c.localTempId?.let { idMappings[it] }
                val key = c.localTempId ?: c.id?.let { "CUST-$it" }
                if (mappedId != null) {
                    c.copy(id = mappedId, isSynced = true)
                } else if (key != null && key in processedTempIds) {
                    c.copy(isSynced = true)
                } else c
            }

            _followUps.value = _followUps.value.map { f ->
                val mappedId = f.localTempId?.let { idMappings[it] }
                if (mappedId != null) {
                    f.copy(id = mappedId, isSynced = true)
                } else if (f.localTempId != null && f.localTempId in processedTempIds) {
                    f.copy(isSynced = true)
                } else f
            }
        }
    }

    // =========================================================================
    // Delta Sync Apply
    // =========================================================================
    fun applyPullDelta(response: SyncPullResponse) {
        response.serverTime?.takeIf { it.isNotBlank() }?.let {
            lastSyncTimestamp = it
        }

        val deletedCustomerIds = response.tombstones
            .filter { it.entity_type.equals("CUSTOMER", ignoreCase = true) }
            .map { it.entity_id }
            .toSet()
        val deletedVehicleIds = response.tombstones
            .filter { it.entity_type.equals("VEHICLE", ignoreCase = true) }
            .map { it.entity_id }
            .toSet()
        val deletedFollowUpIds = response.tombstones
            .filter { it.entity_type.equals("FOLLOW_UP", ignoreCase = true) }
            .map { it.entity_id }
            .toSet()

        // Upsert Customers while preserving unsynced local-only records (id == null)
        val localUnsyncedCustomers = _customers.value.filter { it.id == null }
        val customerMap = LinkedHashMap<Long, Customer>()
        for (existing in _customers.value) {
            val eid = existing.id
            if (eid != null && eid !in deletedCustomerIds) {
                customerMap[eid] = existing
            }
        }
        for (c in response.customers) {
            val cid = c.id
            if (cid != null && cid !in deletedCustomerIds) {
                customerMap[cid] = c.copy(isSynced = true)
            }
        }
        _customers.value = localUnsyncedCustomers + customerMap.values.toList()

        // Upsert Vehicles
        val localUnsyncedVehicles = _vehicles.value.filter { it.id == null }
        val vehicleMap = LinkedHashMap<Long, Vehicle>()
        for (existing in _vehicles.value) {
            val eid = existing.id
            if (eid != null && eid !in deletedVehicleIds) {
                vehicleMap[eid] = existing
            }
        }
        for (v in response.vehicles) {
            val vid = v.id
            if (vid != null && vid !in deletedVehicleIds) {
                vehicleMap[vid] = v.copy(isSynced = true)
            }
        }
        _vehicles.value = localUnsyncedVehicles + vehicleMap.values.toList()

        // Upsert FollowUps while preserving unsynced local-only records (id == null)
        val localUnsyncedFollowUps = _followUps.value.filter { it.id == null }
        val fuMap = LinkedHashMap<Long, SalesFollowUp>()
        for (existing in _followUps.value) {
            val eid = existing.id
            if (eid != null && eid !in deletedFollowUpIds) {
                fuMap[eid] = existing
            }
        }
        for (f in response.followUps) {
            val fid = f.id
            if (fid != null && fid !in deletedFollowUpIds) {
                fuMap[fid] = f.copy(isSynced = true)
            }
        }
        _followUps.value = localUnsyncedFollowUps + fuMap.values.toList()

        // Upsert Master Showroom Catalogue
        if (response.catalogueMaster.isNotEmpty()) {
            _catalogueMaster.value = response.catalogueMaster
        }
    }

    fun setCatalogueMaster(list: List<VehicleCatalogueMaster>) {
        if (list.isNotEmpty()) {
            _catalogueMaster.value = list
        }
    }

    companion object {
        val DEFAULT_SHOWROOM_CATALOGUE = listOf(
            // CHERY
            VehicleCatalogueMaster(id = 101L, make = "CHERY", model = "Tiggo 5X Pro", variant = "Comfort", bodyType = "SUV", srp = 940000.0, downpaymentPromo = 48000.0, monthlyAmortEstimate = 16800.0, transmission = "CVT", fuelType = "Gasoline", availableStockUnits = 5, promoTag = "Low Downpayment Promo"),
            VehicleCatalogueMaster(id = 102L, make = "CHERY", model = "Tiggo 7 Pro", variant = "Premium", bodyType = "SUV", srp = 1250000.0, downpaymentPromo = 68000.0, monthlyAmortEstimate = 22400.0, transmission = "CVT", fuelType = "Gasoline", availableStockUnits = 3, promoTag = "Free Insurance & LTO"),
            VehicleCatalogueMaster(id = 103L, make = "CHERY", model = "Tiggo 8 Pro", variant = "1.6T 7-Seater", bodyType = "SUV", srp = 1698000.0, downpaymentPromo = 98000.0, monthlyAmortEstimate = 29500.0, transmission = "7-DCT", fuelType = "Gasoline", availableStockUnits = 2, promoTag = "Executive Package"),
            
            // GAC
            VehicleCatalogueMaster(id = 201L, make = "GAC", model = "GS3 Emzoom", variant = "R-Style", bodyType = "Crossover", srp = 998000.0, downpaymentPromo = 58000.0, monthlyAmortEstimate = 17500.0, transmission = "7-WDCT", fuelType = "Gasoline", availableStockUnits = 4, promoTag = "Hot Hatch Styling"),
            VehicleCatalogueMaster(id = 202L, make = "GAC", model = "Empow", variant = "GE Sport", bodyType = "Sedan", srp = 1225000.0, downpaymentPromo = 65000.0, monthlyAmortEstimate = 21900.0, transmission = "7-WDCT", fuelType = "Gasoline", availableStockUnits = 3, promoTag = "Aggressive Fastback"),
            VehicleCatalogueMaster(id = 203L, make = "GAC", model = "Emkoo", variant = "GL Style", bodyType = "SUV", srp = 1498000.0, downpaymentPromo = 88000.0, monthlyAmortEstimate = 26800.0, transmission = "7-WDCT", fuelType = "Gasoline", availableStockUnits = 2, promoTag = "Sci-Fi Design"),
            
            // FOTON
            VehicleCatalogueMaster(id = 301L, make = "FOTON", model = "Thunder", variant = "4x2 AT Cummins", bodyType = "Pickup", srp = 1180000.0, downpaymentPromo = 60000.0, monthlyAmortEstimate = 21200.0, transmission = "8-AT", fuelType = "Diesel", availableStockUnits = 6, promoTag = "Heavy Duty Commercial"),
            VehicleCatalogueMaster(id = 302L, make = "FOTON", model = "Transvan", variant = "15-Seater HR", bodyType = "Van", srp = 1168000.0, downpaymentPromo = 55000.0, monthlyAmortEstimate = 20800.0, transmission = "5-MT", fuelType = "Diesel", availableStockUnits = 4, promoTag = "Fleet Special"),
            VehicleCatalogueMaster(id = 303L, make = "FOTON", model = "View Transvan", variant = "16-Seater", bodyType = "Van", srp = 1268000.0, downpaymentPromo = 70000.0, monthlyAmortEstimate = 22700.0, transmission = "5-MT", fuelType = "Diesel", availableStockUnits = 3, promoTag = "Passenger Shuttle"),

            // JETOUR
            VehicleCatalogueMaster(id = 401L, make = "JETOUR", model = "Dashing", variant = "1.5T AT", bodyType = "Crossover", srp = 1373000.0, downpaymentPromo = 75000.0, monthlyAmortEstimate = 24500.0, transmission = "6-DCT", fuelType = "Gasoline", availableStockUnits = 3, promoTag = "Modern Futuristic"),
            VehicleCatalogueMaster(id = 402L, make = "JETOUR", model = "X70 Plus", variant = "7-Seater Luxury", bodyType = "SUV", srp = 1499000.0, downpaymentPromo = 85000.0, monthlyAmortEstimate = 26900.0, transmission = "6-DCT", fuelType = "Gasoline", availableStockUnits = 2, promoTag = "Spacious Family SUV"),
            VehicleCatalogueMaster(id = 403L, make = "JETOUR", model = "Ice Cream EV", variant = "Pure Electric", bodyType = "Hatchback", srp = 699000.0, downpaymentPromo = 35000.0, monthlyAmortEstimate = 12500.0, transmission = "Single Speed", fuelType = "Electric", availableStockUnits = 5, promoTag = "Zero Emission City Car"),

            // CHANGAN
            VehicleCatalogueMaster(id = 501L, make = "CHANGAN", model = "CS35 Plus", variant = "Luxe 1.4T", bodyType = "SUV", srp = 1144000.0, downpaymentPromo = 59000.0, monthlyAmortEstimate = 20500.0, transmission = "7-DCT", fuelType = "Gasoline", availableStockUnits = 4, promoTag = "Smart Tech SUV"),
            VehicleCatalogueMaster(id = 502L, make = "CHANGAN", model = "CS55 Plus", variant = "Luxe 1.5T", bodyType = "SUV", srp = 1310000.0, downpaymentPromo = 72000.0, monthlyAmortEstimate = 23400.0, transmission = "7-DCT", fuelType = "Gasoline", availableStockUnits = 3, promoTag = "Premium Performance"),

            // BAIC
            VehicleCatalogueMaster(id = 601L, make = "BAIC", model = "Beijing BJ40", variant = "4x4 Turbo Diesel", bodyType = "SUV", srp = 2298000.0, downpaymentPromo = 150000.0, monthlyAmortEstimate = 41200.0, transmission = "8-AT", fuelType = "Diesel", availableStockUnits = 2, promoTag = "Rugged Off-Road 4x4"),
            VehicleCatalogueMaster(id = 602L, make = "BAIC", model = "X55 Verve", variant = "1.5T AT", bodyType = "SUV", srp = 1348000.0, downpaymentPromo = 70000.0, monthlyAmortEstimate = 24100.0, transmission = "7-DCT", fuelType = "Gasoline", availableStockUnits = 3, promoTag = "Euro-Tuned Crossover"),

            // WULING
            VehicleCatalogueMaster(id = 701L, make = "WULING", model = "Bingo EV", variant = "Premium Electric", bodyType = "Hatchback", srp = 863000.0, downpaymentPromo = 45000.0, monthlyAmortEstimate = 15400.0, transmission = "Single Speed", fuelType = "Electric", availableStockUnits = 4, promoTag = "Chic Retro EV")
        )
    }
}
