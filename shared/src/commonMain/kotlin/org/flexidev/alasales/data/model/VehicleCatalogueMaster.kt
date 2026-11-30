package org.flexidev.alasales.data.model

import kotlinx.serialization.Serializable

@Serializable
data class VehicleCatalogueMaster(
    val id: Long? = null,
    val make: String = "",
    val model: String = "",
    val variant: String? = null,
    val bodyType: String? = "SUV",
    val srp: Double = 0.0,
    val downpaymentPromo: Double? = null,
    val monthlyAmortEstimate: Double? = null,
    val transmission: String? = null,
    val fuelType: String? = null,
    val engine: String? = null,
    val seatingCapacity: Int? = 5,
    val heroImageUrl: String? = null,
    val featuresJson: String? = null,
    val promoTag: String? = null,
    val availableStockUnits: Int? = 0
) {
    val displayTitle: String
        get() = "$make $model" + if (!variant.isNullOrBlank()) " ($variant)" else ""

    val formattedSrp: String
        get() = "₱ " + formatNumber(srp)

    val formattedLowDp: String?
        get() = downpaymentPromo?.let { "Low DP: ₱ " + formatNumber(it) }

    val formattedMonthly: String?
        get() = monthlyAmortEstimate?.let { "₱ " + formatNumber(it) + "/mo" }

    companion object {
        fun formatNumber(number: Double): String {
            val longVal = number.toLong()
            val str = longVal.toString()
            val result = StringBuilder()
            var count = 0
            for (i in str.length - 1 downTo 0) {
                result.append(str[i])
                count++
                if (count % 3 == 0 && i != 0) {
                    result.append(',')
                }
            }
            return result.reverse().toString()
        }
    }
}

@Serializable
data class MasterCatalogueResponse(
    val success: Boolean,
    val count: Int = 0,
    val catalogue: List<VehicleCatalogueMaster> = emptyList()
)
