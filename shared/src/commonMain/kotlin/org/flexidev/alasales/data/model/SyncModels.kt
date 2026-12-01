package org.flexidev.alasales.data.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class SyncTombstone(
    val entity_type: String = "",
    val entity_id: Long = 0L
)

@Serializable
data class SyncPullResponse(
    val success: Boolean = true,
    val serverTime: String? = null,
    val customers: List<Customer> = emptyList(),
    val vehicles: List<Vehicle> = emptyList(),
    val followUps: List<SalesFollowUp> = emptyList(),
    val catalogueMaster: List<VehicleCatalogueMaster> = emptyList(),
    val tombstones: List<SyncTombstone> = emptyList(),
    val error: String? = null,
    val message: String? = null
)

@Serializable
data class OutboxMutation(
    val id: Long? = null,
    val tempId: String = "",
    val entity: String = "", // CUSTOMER, FOLLOW_UP
    val action: String = "", // CREATE, UPDATE, DELETE
    val payload: JsonObject,
    val localFilePath: String? = null,
    val createdAt: Long = 0,
    val retryCount: Int = 0
)

@Serializable
data class SyncPushRequest(
    val mutations: List<OutboxMutation> = emptyList()
)

@Serializable
data class SyncPushResponse(
    val success: Boolean = false,
    val processed: Int = 0,
    val idMappings: Map<String, Long> = emptyMap(),
    val error: String? = null,
    val message: String? = null
)
