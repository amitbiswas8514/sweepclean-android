package com.sweepclean.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sweepclean.app.data.model.FileCategory
import com.sweepclean.app.data.model.SortOption
import com.sweepclean.app.data.model.StorageFile
import com.sweepclean.app.data.util.FormatUtils
import com.sweepclean.app.ui.MainUiState
import com.sweepclean.app.ui.components.CategoryBadge
import com.sweepclean.app.ui.components.EmptyStateView
import com.sweepclean.app.ui.theme.CoralBin

@Composable
fun CategorySorterScreen(
    state: MainUiState,
    onSelectCategory: (FileCategory) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onMoveSelectedToBin: () -> Unit,
    onMoveSingleToBin: (StorageFile) -> Unit
) {
    val context = LocalContext.current
    val filtered = state.filteredFiles
    val totalFilteredSize = filtered.sumOf { it.sizeBytes }

    // Clear multi-select or search on back press before leaving tab
    BackHandler(enabled = state.selectedFileIds.isNotEmpty() || state.searchQuery.isNotEmpty()) {
        if (state.selectedFileIds.isNotEmpty()) {
            onClearSelection()
        } else {
            onSearchChange("")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Files by Type",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "${filtered.size} ${state.selectedCategory.label} • ${FormatUtils.formatBytes(totalFilteredSize)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (filtered.isNotEmpty()) {
                    val allSelected = state.selectedFileIds.size == filtered.size
                    TextButton(onClick = onSelectAll) {
                        Text(if (allSelected) "Deselect All" else "Select All")
                    }
                }
            }

            // Search bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                placeholder = { Text("Search ${state.selectedCategory.label.lowercase()}...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Category chips (PDF, APK, Videos, Images, Audio, Docs, Archives, Large, All)
            val categoryChips = listOf(FileCategory.ALL) + FileCategory.browsableCategories
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categoryChips) { cat ->
                    val selected = cat == state.selectedCategory
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = cat.color.copy(alpha = 0.22f),
                            selectedLabelColor = cat.color
                        )
                    )
                }
            }

            // Sort chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(SortOption.entries) { option ->
                    val selected = option == state.sortOption
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectSort(option) },
                        label = {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.FilterList,
                    title = "No ${state.selectedCategory.label} found",
                    subtitle = if (state.searchQuery.isNotBlank()) {
                        "Try clearing your search filter."
                    } else {
                        "No files matching this type were found in accessible storage."
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = if (state.selectedFileIds.isNotEmpty()) 96.dp else 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { file ->
                        val isSelected = file.id in state.selectedFileIds
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (state.selectedFileIds.isNotEmpty()) {
                                        onToggleSelect(file.id)
                                    } else {
                                        FormatUtils.openFile(context, file.path, file.mediaStoreUri)
                                    }
                                },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { onToggleSelect(file.id) }
                                )
                                CategoryBadge(category = file.category, size = 40.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = file.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${FormatUtils.formatBytes(file.sizeBytes)} • ${FormatUtils.formatDate(file.lastModifiedMs)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = file.category.color,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = file.path.substringBeforeLast('/'),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { FormatUtils.openFile(context, file.path, file.mediaStoreUri) }
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Open file",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onMoveSingleToBin(file) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Move to bin",
                                        tint = CoralBin
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Multi-select bottom action bar
        AnimatedVisibility(
            visible = state.selectedFileIds.isNotEmpty(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        ) {
            val selectedSize = filtered.filter { it.id in state.selectedFileIds }.sumOf { it.sizeBytes }
            Surface(
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                        }
                        Column {
                            Text(
                                text = "${state.selectedFileIds.size} selected",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = FormatUtils.formatBytes(selectedSize),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = onMoveSelectedToBin,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CoralBin)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Move to Bin")
                    }
                }
            }
        }
    }
}
