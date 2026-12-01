package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.HowToVote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import android.media.ExifInterface
import com.example.data.model.ChatMessage
import com.example.ui.theme.rememberAppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun PollMessageContent(
    message: ChatMessage,
    currentUserId: String,
    isMine: Boolean,
    onVote: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    val totalVotes = message.totalPollVotes()
    val selectedOption = message.selectedPollOption(currentUserId)
    val primaryTextColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val mutedColor = if (isMine) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("poll_message_${message.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.HowToVote,
                contentDescription = null,
                tint = if (isMine) Color(0xFFBAE6FD) else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message.text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = primaryTextColor,
            )
        }

        message.pollOptions.forEachIndexed { index, optionLabel ->
            val votes = message.optionVoteCount(index)
            val fraction = if (totalVotes > 0) votes.toFloat() / totalVotes.toFloat() else 0f
            val pct = (fraction * 100f).roundToInt()
            val isChosen = selectedOption == index

            val trackBg = if (isMine) {
                Color.White.copy(alpha = 0.14f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            }
            val fillBg = if (isMine) {
                if (isChosen) Color.White.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.20f)
            } else {
                if (isChosen) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            }
            val borderStroke = if (isChosen) {
                BorderStroke(
                    width = 1.5.dp,
                    color = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                )
            } else {
                BorderStroke(
                    width = 1.dp,
                    color = if (isMine) Color.White.copy(alpha = 0.24f) else MaterialTheme.colorScheme.outlineVariant,
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = trackBg,
                border = borderStroke,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onVote(if (isChosen) null else index)
                    }
                    .testTag("poll_option_${message.id}_$index"),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (fraction > 0f) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .fillMaxWidth(fraction.coerceIn(0.04f, 1f))
                                .background(fillBg),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (isChosen) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = optionLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isChosen) FontWeight.SemiBold else FontWeight.Normal,
                            color = primaryTextColor,
                            modifier = Modifier.weight(1f),
                        )
                        if (totalVotes > 0) {
                            Text(
                                text = "$pct% ($votes)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = mutedColor,
                            )
                        }
                    }
                }
            }
        }

        val unit = if (totalVotes == 1) strings.pollVotesSingular else strings.pollVotesPlural
        Text(
            text = if (totalVotes > 0) "$totalVotes $unit" else strings.pollTapToVoteHint,
            style = MaterialTheme.typography.labelSmall,
            color = mutedColor,
        )
    }
}

@Composable
fun CreatePollDialog(
    onCreatePoll: (question: String, options: List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }

    val validOptions = options.map { it.trim() }.filter { it.isNotBlank() }
    val canSubmit = question.trim().isNotBlank() && validOptions.size >= 2

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.createPollTitle,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("create_poll_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it.take(200) },
                    label = { Text(strings.pollQuestionLabel) },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("poll_question_input"),
                )

                options.forEachIndexed { idx, value ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = value,
                            onValueChange = { next ->
                                options[idx] = next.take(80)
                            },
                            label = { Text("${strings.pollOptionPrefix} ${idx + 1}") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("poll_option_input_$idx"),
                        )
                        if (options.size > 2) {
                            IconButton(
                                onClick = { options.removeAt(idx) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = strings.cancel)
                            }
                        }
                    }
                }

                if (options.size < 6) {
                    OutlinedButton(
                        onClick = { options.add("") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_poll_option_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.addPollOptionAction)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (canSubmit) {
                        onCreatePoll(question.trim(), validOptions.take(6))
                    }
                },
                enabled = canSubmit,
                modifier = Modifier.testTag("submit_poll_button"),
            ) {
                Text(strings.pollSendAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        },
    )
}

private data class NormalizedStroke(
    val color: Color,
    val widthRatio: Float,
    val points: List<Offset>, // normalized 0f..1f relative to image canvas
)

private val BrushSwatches = listOf(
    Color.White,
    Color(0xFF4F46E5),
    Color(0xFFE11D48),
    Color(0xFFF59E0B),
    Color(0xFF10B981),
    Color(0xFF111827),
)

@Composable
fun PhotoDrawingEditorDialog(
    sourceUri: Uri,
    onSaveEditedUri: (Uri) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val strings = rememberAppStrings()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var baseBitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(sourceUri) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    val completedStrokes = remember { mutableStateListOf<NormalizedStroke>() }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var selectedColor by remember { mutableStateOf(Color(0xFFE11D48)) }
    var selectedWidthRatio by remember { mutableFloatStateOf(0.014f) }
    var stickerText by remember { mutableStateOf("") }

    LaunchedEffect(sourceUri) {
        isLoading = true
        baseBitmap = withContext(Dispatchers.IO) {
            loadEditableBitmap(context, sourceUri)
        }
        isLoading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("photo_drawing_editor_dialog"),
            color = Color(0xFF0B1120),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.cancel,
                            tint = Color.White,
                        )
                    }
                    Text(
                        text = strings.drawPhotoTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                if (completedStrokes.isNotEmpty()) {
                                    completedStrokes.removeAt(completedStrokes.lastIndex)
                                }
                            },
                            enabled = completedStrokes.isNotEmpty() && !isSaving,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("draw_undo_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = strings.drawUndoAction,
                                tint = Color.White,
                            )
                        }
                        IconButton(
                            onClick = {
                                completedStrokes.clear()
                                stickerText = ""
                            },
                            enabled = (completedStrokes.isNotEmpty() || stickerText.isNotBlank()) && !isSaving,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("draw_clear_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = strings.drawClearAction,
                                tint = Color.White,
                            )
                        }
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = baseBitmap
                    if (isLoading) {
                        CircularProgressIndicator(color = Color.White)
                    } else if (bmp != null) {
                        val maxW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                        val maxH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                        val scale = min(maxW / bmp.width.toFloat(), maxH / bmp.height.toFloat())
                        val boxW = with(density) { (bmp.width * scale).toDp() }
                        val boxH = with(density) { (bmp.height * scale).toDp() }

                        Box(
                            modifier = Modifier
                                .size(width = boxW, height = boxH)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp)),
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = strings.drawPhotoTitle,
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize(),
                            )

                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(selectedColor, selectedWidthRatio) {
                                        detectDragGestures(
                                            onDragStart = { offset ->
                                                val norm = Offset(
                                                    (offset.x / size.width.toFloat()).coerceIn(0f, 1f),
                                                    (offset.y / size.height.toFloat()).coerceIn(0f, 1f),
                                                )
                                                activePoints = listOf(norm, norm)
                                            },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                val norm = Offset(
                                                    (change.position.x / size.width.toFloat()).coerceIn(0f, 1f),
                                                    (change.position.y / size.height.toFloat()).coerceIn(0f, 1f),
                                                )
                                                activePoints = activePoints + norm
                                            },
                                            onDragEnd = {
                                                if (activePoints.isNotEmpty()) {
                                                    completedStrokes.add(
                                                        NormalizedStroke(
                                                            color = selectedColor,
                                                            widthRatio = selectedWidthRatio,
                                                            points = activePoints,
                                                        )
                                                    )
                                                }
                                                activePoints = emptyList()
                                            },
                                            onDragCancel = {
                                                activePoints = emptyList()
                                            },
                                        )
                                    },
                            ) {
                                val minDim = min(size.width, size.height)
                                val drawList = completedStrokes + if (activePoints.isNotEmpty()) {
                                    listOf(NormalizedStroke(selectedColor, selectedWidthRatio, activePoints))
                                } else {
                                    emptyList()
                                }
                                drawList.forEach { stroke ->
                                    if (stroke.points.size >= 2) {
                                        val path = androidx.compose.ui.graphics.Path()
                                        val first = stroke.points.first()
                                        path.moveTo(first.x * size.width, first.y * size.height)
                                        stroke.points.drop(1).forEach { pt ->
                                            path.lineTo(pt.x * size.width, pt.y * size.height)
                                        }
                                        drawPath(
                                            path = path,
                                            color = stroke.color,
                                            style = Stroke(
                                                width = (stroke.widthRatio * minDim).coerceAtLeast(3f),
                                                cap = StrokeCap.Round,
                                                join = StrokeJoin.Round,
                                            ),
                                        )
                                    }
                                }
                            }

                            if (stickerText.isNotBlank()) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.62f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(14.dp),
                                ) {
                                    Text(
                                        text = stickerText,
                                        color = selectedColor,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = stickerText,
                    onValueChange = { stickerText = it.take(60) },
                    placeholder = { Text(strings.drawAddTextPlaceholder, color = Color.White.copy(alpha = 0.6f)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .testTag("draw_text_overlay_input"),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BrushSwatches.forEach { swatch ->
                            val isSelected = selectedColor == swatch
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.5f),
                                        shape = CircleShape,
                                    )
                                    .clickable { selectedColor = swatch },
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("S" to 0.009f, "M" to 0.015f, "L" to 0.026f).forEach { (label, ratio) ->
                            FilterChip(
                                selected = selectedWidthRatio == ratio,
                                onClick = { selectedWidthRatio = ratio },
                                label = { Text(label) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                Button(
                    onClick = {
                        val bmp = baseBitmap ?: return@Button
                        isSaving = true
                        scope.launch {
                            val outUri = withContext(Dispatchers.IO) {
                                renderEditedBitmapToCacheUri(
                                    context = context,
                                    source = bmp,
                                    strokes = completedStrokes.toList(),
                                    labelText = stickerText.trim(),
                                    labelColor = selectedColor,
                                )
                            }
                            isSaving = false
                            if (outUri != null) {
                                onSaveEditedUri(outUri)
                            }
                        }
                    },
                    enabled = baseBitmap != null && !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("draw_apply_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(strings.drawDoneAction, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private fun loadEditableBitmap(context: Context, uri: Uri): Bitmap? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxSide = max(info.size.width, info.size.height)
                if (maxSide > 1440) {
                    val ratio = 1440f / maxSide.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                        (info.size.height * ratio).roundToInt().coerceAtLeast(1),
                    )
                }
            }.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var inSampleSize = 1
            while (max(bounds.outWidth, bounds.outHeight) / inSampleSize > 1440) {
                inSampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null
            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            }
            if (!matrix.isIdentity) {
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            } else {
                raw
            }
        }
    }.getOrNull()
}

private fun renderEditedBitmapToCacheUri(
    context: Context,
    source: Bitmap,
    strokes: List<NormalizedStroke>,
    labelText: String,
    labelColor: Color,
): Uri? {
    return runCatching {
        val mutable = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(mutable)
        val minDim = min(mutable.width, mutable.height).toFloat()

        strokes.forEach { stroke ->
            if (stroke.points.size >= 2) {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = stroke.color.toArgb()
                    style = Paint.Style.STROKE
                    strokeWidth = (stroke.widthRatio * minDim).coerceAtLeast(4f)
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val path = Path()
                val first = stroke.points.first()
                path.moveTo(first.x * mutable.width, first.y * mutable.height)
                stroke.points.drop(1).forEach { pt ->
                    path.lineTo(pt.x * mutable.width, pt.y * mutable.height)
                }
                canvas.drawPath(path, paint)
            }
        }

        if (labelText.isNotBlank()) {
            val textSizePx = (minDim * 0.055f).coerceIn(28f, 64f)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = labelColor.toArgb()
                this.textSize = textSizePx
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(160, 0, 0, 0)
                style = Paint.Style.FILL
            }
            val textW = textPaint.measureText(labelText)
            val cx = mutable.width / 2f
            val baseY = mutable.height - (minDim * 0.07f)
            val padH = textSizePx * 0.5f
            val padV = textSizePx * 0.38f
            canvas.drawRoundRect(
                cx - textW / 2f - padH,
                baseY - textSizePx - padV * 0.4f,
                cx + textW / 2f + padH,
                baseY + padV,
                20f,
                20f,
                bgPaint,
            )
            canvas.drawText(labelText, cx, baseY, textPaint)
        }

        val dir = File(context.cacheDir, "shared_media").apply { mkdirs() }
        val file = File(dir, "edited_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            mutable.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()
}
