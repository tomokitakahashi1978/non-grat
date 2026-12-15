package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.catalog.CatalogMachineEntity
import com.example.data.catalog.matchesSearchQuery
import java.util.Locale

private enum class CatalogFeatureFilter(val label: String) {
    ALL("すべて"),
    MIDDLE("ミドル"),
    LIGHT_MIDDLE("ライトミドル"),
    AMA("甘デジ"),
    YUTIME("遊タイム"),
    LT("LT搭載"),
    DEKAHESO("デカヘソ")
}

private enum class CatalogMakerFilter(val label: String) {
    ALL("全メーカー"),
    SANKYO("SANKYO/ビスティ"),
    SANYO("三洋(海)"),
    SAMMY("サミー"),
    KYORAKU("京楽"),
    HEIWA("平和"),
    FUJI("藤商事"),
    NEWGIN("ニューギン"),
    SANSEI("サンセイ"),
    DAIICHI("大一"),
    DAITO("大都"),
    OTHER("その他");

    fun matches(maker: String): Boolean = when (this) {
        ALL -> true
        SANKYO -> maker == "SANKYO" || maker == "ビスティ"
        SANYO -> maker == "三洋物産"
        SAMMY -> maker == "サミー"
        KYORAKU -> maker == "京楽"
        HEIWA -> maker == "平和"
        FUJI -> maker == "藤商事"
        NEWGIN -> maker == "ニューギン"
        SANSEI -> maker == "サンセイR&D"
        DAIICHI -> maker == "大一商会"
        DAITO -> maker == "大都技研"
        OTHER -> maker !in setOf(
            "SANKYO", "ビスティ", "三洋物産", "サミー", "京楽",
            "平和", "藤商事", "ニューギン", "サンセイR&D", "大一商会", "大都技研"
        )
    }
}

@Composable
fun CatalogScreen(
    catalogMachines: List<CatalogMachineEntity>,
    registeredMachineNames: Set<String>,
    onStartWithCatalogMachine: (CatalogMachineEntity, Double) -> Unit,
    onAddCatalogMachineOnly: (CatalogMachineEntity, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedYear by rememberSaveable { mutableStateOf<Int?>(null) }
    var selectedFeature by rememberSaveable { mutableStateOf(CatalogFeatureFilter.ALL) }
    var selectedMaker by rememberSaveable { mutableStateOf(CatalogMakerFilter.ALL) }
    var selectedExchangeRate by rememberSaveable { mutableDoubleStateOf(28.0) }

    val exchangeOptions = remember {
        listOf(
            25.0 to "等価 25玉",
            28.0 to "3.57円 28玉",
            30.0 to "3.33円 30玉",
            33.0 to "3.03円 33玉"
        )
    }

    // 2021 represents "〜2021年定番"
    val yearOptions = remember { listOf(null, 2026, 2025, 2024, 2023, 2022, 2021) }

    val filteredMachines = remember(catalogMachines, searchQuery, selectedYear, selectedFeature, selectedMaker) {
        catalogMachines.filter { m ->
            val matchesQuery = m.matchesSearchQuery(searchQuery)
            val matchesYear = when (selectedYear) {
                null -> true
                2021 -> m.releaseYear <= 2021
                else -> m.releaseYear == selectedYear
            }
            val matchesFeature = when (selectedFeature) {
                CatalogFeatureFilter.ALL -> true
                CatalogFeatureFilter.MIDDLE -> m.specType == "ミドル"
                CatalogFeatureFilter.LIGHT_MIDDLE -> m.specType == "ライトミドル"
                CatalogFeatureFilter.AMA -> m.specType == "甘デジ"
                CatalogFeatureFilter.YUTIME -> m.hasYuTime
                CatalogFeatureFilter.LT -> m.hasLuckyTrigger
                CatalogFeatureFilter.DEKAHESO -> m.equalBorder >= 22.0 ||
                    m.notes.contains("デカヘソ") ||
                    m.notes.contains("ドデカ")
            }
            val matchesMaker = selectedMaker.matches(m.maker)
            matchesQuery && matchesYear && matchesFeature && matchesMaker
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
        ) {
            // Sticky Search + Filter Header
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = if (catalogMachines.isNotEmpty()) {
                                "機種名・ひらがな・メーカー検索 (${catalogMachines.size}機種)"
                            } else {
                                "機種名・ひらがな・メーカーで検索"
                            }
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "検索"
                        )
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = "検索をクリア"
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("catalog_search_input")
                )

                // Exchange Rate Bar (auto-converts border on all cards)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "交換率:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(exchangeOptions) { (rate, label) ->
                            FilterChip(
                                selected = selectedExchangeRate == rate,
                                onClick = { selectedExchangeRate = rate },
                                label = {
                                    Text(text = label, style = MaterialTheme.typography.bodySmall)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier.testTag("catalog_rate_${rate.toInt()}")
                            )
                        }
                    }
                }

                // Release Year Filter Row
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(yearOptions) { year ->
                        FilterChip(
                            selected = selectedYear == year,
                            onClick = { selectedYear = year },
                            label = {
                                Text(
                                    text = when (year) {
                                        null -> "全期間"
                                        2021 -> "〜2021年"
                                        else -> "${year}年"
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            modifier = Modifier.testTag("catalog_year_${year ?: "all"}")
                        )
                    }
                }

                // Spec & Feature Filter Row
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(CatalogFeatureFilter.entries) { filter ->
                        FilterChip(
                            selected = selectedFeature == filter,
                            onClick = { selectedFeature = filter },
                            label = {
                                Text(text = filter.label, style = MaterialTheme.typography.bodySmall)
                            },
                            leadingIcon = when (filter) {
                                CatalogFeatureFilter.YUTIME -> {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Bolt,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                CatalogFeatureFilter.LT -> {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                else -> null
                            },
                            modifier = Modifier.testTag("catalog_filter_${filter.name.lowercase()}")
                        )
                    }
                }

                // Maker Filter Row
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(CatalogMakerFilter.entries) { makerFilter ->
                        FilterChip(
                            selected = selectedMaker == makerFilter,
                            onClick = { selectedMaker = makerFilter },
                            label = {
                                Text(text = makerFilter.label, style = MaterialTheme.typography.bodySmall)
                            },
                            modifier = Modifier.testTag("catalog_maker_${makerFilter.name.lowercase()}")
                        )
                    }
                }
            }

            if (filteredMachines.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "条件に一致する機種が見つかりません",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Text(
                            text = "${filteredMachines.size}機種を表示中 • タップ1つでボーダー自動入力＆計測開始",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    items(filteredMachines, key = { it.code }) { item ->
                        val isRegistered = registeredMachineNames.contains(item.name)
                        CatalogMachineCard(
                            item = item,
                            exchangeRate = selectedExchangeRate,
                            isRegistered = isRegistered,
                            onStartClick = { onStartWithCatalogMachine(item, selectedExchangeRate) },
                            onAddOnlyClick = { onAddCatalogMachineOnly(item, selectedExchangeRate) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogMachineCard(
    item: CatalogMachineEntity,
    exchangeRate: Double,
    isRegistered: Boolean,
    onStartClick: () -> Unit,
    onAddOnlyClick: () -> Unit
) {
    val adjustedBorder = remember(item, exchangeRate) {
        item.borderForExchangeRate(exchangeRate)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(
            width = 1.dp,
            color = if (item.hasYuTime) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("catalog_card_${item.code}")
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Meta badges row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%d/%02d", item.releaseYear, item.releaseMonth),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "${item.specType} ${item.probabilityLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (item.hasYuTime && item.yuTimeCeiling > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "遊タイム${item.yuTimeCeiling}G",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
                if (item.hasLuckyTrigger) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "LT",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Title & Border box
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.maker,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (exchangeRate <= 25.05) "等価ボーダー" else "${exchangeRate.toInt()}玉ボーダー",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f", adjustedBorder),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (exchangeRate > 25.05) {
                            Text(
                                text = String.format(Locale.US, "等価 %.1f", item.equalBorder),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (item.notes.isNotBlank()) {
                Text(
                    text = item.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Action Buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onAddOnlyClick,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("catalog_add_${item.code}")
                ) {
                    Icon(
                        imageVector = if (isRegistered) Icons.Filled.Check else Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isRegistered) "登録済み" else "マイ機種へ",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Button(
                    onClick = onStartClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("catalog_start_${item.code}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "この台で計測開始",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
