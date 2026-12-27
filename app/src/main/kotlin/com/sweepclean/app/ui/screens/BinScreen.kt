package com.sweepclean.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sweepclean.app.data.model.BinItem
import com.sweepclean.app.data.util.FormatUtils
import com.sweepclean.app.ui.MainUiState
import com.sweepclean.app.ui.components.CategoryBadge
import com.sweepclean.app.ui.components.EmptyStateView
import com.sweepclean.app.ui.components.LocalThumbnailImage
import com.sweepclean.app.ui.theme.CoralBin
import com.sweepclean.app.ui.theme.EmeraldKeep

@Composable
fun BinScreen(
    state: MainUiState,
    onRestoreItem: (BinItem) -> Unit,
    onRestoreAll: () -> Unit,
    onEmptyBin: () -> Unit
) {
    var showConfirmEmpty by remember { mutableStateOf(false) }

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
                    text = "Trash Bin",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = if (state.binItems.isEmpty()) {
                        "Your bin is empty"
                    } else {
                        "${state.binItems.size} item(s) • ${FormatUtils.formatBytes(state.totalBinBytes)}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.binItems.isNotEmpty()) CoralBin else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.binItems.isNotEmpty()) {
                TextButton(onClick = onRestoreAll) {
                    Text("Restore All")
                }
            }
        }

        if (state.binItems.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.DeleteOutline,
                title = "Nothing in Trash Bin",
                subtitle = "Swipe left on photos or tap the trash icon on any file to queue it here before deleting."
            )
            return@Column
        }

        // Action summary card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = CoralBin.copy(alpha = 0.12f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Reclaimable Space",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FormatUtils.formatBytes(state.totalBinBytes),
                        style = MaterialTheme.typography.headlineMedium,
                        color = CoralBin,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = { showConfirmEmpty = true },
                    enabled = !state.isEmptyingBin,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CoralBin)
                ) {
                    if (state.isEmptyingBin) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onError
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Empty Bin")
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.binItems, key = { it.id }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.isImage && item.mediaStoreUri != null) {
                            LocalThumbnailImage(
                                uriString = item.mediaStoreUri,
                                contentDescription = item.name,
                                targetSize = 160,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        } else {
                            CategoryBadge(category = item.category, size = 48.dp)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.category.label} • ${FormatUtils.formatBytes(item.sizeBytes)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onRestoreItem(item) }) {
                            Icon(
                                imageVector = Icons.Rounded.RestoreFromTrash,
                                contentDescription = "Restore item",
                                tint = EmeraldKeep
                            )
                        }
                    }
                }
            }
        }
    }

    if (showConfirmEmpty) {
        AlertDialog(
            onDismissRequest = { showConfirmEmpty = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = null,
                    tint = CoralBin
                )
            },
            title = { Text("Empty Trash Bin?") },
            text = {
                Text(
                    "Permanently delete ${state.binItems.size} item(s) and free ${FormatUtils.formatBytes(state.totalBinBytes)}? This cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmEmpty = false
                        onEmptyBin()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralBin)
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showConfirmEmpty = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
