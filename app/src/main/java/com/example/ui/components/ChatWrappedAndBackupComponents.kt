package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.media.DeviceSaveOutcome
import com.example.data.media.MediaDeviceSaver
import com.example.data.model.ChatMessage
import com.example.data.model.MessageType
import com.example.ui.theme.rememberAppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class ChatWrappedStats(
    val conversationTitle: String,
    val totalMessages: Int,
    val mediaCount: Int,
    val voiceCount: Int,
    val senderLeaderboard: List<Pair<String, Int>>,
    val topReactions: List<Pair<String, Int>>,
    val peakHour24: Int?,
    val peakHourLabel: String,
    val firstMessageDateLabel: String?,
)

object ChatAnalyticsCalculator {
    fun compute(
        messages: List<ChatMessage>,
        conversationTitle: String,
        memberNames: Map<String, String>,
        isBangla: Boolean = false,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): ChatWrappedStats {
        var mediaCount = 0
        var voiceCount = 0
        val senderCounts = LinkedHashMap<String, Int>()
        val reactionCounts = LinkedHashMap<String, Int>()
        val hourBuckets = IntArray(24)
        var earliestMillis = Long.MAX_VALUE
        var hasTimestampedMsg = false

        messages.forEach { msg ->
            val type = msg.resolvedType()
            when (type) {
                MessageType.IMAGE, MessageType.VIDEO, MessageType.FILE -> mediaCount++
                MessageType.VOICE -> voiceCount++
                else -> Unit
            }

            if (type != MessageType.CALL_LOG) {
                val resolvedName = memberNames[msg.senderId]?.takeIf { it.isNotBlank() }
                    ?: msg.senderName.takeIf { it.isNotBlank() }
                    ?: if (isBangla) "সদস্য" else "Member"
                senderCounts[resolvedName] = (senderCounts[resolvedName] ?: 0) + 1
            }

            msg.reactions.values.forEach { emoji ->
                if (emoji.isNotBlank()) {
                    reactionCounts[emoji] = (reactionCounts[emoji] ?: 0) + 1
                }
            }

            val tsMillis = msg.createdAt?.toDate()?.time
            if (tsMillis != null && tsMillis > 0L) {
                hasTimestampedMsg = true
                if (tsMillis < earliestMillis) earliestMillis = tsMillis
                val cal = Calendar.getInstance(timeZone).apply { timeInMillis = tsMillis }
                val hr = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
                hourBuckets[hr]++
            }
        }

        val sortedSenders = senderCounts.entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }
            .take(5)

        val sortedReactions = reactionCounts.entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }
            .take(6)

        val peakIdx = if (hasTimestampedMsg) {
            hourBuckets.indices.maxByOrNull { hourBuckets[it] }
        } else {
            null
        }
        val peakHourLabel = if (peakIdx != null && hourBuckets[peakIdx] > 0) {
            formatHourWindow(peakIdx)
        } else {
            if (isBangla) "তথ্য নেই" else "N/A"
        }

        val firstDateLabel = if (hasTimestampedMsg && earliestMillis != Long.MAX_VALUE) {
            SimpleDateFormat("dd MMM yyyy", Locale.US).apply {
                this.timeZone = timeZone
            }.format(Date(earliestMillis))
        } else {
            null
        }

        return ChatWrappedStats(
            conversationTitle = conversationTitle,
            totalMessages = messages.size,
            mediaCount = mediaCount,
            voiceCount = voiceCount,
            senderLeaderboard = sortedSenders,
            topReactions = sortedReactions,
            peakHour24 = peakIdx,
            peakHourLabel = peakHourLabel,
            firstMessageDateLabel = firstDateLabel,
        )
    }

    internal fun formatHourWindow(hour24: Int): String {
        val h = hour24.coerceIn(0, 23)
        val amPm = if (h < 12) "AM" else "PM"
        val h12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return "$h12:00 $amPm"
    }
}

object ChatBackupExporter {
    fun buildShareSummaryText(stats: ChatWrappedStats, isBangla: Boolean): String {
        val sb = StringBuilder()
        sb.appendLine(if (isBangla) "✨ FaizoWorld চ্যাট র‍্যাপড: ${stats.conversationTitle}" else "✨ FaizoWorld Chat Wrapped: ${stats.conversationTitle}")
        sb.appendLine(
            if (isBangla) {
                "• মোট মেসেজ: ${stats.totalMessages} (মিডিয়া: ${stats.mediaCount}, ভয়েস: ${stats.voiceCount})"
            } else {
                "• Total Messages: ${stats.totalMessages} (Media: ${stats.mediaCount}, Voice: ${stats.voiceCount})"
            }
        )
        sb.appendLine(
            if (isBangla) "• সবচেয়ে অ্যাক্টিভ সময়: ${stats.peakHourLabel}" else "• Peak Active Hour: ${stats.peakHourLabel}"
        )
        if (stats.senderLeaderboard.isNotEmpty()) {
            val top = stats.senderLeaderboard.take(3).joinToString(", ") { "${it.first} (${it.second})" }
            sb.appendLine(if (isBangla) "• শীর্ষ সদস্য: $top" else "• Top Contributors: $top")
        }
        if (stats.topReactions.isNotEmpty()) {
            val reacts = stats.topReactions.take(4).joinToString("  ") { "${it.first}×${it.second}" }
            sb.appendLine(if (isBangla) "• সেরা রিঅ্যাকশন: $reacts" else "• Top Reactions: $reacts")
        }
        return sb.toString().trim()
    }

    fun buildPlainTextTranscript(
        conversationTitle: String,
        messages: List<ChatMessage>,
        memberNames: Map<String, String>,
        isBangla: Boolean = false,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
            this.timeZone = timeZone
        }
        val sb = StringBuilder()
        sb.appendLine("FaizoWorld Chat Backup")
        sb.appendLine("Chat: $conversationTitle")
        sb.appendLine("Exported: ${dateFmt.format(Date())}")
        sb.appendLine("Messages: ${messages.size}")
        sb.appendLine("=".repeat(44))
        sb.appendLine()

        messages.forEach { msg ->
            val tsText = msg.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "--"
            val sender = memberNames[msg.senderId]?.takeIf { it.isNotBlank() }
                ?: msg.senderName.takeIf { it.isNotBlank() }
                ?: if (isBangla) "সদস্য" else "Member"
            val body = describeMessageBodyForBackup(msg)
            sb.appendLine("[$tsText] $sender: $body")
        }
        return sb.toString()
    }

    fun buildPdfBytes(
        stats: ChatWrappedStats,
        messages: List<ChatMessage>,
        memberNames: Map<String, String>,
        isBangla: Boolean = false,
    ): ByteArray {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f
        val contentWidth = pageWidth - margin * 2f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#1E1B4B")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#475569")
            textSize = 11f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#0F172A")
            textSize = 10.5f
        }
        val dividerPaint = Paint().apply {
            color = AndroidColor.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = margin + 12f

        canvas.drawText("FaizoWorld Chat Backup & Wrapped", margin, y, titlePaint)
        y += 20f
        canvas.drawText("Chat: ${stats.conversationTitle}", margin, y, subPaint)
        y += 16f
        canvas.drawText(
            "Total: ${stats.totalMessages} | Media: ${stats.mediaCount} | Voice: ${stats.voiceCount} | Peak: ${stats.peakHourLabel}",
            margin,
            y,
            subPaint,
        )
        y += 12f
        canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
        y += 18f

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - margin) {
                pdf.finishPage(page)
                pageNumber++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = margin + 10f
            }
        }

        fun drawWrappedLine(line: String, paint: Paint, lineHeight: Float) {
            var start = 0
            while (start < line.length) {
                val count = paint.breakText(line, start, line.length, true, contentWidth, null)
                    .coerceAtLeast(1)
                ensureSpace(lineHeight)
                canvas.drawText(line, start, start + count, margin, y, paint)
                y += lineHeight
                start += count
            }
        }

        val maxExportMessages = messages.takeLast(600)
        maxExportMessages.forEach { msg ->
            val tsText = msg.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "--"
            val sender = memberNames[msg.senderId]?.takeIf { it.isNotBlank() }
                ?: msg.senderName.takeIf { it.isNotBlank() }
                ?: if (isBangla) "সদস্য" else "Member"
            val line = "[$tsText] $sender: ${describeMessageBodyForBackup(msg)}"
            drawWrappedLine(line, bodyPaint, 14f)
            y += 2f
        }

        pdf.finishPage(page)
        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        pdf.close()
        return out.toByteArray()
    }

    private fun describeMessageBodyForBackup(msg: ChatMessage): String {
        val base = when (msg.resolvedType()) {
            MessageType.IMAGE -> if (msg.text.isNotBlank()) "[Photo] ${msg.text}" else "[Photo]"
            MessageType.VIDEO -> if (msg.text.isNotBlank()) "[Video] ${msg.text}" else "[Video]"
            MessageType.VOICE -> "[Voice Note ${msg.mediaDurationSec ?: 0L}s]"
            MessageType.FILE -> "[File: ${msg.fileName ?: "Document"}]"
            MessageType.POLL -> "[Poll: ${msg.text}] (${msg.pollOptions.joinToString(" / ")})"
            MessageType.GAME -> "[Game: ${msg.text}]"
            MessageType.COUNTDOWN -> "[Countdown: ${msg.text}]"
            MessageType.CALL_LOG -> msg.text.ifBlank { "[Call]" }
            MessageType.TEMP_NOTE -> "[Temp Note] ${msg.text}"
            MessageType.TEXT -> msg.text
        }
        return base.replace("\r", " ").replace("\n", " ")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatWrappedDialog(
    conversationTitle: String,
    messages: List<ChatMessage>,
    memberNames: Map<String, String>,
    onNotify: (String) -> Unit,
    onError: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val strings = rememberAppStrings()
    val scope = rememberCoroutineScope()
    var isExporting by remember { mutableStateOf(false) }

    val stats = remember(messages, conversationTitle, memberNames, strings.isBangla) {
        ChatAnalyticsCalculator.compute(
            messages = messages,
            conversationTitle = conversationTitle,
            memberNames = memberNames,
            isBangla = strings.isBangla,
        )
    }

    val safePrefix = remember(conversationTitle) {
        conversationTitle.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "chat" }
    }

    AlertDialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = strings.chatWrappedTitle,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
                    .testTag("chat_wrapped_dialog"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF312E81),
                                    Color(0xFF4F46E5),
                                    Color(0xFF0EA5E9),
                                )
                            )
                        )
                        .padding(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = conversationTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!stats.firstMessageDateLabel.isNullOrBlank()) {
                            Text(
                                text = "${strings.chatWrappedSincePrefix} ${stats.firstMessageDateLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WrappedStatTile(
                                label = strings.chatWrappedTotalMsgs,
                                value = stats.totalMessages.toString(),
                                modifier = Modifier.weight(1f),
                            )
                            WrappedStatTile(
                                label = strings.chatWrappedMediaMsgs,
                                value = stats.mediaCount.toString(),
                                modifier = Modifier.weight(1f),
                            )
                            WrappedStatTile(
                                label = strings.chatWrappedVoiceMsgs,
                                value = stats.voiceCount.toString(),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Text(
                            text = "⏰ ${strings.chatWrappedPeakHour}: ${stats.peakHourLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                if (stats.senderLeaderboard.isNotEmpty()) {
                    val maxCount = stats.senderLeaderboard.first().second.coerceAtLeast(1)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        stats.senderLeaderboard.forEach { (sender, count) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = sender,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = count.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (count.toFloat() / maxCount.toFloat()).coerceIn(0.08f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                            )
                        }
                    }
                }

                if (stats.topReactions.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.chatWrappedTopEmojis,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            stats.topReactions.forEach { (emoji, cnt) ->
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(50),
                                ) {
                                    Text(
                                        text = "$emoji ×$cnt",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            if (isExporting) return@Button
                            isExporting = true
                            scope.launch {
                                val res = runCatching {
                                    val pdfBytes = withContext(Dispatchers.Default) {
                                        ChatBackupExporter.buildPdfBytes(
                                            stats = stats,
                                            messages = messages,
                                            memberNames = memberNames,
                                            isBangla = strings.isBangla,
                                        )
                                    }
                                    MediaDeviceSaver.saveRawBytesToDevice(
                                        context = context,
                                        bytes = pdfBytes,
                                        mimeType = "application/pdf",
                                        fileName = "faizo_${safePrefix}_backup.pdf",
                                    ).getOrThrow()
                                }
                                isExporting = false
                                res.onSuccess { outcome ->
                                    when (outcome) {
                                        is DeviceSaveOutcome.SavedToMediaStore -> onNotify(strings.chatWrappedSavedNotice)
                                        is DeviceSaveOutcome.ExportViaChooser -> {
                                            MediaDeviceSaver.launchShareIntent(
                                                context = context,
                                                shareUri = outcome.shareUri,
                                                mimeType = outcome.mimeType,
                                                title = strings.chatWrappedExportPdfBtn,
                                            )
                                        }
                                    }
                                }.onFailure {
                                    onError(strings.saveFailedError)
                                }
                            }
                        },
                        enabled = !isExporting,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("export_pdf_backup_button"),
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.chatWrappedExportPdfBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = {
                            if (isExporting) return@OutlinedButton
                            isExporting = true
                            scope.launch {
                                val res = runCatching {
                                    val txtBytes = withContext(Dispatchers.Default) {
                                        ChatBackupExporter.buildPlainTextTranscript(
                                            conversationTitle = conversationTitle,
                                            messages = messages,
                                            memberNames = memberNames,
                                            isBangla = strings.isBangla,
                                        ).toByteArray(Charsets.UTF_8)
                                    }
                                    MediaDeviceSaver.saveRawBytesToDevice(
                                        context = context,
                                        bytes = txtBytes,
                                        mimeType = "text/plain",
                                        fileName = "faizo_${safePrefix}_transcript.txt",
                                    ).getOrThrow()
                                }
                                isExporting = false
                                res.onSuccess { outcome ->
                                    when (outcome) {
                                        is DeviceSaveOutcome.SavedToMediaStore -> onNotify(strings.chatWrappedSavedNotice)
                                        is DeviceSaveOutcome.ExportViaChooser -> {
                                            MediaDeviceSaver.launchShareIntent(
                                                context = context,
                                                shareUri = outcome.shareUri,
                                                mimeType = outcome.mimeType,
                                                title = strings.chatWrappedExportTxtBtn,
                                            )
                                        }
                                    }
                                }.onFailure {
                                    onError(strings.saveFailedError)
                                }
                            }
                        },
                        enabled = !isExporting,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("export_txt_backup_button"),
                    ) {
                        Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.chatWrappedExportTxtBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                OutlinedButton(
                    onClick = {
                        val summary = ChatBackupExporter.buildShareSummaryText(stats, strings.isBangla)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, summary)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(shareIntent, strings.chatWrappedShareBtn))
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("share_wrapped_summary_button"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.chatWrappedShareBtn)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !isExporting) {
                Text(strings.okLabel)
            }
        },
    )
}

@Composable
private fun WrappedStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color.White.copy(alpha = 0.16f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
