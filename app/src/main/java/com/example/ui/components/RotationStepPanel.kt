package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Machine
import com.example.domain.MachineMetrics

@Composable
fun RotationStepPanel(
    machine: Machine,
    metrics: MachineMetrics,
    startSpinsInput: String,
    nextSpinInput: String,
    isDeltaMode: Boolean,
    showStartSpinEditor: Boolean,
    onToggleStartSpinEditor: () -> Unit,
    onStartSpinsInputChange: (String) -> Unit,
    onSaveStartSpins: (Int) -> Unit,
    onNextSpinInputChange: (String) -> Unit,
    onToggleDeltaMode: (Boolean) -> Unit,
    onApplyNextSpin: (nextCurrentSpins: Int, addCashYen: Int, addHeldBalls: Int) -> Unit,
    onOpenJackpotDialog: () -> Unit,
    onRemoveLastJackpot: () -> Unit,
    onDirectEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val rawNext = nextSpinInput.toIntOrNull()
    val computedTarget = when {
        rawNext == null -> null
        isDeltaMode -> (machine.currentSpins + rawNext).coerceIn(0, 100_000)
        else -> rawNext.coerceIn(0, 100_000)
    }
    val isTargetBelowStart = !isDeltaMode && computedTarget != null && computedTarget < machine.startSpins
    val canApply = computedTarget != null && !isTargetBelowStart
    val deltaFromSaved = if (computedTarget != null) computedTarget - machine.currentSpins else 0
    val previewCycleSpins = if (computedTarget != null && computedTarget >= machine.startSpins) {
        computedTarget - machine.startSpins
    } else {
        metrics.currentCycleSpins
    }
    val previewTotalNormal = (machine.accumulatedNormalSpins + previewCycleSpins).coerceIn(0, 100_000)

    val canSaveNextAsStart = !isDeltaMode &&
        rawNext != null &&
        machine.startSpins == 0 &&
        machine.currentSpins == 0 &&
        machine.investedYen == 0 &&
        machine.investedBalls == 0 &&
        machine.accumulatedNormalSpins == 0

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        // Section Header
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "回転数カウンター",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "現在の回転数を保ったまま次の1,000円分を入力・反映できます",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(
                onClick = onDirectEdit,
                modifier = Modifier.testTag("deck_direct_edit_button")
            ) {
                Text("一括編集")
            }
        }

        // Always-Visible Saved Rotation Strip (explicitly shows 0G as well)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                width = 1.dp,
                color = if (metrics.normalSpins > 0) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("saved_rotation_status_card")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (machine.hitSpins.isNotEmpty()) "開始 (当たり後)" else "開始回転",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${formatInt(machine.startSpins)} G",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1.1f)
                    ) {
                        Text(
                            text = "現在回転 (保存済)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${formatInt(machine.currentSpins)} G",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("saved_current_spins_text")
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "総通常消化",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${formatInt(metrics.normalSpins)} G",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (metrics.normalSpins > 0) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                if (metrics.accumulatedNormalSpins > 0) {
                    Text(
                        text = "内訳: 大当たり前 ${formatInt(metrics.accumulatedNormalSpins)}G + 現在区間 ${formatInt(metrics.currentCycleSpins)}G",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Start Spin / Post-Hit ST Editor Toggle
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = showStartSpinEditor,
                onClick = onToggleStartSpinEditor,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.BookmarkAdded,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(
                        text = if (machine.hitSpins.isNotEmpty()) {
                            "開始G・ST抜け保存 (${formatInt(machine.startSpins)}G)"
                        } else {
                            "開始回転を保存・変更 (${formatInt(machine.startSpins)}G)"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                modifier = Modifier.testTag("toggle_start_spins_chip")
            )
        }

        AnimatedVisibility(visible = showStartSpinEditor) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = startSpinsInput,
                        onValueChange = onStartSpinsInputChange,
                        label = {
                            Text(
                                if (machine.hitSpins.isNotEmpty()) {
                                    "大当たり後の開始回転 (0G〜)"
                                } else {
                                    "打ち始め回転数 (0G〜OK)"
                                }
                            )
                        },
                        placeholder = { Text("0") },
                        suffix = { Text("G") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                onSaveStartSpins(startSpinsInput.toIntOrNull() ?: 0)
                            }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("start_spins_input")
                    )
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            onSaveStartSpins(startSpinsInput.toIntOrNull() ?: 0)
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("save_start_spins_button")
                    ) {
                        Text("開始保存", fontWeight = FontWeight.Bold)
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(listOf(0, 50, 70, 100, 120, 163)) { preset ->
                        FilterChip(
                            selected = machine.startSpins == preset,
                            onClick = {
                                focusManager.clearFocus()
                                onSaveStartSpins(preset)
                            },
                            label = {
                                Text(
                                    text = if (preset == 0) "0Gで開始" else "ST抜け ${preset}G",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("post_hit_preset_$preset")
                        )
                    }
                }
            }
        }

        // Next Rotation Entry Mode Switcher (Lamp Reading vs +Delta Spins)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = !isDeltaMode,
                onClick = { onToggleDeltaMode(false) },
                label = { Text("ランプ回転数で入力", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("spin_mode_lamp_chip")
            )
            FilterChip(
                selected = isDeltaMode,
                onClick = { onToggleDeltaMode(true) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                },
                label = { Text("増えた回転数を加算", style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("spin_mode_delta_chip")
            )
        }

        // Next Rotation Text Input (never overwrites saved rotation until user applies)
        OutlinedTextField(
            value = nextSpinInput,
            onValueChange = onNextSpinInputChange,
            label = {
                Text(
                    if (isDeltaMode) {
                        "今回回った回転数（+加算）"
                    } else {
                        "次の回転数を入力（現在 ${formatInt(machine.currentSpins)}G）"
                    }
                )
            },
            placeholder = {
                Text(
                    if (isDeltaMode) {
                        "例: 19"
                    } else {
                        "例: ${machine.currentSpins + 19}"
                    }
                )
            },
            prefix = if (isDeltaMode) {
                {
                    Text(
                        text = "+",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else null,
            suffix = {
                Text(
                    text = "G",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            trailingIcon = if (nextSpinInput.isNotEmpty()) {
                {
                    IconButton(
                        onClick = { onNextSpinInputChange("") },
                        modifier = Modifier.testTag("clear_end_spins_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "入力中の回転数をクリア"
                        )
                    }
                }
            } else null,
            isError = isTargetBelowStart,
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineSmall,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    if (canApply && computedTarget != null) {
                        onApplyNextSpin(computedTarget, 0, 0)
                    }
                }
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("end_spins_input")
        )

        // Live preview / validation strip before applying
        if (isTargetBelowStart) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "開始回転(${formatInt(machine.startSpins)}G)以上の値を入力してください",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { onSaveStartSpins(0) },
                    modifier = Modifier.testTag("reset_start_spins_inline_button")
                ) {
                    Text("開始を0Gに")
                }
            }
        } else if (computedTarget != null) {
            val signedDelta = if (deltaFromSaved >= 0) "+${formatInt(deltaFromSaved)}" else formatInt(deltaFromSaved)
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "反映後: ${formatInt(machine.currentSpins)}G → ${formatInt(computedTarget)}G（今回 ${signedDelta}G / 総通常 ${formatInt(previewTotalNormal)}G）",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (!isDeltaMode && computedTarget < machine.currentSpins) {
                        Text(
                            text = "※保存済みの現在回転(${formatInt(machine.currentSpins)}G)より小さい値で上書き修正します",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // One-tap "Save as starting spin" helper when sitting down at any rotation (0G, 150G, etc.)
        if (canSaveNextAsStart && rawNext != null) {
            OutlinedButton(
                onClick = {
                    focusManager.clearFocus()
                    onSaveStartSpins(rawNext)
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_next_as_start_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.BookmarkAdded,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${formatInt(rawNext)}G を「開始回転」としていったん保存",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Atomic Apply Action Buttons (+¥1,000 / +250玉 / 回転のみ反映)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                enabled = canApply,
                onClick = {
                    computedTarget?.let { target ->
                        focusManager.clearFocus()
                        onApplyNextSpin(target, 1000, 0)
                    }
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1.15f)
                    .height(50.dp)
                    .testTag("apply_next_spin_cash_1000_button")
            ) {
                Text(
                    text = "+¥1,000反映",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FilledTonalButton(
                enabled = canApply,
                onClick = {
                    computedTarget?.let { target ->
                        focusManager.clearFocus()
                        onApplyNextSpin(target, 0, 250)
                    }
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1.05f)
                    .height(50.dp)
                    .testTag("apply_next_spin_balls_250_button")
            ) {
                Text(
                    text = "+250玉反映",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                enabled = canApply,
                onClick = {
                    computedTarget?.let { target ->
                        focusManager.clearFocus()
                        onApplyNextSpin(target, 0, 0)
                    }
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(0.95f)
                    .height(50.dp)
                    .testTag("apply_next_spin_only_button")
            ) {
                Text(
                    text = "回転のみ",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Jackpot Record Action Button & Hit History Strip
        FilledTonalButton(
            onClick = onOpenJackpotDialog,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("record_jackpot_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (machine.hitSpins.isEmpty()) {
                    "大当たりを記録・当たり後の回転処理"
                } else {
                    "次の大当たりを記録（現在 ${machine.hitSpins.size}回）"
                },
                fontWeight = FontWeight.Bold
            )
        }

        if (machine.hitSpins.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("jackpot_history_card")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "大当たり履歴 (${machine.hitSpins.size}回)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        TextButton(
                            onClick = onRemoveLastJackpot,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.testTag("undo_last_jackpot_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "直近の大当たりを取り消す",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("直近取消", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(machine.hitSpins) { idx, hitSpin ->
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "#${idx + 1} ${formatInt(hitSpin)}G",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
