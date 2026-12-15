package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Machine

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JackpotRecordDialog(
    machine: Machine,
    initialHitSpins: Int,
    onDismiss: () -> Unit,
    onConfirm: (hitSpinCount: Int, postHitStartSpins: Int, bonusBalls: Int) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()

    var hitSpinInput by remember(machine.id, initialHitSpins) {
        mutableStateOf(if (initialHitSpins > 0) initialHitSpins.toString() else "")
    }
    var postHitStartInput by remember(machine.id) {
        mutableStateOf("0")
    }
    var bonusBallsInput by remember(machine.id) {
        mutableStateOf("")
    }

    val parsedHitSpin = hitSpinInput.toIntOrNull()?.coerceIn(0, 100_000)
    val parsedPostStart = postHitStartInput.toIntOrNull()?.coerceIn(0, 100_000) ?: 0
    val parsedBonusBalls = bonusBallsInput.toIntOrNull()?.coerceIn(0, 1_000_000) ?: 0

    val isHitBelowStart = parsedHitSpin != null && parsedHitSpin < machine.startSpins
    val cycleNormalSpins = if (parsedHitSpin != null && parsedHitSpin >= machine.startSpins) {
        parsedHitSpin - machine.startSpins
    } else {
        0
    }
    val nextTotalNormalSpins = (machine.accumulatedNormalSpins + cycleNormalSpins).coerceIn(0, 100_000)
    val nextYuTimeRemaining = if (machine.hasYuTime && machine.yuTimeCeiling > 0) {
        (machine.yuTimeCeiling - parsedPostStart).coerceIn(0, machine.yuTimeCeiling)
    } else {
        null
    }

    val canConfirm = parsedHitSpin != null && !isHitBelowStart

    val postHitPresets = remember {
        listOf(
            0 to "0G (即通常)",
            50 to "50G",
            70 to "70G",
            100 to "100G",
            120 to "120G",
            163 to "163G"
        )
    }
    val bonusBallPresets = remember {
        listOf(450, 1500, 3000, 5000)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(22.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "大当たり記録・当たり後処理",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "${machine.hitSpins.size + 1}回目の初当たりを記録します",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Hit spin count input
                OutlinedTextField(
                    value = hitSpinInput,
                    onValueChange = { raw -> hitSpinInput = raw.filter(Char::isDigit).take(6) },
                    label = { Text("大当たり回転数（データランプ）") },
                    placeholder = { Text("例: 215") },
                    suffix = { Text("G", fontWeight = FontWeight.Bold) },
                    isError = isHitBelowStart,
                    supportingText = {
                        if (isHitBelowStart) {
                            Text("現在の打ち始め(${formatInt(machine.startSpins)}G)以上を入力してください")
                        } else if (machine.startSpins > 0) {
                            Text("打ち始め ${formatInt(machine.startSpins)}G からの通常消化を自動加算")
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("jackpot_hit_spin_input")
                )

                // Live preview card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "今回の通常回転",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "+${formatInt(cycleNormalSpins)} G",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "記録後の累計通常回転",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${formatInt(nextTotalNormalSpins)} G",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (nextYuTimeRemaining != null) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "次回 遊タイム残り",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "残り ${formatInt(nextYuTimeRemaining)} G",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }

                // 2. Post-hit start spins (ST / 時短抜け)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "大当たり後の開始回転数（ST・時短抜け）",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "電サポ抜け後のデータランプ回転数を入れると、電サポ分を通常回転から自動で除外します。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        postHitPresets.forEach { (presetVal, label) ->
                            FilterChip(
                                selected = parsedPostStart == presetVal,
                                onClick = { postHitStartInput = presetVal.toString() },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("jackpot_post_preset_$presetVal")
                            )
                        }
                    }
                    OutlinedTextField(
                        value = postHitStartInput,
                        onValueChange = { raw -> postHitStartInput = raw.filter(Char::isDigit).take(6) },
                        label = { Text("大当たり後の開始回転数") },
                        placeholder = { Text("0") },
                        suffix = { Text("G") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("jackpot_post_start_input")
                    )
                }

                // 3. Optional bonus output balls
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "今回の獲得出玉（任意・回収出玉に加算）",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        bonusBallPresets.forEach { addVal ->
                            FilterChip(
                                selected = parsedBonusBalls == addVal,
                                onClick = { bonusBallsInput = addVal.toString() },
                                label = { Text("+${formatInt(addVal)}玉", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("jackpot_bonus_preset_$addVal")
                            )
                        }
                    }
                    OutlinedTextField(
                        value = bonusBallsInput,
                        onValueChange = { raw -> bonusBallsInput = raw.filter(Char::isDigit).take(6) },
                        label = { Text("獲得出玉 (+加算)") },
                        placeholder = { Text("0（後で入力も可）") },
                        suffix = { Text("玉") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("jackpot_bonus_balls_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canConfirm,
                onClick = {
                    val safeHit = parsedHitSpin ?: return@Button
                    focusManager.clearFocus()
                    onConfirm(safeHit, parsedPostStart, parsedBonusBalls)
                },
                modifier = Modifier.testTag("jackpot_confirm_button")
            ) {
                Text("記録して次回転へ")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("jackpot_cancel_button")
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
