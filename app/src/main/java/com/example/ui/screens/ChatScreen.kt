package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HowToVote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.media.ChatImageCodec
import com.example.data.media.DeviceMediaKind
import com.example.data.media.DeviceSaveOutcome
import com.example.data.media.FaizoCallForegroundService
import com.example.data.media.MediaDeviceSaver
import com.example.data.media.NetworkConnectivityObserver
import com.example.data.media.VoiceCallAudioController
import com.example.data.media.VoiceNotePlayer
import com.example.data.media.VoiceNoteRecorder
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMood
import com.example.data.model.Conversation
import com.example.data.model.MessageType
import com.example.data.model.ReportReason
import com.example.data.model.UiState
import com.example.data.model.UserPresence
import com.example.data.model.UserProfile
import com.example.data.notifications.ScheduledMessageItem
import com.example.data.notifications.ScheduledMessagesStore
import com.example.ui.components.AnimatedTypingDots
import com.example.ui.components.AudioRoutePickerSheet
import com.example.ui.components.BanglishAssistPanel
import com.example.ui.components.BlankDoodleSketchDialog
import com.example.ui.components.ChatMoodPalette
import com.example.ui.components.ChatWrappedDialog
import com.example.ui.components.ConnectFourMessageContent
import com.example.ui.components.CountdownMessageContent
import com.example.ui.components.CreateCountdownDialog
import com.example.ui.components.CreatePollDialog
import com.example.ui.components.FileDocumentMessageContent
import com.example.ui.components.ForwardConversationPickerSheet
import com.example.ui.components.FullscreenPhotoDialog
import com.example.ui.components.FullscreenVideoPlayerDialog
import com.example.ui.components.InAppPdfViewerDialog
import com.example.ui.components.LinkifiedMessageText
import com.example.ui.components.LockedPrivacyOverlay
import com.example.ui.components.MediaCaptionPreviewDialog
import com.example.ui.components.MiniGamesPickerDialog
import com.example.ui.components.MoodSelectorSheet
import com.example.ui.components.OfflineConnectivityBanner
import com.example.ui.components.PendingMediaUploadBubble
import com.example.ui.components.PhotoDrawingEditorDialog
import com.example.ui.components.PhotoMessageContent
import com.example.ui.components.PollMessageContent
import com.example.ui.components.PresenceStatusDot
import com.example.ui.components.QuietFocusAndTempNoteBar
import com.example.ui.components.ReportAbuseDialog
import com.example.ui.components.RpsMessageContent
import com.example.ui.components.ScheduleMessageDialog
import com.example.ui.components.ScrollToBottomUnreadPill
import com.example.ui.components.SharedMediaGallerySheet
import com.example.ui.components.SoftElevatedCard
import com.example.ui.components.StarredMessagesSheet
import com.example.ui.components.ThreadAnchorBanner
import com.example.ui.components.TriviaQuizMessageContent
import com.example.ui.components.UserAvatar
import com.example.ui.components.VideoCallModalDialog
import com.example.ui.components.VideoMessageContent
import com.example.ui.components.VoiceCallBanner
import com.example.ui.components.VoiceCallModalDialog
import com.example.ui.components.VoiceChangerStudioDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import com.example.ui.components.VoiceNoteMessageContent
import com.example.ui.components.VoiceRecordingComposerBar
import com.example.ui.components.formatDuration
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.isMissedOrDeclinedCallLog
import com.example.ui.components.isPdfDocument
import com.example.ui.components.isVideoCallLog
import com.example.ui.components.localizedCallLogDisplay
import com.example.ui.components.rememberChatMoodPalette
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.rememberAppStrings
import com.example.ui.viewmodel.ChatDetailViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.webrtc.PeerConnection

private val ReactionOptions = listOf("❤️", "👍", "😂", "😲", "🔥", "🤲")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatDetailViewModel,
    currentUser: UserProfile,
    allConversations: List<Conversation> = emptyList(),
    getAllConversations: (() -> List<Conversation>)? = null,
    quietFocusEnabled: Boolean = false,
    initialHighlightMessageId: String? = null,
    autoAcceptCallId: String? = null,
    openCallId: String? = null,
    openCallSeq: Int = 0,
    isChatLocked: Boolean = false,
    isChatSessionUnlocked: Boolean = true,
    onRequestUnlockChat: () -> Unit = {},
    onToggleChatLock: (Boolean) -> Unit = {},
    onToggleQuietFocus: (Boolean) -> Unit = {},
    onSetUserBlocked: (targetUid: String, blocked: Boolean) -> Unit = { _, _ -> },
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val strings = rememberAppStrings()

    val convState by viewModel.conversationState.collectAsStateWithLifecycle()
    val visibleMessagesState by viewModel.visibleMessagesState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val hasMoreOlderMessages by viewModel.hasMoreOlderMessages.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCallState.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.CREATED)
    val callIceState by viewModel.callIceState.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.CREATED)
    val localVideoTrack by viewModel.localVideoTrack.collectAsStateWithLifecycle()
    val remoteVideoTrack by viewModel.remoteVideoTrack.collectAsStateWithLifecycle()
    val isCameraEnabled by viewModel.isCameraEnabled.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.CREATED)
    val isFrontCamera by viewModel.isFrontCamera.collectAsStateWithLifecycle()
    val activeCallEglContext by viewModel.activeCallEglContext.collectAsStateWithLifecycle()
    val isStartingCall by viewModel.isStartingCall.collectAsStateWithLifecycle()
    val connectedMeshPeerUids by viewModel.connectedMeshPeerUids.collectAsStateWithLifecycle()
    val savedContacts by viewModel.savedContacts.collectAsStateWithLifecycle()
    val isGroupSaving by viewModel.isGroupSaving.collectAsStateWithLifecycle()
    val pendingUploads by viewModel.pendingUploads.collectAsStateWithLifecycle()
    val isSubmittingReport by viewModel.isSubmittingReport.collectAsStateWithLifecycle()
    val actionNotice by viewModel.actionNotice.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()
    val translations by viewModel.translations.collectAsStateWithLifecycle()
    val translatingIds by viewModel.translatingIds.collectAsStateWithLifecycle()
    val isDetectingMood by viewModel.isDetectingMood.collectAsStateWithLifecycle()
    val peerPresenceMap by viewModel.peerPresenceMap.collectAsStateWithLifecycle()

    val conversation = (convState as? UiState.Success)?.data
    val partnerUid = conversation?.directPartnerUid(currentUser.uid)
    val isPeerBlocked = conversation != null && !conversation.isGroup() && currentUser.hasBlocked(partnerUid)
    val allMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    val allClearedVisibleMessages = (visibleMessagesState as? UiState.Success)?.data.orEmpty()
    val listState = rememberLazyListState()

    // Presence refreshes at 30s intervals; typing & temp-note countdowns are isolated in child composables
    var presenceNowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(conversation?.id) {
        while (true) {
            presenceNowMillis = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    var tempExpiryEpoch by remember { mutableIntStateOf(0) }
    val hasTempNotes = remember(allMessages, allClearedVisibleMessages) {
        allMessages.any { it.isTemporaryNote() } || allClearedVisibleMessages.any { it.isTemporaryNote() }
    }
    val nextTempDelaySeconds = remember(hasTempNotes, allMessages, allClearedVisibleMessages, tempExpiryEpoch) {
        if (!hasTempNotes) {
            null
        } else {
            val now = System.currentTimeMillis()
            var minRem = Long.MAX_VALUE
            for (m in allMessages) {
                if (m.isTemporaryNote()) {
                    val rem = m.remainingSeconds(now)
                    if (rem != null && rem > 0L && rem < minRem) minRem = rem
                }
            }
            for (m in allClearedVisibleMessages) {
                if (m.isTemporaryNote()) {
                    val rem = m.remainingSeconds(now)
                    if (rem != null && rem > 0L && rem < minRem) minRem = rem
                }
            }
            if (minRem == Long.MAX_VALUE) null else minRem
        }
    }
    LaunchedEffect(nextTempDelaySeconds, tempExpiryEpoch) {
        if (nextTempDelaySeconds != null) {
            delay((nextTempDelaySeconds * 1000L + 250L).coerceAtLeast(250L))
            tempExpiryEpoch++
        }
    }

    DisposableEffect(conversation?.id) {
        onDispose {
            viewModel.clearTypingStatus()
        }
    }

    val visibleMessages = remember(hasTempNotes, allMessages, tempExpiryEpoch) {
        if (!hasTempNotes) {
            allMessages
        } else {
            val now = System.currentTimeMillis()
            allMessages.filterNot { it.isTemporaryNote() && it.isExpired(now) }
        }
    }
    val fullNonExpiredMessages = remember(hasTempNotes, allClearedVisibleMessages, tempExpiryEpoch) {
        if (!hasTempNotes) {
            allClearedVisibleMessages
        } else {
            val now = System.currentTimeMillis()
            allClearedVisibleMessages.filterNot { it.isTemporaryNote() && it.isExpired(now) }
        }
    }

    val moodPalette = rememberChatMoodPalette(
        mood = conversation?.resolvedMood() ?: ChatMood.INDIGO_SKY,
        quietFocusEnabled = quietFocusEnabled,
    )

    // Media & connectivity helpers
    val voiceRecorder = remember(context) { VoiceNoteRecorder(context.applicationContext) }
    val voicePlayer = remember(context) { VoiceNotePlayer(context.applicationContext) }
    val callAudioController = remember(context) { VoiceCallAudioController(context.applicationContext) }
    val connectivityObserver = remember(context) { NetworkConnectivityObserver(context.applicationContext) }

    DisposableEffect(connectivityObserver) {
        connectivityObserver.start()
        onDispose { connectivityObserver.stop() }
    }

    val isOnline by connectivityObserver.isOnline.collectAsStateWithLifecycle()
    val availableAudioRoutes by callAudioController.availableAudioRoutes.collectAsStateWithLifecycle()
    val activeAudioRoute by callAudioController.activeAudioRoute.collectAsStateWithLifecycle()
    val playingMessageId by voicePlayer.playingMessageId.collectAsStateWithLifecycle()
    val isVoicePaused by voicePlayer.isPaused.collectAsStateWithLifecycle()
    val cleanedExpiredNoteIds = remember(conversation?.id) { mutableStateOf(emptySet<String>()) }
    var previousOnlineState by remember { mutableStateOf(isOnline) }

    var isRecordingVoice by remember { mutableStateOf(false) }
    var isFinalizingVoice by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableLongStateOf(0L) }
    var recordingAmplitude by remember { mutableFloatStateOf(0.1f) }
    var showMoodSheet by remember { mutableStateOf(false) }
    var showGroupSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showInChatSearch by remember { mutableStateOf(false) }
    var inChatQuery by remember { mutableStateOf("") }
    var activeSearchIndex by remember { mutableIntStateOf(0) }
    var showMediaGallerySheet by remember { mutableStateOf(false) }
    var showStarredSheet by remember { mutableStateOf(false) }
    var showAudioRouteSheet by remember { mutableStateOf(false) }
    var reportTarget by remember { mutableStateOf<Pair<String, ChatMessage?>?>(null) }
    var showClearChatConfirmDialog by remember { mutableStateOf(false) }
    var deletingMessageConfirm by remember { mutableStateOf<ChatMessage?>(null) }
    var showBlockConfirmDialog by remember { mutableStateOf(false) }
    var forwardingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var activeReactionTargetId by remember { mutableStateOf<String?>(null) }
    var lightboxMedia by remember { mutableStateOf<Pair<String, String>?>(null) }
    var videoDialogMedia by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pdfViewerTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingMediaCaption by remember { mutableStateOf<Pair<Uri, Boolean>?>(null) }
    var drawingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var showBlankDoodleDialog by remember { mutableStateOf(false) }
    var showGamesPickerDialog by remember { mutableStateOf(false) }
    var activeLudoMessageId by remember { mutableStateOf<String?>(null) }
    var showCreatePollDialog by remember { mutableStateOf(false) }
    var showCreateCountdownDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showChatWrappedDialog by remember { mutableStateOf(false) }
    var voiceStudioPcm by remember { mutableStateOf<Pair<ShortArray, Long>?>(null) }
    var copiedNoticeVisible by remember { mutableStateOf(false) }
    val scheduleChangeSeq by ScheduledMessagesStore.changes.collectAsStateWithLifecycle()
    val pendingScheduledForChat = remember(conversation?.id, currentUser.uid, scheduleChangeSeq) {
        val convId = conversation?.id ?: return@remember emptyList()
        ScheduledMessagesStore.listForConversation(context, currentUser.uid, convId)
    }
    var showCallModal by remember { mutableStateOf(false) }
    var minimizedCallId by remember { mutableStateOf<String?>(null) }
    var showLeaveDuringCallDialog by remember { mutableStateOf(false) }
    var isSpeakerOn by remember(activeCall?.id) { mutableStateOf(defaultSpeakerForCall(activeCall?.isVideoCall() == true)) }
    var callElapsedSeconds by remember { mutableLongStateOf(0L) }
    var callMicLevel by remember { mutableFloatStateOf(0.1f) }
    var unreadBelowCount by remember { mutableIntStateOf(0) }
    var lastSeenBottomMsgId by remember { mutableStateOf<String?>(null) }
    var pendingVoicePermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingCameraPermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingVideoPermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var autoAcceptedDone by remember(autoAcceptCallId) { mutableStateOf(false) }

    val displayedPendingUploads = remember(pendingUploads, visibleMessages) {
        ChatDetailViewModel.filterDisplayablePendingUploads(pendingUploads, visibleMessages)
    }
    val totalLazyItemsCount = visibleMessages.size + displayedPendingUploads.size + if (hasMoreOlderMessages) 1 else 0
    val isScrolledAway by remember(totalLazyItemsCount) {
        derivedStateOf {
            val lastVisibleIdx = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: (totalLazyItemsCount - 1)
            totalLazyItemsCount > 0 && lastVisibleIdx < totalLazyItemsCount - 2
        }
    }

    LaunchedEffect(isScrolledAway) {
        if (!isScrolledAway) {
            unreadBelowCount = 0
        }
    }

    // Android Photo Picker (Zero storage permissions per Play Policy)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && conversation != null) {
            pendingMediaCaption = uri to false
        }
    }

    // Android Video Picker (Zero storage permissions per Play Policy)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && conversation != null) {
            pendingMediaCaption = uri to true
        }
    }

    // System Document / PDF Picker via SAF OpenDocument (Zero storage permissions)
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && conversation != null) {
            viewModel.sendDocumentMessage(
                context = context,
                uri = uri,
                conversation = conversation,
                senderName = currentUser.name,
            )
        }
    }

    // Camera capture via FileProvider + TakePicture
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCameraUri
        pendingCameraUri = null
        if (success && capturedUri != null && conversation != null) {
            pendingMediaCaption = capturedUri to false
        }
    }

    // Runtime RECORD_AUDIO permission launcher
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingVoicePermissionAction?.invoke()
        } else {
            viewModel.setActionError(strings.micPermissionRequired)
        }
        pendingVoicePermissionAction = null
    }

    // Runtime CAMERA permission launcher (photo capture)
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingCameraPermissionAction?.invoke()
        } else {
            viewModel.setActionError(strings.cameraPermissionRequired)
        }
        pendingCameraPermissionAction = null
    }

    // Runtime CAMERA + RECORD_AUDIO launcher (requested only when initiating/accepting video calls)
    val videoCallPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val camGranted = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (camGranted && micGranted) {
            pendingVideoPermissionAction?.invoke()
        } else {
            viewModel.setActionError(strings.cameraMicPermissionRequired)
        }
        pendingVideoPermissionAction = null
    }

    val ensureMicPermission: (() -> Unit) -> Unit = { onGranted ->
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            onGranted()
        } else {
            pendingVoicePermissionAction = onGranted
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val ensureCameraPermission: (() -> Unit) -> Unit = { onGranted ->
        val hasCam = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCam) {
            onGranted()
        } else {
            pendingCameraPermissionAction = onGranted
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val ensureCameraAndMicPermissions: (() -> Unit) -> Unit = { onGranted ->
        val hasCam = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCam && hasMic) {
            onGranted()
        } else {
            pendingVideoPermissionAction = onGranted
            videoCallPermissionsLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.cancel()
            voicePlayer.stop()
            callAudioController.stopAudioSession()
            FaizoCallForegroundService.stop(context)
        }
    }

    LaunchedEffect(copiedNoticeVisible) {
        if (copiedNoticeVisible) {
            delay(2_000L)
            copiedNoticeVisible = false
        }
    }

    LaunchedEffect(actionNotice) {
        if (actionNotice != null) {
            delay(3_000L)
            viewModel.clearActionNotice()
        }
    }

    // Update playback progress smoothly while playing or paused
    LaunchedEffect(playingMessageId, isVoicePaused) {
        while (playingMessageId != null && !isVoicePaused) {
            voicePlayer.updateProgress()
            delay(150L)
        }
    }

    // Auto-retry offline/failed messages & media when connectivity returns or persisted queue loads online
    LaunchedEffect(isOnline, conversation?.id, pendingUploads) {
        if (!previousOnlineState && isOnline) {
            viewModel.resetAutoRetryGate()
        }
        previousOnlineState = isOnline
        val conv = conversation ?: return@LaunchedEffect
        if (isOnline && pendingUploads.any { it.isFailed }) {
            viewModel.retryAllPendingUploads(context, conv, currentUser.name)
        }
    }

    // Automatically purge sender-owned expired Quiet Notes from Firestore & Storage
    LaunchedEffect(conversation?.id, allClearedVisibleMessages, tempExpiryEpoch) {
        if (allClearedVisibleMessages.none { it.isTemporaryNote() }) return@LaunchedEffect
        val conv = conversation ?: return@LaunchedEffect
        val checkNow = System.currentTimeMillis()
        val expiredOwned = allClearedVisibleMessages.filter { msg ->
            msg.isTemporaryNote() &&
                msg.isExpired(checkNow) &&
                msg.senderId == currentUser.uid &&
                msg.id.isNotBlank() &&
                msg.id !in cleanedExpiredNoteIds.value
        }
        if (expiredOwned.isEmpty()) return@LaunchedEffect
        cleanedExpiredNoteIds.value = cleanedExpiredNoteIds.value + expiredOwned.map { it.id }
        expiredOwned.forEach { expiredMsg ->
            val idx = allClearedVisibleMessages.indexOfFirst { it.id == expiredMsg.id }
            val isLatest = idx >= 0 && idx == allClearedVisibleMessages.lastIndex
            val fallbackPrev = allClearedVisibleMessages
                .take(idx.coerceAtLeast(0))
                .lastOrNull { !(it.isTemporaryNote() && it.isExpired(checkNow)) }
            viewModel.removeExpiredTempNote(
                conversation = conv,
                message = expiredMsg,
                isLatestMessage = isLatest,
                fallbackPreviousMessage = fallbackPrev,
            )
        }
    }

    // Recording timer & amplitude loop (max 90s)
    LaunchedEffect(isRecordingVoice) {
        if (isRecordingVoice) {
            val started = System.currentTimeMillis()
            recordingSeconds = 0L
            while (isRecordingVoice) {
                recordingAmplitude = voiceRecorder.readAmplitudeNormalized()
                recordingSeconds = (System.currentTimeMillis() - started) / 1000L
                if (recordingSeconds >= 90L && conversation != null && !isFinalizingVoice) {
                    isRecordingVoice = false
                    isFinalizingVoice = true
                    try {
                        val encoded = withContext(Dispatchers.Default) {
                            voiceRecorder.stopAndEncodeBase64()
                        }
                        if (encoded != null) {
                            viewModel.sendVoiceNote(conversation, currentUser.name, encoded.first, encoded.second, context)
                        } else {
                            viewModel.setActionError(strings.voiceTooShortError)
                        }
                    } finally {
                        isFinalizingVoice = false
                    }
                    break
                }
                delay(250L)
            }
        }
    }

    // Reopen minimized call modal when user taps the ongoing foreground call notification
    LaunchedEffect(openCallId, openCallSeq, activeCall?.id) {
        val targetCallId = openCallId ?: return@LaunchedEffect
        val call = activeCall ?: return@LaunchedEffect
        if (call.id == targetCallId) {
            minimizedCallId = null
            showCallModal = true
        }
    }

    // Auto-accept incoming call if opened via global call overlay or notification Accept button
    LaunchedEffect(autoAcceptCallId, activeCall?.id, activeCall?.status, activeCall?.joinedUids) {
        val targetCallId = autoAcceptCallId ?: return@LaunchedEffect
        val call = activeCall ?: return@LaunchedEffect
        if (shouldAutoAcceptCall(call, targetCallId, currentUser.uid, autoAcceptedDone)) {
            val completeAccept: () -> Unit = {
                if (!autoAcceptedDone) {
                    val latestCall = activeCall?.takeIf { it.id == targetCallId } ?: call
                    if (latestCall.isActive()) {
                        autoAcceptedDone = true
                        minimizedCallId = null
                        val speakerDefault = defaultSpeakerForCall(isVideo = latestCall.isVideoCall())
                        isSpeakerOn = speakerDefault
                        callAudioController.startAudioSession(speakerOn = speakerDefault)
                        viewModel.acceptVoiceCall(context, latestCall)
                        showCallModal = true
                    }
                }
            }
            if (call.isVideoCall()) {
                ensureCameraAndMicPermissions(completeAccept)
            } else {
                ensureMicPermission(completeAccept)
            }
        }
    }

    // Keep active ongoing-call Foreground Service in sync for minimized/background audio & video
    LaunchedEffect(
        activeCall?.id,
        activeCall?.status,
        activeCall?.callType,
        activeCall?.joinedUids,
        conversation?.id,
        isCameraEnabled,
        strings.isBangla,
    ) {
        val call = activeCall
        val inCallAsParticipant = isParticipatingInCall(call, currentUser.uid)
        if (call != null && inCallAsParticipant) {
            FaizoCallForegroundService.startOrUpdate(
                context = context,
                conversationId = conversation?.id.orEmpty(),
                callId = call.id,
                peerName = conversation?.displayTitle(currentUser.uid, strings.isBangla).orEmpty(),
                isVideo = call.isVideoCall() && isCameraEnabled,
                isConnected = call.isConnected(),
                isBangla = strings.isBangla,
            )
        } else {
            FaizoCallForegroundService.stop(context)
        }
    }

    // Caller-side repeating ringback tone while call is ringing (stop immediately as soon as connected/ICE live)
    LaunchedEffect(activeCall?.id, activeCall?.status, activeCall?.callerId, callIceState) {
        val call = activeCall
        val iceLive = callIceState == PeerConnection.IceConnectionState.CONNECTED ||
            callIceState == PeerConnection.IceConnectionState.COMPLETED
        if (call != null && call.isRinging() && call.callerId == currentUser.uid && !iceLive) {
            callAudioController.startRingbackTone()
        } else {
            callAudioController.stopRingbackTone()
        }
    }

    // Sync call modal visibility without clobbering outgoing startVoiceCall before Firestore emits
    LaunchedEffect(activeCall?.id, activeCall?.status, activeCall?.joinedUids, isStartingCall, minimizedCallId) {
        val call = activeCall
        if (call == null && !isStartingCall) {
            minimizedCallId = null
        }
        showCallModal = shouldKeepOrOpenCallModal(
            call = call,
            currentUserId = currentUser.uid,
            isStartingCall = isStartingCall,
            currentlyShowing = showCallModal,
            minimizedCallId = minimizedCallId,
        )
    }

    // Keep UI speaker toggle synced with active system audio route (Bluetooth, headset, speaker, earpiece)
    LaunchedEffect(activeAudioRoute, activeCall?.id) {
        if (activeCall != null) {
            isSpeakerOn = activeAudioRoute == com.example.data.model.AudioRouteOption.SPEAKER
        }
    }

    // Real-time WebRTC call audio routing & elapsed timer
    LaunchedEffect(activeCall?.id, activeCall?.status, activeCall?.joinedUids, isStartingCall) {
        val call = activeCall
        val inCallAsParticipant = isParticipatingInCall(call, currentUser.uid)
        if (call != null && inCallAsParticipant) {
            callAudioController.startAudioSession(speakerOn = isSpeakerOn)
        }
        if (call != null && call.isConnected() && inCallAsParticipant) {
            val startTime = System.currentTimeMillis()
            while (activeCall?.id == call.id && activeCall?.isConnected() == true) {
                callElapsedSeconds = (System.currentTimeMillis() - startTime) / 1000L
                val isIceConnected = callIceState == PeerConnection.IceConnectionState.CONNECTED ||
                    callIceState == PeerConnection.IceConnectionState.COMPLETED
                val isMuted = currentUser.uid in (activeCall?.mutedUids ?: emptyList())
                callMicLevel = when {
                    isMuted -> 0.05f
                    isIceConnected -> if ((callElapsedSeconds % 2L) == 0L) 0.55f else 0.35f
                    else -> 0.18f
                }
                delay(1000L)
            }
        } else if (call == null && !isStartingCall) {
            callElapsedSeconds = 0L
            callAudioController.stopAudioSession()
        }
    }

    // 35-second outgoing ring timeout -> logs a Missed Call in chat
    LaunchedEffect(activeCall?.id, activeCall?.status) {
        val call = activeCall ?: return@LaunchedEffect
        if (call.isRinging() && call.callerId == currentUser.uid) {
            delay(35_000L)
            val latestCall = activeCall
            if (latestCall?.id == call.id && latestCall.isRinging()) {
                minimizedCallId = null
                showCallModal = false
                viewModel.handleCallRingTimeout(latestCall, conversation, currentUser.name)
            }
        }
    }

    LaunchedEffect(conversation?.id, conversation?.unreadFor(currentUser.uid)) {
        if (conversation != null) {
            viewModel.markReadIfNeeded(conversation)
        }
    }

    var highlightedMessageId by remember(initialHighlightMessageId) {
        mutableStateOf(initialHighlightMessageId)
    }
    var didScrollToHighlight by remember(initialHighlightMessageId) {
        mutableStateOf(false)
    }

    val lastMessageId = visibleMessages.lastOrNull()?.id
    LaunchedEffect(lastMessageId, displayedPendingUploads.size, initialHighlightMessageId) {
        if (visibleMessages.isEmpty() && displayedPendingUploads.isEmpty()) return@LaunchedEffect
        val targetHighlight = initialHighlightMessageId
        if (!targetHighlight.isNullOrBlank() && !didScrollToHighlight) {
            val targetIdx = visibleMessages.indexOfFirst { it.id == targetHighlight }
            if (targetIdx >= 0) {
                didScrollToHighlight = true
                listState.animateScrollToItem(targetIdx + if (hasMoreOlderMessages) 1 else 0)
                delay(2_400L)
                highlightedMessageId = null
                return@LaunchedEffect
            }
        }
        val lastMsg = visibleMessages.lastOrNull()
        val isOutgoingLatest = lastMsg?.senderId == currentUser.uid || displayedPendingUploads.isNotEmpty()
        val bottomIndex = (totalLazyItemsCount - 1).coerceAtLeast(0)
        if (lastSeenBottomMsgId == null) {
            unreadBelowCount = 0
            lastSeenBottomMsgId = lastMessageId
            listState.scrollToItem(bottomIndex)
        } else if (!isScrolledAway || isOutgoingLatest) {
            unreadBelowCount = 0
            lastSeenBottomMsgId = lastMessageId
            listState.animateScrollToItem(bottomIndex)
        } else if (lastMessageId != null && lastMessageId != lastSeenBottomMsgId) {
            unreadBelowCount += 1
            lastSeenBottomMsgId = lastMessageId
        }
    }

    val searchMatches = remember(fullNonExpiredMessages, inChatQuery) {
        val q = inChatQuery.trim()
        if (q.isBlank()) emptyList()
        else fullNonExpiredMessages.filter { msg ->
            msg.text.contains(q, ignoreCase = true) ||
                (msg.fileName?.contains(q, ignoreCase = true) == true)
        }
    }

    LaunchedEffect(inChatQuery, searchMatches.size) {
        activeSearchIndex = if (searchMatches.isEmpty()) 0 else searchMatches.lastIndex
    }

    val openExternalDocumentUrl: (String) -> Unit = { fileUrl ->
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(fileUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            viewModel.setActionError(strings.connectionIssue)
        }
    }

    val openDocumentUrl: (String) -> Unit = { fileUrl ->
        val matchedDocName = fullNonExpiredMessages.firstOrNull { it.mediaData == fileUrl }?.fileName
        if (isPdfDocument(fileUrl, matchedDocName)) {
            pdfViewerTarget = fileUrl to (matchedDocName ?: strings.pdfViewerTitle)
        } else {
            openExternalDocumentUrl(fileUrl)
        }
    }

    val saveMediaToDevice: (String, DeviceMediaKind, String?) -> Unit = { mediaData, kind, preferredName ->
        scope.launch {
            val res = MediaDeviceSaver.saveMediaToDevice(
                context = context,
                mediaData = mediaData,
                kind = kind,
                preferredFileName = preferredName,
            )
            res.onSuccess { outcome ->
                when (outcome) {
                    is DeviceSaveOutcome.SavedToMediaStore -> {
                        viewModel.setActionNotice(strings.savedToDeviceNotice)
                    }
                    is DeviceSaveOutcome.ExportViaChooser -> {
                        runCatching {
                            MediaDeviceSaver.launchShareIntent(
                                context = context,
                                shareUri = outcome.shareUri,
                                mimeType = outcome.mimeType,
                                title = strings.saveToDeviceAction,
                            )
                        }.onFailure {
                            viewModel.setActionError(strings.saveFailedError)
                        }
                    }
                }
            }.onFailure {
                viewModel.setActionError(strings.saveFailedError)
            }
        }
    }

    val shareMediaToApps: (String, DeviceMediaKind, String?) -> Unit = { mediaData, kind, preferredName ->
        scope.launch {
            val res = MediaDeviceSaver.prepareShareUri(
                context = context,
                mediaData = mediaData,
                kind = kind,
                preferredFileName = preferredName,
            )
            res.onSuccess { (uri, mime, _) ->
                runCatching {
                    MediaDeviceSaver.launchShareIntent(
                        context = context,
                        shareUri = uri,
                        mimeType = mime,
                        title = strings.shareMediaAction,
                    )
                }.onFailure {
                    viewModel.setActionError(strings.saveFailedError)
                }
            }.onFailure {
                viewModel.setActionError(strings.saveFailedError)
            }
        }
    }

    val jumpToMessageId: (String) -> Unit = { targetId ->
        val existsInChat = fullNonExpiredMessages.any { it.id == targetId }
        if (!existsInChat) {
            viewModel.setActionError(strings.refMessageGoneError)
        } else {
            viewModel.ensureMessageVisible(targetId)
            highlightedMessageId = targetId
            scope.launch {
                delay(80L)
                val latestVisible = (viewModel.messagesState.value as? UiState.Success)?.data
                    ?.filterNot { it.isTemporaryNote() && it.isExpired(System.currentTimeMillis()) }
                    ?: visibleMessages
                val idx = latestVisible.indexOfFirst { it.id == targetId }
                if (idx >= 0) {
                    val hasLoadOlder = viewModel.hasMoreOlderMessages.value
                    listState.animateScrollToItem(idx + if (hasLoadOlder) 1 else 0)
                }
            }
        }
    }

    LaunchedEffect(showInChatSearch, inChatQuery, searchMatches, activeSearchIndex) {
        if (showInChatSearch && inChatQuery.isNotBlank() && searchMatches.isNotEmpty()) {
            val safeIdx = activeSearchIndex.coerceIn(0, searchMatches.lastIndex)
            val targetId = searchMatches[safeIdx].id
            jumpToMessageId(targetId)
        } else if (!showInChatSearch) {
            if (initialHighlightMessageId == null) highlightedMessageId = null
        }
    }

    val attemptNavigateBack: () -> Unit = {
        if (isParticipatingInCall(activeCall, currentUser.uid)) {
            showLeaveDuringCallDialog = true
        } else {
            onNavigateBack()
        }
    }

    BackHandler(enabled = !showCallModal && isParticipatingInCall(activeCall, currentUser.uid)) {
        showLeaveDuringCallDialog = true
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = attemptNavigateBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = strings.backToChatsDesc,
                            )
                        }
                    },
                    title = {
                        if (conversation != null) {
                            ChatHeaderTitleContent(
                                conversation = conversation,
                                currentUserId = currentUser.uid,
                                partnerUid = partnerUid,
                                peerPresenceMap = peerPresenceMap,
                                presenceNowMillis = presenceNowMillis,
                                moodPalette = moodPalette,
                                quietFocusEnabled = quietFocusEnabled,
                                onGroupHeaderClick = { showGroupSheet = true },
                            )
                        } else {
                            Text(strings.conversationFallbackTitle)
                        }
                    },
                    actions = {
                        if (conversation?.isGroup() == true) {
                            IconButton(
                                onClick = { showGroupSheet = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("group_info_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = strings.groupInfoTitle,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else if (conversation != null) {
                            IconButton(
                                onClick = {
                                    ensureCameraAndMicPermissions {
                                        minimizedCallId = null
                                        val speakerDefault = defaultSpeakerForCall(isVideo = true)
                                        isSpeakerOn = speakerDefault
                                        callAudioController.startAudioSession(speakerOn = speakerDefault)
                                        viewModel.startVoiceCall(context, conversation, currentUser.name, isVideo = true)
                                        showCallModal = true
                                    }
                                },
                                enabled = !isPeerBlocked && activeCall == null && !isStartingCall,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("video_call_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Videocam,
                                    contentDescription = strings.startVideoCallDesc,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (conversation != null) {
                                    ensureMicPermission {
                                        minimizedCallId = null
                                        val speakerDefault = defaultSpeakerForCall(isVideo = false)
                                        isSpeakerOn = speakerDefault
                                        callAudioController.startAudioSession(speakerOn = speakerDefault)
                                        viewModel.startVoiceCall(context, conversation, currentUser.name, isVideo = false)
                                        showCallModal = true
                                    }
                                }
                            },
                            enabled = conversation != null && !isPeerBlocked && activeCall == null && !isStartingCall,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("voice_call_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = strings.startVoiceCallDesc,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }

                        if (conversation != null) {
                            Box {
                                IconButton(
                                    onClick = { showOverflowMenu = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("chat_overflow_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = strings.groupInfoTitle,
                                    )
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(strings.moodStylingDesc) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = moodPalette.accent)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showMoodSheet = true
                                        },
                                        modifier = Modifier.testTag("mood_theme_button"),
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (quietFocusEnabled) "${strings.quietFocusLabel}: On"
                                                else strings.toggleQuietFocusDesc
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.NotificationsOff,
                                                contentDescription = null,
                                                tint = if (quietFocusEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            val nextQuiet = !quietFocusEnabled
                                            onToggleQuietFocus(nextQuiet)
                                            viewModel.setTempNoteSelected(nextQuiet)
                                        },
                                        modifier = Modifier.testTag("quiet_focus_toggle"),
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.searchInChatDesc) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Search, contentDescription = null)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showInChatSearch = !showInChatSearch
                                        },
                                        modifier = Modifier.testTag("menu_search_in_chat"),
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.sharedMediaAction) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.PermMedia, contentDescription = null)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showMediaGallerySheet = true
                                        },
                                        modifier = Modifier.testTag("menu_shared_media"),
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.starredMessagesTitle) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFF59E0B))
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showStarredSheet = true
                                        },
                                        modifier = Modifier.testTag("menu_starred_messages"),
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.chatWrappedMenu) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showChatWrappedDialog = true
                                        },
                                        modifier = Modifier.testTag("menu_chat_wrapped"),
                                    )
                                    val isMutedChat = conversation.isMutedBy(currentUser.uid)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (isMutedChat) strings.unmuteChatAction
                                                else strings.muteChatAction
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isMutedChat) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                                contentDescription = null,
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.toggleMuteConversation(conversation)
                                        },
                                        modifier = Modifier.testTag("menu_mute_chat"),
                                    )
                                    val isArchived = conversation.isArchivedBy(currentUser.uid)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (isArchived) strings.unarchiveChatAction
                                                else strings.archiveChatAction
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                                contentDescription = null,
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.toggleArchiveConversation(conversation)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (isChatLocked) strings.unlockChatAction
                                                else strings.lockChatAction
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isChatLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            onToggleChatLock(!isChatLocked)
                                        },
                                        modifier = Modifier.testTag("menu_lock_chat"),
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.clearChatAction) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showClearChatConfirmDialog = true
                                        },
                                        modifier = Modifier.testTag("menu_clear_chat"),
                                    )
                                    if (!conversation.isGroup() && !partnerUid.isNullOrBlank()) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = if (isPeerBlocked) strings.unblockUserAction else strings.blockUserAction,
                                                    color = if (isPeerBlocked) MaterialTheme.colorScheme.primary else ErrorRose,
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Block,
                                                    contentDescription = null,
                                                    tint = if (isPeerBlocked) MaterialTheme.colorScheme.primary else ErrorRose,
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                if (isPeerBlocked) {
                                                    onSetUserBlocked(partnerUid, false)
                                                } else {
                                                    showBlockConfirmDialog = true
                                                }
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = strings.reportUserAction,
                                                    color = ErrorRose,
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Flag,
                                                    contentDescription = null,
                                                    tint = ErrorRose,
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                reportTarget = partnerUid to null
                                            },
                                            modifier = Modifier.testTag("menu_report_user"),
                                        )
                                    }
                                }
                            }
                        }
                    },
                )

                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )

                OfflineConnectivityBanner(isOnline = isOnline)

                // In-Chat Search Bar
                AnimatedVisibility(visible = showInChatSearch) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("in_chat_search_bar"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedTextField(
                                value = inChatQuery,
                                onValueChange = { inChatQuery = it },
                                placeholder = { Text(strings.searchInChatPlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("in_chat_search_input"),
                            )
                            if (inChatQuery.isNotBlank()) {
                                Text(
                                    text = if (searchMatches.isEmpty()) {
                                        strings.noMatchesFound
                                    } else {
                                        "${activeSearchIndex + 1}/${searchMatches.size}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                IconButton(
                                    onClick = {
                                        if (searchMatches.isNotEmpty()) {
                                            activeSearchIndex = if (activeSearchIndex <= 0) searchMatches.lastIndex else activeSearchIndex - 1
                                        }
                                    },
                                    enabled = searchMatches.isNotEmpty(),
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = strings.prevMatchDesc)
                                }
                                IconButton(
                                    onClick = {
                                        if (searchMatches.isNotEmpty()) {
                                            activeSearchIndex = if (activeSearchIndex >= searchMatches.lastIndex) 0 else activeSearchIndex + 1
                                        }
                                    },
                                    enabled = searchMatches.isNotEmpty(),
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = strings.nextMatchDesc)
                                }
                            }
                            IconButton(
                                onClick = {
                                    showInChatSearch = false
                                    inChatQuery = ""
                                    highlightedMessageId = null
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("close_in_chat_search"),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = strings.cancel)
                            }
                        }
                    }
                }

                // Active Real-Time Voice / Video Call Banner
                val call = activeCall
                if (call != null) {
                    VoiceCallBanner(
                        call = call,
                        currentUserId = currentUser.uid,
                        elapsedSeconds = callElapsedSeconds,
                        iceState = callIceState,
                        onAccept = {
                            val performAccept: () -> Unit = {
                                val latestCall = activeCall?.takeIf { it.id == call.id } ?: call
                                minimizedCallId = null
                                val speakerDefault = defaultSpeakerForCall(isVideo = latestCall.isVideoCall())
                                isSpeakerOn = speakerDefault
                                callAudioController.startAudioSession(speakerOn = speakerDefault)
                                viewModel.acceptVoiceCall(context, latestCall)
                                showCallModal = true
                            }
                            if (call.isVideoCall()) {
                                ensureCameraAndMicPermissions(performAccept)
                            } else {
                                ensureMicPermission(performAccept)
                            }
                        },
                        onDecline = { viewModel.declineVoiceCall(call, conversation, currentUser.name) },
                        onOpenCallModal = {
                            minimizedCallId = null
                            showCallModal = true
                        },
                        onEndCall = {
                            minimizedCallId = null
                            viewModel.endVoiceCall(call, conversation, currentUser.name, callElapsedSeconds)
                        },
                    )
                }

                // Pinned Context Thread Anchor Banner
                if (conversation != null && conversation.hasActiveAnchor()) {
                    ThreadAnchorBanner(
                        authorName = conversation.anchorAuthorName.orEmpty().ifBlank { strings.threadAnchorLabel },
                        anchorText = conversation.anchorText.orEmpty(),
                        onJumpToAnchor = {
                            conversation.anchorMessageId?.let(jumpToMessageId)
                        },
                        onClearAnchor = viewModel::clearContextAnchor,
                    )
                }
            }
        },
        bottomBar = {
            if (!isChatLocked || isChatSessionUnlocked) {
                ChatComposerSection(
                viewModel = viewModel,
                conversation = conversation,
                currentUserName = currentUser.name,
                moodPalette = moodPalette,
                quietFocusEnabled = quietFocusEnabled,
                isPeerBlocked = isPeerBlocked,
                partnerUid = partnerUid,
                actionNotice = actionNotice,
                actionError = actionError,
                copiedNoticeVisible = copiedNoticeVisible,
                onDismissCopiedNotice = { copiedNoticeVisible = false },
                isRecordingVoice = isRecordingVoice,
                recordingSeconds = recordingSeconds,
                recordingAmplitude = recordingAmplitude,
                onStartVoiceRecording = {
                    if (conversation != null && !isFinalizingVoice) {
                        ensureMicPermission {
                            if (voiceRecorder.start()) {
                                isRecordingVoice = true
                            } else {
                                viewModel.setActionError(strings.micPermissionRequired)
                            }
                        }
                    }
                },
                onCancelVoiceRecording = {
                    voiceRecorder.cancel()
                    isRecordingVoice = false
                },
                onFinishVoiceRecording = {
                    if (!isFinalizingVoice) {
                        isRecordingVoice = false
                        isFinalizingVoice = true
                        val targetConv = conversation
                        scope.launch {
                            try {
                                val encoded = withContext(Dispatchers.Default) {
                                    voiceRecorder.stopAndEncodeBase64()
                                }
                                if (encoded != null && targetConv != null) {
                                    viewModel.sendVoiceNote(
                                        conversation = targetConv,
                                        senderName = currentUser.name,
                                        base64Audio = encoded.first,
                                        durationSec = encoded.second,
                                        context = context,
                                    )
                                } else {
                                    viewModel.setActionError(strings.voiceTooShortError)
                                }
                            } finally {
                                isFinalizingVoice = false
                            }
                        }
                    }
                },
                onOpenVoiceEffectsStudio = {
                    if (!isFinalizingVoice) {
                        isRecordingVoice = false
                        isFinalizingVoice = true
                        scope.launch {
                            try {
                                val pcm = withContext(Dispatchers.Default) {
                                    voiceRecorder.stopAndExtractPcm()
                                }
                                if (pcm != null) {
                                    voiceStudioPcm = pcm
                                } else {
                                    viewModel.setActionError(strings.voiceTooShortError)
                                }
                            } finally {
                                isFinalizingVoice = false
                            }
                        }
                    }
                },
                onPickPhotoClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onTakeCameraPhotoClick = {
                    ensureCameraPermission {
                        try {
                            val (camUri, _) = ChatImageCodec.createCameraPhotoUri(context)
                            pendingCameraUri = camUri
                            takePictureLauncher.launch(camUri)
                        } catch (_: Exception) {
                            viewModel.setActionError(strings.cameraUnavailableError)
                        }
                    }
                },
                onPickVideoClick = {
                    videoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                    )
                },
                onPickDocumentClick = {
                    documentPickerLauncher.launch(arrayOf("application/pdf", "*/*"))
                },
                onCreatePollClick = { showCreatePollDialog = true },
                onCreateCountdownClick = { showCreateCountdownDialog = true },
                onOpenDoodlePadClick = { showBlankDoodleDialog = true },
                onOpenGamesHubClick = { showGamesPickerDialog = true },
                onScheduleMessageClick = { showScheduleDialog = true },
                pendingScheduledMessages = pendingScheduledForChat,
                onSendScheduledNow = { item ->
                    conversation?.let { conv ->
                        val claimed = ScheduledMessagesStore.tryClaimInFlight(context, currentUser.uid, item.id)
                        if (claimed != null) {
                            try {
                                viewModel.sendMessage(
                                    conversation = conv,
                                    senderName = currentUser.name,
                                    overrideText = claimed.text,
                                )
                                ScheduledMessagesStore.remove(context, currentUser.uid, claimed.id)
                            } finally {
                                ScheduledMessagesStore.releaseInFlight(claimed.id)
                            }
                        }
                    }
                },
                onDeleteScheduled = { item ->
                    ScheduledMessagesStore.remove(context, currentUser.uid, item.id)
                },
                onSetUserBlocked = onSetUserBlocked,
                )
            }
        },
    ) { innerPadding ->
        val backgroundColor = MaterialTheme.colorScheme.background
        val backdropBrush = remember(moodPalette.backdropTop, moodPalette.backdropBottom, backgroundColor) {
            Brush.verticalGradient(
                listOf(
                    moodPalette.backdropTop,
                    backgroundColor,
                    moodPalette.backdropBottom,
                )
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backdropBrush)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (isChatLocked && !isChatSessionUnlocked) {
                LockedPrivacyOverlay(
                    title = strings.lockedChatGateTitle,
                    subtitle = strings.lockedChatGateSubtitle,
                    buttonLabel = strings.unlockChatBtn,
                    onUnlockClick = onRequestUnlockChat,
                    buttonTestTag = "unlock_single_chat_button",
                )
            } else when (messagesState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        SoftElevatedCard(modifier = Modifier.widthIn(max = 400.dp)) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(strings.couldNotLoadMessages, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = (messagesState as UiState.Error).message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(14.dp))
                                Button(onClick = viewModel::retry, shape = RoundedCornerShape(12.dp)) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.retry)
                                }
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    if (visibleMessages.isEmpty() && displayedPendingUploads.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            SoftElevatedCard(modifier = Modifier.widthIn(max = 360.dp)) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(strings.startConversationTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = strings.startConversationBody,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                    if (conversation != null && !isPeerBlocked) {
                                        Spacer(Modifier.height(14.dp))
                                        AssistChip(
                                            onClick = {
                                                viewModel.sendMessage(
                                                    conversation = conversation,
                                                    senderName = currentUser.name,
                                                    overrideText = "Assalamu Alaikum! কেমন আছেন?",
                                                )
                                            },
                                            label = { Text(strings.sayAssalamuAlaikum) },
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            val playTicTacToeAgain = remember(conversation, currentUser.name) {
                                {
                                    conversation?.let { conv ->
                                        viewModel.sendTicTacToeGame(conv, currentUser.name)
                                    }
                                    Unit
                                }
                            }
                            val playConnect4Again = remember(conversation, currentUser.name) {
                                {
                                    conversation?.let { conv ->
                                        viewModel.sendConnectFourGame(conv, currentUser.name)
                                    }
                                    Unit
                                }
                            }
                            val playRpsAgain = remember(conversation, currentUser.name) {
                                {
                                    conversation?.let { conv ->
                                        viewModel.sendRpsGame(conv, currentUser.name)
                                    }
                                    Unit
                                }
                            }
                            val playLudoAgain = remember(conversation, currentUser.name) {
                                {
                                    conversation?.let { conv ->
                                        viewModel.sendLudoGame(conv, currentUser.name)
                                    }
                                    Unit
                                }
                            }
                            val openPhotoHandler: (String, String) -> Unit = remember {
                                { b64, caption -> lightboxMedia = b64 to caption }
                            }
                            val openVideoHandler: (String, String) -> Unit = remember {
                                { videoUrl, title -> videoDialogMedia = videoUrl to title }
                            }

                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .widthIn(max = 680.dp)
                                    .fillMaxSize()
                                    .align(Alignment.TopCenter)
                                    .testTag("chat_messages_list"),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (hasMoreOlderMessages) {
                                    item(key = "load_older_messages") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            OutlinedButton(
                                                onClick = viewModel::loadOlderMessages,
                                                shape = RoundedCornerShape(50),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("load_older_messages_button"),
                                            ) {
                                                Text(strings.loadOlderMessages)
                                            }
                                        }
                                    }
                                }

                                itemsIndexed(
                                    items = visibleMessages,
                                    key = { _, msg -> msg.id },
                                    contentType = { _, msg -> msg.resolvedType() },
                                ) { index, msg ->
                                    val isMine = msg.senderId == currentUser.uid
                                    val previousSenderId = visibleMessages.getOrNull(index - 1)?.senderId
                                    val showSenderAvatar = !isMine && previousSenderId != msg.senderId
                                    val senderColorIndex = conversation?.memberColorIndices?.get(msg.senderId) ?: 1L
                                    val senderAvatarData = conversation?.memberAvatarData?.get(msg.senderId)
                                    val isSeen = conversation?.isMessageSeenByOthers(msg, currentUser.uid) == true

                                    val onOpenActionsMsg = remember(msg.id) { { activeReactionTargetId = msg.id } }
                                    val onSelectReactionMsg: (String) -> Unit = remember(msg) {
                                        { emoji -> viewModel.toggleReaction(msg, emoji) }
                                    }
                                    val onTranslateMsg = remember(msg) {
                                        { viewModel.translateOrToggleMessage(msg) }
                                    }
                                    val onReplyMsg = remember(msg) {
                                        { viewModel.setReplyAnchor(msg) }
                                    }
                                    val onToggleVoiceMsg = remember(msg.id, msg.mediaData) {
                                        {
                                            msg.mediaData?.let { audioB64 ->
                                                voicePlayer.togglePlay(msg.id, audioB64)
                                            }
                                            Unit
                                        }
                                    }
                                    val onSeekVoiceMsg: (Float) -> Unit = remember(msg.id) {
                                        { fraction -> voicePlayer.seekToFraction(msg.id, fraction) }
                                    }
                                    val onVotePollMsg: (Int?) -> Unit = remember(msg) {
                                        { optionIdx -> viewModel.voteOnPoll(msg, optionIdx) }
                                    }
                                    val onMakeTttMoveMsg: (Int) -> Unit = remember(msg) {
                                        { cellIdx -> viewModel.makeTicTacToeMove(msg, cellIdx) }
                                    }
                                    val onDropConnect4Msg: (Int) -> Unit = remember(msg) {
                                        { colIdx -> viewModel.makeConnectFourMove(msg, colIdx) }
                                    }
                                    val onPickRpsMsg: (String) -> Unit = remember(msg) {
                                        { pick -> viewModel.submitRpsPick(msg, pick) }
                                    }
                                    val onAnswerQuizMsg: (Int) -> Unit = remember(msg) {
                                        { optIdx -> viewModel.submitTriviaQuizAnswer(msg, optIdx) }
                                    }
                                    val onNextQuizMsg = remember(msg.id, msg.text, conversation, currentUser.name, strings.isBangla) {
                                        {
                                            conversation?.let { conv ->
                                                viewModel.sendTriviaQuizGame(
                                                    conversation = conv,
                                                    senderName = currentUser.name,
                                                    isBangla = strings.isBangla,
                                                    excludeQuestion = msg.text,
                                                )
                                            }
                                            Unit
                                        }
                                    }
                                    val onJoinLudoSlotMsg: (com.example.ui.components.LudoColor) -> Unit = remember(msg.id, currentUser.name) {
                                        { color -> viewModel.joinLudoSlot(msg.id, color, currentUser.name) }
                                    }
                                    val onStartLudoMatchMsg = remember(msg.id) {
                                        { viewModel.startLudoMatch(msg.id) }
                                    }
                                    val onOpenLudoBoardMsg = remember(msg.id) {
                                        { activeLudoMessageId = msg.id }
                                    }

                                    MessageBubbleRow(
                                        message = msg,
                                        currentUserId = currentUser.uid,
                                        isMine = isMine,
                                        isSeen = isSeen,
                                        isStarred = msg.isStarredBy(currentUser.uid),
                                        isHighlighted = highlightedMessageId == msg.id,
                                        currentUserReaction = msg.reactions[currentUser.uid],
                                        isGroup = conversation?.isGroup() == true,
                                        showSenderAvatar = showSenderAvatar,
                                        senderColorIndex = senderColorIndex,
                                        senderAvatarData = senderAvatarData,
                                        isSenderOnline = peerPresenceMap[msg.senderId]?.isEffectivelyOnline(presenceNowMillis),
                                        moodPalette = moodPalette,
                                        quietFocusEnabled = quietFocusEnabled,
                                        isActiveVoice = playingMessageId == msg.id,
                                        isPlayingVoice = playingMessageId == msg.id && !isVoicePaused,
                                        voiceProgressFlow = if (playingMessageId == msg.id) voicePlayer.progress else null,
                                        translatedText = translations[msg.id],
                                        isTranslating = translatingIds.contains(msg.id),
                                        onOpenActions = onOpenActionsMsg,
                                        onSelectReaction = onSelectReactionMsg,
                                        onTranslateClick = onTranslateMsg,
                                        onReplyClick = onReplyMsg,
                                        onJumpToReply = jumpToMessageId,
                                        onOpenPhoto = openPhotoHandler,
                                        onOpenVideo = openVideoHandler,
                                        onOpenDocument = openDocumentUrl,
                                        onToggleVoicePlay = onToggleVoiceMsg,
                                        onSeekVoice = onSeekVoiceMsg,
                                        onVotePoll = onVotePollMsg,
                                        memberNames = conversation?.memberNames.orEmpty(),
                                        onMakeTicTacToeMove = onMakeTttMoveMsg,
                                        onPlayTicTacToeAgain = playTicTacToeAgain,
                                        onDropConnect4Column = onDropConnect4Msg,
                                        onPlayConnect4Again = playConnect4Again,
                                        onPickRpsMove = onPickRpsMsg,
                                        onPlayRpsAgain = playRpsAgain,
                                        onAnswerTriviaQuiz = onAnswerQuizMsg,
                                        onNextTriviaQuiz = onNextQuizMsg,
                                        onJoinLudoSlot = onJoinLudoSlotMsg,
                                        onStartLudoMatch = onStartLudoMatchMsg,
                                        onOpenLudoBoard = onOpenLudoBoardMsg,
                                        onPlayLudoAgain = playLudoAgain,
                                    )
                                }

                                if (displayedPendingUploads.isNotEmpty() && conversation != null) {
                                    itemsIndexed(
                                        items = displayedPendingUploads,
                                        key = { _, up -> "pending_${up.localId}" },
                                        contentType = { _, _ -> "pending_upload" },
                                    ) { _, upload ->
                                        PendingMediaUploadBubble(
                                            upload = upload,
                                            onRetry = {
                                                viewModel.retryPendingUpload(
                                                    context = context,
                                                    conversation = conversation,
                                                    senderName = currentUser.name,
                                                    localId = upload.localId,
                                                )
                                            },
                                            onCancel = { viewModel.cancelPendingUpload(upload.localId) },
                                        )
                                    }
                                }
                            }

                            ScrollToBottomUnreadPill(
                                visible = isScrolledAway,
                                unreadBelowCount = unreadBelowCount,
                                onClick = {
                                    unreadBelowCount = 0
                                    scope.launch {
                                        val lastIdx = (totalLazyItemsCount - 1).coerceAtLeast(0)
                                        listState.animateScrollToItem(lastIdx)
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 16.dp, bottom = 14.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showMoodSheet && conversation != null) {
        MoodSelectorSheet(
            currentMood = conversation.resolvedMood(),
            isDetectingMood = isDetectingMood,
            onSelectMood = viewModel::setConversationMood,
            onAutoDetectMood = { viewModel.detectAndApplyMood(visibleMessages) },
            onDismiss = { showMoodSheet = false },
        )
    }

    lightboxMedia?.let { (b64, caption) ->
        FullscreenPhotoDialog(
            base64Image = b64,
            caption = caption,
            onSaveToDevice = { saveMediaToDevice(b64, DeviceMediaKind.IMAGE, null) },
            onShareMedia = { shareMediaToApps(b64, DeviceMediaKind.IMAGE, null) },
            onDismiss = { lightboxMedia = null },
        )
    }

    videoDialogMedia?.let { (videoUrl, title) ->
        FullscreenVideoPlayerDialog(
            videoUrl = videoUrl,
            title = title,
            onSaveToDevice = { saveMediaToDevice(videoUrl, DeviceMediaKind.VIDEO, title) },
            onShareMedia = { shareMediaToApps(videoUrl, DeviceMediaKind.VIDEO, title) },
            onDismiss = { videoDialogMedia = null },
        )
    }

    pdfViewerTarget?.let { (pdfUrl, title) ->
        InAppPdfViewerDialog(
            pdfUrl = pdfUrl,
            title = title,
            onSaveToDevice = { saveMediaToDevice(pdfUrl, DeviceMediaKind.DOCUMENT, title) },
            onShareMedia = { shareMediaToApps(pdfUrl, DeviceMediaKind.DOCUMENT, title) },
            onOpenExternally = { openExternalDocumentUrl(pdfUrl) },
            onDismiss = { pdfViewerTarget = null },
        )
    }

    pendingMediaCaption?.let { (mediaUri, isVideo) ->
        if (conversation != null) {
            MediaCaptionPreviewDialog(
                uri = mediaUri,
                isVideo = isVideo,
                initialCaption = viewModel.composerText.value,
                onConfirm = { caption ->
                    pendingMediaCaption = null
                    if (isVideo) {
                        viewModel.sendVideoMessage(
                            context = context,
                            uri = mediaUri,
                            conversation = conversation,
                            senderName = currentUser.name,
                            caption = caption,
                        )
                    } else {
                        viewModel.sendPhotoMessage(
                            context = context,
                            uri = mediaUri,
                            conversation = conversation,
                            senderName = currentUser.name,
                            caption = caption,
                        )
                    }
                },
                onEditPhoto = if (!isVideo) ({ drawingPhotoUri = mediaUri }) else null,
                onDismiss = { pendingMediaCaption = null },
            )
        }
    }

    drawingPhotoUri?.let { editUri ->
        PhotoDrawingEditorDialog(
            sourceUri = editUri,
            onSaveEditedUri = { editedUri ->
                drawingPhotoUri = null
                pendingMediaCaption = editedUri to false
            },
            onDismiss = { drawingPhotoUri = null },
        )
    }

    if (showBlankDoodleDialog && conversation != null) {
        BlankDoodleSketchDialog(
            onSendDoodleUri = { doodleUri ->
                showBlankDoodleDialog = false
                viewModel.sendPhotoMessage(
                    context = context,
                    uri = doodleUri,
                    conversation = conversation,
                    senderName = currentUser.name,
                    caption = "",
                )
            },
            onDismiss = { showBlankDoodleDialog = false },
        )
    }

    if (showGamesPickerDialog && conversation != null) {
        MiniGamesPickerDialog(
            onDismiss = { showGamesPickerDialog = false },
            onStartLudo = { viewModel.sendLudoGame(conversation, currentUser.name) },
            onStartTicTacToe = { viewModel.sendTicTacToeGame(conversation, currentUser.name) },
            onStartConnectFour = { viewModel.sendConnectFourGame(conversation, currentUser.name) },
            onStartRps = { viewModel.sendRpsGame(conversation, currentUser.name) },
            onStartTriviaQuiz = {
                viewModel.sendTriviaQuizGame(
                    conversation = conversation,
                    senderName = currentUser.name,
                    isBangla = strings.isBangla,
                )
            },
        )
    }

    val activeLudoMsg = activeLudoMessageId?.let { targetId ->
        fullNonExpiredMessages.firstOrNull { it.id == targetId && it.isLudoGame() }
    }
    if (activeLudoMsg != null && conversation != null) {
        com.example.ui.components.FullScreenLudoBoardDialog(
            gameMessage = activeLudoMsg,
            chatMessages = fullNonExpiredMessages,
            currentUserId = currentUser.uid,
            memberNames = conversation.memberNames,
            onRollDice = { viewModel.rollLudoDice(activeLudoMsg.id) },
            onMoveToken = { tokenIdx -> viewModel.moveLudoToken(activeLudoMsg.id, tokenIdx) },
            onRematch = {
                activeLudoMessageId = null
                viewModel.sendLudoGame(conversation, currentUser.name)
            },
            onSendChatMessage = { text ->
                viewModel.sendLudoQuickChat(conversation, currentUser.name, text)
            },
            onDismiss = { activeLudoMessageId = null },
        )
    }

    if (showCreatePollDialog && conversation != null) {
        CreatePollDialog(
            onCreatePoll = { question, options ->
                showCreatePollDialog = false
                viewModel.sendPollMessage(
                    conversation = conversation,
                    senderName = currentUser.name,
                    question = question,
                    options = options,
                )
            },
            onDismiss = { showCreatePollDialog = false },
        )
    }

    if (showCreateCountdownDialog && conversation != null) {
        CreateCountdownDialog(
            onDismiss = { showCreateCountdownDialog = false },
            onConfirm = { eventTitle, targetMillis, emoji ->
                showCreateCountdownDialog = false
                viewModel.sendCountdownMessage(
                    conversation = conversation,
                    senderName = currentUser.name,
                    eventTitle = eventTitle,
                    targetMillis = targetMillis,
                    emoji = emoji,
                )
            },
        )
    }

    if (showScheduleDialog && conversation != null) {
        ScheduleMessageDialog(
            initialText = viewModel.composerText.value,
            onConfirmSchedule = { msgText, scheduledAtMs ->
                showScheduleDialog = false
                val convTitle = conversation.displayTitle(currentUser.uid, strings.isBangla)
                ScheduledMessagesStore.schedule(
                    context = context,
                    item = ScheduledMessageItem(
                        id = UUID.randomUUID().toString().replace("-", "").take(16),
                        userId = currentUser.uid,
                        conversationId = conversation.id,
                        conversationTitle = convTitle,
                        senderName = currentUser.name,
                        text = msgText,
                        scheduledAtMillis = scheduledAtMs,
                    ),
                )
                viewModel.updateComposerText("")
                viewModel.setActionNotice(strings.scheduleSavedNotice)
            },
            onDismiss = { showScheduleDialog = false },
        )
    }

    if (showMediaGallerySheet) {
        SharedMediaGallerySheet(
            messages = fullNonExpiredMessages,
            onOpenPhoto = { data, caption -> lightboxMedia = data to caption },
            onOpenVideo = { videoUrl, title -> videoDialogMedia = videoUrl to title },
            onOpenDocument = openDocumentUrl,
            onJumpToMessage = jumpToMessageId,
            onDismiss = { showMediaGallerySheet = false },
        )
    }

    val pendingDeleteMsg = deletingMessageConfirm
    if (pendingDeleteMsg != null && conversation != null) {
        AlertDialog(
            onDismissRequest = { deletingMessageConfirm = null },
            title = { Text(strings.deleteMessageConfirmTitle) },
            text = { Text(strings.deleteMessageConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        deletingMessageConfirm = null
                        viewModel.deleteMessage(conversation, pendingDeleteMsg)
                    },
                    modifier = Modifier.testTag("confirm_delete_message_button"),
                ) {
                    Text(strings.deleteAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingMessageConfirm = null }) {
                    Text(strings.cancel)
                }
            },
        )
    }

    if (showClearChatConfirmDialog && conversation != null) {
        AlertDialog(
            onDismissRequest = { showClearChatConfirmDialog = false },
            title = { Text(strings.clearChatConfirmTitle) },
            text = { Text(strings.clearChatConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        showClearChatConfirmDialog = false
                        viewModel.clearConversationForMe(conversation)
                    },
                    modifier = Modifier.testTag("confirm_clear_chat_button"),
                ) {
                    Text(strings.clearChatAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearChatConfirmDialog = false }) {
                    Text(strings.cancel)
                }
            },
        )
    }

    if (showGroupSheet && conversation != null && conversation.isGroup()) {
        GroupManagementSheet(
            conversation = conversation,
            currentUserId = currentUser.uid,
            savedContacts = savedContacts,
            peerPresenceMap = peerPresenceMap,
            isSaving = isGroupSaving,
            onRenameGroup = { nextTitle ->
                viewModel.renameGroup(nextTitle)
            },
            onUpdateGroupAvatar = { uri ->
                viewModel.updateGroupAvatar(context, uri)
            },
            onRemoveGroupAvatar = viewModel::removeGroupAvatar,
            onAddMembers = { picked ->
                viewModel.addGroupMembers(conversation, picked, currentUser.name)
            },
            onRemoveMember = { targetUid ->
                viewModel.removeGroupMember(conversation, targetUid, currentUser.name)
            },
            onLeaveGroup = {
                viewModel.leaveGroup(conversation) {
                    showGroupSheet = false
                    onNavigateBack()
                }
            },
            onDeleteGroup = {
                viewModel.deleteGroup(conversation) {
                    showGroupSheet = false
                    onNavigateBack()
                }
            },
            onDismiss = { showGroupSheet = false },
        )
    }

    val pendingForward = forwardingMessage
    if (pendingForward != null && conversation != null) {
        val forwardTargets = remember(pendingForward) {
            getAllConversations?.invoke() ?: allConversations
        }
        ForwardConversationPickerSheet(
            conversations = forwardTargets,
            currentConversationId = conversation.id,
            currentUserId = currentUser.uid,
            onSelectConversation = { targetConv ->
                viewModel.forwardMessage(
                    sourceMessage = pendingForward,
                    targetConversation = targetConv,
                    senderName = currentUser.name,
                ) {
                    forwardingMessage = null
                }
            },
            onDismiss = { forwardingMessage = null },
        )
    }

    val activeActionMessage = activeReactionTargetId?.let { targetId ->
        visibleMessages.firstOrNull { it.id == targetId }
    }
    if (activeActionMessage != null && conversation != null) {
        val actionMsgType = activeActionMessage.resolvedType()
        val isMineAction = activeActionMessage.senderId == currentUser.uid
        val saveableKind = when (actionMsgType) {
            MessageType.IMAGE -> DeviceMediaKind.IMAGE
            MessageType.VIDEO -> DeviceMediaKind.VIDEO
            MessageType.FILE -> DeviceMediaKind.DOCUMENT
            MessageType.VOICE -> DeviceMediaKind.VOICE
            else -> null
        }
        MessageActionsBottomSheet(
            message = activeActionMessage,
            isStarred = activeActionMessage.isStarredBy(currentUser.uid),
            currentUserReaction = activeActionMessage.reactions[currentUser.uid],
            moodPalette = moodPalette,
            onSelectReaction = { emoji ->
                activeReactionTargetId = null
                viewModel.toggleReaction(activeActionMessage, emoji)
            },
            onDeleteClick = if (activeActionMessage.canDelete(currentUser.uid)) {
                {
                    activeReactionTargetId = null
                    deletingMessageConfirm = activeActionMessage
                }
            } else null,
            onEditClick = if (activeActionMessage.canEdit(currentUser.uid)) {
                {
                    activeReactionTargetId = null
                    viewModel.startEditingMessage(activeActionMessage)
                }
            } else null,
            onReplyClick = {
                activeReactionTargetId = null
                viewModel.setReplyAnchor(activeActionMessage)
            },
            onCopyClick = if (activeActionMessage.text.isNotBlank()) {
                {
                    activeReactionTargetId = null
                    clipboardManager.setText(AnnotatedString(activeActionMessage.text))
                    copiedNoticeVisible = true
                }
            } else null,
            onForwardClick = if (actionMsgType != MessageType.CALL_LOG && !activeActionMessage.isTemporaryNote()) {
                {
                    activeReactionTargetId = null
                    forwardingMessage = activeActionMessage
                }
            } else null,
            onStarClick = if (actionMsgType != MessageType.CALL_LOG && !activeActionMessage.isTemporaryNote()) {
                {
                    activeReactionTargetId = null
                    viewModel.toggleMessageStar(activeActionMessage)
                }
            } else null,
            onSaveToVaultClick = if (actionMsgType != MessageType.CALL_LOG &&
                !activeActionMessage.isTemporaryNote() &&
                (activeActionMessage.text.isNotBlank() || !activeActionMessage.fileName.isNullOrBlank())
            ) {
                {
                    activeReactionTargetId = null
                    viewModel.saveMessageToVault(activeActionMessage, strings.savedToVaultNotice)
                }
            } else null,
            onSaveMediaClick = if (saveableKind != null && !activeActionMessage.mediaData.isNullOrBlank()) {
                {
                    activeReactionTargetId = null
                    saveMediaToDevice(activeActionMessage.mediaData, saveableKind, activeActionMessage.fileName)
                }
            } else null,
            onPinAnchorClick = {
                activeReactionTargetId = null
                viewModel.pinContextAnchor(activeActionMessage)
            },
            onReportClick = if (!isMineAction &&
                activeActionMessage.senderId.isNotBlank() &&
                actionMsgType != MessageType.CALL_LOG
            ) {
                {
                    activeReactionTargetId = null
                    reportTarget = activeActionMessage.senderId to activeActionMessage
                }
            } else null,
            onDismiss = { activeReactionTargetId = null },
        )
    }

    if (showBlockConfirmDialog && !partnerUid.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = { showBlockConfirmDialog = false },
            title = { Text(strings.blockConfirmTitle) },
            text = { Text(strings.blockConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockConfirmDialog = false
                        onSetUserBlocked(partnerUid, true)
                    },
                ) {
                    Text(strings.blockUserAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirmDialog = false }) {
                    Text(strings.cancel)
                }
            },
        )
    }

    if (showStarredSheet) {
        val starredList = remember(fullNonExpiredMessages, currentUser.uid) {
            fullNonExpiredMessages.filter { it.isStarredBy(currentUser.uid) }
        }
        StarredMessagesSheet(
            starredMessages = starredList,
            onJumpToMessage = jumpToMessageId,
            onUnstar = viewModel::toggleMessageStar,
            onDismiss = { showStarredSheet = false },
        )
    }

    val pendingStudioPcm = voiceStudioPcm
    if (pendingStudioPcm != null && conversation != null) {
        VoiceChangerStudioDialog(
            rawPcm = pendingStudioPcm.first,
            baseDurationSec = pendingStudioPcm.second,
            onDismiss = { voiceStudioPcm = null },
            onSendVoice = { b64, dur ->
                voiceStudioPcm = null
                viewModel.sendVoiceNote(
                    conversation = conversation,
                    senderName = currentUser.name,
                    base64Audio = b64,
                    durationSec = dur,
                    context = context,
                )
            },
        )
    }

    if (showChatWrappedDialog && conversation != null) {
        ChatWrappedDialog(
            conversationTitle = conversation.displayTitle(currentUser.uid, strings.isBangla),
            messages = fullNonExpiredMessages,
            memberNames = conversation.memberNames,
            onNotify = viewModel::setActionNotice,
            onError = viewModel::setActionError,
            onDismiss = { showChatWrappedDialog = false },
        )
    }

    val pendingReport = reportTarget
    if (pendingReport != null) {
        val (targetUid, targetMessage) = pendingReport
        val targetDisplayName = conversation?.memberNames?.get(targetUid)
            ?: targetMessage?.senderName
            ?: conversation?.displayTitle(currentUser.uid, strings.isBangla)
            ?: strings.memberFallback
        ReportAbuseDialog(
            targetTitle = targetDisplayName,
            snippet = targetMessage?.text?.takeIf { it.isNotBlank() },
            isSubmitting = isSubmittingReport,
            onSubmit = { reason, details ->
                viewModel.submitReport(
                    targetUid = targetUid,
                    reason = reason,
                    details = details,
                    message = targetMessage,
                ) {
                    reportTarget = null
                    viewModel.setActionNotice(strings.reportSubmittedNotice)
                }
            },
            onDismiss = { if (!isSubmittingReport) reportTarget = null },
        )
    }

    val currentCall = activeCall
    if (showCallModal && currentCall != null) {
        if (currentCall.isVideoCall()) {
            VideoCallModalDialog(
                call = currentCall,
                conversationTitle = conversation?.displayTitle(currentUser.uid, strings.isBangla) ?: strings.faizoVideoHeader,
                currentUserId = currentUser.uid,
                elapsedSeconds = callElapsedSeconds,
                isSpeakerOn = isSpeakerOn,
                isCameraEnabled = isCameraEnabled,
                isFrontCamera = isFrontCamera,
                eglContext = activeCallEglContext,
                localVideoTrack = localVideoTrack,
                remoteVideoTrack = remoteVideoTrack,
                iceState = callIceState,
                activeAudioRoute = activeAudioRoute,
                availableAudioRoutes = availableAudioRoutes,
                onOpenAudioRoutePicker = { showAudioRouteSheet = true },
                onToggleMute = { viewModel.toggleCallMute(currentCall) },
                onToggleCamera = viewModel::toggleCameraEnabled,
                onSwitchCamera = viewModel::switchCamera,
                onToggleSpeaker = {
                    val nextSpeaker = activeAudioRoute != com.example.data.model.AudioRouteOption.SPEAKER
                    isSpeakerOn = nextSpeaker
                    callAudioController.setSpeakerphone(nextSpeaker)
                },
                onDismissMinimized = {
                    minimizedCallId = currentCall.id
                    showCallModal = false
                },
                onEndCall = {
                    minimizedCallId = null
                    showCallModal = false
                    viewModel.endVoiceCall(currentCall, conversation, currentUser.name, callElapsedSeconds)
                },
            )
        } else {
            VoiceCallModalDialog(
                call = currentCall,
                conversationTitle = conversation?.displayTitle(currentUser.uid, strings.isBangla) ?: strings.faizoVoiceHeader,
                currentUserId = currentUser.uid,
                elapsedSeconds = callElapsedSeconds,
                micLevel = callMicLevel,
                isSpeakerOn = isSpeakerOn,
                iceState = callIceState,
                activeAudioRoute = activeAudioRoute,
                availableAudioRoutes = availableAudioRoutes,
                onOpenAudioRoutePicker = { showAudioRouteSheet = true },
                conversation = conversation,
                connectedMeshPeerUids = connectedMeshPeerUids,
                onToggleMute = { viewModel.toggleCallMute(currentCall) },
                onToggleSpeaker = {
                    val nextSpeaker = activeAudioRoute != com.example.data.model.AudioRouteOption.SPEAKER
                    isSpeakerOn = nextSpeaker
                    callAudioController.setSpeakerphone(nextSpeaker)
                },
                onDismissMinimized = {
                    minimizedCallId = currentCall.id
                    showCallModal = false
                },
                onEndCall = {
                    minimizedCallId = null
                    showCallModal = false
                    viewModel.endVoiceCall(currentCall, conversation, currentUser.name, callElapsedSeconds)
                },
            )
        }
    }

    if (showAudioRouteSheet && currentCall != null) {
        AudioRoutePickerSheet(
            routes = availableAudioRoutes,
            activeRoute = activeAudioRoute,
            onSelectRoute = { route ->
                isSpeakerOn = route == com.example.data.model.AudioRouteOption.SPEAKER
                callAudioController.selectAudioRoute(route)
            },
            onDismiss = { showAudioRouteSheet = false },
        )
    }

    if (showLeaveDuringCallDialog) {
        val callToEnd = activeCall
        AlertDialog(
            onDismissRequest = { showLeaveDuringCallDialog = false },
            title = { Text(strings.leaveDuringCallTitle) },
            text = { Text(strings.leaveDuringCallBody) },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveDuringCallDialog = false
                        minimizedCallId = null
                        showCallModal = false
                        if (callToEnd != null) {
                            viewModel.endVoiceCall(callToEnd, conversation, currentUser.name, callElapsedSeconds)
                        }
                        callAudioController.stopAudioSession()
                        FaizoCallForegroundService.stop(context)
                        onNavigateBack()
                    },
                    modifier = Modifier.testTag("confirm_end_call_and_leave"),
                ) {
                    Text(strings.endAndLeaveBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDuringCallDialog = false }) {
                    Text(strings.cancel)
                }
            },
        )
    }
}

internal fun isParticipatingInCall(
    call: com.example.data.model.VoiceCallSession?,
    currentUserId: String,
): Boolean {
    if (call == null || !call.isActive()) return false
    return (call.memberUids.size <= 2 && call.isConnected()) ||
        currentUserId in call.activeParticipantUids() ||
        (call.isRinging() && call.callerId == currentUserId)
}

internal fun defaultSpeakerForCall(isVideo: Boolean): Boolean = isVideo

internal fun shouldKeepOrOpenCallModal(
    call: com.example.data.model.VoiceCallSession?,
    currentUserId: String,
    isStartingCall: Boolean,
    currentlyShowing: Boolean,
    minimizedCallId: String?,
): Boolean {
    if (call == null) return isStartingCall && currentlyShowing
    if (minimizedCallId == call.id) return false
    if (isParticipatingInCall(call, currentUserId)) return true
    return currentlyShowing
}

internal fun shouldAutoAcceptCall(
    call: com.example.data.model.VoiceCallSession?,
    targetCallId: String?,
    currentUserId: String,
    autoAcceptedDone: Boolean,
): Boolean {
    if (autoAcceptedDone || targetCallId.isNullOrBlank() || call == null) return false
    if (call.id != targetCallId || !call.isActive() || call.callerId == currentUserId) return false
    return call.isRinging() || (call.memberUids.size > 2 && currentUserId !in call.activeParticipantUids())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatComposerSection(
    viewModel: ChatDetailViewModel,
    conversation: Conversation?,
    currentUserName: String,
    moodPalette: ChatMoodPalette,
    quietFocusEnabled: Boolean,
    isPeerBlocked: Boolean,
    partnerUid: String?,
    actionNotice: String?,
    actionError: String?,
    copiedNoticeVisible: Boolean,
    onDismissCopiedNotice: () -> Unit,
    isRecordingVoice: Boolean,
    recordingSeconds: Long,
    recordingAmplitude: Float,
    onStartVoiceRecording: () -> Unit,
    onCancelVoiceRecording: () -> Unit,
    onFinishVoiceRecording: () -> Unit,
    onOpenVoiceEffectsStudio: () -> Unit = {},
    onPickPhotoClick: () -> Unit,
    onTakeCameraPhotoClick: () -> Unit,
    onPickVideoClick: () -> Unit,
    onPickDocumentClick: () -> Unit,
    onCreatePollClick: () -> Unit,
    onCreateCountdownClick: () -> Unit = {},
    onOpenDoodlePadClick: () -> Unit = {},
    onOpenGamesHubClick: () -> Unit = {},
    onScheduleMessageClick: () -> Unit = {},
    pendingScheduledMessages: List<ScheduledMessageItem> = emptyList(),
    onSendScheduledNow: (ScheduledMessageItem) -> Unit = {},
    onDeleteScheduled: (ScheduledMessageItem) -> Unit = {},
    onSetUserBlocked: (targetUid: String, blocked: Boolean) -> Unit,
) {
    val strings = rememberAppStrings()
    val composerText by viewModel.composerText.collectAsStateWithLifecycle()
    val editingMessage by viewModel.editingMessage.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()
    val banglishAssist by viewModel.banglishAssist.collectAsStateWithLifecycle()
    val isAssistingBanglish by viewModel.isAssistingBanglish.collectAsStateWithLifecycle()
    val replyAnchor by viewModel.replyAnchor.collectAsStateWithLifecycle()
    val isTempNoteSelected by viewModel.isTempNoteSelected.collectAsStateWithLifecycle()
    val tempNoteTtlSeconds by viewModel.tempNoteTtlSeconds.collectAsStateWithLifecycle()
    var showAttachMenu by remember { mutableStateOf(false) }
    var showScheduledExpanded by remember { mutableStateOf(false) }

    val sendCurrentMessage: () -> Unit = {
        if (conversation != null && !isPeerBlocked && composerText.isNotBlank() && !isSending) {
            viewModel.sendMessage(
                conversation = conversation,
                senderName = currentUserName,
            )
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            HorizontalDivider(
                thickness = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            )
            val bannerNoticeText = actionNotice ?: if (copiedNoticeVisible) strings.messageCopiedNotice else null
            if (bannerNoticeText != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismissCopiedNotice()
                            viewModel.clearActionNotice()
                        },
                ) {
                    Text(
                        text = bannerNoticeText,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                    )
                }
            }

            if (actionError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.clearError() },
                ) {
                    Text(
                        text = "${actionError} (${strings.tapToDismiss})",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            if (pendingScheduledMessages.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pending_scheduled_banner"),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showScheduledExpanded = !showScheduledExpanded }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${pendingScheduledMessages.size} ${strings.scheduleBannerPrefix}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = if (showScheduledExpanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        if (showScheduledExpanded) {
                            pendingScheduledMessages.forEach { schedItem ->
                                val timeFormatted = remember(schedItem.id, schedItem.scheduledAtMillis) {
                                    SimpleDateFormat("MMM d, hh:mm a", Locale.getDefault()).format(Date(schedItem.scheduledAtMillis))
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = schedItem.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = timeFormatted,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    TextButton(
                                        onClick = { onSendScheduledNow(schedItem) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text(strings.scheduleSendNowBtn, style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(
                                        onClick = { onDeleteScheduled(schedItem) },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = strings.deleteAction,
                                            tint = ErrorRose,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isPeerBlocked && !partnerUid.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("blocked_user_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = ErrorRose,
                    )
                    Text(
                        text = strings.blockedUserBanner,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = { onSetUserBlocked(partnerUid, false) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text(strings.unblockAction)
                    }
                }
            } else {
                val activeEdit = editingMessage
                if (activeEdit != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editing_message_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.editingMessageLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = activeEdit.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = viewModel::cancelEditingMessage,
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("cancel_edit_button"),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = strings.cancel, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                val replyingTo = replyAnchor
                if (replyingTo != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Reply,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${strings.replyingToPrefix} ${replyingTo.senderName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = replyingTo.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { viewModel.setReplyAnchor(null) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = strings.cancel, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                BanglishAssistPanel(
                    result = banglishAssist,
                    isLoading = isAssistingBanglish,
                    onSelectSuggestion = viewModel::applyBanglishSuggestion,
                    onDismiss = viewModel::clearBanglishAssist,
                )

                QuietFocusAndTempNoteBar(
                    quietFocusEnabled = quietFocusEnabled,
                    isTempNoteSelected = isTempNoteSelected,
                    tempTtlSeconds = tempNoteTtlSeconds,
                    onToggleTempNote = viewModel::setTempNoteSelected,
                    onSelectTtl = viewModel::setTempNoteTtlSeconds,
                )

                if (isRecordingVoice) {
                    VoiceRecordingComposerBar(
                        elapsedSeconds = recordingSeconds,
                        amplitude = recordingAmplitude,
                        onCancel = onCancelVoiceRecording,
                        onSend = onFinishVoiceRecording,
                        onOpenEffectsStudio = onOpenVoiceEffectsStudio,
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(
                            onClick = onPickPhotoClick,
                            enabled = conversation != null && !isSending && editingMessage == null,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("attach_photo_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = strings.galleryPhotoDesc,
                                tint = moodPalette.accent,
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showAttachMenu = true },
                                enabled = conversation != null && !isSending && editingMessage == null,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("attach_more_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = strings.attachMediaDesc,
                                    tint = moodPalette.accent,
                                )
                            }
                            DropdownMenu(
                                expanded = showAttachMenu,
                                onDismissRequest = { showAttachMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(strings.takeCameraPhoto) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
                                    },
                                    onClick = {
                                        showAttachMenu = false
                                        onTakeCameraPhotoClick()
                                    },
                                    modifier = Modifier.testTag("camera_photo_button"),
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.attachVideoLabel) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Movie, contentDescription = null)
                                    },
                                    onClick = {
                                        showAttachMenu = false
                                        onPickVideoClick()
                                    },
                                    modifier = Modifier.testTag("attach_video_button"),
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.attachDocumentLabel) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Description, contentDescription = null)
                                    },
                                    onClick = {
                                        showAttachMenu = false
                                        onPickDocumentClick()
                                    },
                                    modifier = Modifier.testTag("attach_document_button"),
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.attachPollLabel) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.HowToVote, contentDescription = null)
                                    },
                                    onClick = {
                                        showAttachMenu = false
                                        onCreatePollClick()
                                    },
                                    modifier = Modifier.testTag("attach_poll_button"),
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.attachCountdownLabel) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Event, contentDescription = null)
                                    },
                                    onClick = {
                                        showAttachMenu = false
                                        onCreateCountdownClick()
                                    },
                                    modifier = Modifier.testTag("attach_countdown_button"),
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.attachDoodleLabel) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Brush, contentDescription = null)
                                    },
                                    onClick = {
                                        showAttachMenu = false
                                        onOpenDoodlePadClick()
                                    },
                                    modifier = Modifier.testTag("attach_doodle_button"),
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.attachGamesHubLabel) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.SportsEsports, contentDescription = null)
                                    },
                                    onClick = {
                                        showAttachMenu = false
                                        onOpenGamesHubClick()
                                    },
                                    modifier = Modifier.testTag("attach_games_button"),
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.attachScheduleLabel) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Schedule, contentDescription = null)
                                    },
                                    onClick = {
                                        showAttachMenu = false
                                        onScheduleMessageClick()
                                    },
                                    modifier = Modifier.testTag("attach_schedule_button"),
                                )
                            }
                        }

                        OutlinedTextField(
                            value = composerText,
                            onValueChange = viewModel::updateComposerText,
                            placeholder = {
                                Text(
                                    if (isTempNoteSelected) strings.tempComposerPlaceholder
                                    else strings.composerPlaceholder
                                )
                            },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (composerText.isNotBlank()) {
                                        IconButton(
                                            onClick = viewModel::assistBanglishDraft,
                                            enabled = !isAssistingBanglish,
                                            modifier = Modifier.testTag("banglish_assist_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Translate,
                                                contentDescription = strings.banglishPanelTitle,
                                                tint = moodPalette.accent,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    } else if (editingMessage == null) {
                                        IconButton(
                                            onClick = { viewModel.setTempNoteSelected(!isTempNoteSelected) },
                                            modifier = Modifier.testTag("temp_note_toggle_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Timer,
                                                contentDescription = strings.tempNoteLabel,
                                                tint = if (isTempNoteSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                            },
                            maxLines = 4,
                            shape = RoundedCornerShape(26.dp),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Send,
                            ),
                            keyboardActions = KeyboardActions(
                                onSend = { sendCurrentMessage() },
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                focusedBorderColor = moodPalette.accent,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("message_input"),
                        )

                        val sendBtnBrush = remember(moodPalette.sentStart, moodPalette.sentEnd) {
                            Brush.linearGradient(listOf(moodPalette.sentStart, moodPalette.sentEnd))
                        }
                        val hasDraft = composerText.isNotBlank()
                        if (hasDraft || editingMessage != null) {
                            val canSend = hasDraft && !isSending && conversation != null
                            IconButton(
                                onClick = sendCurrentMessage,
                                enabled = canSend,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(sendBtnBrush)
                                    .testTag("send_message_button"),
                            ) {
                                if (isSending) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (editingMessage != null) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = if (editingMessage != null) strings.saveEditDesc else strings.sendMessageDesc,
                                        tint = Color.White,
                                    )
                                }
                            }
                        } else {
                            IconButton(
                                onClick = onStartVoiceRecording,
                                enabled = conversation != null && !isSending,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(sendBtnBrush)
                                    .testTag("record_voice_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = strings.recordVoiceDesc,
                                    tint = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageActionsBottomSheet(
    message: ChatMessage,
    isStarred: Boolean,
    currentUserReaction: String?,
    moodPalette: ChatMoodPalette,
    onSelectReaction: (String) -> Unit,
    onDeleteClick: (() -> Unit)?,
    onEditClick: (() -> Unit)?,
    onReplyClick: () -> Unit,
    onCopyClick: (() -> Unit)?,
    onForwardClick: (() -> Unit)?,
    onStarClick: (() -> Unit)?,
    onSaveToVaultClick: (() -> Unit)? = null,
    onSaveMediaClick: (() -> Unit)?,
    onPinAnchorClick: () -> Unit,
    onReportClick: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val strings = rememberAppStrings()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val previewSnippet = remember(message.id, message.text, message.fileName, message.messageType) {
        when (message.resolvedType()) {
            MessageType.IMAGE -> message.text.takeIf { it.isNotBlank() && it != "Shared a photo" } ?: "📷 Photo"
            MessageType.VOICE -> "🎤 ${strings.voiceNoteLabel}"
            MessageType.VIDEO -> "🎥 ${message.fileName ?: message.text}"
            MessageType.FILE -> "📎 ${message.fileName ?: message.text}"
            else -> message.text
        }.take(120)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .padding(bottom = 14.dp)
                .testTag("reaction_picker_${message.id}"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (previewSnippet.isNotBlank()) {
                Text(
                    text = previewSnippet,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ReactionOptions.forEach { emoji ->
                    val selected = currentUserReaction == emoji
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) moodPalette.accent.copy(alpha = 0.20f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            )
                            .clickable { onSelectReaction(emoji) }
                            .testTag("reaction_option_$emoji"),
                    ) {
                        Text(
                            text = emoji,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                }
            }

            HorizontalDivider(
                thickness = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            )

            if (onDeleteClick != null) {
                MessageSheetActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = strings.deleteAction,
                    tint = ErrorRose,
                    containerColor = ErrorRose.copy(alpha = 0.12f),
                    testTag = "delete_message_option_${message.id}",
                    onClick = onDeleteClick,
                )
            }
            if (onEditClick != null) {
                MessageSheetActionRow(
                    icon = Icons.Rounded.Edit,
                    label = strings.editAction,
                    tint = moodPalette.accent,
                    testTag = "edit_message_option_${message.id}",
                    onClick = onEditClick,
                )
            }
            MessageSheetActionRow(
                icon = Icons.AutoMirrored.Rounded.Reply,
                label = strings.replyDesc,
                tint = MaterialTheme.colorScheme.onSurface,
                testTag = "reply_message_option_${message.id}",
                onClick = onReplyClick,
            )
            if (onCopyClick != null) {
                MessageSheetActionRow(
                    icon = Icons.Rounded.ContentCopy,
                    label = strings.copyMessageDesc,
                    tint = MaterialTheme.colorScheme.onSurface,
                    testTag = "copy_message_option_${message.id}",
                    onClick = onCopyClick,
                )
            }
            if (onForwardClick != null) {
                MessageSheetActionRow(
                    icon = Icons.AutoMirrored.Rounded.Forward,
                    label = strings.forwardAction,
                    tint = MaterialTheme.colorScheme.onSurface,
                    testTag = "forward_message_option_${message.id}",
                    onClick = onForwardClick,
                )
            }
            if (onStarClick != null) {
                MessageSheetActionRow(
                    icon = if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    label = if (isStarred) strings.unstarMessageAction else strings.starMessageAction,
                    tint = Color(0xFFD97706),
                    testTag = "star_message_option_${message.id}",
                    onClick = onStarClick,
                )
            }
            if (onSaveToVaultClick != null) {
                MessageSheetActionRow(
                    icon = Icons.Rounded.Bookmark,
                    label = strings.saveToVaultAction,
                    tint = MaterialTheme.colorScheme.primary,
                    testTag = "save_to_vault_option_${message.id}",
                    onClick = onSaveToVaultClick,
                )
            }
            if (onSaveMediaClick != null) {
                MessageSheetActionRow(
                    icon = Icons.Rounded.Download,
                    label = strings.saveToDeviceAction,
                    tint = MaterialTheme.colorScheme.onSurface,
                    testTag = "save_media_option_${message.id}",
                    onClick = onSaveMediaClick,
                )
            }
            MessageSheetActionRow(
                icon = Icons.Rounded.BookmarkAdd,
                label = strings.pinAnchorDesc,
                tint = MaterialTheme.colorScheme.onSurface,
                testTag = "pin_anchor_option_${message.id}",
                onClick = onPinAnchorClick,
            )
            if (onReportClick != null) {
                MessageSheetActionRow(
                    icon = Icons.Rounded.Flag,
                    label = strings.reportMessageAction,
                    tint = ErrorRose,
                    containerColor = ErrorRose.copy(alpha = 0.08f),
                    testTag = "report_message_option_${message.id}",
                    onClick = onReportClick,
                )
            }
        }
    }
}

@Composable
private fun MessageSheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = tint,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ChatHeaderTitleContent(
    conversation: Conversation,
    currentUserId: String,
    partnerUid: String?,
    peerPresenceMap: Map<String, UserPresence?>,
    presenceNowMillis: Long,
    moodPalette: ChatMoodPalette,
    quietFocusEnabled: Boolean,
    onGroupHeaderClick: () -> Unit,
) {
    val strings = rememberAppStrings()
    val hasPeerTyping = conversation.typingUpdatedAt.any { it.key != currentUserId }
    var typingNowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(hasPeerTyping, conversation.typingUpdatedAt) {
        if (hasPeerTyping) {
            while (true) {
                typingNowMillis = System.currentTimeMillis()
                delay(1_200L)
            }
        }
    }

    val partnerPresence = partnerUid?.let { peerPresenceMap[it] }
    val isPartnerOnline = !conversation.isGroup() &&
        partnerPresence?.isEffectivelyOnline(presenceNowMillis) == true
    val groupOnlineCount = if (conversation.isGroup()) {
        conversation.memberUids.count { uid ->
            uid != currentUserId &&
                peerPresenceMap[uid]?.isEffectivelyOnline(presenceNowMillis) == true
        }
    } else {
        0
    }
    val isAnyPeerOnline = if (conversation.isGroup()) groupOnlineCount > 0 else isPartnerOnline
    val titleText = conversation.displayTitle(currentUserId, strings.isBangla)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = conversation.isGroup(), onClick = onGroupHeaderClick)
            .padding(vertical = 2.dp)
            .testTag("chat_header_title_row"),
    ) {
        UserAvatar(
            name = titleText,
            colorIndex = conversation.displayColorIndex(currentUserId),
            isGroup = conversation.isGroup(),
            size = 38.dp,
            isOnline = if (conversation.isGroup()) (if (groupOnlineCount > 0) true else null) else isPartnerOnline,
            avatarData = conversation.displayAvatarData(currentUserId),
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = titleText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val moodLabel = if (quietFocusEnabled) strings.quietFocusLabel else conversation.resolvedMood().localizedLabel(strings.isBangla)
            val typingLabel = conversation.typingStatusLabel(currentUserId, strings.isBangla, typingNowMillis)
            val presenceText = if (conversation.isGroup()) {
                val baseMembers = if (strings.isBangla) {
                    "${conversation.memberUids.size} জন ${strings.membersLabel}"
                } else {
                    "${conversation.memberUids.size} members"
                }
                if (groupOnlineCount > 0) {
                    "$baseMembers • $groupOnlineCount ${strings.onlineLabel}"
                } else {
                    baseMembers
                }
            } else {
                partnerPresence?.statusLabel(strings.isBangla, presenceNowMillis) ?: strings.offlineLabel
            }

            if (typingLabel != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("chat_typing_indicator"),
                ) {
                    AnimatedTypingDots(
                        color = moodPalette.accent,
                        dotSize = 5.dp,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = typingLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = moodPalette.accent,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("chat_presence_status"),
                ) {
                    PresenceStatusDot(
                        isOnline = isAnyPeerOnline,
                        size = 7.dp,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "$presenceText • $moodLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAnyPeerOnline) Color(0xFF047857) else moodPalette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun MessageBubbleRow(
    message: ChatMessage,
    currentUserId: String,
    isMine: Boolean,
    isSeen: Boolean = false,
    isStarred: Boolean = false,
    isHighlighted: Boolean = false,
    currentUserReaction: String?,
    isGroup: Boolean,
    showSenderAvatar: Boolean,
    senderColorIndex: Long,
    senderAvatarData: String? = null,
    isSenderOnline: Boolean? = null,
    moodPalette: ChatMoodPalette,
    quietFocusEnabled: Boolean,
    isActiveVoice: Boolean = false,
    isPlayingVoice: Boolean,
    voiceProgressFlow: StateFlow<Float>? = null,
    translatedText: String?,
    isTranslating: Boolean,
    onOpenActions: () -> Unit,
    onSelectReaction: (String) -> Unit,
    onTranslateClick: () -> Unit,
    onReplyClick: () -> Unit,
    onJumpToReply: (String) -> Unit,
    onOpenPhoto: (String, String) -> Unit,
    onOpenVideo: (String, String) -> Unit,
    onOpenDocument: (String) -> Unit,
    onToggleVoicePlay: () -> Unit,
    onSeekVoice: (Float) -> Unit = {},
    onVotePoll: (Int?) -> Unit = {},
    memberNames: Map<String, String> = emptyMap(),
    onMakeTicTacToeMove: (Int) -> Unit = {},
    onPlayTicTacToeAgain: () -> Unit = {},
    onDropConnect4Column: (Int) -> Unit = {},
    onPlayConnect4Again: () -> Unit = {},
    onPickRpsMove: (String) -> Unit = {},
    onPlayRpsAgain: () -> Unit = {},
    onAnswerTriviaQuiz: (Int) -> Unit = {},
    onNextTriviaQuiz: () -> Unit = {},
    onJoinLudoSlot: (com.example.ui.components.LudoColor) -> Unit = {},
    onStartLudoMatch: () -> Unit = {},
    onOpenLudoBoard: () -> Unit = {},
    onPlayLudoAgain: () -> Unit = {},
) {
    val strings = rememberAppStrings()
    val haptic = LocalHapticFeedback.current
    val sentBrush = remember(moodPalette.sentStart, moodPalette.sentEnd) {
        Brush.linearGradient(listOf(moodPalette.sentStart, moodPalette.sentEnd))
    }
    val msgType = message.resolvedType()
    val isTempNote = message.isTemporaryNote()
    var remainingTempSeconds by remember(message.id, isTempNote, message.ttlSeconds, message.createdAt?.seconds) {
        mutableStateOf(
            if (isTempNote) message.remainingSeconds(System.currentTimeMillis()) else null
        )
    }
    if (isTempNote) {
        LaunchedEffect(message.id, message.ttlSeconds, message.createdAt?.seconds) {
            while (true) {
                val rem = message.remainingSeconds(System.currentTimeMillis())
                remainingTempSeconds = rem
                if (rem == null || rem <= 0L) break
                delay(1_000L)
            }
        }
    }
    val remSnap = remainingTempSeconds
    val bubbleAlpha = if (remSnap != null && remSnap <= 10L) {
        (remSnap.toFloat() / 10f).coerceIn(0.25f, 1f)
    } else {
        1f
    }
    val triggerLongPressPicker: () -> Unit = remember(onOpenActions, haptic) {
        {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onOpenActions()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (bubbleAlpha < 0.999f) Modifier.graphicsLayer { alpha = bubbleAlpha } else Modifier)
            .testTag("message_row_${message.id}"),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
    ) {
        if (isGroup && !isMine && showSenderAvatar) {
            Text(
                text = message.senderName,
                style = MaterialTheme.typography.labelSmall,
                color = moodPalette.accent,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 42.dp, bottom = 3.dp),
            )
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (!isMine) {
                if (showSenderAvatar) {
                    UserAvatar(
                        name = message.senderName.ifBlank { strings.memberFallback },
                        colorIndex = senderColorIndex,
                        size = 30.dp,
                        isOnline = isSenderOnline,
                        avatarData = senderAvatarData,
                    )
                } else {
                    Spacer(Modifier.width(30.dp))
                }
                Spacer(Modifier.width(8.dp))
            }

            val bubbleShape = remember(isMine) {
                RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (isMine) 18.dp else 4.dp,
                    bottomEnd = if (isMine) 4.dp else 18.dp,
                )
            }

            val bubbleModifier = Modifier
                .widthIn(max = 300.dp)
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = {
                        if (
                            msgType != MessageType.IMAGE &&
                            msgType != MessageType.VIDEO &&
                            msgType != MessageType.FILE &&
                            msgType != MessageType.CALL_LOG &&
                            msgType != MessageType.POLL &&
                            msgType != MessageType.GAME &&
                            msgType != MessageType.COUNTDOWN
                        ) {
                            onOpenActions()
                        }
                    },
                    onLongClick = triggerLongPressPicker,
                )
                .testTag("message_bubble_${message.id}")

            if (isMine) {
                Surface(
                    modifier = bubbleModifier,
                    shape = bubbleShape,
                    color = Color.Transparent,
                    border = if (isHighlighted) BorderStroke(2.5.dp, moodPalette.accent) else null,
                ) {
                    Box(modifier = Modifier.background(sentBrush)) {
                        MessageBubbleInner(
                            message = message,
                            currentUserId = currentUserId,
                            msgType = msgType,
                            isMine = true,
                            isSeen = isSeen,
                            isStarred = isStarred,
                            moodPalette = moodPalette,
                            remainingTempSeconds = remainingTempSeconds,
                            isActiveVoice = isActiveVoice,
                            isPlayingVoice = isPlayingVoice,
                            voiceProgressFlow = voiceProgressFlow,
                            translatedText = translatedText,
                            isTranslating = isTranslating,
                            onTranslateClick = onTranslateClick,
                            onReplyClick = onReplyClick,
                            onReactionIconClick = onOpenActions,
                            onLongPress = triggerLongPressPicker,
                            onJumpToReply = onJumpToReply,
                            onOpenPhoto = onOpenPhoto,
                            onOpenVideo = onOpenVideo,
                            onOpenDocument = onOpenDocument,
                            onToggleVoicePlay = onToggleVoicePlay,
                            onSeekVoice = onSeekVoice,
                            onVotePoll = onVotePoll,
                            memberNames = memberNames,
                            onMakeTicTacToeMove = onMakeTicTacToeMove,
                            onPlayTicTacToeAgain = onPlayTicTacToeAgain,
                            onDropConnect4Column = onDropConnect4Column,
                            onPlayConnect4Again = onPlayConnect4Again,
                            onPickRpsMove = onPickRpsMove,
                            onPlayRpsAgain = onPlayRpsAgain,
                            onAnswerTriviaQuiz = onAnswerTriviaQuiz,
                            onNextTriviaQuiz = onNextTriviaQuiz,
                            onJoinLudoSlot = onJoinLudoSlot,
                            onStartLudoMatch = onStartLudoMatch,
                            onOpenLudoBoard = onOpenLudoBoard,
                            onPlayLudoAgain = onPlayLudoAgain,
                        )
                    }
                }
            } else {
                Surface(
                    modifier = bubbleModifier,
                    shape = bubbleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = if (isHighlighted) {
                        BorderStroke(2.5.dp, moodPalette.accent)
                    } else {
                        BorderStroke(1.dp, moodPalette.receivedBorder)
                    },
                    tonalElevation = if (isHighlighted) 4.dp else 1.dp,
                ) {
                    MessageBubbleInner(
                        message = message,
                        currentUserId = currentUserId,
                        msgType = msgType,
                        isMine = false,
                        isSeen = false,
                        isStarred = isStarred,
                        moodPalette = moodPalette,
                        remainingTempSeconds = remainingTempSeconds,
                        isActiveVoice = isActiveVoice,
                        isPlayingVoice = isPlayingVoice,
                        voiceProgressFlow = voiceProgressFlow,
                        translatedText = translatedText,
                        isTranslating = isTranslating,
                        onTranslateClick = onTranslateClick,
                        onReplyClick = onReplyClick,
                        onReactionIconClick = onOpenActions,
                        onLongPress = triggerLongPressPicker,
                        onJumpToReply = onJumpToReply,
                        onOpenPhoto = onOpenPhoto,
                        onOpenVideo = onOpenVideo,
                        onOpenDocument = onOpenDocument,
                        onToggleVoicePlay = onToggleVoicePlay,
                        onSeekVoice = onSeekVoice,
                        onVotePoll = onVotePoll,
                        memberNames = memberNames,
                        onMakeTicTacToeMove = onMakeTicTacToeMove,
                        onPlayTicTacToeAgain = onPlayTicTacToeAgain,
                        onDropConnect4Column = onDropConnect4Column,
                        onPlayConnect4Again = onPlayConnect4Again,
                        onPickRpsMove = onPickRpsMove,
                        onPlayRpsAgain = onPlayRpsAgain,
                        onAnswerTriviaQuiz = onAnswerTriviaQuiz,
                        onNextTriviaQuiz = onNextTriviaQuiz,
                        onJoinLudoSlot = onJoinLudoSlot,
                        onStartLudoMatch = onStartLudoMatch,
                        onOpenLudoBoard = onOpenLudoBoard,
                        onPlayLudoAgain = onPlayLudoAgain,
                    )
                }
            }
        }

        if (!quietFocusEnabled && message.reactions.isNotEmpty()) {
            val grouped = message.reactions.values.groupingBy { it }.eachCount()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(
                    top = 4.dp,
                    start = if (isMine) 4.dp else 40.dp,
                    end = 4.dp,
                ),
            ) {
                grouped.forEach { (emoji, count) ->
                    val isSelectedByMe = currentUserReaction == emoji
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSelectedByMe) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelectedByMe) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                        modifier = Modifier
                            .clickable { onSelectReaction(emoji) }
                            .testTag("reaction_badge_${message.id}_$emoji"),
                    ) {
                        Text(
                            text = if (count > 1) "$emoji $count" else emoji,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelectedByMe) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelectedByMe) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubbleInner(
    message: ChatMessage,
    currentUserId: String,
    msgType: MessageType,
    isMine: Boolean,
    isSeen: Boolean,
    isStarred: Boolean = false,
    moodPalette: ChatMoodPalette,
    remainingTempSeconds: Long?,
    isActiveVoice: Boolean = false,
    isPlayingVoice: Boolean,
    voiceProgressFlow: StateFlow<Float>? = null,
    translatedText: String?,
    isTranslating: Boolean,
    onTranslateClick: () -> Unit,
    onReplyClick: () -> Unit,
    onReactionIconClick: () -> Unit,
    onLongPress: () -> Unit,
    onJumpToReply: (String) -> Unit,
    onOpenPhoto: (String, String) -> Unit,
    onOpenVideo: (String, String) -> Unit,
    onOpenDocument: (String) -> Unit,
    onToggleVoicePlay: () -> Unit,
    onSeekVoice: (Float) -> Unit = {},
    onVotePoll: (Int?) -> Unit = {},
    memberNames: Map<String, String> = emptyMap(),
    onMakeTicTacToeMove: (Int) -> Unit = {},
    onPlayTicTacToeAgain: () -> Unit = {},
    onDropConnect4Column: (Int) -> Unit = {},
    onPlayConnect4Again: () -> Unit = {},
    onPickRpsMove: (String) -> Unit = {},
    onPlayRpsAgain: () -> Unit = {},
    onAnswerTriviaQuiz: (Int) -> Unit = {},
    onNextTriviaQuiz: () -> Unit = {},
    onJoinLudoSlot: (com.example.ui.components.LudoColor) -> Unit = {},
    onStartLudoMatch: () -> Unit = {},
    onOpenLudoBoard: () -> Unit = {},
    onPlayLudoAgain: () -> Unit = {},
) {
    val strings = rememberAppStrings()
    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val metaColor = if (isMine) Color.White.copy(alpha = 0.80f) else MaterialTheme.colorScheme.onSurfaceVariant
    val pillBg = if (isMine) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
        if (message.isForwarded()) {
            Text(
                text = "↪ ${strings.forwardedFromPrefix} ${message.forwardedFromName.orEmpty()}",
                style = MaterialTheme.typography.labelSmall,
                fontStyle = FontStyle.Italic,
                color = metaColor,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }

        if (message.hasReplyAnchor()) {
            Surface(
                color = if (isMine) Color.White.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        message.replyToMessageId?.let(onJumpToReply)
                    },
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(
                        text = message.replyToSenderName.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isMine) Color.White else MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = message.replyToSnippet.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = textColor.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        when {
            msgType == MessageType.IMAGE && !message.mediaData.isNullOrBlank() -> {
                PhotoMessageContent(
                    base64Image = message.mediaData,
                    caption = message.text,
                    isMine = isMine,
                    onOpenLightbox = { onOpenPhoto(message.mediaData, message.text) },
                    onLongPress = onLongPress,
                )
            }

            msgType == MessageType.VOICE && !message.mediaData.isNullOrBlank() -> {
                val activeProgress = if (isActiveVoice && voiceProgressFlow != null) {
                    voiceProgressFlow.collectAsStateWithLifecycle().value
                } else {
                    0f
                }
                VoiceNoteMessageContent(
                    isMine = isMine,
                    isPlaying = isPlayingVoice,
                    progress = activeProgress,
                    durationSec = message.mediaDurationSec ?: 5L,
                    onTogglePlay = onToggleVoicePlay,
                    isActive = isActiveVoice,
                    onSeek = onSeekVoice,
                    onClick = onReactionIconClick,
                    onLongPress = onLongPress,
                )
            }

            msgType == MessageType.VIDEO && !message.mediaData.isNullOrBlank() -> {
                VideoMessageContent(
                    videoUrl = message.mediaData,
                    fileName = message.fileName,
                    fileSizeBytes = message.fileSizeBytes,
                    durationSec = message.mediaDurationSec,
                    caption = message.text,
                    isMine = isMine,
                    onOpenVideo = {
                        onOpenVideo(
                            message.mediaData,
                            message.fileName ?: message.text,
                        )
                    },
                    onLongPress = onLongPress,
                )
            }

            msgType == MessageType.FILE && !message.mediaData.isNullOrBlank() -> {
                FileDocumentMessageContent(
                    fileUrl = message.mediaData,
                    fileName = message.fileName,
                    fileSizeBytes = message.fileSizeBytes,
                    fallbackText = message.text,
                    isMine = isMine,
                    onOpenDocument = onOpenDocument,
                    onLongPress = onLongPress,
                )
            }

            msgType == MessageType.CALL_LOG -> {
                val isMissedOrDeclined = isMissedOrDeclinedCallLog(message.text)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (isVideoCallLog(message.text)) {
                            Icons.Rounded.Videocam
                        } else {
                            Icons.Rounded.Call
                        },
                        contentDescription = null,
                        tint = if (isMissedOrDeclined && !isMine) ErrorRose else textColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = localizedCallLogDisplay(message.text, strings.isBangla),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (isMissedOrDeclined && !isMine) ErrorRose else textColor,
                    )
                }
            }

            msgType == MessageType.POLL && message.pollOptions.size >= 2 -> {
                PollMessageContent(
                    message = message,
                    currentUserId = currentUserId,
                    isMine = isMine,
                    onVote = onVotePoll,
                )
            }

            msgType == MessageType.GAME && message.isTicTacToeGame() -> {
                com.example.ui.components.TicTacToeMessageContent(
                    message = message,
                    currentUserId = currentUserId,
                    memberNames = memberNames,
                    isMine = isMine,
                    onMakeMove = onMakeTicTacToeMove,
                    onPlayAgain = onPlayTicTacToeAgain,
                )
            }

            msgType == MessageType.GAME && message.isConnectFourGame() -> {
                ConnectFourMessageContent(
                    message = message,
                    currentUserId = currentUserId,
                    memberNames = memberNames,
                    isMine = isMine,
                    onDropColumn = onDropConnect4Column,
                    onPlayAgain = onPlayConnect4Again,
                )
            }

            msgType == MessageType.GAME && message.isRpsGame() -> {
                RpsMessageContent(
                    message = message,
                    currentUserId = currentUserId,
                    memberNames = memberNames,
                    isMine = isMine,
                    onPickMove = onPickRpsMove,
                    onPlayAgain = onPlayRpsAgain,
                )
            }

            msgType == MessageType.GAME && message.isTriviaQuizGame() -> {
                TriviaQuizMessageContent(
                    message = message,
                    currentUserId = currentUserId,
                    isMine = isMine,
                    onSelectOption = onAnswerTriviaQuiz,
                    onNextQuestion = onNextTriviaQuiz,
                )
            }

            msgType == MessageType.GAME && message.isLudoGame() -> {
                com.example.ui.components.LudoMiniChatCard(
                    message = message,
                    currentUserId = currentUserId,
                    memberNames = memberNames,
                    onJoinSlot = onJoinLudoSlot,
                    onStartMatch = onStartLudoMatch,
                    onOpenBoard = onOpenLudoBoard,
                    onRematch = onPlayLudoAgain,
                )
            }

            msgType == MessageType.COUNTDOWN && message.isCountdownCard() -> {
                CountdownMessageContent(
                    message = message,
                    isMine = isMine,
                )
            }

            else -> {
                LinkifiedMessageText(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = textColor,
                    linkColor = if (isMine) Color(0xFFBAE6FD) else moodPalette.accent,
                )
            }
        }

        if (remainingTempSeconds != null) {
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = metaColor,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${strings.fadesInPrefix} ${formatDuration(remainingTempSeconds)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = metaColor,
                )
            }
        }

        if (translatedText != null) {
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isMine) Color.White.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    )
            ) {
                Text(
                    text = translatedText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isMine) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        val timeLabel = remember(message.createdAt?.seconds, strings.isBangla) {
            formatRelativeTime(message.createdAt, strings.isBangla)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = timeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = metaColor,
            )

            if (message.isEdited()) {
                Text(
                    text = strings.editedTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = metaColor,
                )
            }

            if (isStarred) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = strings.starMessageAction,
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(13.dp),
                )
            }

            if (isMine && msgType != MessageType.CALL_LOG) {
                val isPending = message.isPendingSync
                Icon(
                    imageVector = when {
                        isPending -> Icons.Rounded.Schedule
                        isSeen -> Icons.Rounded.DoneAll
                        else -> Icons.Rounded.Done
                    },
                    contentDescription = when {
                        isPending -> strings.queuedOfflineDesc
                        isSeen -> strings.seenDesc
                        else -> strings.sentDesc
                    },
                    tint = when {
                        isPending -> metaColor.copy(alpha = 0.72f)
                        isSeen -> Color(0xFF7DD3FC)
                        else -> metaColor.copy(alpha = 0.78f)
                    },
                    modifier = Modifier.size(14.dp),
                )
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(pillBg)
                    .clickable(enabled = !isTranslating, onClick = onTranslateClick)
                    .padding(horizontal = 7.dp, vertical = 3.dp)
                    .testTag("translate_msg_button"),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isTranslating) {
                        CircularProgressIndicator(modifier = Modifier.size(11.dp), strokeWidth = 1.5.dp, color = metaColor)
                    } else {
                        Icon(Icons.Rounded.Translate, contentDescription = strings.bnEnToggle, tint = metaColor, modifier = Modifier.size(12.dp))
                    }
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = if (translatedText != null) strings.hideTranslation else strings.bnEnToggle,
                        style = MaterialTheme.typography.labelSmall,
                        color = metaColor,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(pillBg)
                    .clickable(onClick = onReplyClick)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Reply,
                    contentDescription = strings.replyDesc,
                    tint = metaColor,
                    modifier = Modifier.size(13.dp),
                )
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(pillBg)
                    .clickable(onClick = onReactionIconClick)
                    .padding(horizontal = 6.dp, vertical = 3.dp)
                    .testTag("message_more_options_${message.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = strings.reactOrPinDesc,
                    tint = metaColor,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}
