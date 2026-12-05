package com.example.ui.components

import android.media.MediaPlayer
import android.util.Base64
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.media.VoiceEffect
import com.example.data.media.VoiceEffectsProcessor
import com.example.ui.theme.rememberAppStrings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceChangerStudioDialog(
    rawPcm: ShortArray,
    baseDurationSec: Long,
    onDismiss: () -> Unit,
    onSendVoice: (base64Audio: String, durationSec: Long) -> Unit,
) {
    val context = LocalContext.current
    val strings = rememberAppStrings()
    val scope = rememberCoroutineScope()

    var selectedEffect by remember { mutableStateOf(VoiceEffect.NORMAL) }
    var isPreviewPlaying by remember { mutableStateOf(false) }
    var isEncoding by remember { mutableStateOf(false) }
    var encodeErrorMessage by remember { mutableStateOf<String?>(null) }
    var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var previewTempFile by remember { mutableStateOf<File?>(null) }
    var previewJob by remember { mutableStateOf<Job?>(null) }

    val releasePreviewAudio: () -> Unit = {
        runCatching { activePlayer?.stop() }
        runCatching { activePlayer?.release() }
        activePlayer = null
        runCatching { previewTempFile?.delete() }
        previewTempFile = null
        isPreviewPlaying = false
    }

    val stopPreview: () -> Unit = {
        previewJob?.cancel()
        previewJob = null
        releasePreviewAudio()
    }

    DisposableEffect(Unit) {
        onDispose {
            stopPreview()
        }
    }

    val labelForEffect: (VoiceEffect) -> String = { fx ->
        when (fx) {
            VoiceEffect.NORMAL -> strings.voiceEffectNormal
            VoiceEffect.ROBOT -> strings.voiceEffectRobot
            VoiceEffect.CHIPMUNK -> strings.voiceEffectChipmunk
            VoiceEffect.DEEP -> strings.voiceEffectDeep
            VoiceEffect.ECHO -> strings.voiceEffectEcho
        }
    }

    val estimatedDurationSec = remember(selectedEffect, rawPcm.size, baseDurationSec) {
        val processedLen = when (selectedEffect) {
            VoiceEffect.CHIPMUNK -> (rawPcm.size / 1.42).toLong()
            VoiceEffect.DEEP -> (rawPcm.size / 0.76).toLong()
            VoiceEffect.ECHO -> rawPcm.size.toLong() + (VoiceEffectsProcessor.SAMPLE_RATE_16K * 0.19).toLong()
            else -> rawPcm.size.toLong()
        }
        maxOf(1L, processedLen / VoiceEffectsProcessor.SAMPLE_RATE_16K.toLong())
    }

    AlertDialog(
        onDismissRequest = {
            if (!isEncoding) {
                stopPreview()
                onDismiss()
            }
        },
        icon = {
            Icon(
                imageVector = Icons.Rounded.AutoFixHigh,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = strings.voiceStudioTitle,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.testTag("voice_changer_studio_dialog"),
            ) {
                Text(
                    text = strings.voiceStudioSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    VoiceEffect.entries.forEach { fx ->
                        FilterChip(
                            selected = selectedEffect == fx,
                            onClick = {
                                if (!isEncoding) {
                                    encodeErrorMessage = null
                                    stopPreview()
                                    selectedEffect = fx
                                }
                            },
                            label = { Text("${fx.emoji} ${labelForEffect(fx)}") },
                            modifier = Modifier.testTag("voice_effect_chip_${fx.key}"),
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedEffect.emoji} ${labelForEffect(selectedEffect)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = formatDuration(estimatedDurationSec),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                if (isPreviewPlaying || previewJob?.isActive == true) {
                                    stopPreview()
                                } else {
                                    encodeErrorMessage = null
                                    stopPreview()
                                    val effectToPreview = selectedEffect
                                    previewJob = scope.launch {
                                        try {
                                            val wavBytes = withContext(Dispatchers.Default) {
                                                val processed = VoiceEffectsProcessor.applyEffect(rawPcm, effectToPreview)
                                                VoiceEffectsProcessor.buildWavBytes(processed)
                                            }
                                            val file = withContext(Dispatchers.IO) {
                                                File(context.cacheDir, "fx_preview_${System.currentTimeMillis()}.wav").apply {
                                                    writeBytes(wavBytes)
                                                }
                                            }
                                            previewTempFile = file
                                            val mp = MediaPlayer().apply {
                                                setDataSource(file.absolutePath)
                                                setOnCompletionListener { releasePreviewAudio() }
                                                setOnErrorListener { _, _, _ ->
                                                    releasePreviewAudio()
                                                    true
                                                }
                                                prepare()
                                                start()
                                            }
                                            activePlayer = mp
                                            isPreviewPlaying = true
                                        } catch (ce: CancellationException) {
                                            releasePreviewAudio()
                                            throw ce
                                        } catch (_: Throwable) {
                                            releasePreviewAudio()
                                        }
                                    }
                                }
                            },
                            enabled = !isEncoding,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("voice_preview_toggle_button"),
                        ) {
                            Icon(
                                imageVector = if (isPreviewPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (isPreviewPlaying) strings.voicePreviewStop else strings.voicePreviewPlay)
                        }
                    }
                }

                val errorMsg = encodeErrorMessage
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                if (isEncoding) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = strings.voiceProcessingLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isEncoding) return@Button
                    encodeErrorMessage = null
                    stopPreview()
                    isEncoding = true
                    val effectToSend = selectedEffect
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.Default) {
                                val processed = VoiceEffectsProcessor.applyEffect(rawPcm, effectToSend)
                                val encoded = VoiceEffectsProcessor.encodeM4aOrCompactWav(context, processed)
                                val b64 = Base64.encodeToString(encoded, Base64.NO_WRAP)
                                if (b64.length > 540_000) {
                                    null
                                } else {
                                    val finalSec = maxOf(
                                        1L,
                                        processed.size.toLong() / VoiceEffectsProcessor.SAMPLE_RATE_16K.toLong(),
                                    )
                                    b64 to finalSec
                                }
                            }
                            if (result != null) {
                                onSendVoice(result.first, result.second)
                            } else {
                                encodeErrorMessage = strings.voiceTooShortError
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Throwable) {
                            encodeErrorMessage = strings.voiceTooShortError
                        } finally {
                            isEncoding = false
                        }
                    }
                },
                enabled = !isEncoding,
                modifier = Modifier.testTag("voice_studio_send_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.sendVoice)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    stopPreview()
                    onDismiss()
                },
                enabled = !isEncoding,
            ) {
                Text(strings.cancel)
            }
        },
    )
}
