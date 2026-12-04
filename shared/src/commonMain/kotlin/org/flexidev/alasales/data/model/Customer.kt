package org.flexidev.alasales.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Customer(
    val id: Long? = null,
    val localTempId: String? = null,
    val idCode: String? = null,
    val firstName: String = "",
    val lastName: String = "",
    val middleName: String? = null,
    val suffix: String? = null,
    val gender: Int = 1, // 0: Female, 1: Male
    val birthday: String? = null, // YYYY-MM-DD
    val address: String? = null,
    val address2: String? = null,
    val city: String? = null,
    val province: String? = null,
    val postal: String? = null,
    val email: String? = null,
    val contactNumber: String? = null,
    val customerType: String = "Private/Personal",
    val tinNumber: String? = null,
    val facebook: String? = null,
    val occupation: String? = null,
    val branchId: Long? = null,
    val branchName: String? = null,
    val sellingDealer: String? = null,
    val status: Int = 1,
    val pipelineStage: String = "INQUIRY", // INQUIRY, APPLICATION, OFFICE_REVIEW, SALES_FINAL
    val approvalStatus: String = "PENDING", // PENDING, UNDER_REVIEW, APPROVED, ADDITIONAL_DOCS_NEEDED, REJECTED
    val approvalNotes: String? = null,
    val interestedVehicle: String? = null,
    val financingBank: String? = null,
    val contactSource: String? = "Walk-in",
    // Customer Universe & Handover Ownership Fields
    val createdByUserId: Long? = null,
    val ownerUserId: Long? = null,
    val ownerSalespersonId: Long? = null,
    val accessLevel: String = "ACTIVE_OWNER", // ACTIVE_OWNER or HISTORICAL_READ_ONLY
    val ownerName: String? = null,
    val handedOverAt: String? = null,
    val handedOverToName: String? = null,
    val vehicles: List<Vehicle> = emptyList(),
    val isSynced: Boolean = true
) {
    val isReadOnlyHistorical: Boolean
        get() = accessLevel.equals("HISTORICAL_READ_ONLY", ignoreCase = true)

    val fullName: String
        get() {
            val sb = StringBuilder()
            if (lastName.isNotBlank()) sb.append(lastName.trim()).append(", ")
            sb.append(firstName.trim())
            if (!middleName.isNullOrBlank()) sb.append(" ").append(middleName.trim())
            return sb.toString().trim()
        }
}
