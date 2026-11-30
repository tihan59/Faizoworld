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
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object FaizoNotificationHelper {
    const val LEGACY_CHANNEL_MESSAGES = "faizo_messages"
    const val LEGACY_CHANNEL_MESSAGES_V2 = "faizo_messages_v2"
    const val CHANNEL_MESSAGES = "faizo_messages_v3"
    const val CHANNEL_MESSAGES_INAPP_SILENT = "faizo_messages_inapp"
    const val CHANNEL_CALLS = "faizo_calls"
    const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
    const val EXTRA_CALL_ID = "extra_call_id"
    const val EXTRA_CALL_ACTION = "extra_call_action"

    private const val MESSAGE_TONE_DEBOUNCE_MS = 700L
    @Volatile
    private var lastTonePlayedAtMs: Long = 0L
    @Volatile
    private var activeMessageRingtone: Ringtone? = null

    internal fun resolveNotificationSoundUri(context: Context): Uri {
        val actual = runCatching {
            RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_NOTIFICATION)
        }.getOrNull()
        if (actual != null && actual != Uri.EMPTY) return actual

        val defaultUri = runCatching {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }.getOrNull()
        if (defaultUri != null && defaultUri != Uri.EMPTY) return defaultUri

        return Settings.System.DEFAULT_NOTIFICATION_URI
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_MESSAGES) }
        runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_MESSAGES_V2) }

        val defaultSoundUri = resolveNotificationSoundUri(context)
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
            setSound(defaultSoundUri, msgAudioAttributes)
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

        val callChannel = NotificationChannel(
            CHANNEL_CALLS,
            "Incoming Voice & Video Calls",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Real-time incoming voice and video call alerts"
            enableVibration(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannel(msgChannel)
        manager.createNotificationChannel(inAppSilentChannel)
        manager.createNotificationChannel(callChannel)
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

        val playedRingtone = runCatching {
            val soundUri = resolveNotificationSoundUri(appCtx)
            val ringtone = RingtoneManager.getRingtone(appCtx, soundUri) ?: return@runCatching false
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            runCatching { activeMessageRingtone?.stop() }
            activeMessageRingtone = ringtone
            ringtone.play()
            true
        }.getOrDefault(false)

        if (!playedRingtone) {
            runCatching {
                val generator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
                generator.startTone(ToneGenerator.TONE_PROP_BEEP, 130)
                Handler(Looper.getMainLooper()).postDelayed(
                    { runCatching { generator.release() } },
                    250L,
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
        val defaultSoundUri = resolveNotificationSoundUri(context)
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
            builder.setDefaults(NotificationCompat.DEFAULT_ALL)
            builder.setSound(defaultSoundUri)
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
