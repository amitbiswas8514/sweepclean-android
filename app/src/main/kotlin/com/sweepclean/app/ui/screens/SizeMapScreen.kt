package com.sweepclean.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sweepclean.app.data.model.TreeNode
import com.sweepclean.app.data.util.FormatUtils
import com.sweepclean.app.data.util.TreemapLayout
import com.sweepclean.app.ui.MainUiState
import com.sweepclean.app.ui.components.EmptyStateView
import com.sweepclean.app.ui.theme.CoralBin

@Composable
fun SizeMapScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onMoveFileToBin: (TreeNode) -> Unit,
    onRequestScan: () -> Unit
) {
    val context = LocalContext.current
    val navStack = remember { mutableStateListOf<TreeNode>() }
    var selectedNode by remember { mutableStateOf<TreeNode?>(null) }

    // Intercept system back: zoom out one folder level, else close Size Map
    BackHandler {
        if (navStack.size > 1) {
            navStack.removeAt(navStack.lastIndex)
            selectedNode = null
        } else {
            onBack()
        }
    }

    LaunchedEffect(state.rootTree) {
        val root = state.rootTree
        if (root != null && navStack.isEmpty()) {
            navStack.add(root)
        } else if (root != null && navStack.isNotEmpty()) {
            navStack[0] = root
        }
    }

    val currentNode = navStack.lastOrNull() ?: state.rootTree

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                if (navStack.size > 1) {
                    navStack.removeAt(navStack.lastIndex)
                    selectedNode = null
                } else {
                    onBack()
                }
            }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back"
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Size Map",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = currentNode?.let {
                        "${it.name} • ${FormatUtils.formatBytes(it.sizeBytes)}"
                    } ?: "Tap a tile to inspect or drill down",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val children = currentNode?.children.orEmpty()
        if (children.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.GridView,
                title = "No storage map data yet",
                subtitle = "Scan your device storage to visualize space usage as an interactive treemap.",
                actionLabel = "Scan Now",
                onAction = onRequestScan
            )
            return@Column
        }

        // Interactive Treemap Canvas with overlaid labels
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(4.dp)
        ) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }

            val treemapItems = remember(children, widthPx, heightPx) {
                TreemapLayout.layout(children, widthPx, heightPx, maxItems = 20)
            }

            val parentSize = currentNode?.sizeBytes?.coerceAtLeast(1L) ?: 1L
            val gapPx = with(density) { 2.5.dp.toPx() }
            val radiusPx = with(density) { 10.dp.toPx() }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(treemapItems) {
                        detectTapGestures { offset ->
                            val hit = treemapItems.firstOrNull { item ->
                                offset.x in item.left..item.right && offset.y in item.top..item.bottom
                            }
                            if (hit != null) {
                                if (selectedNode?.path == hit.node.path && hit.node.isDirectory && hit.node.children.isNotEmpty()) {
                                    navStack.add(hit.node)
                                    selectedNode = null
                                } else {
                                    selectedNode = hit.node
                                }
                            }
                        }
                    }
            ) {
                treemapItems.forEach { item ->
                    val isSelected = selectedNode?.path == item.node.path
                    val l = item.left + gapPx
                    val t = item.top + gapPx
                    val r = (item.right - gapPx).coerceAtLeast(l + 2f)
                    val b = (item.bottom - gapPx).coerceAtLeast(t + 2f)

                    drawRoundRect(
                        color = item.color.copy(alpha = if (isSelected) 1f else 0.84f),
                        topLeft = Offset(l, t),
                        size = Size(r - l, b - t),
                        cornerRadius = CornerRadius(radiusPx, radiusPx)
                    )
                    if (isSelected) {
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(l, t),
                            size = Size(r - l, b - t),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                }
            }

            // Overlay crisp text labels on tiles large enough to read
            treemapItems.forEach { item ->
                val tileWDp = with(density) { item.width.toDp() }
                val tileHDp = with(density) { item.height.toDp() }
                if (tileWDp >= 56.dp && tileHDp >= 38.dp) {
                    val leftDp = with(density) { item.left.toDp() }
                    val topDp = with(density) { item.top.toDp() }
                    Box(
                        modifier = Modifier
                            .padding(start = leftDp + 8.dp, top = topDp + 6.dp)
                            .width((tileWDp - 16.dp).coerceAtLeast(0.dp))
                            .height((tileHDp - 12.dp).coerceAtLeast(0.dp))
                    ) {
                        Column {
                            Text(
                                text = item.node.name,
                                color = Color.White,
                                fontSize = if (tileWDp > 120.dp) 13.sp else 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = if (tileHDp > 70.dp) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = FormatUtils.formatBytes(item.node.sizeBytes),
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                            if (tileWDp >= 95.dp && tileHDp >= 72.dp) {
                                Text(
                                    text = FormatUtils.formatPercent(item.node.sizeBytes, parentSize),
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 10.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Inspector card for tapped tile
        val inspected = selectedNode
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            if (inspected == null) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridView,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Tap any block to inspect. Tap a folder block twice to zoom inside.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = inspected.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (inspected.isDirectory) {
                                    "Folder • ${inspected.fileCount} items • ${FormatUtils.formatBytes(inspected.sizeBytes)}"
                                } else {
                                    "${inspected.category.label} • ${FormatUtils.formatBytes(inspected.sizeBytes)} • ${FormatUtils.formatDate(inspected.lastModifiedMs)}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (inspected.isDirectory && inspected.children.isNotEmpty()) {
                            Button(
                                onClick = {
                                    navStack.add(inspected)
                                    selectedNode = null
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Zoom Into Folder")
                            }
                        } else if (!inspected.isDirectory) {
                            OutlinedButton(
                                onClick = { FormatUtils.openFile(context, inspected.path) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open")
                            }
                            Button(
                                onClick = {
                                    onMoveFileToBin(inspected)
                                    selectedNode = null
                                },
                                modifier = Modifier.weight(1f),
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
    }
}
