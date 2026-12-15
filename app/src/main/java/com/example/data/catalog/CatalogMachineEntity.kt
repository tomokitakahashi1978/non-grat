package com.example.data.catalog

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlin.math.roundToInt

@Entity(tableName = "catalog_machines")
data class CatalogMachineEntity(
    @PrimaryKey val code: String,
    val name: String,
    val maker: String,
    val releaseYear: Int,
    val releaseMonth: Int,
    val specType: String,
    val probabilityLabel: String,
    val equalBorder: Double,
    val hasYuTime: Boolean,
    val yuTimeCeiling: Int,
    val hasLuckyTrigger: Boolean,
    val notes: String = ""
) {
    /**
     * Converts the 4.0-yen equal-exchange (25.0 balls / 100 yen) border into the exact
     * cash-play border for a given exchange rate (e.g., 28.0 = 3.57 yen -> equalBorder * 28 / 25).
     * This matches PachinkoCalculator's 1000 / border expected-return-per-spin identity.
     */
    fun borderForExchangeRate(exchangeRate: Double): Double {
        val safeRate = (if (exchangeRate.isFinite()) exchangeRate else 25.0).coerceIn(10.0, 100.0)
        if (safeRate <= 25.0) return equalBorder.coerceIn(1.0, 100.0)
        val adjusted = equalBorder * (safeRate / 25.0)
        return ((adjusted * 10.0).roundToInt() / 10.0).coerceIn(1.0, 100.0)
    }
}
