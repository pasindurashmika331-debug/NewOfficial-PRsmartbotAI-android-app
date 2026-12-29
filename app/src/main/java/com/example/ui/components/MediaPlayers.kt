package com.example.ui.components

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.media.MediaUtils
import com.example.ui.theme.LocalPrExtras
import java.io.File
import kotlin.math.floor

@Composable
fun GeneratedImageCard(
    imagePath: String,
    prompt: String,
    onSaved: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extras = LocalPrExtras.current
    var showFullScreen by remember { mutableStateOf(false) }
    val imageFile = remember(imagePath) { File(imagePath) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extras.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { showFullScreen = true }
            ) {
                AsyncImage(
                    model = imageFile,
                    contentDescription = prompt,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = prompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 4.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val res = MediaUtils.saveImageToGallery(context, imageFile)
                            onSaved(if (res.isSuccess) "Saved to Gallery" else "Couldn't save image")
                        },
                        modifier = Modifier.testTag("download_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Save image",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = {
                            MediaUtils.shareFile(context, imageFile, "image/png", "Share AI Image")
                        },
                        modifier = Modifier.testTag("share_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share image",
                            modifier = Modifier.size(20.dp),
                            tint = extras.textMuted
                        )
                    }
                }
            }
        }
    }

    if (showFullScreen) {
        FullScreenImageDialog(
            imageModel = imageFile,
            prompt = prompt,
            onDismiss = { showFullScreen = false },
            onSave = {
                val res = MediaUtils.saveImageToGallery(context, imageFile)
                onSaved(if (res.isSuccess) "Saved to Gallery" else "Couldn't save image")
            },
            onShare = {
                MediaUtils.shareFile(context, imageFile, "image/png", "Share AI Image")
            }
        )
    }
}

@Composable
fun FullScreenImageDialog(
    imageModel: Any,
    prompt: String,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
        ) {
            AsyncImage(
                model = imageModel,
                contentDescription = prompt,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close preview",
                        tint = Color.White
                    )
                }
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f)
                ) {
                    TextButton(onClick = onSave) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save", color = Color.White)
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f)
                ) {
                    TextButton(onClick = onShare) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun GeneratedVideoCard(
    videoPath: String?,
    framePaths: List<String>,
    prompt: String,
    onSaved: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extras = LocalPrExtras.current
    val videoFile = remember(videoPath) { videoPath?.let { File(it) }?.takeIf { it.exists() } }
    var useNativePlayer by remember(videoFile) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extras.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            ) {
                if (useNativePlayer && videoFile != null) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setVideoURI(Uri.fromFile(videoFile))
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    start()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    KenBurnsSlideshowPreview(
                        framePaths = framePaths,
                        onPlayMp4Click = if (videoFile != null) {
                            { useNativePlayer = true }
                        } else null
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = extras.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (videoFile != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val res = MediaUtils.saveVideoToGallery(context, videoFile)
                                onSaved(if (res.isSuccess) "Video saved to Movies" else "Couldn't save video")
                            },
                            modifier = Modifier.testTag("download_video_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Save video",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                MediaUtils.shareFile(context, videoFile, "video/mp4", "Share AI Video")
                            },
                            modifier = Modifier.testTag("share_video_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share video",
                                modifier = Modifier.size(20.dp),
                                tint = extras.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KenBurnsSlideshowPreview(
    framePaths: List<String>,
    onPlayMp4Click: (() -> Unit)?
) {
    val bitmaps = remember(framePaths) {
        framePaths.mapNotNull { MediaUtils.decodeSampledBitmap(File(it), 960)?.asImageBitmap() }
    }
    var isPlaying by remember { mutableStateOf(true) }

    if (bitmaps.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Video ready", color = Color.White, style = MaterialTheme.typography.bodySmall)
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "ken_burns")
    val timeline by transition.animateFloat(
        initialValue = 0f,
        targetValue = bitmaps.size.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = bitmaps.size * 2600, easing = LinearEasing)
        ),
        label = "timeline"
    )

    val activeTimeline = if (isPlaying) timeline else 0.15f
    val currentIdx = floor(activeTimeline).toInt().coerceIn(0, bitmaps.lastIndex)
    val nextIdx = (currentIdx + 1) % bitmaps.size
    val frac = activeTimeline - floor(activeTimeline)
    val fadeAlpha = if (frac > 0.78f && bitmaps.size > 1) ((frac - 0.78f) / 0.22f) else 0f
    val zoomIn = currentIdx % 2 == 0
    val scale = if (zoomIn) 1.04f + 0.18f * frac else 1.22f - 0.18f * frac

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            bitmap = bitmaps[currentIdx],
            contentDescription = "Video scene ${currentIdx + 1}",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        )
        if (fadeAlpha > 0f) {
            Image(
                bitmap = bitmaps[nextIdx],
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = fadeAlpha }
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .background(Color.Black.copy(alpha = 0.5f), CircleShape)
        ) {
            IconButton(
                onClick = {
                    if (onPlayMp4Click != null) onPlayMp4Click()
                    else isPlaying = !isPlaying
                }
            ) {
                Icon(
                    imageVector = if (onPlayMp4Click != null || !isPlaying) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.5f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
        ) {
            Text(
                text = "Scene ${currentIdx + 1}/${bitmaps.size}",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}
