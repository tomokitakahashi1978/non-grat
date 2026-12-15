package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
data class HitRecord(
    val startSpins: Int,
    val hitSpins: Int,
    val bonusBalls: Int
)

fun parseHitLog(raw: String): List<HitRecord> {
    if (raw.isBlank()) return emptyList()
    return raw.split(",")
        .take(30)
        .mapNotNull { entry ->
            val parts = entry.split(":")
            if (parts.size != 3) return@mapNotNull null
            val start = parts[0].toIntOrNull()?.coerceIn(0, 100_000) ?: return@mapNotNull null
            val hit = parts[1].toIntOrNull()?.coerceIn(0, 100_000) ?: return@mapNotNull null
            val bonus = parts[2].toIntOrNull()?.coerceIn(0, 1_000_000) ?: return@mapNotNull null
            HitRecord(startSpins = start, hitSpins = hit, bonusBalls = bonus)
        }
}

fun encodeHitLog(records: List<HitRecord>): String {
    if (records.isEmpty()) return ""
    return records.takeLast(20).joinToString(",") { rec ->
        "${rec.startSpins.coerceIn(0, 100_000)}:${rec.hitSpins.coerceIn(0, 100_000)}:${rec.bonusBalls.coerceIn(0, 1_000_000)}"
    }
}

@Keep
@IgnoreExtraProperties
data class Machine(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val border: Double = 18.0,
    val exchangeRate: Double = 28.0,
    val hasYuTime: Boolean = false,
    val yuTimeCeiling: Int = 299,
    val startSpins: Int = 0,
    val currentSpins: Int = 0,
    val accumulatedNormalSpins: Int = 0,
    val hitSpins: List<Int> = emptyList(),
    val hitLog: String = "",
    val investedYen: Int = 0,
    val investedBalls: Int = 0,
    val outputBalls: Int = 0,
    val yuTimeRemaining: Int = 299,
    val memo: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlaySession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val machineId: String = "",
    val machineName: String = "",
    val normalSpins: Int = 0,
    val investedYen: Int = 0,
    val investedBalls: Int = 0,
    val outputBalls: Int = 0,
    val rotationRate: Double = 0.0,
    val border: Double = 18.0,
    val exchangeRate: Double = 28.0,
    val expectedValueYen: Int = 0,
    val actualProfitYen: Int = 0,
    val hasYuTime: Boolean = false,
    val yuTimeRemainingAtStart: Int = 0,
    val hitCount: Int = 0,
    val memo: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
