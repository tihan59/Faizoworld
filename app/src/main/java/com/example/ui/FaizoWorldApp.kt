package com.example.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.firebase.FirestoreProvider
import com.example.data.firebase.ThemePreferencesRepository
import com.example.data.firebase.authStateFlow
import com.example.data.media.NetworkConnectivityObserver
import com.example.data.media.VoiceCallAudioController
import com.example.data.model.AppLanguage
import com.example.data.model.Conversation
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.notifications.BatteryAndAutoStartHelper
import com.example.data.notifications.FaizoBackgroundAlertService
import com.example.data.notifications.FaizoBackgroundSyncJobService
import com.example.data.notifications.FaizoNotificationHelper
import com.example.data.notifications.InAppMessageBanner
import com.example.data.notifications.ScheduledMessagesStore
import com.example.data.repository.AiChatHelperRepository
import com.example.data.repository.FaizoRepository
import com.example.security.BiometricLockHelper
import com.example.security.PanicDecoyOverlay
import com.example.security.ShakeDetectorState
import com.example.ui.components.ChatPinDialog
import com.example.widget.FaizoHomeWidgetProvider
import com.example.widget.FaizoHomeWidgetStore
import com.example.ui.components.ChatPinMode
import com.example.ui.components.GlobalIncomingCallOverlay
import com.example.ui.components.MyQrCodeDialog
import com.example.ui.components.OfflineConnectivityBanner
import com.example.ui.components.QrScannerDialog
import com.example.ui.screens.ChatListScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CreateGroupSheet
import com.example.ui.screens.FaizoSplashScreen
import com.example.ui.screens.FindFriendsSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InviteOthersSheet
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.NearbyWalkieTalkieScreen
import com.example.ui.screens.NewChatChooserSheet
import com.example.ui.screens.PhoneOnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SPLASH_DURATION_MS
import com.example.ui.screens.SavedNotesScreen
import com.example.ui.theme.FaizoWorldTheme
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.rememberAppStrings
import com.example.ui.viewmodel.AuthProfileViewModel
import com.example.ui.viewmodel.ChatDetailViewModel
import com.example.ui.viewmodel.ChatsViewModel
import com.example.ui.viewmodel.DiscoveryViewModel
import com.example.ui.viewmodel.FriendLookupState
import com.example.ui.viewmodel.LoginViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

const val ROUTE_HOME = "home"
const val ROUTE_CHATS = "chats"
const val ROUTE_PROFILE = "profile"
const val ROUTE_NEARBY_WALKIE = "nearby_walkie"
const val ROUTE_SAVED_VAULT = "saved_vault"
const val ROUTE_CHAT_DETAIL =
    "chat/{conversationId}?highlightMessageId={highlightMessageId}&autoAcceptCallId={autoAcceptCallId}&openCallId={openCallId}&openCallSeq={openCallSeq}"

private fun chatDetailRoute(
    conversationId: String,
    highlightMessageId: String? = null,
    autoAcceptCallId: String? = null,
    openCallId: String? = null,
    openCallSeq: Int = 0,
): String {
    val params = buildList {
        if (!highlightMessageId.isNullOrBlank()) {
            add("highlightMessageId=${Uri.encode(highlightMessageId)}")
        }
        if (!autoAcceptCallId.isNullOrBlank()) {
            add("autoAcceptCallId=${Uri.encode(autoAcceptCallId)}")
        }
        if (!openCallId.isNullOrBlank()) {
            add("openCallId=${Uri.encode(openCallId)}")
            add("openCallSeq=$openCallSeq")
        }
    }
    return if (params.isEmpty()) {
        "chat/$conversationId"
    } else {
        "chat/$conversationId?${params.joinToString("&")}"
    }
}

internal fun shouldNotifyInAppMessage(
    conversation: Conversation,
    currentUserId: String,
    isAppForeground: Boolean,
    activeChatConversationId: String?,
    isBlockedSender: Boolean,
): Boolean {
    if (conversation.lastMessageSenderId.isBlank() || conversation.lastMessageSenderId == currentUserId) {
        return false
    }
    if (isBlockedSender) return false
    if (isAppForeground && activeChatConversationId == conversation.id) return false
    if (conversation.isMutedBy(currentUserId)) return false
    if (conversation.isClearedLatestMessage(currentUserId)) return false
    if (conversation.lastMessageText.isBlank()) return false
    if (conversation.isCallLogPreview()) return false
    return true
}

internal fun shouldPlayInAppMessageSound(
    conversation: Conversation,
    currentUserId: String,
    quietFocusEnabled: Boolean,
    isBlockedSender: Boolean,
): Boolean {
    if (quietFocusEnabled) return false
    if (conversation.lastMessageSenderId.isBlank() || conversation.lastMessageSenderId == currentUserId) {
        return false
    }
    if (isBlockedSender) return false
    if (conversation.isMutedBy(currentUserId)) return false
    if (conversation.isClearedLatestMessage(currentUserId)) return false
    if (conversation.lastMessageText.isBlank()) return false
    if (conversation.isCallLogPreview()) return false
    return true
}

internal fun shouldPostSilentOsNotification(
    quietFocusEnabled: Boolean,
    isInActiveCall: Boolean,
): Boolean = quietFocusEnabled || isInActiveCall

internal fun shouldManuallyPlayInAppTone(
    isAppForeground: Boolean,
    shouldPlaySound: Boolean,
    isInActiveCall: Boolean,
    didShowOsNotification: Boolean,
    isOsChannelAudible: Boolean,
): Boolean {
    if (!isAppForeground || !shouldPlaySound || isInActiveCall) return false
    return !didShowOsNotification || !isOsChannelAudible
}

@Composable
fun FaizoWorldApp(
    auth: FirebaseAuth? = null,
    deepLinkConversationId: String? = null,
    deepLinkAutoAcceptCallId: String? = null,
    deepLinkOpenCallId: String? = null,
    deepLinkOpenCallSeq: Int = 0,
    skipSplash: Boolean = false,
    isBiometricUnlocked: Boolean = true,
    onBiometricUnlocked: () -> Unit = {},
    onDeepLinkConsumed: () -> Unit = {},
    onCallLockScreenStateChange: (Boolean) -> Unit = {},
    onRequestUnlockForCall: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val themePrefs = remember(context) { ThemePreferencesRepository(context.applicationContext) }
    val themeMode by themePrefs.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
    val appLanguage by themePrefs.appLanguage.collectAsStateWithLifecycle(initialValue = AppLanguage.ENGLISH)
    val quietFocusEnabled by themePrefs.quietFocusEnabled.collectAsStateWithLifecycle(initialValue = false)
    val appLockEnabled by themePrefs.appLockEnabled.collectAsStateWithLifecycle(initialValue = false)
    val screenshotProtectionEnabled by themePrefs.screenshotProtectionEnabled.collectAsStateWithLifecycle(initialValue = false)
    val shakeToHideEnabled by themePrefs.shakeToHideEnabled.collectAsStateWithLifecycle(initialValue = false)
    val instantBackgroundAlertsEnabled by themePrefs.instantBackgroundAlertsEnabled.collectAsStateWithLifecycle(initialValue = true)
    val batteryOptimizationPrompted by themePrefs.batteryOptimizationPrompted.collectAsStateWithLifecycle(initialValue = null)
    val autoStartSetupCompleted by themePrefs.autoStartSetupCompleted.collectAsStateWithLifecycle(initialValue = null)
    val autoStartPromptDismissed by themePrefs.autoStartPromptDismissed.collectAsStateWithLifecycle(initialValue = null)
    val lockedConversationIds by themePrefs.lockedConversationIds.collectAsStateWithLifecycle(initialValue = emptySet())
    val chatLockPinHash by themePrefs.chatLockPinHash.collectAsStateWithLifecycle(initialValue = null)
    var biometricStatusMessage by remember { mutableStateOf<String?>(null) }
    val isFirebaseReady = remember(context, auth) {
        auth != null ||
            FirebaseApp.getApps(context).isNotEmpty() ||
            runCatching { FirebaseApp.initializeApp(context) != null }.getOrDefault(false)
    }
    val resolvedAuth = remember(auth, isFirebaseReady) {
        auth ?: if (isFirebaseReady) runCatching { Firebase.auth }.getOrNull() else null
    }
    val authStateFlow = remember(resolvedAuth) {
        resolvedAuth?.authStateFlow() ?: flowOf(null)
    }
    val currentUser by authStateFlow.collectAsStateWithLifecycle(initialValue = resolvedAuth?.currentUser)
    val loginVm: LoginViewModel = viewModel()
    var hadAuthenticatedSession by rememberSaveable { mutableStateOf(false) }
    var showSplash by rememberSaveable { mutableStateOf(!skipSplash) }

    LaunchedEffect(skipSplash) {
        if (skipSplash) {
            showSplash = false
        } else if (showSplash) {
            delay(SPLASH_DURATION_MS)
            showSplash = false
        }
    }

    LaunchedEffect(currentUser) {
        if (currentUser != null) {
            hadAuthenticatedSession = true
        } else {
            FaizoBackgroundAlertService.stop(context.applicationContext)
            FaizoBackgroundSyncJobService.cancel(context.applicationContext)
            if (hadAuthenticatedSession) {
                loginVm.resetSessionUi()
                hadAuthenticatedSession = false
            }
        }
    }

    CompositionLocalProvider(LocalAppLanguage provides appLanguage) {
        FaizoWorldTheme(themeMode = themeMode) {
            Box(modifier = Modifier.fillMaxSize()) {
                val user = currentUser
                if (resolvedAuth == null) {
                    if (!showSplash) {
                        Surface(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("firebase_missing_notice"),
                            color = MaterialTheme.colorScheme.background,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .safeDrawingPadding()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    ),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CloudOff,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(44.dp),
                                        )
                                        Text(
                                            text = stringResource(id = R.string.firebase_config_missing_title),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                        )
                                        Text(
                                            text = stringResource(id = R.string.firebase_config_missing_body),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = Color(0xFF070D1F),
                        ) {}
                    }
                } else if (user == null) {
                    if (!showSplash) {
                        val loginState by loginVm.uiState.collectAsStateWithLifecycle()
                        LoginScreen(
                            state = loginState,
                            onCheckAutoSignIn = { ctx, cm -> loginVm.checkAutoSignIn(ctx, cm, onAuthSuccess = {}) },
                            onGoogleSignInClick = { ctx, cm -> loginVm.startGoogleSignIn(ctx, cm, onAuthSuccess = {}) },
                        )
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = Color(0xFF070D1F),
                        ) {}
                    }
                } else {
                    val uid = user.uid
                    val strings = rememberAppStrings()
                    key(uid) {
                        AuthenticatedSessionHost(
                            currentUserId = uid,
                            initialDisplayName = user.displayName.orEmpty(),
                            initialPhoneNumber = user.phoneNumber.orEmpty(),
                            userEmail = user.email.orEmpty(),
                            themeMode = themeMode,
                            appLanguage = appLanguage,
                            quietFocusEnabled = quietFocusEnabled,
                            appLockEnabled = appLockEnabled,
                            screenshotProtectionEnabled = screenshotProtectionEnabled,
                            shakeToHideEnabled = shakeToHideEnabled,
                            instantBackgroundAlertsEnabled = instantBackgroundAlertsEnabled,
                            isUiReadyForPrompts = !showSplash && (!appLockEnabled || isBiometricUnlocked),
                            batteryOptimizationPrompted = batteryOptimizationPrompted,
                            autoStartSetupCompleted = autoStartSetupCompleted,
                            autoStartPromptDismissed = autoStartPromptDismissed,
                            lockedConversationIds = lockedConversationIds,
                            chatLockPinHash = chatLockPinHash,
                            biometricStatusMessage = biometricStatusMessage,
                            deepLinkConversationId = deepLinkConversationId,
                            deepLinkAutoAcceptCallId = deepLinkAutoAcceptCallId,
                            deepLinkOpenCallId = deepLinkOpenCallId,
                            deepLinkOpenCallSeq = deepLinkOpenCallSeq,
                            onDeepLinkConsumed = onDeepLinkConsumed,
                            onCallLockScreenStateChange = onCallLockScreenStateChange,
                            onRequestUnlockForCall = onRequestUnlockForCall,
                            onThemeModeChange = { next ->
                                scope.launch { themePrefs.setThemeMode(next) }
                            },
                            onAppLanguageChange = { next ->
                                scope.launch { themePrefs.setAppLanguage(next) }
                            },
                            onToggleQuietFocus = { enabled ->
                                scope.launch { themePrefs.setQuietFocusEnabled(enabled) }
                            },
                            onToggleAppLock = { enabled ->
                                biometricStatusMessage = null
                                if (!enabled) {
                                    onBiometricUnlocked()
                                    scope.launch { themePrefs.setAppLockEnabled(false) }
                                } else {
                                    val activity = context.findFragmentActivity()
                                    if (activity == null || !BiometricLockHelper.canAuthenticate(context)) {
                                        biometricStatusMessage = strings.biometricUnavailableNotice
                                    } else {
                                        BiometricLockHelper.launchPrompt(
                                            activity = activity,
                                            title = strings.biometricLockTitle,
                                            subtitle = strings.appLockedSubtitle,
                                            onAuthenticated = {
                                                onBiometricUnlocked()
                                                scope.launch { themePrefs.setAppLockEnabled(true) }
                                            },
                                            onError = { err ->
                                                biometricStatusMessage = err
                                            },
                                        )
                                    }
                                }
                            },
                            onToggleScreenshotProtection = { enabled ->
                                scope.launch { themePrefs.setScreenshotProtectionEnabled(enabled) }
                            },
                            onToggleShakeToHide = { enabled ->
                                scope.launch { themePrefs.setShakeToHideEnabled(enabled) }
                            },
                            onToggleInstantBackgroundAlerts = { enabled ->
                                scope.launch { themePrefs.setInstantBackgroundAlertsEnabled(enabled) }
                            },
                            onMarkBatteryOptimizationPrompted = { prompted ->
                                scope.launch { themePrefs.setBatteryOptimizationPrompted(prompted) }
                            },
                            onMarkAutoStartSetupCompleted = { completed ->
                                scope.launch { themePrefs.setAutoStartSetupCompleted(completed) }
                            },
                            onMarkAutoStartPromptDismissed = { dismissed ->
                                scope.launch { themePrefs.setAutoStartPromptDismissed(dismissed) }
                            },
                            onToggleConversationLock = { convId, locked ->
                                scope.launch { themePrefs.setConversationLocked(convId, locked) }
                            },
                            onSaveChatLockPin = { pin ->
                                scope.launch { themePrefs.setChatLockPin(pin) }
                            },
                            onDismissBiometricStatus = { biometricStatusMessage = null },
                        )
                    }
                }

                if (user != null && !showSplash && appLockEnabled && !isBiometricUnlocked) {
                    BiometricLockGateOverlay(
                        onUnlocked = onBiometricUnlocked,
                    )
                }

                AnimatedVisibility(
                    visible = showSplash,
                    exit = fadeOut(animationSpec = tween(durationMillis = 450)),
                ) {
                    FaizoSplashScreen()
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedSessionHost(
    currentUserId: String,
    initialDisplayName: String,
    initialPhoneNumber: String,
    userEmail: String,
    themeMode: ThemeMode,
    appLanguage: AppLanguage,
    quietFocusEnabled: Boolean,
    appLockEnabled: Boolean,
    screenshotProtectionEnabled: Boolean,
    shakeToHideEnabled: Boolean,
    instantBackgroundAlertsEnabled: Boolean,
    isUiReadyForPrompts: Boolean,
    batteryOptimizationPrompted: Boolean?,
    autoStartSetupCompleted: Boolean?,
    autoStartPromptDismissed: Boolean?,
    lockedConversationIds: Set<String>,
    chatLockPinHash: String?,
    biometricStatusMessage: String?,
    deepLinkConversationId: String?,
    deepLinkAutoAcceptCallId: String?,
    deepLinkOpenCallId: String?,
    deepLinkOpenCallSeq: Int,
    onDeepLinkConsumed: () -> Unit,
    onCallLockScreenStateChange: (Boolean) -> Unit,
    onRequestUnlockForCall: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAppLanguageChange: (AppLanguage) -> Unit,
    onToggleQuietFocus: (Boolean) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleScreenshotProtection: (Boolean) -> Unit,
    onToggleShakeToHide: (Boolean) -> Unit,
    onToggleInstantBackgroundAlerts: (Boolean) -> Unit,
    onMarkBatteryOptimizationPrompted: (Boolean) -> Unit,
    onMarkAutoStartSetupCompleted: (Boolean) -> Unit,
    onMarkAutoStartPromptDismissed: (Boolean) -> Unit,
    onToggleConversationLock: (String, Boolean) -> Unit,
    onSaveChatLockPin: (String) -> Unit,
    onDismissBiometricStatus: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = rememberAppStrings()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val authProfileVm: AuthProfileViewModel = viewModel(
        key = "auth_profile_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                AuthProfileViewModel(
                    repository = FaizoRepository(app.applicationContext),
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName,
                    initialPhoneNumber = initialPhoneNumber,
                    userEmail = userEmail,
                )
            }
        },
    )

    val profileState by authProfileVm.profileState.collectAsStateWithLifecycle()
    val onboardingState by authProfileVm.onboardingState.collectAsStateWithLifecycle()
    val isSavingProfile by authProfileVm.isSavingProfile.collectAsStateWithLifecycle()
    val isDeletingAccount by authProfileVm.isDeletingAccount.collectAsStateWithLifecycle()
    val requiresRecentLoginForDelete by authProfileVm.requiresRecentLoginForDelete.collectAsStateWithLifecycle()
    val profileMessage by authProfileVm.profileEditMessage.collectAsStateWithLifecycle()

    val presenceRepo = remember(currentUserId, context) {
        FaizoRepository(FirestoreProvider.getInstance(context.applicationContext))
    }

    val showOnlineStatus = (profileState as? UiState.Success)?.data?.showOnlineStatus ?: true
    val currentShowOnlineStatus by rememberUpdatedState(showOnlineStatus)

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, currentUserId, presenceRepo) {
        var heartbeatJob: Job? = null
        val startHeartbeat = {
            heartbeatJob?.cancel()
            heartbeatJob = scope.launch {
                while (true) {
                    presenceRepo.updatePresence(
                        online = currentShowOnlineStatus,
                        showOnlineStatus = currentShowOnlineStatus,
                    )
                    delay(35_000L)
                }
            }
        }

        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            startHeartbeat()
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> startHeartbeat()
                Lifecycle.Event.ON_STOP -> {
                    heartbeatJob?.cancel()
                    heartbeatJob = null
                    scope.launch(NonCancellable) {
                        presenceRepo.updatePresence(
                            online = false,
                            showOnlineStatus = currentShowOnlineStatus,
                        )
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            heartbeatJob?.cancel()
            lifecycleOwner.lifecycle.removeObserver(observer)
            scope.launch(NonCancellable) {
                presenceRepo.updatePresence(
                    online = false,
                    showOnlineStatus = currentShowOnlineStatus,
                )
            }
        }
    }

    LaunchedEffect(currentUserId, showOnlineStatus) {
        presenceRepo.updatePresence(
            online = showOnlineStatus,
            showOnlineStatus = showOnlineStatus,
        )
    }

    LaunchedEffect(currentUserId) {
        for (attempt in 0 until 4) {
            val token = runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull()
            if (!token.isNullOrBlank()) {
                val saved = presenceRepo.upsertDeviceToken(token)
                if (saved.isSuccess) break
            }
            delay(2_500L * (attempt + 1))
        }
    }

    val performLogout: () -> Unit = {
        authProfileVm.performSafeLogout(
            credentialManager = credentialManager,
            showOnlineStatus = currentShowOnlineStatus,
        )
    }

    when (val state = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = strings.unableToLoadProfile,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(onClick = performLogout) {
                        Text(strings.switchAccount)
                    }
                }
            }
        }

        is UiState.Success -> {
            val profile = state.data
            if (profile == null || !profile.phoneVerified) {
                PhoneOnboardingScreen(
                    state = onboardingState,
                    userEmail = userEmail,
                    onNameChange = authProfileVm::updateOnboardingName,
                    onPhoneChange = authProfileVm::updateOnboardingPhone,
                    onCompleteProfile = authProfileVm::completeProfile,
                    onSignOutClick = performLogout,
                )
            } else {
                MainShell(
                    currentUser = profile,
                    themeMode = themeMode,
                    appLanguage = appLanguage,
                    quietFocusEnabled = quietFocusEnabled,
                    appLockEnabled = appLockEnabled,
                    screenshotProtectionEnabled = screenshotProtectionEnabled,
                    shakeToHideEnabled = shakeToHideEnabled,
                    instantBackgroundAlertsEnabled = instantBackgroundAlertsEnabled,
                    isUiReadyForPrompts = isUiReadyForPrompts,
                    batteryOptimizationPrompted = batteryOptimizationPrompted,
                    autoStartSetupCompleted = autoStartSetupCompleted,
                    autoStartPromptDismissed = autoStartPromptDismissed,
                    lockedConversationIds = lockedConversationIds,
                    chatLockPinHash = chatLockPinHash,
                    biometricStatusMessage = biometricStatusMessage,
                    deepLinkConversationId = deepLinkConversationId,
                    deepLinkAutoAcceptCallId = deepLinkAutoAcceptCallId,
                    deepLinkOpenCallId = deepLinkOpenCallId,
                    deepLinkOpenCallSeq = deepLinkOpenCallSeq,
                    onDeepLinkConsumed = onDeepLinkConsumed,
                    onCallLockScreenStateChange = onCallLockScreenStateChange,
                    onRequestUnlockForCall = onRequestUnlockForCall,
                    onThemeModeChange = onThemeModeChange,
                    onAppLanguageChange = onAppLanguageChange,
                    onToggleQuietFocus = onToggleQuietFocus,
                    onToggleAppLock = onToggleAppLock,
                    onToggleScreenshotProtection = onToggleScreenshotProtection,
                    onToggleShakeToHide = onToggleShakeToHide,
                    onToggleInstantBackgroundAlerts = onToggleInstantBackgroundAlerts,
                    onMarkBatteryOptimizationPrompted = onMarkBatteryOptimizationPrompted,
                    onMarkAutoStartSetupCompleted = onMarkAutoStartSetupCompleted,
                    onMarkAutoStartPromptDismissed = onMarkAutoStartPromptDismissed,
                    onToggleConversationLock = onToggleConversationLock,
                    onSaveChatLockPin = onSaveChatLockPin,
                    onDismissBiometricStatus = onDismissBiometricStatus,
                    isSavingProfile = isSavingProfile,
                    isDeletingAccount = isDeletingAccount,
                    requiresRecentLoginForDelete = requiresRecentLoginForDelete,
                    profileMessage = profileMessage,
                    onUpdateAvatar = { uri ->
                        authProfileVm.updateProfileAvatar(context, uri, profile)
                    },
                    onRemoveAvatar = {
                        authProfileVm.removeProfileAvatar(profile)
                    },
                    onSetUserBlocked = { targetUid, blocked ->
                        authProfileVm.setUserBlocked(targetUid, blocked, profile.blockedUids)
                    },
                    onSaveProfileEdits = { newName, newPhone, onDone ->
                        authProfileVm.updateExistingProfile(
                            newName = newName,
                            newRawPhone = newPhone,
                            oldPhoneNumber = profile.phoneNumber,
                            currentEmail = profile.email.ifBlank { userEmail },
                            onComplete = onDone,
                        )
                    },
                    onSaveBio = { bio, onDone ->
                        authProfileVm.updateBioAndOnlinePrivacy(
                            currentUser = profile,
                            bio = bio,
                            showOnlineStatus = profile.showOnlineStatus,
                            successMessage = "Profile updated successfully.",
                            onComplete = onDone,
                        )
                    },
                    onToggleOnlinePrivacy = { enabled ->
                        authProfileVm.updateBioAndOnlinePrivacy(
                            currentUser = profile,
                            bio = profile.bio,
                            showOnlineStatus = enabled,
                        )
                    },
                    onDismissProfileMessage = authProfileVm::clearProfileMessage,
                    onLogoutClick = performLogout,
                    onDeleteAccountClick = { reauthFirst ->
                        authProfileVm.deleteAccount(
                            context = context,
                            credentialManager = credentialManager,
                            currentUser = profile,
                            reauthenticateFirst = reauthFirst,
                        )
                    },
                    onDismissRecentLoginPrompt = authProfileVm::dismissRecentLoginPrompt,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainShell(
    currentUser: UserProfile,
    themeMode: ThemeMode,
    appLanguage: AppLanguage,
    quietFocusEnabled: Boolean,
    appLockEnabled: Boolean,
    screenshotProtectionEnabled: Boolean,
    shakeToHideEnabled: Boolean,
    instantBackgroundAlertsEnabled: Boolean,
    isUiReadyForPrompts: Boolean,
    batteryOptimizationPrompted: Boolean?,
    autoStartSetupCompleted: Boolean?,
    autoStartPromptDismissed: Boolean?,
    lockedConversationIds: Set<String>,
    chatLockPinHash: String?,
    biometricStatusMessage: String?,
    deepLinkConversationId: String?,
    deepLinkAutoAcceptCallId: String?,
    deepLinkOpenCallId: String?,
    deepLinkOpenCallSeq: Int,
    onDeepLinkConsumed: () -> Unit,
    onCallLockScreenStateChange: (Boolean) -> Unit,
    onRequestUnlockForCall: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAppLanguageChange: (AppLanguage) -> Unit,
    onToggleQuietFocus: (Boolean) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleScreenshotProtection: (Boolean) -> Unit,
    onToggleShakeToHide: (Boolean) -> Unit,
    onToggleInstantBackgroundAlerts: (Boolean) -> Unit,
    onMarkBatteryOptimizationPrompted: (Boolean) -> Unit,
    onMarkAutoStartSetupCompleted: (Boolean) -> Unit,
    onMarkAutoStartPromptDismissed: (Boolean) -> Unit,
    onToggleConversationLock: (String, Boolean) -> Unit,
    onSaveChatLockPin: (String) -> Unit,
    onDismissBiometricStatus: () -> Unit,
    isSavingProfile: Boolean,
    isDeletingAccount: Boolean,
    requiresRecentLoginForDelete: Boolean,
    profileMessage: String?,
    onUpdateAvatar: (Uri) -> Unit,
    onRemoveAvatar: () -> Unit,
    onSetUserBlocked: (String, Boolean) -> Unit,
    onSaveProfileEdits: (String, String, () -> Unit) -> Unit,
    onSaveBio: (String, () -> Unit) -> Unit,
    onToggleOnlinePrivacy: (Boolean) -> Unit,
    onDismissProfileMessage: () -> Unit,
    onLogoutClick: () -> Unit,
    onDeleteAccountClick: (Boolean) -> Unit,
    onDismissRecentLoginPrompt: () -> Unit,
) {
    val uid = currentUser.uid
    val context = LocalContext.current
    val strings = rememberAppStrings()
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val activeChatConversationId = if (currentRoute?.startsWith("chat/") == true) {
        backStackEntry?.arguments?.getString("conversationId")
    } else {
        null
    }

    val repository = remember(context) { FaizoRepository(context.applicationContext) }
    val chatsVm: ChatsViewModel = viewModel(
        key = "chats_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                ChatsViewModel(FaizoRepository(app.applicationContext), uid)
            }
        },
    )
    val discoveryVm: DiscoveryViewModel = viewModel(
        key = "discovery_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                DiscoveryViewModel(FaizoRepository(app.applicationContext), uid)
            }
        },
    )

    val totalUnread by chatsVm.totalUnreadCount.collectAsStateWithLifecycle()
    val incomingCallConversation by chatsVm.incomingCallConversation.collectAsStateWithLifecycle()

    val contactsState by discoveryVm.contactsState.collectAsStateWithLifecycle()
    val friendSearchQuery by discoveryVm.searchQuery.collectAsStateWithLifecycle()
    val lookupState by discoveryVm.lookupState.collectAsStateWithLifecycle()
    val isCreatingChat by discoveryVm.isCreatingChat.collectAsStateWithLifecycle()
    val creationError by discoveryVm.creationError.collectAsStateWithLifecycle()

    val visibleIncomingCallConversation = incomingCallConversation?.takeUnless { conv ->
        currentUser.hasBlocked(conv.activeCallCallerId) ||
            currentUser.hasBlocked(conv.directPartnerUid(uid))
    }

    var showChooserSheet by remember { mutableStateOf(false) }
    var showFindFriendsSheet by remember { mutableStateOf(false) }
    var showCreateGroupSheet by remember { mutableStateOf(false) }
    var showInviteSheet by remember { mutableStateOf(false) }
    var showMyQrDialog by remember { mutableStateOf(false) }
    var showQrScannerDialog by remember { mutableStateOf(false) }
    var qrScanNotice by remember { mutableStateOf<String?>(null) }

    var isLockedFolderUnlocked by rememberSaveable { mutableStateOf(false) }
    var unlockedLockedChatIds by remember { mutableStateOf(emptySet<String>()) }
    var isPanicDecoyActive by rememberSaveable { mutableStateOf(false) }
    var pendingPinDialog by remember { mutableStateOf<Pair<ChatPinMode, () -> Unit>?>(null) }

    LaunchedEffect(totalUnread, appLanguage, isPanicDecoyActive) {
        FaizoHomeWidgetStore.updateCacheAndRefresh(
            context = context,
            unreadCount = totalUnread,
            isBangla = appLanguage == AppLanguage.BANGLA,
            isPrivacyLocked = isPanicDecoyActive,
        )
    }

    val shakeDetector = remember { ShakeDetectorState() }
    DisposableEffect(shakeToHideEnabled, lifecycleOwner, context) {
        if (!shakeToHideEnabled) {
            shakeDetector.reset()
            onDispose { }
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            var isRegistered = false
            val sensorListener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (event.values.size < 3) return
                    val triggered = shakeDetector.onAcceleration(
                        x = event.values[0],
                        y = event.values[1],
                        z = event.values[2],
                        timestampMs = System.currentTimeMillis(),
                    )
                    if (triggered) {
                        isPanicDecoyActive = true
                        isLockedFolderUnlocked = false
                        unlockedLockedChatIds = emptySet()
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }

            fun registerAccel() {
                if (!isRegistered && accel != null) {
                    sensorManager.registerListener(sensorListener, accel, SensorManager.SENSOR_DELAY_UI)
                    isRegistered = true
                }
            }

            fun unregisterAccel() {
                if (isRegistered) {
                    sensorManager?.unregisterListener(sensorListener)
                    isRegistered = false
                }
            }

            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                registerAccel()
            }
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> registerAccel()
                    Lifecycle.Event.ON_PAUSE -> unregisterAccel()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                unregisterAccel()
            }
        }
    }

    val canUseBiometricForChatLock = remember(context) { BiometricLockHelper.canAuthenticate(context) }
    val requestChatLockAuth: (forcePinSetup: Boolean, onSuccess: () -> Unit) -> Unit = { forcePinSetup, onSuccess ->
        val hasPin = !chatLockPinHash.isNullOrBlank()
        val activity = context.findFragmentActivity()
        when {
            forcePinSetup || (!hasPin && !canUseBiometricForChatLock) -> {
                pendingPinDialog = ChatPinMode.SETUP_NEW to onSuccess
            }
            canUseBiometricForChatLock && activity != null -> {
                BiometricLockHelper.launchPrompt(
                    activity = activity,
                    title = strings.lockedChatsFolderTitle,
                    subtitle = strings.lockedFolderSubtitle,
                    onAuthenticated = onSuccess,
                    onError = {
                        val fallbackMode = if (hasPin) ChatPinMode.VERIFY else ChatPinMode.SETUP_NEW
                        pendingPinDialog = fallbackMode to onSuccess
                    },
                )
            }
            else -> {
                pendingPinDialog = ChatPinMode.VERIFY to onSuccess
            }
        }
    }
    val handleToggleChatLock: (conversationId: String, lock: Boolean) -> Unit = { convId, lock ->
        if (lock) {
            val hasAuth = !chatLockPinHash.isNullOrBlank() || canUseBiometricForChatLock
            if (hasAuth) {
                onToggleConversationLock(convId, true)
                unlockedLockedChatIds = unlockedLockedChatIds - convId
            } else {
                requestChatLockAuth(false) {
                    onToggleConversationLock(convId, true)
                    unlockedLockedChatIds = unlockedLockedChatIds - convId
                }
            }
        } else {
            requestChatLockAuth(false) {
                onToggleConversationLock(convId, false)
                unlockedLockedChatIds = unlockedLockedChatIds - convId
            }
        }
    }

    // Notification permission + foreground/background state
    var notificationsEnabled by remember {
        mutableStateOf(FaizoNotificationHelper.hasNotificationPermission(context))
    }
    var messageChannelAudible by remember {
        mutableStateOf(FaizoNotificationHelper.isMessageChannelAudible(context))
    }
    var messageChannelHeadsUpEnabled by remember {
        mutableStateOf(FaizoNotificationHelper.isMessageChannelHeadsUpEnabled(context))
    }
    var batteryOptimizationIgnored by remember {
        mutableStateOf(FaizoNotificationHelper.isIgnoringBatteryOptimizations(context))
    }
    val checkFullScreenIntentAllowed: () -> Boolean = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            context.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() == true
        } else {
            true
        }
    }
    var fullScreenIntentAllowed by remember {
        mutableStateOf(checkFullScreenIntentAllowed())
    }
    var hasPromptedNotifications by rememberSaveable { mutableStateOf(false) }
    var notificationPromptSettled by rememberSaveable {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                FaizoNotificationHelper.hasNotificationPermission(context),
        )
    }
    val oemBrandFamily = remember { BatteryAndAutoStartHelper.detectOemBrand() }
    val hasAutoStartSettings = remember(context) {
        BatteryAndAutoStartHelper.hasOemAutoStartOrBatteryControls(context)
    }
    val oemBrandLabel = remember(oemBrandFamily, appLanguage) {
        BatteryAndAutoStartHelper.oemDisplayName(
            brandFamily = oemBrandFamily,
            isBangla = appLanguage == AppLanguage.BANGLA,
        )
    }
    var showBackgroundSetupDialog by rememberSaveable { mutableStateOf(false) }
    var isAppForeground by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        notificationsEnabled = FaizoNotificationHelper.hasNotificationPermission(context)
        messageChannelAudible = FaizoNotificationHelper.isMessageChannelAudible(context)
        messageChannelHeadsUpEnabled = FaizoNotificationHelper.isMessageChannelHeadsUpEnabled(context)
        notificationPromptSettled = true
    }

    val batteryOptimizationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        batteryOptimizationIgnored = FaizoNotificationHelper.isIgnoringBatteryOptimizations(context)
        if (hasAutoStartSettings && autoStartSetupCompleted == false && autoStartPromptDismissed == false) {
            showBackgroundSetupDialog = true
        }
    }

    val autoStartSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        batteryOptimizationIgnored = FaizoNotificationHelper.isIgnoringBatteryOptimizations(context)
        onMarkAutoStartSetupCompleted(true)
        onMarkAutoStartPromptDismissed(true)
    }

    val requestNotificationsOrOpenSettings: () -> Unit = {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !runtimeGranted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val settingsIntent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, FaizoNotificationHelper.CHANNEL_MESSAGES)
            }
            runCatching { context.startActivity(settingsIntent) }.onFailure {
                val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
                runCatching { context.startActivity(fallback) }
            }
        }
    }

    val openFullScreenIntentSettings: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val fsiIntent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            runCatching { context.startActivity(fsiIntent) }.onFailure {
                val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
                runCatching { context.startActivity(fallback) }
            }
        }
    }

    val openBatteryOptimizationSettings: () -> Unit = {
        val directIntent = BatteryAndAutoStartHelper.resolveDirectBatteryWhitelistIntent(context)
        val targetIntent = directIntent ?: BatteryAndAutoStartHelper.buildBatterySettingsFallbackIntent(context)
        runCatching {
            batteryOptimizationLauncher.launch(targetIntent)
        }.onFailure {
            val fallback = BatteryAndAutoStartHelper.buildBatterySettingsFallbackIntent(context)
            runCatching { context.startActivity(fallback) }
        }
    }

    val openAutoStartSettings: () -> Unit = {
        val targetIntent = BatteryAndAutoStartHelper.buildAutoStartOrAppInfoIntent(context)
        runCatching {
            autoStartSettingsLauncher.launch(targetIntent)
        }.onFailure {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            runCatching { context.startActivity(fallback) }
        }
    }

    LaunchedEffect(Unit) {
        FaizoNotificationHelper.ensureChannels(context.applicationContext)
        notificationsEnabled = FaizoNotificationHelper.hasNotificationPermission(context)
        messageChannelAudible = FaizoNotificationHelper.isMessageChannelAudible(context)
        messageChannelHeadsUpEnabled = FaizoNotificationHelper.isMessageChannelHeadsUpEnabled(context)
        batteryOptimizationIgnored = FaizoNotificationHelper.isIgnoringBatteryOptimizations(context)
        fullScreenIntentAllowed = checkFullScreenIntentAllowed()
    }

    LaunchedEffect(isUiReadyForPrompts) {
        if (!isUiReadyForPrompts) return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !FaizoNotificationHelper.hasNotificationPermission(context) &&
            !hasPromptedNotifications
        ) {
            hasPromptedNotifications = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notificationPromptSettled = true
        }
    }

    LaunchedEffect(
        isUiReadyForPrompts,
        isAppForeground,
        notificationPromptSettled,
        instantBackgroundAlertsEnabled,
        batteryOptimizationPrompted,
        autoStartSetupCompleted,
        autoStartPromptDismissed,
        batteryOptimizationIgnored,
        hasAutoStartSettings,
    ) {
        if (!isUiReadyForPrompts ||
            !isAppForeground ||
            !notificationPromptSettled ||
            !instantBackgroundAlertsEnabled
        ) {
            return@LaunchedEffect
        }
        if (batteryOptimizationPrompted == null || autoStartSetupCompleted == null || autoStartPromptDismissed == null) {
            return@LaunchedEffect
        }
        delay(350L)
        if (!batteryOptimizationIgnored && batteryOptimizationPrompted == false) {
            onMarkBatteryOptimizationPrompted(true)
            val directIntent = BatteryAndAutoStartHelper.resolveDirectBatteryWhitelistIntent(context)
            if (directIntent != null) {
                runCatching { batteryOptimizationLauncher.launch(directIntent) }
                    .onFailure { showBackgroundSetupDialog = true }
            } else {
                showBackgroundSetupDialog = true
            }
        } else if (hasAutoStartSettings && autoStartSetupCompleted == false && autoStartPromptDismissed == false) {
            showBackgroundSetupDialog = true
        }
    }

    LaunchedEffect(activeChatConversationId) {
        val openConvId = activeChatConversationId
        if (!openConvId.isNullOrBlank()) {
            FaizoNotificationHelper.cancelConversationNotifications(context.applicationContext, openConvId)
        }
    }

    val isCallServiceRunning by com.example.data.media.FaizoCallForegroundService.isCallServiceRunning.collectAsStateWithLifecycle()
    val isInActiveCall = visibleIncomingCallConversation != null || isCallServiceRunning

    LaunchedEffect(
        isAppForeground,
        activeChatConversationId,
        quietFocusEnabled,
        isInActiveCall,
    ) {
        FaizoNotificationHelper.updateForegroundState(
            isForeground = isAppForeground,
            activeConversationId = activeChatConversationId,
            quietFocus = quietFocusEnabled,
            inCall = isInActiveCall,
        )
    }

    LaunchedEffect(
        uid,
        isAppForeground,
        notificationsEnabled,
        instantBackgroundAlertsEnabled,
        appLanguage,
    ) {
        val appCtx = context.applicationContext
        if (notificationsEnabled) {
            FaizoBackgroundSyncJobService.schedule(appCtx)
        } else {
            FaizoBackgroundSyncJobService.cancel(appCtx)
        }
        if (!notificationsEnabled || !instantBackgroundAlertsEnabled) {
            FaizoBackgroundAlertService.stop(appCtx)
        } else if (isAppForeground) {
            FaizoBackgroundAlertService.start(appCtx, isBangla = appLanguage == AppLanguage.BANGLA)
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> isAppForeground = true
                Lifecycle.Event.ON_RESUME -> {
                    isAppForeground = true
                    notificationsEnabled = FaizoNotificationHelper.hasNotificationPermission(context)
                    messageChannelAudible = FaizoNotificationHelper.isMessageChannelAudible(context)
                    messageChannelHeadsUpEnabled = FaizoNotificationHelper.isMessageChannelHeadsUpEnabled(context)
                    batteryOptimizationIgnored = FaizoNotificationHelper.isIgnoringBatteryOptimizations(context)
                    fullScreenIntentAllowed = checkFullScreenIntentAllowed()
                }
                Lifecycle.Event.ON_STOP -> {
                    isAppForeground = false
                    isLockedFolderUnlocked = false
                    unlockedLockedChatIds = emptySet()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var inlineAutoAcceptCall by remember { mutableStateOf<Pair<String, String>?>(null) }
    var inlineOpenCall by remember { mutableStateOf<Triple<String, String, Int>?>(null) }

    LaunchedEffect(activeChatConversationId) {
        val currentOpen = activeChatConversationId
        if (inlineAutoAcceptCall != null && inlineAutoAcceptCall?.first != currentOpen) {
            inlineAutoAcceptCall = null
        }
        if (inlineOpenCall != null && inlineOpenCall?.first != currentOpen) {
            inlineOpenCall = null
        }
    }

    // Handle deep links from notifications
    LaunchedEffect(deepLinkConversationId, deepLinkAutoAcceptCallId, deepLinkOpenCallId, deepLinkOpenCallSeq, activeChatConversationId) {
        val targetId = deepLinkConversationId
        if (!targetId.isNullOrBlank()) {
            if (activeChatConversationId == targetId) {
                if (!deepLinkAutoAcceptCallId.isNullOrBlank()) {
                    inlineAutoAcceptCall = targetId to deepLinkAutoAcceptCallId
                }
                if (!deepLinkOpenCallId.isNullOrBlank()) {
                    inlineOpenCall = Triple(targetId, deepLinkOpenCallId, deepLinkOpenCallSeq)
                }
            } else {
                inlineAutoAcceptCall = null
                inlineOpenCall = null
                navController.navigate(
                    chatDetailRoute(
                        conversationId = targetId,
                        autoAcceptCallId = deepLinkAutoAcceptCallId,
                        openCallId = deepLinkOpenCallId,
                        openCallSeq = deepLinkOpenCallSeq,
                    )
                ) {
                    if (activeChatConversationId != null) {
                        popUpTo(ROUTE_CHAT_DETAIL) { inclusive = true }
                    }
                    launchSingleTop = true
                }
            }
            onDeepLinkConsumed()
        }
    }

    // Global incoming call ringtone + OS call notification
    val globalRingtoneController = remember(context) {
        VoiceCallAudioController(context.applicationContext)
    }
    var lastNotifiedCallId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(visibleIncomingCallConversation, deepLinkAutoAcceptCallId) {
        onCallLockScreenStateChange(
            visibleIncomingCallConversation != null || !deepLinkAutoAcceptCallId.isNullOrBlank()
        )
    }

    LaunchedEffect(visibleIncomingCallConversation, activeChatConversationId, isAppForeground, appLanguage) {
        val incoming = visibleIncomingCallConversation
        val callId = incoming?.activeCallId
        val isBangla = appLanguage == AppLanguage.BANGLA
        if (incoming != null && !callId.isNullOrBlank()) {
            if (activeChatConversationId != incoming.id) {
                globalRingtoneController.startIncomingRingtone()
            } else {
                globalRingtoneController.stopRingtone()
            }

            if (callId != lastNotifiedCallId &&
                (!isAppForeground || activeChatConversationId != incoming.id)
            ) {
                lastNotifiedCallId = callId
                FaizoNotificationHelper.showIncomingCallNotification(
                    context = context.applicationContext,
                    conversationId = incoming.id,
                    callId = callId,
                    callerName = incoming.activeCallCallerName.orEmpty().ifBlank { incoming.displayTitle(uid, isBangla) },
                    isVideo = incoming.hasIncomingVideoCall(),
                    isBangla = isBangla,
                )
            }
        } else {
            globalRingtoneController.stopRingtone()
            lastNotifiedCallId?.let { previousCallId ->
                FaizoNotificationHelper.cancelCallNotification(context.applicationContext, previousCallId)
            }
            lastNotifiedCallId = null
        }
    }

    DisposableEffect(globalRingtoneController) {
        onDispose {
            globalRingtoneController.stopRingtone()
        }
    }

    ConversationNotificationWatcher(
        chatsVm = chatsVm,
        currentUser = currentUser,
        activeChatConversationId = activeChatConversationId,
        isAppForeground = isAppForeground,
        quietFocusEnabled = quietFocusEnabled,
        isInActiveCall = isInActiveCall,
        appLanguage = appLanguage,
    )

    val scheduledChanges by ScheduledMessagesStore.changes.collectAsStateWithLifecycle()
    LaunchedEffect(uid, scheduledChanges) {
        while (true) {
            if (Firebase.auth.currentUser?.uid == uid) {
                val due = ScheduledMessagesStore.dueItemsForUser(context.applicationContext, uid)
                due.forEach { item ->
                    val claimed = ScheduledMessagesStore.tryClaimInFlight(
                        context = context.applicationContext,
                        userId = uid,
                        itemId = item.id,
                    ) ?: return@forEach
                    try {
                        val sent = repository.sendScheduledMessage(
                            conversationId = claimed.conversationId,
                            senderName = claimed.senderName,
                            rawText = claimed.text,
                            clientMessageId = "sched_${claimed.id}",
                        )
                        if (sent.isSuccess) {
                            ScheduledMessagesStore.remove(context.applicationContext, uid, claimed.id)
                        }
                    } finally {
                        ScheduledMessagesStore.releaseInFlight(claimed.id)
                    }
                }
            }
            delay(15_000L)
        }
    }

    val openConversation: (String) -> Unit = { convId ->
        navController.navigate(chatDetailRoute(convId))
    }

    val openConversationMessage: (String, String) -> Unit = { convId, msgId ->
        navController.navigate(chatDetailRoute(convId, highlightMessageId = msgId))
    }

    val isTopLevelRoute = currentRoute == ROUTE_HOME || currentRoute == ROUTE_CHATS || currentRoute == ROUTE_PROFILE

    val navigateTopTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideScreen && isTopLevelRoute) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    Spacer(Modifier.height(16.dp))
                    NavigationRailItem(
                        selected = currentRoute == ROUTE_HOME,
                        onClick = { navigateTopTab(ROUTE_HOME) },
                        icon = {
                            Icon(
                                if (currentRoute == ROUTE_HOME) Icons.Filled.Home else Icons.Outlined.Home,
                                contentDescription = strings.tabHome,
                            )
                        },
                        label = { Text(strings.tabHome) },
                        modifier = Modifier.testTag("tab_home"),
                    )
                    NavigationRailItem(
                        selected = currentRoute == ROUTE_CHATS,
                        onClick = { navigateTopTab(ROUTE_CHATS) },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (totalUnread > 0) {
                                        Badge { Text(if (totalUnread > 99) "99+" else totalUnread.toString()) }
                                    }
                                }
                            ) {
                                Icon(
                                    if (currentRoute == ROUTE_CHATS) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = strings.tabChats,
                                )
                            }
                        },
                        label = { Text(strings.tabChats) },
                        modifier = Modifier.testTag("tab_chats"),
                    )
                    NavigationRailItem(
                        selected = currentRoute == ROUTE_PROFILE,
                        onClick = { navigateTopTab(ROUTE_PROFILE) },
                        icon = {
                            Icon(
                                if (currentRoute == ROUTE_PROFILE) Icons.Filled.Person else Icons.Outlined.Person,
                                contentDescription = strings.tabProfile,
                            )
                        },
                        label = { Text(strings.tabProfile) },
                        modifier = Modifier.testTag("tab_profile"),
                    )
                }
            }

            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    if (isTopLevelRoute) {
                        Column {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.background,
                                ),
                                title = {
                                    val headerTitle = when (currentRoute) {
                                        ROUTE_HOME -> strings.appTitle
                                        ROUTE_CHATS -> strings.tabChats
                                        ROUTE_PROFILE -> strings.tabProfile
                                        else -> strings.appTitle
                                    }
                                    Text(
                                        text = headerTitle,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                },
                            )
                            OfflineBannerHost()
                        }
                    }
                },
                bottomBar = {
                    if (!isWideScreen && isTopLevelRoute) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 3.dp,
                        ) {
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_HOME,
                                onClick = { navigateTopTab(ROUTE_HOME) },
                                icon = {
                                    Icon(
                                        if (currentRoute == ROUTE_HOME) Icons.Filled.Home else Icons.Outlined.Home,
                                        contentDescription = strings.tabHome,
                                    )
                                },
                                label = { Text(strings.tabHome) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag("tab_home"),
                            )
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_CHATS,
                                onClick = { navigateTopTab(ROUTE_CHATS) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (totalUnread > 0) {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.secondary,
                                                    contentColor = MaterialTheme.colorScheme.onSecondary,
                                                ) {
                                                    Text(if (totalUnread > 99) "99+" else totalUnread.toString())
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            if (currentRoute == ROUTE_CHATS) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                                            contentDescription = strings.tabChats,
                                        )
                                    }
                                },
                                label = { Text(strings.tabChats) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag("tab_chats"),
                            )
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_PROFILE,
                                onClick = { navigateTopTab(ROUTE_PROFILE) },
                                icon = {
                                    Icon(
                                        if (currentRoute == ROUTE_PROFILE) Icons.Filled.Person else Icons.Outlined.Person,
                                        contentDescription = strings.tabProfile,
                                    )
                                },
                                label = { Text(strings.tabProfile) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag("tab_profile"),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HOME,
                    enterTransition = { fadeIn(animationSpec = tween(durationMillis = 140)) },
                    exitTransition = { fadeOut(animationSpec = tween(durationMillis = 110)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(durationMillis = 140)) },
                    popExitTransition = { fadeOut(animationSpec = tween(durationMillis = 110)) },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    composable(ROUTE_HOME) {
                        HomeScreen(
                            user = currentUser,
                            unreadCount = totalUnread,
                            onOpenGroupChats = { showCreateGroupSheet = true },
                            onOpenFindFriends = { showFindFriendsSheet = true },
                            onOpenInviteOthers = { showInviteSheet = true },
                            onOpenChatsTab = { navigateTopTab(ROUTE_CHATS) },
                            onOpenNearbyWalkie = {
                                navController.navigate(ROUTE_NEARBY_WALKIE) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenSavedVault = {
                                navController.navigate(ROUTE_SAVED_VAULT) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenMyQr = { showMyQrDialog = true },
                            onOpenScanQr = { showQrScannerDialog = true },
                        )
                    }

                    composable(ROUTE_NEARBY_WALKIE) {
                        NearbyWalkieTalkieScreen(
                            currentUser = currentUser,
                            onNavigateBack = { navController.popBackStack() },
                        )
                    }

                    composable(ROUTE_SAVED_VAULT) {
                        SavedNotesScreen(
                            repository = repository,
                            currentUserId = uid,
                            onNavigateBack = { navController.popBackStack() },
                        )
                    }

                    composable(ROUTE_CHATS) {
                        ChatListScreen(
                            viewModel = chatsVm,
                            currentUserId = uid,
                            lockedConversationIds = lockedConversationIds,
                            isLockedFolderUnlocked = isLockedFolderUnlocked,
                            onUnlockLockedFolderClick = {
                                requestChatLockAuth(false) { isLockedFolderUnlocked = true }
                            },
                            onRelockFolderClick = {
                                isLockedFolderUnlocked = false
                                unlockedLockedChatIds = emptySet()
                            },
                            onChangeChatPinClick = {
                                requestChatLockAuth(true) {}
                            },
                            onToggleLockConversation = handleToggleChatLock,
                            onConversationClick = openConversation,
                            onSearchMessageClick = openConversationMessage,
                            onNewChatClick = { showChooserSheet = true },
                            onFindFriendsClick = { showFindFriendsSheet = true },
                            onCreateGroupClick = { showCreateGroupSheet = true },
                            onOpenSavedVault = {
                                navController.navigate(ROUTE_SAVED_VAULT) {
                                    launchSingleTop = true
                                }
                            },
                        )
                    }

                    composable(ROUTE_PROFILE) {
                        val blockedUserNames = if (currentUser.blockedUids.isEmpty()) {
                            emptyMap()
                        } else {
                            val profileConvs by chatsVm.rawConversationsList.collectAsStateWithLifecycle()
                            remember(currentUser.blockedUids, profileConvs, contactsState) {
                                val contactMap = (contactsState as? UiState.Success)?.data
                                    ?.associate { it.contactUid to it.name }
                                    .orEmpty()
                                val memberMap = buildMap<String, String> {
                                    profileConvs.forEach { conv ->
                                        conv.memberNames.forEach { (mUid, mName) ->
                                            if (mName.isNotBlank()) put(mUid, mName)
                                        }
                                    }
                                }
                                currentUser.blockedUids.associateWith { blockedUid ->
                                    contactMap[blockedUid] ?: memberMap[blockedUid] ?: ""
                                }
                            }
                        }
                        ProfileScreen(
                            user = currentUser,
                            themeMode = themeMode,
                            appLanguage = appLanguage,
                            notificationsEnabled = notificationsEnabled,
                            messageChannelAudible = messageChannelAudible,
                            messageChannelHeadsUpEnabled = messageChannelHeadsUpEnabled,
                            batteryOptimizationIgnored = batteryOptimizationIgnored,
                            instantBackgroundAlertsEnabled = instantBackgroundAlertsEnabled,
                            hasAutoStartSettings = hasAutoStartSettings,
                            autoStartSetupCompleted = autoStartSetupCompleted == true,
                            oemBrandLabel = oemBrandLabel,
                            fullScreenIntentAllowed = fullScreenIntentAllowed,
                            appLockEnabled = appLockEnabled,
                            screenshotProtectionEnabled = screenshotProtectionEnabled,
                            shakeToHideEnabled = shakeToHideEnabled,
                            biometricStatusMessage = biometricStatusMessage,
                            isSavingProfile = isSavingProfile,
                            isDeletingAccount = isDeletingAccount,
                            requiresRecentLoginForDelete = requiresRecentLoginForDelete,
                            profileMessage = profileMessage,
                            blockedUserNames = blockedUserNames,
                            onThemeModeChange = onThemeModeChange,
                            onAppLanguageChange = onAppLanguageChange,
                            onRequestNotificationPermission = requestNotificationsOrOpenSettings,
                            onTestNotificationSound = {
                                FaizoNotificationHelper.ensureChannels(context.applicationContext)
                                FaizoNotificationHelper.showMessageNotification(
                                    context = context.applicationContext,
                                    conversationId = "test_sound_preview",
                                    title = "FaizoWorld",
                                    previewText = strings.testNotificationSentBody,
                                    isBangla = appLanguage == AppLanguage.BANGLA,
                                    inAppForeground = false,
                                )
                                if (!FaizoNotificationHelper.isMessageChannelAudible(context.applicationContext)) {
                                    FaizoNotificationHelper.playIncomingMessageTone(
                                        context.applicationContext,
                                        forceBypassDebounce = true,
                                    )
                                }
                            },
                            onRequestFullScreenIntentPermission = openFullScreenIntentSettings,
                            onOpenBatteryOptimizationSettings = openBatteryOptimizationSettings,
                            onOpenAutoStartSettings = openAutoStartSettings,
                            onToggleInstantBackgroundAlerts = onToggleInstantBackgroundAlerts,
                            onToggleAppLock = onToggleAppLock,
                            onToggleScreenshotProtection = onToggleScreenshotProtection,
                            onToggleShakeToHide = onToggleShakeToHide,
                            onPreviewPanicDecoy = {
                                isLockedFolderUnlocked = false
                                unlockedLockedChatIds = emptySet()
                                isPanicDecoyActive = true
                            },
                            onPinHomeWidgetClick = {
                                FaizoHomeWidgetStore.updateCacheAndRefresh(
                                    context = context,
                                    unreadCount = totalUnread,
                                    isBangla = appLanguage == AppLanguage.BANGLA,
                                    isPrivacyLocked = isPanicDecoyActive,
                                )
                                if (FaizoHomeWidgetProvider.requestPinWidget(context)) {
                                    strings.homeWidgetPinnedNotice
                                } else {
                                    strings.homeWidgetUnsupportedNotice
                                }
                            },
                            onDismissBiometricStatus = onDismissBiometricStatus,
                            onUpdateAvatar = onUpdateAvatar,
                            onRemoveAvatar = onRemoveAvatar,
                            onUnblockUser = { targetUid -> onSetUserBlocked(targetUid, false) },
                            onSaveProfileEdits = onSaveProfileEdits,
                            onSaveBio = onSaveBio,
                            onToggleOnlinePrivacy = onToggleOnlinePrivacy,
                            onDismissProfileMessage = onDismissProfileMessage,
                            onLogoutClick = onLogoutClick,
                            onDeleteAccountClick = onDeleteAccountClick,
                            onDismissRecentLoginPrompt = onDismissRecentLoginPrompt,
                        )
                    }

                    composable(
                        route = ROUTE_CHAT_DETAIL,
                        arguments = listOf(
                            navArgument("conversationId") { type = NavType.StringType },
                            navArgument("highlightMessageId") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            navArgument("autoAcceptCallId") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            navArgument("openCallId") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            navArgument("openCallSeq") {
                                type = NavType.IntType
                                defaultValue = 0
                            },
                        ),
                    ) { entry ->
                        val conversationId = entry.arguments?.getString("conversationId").orEmpty()
                        val highlightMessageId = entry.arguments?.getString("highlightMessageId")
                        val autoAcceptCallId = entry.arguments?.getString("autoAcceptCallId")
                        val openCallId = entry.arguments?.getString("openCallId")
                        val openCallSeq = entry.arguments?.getInt("openCallSeq") ?: 0
                        val detailVm: ChatDetailViewModel = viewModel(
                            key = "chat_detail_${uid}_$conversationId",
                            factory = viewModelFactory {
                                initializer {
                                    val app = checkNotNull(this[APPLICATION_KEY])
                                    ChatDetailViewModel(
                                        repository = FaizoRepository(app.applicationContext),
                                        aiHelper = AiChatHelperRepository(),
                                        conversationId = conversationId,
                                        currentUserId = uid,
                                        appContext = app.applicationContext,
                                    )
                                }
                            },
                        )
                        val isThisChatLocked = conversationId in lockedConversationIds
                        val isThisChatUnlocked = !isThisChatLocked ||
                            isLockedFolderUnlocked ||
                            conversationId in unlockedLockedChatIds
                        val matchedInlineOpen = inlineOpenCall?.takeIf { it.first == conversationId }
                        val effectiveAutoAcceptCallId = inlineAutoAcceptCall
                            ?.takeIf { it.first == conversationId }
                            ?.second
                            ?: autoAcceptCallId
                        val effectiveOpenCallId = matchedInlineOpen?.second ?: openCallId
                        val effectiveOpenCallSeq = matchedInlineOpen?.third ?: openCallSeq
                        ChatScreen(
                            viewModel = detailVm,
                            currentUser = currentUser,
                            getAllConversations = { chatsVm.rawConversationsList.value },
                            quietFocusEnabled = quietFocusEnabled,
                            initialHighlightMessageId = highlightMessageId,
                            autoAcceptCallId = effectiveAutoAcceptCallId,
                            openCallId = effectiveOpenCallId,
                            openCallSeq = effectiveOpenCallSeq,
                            isChatLocked = isThisChatLocked,
                            isChatSessionUnlocked = isThisChatUnlocked,
                            onRequestUnlockChat = {
                                requestChatLockAuth(false) {
                                    unlockedLockedChatIds = unlockedLockedChatIds + conversationId
                                }
                            },
                            onToggleChatLock = { shouldLock ->
                                handleToggleChatLock(conversationId, shouldLock)
                            },
                            onToggleQuietFocus = onToggleQuietFocus,
                            onSetUserBlocked = onSetUserBlocked,
                            onNavigateBack = { navController.popBackStack() },
                        )
                    }
                }
            }
        }

        val inAppBanner by FaizoNotificationHelper.inAppBanners.collectAsStateWithLifecycle()
        val incoming = visibleIncomingCallConversation
        val showIncomingCallBanner = incoming != null && activeChatConversationId != incoming.id

        InAppMessageBannerHost(
            banner = if (showIncomingCallBanner) null else inAppBanner,
            onOpen = { convId ->
                FaizoNotificationHelper.dismissInAppBanner()
                if (convId != "test_sound_preview" && convId != activeChatConversationId) {
                    openConversation(convId)
                }
            },
            onDismiss = { ts -> FaizoNotificationHelper.dismissInAppBanner(ts) },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding(),
        )

        // Global incoming voice / video call banner visible across Home, Chats, Profile, and other chats
        if (incoming != null && activeChatConversationId != incoming.id) {
            val isBangla = appLanguage == AppLanguage.BANGLA
            GlobalIncomingCallOverlay(
                callerName = incoming.activeCallCallerName.orEmpty().ifBlank { incoming.displayTitle(uid, isBangla) },
                conversationTitle = incoming.displayTitle(uid, isBangla),
                isVideo = incoming.hasIncomingVideoCall(),
                onAccept = {
                    globalRingtoneController.stopRingtone()
                    onRequestUnlockForCall()
                    val callId = incoming.activeCallId
                    if (!callId.isNullOrBlank()) {
                        FaizoNotificationHelper.cancelCallNotification(context.applicationContext, callId)
                    }
                    navController.navigate(
                        chatDetailRoute(
                            conversationId = incoming.id,
                            autoAcceptCallId = callId,
                        )
                    ) {
                        launchSingleTop = true
                    }
                },
                onDecline = {
                    globalRingtoneController.stopRingtone()
                    incoming.activeCallId?.let { callId ->
                        FaizoNotificationHelper.cancelCallNotification(context.applicationContext, callId)
                    }
                    chatsVm.declineIncomingCall(incoming, currentUser.name)
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .safeDrawingPadding(),
            )
        }

        if (isPanicDecoyActive) {
            PanicDecoyOverlay(
                onExitDecoy = {
                    isPanicDecoyActive = false
                    shakeDetector.reset()
                },
            )
        }
    }

    if (showChooserSheet) {
        NewChatChooserSheet(
            onDismiss = { showChooserSheet = false },
            onSelectFindFriends = { showFindFriendsSheet = true },
            onSelectCreateGroup = { showCreateGroupSheet = true },
        )
    }

    if (showFindFriendsSheet) {
        FindFriendsSheet(
            currentUser = currentUser,
            searchQuery = friendSearchQuery,
            lookupState = lookupState,
            contactsState = contactsState,
            isCreatingChat = isCreatingChat,
            creationError = creationError,
            onQueryChange = discoveryVm::updateSearchQuery,
            onSearchClick = discoveryVm::searchFriend,
            onStartChatWithFound = {
                val found = (lookupState as? FriendLookupState.Found)?.user
                if (found != null) {
                    discoveryVm.startDirectChat(currentUser, found) { convId ->
                        showFindFriendsSheet = false
                        openConversation(convId)
                    }
                }
            },
            onStartChatWithContact = { contact ->
                discoveryVm.startDirectChatFromContact(currentUser, contact) { convId ->
                    showFindFriendsSheet = false
                    openConversation(convId)
                }
            },
            onRemoveContact = { contact ->
                discoveryVm.removeSavedContact(contact.contactUid)
            },
            onOpenMyQr = {
                showFindFriendsSheet = false
                showMyQrDialog = true
            },
            onOpenScanQr = {
                showFindFriendsSheet = false
                showQrScannerDialog = true
            },
            onDismiss = {
                discoveryVm.resetCreationError()
                showFindFriendsSheet = false
            },
        )
    }

    if (showCreateGroupSheet) {
        CreateGroupSheet(
            contactsState = contactsState,
            isCreating = isCreatingChat,
            errorMessage = creationError,
            onCreateGroup = { title, selected ->
                discoveryVm.createGroupChat(currentUser, title, selected) { convId ->
                    showCreateGroupSheet = false
                    openConversation(convId)
                }
            },
            onOpenFindFriendsFirst = { showFindFriendsSheet = true },
            onDismiss = {
                discoveryVm.resetCreationError()
                showCreateGroupSheet = false
            },
        )
    }

    if (showInviteSheet) {
        InviteOthersSheet(
            user = currentUser,
            onDismiss = { showInviteSheet = false },
        )
    }

    if (showMyQrDialog) {
        MyQrCodeDialog(
            user = currentUser,
            onOpenScanner = {
                showMyQrDialog = false
                showQrScannerDialog = true
            },
            onDismiss = { showMyQrDialog = false },
        )
    }

    if (showQrScannerDialog) {
        QrScannerDialog(
            onQrPayloadDetected = { payload ->
                showQrScannerDialog = false
                if (payload.uid == uid) {
                    showMyQrDialog = true
                } else {
                    discoveryVm.lookupFromQrPayload(payload)
                    showFindFriendsSheet = true
                }
            },
            onInvalidQr = { message ->
                qrScanNotice = message
            },
            onDismiss = { showQrScannerDialog = false },
        )
    }

    val activePinPrompt = pendingPinDialog
    if (activePinPrompt != null) {
        val (pinMode, onPinAuthSuccess) = activePinPrompt
        ChatPinDialog(
            mode = pinMode,
            canUseBiometric = pinMode == ChatPinMode.VERIFY && canUseBiometricForChatLock && context.findFragmentActivity() != null,
            onUseBiometricClick = {
                val activity = context.findFragmentActivity()
                if (activity != null) {
                    pendingPinDialog = null
                    BiometricLockHelper.launchPrompt(
                        activity = activity,
                        title = strings.lockedChatsFolderTitle,
                        subtitle = strings.lockedFolderSubtitle,
                        onAuthenticated = onPinAuthSuccess,
                        onError = {
                            pendingPinDialog = ChatPinMode.VERIFY to onPinAuthSuccess
                        },
                    )
                }
            },
            onDismiss = { pendingPinDialog = null },
            onVerifyPin = { entered ->
                val expected = chatLockPinHash
                val ok = !expected.isNullOrBlank() && ThemePreferencesRepository.hashChatPin(entered) == expected
                if (ok) {
                    pendingPinDialog = null
                    onPinAuthSuccess()
                }
                ok
            },
            onSetupPin = { newPin ->
                onSaveChatLockPin(newPin)
                pendingPinDialog = null
                onPinAuthSuccess()
            },
        )
    }

    val pendingQrNotice = qrScanNotice
    if (!pendingQrNotice.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = { qrScanNotice = null },
            title = { Text(strings.scanQrTitle) },
            text = { Text(pendingQrNotice) },
            confirmButton = {
                TextButton(onClick = { qrScanNotice = null }) {
                    Text(strings.okLabel)
                }
            },
        )
    }

    if (showBackgroundSetupDialog) {
        BackgroundAlertSetupDialog(
            batteryOptimizationIgnored = batteryOptimizationIgnored,
            hasAutoStartSettings = hasAutoStartSettings,
            oemBrandLabel = oemBrandLabel,
            onAllowBatteryClick = openBatteryOptimizationSettings,
            onOpenAutoStartClick = {
                showBackgroundSetupDialog = false
                openAutoStartSettings()
            },
            onDismiss = {
                showBackgroundSetupDialog = false
                onMarkBatteryOptimizationPrompted(true)
                if (hasAutoStartSettings) {
                    onMarkAutoStartPromptDismissed(true)
                }
            },
        )
    }
}

@Composable
private fun BackgroundAlertSetupDialog(
    batteryOptimizationIgnored: Boolean,
    hasAutoStartSettings: Boolean,
    oemBrandLabel: String,
    onAllowBatteryClick: () -> Unit,
    onOpenAutoStartClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = strings.bgSetupDialogTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = strings.bgSetupDialogBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (batteryOptimizationIgnored) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.BatteryChargingFull
                                },
                                contentDescription = null,
                                tint = if (batteryOptimizationIgnored) {
                                    Color(0xFF10B981)
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = strings.bgSetupBatteryStepTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = if (batteryOptimizationIgnored) {
                                strings.bgSetupBatteryAllowedLabel
                            } else {
                                strings.bgSetupBatteryNeededLabel
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!batteryOptimizationIgnored) {
                            OutlinedButton(
                                onClick = onAllowBatteryClick,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("dialog_allow_battery_button"),
                            ) {
                                Text(strings.allowUnrestrictedBatteryBtn)
                            }
                        }
                    }
                }

                if (hasAutoStartSettings) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "${strings.bgSetupAutoStartStepTitle} ($oemBrandLabel)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = strings.bgSetupAutoStartGuide,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = onOpenAutoStartClick,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("dialog_open_autostart_button"),
                            ) {
                                Text(strings.openAutoStartBtn)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!hasAutoStartSettings) {
                Button(
                    onClick = if (!batteryOptimizationIgnored) onAllowBatteryClick else onDismiss,
                    modifier = Modifier.testTag("dialog_bg_setup_confirm"),
                ) {
                    Text(
                        if (!batteryOptimizationIgnored) {
                            strings.allowUnrestrictedBatteryBtn
                        } else {
                            strings.bgSetupDoneBtn
                        },
                    )
                }
            } else {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dialog_bg_setup_done"),
                ) {
                    Text(strings.bgSetupDoneBtn)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dialog_bg_setup_later"),
            ) {
                Text(strings.bgSetupLaterBtn)
            }
        },
    )
}

@Composable
private fun BiometricLockGateOverlay(
    onUnlocked: () -> Unit,
) {
    val context = LocalContext.current
    val strings = rememberAppStrings()
    var authError by remember { mutableStateOf<String?>(null) }

    val launchUnlock: () -> Unit = {
        val activity = context.findFragmentActivity()
        if (activity != null && BiometricLockHelper.canAuthenticate(context)) {
            BiometricLockHelper.launchPrompt(
                activity = activity,
                title = strings.appLockedTitle,
                subtitle = strings.appLockedSubtitle,
                onAuthenticated = {
                    authError = null
                    onUnlocked()
                },
                onError = { err ->
                    authError = err
                },
            )
        } else {
            onUnlocked()
        }
    }

    LaunchedEffect(Unit) {
        launchUnlock()
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("biometric_lock_overlay"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Fingerprint,
                    contentDescription = strings.appLockedTitle,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp),
                )
                Text(
                    text = strings.appLockedTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = strings.appLockedSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (!authError.isNullOrBlank()) {
                    Text(
                        text = authError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = launchUnlock,
                    modifier = Modifier.testTag("biometric_unlock_button"),
                ) {
                    Text(strings.unlockAppButton)
                }
            }
        }
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

@Composable
private fun OfflineBannerHost() {
    val appContext = LocalContext.current.applicationContext
    val connectivityObserver = remember(appContext) { NetworkConnectivityObserver(appContext) }
    DisposableEffect(connectivityObserver) {
        connectivityObserver.start()
        onDispose { connectivityObserver.stop() }
    }
    val isOnline by connectivityObserver.isOnline.collectAsStateWithLifecycle()
    OfflineConnectivityBanner(isOnline = isOnline)
}

@Composable
private fun ConversationNotificationWatcher(
    chatsVm: com.example.ui.viewmodel.ChatsViewModel,
    currentUser: UserProfile,
    activeChatConversationId: String?,
    isAppForeground: Boolean,
    quietFocusEnabled: Boolean,
    isInActiveCall: Boolean,
    appLanguage: AppLanguage,
) {
    val context = LocalContext.current.applicationContext
    val uid = currentUser.uid
    val latestUser by rememberUpdatedState(currentUser)
    val latestActiveChatId by rememberUpdatedState(activeChatConversationId)
    val latestIsForeground by rememberUpdatedState(isAppForeground)
    val latestQuietFocus by rememberUpdatedState(quietFocusEnabled)
    val latestInCall by rememberUpdatedState(isInActiveCall)
    val latestLanguage by rememberUpdatedState(appLanguage)

    val seenMessageTimestamps = remember(uid) { mutableMapOf<String, Long>() }

    LaunchedEffect(chatsVm, uid) {
        var hasSeededConversations = false
        combine(
            chatsVm.hasLoadedConversations,
            chatsVm.rawConversationsList,
        ) { loaded, conversations -> loaded to conversations }
            .collect { (loaded, rawConversations) ->
                if (!loaded) return@collect
                if (!hasSeededConversations) {
                    val seedMap = mutableMapOf<String, Long>()
                    rawConversations.forEach { conv ->
                        val ts = conv.lastMessageAt?.toDate()?.time ?: 0L
                        seenMessageTimestamps[conv.id] = ts
                        if (ts > 0L) seedMap[conv.id] = ts
                    }
                    FaizoNotificationHelper.recordNotifiedTimestampsBatch(context, uid, seedMap)
                    hasSeededConversations = true
                    return@collect
                }

                val userSnapshot = latestUser
                val foreground = latestIsForeground
                val openChatId = latestActiveChatId
                val quietFocus = latestQuietFocus
                val inCall = latestInCall
                val isBangla = latestLanguage == AppLanguage.BANGLA

                rawConversations.forEach { conv ->
                    val msgTime = conv.lastMessageAt?.toDate()?.time ?: 0L
                    val previousTime = seenMessageTimestamps[conv.id] ?: 0L
                    if (msgTime > previousTime) {
                        seenMessageTimestamps[conv.id] = msgTime
                        FaizoNotificationHelper.recordNotifiedTimestamp(context, uid, conv.id, msgTime)
                        val isBlockedSender = userSnapshot.hasBlocked(conv.lastMessageSenderId) ||
                            (!conv.isGroup() && userSnapshot.hasBlocked(conv.directPartnerUid(uid)))
                        val shouldShowOsNotification = shouldNotifyInAppMessage(
                            conversation = conv,
                            currentUserId = uid,
                            isAppForeground = foreground,
                            activeChatConversationId = openChatId,
                            isBlockedSender = isBlockedSender,
                        )
                        val shouldPlaySound = shouldPlayInAppMessageSound(
                            conversation = conv,
                            currentUserId = uid,
                            quietFocusEnabled = quietFocus,
                            isBlockedSender = isBlockedSender,
                        )

                        if (shouldShowOsNotification) {
                            val senderFirst = conv.memberNames[conv.lastMessageSenderId]
                                ?.trim()
                                ?.substringBefore(" ")
                                .orEmpty()
                            val preview = if (conv.isGroup() && senderFirst.isNotBlank()) {
                                "$senderFirst: ${conv.lastMessageText}"
                            } else {
                                conv.lastMessageText
                            }
                            FaizoNotificationHelper.showMessageNotification(
                                context = context,
                                conversationId = conv.id,
                                title = conv.displayTitle(uid, isBangla),
                                previewText = preview,
                                isBangla = isBangla,
                                inAppForeground = shouldPostSilentOsNotification(quietFocus, inCall),
                                messageTimestampMillis = msgTime,
                                dedupKey = if (msgTime > 0L) "msg_${conv.id}_$msgTime" else null,
                            )
                        }
                        if (shouldManuallyPlayInAppTone(
                                isAppForeground = foreground,
                                shouldPlaySound = shouldPlaySound,
                                isInActiveCall = inCall,
                                didShowOsNotification = shouldShowOsNotification,
                                isOsChannelAudible = FaizoNotificationHelper.isMessageChannelAudible(context),
                            )
                        ) {
                            FaizoNotificationHelper.playIncomingMessageTone(context)
                        }
                    }
                }
            }
    }
}

@Composable
private fun InAppMessageBannerHost(
    banner: InAppMessageBanner?,
    onOpen: (String) -> Unit,
    onDismiss: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    LaunchedEffect(banner?.timestampMillis) {
        val currentTs = banner?.timestampMillis ?: return@LaunchedEffect
        delay(4_200L)
        onDismiss(currentTs)
    }

    AnimatedVisibility(
        visible = banner != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(animationSpec = tween(220)),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(animationSpec = tween(180)),
        modifier = modifier,
    ) {
        if (banner != null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
                tonalElevation = 4.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                ),
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .clickable { onOpen(banner.conversationId) }
                    .testTag("in_app_heads_up_banner"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = banner.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = banner.previewText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (banner.conversationId != "test_sound_preview") {
                        TextButton(
                            onClick = { onOpen(banner.conversationId) },
                            modifier = Modifier.testTag("in_app_banner_open_button"),
                        ) {
                            Text(strings.inAppBannerOpenAction)
                        }
                    }
                    IconButton(
                        onClick = { onDismiss(banner.timestampMillis) },
                        modifier = Modifier.testTag("in_app_banner_dismiss_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.inAppBannerDismissDesc,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
