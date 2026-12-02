package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixNormal
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.ui.theme.rememberAppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

private data class DoodleStroke(
    val points: List<Offset>,
    val color: Color,
    val widthRatio: Float,
    val isEraser: Boolean = false,
)

private val DoodlePenColors = listOf(
    Color(0xFF0F172A),
    Color(0xFFEF4444),
    Color(0xFF2563EB),
    Color(0xFF16A34A),
    Color(0xFFF59E0B),
    Color(0xFF9333EA),
    Color(0xFFFFFFFF),
)

@Composable
fun BlankDoodleSketchDialog(
    onSendDoodleUri: (Uri) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val strings = rememberAppStrings()
    val scope = rememberCoroutineScope()

    val bgOptions = remember(strings) {
        listOf(
            strings.doodleBgWhite to Color(0xFFFFFFFF),
            strings.doodleBgCream to Color(0xFFFFFBEB),
            strings.doodleBgDark to Color(0xFF1E293B),
            strings.doodleBgSky to Color(0xFFE0F2FE),
        )
    }

    var canvasBgColor by remember { mutableStateOf(Color(0xFFFFFFFF)) }
    val completedStrokes = remember { mutableStateListOf<DoodleStroke>() }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var selectedColor by remember { mutableStateOf(DoodlePenColors.first()) }
    var selectedWidthRatio by remember { mutableFloatStateOf(0.016f) }
    var isEraser by remember { mutableStateOf(false) }
    var bannerText by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    val canSend = completedStrokes.isNotEmpty() || bannerText.isNotBlank()

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("blank_doodle_dialog"),
            color = Color(0xFF0F172A),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                // Header toolbar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (!isSaving) onDismiss() }) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.cancel, tint = Color.White)
                        }
                        Icon(
                            imageVector = Icons.Rounded.Brush,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = strings.doodlePadTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (completedStrokes.isNotEmpty()) completedStrokes.removeAt(completedStrokes.lastIndex) },
                            enabled = completedStrokes.isNotEmpty() && !isSaving,
                            modifier = Modifier.testTag("doodle_undo_button"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = strings.drawUndoAction,
                                tint = if (completedStrokes.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.35f),
                            )
                        }
                        IconButton(
                            onClick = {
                                completedStrokes.clear()
                                activePoints = emptyList()
                            },
                            enabled = completedStrokes.isNotEmpty() && !isSaving,
                            modifier = Modifier.testTag("doodle_clear_button"),
                        ) {
                            Icon(
                                Icons.Rounded.DeleteSweep,
                                contentDescription = strings.drawClearAction,
                                tint = if (completedStrokes.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.35f),
                            )
                        }
                    }
                }

                // Canvas background preset chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    bgOptions.forEach { (label, bgCol) ->
                        val isBgSelected = canvasBgColor == bgCol
                        Surface(
                            onClick = {
                                canvasBgColor = bgCol
                                if (bgCol == Color(0xFF1E293B) && selectedColor == DoodlePenColors.first()) {
                                    selectedColor = Color(0xFFFFFFFF)
                                } else if (bgCol != Color(0xFF1E293B) && selectedColor == Color(0xFFFFFFFF)) {
                                    selectedColor = DoodlePenColors.first()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = bgCol,
                            border = BorderStroke(
                                width = if (isBgSelected) 2.5.dp else 1.dp,
                                color = if (isBgSelected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.3f),
                            ),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (bgCol == Color(0xFF1E293B)) Color.White else Color(0xFF0F172A),
                                )
                            }
                        }
                    }
                }

                // Square drawing canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(canvasBgColor)
                            .border(1.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                            .pointerInput(selectedColor, selectedWidthRatio, isEraser, canvasBgColor) {
                                detectDragGestures(
                                    onDragStart = { startOffset ->
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        val norm = Offset(
                                            (startOffset.x / w).coerceIn(0f, 1f),
                                            (startOffset.y / h).coerceIn(0f, 1f),
                                        )
                                        activePoints = listOf(norm, Offset((norm.x + 0.001f).coerceAtMost(1f), norm.y))
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        val norm = Offset(
                                            (change.position.x / w).coerceIn(0f, 1f),
                                            (change.position.y / h).coerceIn(0f, 1f),
                                        )
                                        activePoints = activePoints + norm
                                    },
                                    onDragEnd = {
                                        if (activePoints.size >= 2) {
                                            completedStrokes.add(
                                                DoodleStroke(
                                                    points = activePoints,
                                                    color = selectedColor,
                                                    widthRatio = if (isEraser) selectedWidthRatio * 1.6f else selectedWidthRatio,
                                                    isEraser = isEraser,
                                                )
                                            )
                                        }
                                        activePoints = emptyList()
                                    },
                                    onDragCancel = { activePoints = emptyList() },
                                )
                            }
                            .testTag("doodle_canvas"),
                    ) {
                        ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                            val minDim = min(size.width, size.height)
                            val allStrokes = if (activePoints.size >= 2) {
                                completedStrokes + DoodleStroke(
                                    points = activePoints,
                                    color = selectedColor,
                                    widthRatio = if (isEraser) selectedWidthRatio * 1.6f else selectedWidthRatio,
                                    isEraser = isEraser,
                                )
                            } else {
                                completedStrokes.toList()
                            }

                            allStrokes.forEach { stroke ->
                                if (stroke.points.size >= 2) {
                                    val path = androidx.compose.ui.graphics.Path()
                                    val first = stroke.points.first()
                                    path.moveTo(first.x * size.width, first.y * size.height)
                                    stroke.points.drop(1).forEach { pt ->
                                        path.lineTo(pt.x * size.width, pt.y * size.height)
                                    }
                                    drawPath(
                                        path = path,
                                        color = if (stroke.isEraser) canvasBgColor else stroke.color,
                                        style = Stroke(
                                            width = (stroke.widthRatio * minDim).coerceAtLeast(4f),
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round,
                                        ),
                                    )
                                }
                            }
                        }

                        if (completedStrokes.isEmpty() && activePoints.isEmpty()) {
                            Text(
                                text = strings.doodleEmptyHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (canvasBgColor == Color(0xFF1E293B)) {
                                    Color.White.copy(alpha = 0.45f)
                                } else {
                                    Color(0xFF64748B)
                                },
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }

                        if (bannerText.isNotBlank()) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 14.dp, start = 14.dp, end = 14.dp),
                            ) {
                                Text(
                                    text = bannerText,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                // Optional label overlay
                OutlinedTextField(
                    value = bannerText,
                    onValueChange = { if (it.length <= 60) bannerText = it },
                    singleLine = true,
                    placeholder = { Text(strings.drawAddTextPlaceholder) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF38BDF8),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                        focusedPlaceholderColor = Color.White.copy(alpha = 0.55f),
                        unfocusedPlaceholderColor = Color.White.copy(alpha = 0.55f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("doodle_text_overlay_input"),
                )

                // Pen color swatches + Eraser + Brush widths
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DoodlePenColors.forEach { swatch ->
                            val selected = !isEraser && selectedColor == swatch
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.45f),
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        isEraser = false
                                        selectedColor = swatch
                                    },
                            )
                        }

                        Surface(
                            onClick = { isEraser = !isEraser },
                            shape = CircleShape,
                            color = if (isEraser) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.14f),
                            modifier = Modifier
                                .size(30.dp)
                                .testTag("doodle_eraser_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoFixNormal,
                                    contentDescription = strings.doodleEraserLabel,
                                    tint = if (isEraser) Color(0xFF0F172A) else Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("S" to 0.008f, "M" to 0.016f, "L" to 0.030f).forEach { (label, ratio) ->
                            FilterChip(
                                selected = selectedWidthRatio == ratio,
                                onClick = { selectedWidthRatio = ratio },
                                label = { Text(label) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = {
                        isSaving = true
                        scope.launch {
                            val outUri = withContext(Dispatchers.IO) {
                                renderDoodleBitmapToCacheUri(
                                    context = context,
                                    bgColor = canvasBgColor,
                                    strokes = completedStrokes.toList(),
                                    bannerText = bannerText.trim(),
                                )
                            }
                            isSaving = false
                            if (outUri != null) {
                                onSendDoodleUri(outUri)
                            }
                        }
                    },
                    enabled = canSend && !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("doodle_send_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.doodleSendBtn, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private fun renderDoodleBitmapToCacheUri(
    context: Context,
    bgColor: Color,
    strokes: List<DoodleStroke>,
    bannerText: String,
): Uri? {
    return runCatching {
        val sizePx = 1080
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(bgColor.toArgb())

        strokes.forEach { stroke ->
            if (stroke.points.size >= 2) {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = (if (stroke.isEraser) bgColor else stroke.color).toArgb()
                    style = Paint.Style.STROKE
                    strokeWidth = (stroke.widthRatio * sizePx).coerceAtLeast(6f)
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val path = Path()
                val first = stroke.points.first()
                path.moveTo(first.x * sizePx, first.y * sizePx)
                stroke.points.drop(1).forEach { pt ->
                    path.lineTo(pt.x * sizePx, pt.y * sizePx)
                }
                canvas.drawPath(path, paint)
            }
        }

        if (bannerText.isNotBlank()) {
            val textSizePx = 54f
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                this.textSize = textSizePx
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(170, 0, 0, 0)
                style = Paint.Style.FILL
            }
            val textW = textPaint.measureText(bannerText)
            val cx = sizePx / 2f
            val baseY = sizePx - 64f
            canvas.drawRoundRect(
                cx - textW / 2f - 28f,
                baseY - textSizePx - 14f,
                cx + textW / 2f + 28f,
                baseY + 20f,
                22f,
                22f,
                bgPaint,
            )
            canvas.drawText(bannerText, cx, baseY, textPaint)
        }

        val dir = File(context.cacheDir, "shared_media").apply { mkdirs() }
        val file = File(dir, "doodle_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()
}
