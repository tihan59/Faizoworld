package com.example

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.data.firebase.configureAppCheck
import com.example.data.notifications.CallNotificationActionReceiver
import com.example.data.notifications.FaizoNotificationHelper
import com.example.ui.FaizoWorldApp

class MainActivity : ComponentActivity() {
    private var pendingConversationId by mutableStateOf<String?>(null)
    private var pendingAutoAcceptCallId by mutableStateOf<String?>(null)
    private var pendingOpenCallId by mutableStateOf<String?>(null)
    private var pendingOpenCallSeq by mutableIntStateOf(0)
    private var skipSplashOnLaunch by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)
        FaizoNotificationHelper.ensureChannels(this)
        skipSplashOnLaunch = shouldBypassSplashForIntent(intent)
        updateLockScreenCallFlags(isIncomingCallIntent(intent))
        extractNotificationDeepLink(intent)

        enableEdgeToEdge()
        setContent {
            FaizoWorldApp(
                skipSplash = skipSplashOnLaunch,
                deepLinkConversationId = pendingConversationId,
                deepLinkAutoAcceptCallId = pendingAutoAcceptCallId,
                deepLinkOpenCallId = pendingOpenCallId,
                deepLinkOpenCallSeq = pendingOpenCallSeq,
                onDeepLinkConsumed = {
                    pendingConversationId = null
                    pendingAutoAcceptCallId = null
                    pendingOpenCallId = null
                },
                onCallLockScreenStateChange = { active ->
                    updateLockScreenCallFlags(active || !pendingAutoAcceptCallId.isNullOrBlank())
                },
                onRequestUnlockForCall = {
                    requestKeyguardUnlockIfNeeded()
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (shouldBypassSplashForIntent(intent)) {
            skipSplashOnLaunch = true
        }
        if (isIncomingCallIntent(intent)) {
            updateLockScreenCallFlags(true)
        }
        extractNotificationDeepLink(intent)
    }

    private fun extractNotificationDeepLink(intent: Intent?) {
        val convId = intent?.getStringExtra(FaizoNotificationHelper.EXTRA_CONVERSATION_ID)
            ?: intent?.getStringExtra("conversationId")
        if (!convId.isNullOrBlank()) {
            pendingConversationId = convId
        }
        val callId = extractCallId(intent)
        if (isAcceptCallIntent(intent) && !callId.isNullOrBlank()) {
            FaizoNotificationHelper.cancelCallNotification(applicationContext, callId)
            pendingAutoAcceptCallId = callId
            requestKeyguardUnlockIfNeeded()
        } else if (isOpenCallIntent(intent) && !callId.isNullOrBlank()) {
            pendingOpenCallId = callId
            pendingOpenCallSeq += 1
        }
    }

    private fun updateLockScreenCallFlags(enable: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(enable)
            setTurnScreenOn(enable)
        } else {
            @Suppress("DEPRECATION")
            val legacyFlags = WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            if (enable) {
                window.addFlags(legacyFlags)
            } else {
                window.clearFlags(legacyFlags)
            }
        }
        if (enable) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun requestKeyguardUnlockIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val km = getSystemService(KeyguardManager::class.java)
            if (km?.isKeyguardLocked == true) {
                runCatching { km.requestDismissKeyguard(this, null) }
            }
        }
    }

    companion object {
        internal fun extractCallId(intent: Intent?): String? {
            return intent?.getStringExtra(FaizoNotificationHelper.EXTRA_CALL_ID)?.takeIf { it.isNotBlank() }
                ?: intent?.getStringExtra("callId")?.takeIf { it.isNotBlank() }
        }

        internal fun hasNotificationDeepLink(intent: Intent?): Boolean {
            val convId = intent?.getStringExtra(FaizoNotificationHelper.EXTRA_CONVERSATION_ID)
                ?: intent?.getStringExtra("conversationId")
            return !convId.isNullOrBlank()
        }

        internal fun isIncomingCallIntent(intent: Intent?): Boolean {
            return !extractCallId(intent).isNullOrBlank()
        }

        internal fun shouldBypassSplashForIntent(intent: Intent?): Boolean {
            return isIncomingCallIntent(intent) || hasNotificationDeepLink(intent)
        }

        internal fun isAcceptCallIntent(intent: Intent?): Boolean {
            val action = intent?.getStringExtra(FaizoNotificationHelper.EXTRA_CALL_ACTION)
            return action == CallNotificationActionReceiver.ACTION_ACCEPT_CALL && isIncomingCallIntent(intent)
        }

        internal fun isOpenCallIntent(intent: Intent?): Boolean {
            val action = intent?.getStringExtra(FaizoNotificationHelper.EXTRA_CALL_ACTION)
            return action == CallNotificationActionReceiver.ACTION_OPEN_CALL && isIncomingCallIntent(intent)
        }
    }
}
