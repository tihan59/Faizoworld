package com.example

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.FirestoreProvider
import com.example.data.firebase.ThemePreferencesRepository
import com.example.data.firebase.configureAppCheck
import com.example.data.notifications.CallNotificationActionReceiver
import com.example.data.notifications.FaizoNotificationHelper
import com.example.ui.FaizoWorldApp

class MainActivity : FragmentActivity() {
    private var pendingConversationId by mutableStateOf<String?>(null)
    private var pendingAutoAcceptCallId by mutableStateOf<String?>(null)
    private var pendingOpenCallId by mutableStateOf<String?>(null)
    private var pendingOpenCallSeq by mutableIntStateOf(0)
    private var skipSplashOnLaunch by mutableStateOf(false)
    private var isAppUnlocked by mutableStateOf(false)
    private var isCallLockScreenActive by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check and Firestore offline persistence before any UI or listeners start
        configureAppCheck(this, intent)
        FirestoreProvider.configure(this)
        FaizoNotificationHelper.ensureChannels(this)
        skipSplashOnLaunch = shouldBypassSplashForIntent(intent)
        updateLockScreenCallFlags(isIncomingCallIntent(intent))
        extractNotificationDeepLink(intent)

        enableEdgeToEdge()
        setContent {
            val themePrefs = remember(applicationContext) {
                ThemePreferencesRepository(applicationContext)
            }
            val screenshotProtectionEnabled by themePrefs.screenshotProtectionEnabled
                .collectAsStateWithLifecycle(initialValue = false)
            val appLockEnabled by themePrefs.appLockEnabled
                .collectAsStateWithLifecycle(initialValue = false)

            LaunchedEffect(screenshotProtectionEnabled) {
                if (screenshotProtectionEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            LaunchedEffect(appLockEnabled) {
                if (!appLockEnabled) {
                    isAppUnlocked = true
                }
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, appLockEnabled) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP && appLockEnabled && !isCallLockScreenActive) {
                        isAppUnlocked = false
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            FaizoWorldApp(
                skipSplash = skipSplashOnLaunch,
                deepLinkConversationId = pendingConversationId,
                deepLinkAutoAcceptCallId = pendingAutoAcceptCallId,
                deepLinkOpenCallId = pendingOpenCallId,
                deepLinkOpenCallSeq = pendingOpenCallSeq,
                isBiometricUnlocked = isAppUnlocked || !appLockEnabled || isCallLockScreenActive,
                onBiometricUnlocked = { isAppUnlocked = true },
                onDeepLinkConsumed = {
                    pendingConversationId = null
                    pendingAutoAcceptCallId = null
                    pendingOpenCallId = null
                },
                onCallLockScreenStateChange = { active ->
                    val resolvedActive = active || !pendingAutoAcceptCallId.isNullOrBlank()
                    isCallLockScreenActive = resolvedActive
                    updateLockScreenCallFlags(resolvedActive)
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
