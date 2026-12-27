package com.sweepclean.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sweepclean.app.data.model.DuplicateGroup
import com.sweepclean.app.data.model.StorageFile
import com.sweepclean.app.data.util.FormatUtils
import com.sweepclean.app.ui.MainUiState
import com.sweepclean.app.ui.components.CategoryBadge
import com.sweepclean.app.ui.components.EmptyStateView
import com.sweepclean.app.ui.theme.AmberWarn
import com.sweepclean.app.ui.theme.CoralBin
import com.sweepclean.app.ui.theme.EmeraldKeep

@Composable
fun DuplicatesScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onBinGroupExtras: (DuplicateGroup) -> Unit,
    onBinAllExtras: () -> Unit,
    onMoveSingleToBin: (StorageFile) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val binned = state.binnedPaths
    val activeGroups = state.duplicateGroups
        .map { group -> group.copy(files = group.files.filter { it.path !in binned }) }
        .filter { it.files.size > 1 }

    val totalReclaimable = activeGroups.sumOf { it.reclaimableBytes }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back"
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Duplicate Finder",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = if (activeGroups.isEmpty()) {
                        "No duplicate files found"
                    } else {
                        "${activeGroups.size} groups • ${FormatUtils.formatBytes(totalReclaimable)} reclaimable"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (activeGroups.isNotEmpty()) AmberWarn else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (activeGroups.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.ContentCopy,
                title = "No duplicates found!",
                subtitle = if (!state.hasAllFilesAccess) {
                    "Grant All Files Access from Home for accurate cross-folder duplicate detection."
                } else {
                    "Your storage has no identical duplicate files ≥ 10 KB."
                }
            )
            return@Column
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = AmberWarn.copy(alpha = 0.14f))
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
                        text = "Potential Savings",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FormatUtils.formatBytes(totalReclaimable),
                        style = MaterialTheme.typography.headlineMedium,
                        color = AmberWarn,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = onBinAllExtras,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CoralBin)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoDelete,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bin Extras")
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(activeGroups, key = { "${it.hash}_${it.sizeBytes}" }) { group ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${group.files.size} copies • ${FormatUtils.formatBytes(group.sizeBytes)} each",
                                style = MaterialTheme.typography.titleMedium,
                                color = AmberWarn
                            )
                            Surface(
                                onClick = { onBinGroupExtras(group) },
                                shape = RoundedCornerShape(10.dp),
                                color = CoralBin.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "Keep Newest",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CoralBin,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        group.files.forEachIndexed { idx, file ->
                            val isNewest = idx == 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { FormatUtils.openFile(context, file.path, file.mediaStoreUri) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryBadge(category = file.category, size = 36.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = file.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isNewest) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = EmeraldKeep.copy(alpha = 0.18f)
                                            ) {
                                                Text(
                                                    text = "Newest",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EmeraldKeep,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${FormatUtils.formatDate(file.lastModifiedMs)} • ${file.path.substringBeforeLast('/')}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onMoveSingleToBin(file) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Move to bin",
                                        tint = CoralBin,
                                        modifier = Modifier.size(20.dp)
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
