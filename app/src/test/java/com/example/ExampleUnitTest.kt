package com.example

import com.example.data.HitRecord
import com.example.data.Machine
import com.example.data.PachiRepository
import com.example.data.PlaySession
import com.example.data.catalog.CatalogMachineEntity
import com.example.data.catalog.matchesSearchQuery
import com.example.data.encodeHitLog
import com.example.data.parseHitLog
import com.example.domain.ExpectedValueSimInput
import com.example.domain.PachinkoCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun rotationRateAndExpectedWorkValue_calculatedAccurately() {
        val machine = Machine(
            id = "m1",
            name = "テスト機種",
            border = 18.0,
            exchangeRate = 25.0,
            hasYuTime = false,
            startSpins = 100,
            currentSpins = 300, // 200 normal spins
            investedYen = 10_000, // 10 units -> 20.0 spins/1k
            investedBalls = 0,
            outputBalls = 3_000 // 12,000 yen return -> +2,000 actual
        )

        val metrics = PachinkoCalculator.calculateMachineMetrics(machine)
        assertEquals(200, metrics.normalSpins)
        assertEquals(20.0, metrics.rotationRate, 0.01)
        assertEquals(2.0, metrics.borderDiff, 0.01)
        assertEquals(2_000, metrics.actualProfitYen)
        // Unit value = (1000/18) - (1000/20) = 55.555 - 50.0 = 5.555 -> * 200 = 1111 yen
        assertTrue(metrics.expectedWorkValueYen in 1105..1115)
    }

    @Test
    fun yuTimeRemainingReducesEffectiveBorderAndIncreasesEv() {
        val flat = PachinkoCalculator.calculateYuTimeMetrics(
            border = 18.0,
            exchangeRate = 28.0,
            ceiling = 299,
            remaining = 299,
            actualRate = 18.0
        )
        val closeToCeiling = PachinkoCalculator.calculateYuTimeMetrics(
            border = 18.0,
            exchangeRate = 28.0,
            ceiling = 299,
            remaining = 80,
            actualRate = 18.0
        )

        assertNotNull(flat)
        assertEquals(18.0, flat.effectiveBorder, 0.05)
        assertEquals(0, flat.expectedValueAtBorderYen)
        assertTrue(closeToCeiling.effectiveBorder < 15.0)
        assertTrue(closeToCeiling.expectedValueAtActualYen > 1000)
    }

    @Test
    fun catalogSeedData_coversDigipachiMakersAndValidBounds() {
        val machines = com.example.data.catalog.CatalogSeedData.machines
        assertTrue("Expected comprehensive Digipachi catalog (>=250), got ${machines.size}", machines.size >= 250)
        val years = machines.map { it.releaseYear }.toSet()
        assertTrue(years.containsAll(listOf(2020, 2021, 2022, 2023, 2024, 2025, 2026)))
        assertEquals("Duplicate catalog machine codes detected", machines.size, machines.map { it.code }.toSet().size)
        assertTrue(machines.count { it.hasYuTime && it.yuTimeCeiling > 0 } >= 40)
        assertTrue(machines.count { it.hasLuckyTrigger } >= 50)
        assertTrue(machines.all { it.name.length in 1..60 })
        assertTrue(machines.all { it.equalBorder in 1.0..100.0 })
        assertTrue(machines.all { it.yuTimeCeiling in 0..3000 })

        val makers = machines.map { it.maker }.toSet()
        assertTrue(makers.containsAll(listOf("SANKYO", "ビスティ", "三洋物産", "サミー", "京楽", "平和", "藤商事", "ニューギン", "サンセイR&D", "大一商会", "大都技研")))

        // Forgiving Japanese hiragana/alias search checks
        assertTrue(machines.any { it.matchesSearchQuery("うみ") })
        assertTrue(machines.any { it.matchesSearchQuery("えゔぁ") })
        assertTrue(machines.any { it.matchesSearchQuery("ほくと") })
        assertTrue(machines.any { it.matchesSearchQuery("りぜろ") })
        assertTrue(machines.any { it.matchesSearchQuery("ぐーる") })

        val sample = machines.first()
        assertEquals(sample.equalBorder, sample.borderForExchangeRate(25.0), 0.01)
        assertTrue(sample.borderForExchangeRate(28.0) > sample.equalBorder)
        assertTrue(sample.borderForExchangeRate(30.0) > sample.borderForExchangeRate(28.0))
    }

    @Test
    fun endSpinOnlyAndClamping_behavesCorrectly() {
        val fromZero = Machine(
            id = "m_end_only",
            name = "テスト台",
            border = 18.0,
            exchangeRate = 25.0,
            startSpins = 0,
            currentSpins = 220,
            investedYen = 10_000
        )
        val metrics = PachinkoCalculator.calculateMachineMetrics(fromZero)
        assertEquals(220, metrics.normalSpins)
        assertEquals(22.0, metrics.rotationRate, 0.01)
        assertTrue(metrics.expectedWorkValueYen > 2000)

        val endBelowStart = fromZero.copy(startSpins = 300, currentSpins = 120)
        val clampedMetrics = PachinkoCalculator.calculateMachineMetrics(endBelowStart)
        assertEquals(0, clampedMetrics.normalSpins)
        assertEquals(0.0, clampedMetrics.rotationRate, 0.01)
        assertEquals(0, clampedMetrics.expectedWorkValueYen)
    }

    @Test
    fun fractionalBallsCalculation_isAccurate() {
        // 28 balls/100 yen -> 140 balls per 500 yen prize
        val info28 = PachinkoCalculator.calculateFractionalBalls(
            outputBalls = 3420,
            exchangeRate = 28.0,
            unitYen = 500
        )
        assertEquals(140, info28.ballsPerUnit)
        assertEquals(24, info28.exchangedUnits)
        assertEquals(3360, info28.exchangedBalls)
        assertEquals(12_000, info28.exchangedYen)
        assertEquals(60, info28.remainderBalls)
        assertEquals(80, info28.ballsNeededForNextUnit)

        // Exact multiple -> 0 remainder
        val exact = PachinkoCalculator.calculateFractionalBalls(
            outputBalls = 2500,
            exchangeRate = 25.0,
            unitYen = 500
        )
        assertEquals(125, exact.ballsPerUnit)
        assertEquals(0, exact.remainderBalls)
        assertEquals(0, exact.ballsNeededForNextUnit)
        assertEquals(10_000, exact.exchangedYen)
    }

    @Test
    fun nonFiniteInputs_areSanitizedSafely() {
        val malformed = Machine(
            id = "m_nan",
            name = "異常値テスト",
            border = Double.NaN,
            exchangeRate = Double.POSITIVE_INFINITY,
            hasYuTime = true,
            yuTimeCeiling = 299,
            startSpins = 0,
            currentSpins = 100,
            investedYen = 5_000,
            outputBalls = 1_500,
            yuTimeRemaining = 199
        )
        val metrics = PachinkoCalculator.calculateMachineMetrics(malformed)
        assertTrue(metrics.rotationRate.isFinite())
        assertTrue(metrics.effectiveBorder.isFinite())
        assertTrue(metrics.yenPerBall.isFinite())
        assertTrue(metrics.unitValuePerSpin.isFinite())

        val fractional = PachinkoCalculator.calculateFractionalBalls(
            outputBalls = 1_500,
            exchangeRate = Double.NaN,
            unitYen = 500
        )
        assertTrue(fractional.ballsPerUnit >= 1)
    }

    @Test
    fun documentIdValidation_blocksPathInjectionAndInvalidIds() {
        assertTrue(PachiRepository.isValidDocumentId("machine_01-abcXYZ"))
        assertFalse(PachiRepository.isValidDocumentId(""))
        assertFalse(PachiRepository.isValidDocumentId("../other/doc"))
        assertFalse(PachiRepository.isValidDocumentId("users/bob/machines/m1"))
        assertFalse(PachiRepository.isValidDocumentId("bad id with spaces"))
        assertFalse(PachiRepository.isValidDocumentId("a".repeat(129)))
    }

    @Test
    fun jackpotSpinsAndPostHitOffset_accumulateNormalSpinsAccurately() {
        // Cycle 1: 0G -> hit at 215G (215 normal spins)
        // Post-hit ST ends at 100G -> played to 285G (185 normal spins)
        // Total normal spins = 215 + 185 = 400G over 20,000 yen (20 units -> 20.0/1k)
        val afterJackpot = Machine(
            id = "m_jackpot",
            name = "大当たりテスト機",
            border = 18.0,
            exchangeRate = 25.0,
            hasYuTime = false,
            startSpins = 100,
            currentSpins = 285,
            accumulatedNormalSpins = 215,
            hitSpins = listOf(215),
            investedYen = 20_000,
            investedBalls = 0,
            outputBalls = 5_500
        )

        val metrics = PachinkoCalculator.calculateMachineMetrics(afterJackpot)
        assertEquals(215, metrics.accumulatedNormalSpins)
        assertEquals(185, metrics.currentCycleSpins)
        assertEquals(400, metrics.normalSpins)
        assertEquals(20.0, metrics.rotationRate, 0.01)
        assertEquals(2.0, metrics.borderDiff, 0.01)
        assertTrue(metrics.expectedWorkValueYen in 2215..2230)

        // Immediately after ST ends (currentSpins == startSpins == 100), prior spins still count cleanly
        val rightAfterSt = afterJackpot.copy(currentSpins = 100, investedYen = 10_000)
        val rightAfterMetrics = PachinkoCalculator.calculateMachineMetrics(rightAfterSt)
        assertEquals(0, rightAfterMetrics.currentCycleSpins)
        assertEquals(215, rightAfterMetrics.normalSpins)
        assertEquals(21.5, rightAfterMetrics.rotationRate, 0.01)
    }

    @Test
    fun incremental1kStepping_worksFromZeroAndAnyStartSpin() {
        // Start from 0G -> 1st 1k reaches 19G -> 2nd 1k reaches 41G (+22G)
        val startZero = Machine(
            id = "m_step_zero",
            name = "0G開始テスト",
            border = 18.0,
            exchangeRate = 25.0,
            startSpins = 0,
            currentSpins = 0,
            investedYen = 0
        )
        assertEquals(0, PachinkoCalculator.calculateMachineMetrics(startZero).normalSpins)

        val afterFirst1k = startZero.copy(currentSpins = 19, investedYen = 1_000)
        val firstMetrics = PachinkoCalculator.calculateMachineMetrics(afterFirst1k)
        assertEquals(19, firstMetrics.normalSpins)
        assertEquals(19.0, firstMetrics.rotationRate, 0.01)

        val afterSecond1k = afterFirst1k.copy(currentSpins = 41, investedYen = 2_000)
        val secondMetrics = PachinkoCalculator.calculateMachineMetrics(afterSecond1k)
        assertEquals(41, secondMetrics.normalSpins)
        assertEquals(20.5, secondMetrics.rotationRate, 0.01)

        // Start from mid-game 150G -> 1st 1k reaches 170G (+20G) -> 2nd 1k adds 18G (188G)
        val startMid = startZero.copy(startSpins = 150, currentSpins = 150, investedYen = 0)
        assertEquals(0, PachinkoCalculator.calculateMachineMetrics(startMid).normalSpins)

        val midAfter2k = startMid.copy(currentSpins = 188, investedYen = 2_000)
        val midMetrics = PachinkoCalculator.calculateMachineMetrics(midAfter2k)
        assertEquals(38, midMetrics.normalSpins)
        assertEquals(19.0, midMetrics.rotationRate, 0.01)
    }

    @Test
    fun expectedValueSimulator_supportsDetailedSpecReplayAnd1YenRate() {
        // Detailed spec: totalProb 1/95, avg output 1400, support delta +50 -> 1450 balls / 95 spins = 15.263 balls/spin
        // Equal border (250 balls/1k) = 250 / 15.26315 = 16.379/1k
        val detailed = PachinkoCalculator.simulateExpectedValue(
            ExpectedValueSimInput(
                ballLendingYen = 4.0,
                exchangeRate = 28.0,
                rotationRate = 20.0,
                useDetailedSpec = true,
                totalProbabilityDenom = 95.0,
                avgOutputBallsPerHit = 1400.0,
                supportBallDeltaPerHit = 50,
                heldBallRatioPercent = 60,
                replayLimitBalls = 0,
                normalSpins = 2000,
                spinsPerHour = 200
            )
        )
        assertEquals(250.0, detailed.ballsPer1k, 0.01)
        assertEquals(1450.0, detailed.effectiveOutputPerHit, 0.01)
        assertTrue(detailed.heldBallBorder in 16.3..16.5)
        assertTrue(detailed.cashBorder > detailed.heldBallBorder)
        assertTrue(detailed.heldBallUnitValue > detailed.cashUnitValue)
        assertTrue(detailed.expectedProfitYen > 10_000)
        assertTrue(detailed.expectedHourlyWageYen > 1_000)
        assertEquals(10.0, detailed.estimatedHours, 0.01)
        assertEquals(6, detailed.rateTable.size)
        assertTrue(detailed.rateTable.any { it.isCurrentRate && it.rotationRate == 20.0 })

        // Adding 2,500-ball cho-dama replay limit increases effective held-ball ratio and EV
        val withReplay = PachinkoCalculator.simulateExpectedValue(
            ExpectedValueSimInput(
                ballLendingYen = 4.0,
                exchangeRate = 28.0,
                rotationRate = 20.0,
                useDetailedSpec = true,
                totalProbabilityDenom = 95.0,
                avgOutputBallsPerHit = 1400.0,
                supportBallDeltaPerHit = 50,
                heldBallRatioPercent = 60,
                replayLimitBalls = 2500,
                normalSpins = 2000,
                spinsPerHour = 200
            )
        )
        assertTrue(withReplay.effectiveHeldRatioPercent > detailed.effectiveHeldRatioPercent)
        assertTrue(withReplay.expectedProfitYen > detailed.expectedProfitYen)

        // 1-yen pachinko (1000 balls per 1k, 100 balls per 100 yen equal exchange) scales 4-yen equal border x4
        val oneYen = PachinkoCalculator.simulateExpectedValue(
            ExpectedValueSimInput(
                ballLendingYen = 1.0,
                exchangeRate = 100.0,
                rotationRate = 80.0,
                useDetailedSpec = false,
                equalBorder = 18.0,
                heldBallRatioPercent = 100,
                normalSpins = 2000,
                spinsPerHour = 200
            )
        )
        assertEquals(1000.0, oneYen.ballsPer1k, 0.01)
        assertEquals(72.0, oneYen.heldBallBorder, 0.05)
        assertTrue(oneYen.expectedProfitYen > 0)
        assertTrue(oneYen.expectedHourlyWageYen > 0)
    }

    @Test
    fun liveProMetricsAndMachineBreakdown_computeAccurately() {
        val mixedMachine = Machine(
            id = "m_pro",
            name = "エヴァ15",
            border = 17.5,
            exchangeRate = 28.0,
            startSpins = 0,
            currentSpins = 400,
            investedYen = 10_000, // 10 cash units
            investedBalls = 2_500, // 10 held-ball units -> 50% held ratio, 20.0/1k
            outputBalls = 5_000
        )
        val metrics = PachinkoCalculator.calculateMachineMetrics(mixedMachine)
        assertEquals(50.0, metrics.heldBallRatioPercent, 0.01)
        assertTrue(metrics.heldBallUnitValuePerSpin > metrics.cashUnitValuePerSpin)
        assertTrue(metrics.expectedHourlyWageYen > 0)

        val sessions = listOf(
            PlaySession(
                id = "s1",
                machineName = "エヴァ15",
                normalSpins = 1000,
                rotationRate = 20.0,
                expectedValueYen = 10_000,
                actualProfitYen = 15_000,
                hitCount = 4
            ),
            PlaySession(
                id = "s2",
                machineName = "エヴァ15",
                normalSpins = 500,
                rotationRate = 17.0,
                expectedValueYen = 1_000,
                actualProfitYen = -5_000,
                hitCount = 1
            ),
            PlaySession(
                id = "s3",
                machineName = "大海物語5",
                normalSpins = 800,
                rotationRate = 21.0,
                expectedValueYen = 8_000,
                actualProfitYen = 12_000,
                hitCount = 3
            )
        )
        val breakdown = PachinkoCalculator.calculateMachineBreakdown(sessions)
        assertEquals(2, breakdown.size)
        // Sorted by totalNormalSpins descending: エヴァ15 (1500) first, 大海物語5 (800) second
        assertEquals("エヴァ15", breakdown[0].machineName)
        assertEquals(2, breakdown[0].sessionCount)
        assertEquals(1500, breakdown[0].totalNormalSpins)
        assertEquals(5, breakdown[0].totalHits)
        assertEquals(19.0, breakdown[0].averageRotationRate, 0.01)
        assertEquals(11_000, breakdown[0].totalExpectedValueYen)
        assertEquals(10_000, breakdown[0].totalActualProfitYen)
        assertEquals(-1_000, breakdown[0].luckGapYen)
    }

    @Test
    fun borderConsistency_heldBallAtEqualBorderProducesZeroPhantomEv() {
        val catalogItem = CatalogMachineEntity(
            code = "test_28",
            name = "テスト28玉機種",
            maker = "SANKYO",
            releaseYear = 2026,
            releaseMonth = 1,
            specType = "ミドル",
            probabilityLabel = "1/319.7",
            equalBorder = 17.5,
            hasYuTime = false,
            yuTimeCeiling = 0,
            hasLuckyTrigger = true
        )
        // Pure cash border at 28 balls/100 yen = 17.5 * (28 / 25) = 19.6
        val border28 = catalogItem.borderForExchangeRate(28.0)
        assertEquals(19.6, border28, 0.01)

        // Playing 100% held balls at exact equal border (17.5/1k) over 2,000 spins -> ~0 yen EV (not +3,220!)
        val heldOnlyMachine = Machine(
            id = "m_held_zero",
            name = catalogItem.name,
            border = border28,
            exchangeRate = 28.0,
            startSpins = 0,
            currentSpins = 1750,
            investedYen = 0,
            investedBalls = 25_000 // 100 units -> 17.5 spins / 250 balls
        )
        val metrics = PachinkoCalculator.calculateMachineMetrics(heldOnlyMachine)
        assertEquals(17.5, metrics.rotationRate, 0.01)
        assertEquals(0.0, metrics.heldBallUnitValuePerSpin, 0.05)
        assertTrue("Expected ~0 yen work value, got ${metrics.expectedWorkValueYen}", metrics.expectedWorkValueYen in -10..10)

        // Round-trip back to equal border matches original 17.5 exactly
        val recoveredEqual = border28 * (25.0 / 28.0)
        assertEquals(17.5, recoveredEqual, 0.01)
    }

    @Test
    fun yuTimeApproachingCeiling_doesNotRetroactivelyInflatePastWorkValue() {
        val dryMachine = Machine(
            id = "m_yutime_dry",
            name = "甘海遊タイム",
            border = 18.0,
            exchangeRate = 25.0,
            hasYuTime = true,
            yuTimeCeiling = 299,
            startSpins = 0,
            currentSpins = 250,
            investedYen = 13_889, // ~18.0/1k (right on flat border)
            yuTimeRemaining = 49
        )
        val metrics = PachinkoCalculator.calculateMachineMetrics(dryMachine)
        // Forward-looking effective border drops sharply, but past 250 spins played at 18.0/1k should still be ~0 yen
        assertTrue(metrics.effectiveBorder < 15.0)
        assertTrue("Past work value should not inflate retroactively, got ${metrics.expectedWorkValueYen}", metrics.expectedWorkValueYen in -50..50)
        assertNotNull(metrics.yuTimeMetrics)
        assertTrue(metrics.yuTimeMetrics!!.expectedValueAtActualYen > 1000)
    }

    @Test
    fun hitLogEncodingAndYuTimeRemainingAtStart_areExact() {
        val records = listOf(
            HitRecord(startSpins = 0, hitSpins = 200, bonusBalls = 4000),
            HitRecord(startSpins = 100, hitSpins = 250, bonusBalls = 3000)
        )
        val encoded = encodeHitLog(records)
        assertEquals("0:200:4000,100:250:3000", encoded)
        assertEquals(records, parseHitLog(encoded))

        // Session with no hits: started at 150G on 299G ceiling, played to 250G (remaining now 49G) -> start remaining was 149G
        val noHitYuTime = Machine(
            id = "m_yt_start_1",
            name = "遊タイム機",
            hasYuTime = true,
            yuTimeCeiling = 299,
            startSpins = 150,
            currentSpins = 250,
            yuTimeRemaining = 49
        )
        assertEquals(149, PachinkoCalculator.calculateYuTimeRemainingAtStart(noHitYuTime))

        // Session with hits: first hit started at 120G -> start remaining was 179G even though current remaining is 299G
        val withHitYuTime = noHitYuTime.copy(
            startSpins = 0,
            currentSpins = 0,
            hitSpins = listOf(220),
            hitLog = "120:220:3500",
            yuTimeRemaining = 299
        )
        assertEquals(179, PachinkoCalculator.calculateYuTimeRemainingAtStart(withHitYuTime))
    }
}


