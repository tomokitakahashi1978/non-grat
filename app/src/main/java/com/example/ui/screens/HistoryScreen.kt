package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PlaySession
import com.example.data.UiState
import com.example.domain.MachineBreakdownStat
import com.example.domain.PachinkoCalculator
import com.example.domain.SessionSummary
import com.example.ui.components.formatInt
import com.example.ui.components.formatSignedYen
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

@Composable
fun HistoryScreen(
    sessionsState: UiState<List<PlaySession>>,
    onDeleteSession: (PlaySession) -> Unit,
    onUpdateSessionMemo: (PlaySession, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var pendingDeleteSession by remember { mutableStateOf<PlaySession?>(null) }
    var editingMemoSession by remember { mutableStateOf<PlaySession?>(null) }
    var editingMemoText by remember { mutableStateOf("") }

    when (sessionsState) {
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
                    text = sessionsState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        is UiState.Success -> {
            val sessions = sessionsState.data
            if (sessions.isEmpty()) {
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.widthIn(max = 360.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BarChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Text(
                            text = "稼働履歴はまだありません",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "稼働計測画面で「稼働を履歴に保存」を押すと、累計仕事量と実収支の比較グラフが自動で作成されます。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val context = LocalContext.current
                val monthFormatter = remember { SimpleDateFormat("yyyy年MM月", Locale.JAPAN) }
                val availableMonths = remember(sessions) {
                    sessions.map { session ->
                        val ts = session.createdAt ?: session.updatedAt ?: Timestamp.now()
                        monthFormatter.format(ts.toDate())
                    }.distinct()
                }
                var selectedMonth by remember { mutableStateOf<String?>(null) }
                var showBreakdown by remember { mutableStateOf(false) }

                val activeMonth = if (selectedMonth != null && selectedMonth in availableMonths) {
                    selectedMonth
                } else {
                    null
                }

                val filteredSessions = remember(sessions, activeMonth) {
                    if (activeMonth == null) {
                        sessions
                    } else {
                        sessions.filter { session ->
                            val ts = session.createdAt ?: session.updatedAt ?: Timestamp.now()
                            monthFormatter.format(ts.toDate()) == activeMonth
                        }
                    }
                }

                val summary = remember(filteredSessions) {
                    PachinkoCalculator.calculateSessionSummary(filteredSessions)
                }
                val machineBreakdown = remember(filteredSessions) {
                    PachinkoCalculator.calculateMachineBreakdown(filteredSessions)
                }

                Box(
                    modifier = modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                    ) {
                        // Monthly Filter & View Switcher
                        item {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                item {
                                    FilterChip(
                                        selected = activeMonth == null,
                                        onClick = { selectedMonth = null },
                                        label = { Text("全期間 (${sessions.size}件)") },
                                        modifier = Modifier.testTag("history_month_all")
                                    )
                                }
                                items(availableMonths) { month ->
                                    FilterChip(
                                        selected = activeMonth == month,
                                        onClick = { selectedMonth = month },
                                        label = { Text(month) },
                                        modifier = Modifier.testTag("history_month_$month")
                                    )
                                }
                            }
                        }

                        item {
                            SummaryDashboardCard(
                                periodLabel = activeMonth ?: "全期間",
                                summary = summary,
                                onShareReport = {
                                    val report = buildSessionShareText(
                                        periodLabel = activeMonth ?: "全期間",
                                        summary = summary,
                                        breakdown = machineBreakdown
                                    )
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "パチ期待値 稼働レポート (${activeMonth ?: "全期間"})")
                                        putExtra(Intent.EXTRA_TEXT, report)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "稼働データを共有"))
                                }
                            )
                        }

                        item {
                            ExpectedVsActualChartCard(
                                sessions = filteredSessions.take(8).reversed()
                            )
                        }

                        // Switch between Per-Machine Breakdown & Session Log
                        item {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FilterChip(
                                    selected = !showBreakdown,
                                    onClick = { showBreakdown = false },
                                    label = { Text("稼働ログ (${filteredSessions.size}件)") },
                                    modifier = Modifier.testTag("history_view_logs_chip")
                                )
                                FilterChip(
                                    selected = showBreakdown,
                                    onClick = { showBreakdown = true },
                                    label = { Text("機種別集計 (${machineBreakdown.size}機種)") },
                                    modifier = Modifier.testTag("history_view_machine_chip")
                                )
                            }
                        }

                        if (showBreakdown) {
                            items(machineBreakdown, key = { it.machineName }) { stat ->
                                MachineBreakdownCard(stat = stat)
                            }
                        } else {
                            items(filteredSessions, key = { it.id }) { session ->
                                SessionLogCard(
                                    session = session,
                                    onEditMemoClick = {
                                        editingMemoSession = session
                                        editingMemoText = session.memo
                                    },
                                    onDeleteClick = { pendingDeleteSession = session }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingMemoSession?.let { session ->
        AlertDialog(
            onDismissRequest = { editingMemoSession = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(22.dp),
            title = { Text("稼働メモを編集") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = session.machineName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = editingMemoText,
                        onValueChange = { editingMemoText = it.take(200) },
                        label = { Text("メモ (最大200文字)") },
                        placeholder = { Text("例: 32番台 ヘソ広め・電サポ増え") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_session_memo_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateSessionMemo(session, editingMemoText)
                        editingMemoSession = null
                    },
                    modifier = Modifier.testTag("confirm_edit_session_memo_button")
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMemoSession = null }) {
                    Text("キャンセル")
                }
            }
        )
    }

    pendingDeleteSession?.let { session ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSession = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("稼働履歴を削除しますか？") },
            text = {
                Text("「${session.machineName}」の稼働記録を削除します。この操作は取り消せません。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSession(session)
                        pendingDeleteSession = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_session_button")
                ) {
                    Text("削除")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSession = null }) {
                    Text("キャンセル")
                }
            }
        )
    }
}

@Composable
private fun SummaryDashboardCard(
    periodLabel: String,
    summary: SessionSummary,
    onShareReport: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "期待値・収支サマリー ($periodLabel)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onShareReport,
                    modifier = Modifier.testTag("history_share_report_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "稼働レポートを共有・書き出し",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "累計仕事量 (期待値)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatSignedYen(summary.totalExpectedValueYen),
                        style = MaterialTheme.typography.displayMedium,
                        color = if (summary.totalExpectedValueYen >= 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "累計実収支",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatSignedYen(summary.totalActualProfitYen),
                        style = MaterialTheme.typography.displayMedium,
                        color = if (summary.totalActualProfitYen >= 0) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                SummaryStatChip(
                    label = if (summary.luckGapYen >= 0) "余剰収支" else "期待値欠損",
                    value = formatSignedYen(summary.luckGapYen),
                    accent = if (summary.luckGapYen >= 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
                SummaryStatChip(
                    label = "総通常回転",
                    value = "${formatInt(summary.totalNormalSpins)} G",
                    accent = MaterialTheme.colorScheme.onSurface
                )
                SummaryStatChip(
                    label = "平均回転率",
                    value = String.format(Locale.US, "%.1f/1k", summary.averageRotationRate),
                    accent = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Composable
private fun SummaryStatChip(
    label: String,
    value: String,
    accent: Color
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = accent
        )
    }
}

@Composable
private fun ExpectedVsActualChartCard(sessions: List<PlaySession>) {
    val evColor = MaterialTheme.colorScheme.primary
    val actualPosColor = MaterialTheme.colorScheme.secondary
    val actualNegColor = MaterialTheme.colorScheme.error
    val zeroLineColor = MaterialTheme.colorScheme.outline

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "直近の期待値 vs 実収支",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = evColor, label = "仕事量")
                    LegendDot(color = actualPosColor, label = "実収支")
                }
            }

            val maxAbs = remember(sessions) {
                val maxVal = sessions.maxOfOrNull {
                    max(abs(it.expectedValueYen), abs(it.actualProfitYen))
                } ?: 1000
                max(maxVal, 1000).toFloat()
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                val zeroY = size.height * 0.5f
                drawLine(
                    color = zeroLineColor,
                    start = Offset(0f, zeroY),
                    end = Offset(size.width, zeroY),
                    strokeWidth = 2f
                )

                val count = sessions.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.28f).coerceIn(8f, 28f)
                val maxHalfHeight = (size.height * 0.44f).coerceAtLeast(10f)

                sessions.forEachIndexed { index, session ->
                    val centerX = slotWidth * index + slotWidth * 0.5f

                    // Expected value bar (left)
                    val evHeight = (abs(session.expectedValueYen) / maxAbs) * maxHalfHeight
                    val evTop = if (session.expectedValueYen >= 0) zeroY - evHeight else zeroY
                    drawRoundRect(
                        color = if (session.expectedValueYen >= 0) evColor else actualNegColor.copy(alpha = 0.7f),
                        topLeft = Offset(centerX - barWidth - 3f, evTop),
                        size = Size(barWidth, evHeight.coerceAtLeast(4f)),
                        cornerRadius = CornerRadius(6f, 6f)
                    )

                    // Actual profit bar (right)
                    val actHeight = (abs(session.actualProfitYen) / maxAbs) * maxHalfHeight
                    val actTop = if (session.actualProfitYen >= 0) zeroY - actHeight else zeroY
                    drawRoundRect(
                        color = if (session.actualProfitYen >= 0) actualPosColor else actualNegColor,
                        topLeft = Offset(centerX + 3f, actTop),
                        size = Size(barWidth, actHeight.coerceAtLeast(4f)),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SessionLogCard(
    session: PlaySession,
    onEditMemoClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val dateFormatter = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.JAPAN) }
    val displayTime = remember(session.createdAt, session.updatedAt) {
        val ts = session.createdAt ?: session.updatedAt ?: Timestamp.now()
        dateFormatter.format(ts.toDate())
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("session_card_${session.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = session.machineName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (session.hasYuTime) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = "遊タイム機",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = displayTime,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (session.hitCount > 0) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "大当たり ${session.hitCount}回",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEditMemoClick,
                        modifier = Modifier.testTag("edit_session_memo_${session.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "メモを編集",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.testTag("delete_session_${session.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "履歴を削除",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column {
                        Text("仕事量", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = formatSignedYen(session.expectedValueYen),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (session.expectedValueYen >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("実収支", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = formatSignedYen(session.actualProfitYen),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (session.actualProfitYen >= 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("回転率 / 通常G", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.1f/1k (%sG)",
                                session.rotationRate,
                                formatInt(session.normalSpins)
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (session.memo.isNotBlank()) {
                Text(
                    text = "メモ: ${session.memo}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MachineBreakdownCard(stat: MachineBreakdownStat) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("machine_breakdown_${stat.machineName}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stat.machineName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${stat.sessionCount}稼働 • ${formatInt(stat.totalNormalSpins)}G",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column {
                        Text("累計仕事量", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = formatSignedYen(stat.totalExpectedValueYen),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (stat.totalExpectedValueYen >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("累計実収支", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = formatSignedYen(stat.totalActualProfitYen),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (stat.totalActualProfitYen >= 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("平均回転率", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = String.format(Locale.US, "%.1f/1k", stat.averageRotationRate),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

private fun buildSessionShareText(
    periodLabel: String,
    summary: SessionSummary,
    breakdown: List<MachineBreakdownStat>
): String {
    return buildString {
        appendLine("【パチ期待値 稼働レポート：$periodLabel】")
        appendLine("稼働回数: ${summary.totalSessions}回")
        appendLine("総通常回転: ${formatInt(summary.totalNormalSpins)}G")
        appendLine(String.format(Locale.US, "平均回転率: %.1f回/1k", summary.averageRotationRate))
        appendLine("累計仕事量(期待値): ${formatSignedYen(summary.totalExpectedValueYen)}")
        appendLine("累計実収支: ${formatSignedYen(summary.totalActualProfitYen)}")
        appendLine("余剰/欠損: ${formatSignedYen(summary.luckGapYen)}")
        if (breakdown.isNotEmpty()) {
            appendLine()
            appendLine("■ 機種別サマリー")
            breakdown.take(10).forEach { stat ->
                appendLine(
                    String.format(
                        Locale.US,
                        "・%s (%sG / %.1f回) 仕事量 %s / 収支 %s",
                        stat.machineName,
                        formatInt(stat.totalNormalSpins),
                        stat.averageRotationRate,
                        formatSignedYen(stat.totalExpectedValueYen),
                        formatSignedYen(stat.totalActualProfitYen)
                    )
                )
            }
        }
    }
}
