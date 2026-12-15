package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.MachineCategory
import com.example.data.PresetMachine
import com.example.data.catalog.CatalogSeedData
import com.example.data.catalog.matchesSearchQuery
import java.util.Locale

@Composable
fun PresetCatalogDialog(
    onDismiss: () -> Unit,
    onSelectPreset: (PresetMachine, Double, Double) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(MachineCategory.ALL) }
    var use28Exchange by remember { mutableStateOf(true) }

    val allCatalog = remember { CatalogSeedData.machines }

    val filteredMachines = remember(allCatalog, searchQuery, selectedCategory) {
        allCatalog.filter { entity ->
            val categoryMatch = when (selectedCategory) {
                MachineCategory.ALL -> true
                MachineCategory.YUTIME -> entity.hasYuTime
                MachineCategory.LT_MIDDLE -> entity.hasLuckyTrigger || entity.specType == "ミドル"
                MachineCategory.DEKAHESO -> entity.equalBorder >= 22.0 ||
                    entity.notes.contains("デカヘソ") ||
                    entity.notes.contains("ドデカ")
            }
            categoryMatch && entity.matchesSearchQuery(searchQuery)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("preset_catalog_dialog")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "デジパチ ボーダーDB",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "タップで機種設定に自動入力（全${allCatalog.size}機種収録）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("preset_catalog_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "閉じる"
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("機種名・ひらがな検索 (例: うみ, えゔぁ, ほくと)") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_catalog_search_input")
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !use28Exchange,
                        onClick = { use28Exchange = false },
                        label = { Text("等価 (25玉)") },
                        modifier = Modifier.testTag("catalog_rate_25")
                    )
                    FilterChip(
                        selected = use28Exchange,
                        onClick = { use28Exchange = true },
                        label = { Text("3.57円 (28玉)") },
                        modifier = Modifier.testTag("catalog_rate_28")
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(MachineCategory.entries) { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(category.label, style = MaterialTheme.typography.bodySmall) }
                        )
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                ) {
                    items(filteredMachines, key = { it.code }) { entity ->
                        val border28 = entity.borderForExchangeRate(28.0)
                        val activeBorder = if (use28Exchange) border28 else entity.equalBorder
                        val activeRate = if (use28Exchange) 28.0 else 25.0

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val preset = PresetMachine(
                                        idKey = entity.code,
                                        name = entity.name,
                                        releaseMonth = "${entity.releaseYear}年${entity.releaseMonth}月",
                                        category = selectedCategory,
                                        equalBorder = entity.equalBorder,
                                        border28 = border28,
                                        hasYuTime = entity.hasYuTime,
                                        yuTimeCeiling = entity.yuTimeCeiling,
                                        specSummary = "${entity.specType} ${entity.probabilityLabel}"
                                    )
                                    onSelectPreset(preset, activeBorder, activeRate)
                                }
                                .testTag("preset_item_${entity.code}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = entity.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (entity.hasYuTime) {
                                            Icon(
                                                imageVector = Icons.Filled.Bolt,
                                                contentDescription = "遊タイム搭載",
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${entity.maker} • ${entity.specType} ${entity.probabilityLabel} • ${entity.releaseYear}/${entity.releaseMonth}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "ボーダー %.1f回/1k  (等価 %.1f / 28玉 %.1f)",
                                            activeBorder,
                                            entity.equalBorder,
                                            border28
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Filled.AddCircleOutline,
                                    contentDescription = "選択して追加",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
