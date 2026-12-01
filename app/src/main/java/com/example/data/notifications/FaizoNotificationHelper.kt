package com.example.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object FaizoNotificationHelper {
    const val LEGACY_CHANNEL_MESSAGES = "faizo_messages"
    const val LEGACY_CHANNEL_MESSAGES_V2 = "faizo_messages_v2"
    const val LEGACY_CHANNEL_MESSAGES_V3 = "faizo_messages_v3"
    const val LEGACY_CHANNEL_CALLS = "faizo_calls"
    const val CHANNEL_MESSAGES = "faizo_messages_v4"
    const val CHANNEL_MESSAGES_INAPP_SILENT = "faizo_messages_inapp"
    const val CHANNEL_CALLS = "faizo_calls_v2"
    const val CHANNEL_CALL_ONGOING = "faizo_calls_ongoing"
    const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
    const val EXTRA_CALL_ID = "extra_call_id"
    const val EXTRA_CALL_ACTION = "extra_call_action"

    private const val MESSAGE_TONE_DEBOUNCE_MS = 650L
    @Volatile
    private var lastTonePlayedAtMs: Long = 0L
    @Volatile
    private var activeMessageRingtone: Ringtone? = null
    @Volatile
    private var activeMessagePlayer: MediaPlayer? = null

    internal fun bundledMessageChimeUri(context: Context): Uri =
        Uri.parse("android.resource://${context.packageName}/${R.raw.faizo_message_chime}")

    internal fun bundledCallRingUri(context: Context): Uri =
        Uri.parse("android.resource://${context.packageName}/${R.raw.faizo_call_ring}")

    internal fun resolveNotificationSoundUri(context: Context): Uri {
        val actual = runCatching {
            RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_NOTIFICATION)
        }.getOrNull()
        val actualStr = actual?.toString().orEmpty()
        if (actual != null && actual != Uri.EMPTY && !actualStr.contains("silent", ignoreCase = true)) {
            return actual
        }
        return bundledMessageChimeUri(context)
    }

    internal fun resolveCallRingtoneUri(context: Context): Uri {
        val actual = runCatching {
            RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE)
        }.getOrNull()
        val actualStr = actual?.toString().orEmpty()
        if (actual != null && actual != Uri.EMPTY && !actualStr.contains("silent", ignoreCase = true)) {
            return actual
        }
        return bundledCallRingUri(context)
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_MESSAGES) }
        runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_MESSAGES_V2) }
        runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_MESSAGES_V3) }
        runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_CALLS) }

        val msgSoundUri = bundledMessageChimeUri(context)
        val msgAudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val msgChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "Messages",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Real-time FaizoWorld chat messages"
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 180L, 80L, 180L)
            enableLights(true)
            setSound(msgSoundUri, msgAudioAttributes)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
        }

        val inAppSilentChannel = NotificationChannel(
            CHANNEL_MESSAGES_INAPP_SILENT,
            "In-App Message Banners",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Visual message banners while FaizoWorld is open"
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 120L)
            setSound(null, null)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
        }

        val callSoundUri = resolveCallRingtoneUri(context)
        val callAudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val callChannel = NotificationChannel(
            CHANNEL_CALLS,
            "Incoming Voice & Video Calls",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Real-time incoming voice and video call alerts"
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 450L, 250L, 450L)
            setSound(callSoundUri, callAudioAttributes)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        val ongoingCallChannel = NotificationChannel(
            CHANNEL_CALL_ONGOING,
            "Ongoing Calls",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Active voice and video call status indicator"
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannel(msgChannel)
        manager.createNotificationChannel(inAppSilentChannel)
        manager.createNotificationChannel(callChannel)
        manager.createNotificationChannel(ongoingCallChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun isMessageChannelAudible(context: Context): Boolean {
        if (!hasNotificationPermission(context)) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return true
        val channel = manager.getNotificationChannel(CHANNEL_MESSAGES) ?: return true
        return channel.importance >= NotificationManager.IMPORTANCE_DEFAULT && channel.sound != null
    }

    fun canPlaySoundNow(context: Context): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager != null && audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val filter = nm?.currentInterruptionFilter
            if (filter == NotificationManager.INTERRUPTION_FILTER_NONE ||
                filter == NotificationManager.INTERRUPTION_FILTER_ALARMS
            ) {
                return false
            }
        }
        return true
    }

    fun playIncomingMessageTone(context: Context, forceBypassDebounce: Boolean = false) {
        val appCtx = context.applicationContext
        if (!canPlaySoundNow(appCtx)) return
        val now = SystemClock.elapsedRealtime()
        if (!forceBypassDebounce && (now - lastTonePlayedAtMs) < MESSAGE_TONE_DEBOUNCE_MS) {
            return
        }
        lastTonePlayedAtMs = now

        val msgAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        // Prefer our crisp bundled chime via MediaPlayer so it always plays audibly on all devices & emulators
        val playedBundled = runCatching {
            val prev = activeMessagePlayer
            activeMessagePlayer = null
            runCatching { prev?.stop() }
            runCatching { prev?.release() }

            val player = MediaPlayer().apply {
                setAudioAttributes(msgAttrs)
                setDataSource(appCtx, bundledMessageChimeUri(appCtx))
                setOnCompletionListener { mp ->
                    if (activeMessagePlayer === mp) activeMessagePlayer = null
                    runCatching { mp.release() }
                }
                setOnErrorListener { mp, _, _ ->
                    if (activeMessagePlayer === mp) activeMessagePlayer = null
                    runCatching { mp.release() }
                    true
                }
                prepare()
                start()
            }
            activeMessagePlayer = player
            true
        }.getOrDefault(false)

        if (playedBundled) return

        val playedRingtone = runCatching {
            val soundUri = resolveNotificationSoundUri(appCtx)
            val ringtone = RingtoneManager.getRingtone(appCtx, soundUri) ?: return@runCatching false
            ringtone.audioAttributes = msgAttrs
            runCatching { activeMessageRingtone?.stop() }
            activeMessageRingtone = ringtone
            ringtone.play()
            true
        }.getOrDefault(false)

        if (!playedRingtone) {
            runCatching {
                val generator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
                generator.startTone(ToneGenerator.TONE_PROP_BEEP, 180)
                Handler(Looper.getMainLooper()).postDelayed(
                    { runCatching { generator.release() } },
                    300L,
                )
            }
        }
    }

    fun showMessageNotification(
        context: Context,
        conversationId: String,
        title: String,
        previewText: String,
        isBangla: Boolean = false,
        inAppForeground: Boolean = false,
        messageTimestampMillis: Long = 0L,
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val eventMillis = if (messageTimestampMillis > 0L) messageTimestampMillis else System.currentTimeMillis()
        val notificationId = ("msg_${conversationId}_$eventMillis").hashCode()

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CONVERSATION_ID, conversationId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            conversationId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val fallbackText = if (isBangla) "নতুন মেসেজ" else "New message"
        val resolvedTitle = title.ifBlank { "FaizoWorld" }
        val resolvedBody = previewText.ifBlank { fallbackText }
        val messageSoundUri = bundledMessageChimeUri(context)
        val channelId = if (inAppForeground) CHANNEL_MESSAGES_INAPP_SILENT else CHANNEL_MESSAGES

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_faizo)
            .setContentTitle(resolvedTitle)
            .setContentText(resolvedBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(resolvedBody))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setWhen(eventMillis)
            .setShowWhen(true)
            .setGroup("faizo_msg_$conversationId")
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_ALL)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (inAppForeground) {
            builder.setSilent(true)
        } else {
            builder.setDefaults(NotificationCompat.DEFAULT_LIGHTS or NotificationCompat.DEFAULT_VIBRATE)
            builder.setSound(messageSoundUri, AudioManager.STREAM_NOTIFICATION)
            builder.setVibrate(longArrayOf(0L, 180L, 80L, 180L))
        }

        try {
            NotificationManagerCompat.from(context)
                .notify(notificationId, builder.build())
        } catch (_: SecurityException) {
        }
    }

    fun cancelConversationNotifications(context: Context, conversationId: String) {
        if (conversationId.isBlank()) return
        try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val compat = NotificationManagerCompat.from(context)
            val targetGroup = "faizo_msg_$conversationId"
            manager.activeNotifications.forEach { sbn ->
                if (sbn.notification.group == targetGroup) {
                    compat.cancel(sbn.tag, sbn.id)
                }
            }
            compat.cancel(conversationId.hashCode())
        } catch (_: Exception) {
        }
    }

    fun showIncomingCallNotification(
        context: Context,
        conversationId: String,
        callId: String,
        callerName: String,
        isVideo: Boolean = false,
        isBangla: Boolean = false,
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val baseRequestCode = ("call_$callId").hashCode()

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CONVERSATION_ID, conversationId)
            putExtra(EXTRA_CALL_ID, callId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            baseRequestCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val acceptIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CONVERSATION_ID, conversationId)
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALL_ACTION, CallNotificationActionReceiver.ACTION_ACCEPT_CALL)
        }
        val acceptPendingIntent = PendingIntent.getActivity(
            context,
            baseRequestCode + 1,
            acceptIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val declineIntent = Intent(context, CallNotificationActionReceiver::class.java).apply {
            action = CallNotificationActionReceiver.ACTION_DECLINE_CALL
            putExtra(EXTRA_CONVERSATION_ID, conversationId)
            putExtra(EXTRA_CALL_ID, callId)
        }
        val declinePendingIntent = PendingIntent.getBroadcast(
            context,
            baseRequestCode + 2,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val resolvedCallerName = callerName.ifBlank { if (isBangla) "FaizoWorld কল" else "FaizoWorld Call" }
        val callBody = when {
            isVideo && isBangla -> "ইনকামিং FaizoWorld ভিডিও কল"
            isVideo -> "Incoming FaizoWorld video call"
            isBangla -> "ইনকামিং FaizoWorld ভয়েস কল"
            else -> "Incoming FaizoWorld voice call"
        }

        val callerPerson = Person.Builder()
            .setName(resolvedCallerName)
            .setImportant(true)
            .build()

        val builder = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_notification_faizo)
            .setContentTitle(resolvedCallerName)
            .setContentText(callBody)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setFullScreenIntent(pendingIntent, true)

        val callStyle = NotificationCompat.CallStyle.forIncomingCall(
            callerPerson,
            declinePendingIntent,
            acceptPendingIntent,
        ).setIsVideo(isVideo)
        builder.setStyle(callStyle)

        try {
            NotificationManagerCompat.from(context)
                .notify(baseRequestCode, builder.build())
        } catch (_: SecurityException) {
        }
    }

    fun cancelCallNotification(context: Context, callId: String) {
        try {
            NotificationManagerCompat.from(context).cancel(("call_$callId").hashCode())
        } catch (_: Exception) {
        }
    }
}
