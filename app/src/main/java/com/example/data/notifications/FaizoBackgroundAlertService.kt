package com.example.data.notifications

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.firebase.ThemePreferencesRepository
import com.example.data.model.AppLanguage
import com.example.data.model.Conversation
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val BG_ALERT_TAG = "FaizoBgAlertService"
private const val BG_ALERT_NOTIF_ID = 44011

/**
 * Free, zero-server real-time background alert listener using Android's `remoteMessaging`
 * foreground service type so incoming messages & calls pop up even while the app is minimized
 * or the screen is off, without requiring a paid Firebase Blaze plan.
 */
class FaizoBackgroundAlertService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var convListener: ListenerRegistration? = null
    private var userListener: ListenerRegistration? = null
    private var activeUid: String? = null
    @Volatile
    private var blockedUids: Set<String> = emptySet()
    @Volatile
    private var isBangla: Boolean = false
    private var lastNotifiedCallId: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForegroundAndSelf()
            return START_NOT_STICKY
        }

        val requestedBangla = intent?.getBooleanExtra(EXTRA_IS_BANGLA, isBangla) ?: isBangla
        isBangla = requestedBangla

        FaizoNotificationHelper.ensureChannels(applicationContext)
        val openIntent = Intent(this, MainActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            BG_ALERT_NOTIF_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (isBangla) "FaizoWorld লাইভ অ্যালার্ট চালু" else "FaizoWorld Live Alerts Active"
        val body = if (isBangla) {
            "নতুন মেসেজ ও কলের সাথে সাথে পপ-আপ নোটিফিকেশন পাবেন"
        } else {
            "Ready for instant pop-up message & call alerts"
        }

        val ongoingNotification = NotificationCompat.Builder(this, FaizoNotificationHelper.CHANNEL_BACKGROUND_LISTENER)
            .setSmallIcon(R.drawable.ic_notification_faizo)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .build()

        val startedForeground = runCatching {
            val fgsType = resolveServiceType(Build.VERSION.SDK_INT)
            ServiceCompat.startForeground(this, BG_ALERT_NOTIF_ID, ongoingNotification, fgsType)
            true
        }.getOrElse { err ->
            Log.w(BG_ALERT_TAG, "Unable to enter remoteMessaging foreground service", err)
            false
        }
        if (!startedForeground) {
            stopForegroundAndSelf()
            return START_NOT_STICKY
        }

        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull().orEmpty()
        if (uid.isBlank()) {
            stopForegroundAndSelf()
            return START_NOT_STICKY
        }

        isRunning = true
        serviceScope.launch {
            val langBangla = runCatching {
                ThemePreferencesRepository(applicationContext).appLanguage.first() == AppLanguage.BANGLA
            }.getOrDefault(isBangla)
            isBangla = langBangla
            val enabled = runCatching {
                ThemePreferencesRepository(applicationContext).instantBackgroundAlertsEnabled.first()
            }.getOrDefault(true)
            if (!enabled) {
                Handler(Looper.getMainLooper()).post {
                    stopForegroundAndSelf()
                }
            }
        }

        attachListenersIfNeeded(uid)
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (FaizoNotificationHelper.hasNotificationPermission(applicationContext) &&
            !Firebase.auth.currentUser?.uid.isNullOrBlank()
        ) {
            FaizoBackgroundSyncJobService.schedule(applicationContext)
        }
    }

    private fun attachListenersIfNeeded(uid: String) {
        if (activeUid == uid && convListener != null) return
        detachListeners()
        activeUid = uid

        val db = runCatching {
            FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
        }.getOrNull() ?: return

        userListener = db.collection("users").document(uid)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null || !snap.exists()) return@addSnapshotListener
                val profile = runCatching { snap.toObject(UserProfile::class.java) }.getOrNull()
                if (profile != null) {
                    blockedUids = profile.blockedUids.toSet()
                }
            }

        convListener = db.collection("conversations")
            .whereArrayContains("memberUids", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val conversations = snapshot.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }.getOrNull()
                }
                processConversationUpdates(uid, conversations)
            }
    }

    private fun processConversationUpdates(uid: String, conversations: List<Conversation>) {
        val batchSeed = mutableMapOf<String, Long>()
        var activeRingingCall: Conversation? = null

        conversations.forEach { conv ->
            val msgTime = conv.lastMessageAt?.toDate()?.time ?: 0L
            if (msgTime > 0L) {
                val previousSeen = FaizoNotificationHelper.getLastNotifiedTimestamp(applicationContext, uid, conv.id)
                if (previousSeen == 0L) {
                    batchSeed[conv.id] = msgTime
                } else if (msgTime > previousSeen) {
                    FaizoNotificationHelper.recordNotifiedTimestamp(applicationContext, uid, conv.id, msgTime)
                    val senderId = conv.lastMessageSenderId
                    val isBlocked = senderId in blockedUids ||
                        (!conv.isGroup() && conv.directPartnerUid(uid) in blockedUids)
                    val shouldNotify = senderId.isNotBlank() &&
                        senderId != uid &&
                        !isBlocked &&
                        !conv.isMutedBy(uid) &&
                        !conv.isClearedLatestMessage(uid) &&
                        conv.lastMessageText.isNotBlank() &&
                        !conv.isCallLogPreview() &&
                        !FaizoNotificationHelper.shouldSkipForegroundNotification(conv.id)

                    if (shouldNotify) {
                        val senderFirst = conv.memberNames[senderId]?.trim()?.substringBefore(" ").orEmpty()
                        val preview = if (conv.isGroup() && senderFirst.isNotBlank()) {
                            "$senderFirst: ${conv.lastMessageText}"
                        } else {
                            conv.lastMessageText
                        }
                        val silentMode = FaizoNotificationHelper.quietFocusActive || FaizoNotificationHelper.inActiveCall
                        FaizoNotificationHelper.showMessageNotification(
                            context = applicationContext,
                            conversationId = conv.id,
                            title = conv.displayTitle(uid, isBangla),
                            previewText = preview,
                            isBangla = isBangla,
                            inAppForeground = silentMode,
                            messageTimestampMillis = msgTime,
                            dedupKey = "msg_${conv.id}_$msgTime",
                        )
                    }
                }
            }

            if (activeRingingCall == null &&
                conv.hasIncomingCallFor(uid) &&
                conv.activeCallCallerId !in blockedUids &&
                !conv.isMutedBy(uid)
            ) {
                activeRingingCall = conv
            }
        }

        if (batchSeed.isNotEmpty()) {
            FaizoNotificationHelper.recordNotifiedTimestampsBatch(applicationContext, uid, batchSeed)
        }

        val incoming = activeRingingCall
        val callId = incoming?.activeCallId
        if (incoming != null && !callId.isNullOrBlank()) {
            if (!FaizoNotificationHelper.isAppInForeground && callId != lastNotifiedCallId) {
                lastNotifiedCallId = callId
                FaizoNotificationHelper.showIncomingCallNotification(
                    context = applicationContext,
                    conversationId = incoming.id,
                    callId = callId,
                    callerName = incoming.activeCallCallerName.orEmpty().ifBlank { incoming.displayTitle(uid, isBangla) },
                    isVideo = incoming.hasIncomingVideoCall(),
                    isBangla = isBangla,
                )
            }
        } else {
            lastNotifiedCallId?.let { prev ->
                FaizoNotificationHelper.cancelCallNotification(applicationContext, prev)
            }
            lastNotifiedCallId = null
        }
    }

    private fun detachListeners() {
        convListener?.remove()
        convListener = null
        userListener?.remove()
        userListener = null
        activeUid = null
    }

    private fun stopForegroundAndSelf() {
        isRunning = false
        detachListeners()
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        runCatching { stopSelf() }
    }

    override fun onDestroy() {
        isRunning = false
        detachListeners()
        serviceScope.cancel()
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        super.onDestroy()
    }

    companion object {
        private const val ACTION_START = "com.example.action.BG_ALERT_START"
        private const val ACTION_STOP = "com.example.action.BG_ALERT_STOP"
        private const val EXTRA_IS_BANGLA = "extra_bg_is_bangla"

        @Volatile
        private var isRunning: Boolean = false

        internal fun resolveServiceType(sdkInt: Int): Int {
            return if (sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
            } else {
                0
            }
        }

        fun start(context: Context, isBangla: Boolean) {
            val appCtx = context.applicationContext
            if (!FaizoNotificationHelper.hasNotificationPermission(appCtx)) return
            val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
            if (uid.isNullOrBlank()) return

            val intent = Intent(appCtx, FaizoBackgroundAlertService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_IS_BANGLA, isBangla)
            }
            runCatching {
                isRunning = true
                ContextCompat.startForegroundService(appCtx, intent)
            }.onFailure { err ->
                isRunning = false
                Log.w(BG_ALERT_TAG, "Deferred start of background alert service", err)
            }
        }

        fun stop(context: Context) {
            isRunning = false
            val appCtx = context.applicationContext
            runCatching {
                appCtx.stopService(Intent(appCtx, FaizoBackgroundAlertService::class.java))
            }
        }
    }
}
