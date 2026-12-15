package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Machine
import com.example.domain.ExpectedValueSimInput
import com.example.domain.ExpectedValueSimResult
import com.example.domain.PachinkoCalculator
import com.example.ui.components.PresetCatalogDialog
import com.example.ui.components.formatInt
import com.example.ui.components.formatSignedYen
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SimulatorScreen(
    myMachines: List<Machine>,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var loadedMachineName by rememberSaveable { mutableStateOf("") }
    var ballLendingYen by rememberSaveable { mutableDoubleStateOf(4.0) }
    var exchangeRateInput by rememberSaveable { mutableStateOf("28.0") }
    var rotationRateInput by rememberSaveable { mutableStateOf("20.0") }

    var useDetailedSpec by rememberSaveable { mutableStateOf(false) }
    var equalBorderInput by rememberSaveable { mutableStateOf("17.5") }
    var outputAdjPercent by rememberSaveable { mutableDoubleStateOf(0.0) }

    var totalProbInput by rememberSaveable { mutableStateOf("95.0") }
    var avgOutputInput by rememberSaveable { mutableStateOf("1400") }
    var supportDeltaBalls by rememberSaveable { mutableIntStateOf(0) }

    var heldBallRatio by rememberSaveable { mutableIntStateOf(65) }
    var replayLimitBalls by rememberSaveable { mutableIntStateOf(0) }
    var normalSpinsInput by rememberSaveable { mutableStateOf("2000") }
    var spinsPerHour by rememberSaveable { mutableIntStateOf(200) }

    var showCatalogPicker by remember { mutableStateOf(false) }

    val parsedExchange = exchangeRateInput.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 10.0 }
        ?: (100.0 / ballLendingYen)
    val parsedRotation = rotationRateInput.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 1.0 }
        ?: if (ballLendingYen <= 1.5) 75.0 else 20.0
    val parsedEqualBorder = equalBorderInput.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 1.0 } ?: 17.5
    val parsedTotalProb = totalProbInput.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 1.0 } ?: 95.0
    val parsedAvgOutput = avgOutputInput.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 50.0 } ?: 1400.0
    val parsedNormalSpins = normalSpinsInput.toIntOrNull()?.coerceIn(1, 50_000) ?: 2000

    val simInput = remember(
        ballLendingYen,
        parsedExchange,
        parsedRotation,
        useDetailedSpec,
        parsedEqualBorder,
        outputAdjPercent,
        parsedTotalProb,
        parsedAvgOutput,
        supportDeltaBalls,
        heldBallRatio,
        replayLimitBalls,
        parsedNormalSpins,
        spinsPerHour
    ) {
        ExpectedValueSimInput(
            ballLendingYen = ballLendingYen,
            exchangeRate = parsedExchange,
            rotationRate = parsedRotation,
            useDetailedSpec = useDetailedSpec,
            equalBorder = parsedEqualBorder,
            outputAdjustmentPercent = outputAdjPercent,
            totalProbabilityDenom = parsedTotalProb,
            avgOutputBallsPerHit = parsedAvgOutput,
            supportBallDeltaPerHit = supportDeltaBalls,
            heldBallRatioPercent = heldBallRatio,
            replayLimitBalls = replayLimitBalls,
            normalSpins = parsedNormalSpins,
            spinsPerHour = spinsPerHour
        )
    }

    val result = remember(simInput) {
        PachinkoCalculator.simulateExpectedValue(simInput)
    }

    val exchangePresets = remember(ballLendingYen) {
        when {
            ballLendingYen >= 3.5 -> listOf(
                "25.0" to "等価(4.0円)",
                "28.0" to "28玉(3.57円)",
                "30.0" to "30玉(3.33円)",
                "33.0" to "33玉(3.03円)"
            )
            ballLendingYen >= 1.5 -> listOf(
                "50.0" to "等価(2.0円)",
                "56.0" to "56玉(1.79円)",
                "60.0" to "60玉(1.67円)"
            )
            else -> listOf(
                "100.0" to "等価(1.0円)",
                "112.0" to "112玉(0.89円)",
                "120.0" to "120玉(0.83円)",
                "125.0" to "125玉(0.80円)"
            )
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Expected Value & Hourly Wage Result Card
            SimulatorHeroCard(
                loadedMachineName = loadedMachineName,
                ballLendingYen = ballLendingYen,
                normalSpins = parsedNormalSpins,
                spinsPerHour = spinsPerHour,
                result = result
            )

            // Quick Load from DB or My Machines
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "機種スペック読込",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        OutlinedButton(
                            onClick = { showCatalogPicker = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("simulator_pick_catalog_button")
                        ) {
                            Text("機種DBから選択", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (myMachines.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(myMachines, key = { it.id }) { machine ->
                                FilterChip(
                                    selected = loadedMachineName == machine.name,
                                    onClick = {
                                        loadedMachineName = machine.name
                                        ballLendingYen = 4.0
                                        exchangeRateInput = String.format(Locale.US, "%.1f", machine.exchangeRate)
                                        // Derive 4-yen equal border from stored cash border & exchange rate
                                        val approxEqual = (machine.border * (25.0 / machine.exchangeRate))
                                            .coerceIn(1.0, 100.0)
                                        equalBorderInput = String.format(Locale.US, "%.1f", approxEqual)
                                        val estOutput = 1400.0
                                        val estProb = (estOutput * approxEqual / 250.0).coerceIn(10.0, 1000.0)
                                        totalProbInput = String.format(Locale.US, "%.1f", estProb)
                                        avgOutputInput = estOutput.roundToInt().toString()
                                        val metrics = PachinkoCalculator.calculateMachineMetrics(machine)
                                        if (metrics.rotationRate >= 5.0) {
                                            rotationRateInput = String.format(Locale.US, "%.1f", metrics.rotationRate)
                                        }
                                        if (metrics.totalUnits > 0.0) {
                                            heldBallRatio = metrics.heldBallRatioPercent.roundToInt()
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = machine.name,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 170.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("simulator_load_machine_${machine.id}")
                                )
                            }
                        }
                    }
                }
            }

            // Lending Rate, Exchange Rate & Spec Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "貸玉レート・換金率・機種条件",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    // Ball lending rate (4円 / 2円 / 1円)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(
                            4.0 to "4円パチンコ",
                            2.0 to "2円パチンコ",
                            1.0 to "1円パチンコ"
                        ).forEach { (rateVal, label) ->
                            FilterChip(
                                selected = ballLendingYen == rateVal,
                                onClick = {
                                    if (ballLendingYen != rateVal) {
                                        val ratio = ballLendingYen / rateVal
                                        ballLendingYen = rateVal
                                        exchangeRateInput = when {
                                            rateVal >= 3.5 -> "28.0"
                                            rateVal >= 1.5 -> "56.0"
                                            else -> "112.0"
                                        }
                                        val scaledRate = (parsedRotation * ratio).coerceIn(1.0, 400.0)
                                        rotationRateInput = String.format(Locale.US, "%.1f", scaledRate)
                                    }
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("sim_lending_${rateVal.toInt()}")
                            )
                        }
                    }

                    // Exchange rate presets & direct input
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        exchangePresets.forEach { (presetVal, label) ->
                            FilterChip(
                                selected = exchangeRateInput == presetVal,
                                onClick = { exchangeRateInput = presetVal },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("sim_exchange_$presetVal")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = exchangeRateInput,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() || it == '.' }
                            if (filtered.count { it == '.' } <= 1) exchangeRateInput = filtered.take(6)
                        },
                        label = { Text("換金率 (100円あたり玉数)") },
                        suffix = { Text(String.format(Locale.US, "玉 (%.2f円)", result.yenPerBall)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sim_exchange_input")
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Mode toggle: Border Simple vs Total Probability + Payout (ashh.net pro mode)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilterChip(
                            selected = !useDetailedSpec,
                            onClick = { useDetailedSpec = false },
                            label = { Text("ボーダーから簡単計算", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("sim_mode_border_chip")
                        )
                        FilterChip(
                            selected = useDetailedSpec,
                            onClick = { useDetailedSpec = true },
                            label = { Text("トータル確率・出玉詳細", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("sim_mode_detailed_chip")
                        )
                    }

                    if (!useDetailedSpec) {
                        OutlinedTextField(
                            value = equalBorderInput,
                            onValueChange = { raw ->
                                val filtered = raw.filter { it.isDigit() || it == '.' }
                                if (filtered.count { it == '.' } <= 1) equalBorderInput = filtered.take(6)
                            },
                            label = { Text("等価ボーダー (4円基準)") },
                            suffix = { Text("回/1k") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sim_equal_border_input")
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "電サポ・出玉増減補正 (${String.format(Locale.US, "%+.0f%%", outputAdjPercent)})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(-10.0, -5.0, 0.0, 5.0, 10.0).forEach { pct ->
                                    FilterChip(
                                        selected = outputAdjPercent == pct,
                                        onClick = { outputAdjPercent = pct },
                                        label = {
                                            Text(
                                                text = if (pct == 0.0) "標準(0%)" else String.format(Locale.US, "%+.0f%%", pct),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier.testTag("sim_output_adj_${pct.toInt()}")
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = totalProbInput,
                                onValueChange = { raw ->
                                    val filtered = raw.filter { it.isDigit() || it == '.' }
                                    if (filtered.count { it == '.' } <= 1) totalProbInput = filtered.take(6)
                                },
                                label = { Text("トータル確率") },
                                prefix = { Text("1/") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sim_total_prob_input")
                            )
                            OutlinedTextField(
                                value = avgOutputInput,
                                onValueChange = { raw ->
                                    avgOutputInput = raw.filter(Char::isDigit).take(5)
                                },
                                label = { Text("1回平均出玉") },
                                suffix = { Text("玉") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sim_avg_output_input")
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "電サポ・オーバー入賞 玉増減 (${if (supportDeltaBalls >= 0) "+$supportDeltaBalls" else "$supportDeltaBalls"}玉/回 → 実効 ${formatInt(result.effectiveOutputPerHit.roundToInt())}玉)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(-100, -50, 0, 50, 100).forEach { delta ->
                                    FilterChip(
                                        selected = supportDeltaBalls == delta,
                                        onClick = { supportDeltaBalls = delta },
                                        label = {
                                            Text(
                                                text = if (delta == 0) "±0玉" else "${if (delta > 0) "+" else ""}${delta}玉",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier.testTag("sim_support_delta_$delta")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Rotation Rate, Held-Ball Ratio, Replay Limit & Play Volume Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "回転率・持ち玉比率・稼働条件",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    // Rotation rate + quick steppers
                    OutlinedTextField(
                        value = rotationRateInput,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() || it == '.' }
                            if (filtered.count { it == '.' } <= 1) rotationRateInput = filtered.take(6)
                        },
                        label = { Text("想定 / 実測回転率 (${formatInt(result.ballsPer1k.roundToInt())}玉あたり)") },
                        suffix = { Text("回/1k", fontWeight = FontWeight.Bold) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleLarge,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sim_rotation_rate_input")
                    )

                    val stepList = if (ballLendingYen <= 1.5) {
                        listOf(-5.0 to "-5", -2.0 to "-2", 2.0 to "+2", 5.0 to "+5")
                    } else {
                        listOf(-1.0 to "-1.0", -0.5 to "-0.5", 0.5 to "+0.5", 1.0 to "+1.0")
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        stepList.forEach { (delta, label) ->
                            FilledTonalButton(
                                onClick = {
                                    val next = (parsedRotation + delta).coerceIn(1.0, 300.0)
                                    rotationRateInput = String.format(Locale.US, "%.1f", next)
                                },
                                contentPadding = PaddingValues(0.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sim_rate_step_$label")
                            ) {
                                Text(label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Held-ball ratio slider & presets
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "持ち玉比率",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = if (replayLimitBalls > 0) {
                                    "基本 $heldBallRatio% → 再プレイ込 ${result.effectiveHeldRatioPercent.roundToInt()}%"
                                } else {
                                    "$heldBallRatio% (現金 ${100 - heldBallRatio}%)"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = heldBallRatio.toFloat(),
                            onValueChange = { heldBallRatio = (it / 5f).roundToInt() * 5 },
                            valueRange = 0f..100f,
                            modifier = Modifier.testTag("sim_held_ratio_slider")
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                0 to "0% 現金のみ",
                                50 to "50%",
                                65 to "65% 標準",
                                80 to "80%",
                                100 to "100% 持ち玉"
                            ).forEach { (ratio, label) ->
                                FilterChip(
                                    selected = heldBallRatio == ratio,
                                    onClick = { heldBallRatio = ratio },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("sim_held_ratio_$ratio")
                                )
                            }
                        }
                    }

                    // Cho-dama replay limit
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "貯玉再プレイ上限 (1日)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                0 to "なし",
                                1250 to "1,250玉",
                                2500 to "2,500玉",
                                5000 to "5,000玉",
                                10000 to "1万玉"
                            ).forEach { (limit, label) ->
                                FilterChip(
                                    selected = replayLimitBalls == limit,
                                    onClick = { replayLimitBalls = limit },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("sim_replay_$limit")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Normal spins & Hourly speed
                    OutlinedTextField(
                        value = normalSpinsInput,
                        onValueChange = { raw -> normalSpinsInput = raw.filter(Char::isDigit).take(5) },
                        label = { Text("通常時 総回転数") },
                        suffix = { Text("G") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sim_normal_spins_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(500, 1000, 1500, 2000, 2500).forEach { spins ->
                            FilterChip(
                                selected = parsedNormalSpins == spins,
                                onClick = { normalSpinsInput = spins.toString() },
                                label = { Text("${formatInt(spins)}G", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("sim_spins_preset_$spins")
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "時間効率 (通常回転数 / 1時間): ${spinsPerHour}G/h",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(160, 180, 200, 220, 240).forEach { speed ->
                                FilterChip(
                                    selected = spinsPerHour == speed,
                                    onClick = { spinsPerHour = speed },
                                    label = { Text("${speed}G/h", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("sim_speed_$speed")
                                )
                            }
                        }
                    }
                }
            }

            // Rate Comparison Quick Table (ashh.net style)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Calculate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "回転率別 期待収支・時給早見表 (${formatInt(parsedNormalSpins)}G)",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "回転率",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(0.9f)
                        )
                        Text(
                            text = "1回転単価",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(0.9f)
                        )
                        Text(
                            text = "期待収支",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1.1f)
                        )
                        Text(
                            text = "期待時給",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1.0f)
                        )
                    }

                    result.rateTable.forEach { row ->
                        Surface(
                            color = if (row.isCurrentRate) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            border = if (row.isCurrentRate) {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                            } else null,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%.1f/1k", row.rotationRate),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (row.isCurrentRate) FontWeight.Bold else FontWeight.Medium,
                                    color = if (row.isCurrentRate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(0.9f)
                                )
                                Text(
                                    text = String.format(Locale.US, "%+.1f円", row.unitValuePerSpin),
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.End,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(0.9f)
                                )
                                Text(
                                    text = formatSignedYen(row.expectedProfitYen),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End,
                                    color = if (row.expectedProfitYen >= 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                    modifier = Modifier.weight(1.1f)
                                )
                                Text(
                                    text = formatSignedYen(row.hourlyWageYen),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End,
                                    color = if (row.hourlyWageYen >= 0) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                    modifier = Modifier.weight(1.0f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCatalogPicker) {
        PresetCatalogDialog(
            onDismiss = { showCatalogPicker = false },
            onSelectPreset = { preset, _, pickedRate ->
                loadedMachineName = preset.name
                ballLendingYen = 4.0
                exchangeRateInput = String.format(Locale.US, "%.1f", pickedRate)
                equalBorderInput = String.format(Locale.US, "%.1f", preset.equalBorder)
                val estOutput = when {
                    preset.specSummary.contains("1/99") || preset.specSummary.contains("甘") -> 650.0
                    preset.specSummary.contains("1/199") || preset.specSummary.contains("ライト") -> 1050.0
                    else -> 1400.0
                }
                val estProb = (estOutput * preset.equalBorder / 250.0).coerceIn(10.0, 1000.0)
                totalProbInput = String.format(Locale.US, "%.1f", estProb)
                avgOutputInput = estOutput.roundToInt().toString()
                rotationRateInput = String.format(Locale.US, "%.1f", (preset.equalBorder + 2.0))
                showCatalogPicker = false
            }
        )
    }
}

@Composable
private fun SimulatorHeroCard(
    loadedMachineName: String,
    ballLendingYen: Double,
    normalSpins: Int,
    spinsPerHour: Int,
    result: ExpectedValueSimResult
) {
    val isPositive = result.expectedProfitYen >= 0
    val accentColor = if (isPositive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("simulator_hero_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accentColor.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.15f),
                            radius = size.width * 0.65f
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.15f),
                        radius = size.width * 0.65f
                    )
                }
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (loadedMachineName.isNotBlank()) loadedMachineName else "期待収支・時給シミュレーター",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.0f円パチ • %sG (約%.1f時間 / %dG/h)",
                            ballLendingYen,
                            formatInt(normalSpins),
                            result.estimatedHours,
                            spinsPerHour
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1.1f)) {
                    Text(
                        text = "期待収支 (仕事量)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatSignedYen(result.expectedProfitYen),
                        style = MaterialTheme.typography.displayMedium,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("sim_expected_profit_text")
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.weight(0.9f)
                ) {
                    Text(
                        text = "期待時給",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${formatSignedYen(result.expectedHourlyWageYen)}/h",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (result.expectedHourlyWageYen >= 0) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("sim_hourly_wage_text")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SimMetricTile(
                    label = "実質ボーダー",
                    value = String.format(Locale.US, "%.1f/1k", result.effectiveBorder),
                    sub = String.format(Locale.US, "持%.1f / 現%.1f", result.heldBallBorder, result.cashBorder),
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                SimMetricTile(
                    label = "1回転単価",
                    value = String.format(Locale.US, "%+.1f円", result.blendedUnitValue),
                    sub = String.format(Locale.US, "持%+.1f / 現%+.1f", result.heldBallUnitValue, result.cashUnitValue),
                    accent = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                SimMetricTile(
                    label = "実質持ち玉率",
                    value = String.format(Locale.US, "%.0f%%", result.effectiveHeldRatioPercent),
                    sub = String.format(Locale.US, "%.2f円交換", result.yenPerBall),
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(0.9f)
                )
            }
        }
    }
}

@Composable
private fun SimMetricTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
