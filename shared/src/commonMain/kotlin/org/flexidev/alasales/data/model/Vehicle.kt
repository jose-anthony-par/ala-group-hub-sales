package org.flexidev.alasales.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Vehicle(
    val id: Long? = null,
    val customer: Long? = null,
    val make: String = "",
    val model: String = "",
    val year: String? = null,
    val plateNumber: String? = null,
    val color: String? = null,
    val engineType: Int? = 0,
    val trasnsmission: Int? = 0,
    val fuelType: Int? = 0,
    val orNumber: String? = null,
    val crNumber: String? = null,
    val engineNumber: String? = null,
    val chassisNumber: String? = null,
    val insurance: String? = null,
    val insuranceDate: String? = null,
    val insuranceExpiry: String? = null,
    val soldDate: String? = null,
    val soldFollowUpDate: String? = null,
    val conductionSticker: String? = null,
    val bank: String? = null,
    val vsiNumber: String? = null,
    val salesBranch: String? = null,
    val salespersonId: Long? = null,
    val salespersonName: String? = null,
    val customerDisplay: String? = null,
    val bodyType: String? = null,
    val sellingDealer: String? = null,
    val notes: String? = null,
    val isSynced: Boolean = true
) {
    val displayTitle: String
        get() = "$make $model" + if (!plateNumber.isNullOrBlank()) " ($plateNumber)" else if (!conductionSticker.isNullOrBlank()) " (CS: $conductionSticker)" else ""
}
