package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Machine
import com.example.data.UiState
import com.example.domain.MachineMetrics
import com.example.domain.PachinkoCalculator
import com.example.domain.YuTimeMetrics
import com.example.domain.YuTimeVerdict
import com.example.ui.components.CounterDirectEditDialog
import com.example.ui.components.JackpotRecordDialog
import com.example.ui.components.QuickStartGuideBanner
import com.example.ui.components.RotationStepPanel
import com.example.ui.components.SaveSessionDialog
import com.example.ui.components.formatInt
import com.example.ui.components.formatSignedYen
import com.example.ui.components.formatYen
import java.util.Locale

@Composable
fun CounterScreen(
    machinesState: UiState<List<Machine>>,
    selectedMachineId: String?,
    catalogCount: Int,
    showQuickGuide: Boolean,
    onDismissQuickGuide: () -> Unit,
    onOpenTutorial: () -> Unit,
    onOpenCatalog: () -> Unit,
    onSelectMachine: (String) -> Unit,
    onOpenRegisterDialog: () -> Unit,
    onEditMachineSettings: (Machine) -> Unit,
    onSaveStartSpins: (Machine, Int) -> Unit,
    onApplyNextSpin: (Machine, Int, Int, Int) -> Unit,
    onRecordJackpot: (Machine, Int, Int, Int) -> Unit,
    onRemoveLastJackpot: (Machine) -> Unit,
    onAdjustCash: (Machine, Int) -> Unit,
    onAdjustHeldBalls: (Machine, Int) -> Unit,
    onAdjustOutputBalls: (Machine, Int) -> Unit,
    onAdjustYuTimeRemaining: (Machine, Int) -> Unit,
    onUpdateCounterDirect: (Machine, Int, Int, Int, Int, Int, Int, Int, String) -> Unit,
    onResetCounter: (Machine, () -> Unit) -> Unit,
    onSaveSession: (Machine, String, Boolean, () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    when (machinesState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }

        is UiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = machinesState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        is UiState.Success -> {
            val machines = machinesState.data
            if (machines.isEmpty()) {
                EmptyCounterState(
                    catalogCount = catalogCount,
                    onOpenCatalog = onOpenCatalog,
                    onRegisterClick = onOpenRegisterDialog,
                    onOpenTutorial = onOpenTutorial,
                    modifier = modifier
                )
                return
            }

            val activeMachine = remember(machines, selectedMachineId) {
                machines.firstOrNull { it.id == selectedMachineId } ?: machines.first()
            }

            val focusManager = LocalFocusManager.current

            // Start spin editor keeps "0" explicitly; nextSpinInput stays separate so saved spins are always preserved
            var startSpinsInput by remember(activeMachine.id) {
                mutableStateOf(activeMachine.startSpins.toString())
            }
            var nextSpinInput by remember(activeMachine.id) {
                mutableStateOf("")
            }
            var isDeltaMode by remember(activeMachine.id) {
                mutableStateOf(false)
            }
            var showStartSpinEditor by remember(activeMachine.id) {
                mutableStateOf(false)
            }
            var resetNonce by remember(activeMachine.id) {
                mutableIntStateOf(0)
            }

            // Keep startSpinsInput synced whenever saved startSpins changes externally (e.g., jackpot, direct edit, reset)
            LaunchedEffect(activeMachine.id, activeMachine.startSpins, resetNonce) {
                startSpinsInput = activeMachine.startSpins.toString()
            }

            val metrics = remember(activeMachine) {
                PachinkoCalculator.calculateMachineMetrics(activeMachine)
            }

            var showDirectEdit by remember { mutableStateOf(false) }
            var showJackpotDialog by remember { mutableStateOf(false) }
            var showSaveDialog by remember { mutableStateOf(false) }
            var showResetConfirm by remember { mutableStateOf(false) }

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
                    if (showQuickGuide) {
                        QuickStartGuideBanner(
                            onOpenTutorial = onOpenTutorial,
                            onDismiss = onDismissQuickGuide
                        )
                    }

                    // Machine selector strip
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(machines, key = { it.id }) { machine ->
                            val isSelected = machine.id == activeMachine.id
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectMachine(machine.id) },
                                label = {
                                    Text(
                                        text = machine.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 180.dp)
                                    )
                                },
                                leadingIcon = if (machine.hasYuTime) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Bolt,
                                            contentDescription = "遊タイム搭載",
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("machine_chip_${machine.id}")
                            )
                        }
                        item {
                            AssistChip(
                                onClick = onOpenRegisterDialog,
                                label = { Text("機種追加") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "機種を追加",
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("counter_add_machine_chip")
                            )
                        }
                    }

                    // Telemetry Hero Card
                    TelemetryHeroCard(
                        machine = activeMachine,
                        metrics = metrics,
                        onEditSpecs = { onEditMachineSettings(activeMachine) },
                        onDirectEdit = { showDirectEdit = true }
                    )

                    // YuTime Expected Value Card (if YuTime machine)
                    val yt = metrics.yuTimeMetrics
                    if (yt != null) {
                        YuTimeTelemetryCard(
                            yuTime = yt,
                            flatBorder = activeMachine.border,
                            onAdjustRemaining = { delta ->
                                onAdjustYuTimeRemaining(activeMachine, delta)
                            }
                        )
                    }

                    // Rotation & Investment Controls
                    HallControlDeck(
                        machine = activeMachine,
                        metrics = metrics,
                        resetNonce = resetNonce,
                        startSpinsInput = startSpinsInput,
                        nextSpinInput = nextSpinInput,
                        isDeltaMode = isDeltaMode,
                        showStartSpinEditor = showStartSpinEditor,
                        onToggleStartSpinEditor = { showStartSpinEditor = !showStartSpinEditor },
                        onStartSpinsInputChange = { raw ->
                            startSpinsInput = raw.filter(Char::isDigit).take(6)
                        },
                        onSaveStartSpins = { startSpins ->
                            focusManager.clearFocus()
                            startSpinsInput = startSpins.toString()
                            nextSpinInput = ""
                            showStartSpinEditor = false
                            onSaveStartSpins(activeMachine, startSpins)
                        },
                        onNextSpinInputChange = { raw ->
                            nextSpinInput = raw.filter(Char::isDigit).take(6)
                        },
                        onToggleDeltaMode = { deltaMode ->
                            isDeltaMode = deltaMode
                            nextSpinInput = ""
                        },
                        onApplyNextSpin = { nextCurrent, addYen, addBalls ->
                            focusManager.clearFocus()
                            nextSpinInput = ""
                            onApplyNextSpin(activeMachine, nextCurrent, addYen, addBalls)
                        },
                        onOpenJackpotDialog = {
                            focusManager.clearFocus()
                            showJackpotDialog = true
                        },
                        onRemoveLastJackpot = {
                            focusManager.clearFocus()
                            nextSpinInput = ""
                            onRemoveLastJackpot(activeMachine)
                        },
                        onAdjustCash = { delta ->
                            onAdjustCash(activeMachine, delta)
                        },
                        onAdjustHeldBalls = { delta ->
                            onAdjustHeldBalls(activeMachine, delta)
                        },
                        onAdjustOutputBalls = { delta ->
                            onAdjustOutputBalls(activeMachine, delta)
                        },
                        onDirectEdit = { showDirectEdit = true }
                    )

                    // Bottom Session Action Bar
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showResetConfirm = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("counter_reset_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("リセット")
                        }

                        Button(
                            onClick = { showSaveDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1.6f)
                                .height(52.dp)
                                .testTag("counter_save_session_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Save,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("稼働を履歴に保存", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (showDirectEdit) {
                CounterDirectEditDialog(
                    machine = activeMachine,
                    onDismiss = { showDirectEdit = false },
                    onApply = { start, curr, accSpins, yen, balls, output, rem, memo ->
                        startSpinsInput = start.toString()
                        nextSpinInput = ""
                        onUpdateCounterDirect(activeMachine, start, curr, accSpins, yen, balls, output, rem, memo)
                        showDirectEdit = false
                    }
                )
            }

            if (showSaveDialog) {
                SaveSessionDialog(
                    machine = activeMachine,
                    metrics = metrics,
                    onDismiss = { showSaveDialog = false },
                    onConfirm = { memo, resetAfter ->
                        focusManager.clearFocus()
                        onSaveSession(activeMachine, memo, resetAfter) {
                            if (resetAfter) {
                                startSpinsInput = "0"
                                nextSpinInput = ""
                                showStartSpinEditor = false
                                resetNonce += 1
                            }
                        }
                        showSaveDialog = false
                    }
                )
            }

            if (showJackpotDialog) {
                val draftHit = nextSpinInput.toIntOrNull()?.let { raw ->
                    if (isDeltaMode) (activeMachine.currentSpins + raw).coerceIn(0, 100_000) else raw
                } ?: activeMachine.currentSpins
                JackpotRecordDialog(
                    machine = activeMachine,
                    initialHitSpins = draftHit,
                    onDismiss = { showJackpotDialog = false },
                    onConfirm = { hitSpin, postStart, bonusBalls ->
                        focusManager.clearFocus()
                        startSpinsInput = postStart.toString()
                        nextSpinInput = ""
                        showStartSpinEditor = false
                        onRecordJackpot(activeMachine, hitSpin, postStart, bonusBalls)
                        showJackpotDialog = false
                    }
                )
            }

            if (showResetConfirm) {
                AlertDialog(
                    onDismissRequest = { showResetConfirm = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    title = { Text("カウンターをリセットしますか？") },
                    text = {
                        Text("「${activeMachine.name}」の回転数・大当たり記録・現金投資・持ち玉投資・回収出玉・遊タイム残り・メモをすべて初期状態に戻します。")
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                onResetCounter(activeMachine) {
                                    startSpinsInput = "0"
                                    nextSpinInput = ""
                                    showStartSpinEditor = false
                                    resetNonce += 1
                                }
                                showResetConfirm = false
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier.testTag("confirm_reset_button")
                        ) {
                            Text("すべてリセット")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showResetConfirm = false }) {
                            Text("キャンセル")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun TelemetryHeroCard(
    machine: Machine,
    metrics: MachineMetrics,
    onEditSpecs: () -> Unit,
    onDirectEdit: () -> Unit
) {
    val isAboveBorder = metrics.rotationRate > 0.0 && metrics.borderDiff >= 0.0
    val isBelowBorder = metrics.rotationRate > 0.0 && metrics.borderDiff < 0.0
    val glowColor = when {
        isAboveBorder -> MaterialTheme.colorScheme.primary
        isBelowBorder -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.secondary
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, glowColor.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowColor.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.18f),
                            radius = size.width * 0.65f
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.18f),
                        radius = size.width * 0.65f
                    )
                }
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = machine.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "平打ちB %.1f  •  %.1f玉交換 (%.2f円)",
                            machine.border,
                            machine.exchangeRate,
                            metrics.yenPerBall
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(
                        onClick = onDirectEdit,
                        modifier = Modifier.testTag("hero_direct_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "数値を直接編集",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onEditSpecs,
                        modifier = Modifier.testTag("hero_machine_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "機種設定を編集",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Primary Rotation Rate & Border Diff Readout
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = "実測回転率 (1,000円あたり)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = if (metrics.rotationRate > 0.0) {
                                String.format(Locale.US, "%.1f", metrics.rotationRate)
                            } else {
                                "--.-"
                            },
                            style = MaterialTheme.typography.displayLarge,
                            color = if (metrics.rotationRate > 0.0) glowColor else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "回/1k",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                }

                Surface(
                    color = when {
                        isAboveBorder -> MaterialTheme.colorScheme.primaryContainer
                        isBelowBorder -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (metrics.yuTimeMetrics != null) "補正ボーダー差" else "ボーダー差",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (metrics.rotationRate > 0.0) {
                                String.format(Locale.US, "%+.1f", metrics.borderDiff)
                            } else {
                                "0.0"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = when {
                                isAboveBorder -> MaterialTheme.colorScheme.primary
                                isBelowBorder -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Secondary KPI Row: Expected Work Value, Actual Profit, Unit Value/Spin
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MetricMiniBox(
                    label = "仕事量 (期待値)",
                    value = formatSignedYen(metrics.expectedWorkValueYen),
                    valueColor = if (metrics.expectedWorkValueYen >= 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.weight(1f)
                )
                MetricMiniBox(
                    label = "実収支",
                    value = formatSignedYen(metrics.actualProfitYen),
                    valueColor = if (metrics.actualProfitYen >= 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.weight(1f)
                )
                MetricMiniBox(
                    label = "1回転単価",
                    value = String.format(Locale.US, "%+.1f円", metrics.unitValuePerSpin),
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(0.9f)
                )
            }

            // Pro Analytics Row: Hourly Wage (200G/h), Held-Ball Ratio, Held vs Cash Unit Value
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MetricMiniBox(
                    label = "期待時給 (200G/h)",
                    value = if (metrics.rotationRate > 0.0) {
                        "${formatSignedYen(metrics.expectedHourlyWageYen)}/h"
                    } else {
                        "¥0/h"
                    },
                    valueColor = if (metrics.expectedHourlyWageYen >= 0) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.weight(1f)
                )
                MetricMiniBox(
                    label = "持ち玉比率",
                    value = String.format(Locale.US, "%.0f%%", metrics.heldBallRatioPercent),
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(0.8f)
                )
                MetricMiniBox(
                    label = "持玉 / 現金単価",
                    value = if (metrics.rotationRate > 0.0) {
                        String.format(
                            Locale.US,
                            "%+.1f / %+.1f",
                            metrics.heldBallUnitValuePerSpin,
                            metrics.cashUnitValuePerSpin
                        )
                    } else {
                        "0.0 / 0.0"
                    },
                    valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1.1f)
                )
            }
        }
    }
}

@Composable
private fun MetricMiniBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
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
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun YuTimeTelemetryCard(
    yuTime: YuTimeMetrics,
    flatBorder: Double,
    onAdjustRemaining: (Int) -> Unit
) {
    val verdictColor = when (yuTime.verdict) {
        YuTimeVerdict.STRONG_GO -> MaterialTheme.colorScheme.secondary
        YuTimeVerdict.POSITIVE -> MaterialTheme.colorScheme.primary
        YuTimeVerdict.NEAR_BORDER -> MaterialTheme.colorScheme.tertiary
        YuTimeVerdict.WAIT -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "遊タイム自動期待値",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Surface(
                    color = verdictColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = yuTime.verdict.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = verdictColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Remaining Spins + Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "天井まで残り ${yuTime.remainingSpins} 回転",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "到達率 %.1f%% (天井 %dG)",
                            yuTime.reachProbabilityPercent,
                            yuTime.ceiling
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LinearProgressIndicator(
                    progress = { yuTime.progressFraction },
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }

            // Expected Value Readout Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MetricMiniBox(
                    label = "残り位置 期待値",
                    value = formatSignedYen(yuTime.expectedValueAtActualYen),
                    valueColor = if (yuTime.expectedValueAtActualYen >= 0) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.weight(1f)
                )
                MetricMiniBox(
                    label = "補正ボーダー",
                    value = String.format(Locale.US, "%.1f 回/1k", yuTime.effectiveBorder),
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MetricMiniBox(
                    label = "平打ち比",
                    value = String.format(Locale.US, "%.1f", yuTime.effectiveBorder - flatBorder),
                    valueColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(0.8f)
                )
            }

            // Quick Remaining Stepper Buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(-50 to "-50G", -10 to "-10G", 10 to "+10G", 50 to "+50G").forEach { (delta, label) ->
                    FilledTonalButton(
                        onClick = { onAdjustRemaining(delta) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("yutime_step_${delta}")
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun HallControlDeck(
    machine: Machine,
    metrics: MachineMetrics,
    resetNonce: Int,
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
    onAdjustCash: (Int) -> Unit,
    onAdjustHeldBalls: (Int) -> Unit,
    onAdjustOutputBalls: (Int) -> Unit,
    onDirectEdit: () -> Unit
) {
    val focusManager = LocalFocusManager.current

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            RotationStepPanel(
                machine = machine,
                metrics = metrics,
                startSpinsInput = startSpinsInput,
                nextSpinInput = nextSpinInput,
                isDeltaMode = isDeltaMode,
                showStartSpinEditor = showStartSpinEditor,
                onToggleStartSpinEditor = onToggleStartSpinEditor,
                onStartSpinsInputChange = onStartSpinsInputChange,
                onSaveStartSpins = onSaveStartSpins,
                onNextSpinInputChange = onNextSpinInputChange,
                onToggleDeltaMode = onToggleDeltaMode,
                onApplyNextSpin = onApplyNextSpin,
                onOpenJackpotDialog = onOpenJackpotDialog,
                onRemoveLastJackpot = onRemoveLastJackpot,
                onDirectEdit = onDirectEdit
            )

            if (metrics.normalSpins > 0 && metrics.totalUnits <= 0.0) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "下の「現金投資」または「持ち玉投資」を入れると、回転率と期待値が自動で計算されます。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Cash Investment Section
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("現金投資", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatYen(machine.investedYen), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(-500 to "-¥500", 500 to "+¥500", 1000 to "+¥1,000", 5000 to "+¥5,000").forEach { (delta, label) ->
                    FilledTonalButton(
                        onClick = { onAdjustCash(delta) },
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("cash_adjust_$delta")
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Held Balls Investment Section
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("持ち玉投資", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${formatInt(machine.investedBalls)} 玉", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(-125 to "-125玉", 125 to "+125玉", 250 to "+250玉", 500 to "+500玉").forEach { (delta, label) ->
                    FilledTonalButton(
                        onClick = { onAdjustHeldBalls(delta) },
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("balls_in_adjust_$delta")
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Output / Recovered Balls Section + Concise 端玉処理
            var showFractionalPanel by remember(machine.id, resetNonce) { mutableStateOf(false) }
            var prizeUnitYen by remember(machine.id, resetNonce) { mutableIntStateOf(500) }
            var exactBallsInput by remember(machine.id, machine.outputBalls, resetNonce) {
                mutableStateOf(if (machine.outputBalls > 0) machine.outputBalls.toString() else "")
            }
            val fractional = remember(machine.outputBalls, machine.exchangeRate, prizeUnitYen) {
                PachinkoCalculator.calculateFractionalBalls(
                    outputBalls = machine.outputBalls,
                    exchangeRate = machine.exchangeRate,
                    unitYen = prizeUnitYen
                )
            }

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("回収出玉", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilterChip(
                        selected = showFractionalPanel,
                        onClick = { showFractionalPanel = !showFractionalPanel },
                        label = {
                            Text(
                                text = if (machine.outputBalls > 0 && fractional.remainderBalls > 0) {
                                    "端玉 ${fractional.remainderBalls}玉"
                                } else {
                                    "端玉処理"
                                },
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier.testTag("toggle_fractional_balls_chip")
                    )
                }
                Text(
                    text = "${formatInt(machine.outputBalls)} 玉 (${formatYen(metrics.returnYen)})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(-500 to "-500玉", 500 to "+500玉", 1000 to "+1000玉", 3000 to "+3000玉").forEach { (delta, label) ->
                    FilledTonalButton(
                        onClick = { onAdjustOutputBalls(delta) },
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("balls_out_adjust_$delta")
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            AnimatedVisibility(visible = showFractionalPanel) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fractional_balls_panel")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = exactBallsInput,
                                onValueChange = { raw ->
                                    val digits = raw.filter(Char::isDigit).take(6)
                                    exactBallsInput = digits
                                },
                                label = { Text("持ち玉数 (直接入力)") },
                                placeholder = { Text("例: 3420") },
                                suffix = { Text("玉") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        focusManager.clearFocus()
                                        val target = exactBallsInput.toIntOrNull() ?: 0
                                        onAdjustOutputBalls(target - machine.outputBalls)
                                    }
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("fractional_exact_balls_input")
                            )
                            Button(
                                onClick = {
                                    focusManager.clearFocus()
                                    val target = exactBallsInput.toIntOrNull() ?: 0
                                    onAdjustOutputBalls(target - machine.outputBalls)
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("fractional_apply_balls_button")
                            ) {
                                Text("反映")
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "景品単位",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            listOf(100, 200, 500, 1000).forEach { unit ->
                                FilterChip(
                                    selected = prizeUnitYen == unit,
                                    onClick = { prizeUnitYen = unit },
                                    label = { Text("¥$unit", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("prize_unit_$unit")
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "換金: ${formatYen(fractional.exchangedYen)} (${formatInt(fractional.exchangedBalls)}玉)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (fractional.remainderBalls == 0) {
                                    "端玉なし"
                                } else {
                                    "端玉: ${fractional.remainderBalls}玉 (約${formatYen(fractional.remainderValueYen)})"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (fractional.remainderBalls > 0) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }

                        if (fractional.remainderBalls > 0) {
                            Text(
                                text = "次の¥${fractional.unitYen}景品(${fractional.ballsPerUnit}玉)まであと ${fractional.ballsNeededForNextUnit}玉",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = { onAdjustOutputBalls(-fractional.remainderBalls) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("fractional_trim_button")
                                ) {
                                    Text(
                                        text = "端玉切捨て (-${fractional.remainderBalls}玉)",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { onAdjustOutputBalls(fractional.ballsNeededForNextUnit) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("fractional_roundup_button")
                                ) {
                                    Text(
                                        text = "次景品へ (+${fractional.ballsNeededForNextUnit}玉)",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCounterState(
    catalogCount: Int,
    onOpenCatalog: () -> Unit,
    onRegisterClick: () -> Unit,
    onOpenTutorial: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.widthIn(max = 380.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = Icons.Filled.Casino,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }
            Text(
                text = "まずは打つ機種を選びましょう",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "最新スマパチから定番の海・エヴァ・甘デジ遊タイム機まで網羅したデジパチDBから1タップで選ぶか、手動登録して計測を始められます。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onOpenCatalog,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("empty_open_catalog_button")
            ) {
                Icon(imageVector = Icons.Filled.MenuBook, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (catalogCount > 0) "機種DBから選ぶ (${catalogCount}機種収録)" else "機種DBから選ぶ",
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedButton(
                onClick = onRegisterClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("empty_register_machine_button")
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("手動で機種を登録する")
            }
            TextButton(
                onClick = onOpenTutorial,
                modifier = Modifier.testTag("empty_open_tutorial_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.School,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("使い方チュートリアルを見る")
            }
        }
    }
}
