package org.flexidev.alasales.data.model

import kotlinx.serialization.Serializable

@Serializable
data class SalesFollowUp(
    val id: Long? = null,
    val localTempId: String? = null,
    val customerId: Long = 0L,
    val customerLocalTempId: String? = null,
    val customerName: String? = null,
    val salespersonId: Long? = null,
    val salespersonName: String? = null,
    val vehicleId: Long? = null,
    val vehicleDisplay: String? = null,
    val scheduledDate: String = "", // ISO datetime
    val followUpType: String = "CALL", // CALL, VISIT, TEST_DRIVE, DOCUMENT_COLLECTION, PAYMENT_FOLLOW_UP
    val status: String = "PENDING", // PENDING, COMPLETED, CANCELLED, RESCHEDULED
    val notes: String? = null,
    val resultNotes: String? = null,
    val completedAt: String? = null,
    val isSynced: Boolean = true
)
