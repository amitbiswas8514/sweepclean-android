package com.sweepclean.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sweepclean.app.data.model.TreeNode
import com.sweepclean.app.data.util.FormatUtils
import com.sweepclean.app.ui.MainUiState
import com.sweepclean.app.ui.components.CategoryBadge
import com.sweepclean.app.ui.components.EmptyStateView
import com.sweepclean.app.ui.theme.CoralBin
import com.sweepclean.app.ui.theme.EmeraldKeep

@Composable
fun TreeExplorerScreen(
    state: MainUiState,
    onMoveFileToBin: (TreeNode) -> Unit,
    onOpenSizeMap: () -> Unit,
    onRequestScan: () -> Unit
) {
    val context = LocalContext.current
    val navStack = remember { mutableStateListOf<TreeNode>() }

    LaunchedEffect(state.rootTree) {
        val root = state.rootTree
        if (root != null && navStack.isEmpty()) {
            navStack.add(root)
        } else if (root != null && navStack.isNotEmpty()) {
            navStack[0] = root
        }
    }

    val currentNode = navStack.lastOrNull() ?: state.rootTree

    // Intercept system back button to navigate up folder tree before leaving screen
    BackHandler(enabled = navStack.size > 1) {
        navStack.removeAt(navStack.lastIndex)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (navStack.size > 1) {
                    IconButton(onClick = { navStack.removeAt(navStack.lastIndex) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Up one folder"
                        )
                    }
                }
                Column {
                    Text(
                        text = currentNode?.name ?: "Files Tree",
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (currentNode != null) {
                        Text(
                            text = "${FormatUtils.formatBytes(currentNode.sizeBytes)} • ${currentNode.fileCount} items",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            IconButton(onClick = onOpenSizeMap) {
                Icon(
                    imageVector = Icons.Rounded.GridView,
                    contentDescription = "View Size Map",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Breadcrumbs
        if (navStack.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                navStack.forEachIndexed { index, node ->
                    val isLast = index == navStack.lastIndex
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isLast) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.clickable {
                            while (navStack.size > index + 1) {
                                navStack.removeAt(navStack.lastIndex)
                            }
                        }
                    ) {
                        Text(
                            text = node.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isLast) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    if (!isLast) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val children = currentNode?.children.orEmpty()
        if (children.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.AccountTree,
                title = if (state.isScanning) "Building folder tree..." else "No files indexed here",
                subtitle = if (!state.hasAllFilesAccess) {
                    "Grant All Files Access from Home to inspect every directory size."
                } else {
                    "Tap refresh to scan your storage folders."
                },
                actionLabel = if (!state.isScanning) "Scan Storage" else null,
                onAction = onRequestScan
            )
        } else {
            val parentTotal = currentNode?.sizeBytes?.coerceAtLeast(1L) ?: 1L
            val binnedPaths = state.binnedPaths

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(children, key = { it.path }) { node ->
                    val isBinned = node.path in binnedPaths
                    val ratio = (node.sizeBytes.toFloat() / parentTotal.toFloat()).coerceIn(0f, 1f)
                    val barColor = if (node.isDirectory) EmeraldKeep else node.category.color

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (node.isDirectory) {
                                    navStack.add(node)
                                } else {
                                    FormatUtils.openFile(context, node.path)
                                }
                            },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isBinned) {
                                CoralBin.copy(alpha = 0.08f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryBadge(
                                category = node.category,
                                isDirectory = node.isDirectory
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = node.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = FormatUtils.formatBytes(node.sizeBytes),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = barColor
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (node.isDirectory) {
                                            "${node.fileCount} files"
                                        } else {
                                            FormatUtils.formatDate(node.lastModifiedMs)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = FormatUtils.formatPercent(node.sizeBytes, parentTotal),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(ratio.coerceAtLeast(0.02f))
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(barColor)
                                    )
                                }
                            }

                            if (!node.isDirectory && !isBinned) {
                                IconButton(onClick = { onMoveFileToBin(node) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Move to bin",
                                        tint = CoralBin
                                    )
                                }
                            } else if (node.isDirectory) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Open folder",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
