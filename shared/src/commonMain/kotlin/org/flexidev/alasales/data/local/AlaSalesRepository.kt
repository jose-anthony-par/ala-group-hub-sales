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
        _currentSession.value = session
        api.authToken = session?.accessToken
    }

    // =========================================================================
    // Customer Offline-First Operations
    // =========================================================================
    fun addCustomerOffline(customer: Customer): Customer {
        val tempId = "TEMP-CUST-" + Random.nextLong(100000, 999999)
        val localCustomer = customer.copy(
            localTempId = tempId,
            isSynced = false
        )
        _customers.value = listOf(localCustomer) + _customers.value

        // Enqueue to Outbox
        val mutation = OutboxMutation(
            tempId = tempId,
            entity = "CUSTOMER",
            action = "CREATE",
            payload = Json.encodeToJsonElement(customer).jsonObject,
            createdAt = 0
        )
        _outbox.value = _outbox.value + mutation
        return localCustomer
    }

    fun updateCustomerOffline(customer: Customer) {
        _customers.value = _customers.value.map {
            if (it.id == customer.id || (it.localTempId != null && it.localTempId == customer.localTempId)) {
                customer.copy(isSynced = false)
            } else it
        }

        val mutation = OutboxMutation(
            tempId = customer.localTempId ?: ("CUST-" + customer.id),
            entity = "CUSTOMER",
            action = "UPDATE",
            payload = Json.encodeToJsonElement(customer).jsonObject,
            createdAt = 0
        )
        _outbox.value = _outbox.value + mutation
    }

    // =========================================================================
    // Follow-Up Offline-First Operations
    // =========================================================================
    fun scheduleFollowUpOffline(followUp: SalesFollowUp): SalesFollowUp {
        val tempId = "TEMP-FU-" + Random.nextLong(100000, 999999)
        val localFollowUp = followUp.copy(
            localTempId = tempId,
            isSynced = false
        )
        _followUps.value = listOf(localFollowUp) + _followUps.value

        val mutation = OutboxMutation(
            tempId = tempId,
            entity = "FOLLOW_UP",
            action = "CREATE",
            payload = Json.encodeToJsonElement(followUp).jsonObject,
            createdAt = 0
        )
        _outbox.value = _outbox.value + mutation
        return localFollowUp
    }

    fun completeFollowUpOffline(id: Long, resultNotes: String) {
        _followUps.value = _followUps.value.map {
            if (it.id == id) {
                it.copy(status = "COMPLETED", resultNotes = resultNotes, isSynced = false)
            } else it
        }
    }

    // =========================================================================
    // Delta Sync Apply
    // =========================================================================
    fun applyPullDelta(response: SyncPullResponse) {
        lastSyncTimestamp = response.serverTime

        // Upsert Customers
        val customerMap = _customers.value.associateBy { it.id }.toMutableMap()
        for (c in response.customers) {
            if (c.id != null) customerMap[c.id] = c.copy(isSynced = true)
        }
        _customers.value = customerMap.values.toList()

        // Upsert Vehicles
        val vehicleMap = _vehicles.value.associateBy { it.id }.toMutableMap()
        for (v in response.vehicles) {
            if (v.id != null) vehicleMap[v.id] = v.copy(isSynced = true)
        }
        _vehicles.value = vehicleMap.values.toList()

        // Upsert FollowUps
        val fuMap = _followUps.value.associateBy { it.id }.toMutableMap()
        for (f in response.followUps) {
            if (f.id != null) fuMap[f.id] = f.copy(isSynced = true)
        }
        _followUps.value = fuMap.values.toList()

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
