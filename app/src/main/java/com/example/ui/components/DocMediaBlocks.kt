package com.example.ui.components

import android.media.MediaPlayer
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.io.File

private val MediaCardShape = RoundedCornerShape(14.dp)

@Composable
fun DocInlineImageBlock(
    block: NoteBlock,
    selected: Boolean,
    isArabic: Boolean,
    inkColor: Color,
    mutedColor: Color,
    borderColor: Color,
    onSelect: () -> Unit,
    onCaptionChange: (String) -> Unit,
    onReplaceImage: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onDelete: () -> Unit
) {
    val file = remember(block.mediaPath) { block.mediaPath?.let(::File) }
    val exists = file?.exists() == true
    var showFullViewer by remember { mutableStateOf(false) }

    Surface(
        shape = MediaCardShape,
        color = Color.Transparent,
        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        else BorderStroke(0.7.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("doc_image_block")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (exists) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 360.dp)
                        .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                        .clickable {
                            onSelect()
                            showFullViewer = true
                        }
                ) {
                    AsyncImage(
                        model = file,
                        contentDescription = block.mediaCaption.ifBlank { if (isArabic) "صورة" else "Bild" },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Filled.BrokenImage,
                        contentDescription = null,
                        tint = mutedColor
                    )
                    Text(
                        text = if (isArabic) "الصورة غير متوفرة" else "Bild nicht gefunden",
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor
                    )
                }
            }

            // Caption + compact toolbar when selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (block.mediaCaption.isEmpty()) {
                        Text(
                            text = if (isArabic) "إضافة تعليق للصورة..." else "Bildunterschrift hinzufügen...",
                            style = MaterialTheme.typography.bodySmall,
                            color = mutedColor
                        )
                    }
                    BasicTextField(
                        value = block.mediaCaption,
                        onValueChange = onCaptionChange,
                        singleLine = true,
                        textStyle = TextStyle(color = inkColor, fontSize = 12.5.sp),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (selected) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onReplaceImage, modifier = Modifier.testTag("doc_img_replace_btn")) {
                        Icon(
                            Icons.Filled.SwapHoriz,
                            contentDescription = if (isArabic) "استبدال الصورة" else "Ersetzen",
                            modifier = Modifier.size(20.dp),
                            tint = inkColor
                        )
                    }
                    if (onMoveUp != null) {
                        IconButton(onClick = onMoveUp) {
                            Icon(
                                Icons.Filled.ArrowUpward,
                                contentDescription = if (isArabic) "تحريك لأعلى" else "Nach oben",
                                modifier = Modifier.size(20.dp),
                                tint = inkColor
                            )
                        }
                    }
                    if (onMoveDown != null) {
                        IconButton(onClick = onMoveDown) {
                            Icon(
                                Icons.Filled.ArrowDownward,
                                contentDescription = if (isArabic) "تحريك لأسفل" else "Nach unten",
                                modifier = Modifier.size(20.dp),
                                tint = inkColor
                            )
                        }
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("doc_img_delete_btn")) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = if (isArabic) "حذف الصورة" else "Löschen",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    if (showFullViewer && exists) {
        var scale by remember { mutableFloatStateOf(1f) }
        var offsetX by remember { mutableFloatStateOf(0f) }
        var offsetY by remember { mutableFloatStateOf(0f) }
        Dialog(
            onDismissRequest = { showFullViewer = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.96f))
            ) {
                AsyncImage(
                    model = file,
                    contentDescription = block.mediaCaption,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = nextScale
                                if (nextScale > 1f) {
                                    offsetX += pan.x
                                    offsetY += pan.y
                                } else {
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                            }
                        }
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX
                            translationY = offsetY
                        }
                )
                IconButton(
                    onClick = { showFullViewer = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = if (isArabic) "إغلاق" else "Schließen",
                        tint = Color.White
                    )
                }
                if (block.mediaCaption.isNotBlank()) {
                    Text(
                        text = block.mediaCaption,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DocInlineAudioBlock(
    block: NoteBlock,
    selected: Boolean,
    isArabic: Boolean,
    inkColor: Color,
    mutedColor: Color,
    cardBg: Color,
    borderColor: Color,
    onSelect: () -> Unit,
    onCaptionChange: (String) -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onDelete: () -> Unit
) {
    val file = remember(block.mediaPath) { block.mediaPath?.let(::File) }
    val exists = file?.exists() == true
    var isPlaying by remember(block.mediaPath) { mutableStateOf(false) }
    var positionMs by remember(block.mediaPath) { mutableLongStateOf(0L) }
    var durationMs by remember(block.mediaPath, block.mediaDurationMs) {
        mutableLongStateOf(block.mediaDurationMs.coerceAtLeast(1000L))
    }
    var player by remember(block.mediaPath) { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(block.mediaPath) {
        onDispose {
            runCatching { player?.stop() }
            runCatching { player?.release() }
            player = null
        }
    }

    LaunchedEffect(isPlaying, player) {
        while (isPlaying && player != null) {
            val mp = player ?: break
            positionMs = runCatching { mp.currentPosition.toLong() }.getOrDefault(positionMs)
            delay(160L)
        }
    }

    fun togglePlay() {
        onSelect()
        if (!exists) return
        val current = player
        if (current != null && isPlaying) {
            runCatching { current.pause() }
            isPlaying = false
            return
        }
        if (current != null) {
            runCatching { current.start() }
            isPlaying = true
            return
        }
        val mp = MediaPlayer()
        runCatching {
            mp.setDataSource(file.absolutePath)
            mp.prepare()
            durationMs = mp.duration.toLong().coerceAtLeast(block.mediaDurationMs).coerceAtLeast(1000L)
            mp.setOnCompletionListener {
                isPlaying = false
                positionMs = 0L
                runCatching { it.seekTo(0) }
            }
            mp.start()
            player = mp
            isPlaying = true
        }.onFailure {
            runCatching { mp.release() }
            isPlaying = false
        }
    }

    Surface(
        shape = MediaCardShape,
        color = cardBg,
        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        else BorderStroke(0.8.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("doc_audio_block")
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (exists) MaterialTheme.colorScheme.primary else mutedColor.copy(alpha = 0.4f),
                    onClick = ::togglePlay,
                    enabled = exists,
                    modifier = Modifier.size(48.dp).testTag("doc_audio_play_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (block.mediaCaption.isEmpty()) {
                                Text(
                                    text = if (isArabic) "تسجيل صوتي" else "Sprachaufnahme",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = mutedColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = block.mediaCaption,
                                onValueChange = onCaptionChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = inkColor,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Slider(
                        value = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                        onValueChange = { frac ->
                            val target = (frac * durationMs).toLong()
                            positionMs = target
                            runCatching { player?.seekTo(target.toInt()) }
                        },
                        enabled = exists && player != null,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = RichNoteCodec.formatDurationShort(positionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedColor
                        )
                        Text(
                            text = if (exists) RichNoteCodec.formatDurationShort(durationMs)
                            else if (isArabic) "الملف مفقود" else "Datei fehlt",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (exists) mutedColor else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (selected) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onMoveUp != null) {
                        IconButton(onClick = onMoveUp) {
                            Icon(
                                Icons.Filled.ArrowUpward,
                                contentDescription = if (isArabic) "تحريك لأعلى" else "Nach oben",
                                modifier = Modifier.size(20.dp),
                                tint = inkColor
                            )
                        }
                    }
                    if (onMoveDown != null) {
                        IconButton(onClick = onMoveDown) {
                            Icon(
                                Icons.Filled.ArrowDownward,
                                contentDescription = if (isArabic) "تحريك لأسفل" else "Nach unten",
                                modifier = Modifier.size(20.dp),
                                tint = inkColor
                            )
                        }
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("doc_audio_delete_btn")) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = if (isArabic) "حذف التسجيل" else "Löschen",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DocLiveRecordingBar(
    elapsedMs: Long,
    isArabic: Boolean,
    onCancel: () -> Unit,
    onStopAndInsert: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulse = rememberInfiniteTransition(label = "doc_rec_pulse")
    val alpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "doc_rec_alpha"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        tonalElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth().testTag("doc_live_recording_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error)
            )
            Icon(
                Icons.Filled.Mic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (isArabic) "جارٍ التسجيل..." else "Aufnahme...",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = RichNoteCodec.formatDurationShort(elapsedMs),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
            IconButton(onClick = onCancel, modifier = Modifier.testTag("doc_rec_cancel_btn")) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = if (isArabic) "إلغاء" else "Abbrechen",
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.error,
                onClick = onStopAndInsert,
                modifier = Modifier.size(48.dp).testTag("doc_rec_stop_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.Stop,
                        contentDescription = if (isArabic) "حفظ وإدراج" else "Einfügen",
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
