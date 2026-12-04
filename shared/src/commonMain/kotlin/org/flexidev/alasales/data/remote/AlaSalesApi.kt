package org.flexidev.alasales.data.remote

import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.flexidev.alasales.data.model.*

class AlaSalesApi(
    private val httpClient: HttpClient,
    var baseUrl: String = "https://alagroup-hub.appspot.com"
) {
    var authToken: String? = null

    private val responseJson = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        isLenient = true
    }

    private fun HttpRequestBuilder.authHeader() {
        authToken?.let {
            header(HttpHeaders.Authorization, "Bearer $it")
        }
    }

    private suspend fun extractErrorMessage(response: HttpResponse, fallback: String): String {
        val raw = runCatching { response.bodyAsText() }.getOrNull().orEmpty().trim()
        if (raw.isNotEmpty()) {
            val parsed = runCatching {
                responseJson.decodeFromString<ApiErrorResponse>(raw)
            }.getOrNull()
            val msg = parsed?.error?.takeIf { it.isNotBlank() }
                ?: parsed?.message?.takeIf { it.isNotBlank() }
            if (msg != null) return msg
        }
        return "$fallback (HTTP ${response.status.value})"
    }

    private suspend inline fun <reified T> HttpResponse.bodyOrThrow(fallbackError: String): T {
        if (!status.isSuccess()) {
            throw IllegalStateException(extractErrorMessage(this, fallbackError))
        }
        val raw = bodyAsText()
        return try {
            responseJson.decodeFromString<T>(raw)
        } catch (e: Exception) {
            val parsedError = runCatching {
                responseJson.decodeFromString<ApiErrorResponse>(raw)
            }.getOrNull()
            val serverMsg = parsedError?.error?.takeIf { it.isNotBlank() }
                ?: parsedError?.message?.takeIf { it.isNotBlank() }
            if (serverMsg != null) {
                throw IllegalStateException(serverMsg)
            }
            throw IllegalStateException("$fallbackError: ${e.message}", e)
        }
    }

    // =========================================================================
    // Authentication & Self-Registration
    // =========================================================================
    suspend fun checkEmailForRegistration(email: String): CheckEmailResponse {
        return httpClient.post("$baseUrl/api/v1/auth/register/check-email") {
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("email", email.trim()) })
        }.bodyOrThrow("Failed to verify email")
    }

    suspend fun completeRegistration(email: String, username: String, password: String, otp: String? = null): AuthSession {
        val session: AuthSession = httpClient.post("$baseUrl/api/v1/auth/register/complete") {
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("email", email.trim())
                if (!otp.isNullOrBlank()) {
                    put("otp", otp.trim())
                }
                put("username", username.trim())
                put("password", password)
            })
        }.bodyOrThrow("Failed to complete registration")
        this.authToken = session.accessToken
        return session
    }

    suspend fun login(username: String, password: String, deviceId: String = "MOBILE", deviceOs: String = "ANDROID"): AuthSession {
        val session: AuthSession = httpClient.post("$baseUrl/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("username", username.trim())
                put("password", password)
                put("deviceId", deviceId)
                put("deviceOs", deviceOs)
            })
        }.bodyOrThrow("Failed to sign in")
        this.authToken = session.accessToken
        return session
    }

    suspend fun refreshToken(refreshToken: String, userId: Long): AuthSession {
        val session: AuthSession = httpClient.post("$baseUrl/api/v1/auth/refresh") {
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("refreshToken", refreshToken)
                put("userId", userId)
            })
        }.bodyOrThrow("Failed to refresh session")
        this.authToken = session.accessToken
        return session
    }

    // =========================================================================
    // Delta Sync
    // =========================================================================
    suspend fun fetchCatalogueMaster(make: String? = null): MasterCatalogueResponse {
        return httpClient.get("$baseUrl/api/v1/vehicles/catalogue-master") {
            authHeader()
            make?.let { parameter("make", it) }
        }.bodyOrThrow("Failed to fetch vehicle catalogue")
    }

    suspend fun pullSync(since: String?, branchId: Long?, salespersonId: Long?): SyncPullResponse {
        return httpClient.get("$baseUrl/api/v1/sync/pull") {
            authHeader()
            since?.takeIf { it.isNotBlank() }?.let { parameter("since", it) }
            branchId?.let { parameter("branchId", it) }
            salespersonId?.let { parameter("salespersonId", it) }
        }.bodyOrThrow("Failed to pull sync data")
    }

    suspend fun pushSync(mutations: List<OutboxMutation>): SyncPushResponse {
        return httpClient.post("$baseUrl/api/v1/sync/push") {
            authHeader()
            contentType(ContentType.Application.Json)
            setBody(SyncPushRequest(mutations = mutations))
        }.bodyOrThrow("Failed to push offline changes")
    }

    // =========================================================================
    // Follow-ups & Activity
    // =========================================================================
    suspend fun getFollowUps(salespersonId: Long? = null): List<SalesFollowUp> {
        val res: FollowUpListResponse = httpClient.get("$baseUrl/api/v1/follow-ups") {
            authHeader()
            salespersonId?.let { parameter("salespersonId", it) }
        }.bodyOrThrow("Failed to load follow-ups")
        return res.followUps
    }

    suspend fun scheduleFollowUp(followUp: SalesFollowUp): ScheduleFollowUpResponse {
        return httpClient.post("$baseUrl/api/v1/follow-ups") {
            authHeader()
            contentType(ContentType.Application.Json)
            setBody(followUp)
        }.bodyOrThrow("Failed to schedule follow-up")
    }

    suspend fun completeFollowUp(id: Long, resultNotes: String) {
        val res = httpClient.put("$baseUrl/api/v1/follow-ups/$id/complete") {
            authHeader()
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject { put("resultNotes", resultNotes) })
        }
        if (!res.status.isSuccess()) {
            throw IllegalStateException(extractErrorMessage(res, "Failed to complete follow-up"))
        }
    }

    // =========================================================================
    // Sales Pipeline, Customer Universe, Endorsements & Handling Requests
    // =========================================================================
    suspend fun createCustomer(customer: Customer): CreateCustomerResponse {
        val response = httpClient.post("$baseUrl/api/v1/customers") {
            authHeader()
            contentType(ContentType.Application.Json)
            setBody(customer)
        }
        val raw = response.bodyAsText()
        if (response.status == HttpStatusCode.Conflict) {
            val parsed = runCatching { responseJson.decodeFromString<CreateCustomerResponse>(raw) }.getOrNull()
            if (parsed != null) return parsed
            return CreateCustomerResponse(
                success = false,
                code = "DUPLICATE_CUSTOMER_OWNED",
                error = "This customer is already handled by another salesperson.",
                canRequestHandling = true
            )
        }
        if (!response.status.isSuccess()) {
            throw IllegalStateException(extractErrorMessage(response, "Failed to create customer"))
        }
        return responseJson.decodeFromString(raw)
    }

    suspend fun endorseCustomer(
        customerId: Long,
        targetSalespersonId: Long,
        notes: String? = null
    ): EndorseCustomerResponse {
        val response = httpClient.post("$baseUrl/api/v1/customers/$customerId/endorse") {
            authHeader()
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("targetSalespersonId", targetSalespersonId)
                notes?.takeIf { it.isNotBlank() }?.let { put("notes", it.trim()) }
            })
        }
        val raw = response.bodyAsText()
        return runCatching { responseJson.decodeFromString<EndorseCustomerResponse>(raw) }
            .getOrElse {
                EndorseCustomerResponse(
                    success = response.status.isSuccess(),
                    error = if (response.status.isSuccess()) null else "Failed to endorse customer (HTTP ${response.status.value})"
                )
            }
    }

    suspend fun fetchSalespersonDirectory(): List<SalespersonDirectoryItem> {
        val res: SalespersonDirectoryResponse = httpClient.get("$baseUrl/api/v1/customers/salespeople") {
            authHeader()
        }.bodyOrThrow("Failed to load salesperson directory")
        return res.salespeople
    }

    suspend fun submitHandlingRequest(
        customerId: Long,
        reason: String,
        matchedPhone: String? = null
    ): SubmitHandlingRequestResponse {
        val response = httpClient.post("$baseUrl/api/v1/customers/handling-requests") {
            authHeader()
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("customerId", customerId)
                put("reason", reason.trim())
                matchedPhone?.takeIf { it.isNotBlank() }?.let { put("matchedPhone", it.trim()) }
            })
        }
        val raw = response.bodyAsText()
        return runCatching { responseJson.decodeFromString<SubmitHandlingRequestResponse>(raw) }
            .getOrElse {
                SubmitHandlingRequestResponse(
                    success = response.status.isSuccess(),
                    error = if (response.status.isSuccess()) null else "Failed to submit handling request (HTTP ${response.status.value})"
                )
            }
    }

    suspend fun fetchMyHandlingRequests(): List<HandlingRequestItem> {
        val res: MyHandlingRequestsResponse = httpClient.get("$baseUrl/api/v1/customers/handling-requests/mine") {
            authHeader()
        }.bodyOrThrow("Failed to load handling requests")
        return res.requests
    }

    suspend fun updateCustomerPipeline(
        customerId: Long,
        pipelineStage: String? = null,
        approvalStatus: String? = null,
        approvalNotes: String? = null,
        interestedVehicle: String? = null,
        financingBank: String? = null,
        contactSource: String? = null
    ): PipelineUpdateResponse {
        return httpClient.put("$baseUrl/api/v1/customers/$customerId/pipeline") {
            authHeader()
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                pipelineStage?.let { put("pipelineStage", it) }
                approvalStatus?.let { put("approvalStatus", it) }
                approvalNotes?.let { put("approvalNotes", it) }
                interestedVehicle?.let { put("interestedVehicle", it) }
                financingBank?.let { put("financingBank", it) }
                contactSource?.let { put("contactSource", it) }
            })
        }.bodyOrThrow("Failed to update customer pipeline")
    }

    suspend fun reviewCustomerApplication(
        customerId: Long,
        approvalStatus: String,
        notes: String? = null
    ): Boolean {
        val res = httpClient.put("$baseUrl/api/v1/customers/$customerId/review") {
            authHeader()
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("approvalStatus", approvalStatus)
                notes?.let { put("notes", it) }
            })
        }
        if (!res.status.isSuccess()) {
            throw IllegalStateException(extractErrorMessage(res, "Failed to submit review"))
        }
        return true
    }

    // =========================================================================
    // Sales, Vehicles & Insurance
    // =========================================================================
    suspend fun recordVehicleSale(request: VehicleSaleRequest): VehicleSaleResponse {
        return httpClient.post("$baseUrl/api/v1/vehicles/sale") {
            authHeader()
            contentType(ContentType.Application.Json)
            setBody(request)
        }.bodyOrThrow("Failed to record vehicle sale")
    }

    suspend fun updateVehicleInsurance(
        vehicleId: Long,
        insurance: String,
        insuranceDate: String?,
        insuranceExpiry: String?
    ): Boolean {
        val res = httpClient.put("$baseUrl/api/v1/vehicles/$vehicleId/insurance") {
            authHeader()
            contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("insurance", insurance)
                insuranceDate?.let { put("insuranceDate", it) }
                insuranceExpiry?.let { put("insuranceExpiry", it) }
            })
        }
        return res.status.isSuccess()
    }

    suspend fun getCustomerVehicles(customerId: Long): List<Vehicle> {
        val res: CustomerVehiclesResponse = httpClient.get("$baseUrl/api/v1/vehicles/customer/$customerId") {
            authHeader()
        }.bodyOrThrow("Failed to load customer vehicles")
        return res.vehicles
    }

    // =========================================================================
    // Customer Documents & File Uploads (KYC / Insurance / Loans)
    // =========================================================================
    suspend fun getCustomerDocuments(customerId: Long): List<CustomerDocument> {
        val res: CustomerDocumentsResponse = httpClient.get("$baseUrl/api/v1/documents/customer/$customerId") {
            authHeader()
        }.bodyOrThrow("Failed to load customer documents")
        return res.documents
    }

    private fun detectMimeType(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "pdf" -> "application/pdf"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "heic" -> "image/heic"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            else -> "application/octet-stream"
        }
    }

    suspend fun uploadDocument(
        customerId: Long,
        vehicleId: Long?,
        docType: String,
        fileName: String,
        fileBytes: ByteArray
    ): Boolean {
        val detectedMime = detectMimeType(fileName)
        val res = httpClient.submitFormWithBinaryData(
            url = "$baseUrl/api/v1/documents/upload",
            formData = formData {
                append("customerId", customerId.toString())
                vehicleId?.let { append("vehicleId", it.toString()) }
                append("docType", docType)
                append("file", fileBytes, Headers.build {
                    append(HttpHeaders.ContentType, detectedMime)
                    append(HttpHeaders.ContentDisposition, "filename=\"$fileName\"")
                })
            }
        ) {
            authHeader()
        }
        if (!res.status.isSuccess()) {
            throw IllegalStateException(extractErrorMessage(res, "Failed to upload document"))
        }
        return true
    }
}
