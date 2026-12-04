package org.flexidev.alasales.data.model

import kotlinx.serialization.Serializable

@Serializable
data class CustomerDocument(
    val id: Long? = null,
    val customerId: Long = 0L,
    val vehicleId: Long? = null,
    val docType: String = "OTHER", // GOV_ID, PROOF_OF_INCOME, BANK_APPLICATION, INSURANCE_POLICY, OR_CR, OTHER
    val fileName: String = "",
    val filePath: String? = null,
    val fileSize: Long = 0,
    val mimeType: String = "image/jpeg",
    val uploadedBy: Long? = null,
    val uploadedByName: String? = null,
    val createdAt: String? = null,
    val localUri: String? = null, // Path on device before uploading
    val isUploaded: Boolean = true
)

@Serializable
data class CustomerDocumentsResponse(
    val success: Boolean,
    val count: Int = 0,
    val documents: List<CustomerDocument> = emptyList()
)

@Serializable
data class CustomerVehiclesResponse(
    val success: Boolean,
    val count: Int = 0,
    val vehicles: List<Vehicle> = emptyList()
)

@Serializable
data class ScheduleFollowUpResponse(
    val success: Boolean,
    val message: String? = null,
    val error: String? = null,
    val id: Long? = null,
    val scheduledDate: String? = null
)

@Serializable
data class FollowUpListResponse(
    val success: Boolean = true,
    val count: Int = 0,
    val followUps: List<SalesFollowUp> = emptyList()
)

@Serializable
data class PipelineUpdateResponse(
    val success: Boolean,
    val message: String? = null,
    val pipelineStage: String? = null,
    val approvalStatus: String? = null
)

@Serializable
data class VehicleSaleRequest(
    val customerId: Long,
    val vehicleId: Long? = null,
    val make: String,
    val model: String,
    val year: String? = null,
    val color: String? = null,
    val bodyType: String? = null,
    val plateNumber: String? = null,
    val conductionSticker: String? = null,
    val engineNumber: String? = null,
    val chassisNumber: String? = null,
    val vsiNumber: String? = null,
    val bank: String? = null,
    val salesBranch: String? = null,
    val salespersonId: Long? = null,
    val soldDate: String? = null,
    val soldFollowUpDate: String? = null,
    val insurance: String? = null,
    val insuranceDate: String? = null,
    val insuranceExpiry: String? = null,
    val notes: String? = null
)

@Serializable
data class VehicleSaleResponse(
    val success: Boolean,
    val message: String? = null,
    val id: Long? = null
)

@Serializable
data class CreateCustomerResponse(
    val success: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val code: String? = null,
    val id: Long? = null,
    val idCode: String? = null,
    val accessLevel: String? = null,
    val existingCustomerId: Long? = null,
    val matchedPhone: String? = null,
    val canRequestHandling: Boolean = false
)

@Serializable
data class DuplicateCustomerConflict(
    val existingCustomerId: Long,
    val matchedPhone: String? = null,
    val message: String,
    val canRequestHandling: Boolean = true
)

@Serializable
data class SalespersonDirectoryItem(
    val id: Long = 0L,
    val fullName: String = "",
    val branchId: Long? = null,
    val branchName: String? = null,
    val userAccountId: Long? = null,
    val username: String? = null
)

@Serializable
data class SalespersonDirectoryResponse(
    val success: Boolean = false,
    val salespeople: List<SalespersonDirectoryItem> = emptyList()
)

@Serializable
data class EndorseCustomerResponse(
    val success: Boolean = false,
    val message: String? = null,
    val error: String? = null
)

@Serializable
data class HandlingRequestItem(
    val id: Long = 0L,
    val customerId: Long = 0L,
    val customerName: String? = null,
    val customerIdCode: String? = null,
    val currentOwnerName: String? = null,
    val currentOwnerBranchName: String? = null,
    val requesterName: String? = null,
    val requesterBranchName: String? = null,
    val matchedPhone: String? = null,
    val reason: String = "",
    val status: String = "PENDING", // PENDING, APPROVED, REJECTED
    val reviewNotes: String? = null,
    val createdAt: String? = null,
    val reviewedAt: String? = null
)

@Serializable
data class SubmitHandlingRequestResponse(
    val success: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val request: HandlingRequestItem? = null
)

@Serializable
data class MyHandlingRequestsResponse(
    val success: Boolean = false,
    val count: Int = 0,
    val requests: List<HandlingRequestItem> = emptyList()
)
