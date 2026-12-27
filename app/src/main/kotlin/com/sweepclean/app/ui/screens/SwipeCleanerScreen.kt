package com.sweepclean.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sweepclean.app.data.model.SortOption
import com.sweepclean.app.data.model.SwipeItem
import com.sweepclean.app.data.model.SwipeMediaType
import com.sweepclean.app.data.util.FormatUtils
import com.sweepclean.app.ui.MainUiState
import com.sweepclean.app.ui.components.AudioAutoPlayPreview
import com.sweepclean.app.ui.components.EmptyStateView
import com.sweepclean.app.ui.components.LocalThumbnailImage
import com.sweepclean.app.ui.components.PdfFirstPagePreview
import com.sweepclean.app.ui.components.VideoAutoPlayPreview
import com.sweepclean.app.ui.theme.CoralBin
import com.sweepclean.app.ui.theme.EmeraldKeep
import com.sweepclean.app.ui.theme.RoseDoc
import com.sweepclean.app.ui.theme.SkyBlue
import com.sweepclean.app.ui.theme.TealAudio
import com.sweepclean.app.ui.theme.VioletMedia
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SwipeCleanerScreen(
    state: MainUiState,
    onSelectType: (SwipeMediaType) -> Unit,
    onSelectFolder: (String) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onToggleAutoPlay: () -> Unit,
    onToggleMute: () -> Unit,
    onSwipeRightKeep: (SwipeItem) -> Unit,
    onSwipeLeftBin: (SwipeItem) -> Unit,
    onUndo: () -> Unit,
    onResetSeenForType: () -> Unit,
    onOpenBin: () -> Unit,
    onRequestMediaPermission: () -> Unit
) {
    val context = LocalContext.current
    val queue = state.swipeQueue
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val screenWidthPx = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    val swipeThresholdPx = screenWidthPx * 0.28f

    var infoItem by remember { mutableStateOf<SwipeItem?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showResetSeenDialog by remember { mutableStateOf(false) }

    val activeType = state.selectedSwipeType
    val seenCount = state.seenCountFor(activeType)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp)
    ) {
        // Header + Sort + Seen counter + Bin pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Swipe Cleaner",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "${queue.size} left • $seenCount seen • ${FormatUtils.formatBytes(state.sessionBinnedBytes)} binned",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                // Sort menu trigger
                Box {
                    Surface(
                        onClick = { showSortMenu = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Sort by",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = state.swipeSortOption.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        SortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option.label,
                                        fontWeight = if (option == state.swipeSortOption) FontWeight.Bold else FontWeight.Normal,
                                        color = if (option == state.swipeSortOption) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                },
                                onClick = {
                                    onSelectSort(option)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }

                // Seen record pill (tap to reset)
                if (seenCount > 0) {
                    Surface(
                        onClick = { showResetSeenDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldKeep.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = "Seen record",
                                tint = EmeraldKeep,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "$seenCount",
                                color = EmeraldKeep,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Bin badge
                if (state.binItems.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CoralBin.copy(alpha = 0.16f),
                        onClick = onOpenBin
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Open bin",
                                tint = CoralBin,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "${state.binItems.size}",
                                color = CoralBin,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Media type selector (Photos, Videos, Audio, PDF)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SwipeMediaType.entries) { type ->
                val selected = type == activeType
                val accent = when (type) {
                    SwipeMediaType.PHOTO -> SkyBlue
                    SwipeMediaType.VIDEO -> VioletMedia
                    SwipeMediaType.AUDIO -> TealAudio
                    SwipeMediaType.PDF -> RoseDoc
                }
                val icon = when (type) {
                    SwipeMediaType.PHOTO -> Icons.Rounded.Image
                    SwipeMediaType.VIDEO -> Icons.Rounded.VideoFile
                    SwipeMediaType.AUDIO -> Icons.Rounded.AudioFile
                    SwipeMediaType.PDF -> Icons.Rounded.PictureAsPdf
                }
                val remaining = state.swipeRemainingCount(type)
                FilterChip(
                    selected = selected,
                    onClick = { onSelectType(type) },
                    leadingIcon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("${type.label} ($remaining)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent.copy(alpha = 0.22f),
                        selectedLabelColor = accent,
                        selectedLeadingIconColor = accent
                    )
                )
            }
        }

        // Folder chips + Auto-Play chip (for Video / Audio)
        val showAutoPlayChip = activeType == SwipeMediaType.VIDEO || activeType == SwipeMediaType.AUDIO
        if (state.availableSwipeFolders.size > 1 || showAutoPlayChip) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (showAutoPlayChip) {
                    item(key = "autoplay_toggle") {
                        FilterChip(
                            selected = state.autoPlayEnabled,
                            onClick = onToggleAutoPlay,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (state.autoPlayEnabled) "Auto-Play ON" else "Auto-Play OFF",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldKeep.copy(alpha = 0.2f),
                                selectedLabelColor = EmeraldKeep,
                                selectedLeadingIconColor = EmeraldKeep
                            )
                        )
                    }
                }
                items(state.availableSwipeFolders) { folder ->
                    FilterChip(
                        selected = folder == state.selectedSwipeFolder,
                        onClick = { onSelectFolder(folder) },
                        label = { Text(folder, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (!state.hasMediaPermission && !state.hasAllFilesAccess) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                EmptyStateView(
                    icon = Icons.Rounded.PhotoLibrary,
                    title = "Allow Media Access",
                    subtitle = "Grant access so you can swipe right to keep and left to bin your Photos, Videos, Audio & PDFs.",
                    actionLabel = "Allow Media",
                    onAction = onRequestMediaPermission
                )
            }
            return@Column
        }

        if (queue.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyStateView(
                        icon = Icons.Rounded.CheckCircle,
                        title = if (seenCount > 0) "All ${activeType.label} sorted!" else "No ${activeType.label} found",
                        subtitle = if (seenCount > 0) {
                            "You have already reviewed $seenCount item(s). Already-sorted files are hidden from this view."
                        } else {
                            "No ${activeType.label.lowercase()} were found in accessible storage."
                        }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (state.binItems.isNotEmpty()) {
                            Button(
                                onClick = onOpenBin,
                                colors = ButtonDefaults.buttonColors(containerColor = CoralBin),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Review Bin (${state.binItems.size})")
                            }
                        }
                        if (seenCount > 0) {
                            OutlinedButton(
                                onClick = { showResetSeenDialog = true },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reset Seen ($seenCount)")
                            }
                        }
                    }
                }
            }
            return@Column
        }

        val topItem = queue[0]
        val nextItem = queue.getOrNull(1)

        // Card Stack Container
        key(topItem.id) {
            val offsetX = remember { Animatable(0f) }
            val offsetY = remember { Animatable(0f) }

            val progress = (offsetX.value / swipeThresholdPx).coerceIn(-1f, 1f)
            val rotationDeg = (offsetX.value / screenWidthPx) * 18f
            val bgScale = 0.93f + (abs(progress) * 0.07f)

            fun triggerSwipe(toRight: Boolean) {
                scope.launch {
                    val targetX = if (toRight) screenWidthPx * 1.4f else -screenWidthPx * 1.4f
                    offsetX.animateTo(targetX, animationSpec = tween(220))
                    if (toRight) {
                        onSwipeRightKeep(topItem)
                    } else {
                        onSwipeLeftBin(topItem)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                // Background next card preview (static thumbnail/card, never auto-plays!)
                if (nextItem != null) {
                    SwipeCardBackgroundPreview(
                        item = nextItem,
                        modifier = Modifier
                            .fillMaxSize()
                            .scale(bgScale)
                            .alpha(0.7f + abs(progress) * 0.3f)
                    )
                }

                // Active draggable top card
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset {
                            IntOffset(
                                x = offsetX.value.roundToInt(),
                                y = offsetY.value.roundToInt()
                            )
                        }
                        .graphicsLayer { rotationZ = rotationDeg }
                        .pointerInput(topItem.id) {
                            detectDragGestures(
                                onDragEnd = {
                                    scope.launch {
                                        when {
                                            offsetX.value > swipeThresholdPx -> triggerSwipe(toRight = true)
                                            offsetX.value < -swipeThresholdPx -> triggerSwipe(toRight = false)
                                            else -> {
                                                launch {
                                                    offsetX.animateTo(
                                                        0f,
                                                        spring(stiffness = Spring.StiffnessMediumLow)
                                                    )
                                                }
                                                launch {
                                                    offsetY.animateTo(
                                                        0f,
                                                        spring(stiffness = Spring.StiffnessMediumLow)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                        offsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    scope.launch {
                                        offsetX.snapTo(offsetX.value + dragAmount.x)
                                        offsetY.snapTo(offsetY.value + dragAmount.y * 0.45f)
                                    }
                                }
                            )
                        }
                ) {
                    ActiveSwipeCardSurface(
                        item = topItem,
                        autoPlay = state.autoPlayEnabled,
                        isVideoMuted = state.isVideoMuted,
                        onToggleMute = onToggleMute,
                        modifier = Modifier.fillMaxSize()
                    )

                    // KEEP stamp (right swipe)
                    if (progress > 0.08f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(26.dp)
                                .rotate(-16f)
                                .alpha(progress.coerceIn(0f, 1f))
                                .border(4.dp, EmeraldKeep, RoundedCornerShape(10.dp))
                                .background(EmeraldKeep.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "KEEP",
                                color = EmeraldKeep,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 2.sp
                            )
                        }
                    }

                    // BIN stamp (left swipe)
                    if (progress < -0.08f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(26.dp)
                                .rotate(16f)
                                .alpha((-progress).coerceIn(0f, 1f))
                                .border(4.dp, CoralBin, RoundedCornerShape(10.dp))
                                .background(CoralBin.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "BIN",
                                color = CoralBin,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 2.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Action Buttons Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Undo
                Surface(
                    onClick = onUndo,
                    enabled = state.swipeHistory.isNotEmpty(),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Undo last swipe",
                            tint = if (state.swipeHistory.isNotEmpty()) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            }
                        )
                    }
                }

                // Bin (Left Swipe)
                Surface(
                    onClick = { triggerSwipe(toRight = false) },
                    shape = CircleShape,
                    color = CoralBin.copy(alpha = 0.16f),
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Move to bin",
                            tint = CoralBin,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                // Open full file
                Surface(
                    onClick = { FormatUtils.openFile(context, topItem.path, topItem.mediaStoreUri) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open file",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Info
                Surface(
                    onClick = { infoItem = topItem },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "File details",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Keep (Right Swipe)
                Surface(
                    onClick = { triggerSwipe(toRight = true) },
                    shape = CircleShape,
                    color = EmeraldKeep.copy(alpha = 0.16f),
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Keep file",
                            tint = EmeraldKeep,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }
    }

    infoItem?.let { item ->
        AlertDialog(
            onDismissRequest = { infoItem = null },
            title = { Text(item.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Type: ${item.type.label}")
                    Text("Size: ${FormatUtils.formatBytes(item.sizeBytes)}")
                    if (item.width > 0 && item.height > 0) {
                        Text("Resolution: ${item.width} × ${item.height}")
                    }
                    Text("Folder: ${item.folderName}")
                    Text("Date: ${FormatUtils.formatDate(item.dateMs)}")
                    if (item.path.isNotBlank()) {
                        Text(
                            text = "Path: ${item.path}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    FormatUtils.openFile(context, item.path, item.mediaStoreUri)
                    infoItem = null
                }) {
                    Text("Open File")
                }
            },
            dismissButton = {
                TextButton(onClick = { infoItem = null }) {
                    Text("Close")
                }
            }
        )
    }

    if (showResetSeenDialog) {
        AlertDialog(
            onDismissRequest = { showResetSeenDialog = false },
            icon = { Icon(Icons.Rounded.RestartAlt, contentDescription = null) },
            title = { Text("Reset Seen ${activeType.label}?") },
            text = {
                Text("This clears your saved seen record ($seenCount item(s)) for ${activeType.label} so you can swipe through them again. Items already in your Trash Bin stay binned.")
            },
            confirmButton = {
                Button(onClick = {
                    showResetSeenDialog = false
                    onResetSeenForType()
                }) {
                    Text("Reset Seen")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showResetSeenDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ActiveSwipeCardSurface(
    item: SwipeItem,
    autoPlay: Boolean,
    isVideoMuted: Boolean,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF0F172A))
    ) {
        when (item.type) {
            SwipeMediaType.PHOTO -> LocalThumbnailImage(
                uriString = item.mediaStoreUri,
                contentDescription = item.name,
                targetSize = 1080,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            SwipeMediaType.VIDEO -> VideoAutoPlayPreview(
                item = item,
                autoPlay = autoPlay,
                isMuted = isVideoMuted,
                onToggleMute = onToggleMute,
                modifier = Modifier.fillMaxSize()
            )

            SwipeMediaType.AUDIO -> AudioAutoPlayPreview(
                item = item,
                autoPlay = autoPlay,
                modifier = Modifier.fillMaxSize()
            )

            SwipeMediaType.PDF -> PdfFirstPagePreview(
                item = item,
                modifier = Modifier.fillMaxSize()
            )
        }

        SwipeCardMetadataOverlay(
            item = item,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun SwipeCardBackgroundPreview(
    item: SwipeItem,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF0F172A)),
        contentAlignment = Alignment.Center
    ) {
        when (item.type) {
            SwipeMediaType.PHOTO -> LocalThumbnailImage(
                uriString = item.mediaStoreUri,
                contentDescription = item.name,
                targetSize = 720,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            SwipeMediaType.VIDEO -> Icon(
                imageVector = Icons.Rounded.VideoFile,
                contentDescription = null,
                tint = VioletMedia.copy(alpha = 0.7f),
                modifier = Modifier.size(72.dp)
            )

            SwipeMediaType.AUDIO -> Icon(
                imageVector = Icons.Rounded.AudioFile,
                contentDescription = null,
                tint = TealAudio.copy(alpha = 0.7f),
                modifier = Modifier.size(72.dp)
            )

            SwipeMediaType.PDF -> Icon(
                imageVector = Icons.Rounded.PictureAsPdf,
                contentDescription = null,
                tint = RoseDoc.copy(alpha = 0.7f),
                modifier = Modifier.size(72.dp)
            )
        }

        SwipeCardMetadataOverlay(
            item = item,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun SwipeCardMetadataOverlay(
    item: SwipeItem,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                )
            )
            .padding(top = 36.dp, start = 20.dp, end = 20.dp, bottom = 18.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White.copy(alpha = 0.22f)
                ) {
                    Text(
                        text = item.folderName,
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = FormatUtils.formatBytes(item.sizeBytes),
                        color = Color(0xFFFDE68A),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = item.name,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append(FormatUtils.formatDate(item.dateMs))
                    if (item.width > 0 && item.height > 0) {
                        append("  •  ${item.width}×${item.height}")
                    }
                },
                color = Color.White.copy(alpha = 0.78f),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
