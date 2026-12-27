package com.sweepclean.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sweepclean.app.data.model.FileCategory
import com.sweepclean.app.data.util.FormatUtils
import com.sweepclean.app.ui.MainUiState
import com.sweepclean.app.ui.components.PermissionSetupCard
import com.sweepclean.app.ui.components.StorageArcGauge
import com.sweepclean.app.ui.theme.AmberWarn
import com.sweepclean.app.ui.theme.CoralBin
import com.sweepclean.app.ui.theme.ElectricIndigo
import com.sweepclean.app.ui.theme.EmeraldKeep
import com.sweepclean.app.ui.theme.OrangeApk
import com.sweepclean.app.ui.theme.RoseDoc

@Composable
fun DashboardScreen(
    state: MainUiState,
    onRequestMedia: () -> Unit,
    onRequestAllFiles: () -> Unit,
    onRescan: () -> Unit,
    onOpenSwipe: () -> Unit,
    onOpenTree: () -> Unit,
    onOpenSizeMap: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onCleanEmptyFolders: () -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenBin: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "SweepClean",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (state.isScanning) {
                            "Scanning device storage..."
                        } else if (state.stats.scannedFileCount > 0) {
                            "${state.stats.scannedFileCount} files indexed"
                        } else {
                            "Smart storage & gallery cleaner"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRescan,
                    enabled = !state.isScanning
                ) {
                    if (state.isScanning) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Rescan storage"
                        )
                    }
                }
            }
        }

        // Permission prompt if needed
        if (!state.hasMediaPermission || !state.hasAllFilesAccess) {
            item {
                PermissionSetupCard(
                    hasMediaPermission = state.hasMediaPermission,
                    hasAllFilesAccess = state.hasAllFilesAccess,
                    onRequestMedia = onRequestMedia,
                    onRequestAllFiles = onRequestAllFiles
                )
            }
        }

        // Storage hero gauge card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StorageArcGauge(
                        usedRatio = state.stats.usedRatio,
                        usedBytes = state.stats.usedBytes,
                        totalBytes = state.stats.totalBytes,
                        freeBytes = state.stats.freeBytes
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MiniMetricRow(
                            label = "Large (>50MB)",
                            value = FormatUtils.formatBytes(state.stats.largeFilesBytes),
                            accent = AmberWarn,
                            onClick = { onOpenCategory(FileCategory.LARGE) }
                        )
                        MiniMetricRow(
                            label = "APKs (${state.stats.apkCount})",
                            value = FormatUtils.formatBytes(state.stats.apkBytes),
                            accent = OrangeApk,
                            onClick = { onOpenCategory(FileCategory.APK) }
                        )
                        MiniMetricRow(
                            label = "PDFs (${state.stats.pdfCount})",
                            value = FormatUtils.formatBytes(state.stats.pdfBytes),
                            accent = RoseDoc,
                            onClick = { onOpenCategory(FileCategory.PDF) }
                        )
                    }
                }
            }
        }

        // Bin Banner (if items queued)
        if (state.binItems.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenBin),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CoralBin.copy(alpha = 0.14f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(CoralBin.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = CoralBin
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${state.binItems.size} items in Trash Bin",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Ready to free ${FormatUtils.formatBytes(state.totalBinBytes)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoralBin
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = CoralBin
                        )
                    }
                }
            }
        }

        // Featured Tinder Photo Swipe CTA
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF4F46E5), Color(0xFF0EA5E9))
                        )
                    )
                    .clickable(onClick = onOpenSwipe)
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Swipe,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Swipe Photo Cleaner",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFFFDE68A),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (state.swipeQueue.isNotEmpty()) {
                                "${state.swipeQueue.size} photos ready • Right keep, Left bin"
                            } else {
                                "Swipe right to keep, left to move to bin"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = Color.White
                    )
                }
            }
        }

        // Quick Tools Grid
        item {
            Text(
                text = "Storage Tools",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickToolCard(
                        icon = Icons.Rounded.AccountTree,
                        title = "Files Tree",
                        subtitle = "Folder sizes",
                        accent = EmeraldKeep,
                        onClick = onOpenTree,
                        modifier = Modifier.weight(1f)
                    )
                    QuickToolCard(
                        icon = Icons.Rounded.GridView,
                        title = "Size Map",
                        subtitle = "Visual treemap",
                        accent = ElectricIndigo,
                        onClick = onOpenSizeMap,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickToolCard(
                        icon = Icons.Rounded.PictureAsPdf,
                        title = "PDF Files",
                        subtitle = "${state.stats.pdfCount} • ${FormatUtils.formatBytes(state.stats.pdfBytes)}",
                        accent = RoseDoc,
                        onClick = { onOpenCategory(FileCategory.PDF) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickToolCard(
                        icon = Icons.Rounded.Android,
                        title = "APK Installer",
                        subtitle = "${state.stats.apkCount} • ${FormatUtils.formatBytes(state.stats.apkBytes)}",
                        accent = OrangeApk,
                        onClick = { onOpenCategory(FileCategory.APK) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickToolCard(
                        icon = Icons.Rounded.ContentCopy,
                        title = "Duplicates",
                        subtitle = if (state.stats.duplicateGroupsCount > 0) {
                            "${state.stats.duplicateGroupsCount} groups • ${FormatUtils.formatBytes(state.stats.duplicateReclaimableBytes)}"
                        } else {
                            "Find copies"
                        },
                        accent = AmberWarn,
                        onClick = onOpenDuplicates,
                        modifier = Modifier.weight(1f)
                    )
                    QuickToolCard(
                        icon = Icons.Rounded.CleaningServices,
                        title = "Empty Folders",
                        subtitle = if (state.stats.emptyFoldersCount > 0) {
                            "${state.stats.emptyFoldersCount} empty • Tap to clean"
                        } else {
                            "All clean"
                        },
                        accent = Color(0xFF14B8A6),
                        onClick = onCleanEmptyFolders,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Breakdown by category
        item {
            Text(
                text = "Usage by Category",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                val maxCatBytes = state.stats.categorySummaries.maxOfOrNull { it.totalBytes }?.coerceAtLeast(1L) ?: 1L
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.stats.categorySummaries.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Grant storage access to see category breakdown.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        state.stats.categorySummaries.forEach { summary ->
                            val ratio = (summary.totalBytes.toFloat() / maxCatBytes.toFloat()).coerceIn(0f, 1f)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenCategory(summary.category) }
                                    .padding(vertical = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(summary.category.color)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${summary.category.label} (${summary.fileCount})",
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                    }
                                    Text(
                                        text = FormatUtils.formatBytes(summary.totalBytes),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(ratio)
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(summary.category.color)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Creator credit footer
        item {
            val context = LocalContext.current
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        runCatching {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://www.instagram.com/decode_with_amit/")
                            )
                            context.startActivity(intent)
                        }
                    },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Built by ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "@decode_with_amit",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = " on Instagram",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun MiniMetricRow(
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.12f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun QuickToolCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
