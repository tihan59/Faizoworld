package com.example.data.media

import android.Manifest
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.notifications.CallNotificationActionReceiver
import com.example.data.notifications.FaizoNotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val CALL_FGS_TAG = "FaizoCallFgs"
private const val ONGOING_CALL_NOTIFICATION_ID = 44010

class FaizoCallForegroundService : Service() {

    private var activeCallId: String? = null
    private var connectedSinceMillis: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForegroundAndSelf()
            return START_NOT_STICKY
        }

        val conversationId = intent?.getStringExtra(EXTRA_CONVERSATION_ID).orEmpty()
        val callId = intent?.getStringExtra(EXTRA_CALL_ID).orEmpty()
        val peerName = intent?.getStringExtra(EXTRA_PEER_NAME).orEmpty()
        val isVideo = intent?.getBooleanExtra(EXTRA_IS_VIDEO, false) == true
        val isConnected = intent?.getBooleanExtra(EXTRA_IS_CONNECTED, false) == true
        val isBangla = intent?.getBooleanExtra(EXTRA_IS_BANGLA, false) == true

        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        val hasCamera = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED

        if (callId != activeCallId) {
            activeCallId = callId
            connectedSinceMillis = 0L
        }
        if (isConnected && connectedSinceMillis == 0L) {
            connectedSinceMillis = System.currentTimeMillis()
        } else if (!isConnected) {
            connectedSinceMillis = 0L
        }

        FaizoNotificationHelper.ensureChannels(this)

        val openIntent = Intent(this, MainActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (conversationId.isNotBlank()) {
                putExtra(FaizoNotificationHelper.EXTRA_CONVERSATION_ID, conversationId)
            }
            if (callId.isNotBlank()) {
                putExtra(FaizoNotificationHelper.EXTRA_CALL_ID, callId)
                putExtra(FaizoNotificationHelper.EXTRA_CALL_ACTION, CallNotificationActionReceiver.ACTION_OPEN_CALL)
            }
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            ONGOING_CALL_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val endIntent = Intent(this, CallNotificationActionReceiver::class.java).apply {
            action = CallNotificationActionReceiver.ACTION_END_CALL
            putExtra(FaizoNotificationHelper.EXTRA_CONVERSATION_ID, conversationId)
            putExtra(FaizoNotificationHelper.EXTRA_CALL_ID, callId)
        }
        val endPendingIntent = PendingIntent.getBroadcast(
            this,
            ONGOING_CALL_NOTIFICATION_ID + 1,
            endIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = peerName.ifBlank { if (isBangla) "FaizoWorld কল" else "FaizoWorld Call" }
        val statusText = when {
            isVideo && isConnected && isBangla -> "লাইভ ভিডিও কল চলছে"
            isVideo && isConnected -> "Ongoing video call"
            isVideo && isBangla -> "ভিডিও কল সংযুক্ত হচ্ছে..."
            isVideo -> "Video call in progress..."
            isConnected && isBangla -> "লাইভ ভয়েস কল চলছে"
            isConnected -> "Ongoing voice call"
            isBangla -> "ভয়েস কল রিং হচ্ছে..."
            else -> "Voice call in progress..."
        }
        val endLabel = if (isBangla) "কল কাটুন" else "End Call"

        val notification = NotificationCompat.Builder(this, FaizoNotificationHelper.CHANNEL_CALL_ONGOING)
            .setSmallIcon(R.drawable.ic_notification_faizo)
            .setContentTitle(title)
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setShowWhen(isConnected)
            .setUsesChronometer(isConnected)
            .apply {
                if (isConnected && connectedSinceMillis > 0L) {
                    setWhen(connectedSinceMillis)
                }
            }
            .setContentIntent(contentIntent)
            .addAction(0, endLabel, endPendingIntent)
            .build()

        if (!hasMic) {
            // If system started us via startForegroundService, try a safe non-mic startForeground before stopping
            runCatching {
                val safeType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST
                } else {
                    0
                }
                ServiceCompat.startForeground(this, ONGOING_CALL_NOTIFICATION_ID, notification, safeType)
            }
            stopForegroundAndSelf()
            return START_NOT_STICKY
        }

        val fgsType = resolveForegroundServiceType(
            sdkInt = Build.VERSION.SDK_INT,
            isVideo = isVideo,
            hasCameraPermission = hasCamera,
        )

        try {
            ServiceCompat.startForeground(this, ONGOING_CALL_NOTIFICATION_ID, notification, fgsType)
            isServiceActive = true
            _isCallServiceRunning.value = true
        } catch (t: Throwable) {
            val micOnlyType = resolveForegroundServiceType(
                sdkInt = Build.VERSION.SDK_INT,
                isVideo = false,
                hasCameraPermission = false,
            )
            if (fgsType != micOnlyType) {
                try {
                    ServiceCompat.startForeground(this, ONGOING_CALL_NOTIFICATION_ID, notification, micOnlyType)
                    isServiceActive = true
                    _isCallServiceRunning.value = true
                } catch (fallbackEx: Throwable) {
                    Log.w(CALL_FGS_TAG, "Unable to enter microphone foreground call service", fallbackEx)
                    stopForegroundAndSelf()
                }
            } else {
                Log.w(CALL_FGS_TAG, "Unable to enter foreground call service", t)
                stopForegroundAndSelf()
            }
        }

        return START_NOT_STICKY
    }

    private fun stopForegroundAndSelf() {
        isServiceActive = false
        _isCallServiceRunning.value = false
        activeCallId = null
        connectedSinceMillis = 0L
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Throwable) {
        }
        runCatching { stopSelf() }
    }

    override fun onDestroy() {
        isServiceActive = false
        _isCallServiceRunning.value = false
        activeCallId = null
        connectedSinceMillis = 0L
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }

    companion object {
        private const val ACTION_START = "com.example.action.CALL_FGS_START"
        private const val ACTION_STOP = "com.example.action.CALL_FGS_STOP"
        private const val EXTRA_CONVERSATION_ID = "extra_fgs_conversation_id"
        private const val EXTRA_CALL_ID = "extra_fgs_call_id"
        private const val EXTRA_PEER_NAME = "extra_fgs_peer_name"
        private const val EXTRA_IS_VIDEO = "extra_fgs_is_video"
        private const val EXTRA_IS_CONNECTED = "extra_fgs_is_connected"
        private const val EXTRA_IS_BANGLA = "extra_fgs_is_bangla"

        @Volatile
        private var isServiceActive = false

        private val _isCallServiceRunning = MutableStateFlow(false)
        val isCallServiceRunning: StateFlow<Boolean> = _isCallServiceRunning.asStateFlow()

        internal fun resolveForegroundServiceType(
            sdkInt: Int,
            isVideo: Boolean,
            hasCameraPermission: Boolean,
        ): Int {
            if (sdkInt < Build.VERSION_CODES.R) return 0
            var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            if (isVideo && hasCameraPermission) {
                type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            }
            return type
        }

        fun startOrUpdate(
            context: Context,
            conversationId: String,
            callId: String,
            peerName: String,
            isVideo: Boolean,
            isConnected: Boolean,
            isBangla: Boolean,
        ) {
            val appCtx = context.applicationContext
            val hasMic = ContextCompat.checkSelfPermission(
                appCtx,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic) return

            val intent = Intent(appCtx, FaizoCallForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_CONVERSATION_ID, conversationId)
                putExtra(EXTRA_CALL_ID, callId)
                putExtra(EXTRA_PEER_NAME, peerName)
                putExtra(EXTRA_IS_VIDEO, isVideo)
                putExtra(EXTRA_IS_CONNECTED, isConnected)
                putExtra(EXTRA_IS_BANGLA, isBangla)
            }
            try {
                isServiceActive = true
                _isCallServiceRunning.value = true
                ContextCompat.startForegroundService(appCtx, intent)
            } catch (t: Throwable) {
                isServiceActive = false
                _isCallServiceRunning.value = false
                Log.w(CALL_FGS_TAG, "Could not start call foreground service", t)
            }
        }

        fun stop(context: Context) {
            if (!isServiceActive) return
            isServiceActive = false
            _isCallServiceRunning.value = false
            val appCtx = context.applicationContext
            try {
                appCtx.stopService(Intent(appCtx, FaizoCallForegroundService::class.java))
            } catch (_: Throwable) {
            }
        }
    }
}
