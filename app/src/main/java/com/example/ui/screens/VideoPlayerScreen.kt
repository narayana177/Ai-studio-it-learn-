package com.example.ui.screens

import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.model.LearningMaterial
import com.example.data.model.TranscriptSegment
import com.example.data.search.GlobalSearchEngine
import com.example.ui.theme.GlassBadge
import com.example.ui.theme.GlassCard
import com.example.ui.theme.itLearnFilterChipBorder
import com.example.ui.theme.itLearnFilterChipColors
import com.example.ui.theme.itLearnTextFieldColors
import com.example.ui.theme.screenHeadingColor
import kotlinx.coroutines.delay

@Composable
fun VideoPlayerScreen(
    material: LearningMaterial?,
    initialTimestampMs: Long,
    onBack: () -> Unit,
) {
    val videoUrl = material?.remoteUrl
    var isPreparing by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var retryTick by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var currentPosMs by remember { mutableLongStateOf(initialTimestampMs.coerceAtLeast(0L)) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var showCaptions by remember { mutableStateOf(true) }
    var isFullScreen by remember { mutableStateOf(false) }
    var transcriptQuery by remember { mutableStateOf("") }

    val mediaPlayer = remember(retryTick, videoUrl) {
        if (videoUrl.isNullOrBlank()) null else MediaPlayer()
    }

    LaunchedEffect(mediaPlayer, isPlaying) {
        while (mediaPlayer != null && isPlaying) {
            try {
                if (mediaPlayer.isPlaying) {
                    currentPosMs = mediaPlayer.currentPosition.toLong()
                }
            } catch (_: Exception) {
            }
            delay(300L)
        }
    }

    DisposableEffect(mediaPlayer) {
        onDispose {
            try {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            } catch (_: Exception) {
            }
        }
    }

    val segments = material?.transcriptSegments.orEmpty()
    val activeCaption = remember(segments, currentPosMs) {
        segments.lastOrNull { it.timestampMs <= currentPosMs }?.text
    }
    val filteredTranscript = remember(segments, transcriptQuery) {
        val q = transcriptQuery.trim().lowercase()
        if (q.isBlank()) segments else segments.filter { it.text.lowercase().contains(q) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
    ) {
        if (!isFullScreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("video_back_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = material?.title ?: "Video Player",
                        style = MaterialTheme.typography.titleMedium,
                        color = screenHeadingColor(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = material?.subjectCode ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { showCaptions = !showCaptions }) {
                    Icon(
                        Icons.Filled.ClosedCaption,
                        contentDescription = "Toggle captions",
                        tint = if (showCaptions) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { isFullScreen = true }) {
                    Icon(
                        Icons.Filled.Fullscreen,
                        contentDescription = "Full screen",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        // Video Surface (stays true black cinema viewport with high-contrast white HUD)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .let { if (isFullScreen) it.weight(1f) else it.aspectRatio(16f / 9f) }
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            if (videoUrl.isNullOrBlank()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp),
                ) {
                    Text(
                        text = "No video stream URL is published for this lesson yet.",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, w: Int, h: Int) {
                                    val mp = mediaPlayer ?: return
                                    try {
                                        isPreparing = true
                                        errorMsg = null
                                        mp.setSurface(Surface(st))
                                        mp.setDataSource(videoUrl)
                                        mp.setOnPreparedListener { prepared ->
                                            isPreparing = false
                                            durationMs = prepared.duration.toLong().coerceAtLeast(1L)
                                            if (initialTimestampMs > 0L) {
                                                prepared.seekTo(initialTimestampMs.toInt())
                                            }
                                            prepared.playbackParams = prepared.playbackParams.setSpeed(playbackSpeed)
                                            prepared.start()
                                            isPlaying = true
                                        }
                                        mp.setOnErrorListener { _, what, extra ->
                                            isPreparing = false
                                            isPlaying = false
                                            errorMsg = "Playback error ($what/$extra). Check network connection."
                                            true
                                        }
                                        mp.setOnCompletionListener { isPlaying = false }
                                        mp.prepareAsync()
                                    } catch (e: Exception) {
                                        isPreparing = false
                                        errorMsg = e.localizedMessage ?: "Failed to start video stream."
                                    }
                                }

                                override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, w: Int, h: Int) {}
                                override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean = true
                                override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) {}
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                if (isPreparing) {
                    CircularProgressIndicator(color = Color.White)
                }
                if (errorMsg != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(errorMsg.orEmpty(), color = Color.White, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { retryTick++ },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) { Text("Retry") }
                    }
                }
                if (showCaptions && !activeCaption.isNullOrBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.78f),
                        contentColor = Color.White,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp, start = 16.dp, end = 16.dp),
                    ) {
                        Text(
                            text = activeCaption,
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                if (isFullScreen) {
                    IconButton(
                        onClick = { isFullScreen = false },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp),
                    ) {
                        Icon(Icons.Filled.FullscreenExit, contentDescription = "Exit full screen", tint = Color.White)
                    }
                }
            }
        }

        // Player Controls
        if (mediaPlayer != null) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            if (isPlaying) {
                                mediaPlayer.pause()
                                isPlaying = false
                            } else {
                                mediaPlayer.start()
                                isPlaying = true
                            }
                        },
                        modifier = Modifier.testTag("video_play_pause_button"),
                    ) {
                        Icon(
                            if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = "${GlobalSearchEngine.formatTimestamp(currentPosMs)} / ${GlobalSearchEngine.formatTimestamp(durationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(8.dp))
                    Slider(
                        value = if (durationMs > 0L) (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                        onValueChange = { frac ->
                            val target = (frac * durationMs).toLong()
                            currentPosMs = target
                            mediaPlayer.seekTo(target.toInt())
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                        val selected = playbackSpeed == spd
                        FilterChip(
                            selected = selected,
                            onClick = {
                                playbackSpeed = spd
                                try {
                                    mediaPlayer.playbackParams = mediaPlayer.playbackParams.setSpeed(spd)
                                } catch (_: Exception) {
                                }
                            },
                            colors = itLearnFilterChipColors(),
                            border = itLearnFilterChipBorder(selected),
                            label = { Text("${spd}x") },
                        )
                    }
                }
            }
        }

        // Searchable Transcript Section
        if (!isFullScreen) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Transcript & Timestamps",
                        style = MaterialTheme.typography.titleMedium,
                        color = screenHeadingColor(),
                    )
                    GlassBadge(label = material?.transcriptStatus?.label ?: "Transcript Unavailable")
                }
                Spacer(Modifier.height(8.dp))
                if (segments.isEmpty()) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.no_transcript_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = transcriptQuery,
                        onValueChange = { transcriptQuery = it },
                        placeholder = { Text("Search transcript…") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = itLearnTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filteredTranscript) { seg: TranscriptSegment ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    currentPosMs = seg.timestampMs
                                    mediaPlayer?.seekTo(seg.timestampMs.toInt())
                                },
                            ) {
                                Row(verticalAlignment = Alignment.Top) {
                                    GlassBadge(label = seg.timestampLabel)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = seg.text,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = if (transcriptQuery.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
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
