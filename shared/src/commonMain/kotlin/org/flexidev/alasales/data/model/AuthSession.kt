package org.flexidev.alasales.data.model

import kotlinx.serialization.Serializable

@Serializable
data class UserProfile(
    val id: Long,
    val username: String,
    val fullName: String,
    val salespersonId: Long? = null,
    val branchId: Long? = null,
    val branchName: String? = null,
    val role: String? = null
)

@Serializable
data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long,
    val user: UserProfile
)

@Serializable
data class ApiErrorResponse(
    val success: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

@Serializable
data class CheckEmailResponse(
    val success: Boolean = false,
    val eligible: Boolean = false,
    val salespersonId: Long? = null,
    val salespersonName: String? = null,
    val branchId: Long? = null,
    val branchName: String? = null,
    val maskedEmail: String? = null,
    val otpCode: String? = null,
    val message: String? = null,
    val error: String? = null
)
