package com.example.data.notifications

import android.util.Log
import com.example.data.firebase.ThemePreferencesRepository
import com.example.data.media.IncomingRingtoneCoordinator
import com.example.data.model.AppLanguage
import com.example.data.repository.FaizoRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

private const val FCM_TAG = "FaizoMessagingService"

/**
 * Firebase Cloud Messaging client service ready for background/terminated notifications.
 * Syncs registration tokens into owner-only `/users/{uid}/devices/fcm_primary` and renders
 * incoming data/notification payloads via FaizoNotificationHelper.
 */
class FaizoMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (token.isBlank()) return
        val currentUser = Firebase.auth.currentUser ?: return
        if (currentUser.uid.isBlank()) return
        serviceScope.launch {
            runCatching {
                FaizoRepository(applicationContext).upsertDeviceToken(token)
            }.onFailure { err ->
                Log.w(FCM_TAG, "Failed to sync refreshed FCM token", err)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        FaizoNotificationHelper.ensureChannels(applicationContext)

        val data = message.data
        val type = data["type"].orEmpty()
        val convId = data["conversationId"]
            ?.takeIf { it.isNotBlank() }
            ?: ""
        if (type == "call_ended") {
            val callId = data["callId"] ?: convId
            IncomingRingtoneCoordinator.stopActiveRingtone()
            if (callId.isNotBlank()) {
                FaizoNotificationHelper.cancelCallNotification(applicationContext, callId)
            }
            return
        }
        if (convId.isBlank()) return
        if (data["messageType"] == "call_log") return

        val title = data["title"] ?: message.notification?.title ?: "FaizoWorld"
        val body = data["body"] ?: message.notification?.body.orEmpty()
        val isBangla = runCatching {
            runBlocking {
                withTimeoutOrNull(800L) {
                    ThemePreferencesRepository(applicationContext).appLanguage.first() == AppLanguage.BANGLA
                } ?: false
            }
        }.getOrDefault(false)

        if (type == "incoming_call") {
            val callId = data["callId"] ?: convId
            val isVideo = data["callType"] == "video"
            if (FaizoNotificationHelper.shouldSkipForegroundNotification(convId)) return
            FaizoNotificationHelper.showIncomingCallNotification(
                context = applicationContext,
                conversationId = convId,
                callId = callId,
                callerName = title,
                isVideo = isVideo,
                isBangla = isBangla,
            )
        } else {
            if (FaizoNotificationHelper.shouldSkipForegroundNotification(convId)) return
            val timestampMillis = data["timestampMillis"]?.toLongOrNull()
                ?: message.sentTime.takeIf { it > 0L }
                ?: 0L
            val silentMode = FaizoNotificationHelper.quietFocusActive || FaizoNotificationHelper.inActiveCall
            FaizoNotificationHelper.showMessageNotification(
                context = applicationContext,
                conversationId = convId,
                title = title,
                previewText = body,
                isBangla = isBangla,
                inAppForeground = silentMode,
                messageTimestampMillis = timestampMillis,
                dedupKey = timestampMillis.takeIf { it > 0L }?.let { "msg_${convId}_$it" },
            )
            if (FaizoNotificationHelper.isAppInForeground &&
                !silentMode &&
                !FaizoNotificationHelper.isMessageChannelAudible(applicationContext)
            ) {
                FaizoNotificationHelper.playIncomingMessageTone(applicationContext)
            }
        }
    }
}
