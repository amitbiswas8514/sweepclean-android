package com.sweepclean.app.ui.components

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.widget.VideoView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sweepclean.app.data.model.SwipeItem
import com.sweepclean.app.ui.theme.RoseDoc
import com.sweepclean.app.ui.theme.TealAudio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private fun formatDurationMs(ms: Int): String {
    if (ms <= 0) return "0:00"
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.getDefault(), "%d:%02d", min, sec)
}

@Composable
fun VideoAutoPlayPreview(
    item: SwipeItem,
    autoPlay: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPlaying by remember(item.id) { mutableStateOf(autoPlay) }
    var mediaPlayerRef by remember(item.id) { mutableStateOf<MediaPlayer?>(null) }
    var durationMs by remember(item.id) { mutableIntStateOf(0) }
    var currentMs by remember(item.id) { mutableIntStateOf(0) }

    val uri = remember(item.id) {
        if (!item.mediaStoreUri.isNullOrBlank()) {
            Uri.parse(item.mediaStoreUri)
        } else {
            Uri.fromFile(File(item.path))
        }
    }

    LaunchedEffect(isMuted, mediaPlayerRef) {
        val vol = if (isMuted) 0f else 1f
        runCatching { mediaPlayerRef?.setVolume(vol, vol) }
    }

    LaunchedEffect(isPlaying, mediaPlayerRef) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        runCatching {
            if (isPlaying && !mp.isPlaying) mp.start()
            else if (!isPlaying && mp.isPlaying) mp.pause()
        }
    }

    LaunchedEffect(isPlaying, mediaPlayerRef) {
        while (true) {
            runCatching {
                mediaPlayerRef?.let { mp ->
                    if (mp.isPlaying) {
                        currentMs = mp.currentPosition
                        if (durationMs == 0) durationMs = mp.duration
                    }
                }
            }
            delay(250)
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { isPlaying = !isPlaying }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoURI(uri)
                    setOnPreparedListener { mp ->
                        mp.isLooping = true
                        val vol = if (isMuted) 0f else 1f
                        mp.setVolume(vol, vol)
                        mediaPlayerRef = mp
                        durationMs = mp.duration
                        if (autoPlay && isPlaying) {
                            mp.start()
                        }
                    }
                    setOnErrorListener { _, _, _ -> true }
                }
            },
            update = { /* lifecycle managed via effects */ }
        )

        DisposableEffect(item.id) {
            onDispose {
                runCatching {
                    mediaPlayerRef?.stop()
                    mediaPlayerRef?.release()
                }
                mediaPlayerRef = null
            }
        }

        // Top controls overlay: duration pill + mute button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Black.copy(alpha = 0.55f)
            ) {
                Text(
                    text = if (durationMs > 0) {
                        "${formatDurationMs(currentMs)} / ${formatDurationMs(durationMs)}"
                    } else {
                        "VIDEO"
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            Surface(
                onClick = onToggleMute,
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isMuted) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = if (isMuted) "Unmute" else "Mute",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Centered pause indicator when paused
        if (!isPlaying) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.6f),
                modifier = Modifier
                    .size(68.dp)
                    .align(Alignment.Center)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play video",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AudioAutoPlayPreview(
    item: SwipeItem,
    autoPlay: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPlaying by remember(item.id) { mutableStateOf(false) }
    var isPrepared by remember(item.id) { mutableStateOf(false) }
    var durationMs by remember(item.id) { mutableIntStateOf(0) }
    var positionMs by remember(item.id) { mutableIntStateOf(0) }
    var errorText by remember(item.id) { mutableStateOf<String?>(null) }

    val mediaPlayer = remember(item.id) { MediaPlayer() }

    DisposableEffect(item.id) {
        val uri = if (!item.mediaStoreUri.isNullOrBlank()) {
            Uri.parse(item.mediaStoreUri)
        } else {
            Uri.fromFile(File(item.path))
        }
        try {
            mediaPlayer.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mediaPlayer.setDataSource(context, uri)
            mediaPlayer.isLooping = true
            mediaPlayer.setOnPreparedListener { mp ->
                isPrepared = true
                durationMs = mp.duration.coerceAtLeast(1)
                if (autoPlay) {
                    mp.start()
                    isPlaying = true
                }
            }
            mediaPlayer.setOnErrorListener { _, _, _ ->
                errorText = "Unable to preview audio"
                true
            }
            mediaPlayer.prepareAsync()
        } catch (_: Exception) {
            errorText = "Unable to preview audio"
        }

        onDispose {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.reset()
                mediaPlayer.release()
            }
        }
    }

    LaunchedEffect(isPlaying, isPrepared) {
        while (isPrepared) {
            runCatching {
                if (mediaPlayer.isPlaying) {
                    positionMs = mediaPlayer.currentPosition
                }
            }
            delay(200)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "eq")
    val barFactors = listOf(
        infiniteTransition.animateFloat(
            initialValue = 0.25f, targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
            label = "b1"
        ),
        infiniteTransition.animateFloat(
            initialValue = 0.65f, targetValue = 0.2f,
            animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
            label = "b2"
        ),
        infiniteTransition.animateFloat(
            initialValue = 0.35f, targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(510, easing = LinearEasing), RepeatMode.Reverse),
            label = "b3"
        ),
        infiniteTransition.animateFloat(
            initialValue = 0.85f, targetValue = 0.3f,
            animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
            label = "b4"
        ),
        infiniteTransition.animateFloat(
            initialValue = 0.2f, targetValue = 0.78f,
            animationSpec = infiniteRepeatable(tween(460, easing = LinearEasing), RepeatMode.Reverse),
            label = "b5"
        )
    )

    Box(
        modifier = modifier.background(Color(0xFF0B1F24)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .padding(bottom = 84.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Animated disc / equalizer badge
            Surface(
                shape = CircleShape,
                color = TealAudio.copy(alpha = 0.18f),
                modifier = Modifier.size(116.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isPlaying) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.height(48.dp)
                        ) {
                            barFactors.forEach { factor ->
                                Box(
                                    modifier = Modifier
                                        .width(7.dp)
                                        .height((46f * factor.value).dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(TealAudio)
                                )
                            }
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AudioFile,
                            contentDescription = null,
                            tint = TealAudio,
                            modifier = Modifier.size(54.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            if (errorText != null) {
                Text(
                    text = errorText!!,
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                // Seek slider
                Slider(
                    value = if (durationMs > 0) positionMs.toFloat() / durationMs.toFloat() else 0f,
                    onValueChange = { frac ->
                        if (isPrepared && durationMs > 0) {
                            val target = (frac * durationMs).toInt()
                            positionMs = target
                            runCatching { mediaPlayer.seekTo(target) }
                        }
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = TealAudio,
                        activeTrackColor = TealAudio,
                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDurationMs(positionMs),
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = if (isPrepared) formatDurationMs(durationMs) else "Loading...",
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    onClick = {
                        if (!isPrepared) return@Surface
                        runCatching {
                            if (mediaPlayer.isPlaying) {
                                mediaPlayer.pause()
                                isPlaying = false
                            } else {
                                mediaPlayer.start()
                                isPlaying = true
                            }
                        }
                    },
                    shape = CircleShape,
                    color = TealAudio,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (!isPrepared) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PdfFirstPagePreview(
    item: SwipeItem,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    var pageCount by remember(item.id) { mutableIntStateOf(0) }
    var failed by remember(item.id) { mutableStateOf(false) }

    LaunchedEffect(item.id) {
        withContext(Dispatchers.IO) {
            var pfd: ParcelFileDescriptor? = null
            var renderer: PdfRenderer? = null
            try {
                pfd = if (item.path.isNotBlank() && File(item.path).exists()) {
                    ParcelFileDescriptor.open(File(item.path), ParcelFileDescriptor.MODE_READ_ONLY)
                } else if (!item.mediaStoreUri.isNullOrBlank()) {
                    context.contentResolver.openFileDescriptor(Uri.parse(item.mediaStoreUri), "r")
                } else {
                    null
                }
                if (pfd != null) {
                    renderer = PdfRenderer(pfd)
                    pageCount = renderer.pageCount
                    if (renderer.pageCount > 0) {
                        val page = renderer.openPage(0)
                        val targetW = 900
                        val scale = targetW.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val targetH = (page.height * scale).toInt().coerceIn(300, 1400)
                        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()
                        bitmap = bmp
                    } else {
                        failed = true
                    }
                } else {
                    failed = true
                }
            } catch (_: Exception) {
                failed = true
            } finally {
                runCatching { renderer?.close() }
                runCatching { pfd?.close() }
            }
        }
    }

    Box(
        modifier = modifier.background(Color(0xFF1F2430)),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 14.dp)
                    .padding(bottom = 80.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
        } else if (failed) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.PictureAsPdf,
                    contentDescription = null,
                    tint = RoseDoc,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "PDF preview unavailable",
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            CircularProgressIndicator(color = RoseDoc)
        }

        // Top badge showing page count
        if (pageCount > 0) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = RoseDoc.copy(alpha = 0.9f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
            ) {
                Text(
                    text = if (pageCount == 1) "1 page" else "$pageCount pages",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}
