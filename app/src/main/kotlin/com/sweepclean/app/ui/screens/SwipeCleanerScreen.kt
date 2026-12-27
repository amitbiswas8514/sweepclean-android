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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sweepclean.app.data.model.GalleryPhoto
import com.sweepclean.app.data.util.FormatUtils
import com.sweepclean.app.ui.MainUiState
import com.sweepclean.app.ui.components.EmptyStateView
import com.sweepclean.app.ui.components.LocalThumbnailImage
import com.sweepclean.app.ui.theme.CoralBin
import com.sweepclean.app.ui.theme.EmeraldKeep
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SwipeCleanerScreen(
    state: MainUiState,
    onSelectBucket: (String) -> Unit,
    onSwipeRightKeep: (GalleryPhoto) -> Unit,
    onSwipeLeftBin: (GalleryPhoto) -> Unit,
    onUndo: () -> Unit,
    onResetSession: () -> Unit,
    onOpenBin: () -> Unit,
    onRequestMediaPermission: () -> Unit
) {
    val queue = state.swipeQueue
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val screenWidthPx = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    val swipeThresholdPx = screenWidthPx * 0.28f

    var infoPhoto by remember { mutableStateOf<GalleryPhoto?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 10.dp)
    ) {
        // Header + session metrics
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Swipe Cleaner",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = if (queue.isNotEmpty()) {
                        "${queue.size} left • ${FormatUtils.formatBytes(state.sessionBinnedBytes)} binned"
                    } else {
                        "Right = Keep • Left = Move to Bin"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (state.binItems.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CoralBin.copy(alpha = 0.16f),
                    onClick = onOpenBin
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Open bin",
                            tint = CoralBin,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${state.binItems.size}",
                            color = CoralBin,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Album / bucket filter chips
        if (state.availableBuckets.size > 1) {
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.availableBuckets) { bucket ->
                    FilterChip(
                        selected = bucket == state.selectedBucket,
                        onClick = { onSelectBucket(bucket) },
                        label = { Text(bucket) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (!state.hasMediaPermission) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                EmptyStateView(
                    icon = Icons.Rounded.PhotoLibrary,
                    title = "Allow Photos Access",
                    subtitle = "Grant media access so you can swipe right to keep and left to bin your gallery photos.",
                    actionLabel = "Allow Photos",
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
                        title = if (state.allPhotos.isEmpty()) "No photos found" else "All caught up!",
                        subtitle = if (state.allPhotos.isEmpty()) {
                            "No gallery images were found on this device."
                        } else {
                            "You queued ${FormatUtils.formatBytes(state.sessionBinnedBytes)} for cleanup this session."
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
                        if (state.keptPhotoIds.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onResetSession,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Review Again")
                            }
                        }
                    }
                }
            }
            return@Column
        }

        val topPhoto = queue[0]
        val nextPhoto = queue.getOrNull(1)

        // Card Stack Container
        key(topPhoto.id) {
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
                        onSwipeRightKeep(topPhoto)
                    } else {
                        onSwipeLeftBin(topPhoto)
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
                // Background next card preview
                if (nextPhoto != null) {
                    SwipePhotoCardSurface(
                        photo = nextPhoto,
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
                        .pointerInput(topPhoto.id) {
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
                    SwipePhotoCardSurface(
                        photo = topPhoto,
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

            Spacer(modifier = Modifier.height(16.dp))

            // Swipe Hint + Action Buttons Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp),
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
                    modifier = Modifier.size(66.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Move to bin",
                            tint = CoralBin,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                // Info
                Surface(
                    onClick = { infoPhoto = topPhoto },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "Photo details",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Keep (Right Swipe)
                Surface(
                    onClick = { triggerSwipe(toRight = true) },
                    shape = CircleShape,
                    color = EmeraldKeep.copy(alpha = 0.16f),
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(66.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Keep photo",
                            tint = EmeraldKeep,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
    }

    infoPhoto?.let { photo ->
        AlertDialog(
            onDismissRequest = { infoPhoto = null },
            title = { Text(photo.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Size: ${FormatUtils.formatBytes(photo.sizeBytes)}")
                    if (photo.width > 0 && photo.height > 0) {
                        Text("Resolution: ${photo.width} × ${photo.height}")
                    }
                    Text("Album: ${photo.bucketName}")
                    Text("Date: ${FormatUtils.formatDate(photo.dateTakenMs)}")
                    if (photo.path.isNotBlank()) {
                        Text(
                            text = "Path: ${photo.path}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { infoPhoto = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun SwipePhotoCardSurface(
    photo: GalleryPhoto,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF0F172A))
    ) {
        LocalThumbnailImage(
            uriString = photo.uriString,
            contentDescription = photo.name,
            targetSize = 1080,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Bottom readability scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                    )
                )
        )

        // Metadata overlay
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White.copy(alpha = 0.22f)
                ) {
                    Text(
                        text = photo.bucketName,
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = FormatUtils.formatBytes(photo.sizeBytes),
                        color = Color(0xFFFDE68A),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = photo.name,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append(FormatUtils.formatDate(photo.dateTakenMs))
                    if (photo.width > 0 && photo.height > 0) {
                        append("  •  ${photo.width}×${photo.height}")
                    }
                },
                color = Color.White.copy(alpha = 0.78f),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
