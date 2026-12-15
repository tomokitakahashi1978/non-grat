package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.Machine
import com.example.domain.MachineMetrics
import java.text.NumberFormat
import java.util.Locale

fun formatSignedYen(amount: Int): String {
    val nf = NumberFormat.getNumberInstance(Locale.JAPAN)
    return when {
        amount > 0 -> "+¥${nf.format(amount)}"
        amount < 0 -> "-¥${nf.format(-amount)}"
        else -> "¥0"
    }
}

fun formatYen(amount: Int): String {
    val nf = NumberFormat.getNumberInstance(Locale.JAPAN)
    return "¥${nf.format(amount)}"
}

fun formatInt(value: Int): String {
    return NumberFormat.getNumberInstance(Locale.JAPAN).format(value)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MachineSettingDialog(
    machine: Machine?,
    onDismiss: () -> Unit,
    onSave: (String, Double, Double, Boolean, Int) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()
    var name by remember(machine) { mutableStateOf(machine?.name ?: "") }
    var border by remember(machine) { mutableStateOf(machine?.border?.toString() ?: "18.0") }
    var rate by remember(machine) { mutableStateOf(machine?.exchangeRate?.toString() ?: "28.0") }
    var hasYuTime by remember(machine) { mutableStateOf(machine?.hasYuTime ?: false) }
    var yuTimeCeiling by remember(machine) {
        mutableStateOf(
            if (machine != null && machine.yuTimeCeiling > 0) machine.yuTimeCeiling.toString() else "299"
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showCatalogPicker by remember { mutableStateOf(false) }

    val exchangePresets = remember {
        listOf(
            "25.0" to "等価 (4.0円)",
            "28.0" to "28玉 (3.57円)",
            "30.0" to "30玉 (3.33円)",
            "33.0" to "33玉 (3.03円)"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = stringResource(if (machine == null) R.string.register_machine else R.string.machine_settings),
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (machine == null) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { showCatalogPicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_preset_catalog_from_dialog")
                    ) {
                        Text("デジパチ全機種ボーダーDBから自動入力")
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(60)
                        validationError = null
                    },
                    label = { Text(stringResource(R.string.machine_name_label)) },
                    placeholder = { Text("例: PA大海物語5 アグネス") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("machine_name_input")
                )

                OutlinedTextField(
                    value = border,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == '.' }
                        if (filtered.count { it == '.' } <= 1) {
                            border = filtered.take(6)
                        }
                        validationError = null
                    },
                    label = { Text("現金ボーダー (交換率基準)") },
                    suffix = { Text("回/1k") },
                    supportingText = {
                        val bVal = border.toDoubleOrNull()
                        val rVal = rate.toDoubleOrNull()
                        if (bVal != null && bVal >= 1.0 && rVal != null && rVal >= 10.0) {
                            val equalApprox = bVal * (25.0 / rVal)
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "等価/持玉ボーダー換算: 約%.1f回/1k",
                                    equalApprox
                                )
                            )
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("machine_border_input")
                )

                OutlinedTextField(
                    value = rate,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == '.' }
                        if (filtered.count { it == '.' } <= 1) {
                            rate = filtered.take(6)
                        }
                        validationError = null
                    },
                    label = { Text(stringResource(R.string.exchange_rate_label)) },
                    suffix = { Text("玉/100円") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("machine_rate_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    exchangePresets.forEach { (presetValue, presetLabel) ->
                        FilterChip(
                            selected = rate == presetValue,
                            onClick = {
                                rate = presetValue
                                validationError = null
                            },
                            label = {
                                Text(
                                    text = presetLabel,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = hasYuTime,
                        onCheckedChange = {
                            hasYuTime = it
                            validationError = null
                        },
                        modifier = Modifier.testTag("machine_yutime_checkbox")
                    )
                    Text(
                        text = stringResource(R.string.yutime_equipped_label),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }

                if (hasYuTime) {
                    OutlinedTextField(
                        value = yuTimeCeiling,
                        onValueChange = {
                            yuTimeCeiling = it.filter { ch -> ch.isDigit() }.take(4)
                            validationError = null
                        },
                        label = { Text(stringResource(R.string.yutime_ceiling_label)) },
                        suffix = { Text("回転") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("machine_yutime_ceiling_input")
                    )
                    Text(
                        text = stringResource(R.string.yutime_note),
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (validationError != null) {
                    Text(
                        text = validationError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val parsedBorder = border.toDoubleOrNull()
                    val parsedRate = rate.toDoubleOrNull()
                    val parsedCeiling = if (hasYuTime) yuTimeCeiling.toIntOrNull() else 0

                    when {
                        trimmedName.isEmpty() -> {
                            validationError = "機種名を入力してください。"
                        }
                        parsedBorder == null || !parsedBorder.isFinite() || parsedBorder < 1.0 || parsedBorder > 100.0 -> {
                            validationError = "ボーダーラインは 1.0〜100.0 の範囲で入力してください。"
                        }
                        parsedRate == null || !parsedRate.isFinite() || parsedRate < 10.0 || parsedRate > 100.0 -> {
                            validationError = "交換率は 10.0〜100.0 (玉/100円) で入力してください。"
                        }
                        hasYuTime && (parsedCeiling == null || parsedCeiling < 1 || parsedCeiling > 3000) -> {
                            validationError = "天井回転数は 1〜3000 の整数で入力してください。"
                        }
                        else -> {
                            onSave(
                                trimmedName,
                                parsedBorder,
                                parsedRate,
                                hasYuTime,
                                parsedCeiling ?: 0
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("machine_save_button")
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("machine_cancel_button")
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )

    if (showCatalogPicker) {
        PresetCatalogDialog(
            onDismiss = { showCatalogPicker = false },
            onSelectPreset = { preset, pickedBorder, pickedRate ->
                name = preset.name
                border = pickedBorder.toString()
                rate = pickedRate.toString()
                hasYuTime = preset.hasYuTime
                yuTimeCeiling = if (preset.hasYuTime && preset.yuTimeCeiling > 0) {
                    preset.yuTimeCeiling.toString()
                } else {
                    "299"
                }
                validationError = null
                showCatalogPicker = false
            }
        )
    }
}

@Composable
fun CounterDirectEditDialog(
    machine: Machine,
    onDismiss: () -> Unit,
    onApply: (
        startSpins: Int,
        currentSpins: Int,
        accumulatedNormalSpins: Int,
        investedYen: Int,
        investedBalls: Int,
        outputBalls: Int,
        yuTimeRemaining: Int,
        memo: String
    ) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()
    var startSpins by remember(machine) { mutableStateOf(machine.startSpins.toString()) }
    var currentSpins by remember(machine) { mutableStateOf(machine.currentSpins.toString()) }
    var accumulatedNormalSpins by remember(machine) {
        mutableStateOf(machine.accumulatedNormalSpins.toString())
    }
    var investedYen by remember(machine) { mutableStateOf(machine.investedYen.toString()) }
    var investedBalls by remember(machine) { mutableStateOf(machine.investedBalls.toString()) }
    var outputBalls by remember(machine) { mutableStateOf(machine.outputBalls.toString()) }
    var yuTimeRemaining by remember(machine) { mutableStateOf(machine.yuTimeRemaining.toString()) }
    var yuTimeManuallyEdited by remember(machine) { mutableStateOf(false) }
    var memo by remember(machine) { mutableStateOf(machine.memo) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(22.dp),
        title = { Text("稼働数値を直接編集") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startSpins,
                        onValueChange = { startSpins = it.filter(Char::isDigit).take(6) },
                        label = { Text("打ち始め") },
                        suffix = { Text("G") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_start_spins_input")
                    )
                    OutlinedTextField(
                        value = currentSpins,
                        onValueChange = { raw ->
                            val cleaned = raw.filter(Char::isDigit).take(6)
                            currentSpins = cleaned
                            if (machine.hasYuTime && machine.yuTimeCeiling > 0 && !yuTimeManuallyEdited) {
                                val parsedCurr = cleaned.toIntOrNull()
                                if (parsedCurr != null) {
                                    yuTimeRemaining = (machine.yuTimeCeiling - parsedCurr)
                                        .coerceIn(0, machine.yuTimeCeiling)
                                        .toString()
                                }
                            }
                        },
                        label = { Text("現在回転") },
                        suffix = { Text("G") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_current_spins_input")
                    )
                }

                OutlinedTextField(
                    value = accumulatedNormalSpins,
                    onValueChange = { accumulatedNormalSpins = it.filter(Char::isDigit).take(6) },
                    label = { Text("累計通常回転 (大当たり前)") },
                    suffix = { Text("G") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_accumulated_spins_input")
                )

                OutlinedTextField(
                    value = investedYen,
                    onValueChange = { investedYen = it.filter(Char::isDigit).take(7) },
                    label = { Text("現金投資") },
                    suffix = { Text("円") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_invested_yen_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = investedBalls,
                        onValueChange = { investedBalls = it.filter(Char::isDigit).take(6) },
                        label = { Text("持ち玉投資") },
                        suffix = { Text("玉") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_invested_balls_input")
                    )
                    OutlinedTextField(
                        value = outputBalls,
                        onValueChange = { outputBalls = it.filter(Char::isDigit).take(6) },
                        label = { Text("回収出玉") },
                        suffix = { Text("玉") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_output_balls_input")
                    )
                }

                if (machine.hasYuTime && machine.yuTimeCeiling > 0) {
                    OutlinedTextField(
                        value = yuTimeRemaining,
                        onValueChange = { raw ->
                            yuTimeManuallyEdited = true
                            yuTimeRemaining = raw.filter(Char::isDigit).take(4)
                        },
                        label = { Text("遊タイム残り (天井 ${machine.yuTimeCeiling}G)") },
                        suffix = { Text("G") },
                        supportingText = {
                            if (!yuTimeManuallyEdited) {
                                Text("現在回転数に自動連動中（手動入力で上書き可）")
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_yutime_remaining_input")
                    )
                }

                OutlinedTextField(
                    value = memo,
                    onValueChange = { memo = it.take(200) },
                    label = { Text("台番・メモ") },
                    placeholder = { Text("例: 123番台 ヘソ広め") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_memo_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sStart = startSpins.toIntOrNull() ?: 0
                    val sCurr = (currentSpins.toIntOrNull() ?: sStart).coerceAtLeast(sStart)
                    val sAcc = accumulatedNormalSpins.toIntOrNull() ?: 0
                    onApply(
                        sStart,
                        sCurr,
                        sAcc,
                        investedYen.toIntOrNull() ?: 0,
                        investedBalls.toIntOrNull() ?: 0,
                        outputBalls.toIntOrNull() ?: 0,
                        yuTimeRemaining.toIntOrNull() ?: machine.yuTimeRemaining,
                        memo
                    )
                },
                modifier = Modifier.testTag("edit_counter_apply_button")
            ) {
                Text("反映する")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
fun SaveSessionDialog(
    machine: Machine,
    metrics: MachineMetrics,
    onDismiss: () -> Unit,
    onConfirm: (memo: String, resetCounterAfterSave: Boolean) -> Unit
) {
    var memo by remember(machine) { mutableStateOf(machine.memo) }
    var resetCounter by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(22.dp),
        title = { Text("稼働を履歴に保存") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = machine.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("通常回転数", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${formatInt(metrics.normalSpins)} G", fontWeight = FontWeight.Bold)
                }
                if (machine.hitSpins.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("大当たり回数", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${machine.hitSpins.size} 回",
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("実測回転率", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = String.format(Locale.US, "%.1f 回/1k", metrics.rotationRate),
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("仕事量 (期待値)", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = formatSignedYen(metrics.expectedWorkValueYen),
                        color = if (metrics.expectedWorkValueYen >= 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("実収支", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = formatSignedYen(metrics.actualProfitYen),
                        color = if (metrics.actualProfitYen >= 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                OutlinedTextField(
                    value = memo,
                    onValueChange = { memo = it.take(200) },
                    label = { Text("稼働メモ (任意)") },
                    placeholder = { Text("ホール名・釘状況・台番など") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_session_memo_input")
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = resetCounter,
                        onCheckedChange = { resetCounter = it },
                        modifier = Modifier.testTag("save_session_reset_checkbox")
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "保存後にカウンターをリセット",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(memo, resetCounter) },
                modifier = Modifier.testTag("save_session_confirm_button")
            ) {
                Text("履歴に保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
