package com.example.domain

import com.example.data.Machine
import com.example.data.PlaySession
import kotlin.math.pow
import kotlin.math.roundToInt

enum class YuTimeVerdict(val label: String) {
    STRONG_GO("激アツ狙い目"),
    POSITIVE("期待値プラス"),
    NEAR_BORDER("ボーダー付近"),
    WAIT("様子見")
}

data class YuTimeMetrics(
    val ceiling: Int,
    val remainingSpins: Int,
    val progressFraction: Float,
    val reachProbabilityPercent: Double,
    val effectiveBorder: Double,
    val expectedValueAtBorderYen: Int,
    val expectedValueAtActualYen: Int,
    val verdict: YuTimeVerdict
)

data class MachineMetrics(
    val normalSpins: Int,
    val currentCycleSpins: Int,
    val accumulatedNormalSpins: Int,
    val yenPerBall: Double,
    val totalUnits: Double,
    val heldBallRatioPercent: Double,
    val totalInvestmentYen: Int,
    val returnYen: Int,
    val actualProfitYen: Int,
    val rotationRate: Double,
    val effectiveBorder: Double,
    val borderDiff: Double,
    val unitValuePerSpin: Double,
    val cashUnitValuePerSpin: Double,
    val heldBallUnitValuePerSpin: Double,
    val expectedWorkValueYen: Int,
    val expectedHourlyWageYen: Int,
    val yuTimeMetrics: YuTimeMetrics?
)

data class SessionSummary(
    val totalSessions: Int,
    val totalNormalSpins: Int,
    val totalExpectedValueYen: Int,
    val totalActualProfitYen: Int,
    val luckGapYen: Int,
    val averageRotationRate: Double
)

data class FractionalBallsInfo(
    val unitYen: Int,
    val ballsPerUnit: Int,
    val exchangedUnits: Int,
    val exchangedBalls: Int,
    val exchangedYen: Int,
    val remainderBalls: Int,
    val remainderValueYen: Int,
    val ballsNeededForNextUnit: Int
)

data class ExpectedValueSimInput(
    val ballLendingYen: Double = 4.0,
    val exchangeRate: Double = 28.0,
    val rotationRate: Double = 20.0,
    val useDetailedSpec: Boolean = false,
    val equalBorder: Double = 17.5,
    val outputAdjustmentPercent: Double = 0.0,
    val totalProbabilityDenom: Double = 95.0,
    val avgOutputBallsPerHit: Double = 1400.0,
    val supportBallDeltaPerHit: Int = 0,
    val heldBallRatioPercent: Int = 65,
    val replayLimitBalls: Int = 0,
    val normalSpins: Int = 2000,
    val spinsPerHour: Int = 200
)

data class RateComparisonRow(
    val rotationRate: Double,
    val unitValuePerSpin: Double,
    val expectedProfitYen: Int,
    val hourlyWageYen: Int,
    val isCurrentRate: Boolean
)

data class ExpectedValueSimResult(
    val ballsPer1k: Double,
    val yenPerBall: Double,
    val effectiveOutputPerHit: Double,
    val heldBallBorder: Double,
    val cashBorder: Double,
    val effectiveBorder: Double,
    val effectiveHeldRatioPercent: Double,
    val heldBallUnitValue: Double,
    val cashUnitValue: Double,
    val blendedUnitValue: Double,
    val expectedProfitYen: Int,
    val expectedHourlyWageYen: Int,
    val estimatedHours: Double,
    val rateTable: List<RateComparisonRow>
)

data class MachineBreakdownStat(
    val machineName: String,
    val sessionCount: Int,
    val totalNormalSpins: Int,
    val totalHits: Int,
    val averageRotationRate: Double,
    val totalExpectedValueYen: Int,
    val totalActualProfitYen: Int,
    val luckGapYen: Int
)

object PachinkoCalculator {

    fun calculateMachineMetrics(machine: Machine): MachineMetrics {
        val safeBorder = (if (machine.border.isFinite()) machine.border else 18.0).coerceIn(1.0, 100.0)
        val safeRate = (if (machine.exchangeRate.isFinite()) machine.exchangeRate else 28.0).coerceIn(10.0, 100.0)
        val yenPerBall = 100.0 / safeRate

        val currentCycleSpins = (machine.currentSpins - machine.startSpins).coerceAtLeast(0)
        val accumulatedSpins = machine.accumulatedNormalSpins.coerceIn(0, 100_000)
        val normalSpins = (accumulatedSpins + currentCycleSpins).coerceIn(0, 100_000)
        val cashUnits = machine.investedYen / 1000.0
        val ballUnits = machine.investedBalls / 250.0
        val totalUnits = cashUnits + ballUnits

        val totalInvestmentYen = (machine.investedYen + machine.investedBalls * yenPerBall).roundToInt()
        val returnYen = (machine.outputBalls * yenPerBall).roundToInt()
        val actualProfitYen = returnYen - totalInvestmentYen

        val rotationRate = if (totalUnits > 0.0) {
            (normalSpins / totalUnits).coerceIn(0.0, 200.0)
        } else {
            0.0
        }

        val yuTimeMetrics = if (machine.hasYuTime && machine.yuTimeCeiling > 0) {
            calculateYuTimeMetrics(
                border = safeBorder,
                exchangeRate = safeRate,
                ceiling = machine.yuTimeCeiling,
                remaining = machine.yuTimeRemaining,
                actualRate = rotationRate
            )
        } else {
            null
        }

        val effectiveBorder = yuTimeMetrics?.effectiveBorder ?: safeBorder
        val borderDiff = if (rotationRate > 0.0) rotationRate - effectiveBorder else 0.0

        val avgCostPerUnit = if (totalUnits > 0.0) {
            (machine.investedYen + machine.investedBalls * yenPerBall) / totalUnits
        } else {
            1000.0
        }

        val heldBallRatioPercent = if (totalUnits > 0.0) {
            ((ballUnits / totalUnits) * 100.0).coerceIn(0.0, 100.0)
        } else {
            0.0
        }

        val unitValuePerSpin = if (rotationRate > 0.0 && safeBorder > 0.0) {
            (1000.0 / safeBorder) - (avgCostPerUnit / rotationRate)
        } else {
            0.0
        }

        val cashUnitValuePerSpin = if (rotationRate > 0.0 && safeBorder > 0.0) {
            (1000.0 / safeBorder) - (1000.0 / rotationRate)
        } else {
            0.0
        }

        val heldBallUnitValuePerSpin = if (rotationRate > 0.0 && safeBorder > 0.0) {
            (1000.0 / safeBorder) - ((250.0 * yenPerBall) / rotationRate)
        } else {
            0.0
        }

        val expectedWorkValueYen = if (normalSpins > 0 && rotationRate > 0.0) {
            (unitValuePerSpin * normalSpins).roundToInt().coerceIn(-10_000_000, 10_000_000)
        } else {
            0
        }

        val expectedHourlyWageYen = if (rotationRate > 0.0) {
            (unitValuePerSpin * STANDARD_SPINS_PER_HOUR).roundToInt().coerceIn(-1_000_000, 1_000_000)
        } else {
            0
        }

        return MachineMetrics(
            normalSpins = normalSpins,
            currentCycleSpins = currentCycleSpins,
            accumulatedNormalSpins = accumulatedSpins,
            yenPerBall = yenPerBall,
            totalUnits = totalUnits,
            heldBallRatioPercent = heldBallRatioPercent,
            totalInvestmentYen = totalInvestmentYen,
            returnYen = returnYen,
            actualProfitYen = actualProfitYen,
            rotationRate = rotationRate,
            effectiveBorder = effectiveBorder,
            borderDiff = borderDiff,
            unitValuePerSpin = unitValuePerSpin,
            cashUnitValuePerSpin = cashUnitValuePerSpin,
            heldBallUnitValuePerSpin = heldBallUnitValuePerSpin,
            expectedWorkValueYen = expectedWorkValueYen,
            expectedHourlyWageYen = expectedHourlyWageYen,
            yuTimeMetrics = yuTimeMetrics
        )
    }

    /**
     * Automatically calculates YuTime (遊タイム) expected value and effective border
     * from the flat-play borderline and remaining rotations to ceiling.
     */
    fun calculateYuTimeMetrics(
        border: Double,
        exchangeRate: Double,
        ceiling: Int,
        remaining: Int,
        actualRate: Double
    ): YuTimeMetrics {
        val safeBorder = (if (border.isFinite()) border else 18.0).coerceIn(1.0, 100.0)
        val safeExchangeRate = (if (exchangeRate.isFinite()) exchangeRate else 28.0).coerceIn(10.0, 100.0)
        val safeActualRate = if (actualRate.isFinite() && actualRate > 0.0) actualRate.coerceIn(0.0, 200.0) else 0.0
        val safeCeiling = ceiling.coerceIn(1, 3000)
        val safeRemaining = remaining.coerceIn(0, safeCeiling)
        val progress = (1f - (safeRemaining.toFloat() / safeCeiling.toFloat())).coerceIn(0f, 1f)

        // Standard Japanese pachinko YuTime ceiling is ~2.5x–3.0x jackpot denominator (e.g., 299 for 1/99.9)
        val estimatedDenominator = (safeCeiling / 3.0).coerceAtLeast(30.0)
        val hitProb = 1.0 / estimatedDenominator

        val reachProb = (1.0 - hitProb).pow(safeRemaining.toDouble())
        val flatReachProb = (1.0 - hitProb).pow(safeCeiling.toDouble())
        val marginalReach = (reachProb - flatReachProb).coerceAtLeast(0.0)

        // Expected spins until either jackpot or YuTime trigger
        val expectedSpinsToEvent = if (safeRemaining == 0) {
            0.0
        } else {
            (1.0 - reachProb) / hitProb
        }

        // safeBorder is already the cash-play border at exchangeRate (equalBorder * exchangeRate / 25),
        // so (1000 / safeBorder) already reflects yen-per-ball after exchange rate without double discounting.
        val avgHitReturnYen = (1000.0 / safeBorder) * estimatedDenominator
        val yuTimeRushBonusYen = avgHitReturnYen * 0.85

        val deltaYuTimeEv = marginalReach * yuTimeRushBonusYen

        val evAtBorder = deltaYuTimeEv.roundToInt()

        val evalRate = if (safeActualRate > 0.0) safeActualRate else safeBorder
        val spinCostDelta = ((1000.0 / safeBorder) - (1000.0 / evalRate)) * expectedSpinsToEvent
        val evAtActual = (deltaYuTimeEv + spinCostDelta).roundToInt()

        val effectiveBorder = if (expectedSpinsToEvent > 1.0 && deltaYuTimeEv > 0.0) {
            val adjustedSpinValue = (1000.0 / safeBorder) + (deltaYuTimeEv / expectedSpinsToEvent)
            (1000.0 / adjustedSpinValue).coerceIn(1.0, safeBorder)
        } else if (safeRemaining == 0) {
            1.0
        } else {
            safeBorder
        }

        val verdict = when {
            evAtActual >= 1500 -> YuTimeVerdict.STRONG_GO
            evAtActual >= 500 -> YuTimeVerdict.POSITIVE
            evAtActual >= -300 -> YuTimeVerdict.NEAR_BORDER
            else -> YuTimeVerdict.WAIT
        }

        return YuTimeMetrics(
            ceiling = safeCeiling,
            remainingSpins = safeRemaining,
            progressFraction = progress,
            reachProbabilityPercent = (reachProb * 100.0).coerceIn(0.0, 100.0),
            effectiveBorder = effectiveBorder,
            expectedValueAtBorderYen = evAtBorder,
            expectedValueAtActualYen = evAtActual,
            verdict = verdict
        )
    }

    fun calculateSessionSummary(sessions: List<PlaySession>): SessionSummary {
        if (sessions.isEmpty()) {
            return SessionSummary(0, 0, 0, 0, 0, 0.0)
        }
        val totalSpins = sessions.sumOf { it.normalSpins.coerceAtLeast(0) }
        val totalEv = sessions.sumOf { it.expectedValueYen }
        val totalActual = sessions.sumOf { it.actualProfitYen }
        val weightedRateSum = sessions.sumOf {
            val safeRate = if (it.rotationRate.isFinite() && it.rotationRate > 0.0) it.rotationRate else 0.0
            safeRate * it.normalSpins.coerceAtLeast(0)
        }
        val avgRate = if (totalSpins > 0) {
            weightedRateSum / totalSpins
        } else {
            sessions.map { it.rotationRate }
                .filter { it.isFinite() && it > 0.0 }
                .average()
                .let { if (it.isNaN()) 0.0 else it }
        }
        return SessionSummary(
            totalSessions = sessions.size,
            totalNormalSpins = totalSpins,
            totalExpectedValueYen = totalEv,
            totalActualProfitYen = totalActual,
            luckGapYen = totalActual - totalEv,
            averageRotationRate = avgRate
        )
    }

    /**
     * Calculates special-prize exchange units, leftover fractional balls (端玉),
     * and balls needed to reach the next prize unit.
     */
    fun calculateFractionalBalls(
        outputBalls: Int,
        exchangeRate: Double,
        unitYen: Int = 500
    ): FractionalBallsInfo {
        val safeBalls = outputBalls.coerceAtLeast(0)
        val safeRate = (if (exchangeRate.isFinite()) exchangeRate else 28.0).coerceIn(10.0, 100.0)
        val safeUnitYen = unitYen.coerceIn(100, 10_000)
        val ballsPerUnit = ((safeRate * safeUnitYen) / 100.0).roundToInt().coerceAtLeast(1)
        val exchangedUnits = safeBalls / ballsPerUnit
        val exchangedBalls = exchangedUnits * ballsPerUnit
        val exchangedYen = exchangedUnits * safeUnitYen
        val remainderBalls = safeBalls - exchangedBalls
        val remainderValueYen = (remainderBalls * (100.0 / safeRate)).roundToInt()
        val ballsNeededForNextUnit = if (remainderBalls == 0) 0 else ballsPerUnit - remainderBalls
        return FractionalBallsInfo(
            unitYen = safeUnitYen,
            ballsPerUnit = ballsPerUnit,
            exchangedUnits = exchangedUnits,
            exchangedBalls = exchangedBalls,
            exchangedYen = exchangedYen,
            remainderBalls = remainderBalls,
            remainderValueYen = remainderValueYen,
            ballsNeededForNextUnit = ballsNeededForNextUnit
        )
    }

    /**
     * Pre-play & hall Expected Value / Hourly Wage Simulator following standard
     * Japanese pachinko border theory (ashh.net style): supports 4円/2円/1円 lending rates,
     * total probability & average payout with support-zone ball delta, held-ball ratio,
     * and cho-dama replay limits.
     */
    fun simulateExpectedValue(input: ExpectedValueSimInput): ExpectedValueSimResult {
        val safeLending = (if (input.ballLendingYen.isFinite()) input.ballLendingYen else 4.0)
            .coerceIn(0.25, 10.0)
        val ballsPer1k = 1000.0 / safeLending
        val safeExchange = (if (input.exchangeRate.isFinite()) input.exchangeRate else (100.0 / safeLending))
            .coerceIn(10.0, 500.0)
        val yenPerBall = (100.0 / safeExchange).coerceIn(0.1, safeLending)
        val safeRate = (if (input.rotationRate.isFinite()) input.rotationRate else 18.0)
            .coerceIn(1.0, 400.0)
        val safeSpins = input.normalSpins.coerceIn(1, 50_000)
        val safeSpinsPerHour = input.spinsPerHour.coerceIn(50, 600)
        val safeReplayBalls = input.replayLimitBalls.coerceIn(0, 100_000)
        val baseHeldRatio = (input.heldBallRatioPercent.coerceIn(0, 100)) / 100.0

        val effectiveOutputPerHit: Double
        val expectedBallsPerSpin: Double

        if (input.useDetailedSpec) {
            val safeProbDenom = (if (input.totalProbabilityDenom.isFinite()) input.totalProbabilityDenom else 95.0)
                .coerceIn(1.0, 2000.0)
            val safeBaseOutput = (if (input.avgOutputBallsPerHit.isFinite()) input.avgOutputBallsPerHit else 1400.0)
                .coerceIn(50.0, 50_000.0)
            effectiveOutputPerHit = (safeBaseOutput + input.supportBallDeltaPerHit).coerceAtLeast(10.0)
            expectedBallsPerSpin = effectiveOutputPerHit / safeProbDenom
        } else {
            val safeBorder = (if (input.equalBorder.isFinite()) input.equalBorder else 18.0)
                .coerceIn(1.0, 400.0)
            val outputFactor = (1.0 + (input.outputAdjustmentPercent.coerceIn(-30.0, 30.0) / 100.0))
                .coerceAtLeast(0.5)
            // Scale 4-yen equalBorder to current lending rate (e.g., 1-yen has 4x balls per 1k)
            val rateScaledEqualBorder = safeBorder * (ballsPer1k / 250.0)
            expectedBallsPerSpin = (ballsPer1k / rateScaledEqualBorder) * outputFactor
            effectiveOutputPerHit = expectedBallsPerSpin * 100.0
        }

        val heldBallBorder = (ballsPer1k / expectedBallsPerSpin).coerceIn(1.0, 400.0)
        val gapMultiplier = (safeLending / yenPerBall).coerceAtLeast(1.0)
        val cashBorder = (heldBallBorder * gapMultiplier).coerceIn(1.0, 400.0)

        fun computeForRate(rate: Double): Triple<Double, Double, Double> {
            val replaySpins = (safeReplayBalls / ballsPer1k) * rate
            val baseHeldSpins = safeSpins * baseHeldRatio
            val remainingCashSpins = (safeSpins - baseHeldSpins).coerceAtLeast(0.0)
            val effectiveHeldRatio = ((baseHeldSpins + minOf(remainingCashSpins, replaySpins)) / safeSpins)
                .coerceIn(0.0, 1.0)

            val heldUnit = (expectedBallsPerSpin - (ballsPer1k / rate)) * yenPerBall
            val cashUnit = (expectedBallsPerSpin * yenPerBall) - (1000.0 / rate)
            val blendedUnit = (effectiveHeldRatio * heldUnit) + ((1.0 - effectiveHeldRatio) * cashUnit)
            return Triple(heldUnit, cashUnit, blendedUnit)
        }

        val replaySpinsAtRate = (safeReplayBalls / ballsPer1k) * safeRate
        val baseHeldSpins = safeSpins * baseHeldRatio
        val remainingCashSpins = (safeSpins - baseHeldSpins).coerceAtLeast(0.0)
        val effectiveHeldRatio = ((baseHeldSpins + minOf(remainingCashSpins, replaySpinsAtRate)) / safeSpins)
            .coerceIn(0.0, 1.0)

        val effectiveBorder = (heldBallBorder * (effectiveHeldRatio + (1.0 - effectiveHeldRatio) * gapMultiplier))
            .coerceIn(1.0, 400.0)

        val (heldUnit, cashUnit, blendedUnit) = computeForRate(safeRate)
        val expectedProfit = (blendedUnit * safeSpins).roundToInt().coerceIn(-10_000_000, 10_000_000)
        val hourlyWage = (blendedUnit * safeSpinsPerHour).roundToInt().coerceIn(-1_000_000, 1_000_000)
        val estimatedHours = safeSpins.toDouble() / safeSpinsPerHour.toDouble()

        val step = if (safeLending <= 1.5) 4.0 else 1.0
        val offsets = listOf(-2.0, -1.0, 0.0, 1.0, 2.0, 3.0)
        val rateTable = offsets.mapNotNull { mult ->
            val candidate = (safeRate + mult * step)
            if (candidate < 1.0) {
                null
            } else {
                val (_, _, unit) = computeForRate(candidate)
                RateComparisonRow(
                    rotationRate = candidate,
                    unitValuePerSpin = unit,
                    expectedProfitYen = (unit * safeSpins).roundToInt().coerceIn(-10_000_000, 10_000_000),
                    hourlyWageYen = (unit * safeSpinsPerHour).roundToInt().coerceIn(-1_000_000, 1_000_000),
                    isCurrentRate = mult == 0.0
                )
            }
        }

        return ExpectedValueSimResult(
            ballsPer1k = ballsPer1k,
            yenPerBall = yenPerBall,
            effectiveOutputPerHit = effectiveOutputPerHit,
            heldBallBorder = heldBallBorder,
            cashBorder = cashBorder,
            effectiveBorder = effectiveBorder,
            effectiveHeldRatioPercent = effectiveHeldRatio * 100.0,
            heldBallUnitValue = heldUnit,
            cashUnitValue = cashUnit,
            blendedUnitValue = blendedUnit,
            expectedProfitYen = expectedProfit,
            expectedHourlyWageYen = hourlyWage,
            estimatedHours = estimatedHours,
            rateTable = rateTable
        )
    }

    fun calculateMachineBreakdown(sessions: List<PlaySession>): List<MachineBreakdownStat> {
        if (sessions.isEmpty()) return emptyList()
        return sessions.groupBy { it.machineName.ifBlank { "名称未設定" } }
            .map { (name, group) ->
                val summary = calculateSessionSummary(group)
                val totalHits = group.sumOf { it.hitCount.coerceAtLeast(0) }
                MachineBreakdownStat(
                    machineName = name,
                    sessionCount = summary.totalSessions,
                    totalNormalSpins = summary.totalNormalSpins,
                    totalHits = totalHits,
                    averageRotationRate = summary.averageRotationRate,
                    totalExpectedValueYen = summary.totalExpectedValueYen,
                    totalActualProfitYen = summary.totalActualProfitYen,
                    luckGapYen = summary.luckGapYen
                )
            }
            .sortedByDescending { it.totalNormalSpins }
    }

    /**
     * Computes remaining YuTime spins at the START of the session rather than at session end.
     */
    fun calculateYuTimeRemainingAtStart(machine: Machine): Int {
        if (!machine.hasYuTime || machine.yuTimeCeiling <= 0) return 0
        val ceiling = machine.yuTimeCeiling.coerceIn(1, 3_000)
        val records = com.example.data.parseHitLog(machine.hitLog)
        if (records.isNotEmpty()) {
            return (ceiling - records.first().startSpins).coerceIn(0, ceiling)
        }
        if (machine.hitSpins.isNotEmpty()) {
            // Legacy doc without hitLog: derive first cycle start if possible, else ceiling
            val firstHit = machine.hitSpins.first().coerceIn(0, 100_000)
            val fallbackStart = if (machine.hitSpins.size == 1) {
                (firstHit - machine.accumulatedNormalSpins).coerceIn(0, firstHit)
            } else {
                0
            }
            return (ceiling - fallbackStart).coerceIn(0, ceiling)
        }
        val currentCycleSpins = (machine.currentSpins - machine.startSpins).coerceAtLeast(0)
        return (machine.yuTimeRemaining + currentCycleSpins).coerceIn(0, ceiling)
    }

    private const val STANDARD_SPINS_PER_HOUR = 200.0
}
