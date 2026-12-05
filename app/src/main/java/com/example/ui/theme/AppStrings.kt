package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.model.AppLanguage

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }

@Composable
fun rememberAppStrings(): AppStrings {
    val language = LocalAppLanguage.current
    return if (language == AppLanguage.BANGLA) BanglaAppStrings else EnglishAppStrings
}

@Immutable
interface AppStrings {
    val isBangla: Boolean

    // Tabs & top headers
    val tabHome: String
    val tabChats: String
    val tabProfile: String
    val appTitle: String
    val unableToLoadProfile: String
    val okLabel: String

    // Login screen
    val loginSubtitle: String
    val welcomeTitle: String
    val welcomeSubtitle: String
    val signInCardTitle: String
    val signInCardSubtitle: String
    val checkingGmailSession: String
    val signingInGmail: String
    val continueWithGmail: String
    val connectHassleFree: String
    val badgeRealTimeChat: String
    val badgeVoiceCall: String
    val badgeVideoCall: String
    val badgeVoiceMessage: String
    val badgePhotoSend: String
    val loginFooterNote: String

    // Onboarding screen
    val completeProfileHeader: String
    val switchAccount: String
    val finishProfileTitle: String
    val finishProfileBody: String
    val verifiedGmailAccount: String
    val displayNameLabel: String
    val displayNamePlaceholder: String
    val bdMobileLabel: String
    val bdMobileSupporting: String
    val savingProfile: String
    val saveProfileStartChatting: String

    // Home screen
    val welcomePrefix: String
    val readyToChat: String
    val unreadSingle: String
    val unreadPlural: String
    val featuresHeading: String
    val availableBadge: String
    val groupChatsTitle: String
    val groupChatsSubtitle: String
    val findFriendsTitle: String
    val findFriendsSubtitle: String
    val inviteOthersTitle: String
    val inviteOthersSubtitle: String
    val aboutFaizoTitle: String
    val aboutFaizoBody: String

    // Chat list screen
    val searchChatsPlaceholder: String
    val clearSearchDesc: String
    val searchingAllChats: String
    val conversationsMatchSuffix: String
    val messagesMatchSuffix: String
    val filterAll: String
    val filterDirect: String
    val filterGroups: String
    val filterUnread: String
    val filterArchived: String
    val loadingConversations: String
    val couldNotLoadChats: String
    val retry: String
    val noMatchingConversations: String
    val resetSearchFilters: String
    val emptyChatsTitle: String
    val emptyChatsSubtitle: String
    val emptyArchivedTitle: String
    val emptyArchivedSubtitle: String
    val onlineLabel: String
    val offlineLabel: String
    val conversationsHeader: String
    val messagesHeader: String
    val youPrefix: String
    val sayHelloOnFaizo: String
    val participantPrefix: String
    val memberFallback: String
    val archiveChatAction: String
    val unarchiveChatAction: String
    val startNewChatDesc: String

    // Discovery, Group Management, Invite
    val startConversation: String
    val newDirectChat: String
    val newDirectChatSub: String
    val newGroupChat: String
    val newGroupChatSub: String
    val findFriendsHint: String
    val gmailOrPhonePlaceholder: String
    val pickPhoneContact: String
    val contactNoPhoneHint: String
    val contactReadErrorHint: String
    val noContactsAppHint: String
    val searchingDirectory: String
    val startChatAction: String
    val noFriendFoundHint: String
    val inviteViaShare: String
    val sendSmsInvite: String
    val savedContactsTitle: String
    val noSavedContactsYet: String
    val noSavedContactMatchPrefix: String
    val noSavedContactMatchSuffix: String
    val createGroupTitle: String
    val groupNameLabel: String
    val groupNamePlaceholder: String
    val selectFriendsLabel: String
    val selectedSuffix: String
    val noContactsYetTitle: String
    val noContactsYetBody: String
    val enterGroupNameError: String
    val selectOneFriendError: String
    val creatingGroup: String
    val inviteFriendsTitle: String
    val inviteFriendsSubtitle: String
    val inviteShareMessage: String
    val copiedLabel: String
    val copyLabel: String
    val shareLabel: String
    val groupInfoTitle: String
    val renameGroupLabel: String
    val saveName: String
    val changeGroupPhoto: String
    val removePhoto: String
    val addMembersTitle: String
    val addSelectedMembers: String
    val leaveGroup: String
    val leaveGroupConfirmTitle: String
    val leaveGroupConfirmBody: String
    val membersLabel: String
    val youSuffix: String
    val minMembersToLeaveHint: String

    // Chat screen, Edit/Forward/Block/Pagination & Calls
    val backToChatsDesc: String
    val conversationFallbackTitle: String
    val loadOlderMessages: String
    val startVoiceCallDesc: String
    val startVideoCallDesc: String
    val moodStylingDesc: String
    val toggleQuietFocusDesc: String
    val refreshSmartRepliesDesc: String
    val cameraPhotoDesc: String
    val galleryPhotoDesc: String
    val composerPlaceholder: String
    val tempComposerPlaceholder: String
    val sendMessageDesc: String
    val recordVoiceDesc: String
    val sendVoice: String
    val voiceNoteLabel: String
    val recordingLabel: String
    val discardVoiceDesc: String
    val incomingCallTitle: String
    val incomingVideoCallTitle: String
    val incomingCallSubtitle: String
    val incomingVideoCallSubtitle: String
    val acceptCall: String
    val declineCall: String
    val callingViaFaizo: String
    val tapForCallControls: String
    val faizoVoiceHeader: String
    val faizoVideoHeader: String
    val ringingLabel: String
    val webrtcConnecting: String
    val webrtcLiveAudio: String
    val webrtcLiveVideo: String
    val webrtcReconnecting: String
    val connectionIssue: String
    val connectionFailedNetwork: String
    val minimizeCallDesc: String
    val leaveDuringCallTitle: String
    val leaveDuringCallBody: String
    val endAndLeaveBtn: String
    val muteLabel: String
    val unmuteLabel: String
    val endLabel: String
    val speakerLabel: String
    val cameraOnLabel: String
    val cameraOffLabel: String
    val flipCameraLabel: String
    val editedTag: String
    val editingMessageLabel: String
    val saveEditDesc: String
    val forwardedFromPrefix: String
    val editAction: String
    val forwardAction: String
    val deleteAction: String
    val deleteMessageConfirmTitle: String
    val deleteMessageConfirmBody: String
    val forwardSheetTitle: String
    val noForwardTargets: String
    val seenDesc: String
    val sentDesc: String
    val queuedOfflineDesc: String
    val blockUserAction: String
    val unblockUserAction: String
    val blockConfirmTitle: String
    val blockConfirmBody: String
    val blockedUserBanner: String
    val clearChatAction: String
    val clearChatConfirmTitle: String
    val clearChatConfirmBody: String
    val searchInChatDesc: String
    val searchInChatPlaceholder: String
    val noMatchesFound: String
    val prevMatchDesc: String
    val nextMatchDesc: String
    val sharedMediaAction: String
    val sharedMediaTitle: String
    val mediaTabPhotos: String
    val mediaTabVideos: String
    val mediaTabVoice: String
    val mediaTabFiles: String
    val noSharedPhotos: String
    val noSharedVideos: String
    val noSharedVoice: String
    val noSharedFiles: String
    val attachMediaDesc: String
    val attachVideoLabel: String
    val attachDocumentLabel: String
    val videoAttachmentTag: String
    val documentAttachmentTag: String
    val playVideoAction: String
    val openDocumentAction: String
    val uploadingMediaLabel: String
    val removeContactDesc: String
    val removeContactConfirmTitle: String
    val removeContactConfirmBody: String
    val missedCallNoAnswer: String
    val couldNotLoadMessages: String
    val startConversationTitle: String
    val startConversationBody: String
    val sayAssalamuAlaikum: String
    val tapToDismiss: String
    val threadAnchorLabel: String
    val replyingToPrefix: String
    val quietFocusLabel: String
    val autoFadingNoteLabel: String
    val tempNoteLabel: String
    val banglishPanelTitle: String
    val craftingBanglish: String
    val moodStyleTitle: String
    val moodStyleSub: String
    val adaptMoodWithAi: String
    val activeLabel: String
    val smartRepliesTitle: String
    val smartReplyBoth: String
    val craftingSmartReplies: String
    val tapSendHoldEdit: String
    val fadesInPrefix: String
    val hideTranslation: String
    val bnEnToggle: String
    val replyDesc: String
    val reactOrPinDesc: String
    val pinAnchorDesc: String
    val refMessageGoneError: String
    val cameraUnavailableError: String
    val micPermissionRequired: String
    val cameraMicPermissionRequired: String
    val cameraPermissionRequired: String
    val voiceTooShortError: String

    // Profile screen
    val verifiedBdAccount: String
    val phoneNumberLabel: String
    val emailLabel: String
    val notSetLabel: String
    val bioLabel: String
    val bioPlaceholder: String
    val noBioAdded: String
    val editBioAction: String
    val privacyTitle: String
    val privacySubtitle: String
    val showOnlineStatusTitle: String
    val showOnlineStatusDesc: String
    val lastSeenHiddenLabel: String
    val changeProfilePhoto: String
    val chooseFromGallery: String
    val takeCameraPhoto: String
    val removeProfilePhoto: String
    val editNameOrNumber: String
    val blockedUsersTitle: String
    val blockedUsersSubtitle: String
    val noBlockedUsers: String
    val unblockAction: String
    val appearanceTitle: String
    val appearanceSubtitle: String
    val themeSystemTitle: String
    val themeSystemSub: String
    val themeLightTitle: String
    val themeLightSub: String
    val themeDarkTitle: String
    val themeDarkSub: String
    val themeBadgeSystem: String
    val themeBadgeLight: String
    val themeBadgeDark: String
    val languageTitle: String
    val languageSubtitle: String
    val notificationsTitle: String
    val notificationsEnabledDesc: String
    val notificationsDisabledDesc: String
    val enableNotificationsBtn: String
    val testNotificationSoundBtn: String
    val openNotificationSettingsBtn: String
    val notificationChannelMutedWarning: String
    val notificationHeadsUpDisabledWarning: String
    val batteryOptimizationTitle: String
    val batteryOptimizationUnrestrictedDesc: String
    val batteryOptimizationRestrictedDesc: String
    val openBatterySettingsBtn: String
    val allowUnrestrictedBatteryBtn: String
    val autoStartTitle: String
    val autoStartPendingDesc: String
    val autoStartConfirmedDesc: String
    val openAutoStartBtn: String
    val recheckAutoStartBtn: String
    val bgSetupDialogTitle: String
    val bgSetupDialogBody: String
    val bgSetupBatteryStepTitle: String
    val bgSetupBatteryAllowedLabel: String
    val bgSetupBatteryNeededLabel: String
    val bgSetupAutoStartStepTitle: String
    val bgSetupAutoStartGuide: String
    val bgSetupDoneBtn: String
    val bgSetupLaterBtn: String
    val testNotificationSentBody: String
    val backgroundNoteDesc: String
    val inAppBannerOpenAction: String
    val inAppBannerDismissDesc: String
    val instantBgAlertsTitle: String
    val instantBgAlertsDesc: String
    val versionCountryLabel: String
    val logOut: String
    val logoutConfirmTitle: String
    val logoutConfirmBody: String
    val cancel: String
    val save: String

    // Per-chat mute, group moderation, copy, media captions, PDF viewer & account deletion
    val muteChatAction: String
    val unmuteChatAction: String
    val mutedBadgeLabel: String
    val groupCreatorBadge: String
    val removeMemberAction: String
    val removeMemberConfirmTitle: String
    val removeMemberConfirmBody: String
    val minMembersToRemoveHint: String
    val copyMessageDesc: String
    val messageCopiedNotice: String
    val mediaCaptionDialogPhotoTitle: String
    val mediaCaptionDialogVideoTitle: String
    val captionPlaceholder: String
    val sendAction: String
    val pdfViewerTitle: String
    val pdfLoadingLabel: String
    val pdfPageCounterLabel: String
    val openExternallyAction: String
    val pdfLoadError: String
    val deleteAccountTitle: String
    val deleteAccountSubtitle: String
    val deleteAccountConfirmTitle: String
    val deleteAccountConfirmBody: String
    val deletingAccountLabel: String
    val reauthRequiredTitle: String
    val reauthRequiredBody: String
    val reauthAndDeleteAction: String

    // Connectivity, Bluetooth/mesh calls, upload progress/retry, save/share, scroll pill, stars & reports
    val offlineBannerTitle: String
    val offlineBannerSubtitle: String
    val audioRouteTitle: String
    val routeBluetoothLabel: String
    val routeHeadsetLabel: String
    val routeSpeakerLabel: String
    val routeEarpieceLabel: String
    val groupCallMeshBadge: String
    val groupCallFullError: String
    val groupCallParticipantsPrefix: String
    val peerConnectedLabel: String
    val peerJoiningLabel: String
    val uploadingPctLabel: String
    val uploadFailedLabel: String
    val retryUploadAction: String
    val cancelUploadAction: String
    val saveToDeviceAction: String
    val savedToDeviceNotice: String
    val saveFailedError: String
    val shareMediaAction: String
    val scrollToBottomDesc: String
    val newMessagesBadgeSuffix: String
    val starredMessagesAction: String
    val starredMessagesTitle: String
    val noStarredMessages: String
    val starMessageAction: String
    val unstarMessageAction: String
    val reportUserAction: String
    val reportMessageAction: String
    val reportDialogTitle: String
    val reportReasonSpam: String
    val reportReasonHarassment: String
    val reportReasonInappropriate: String
    val reportReasonImpersonation: String
    val reportReasonOther: String
    val reportDetailsPlaceholder: String
    val submitReportAction: String
    val reportSubmittedNotice: String

    // Release polish: call history tab, offline text queue, delete group, policy & full-screen calls
    val filterCalls: String
    val emptyCallsTitle: String
    val emptyCallsSubtitle: String
    val callsRefreshAction: String
    val callOutcomeMissed: String
    val callOutcomeDeclined: String
    val callOutcomeOutgoing: String
    val callOutcomeIncoming: String
    val callTypeVideo: String
    val callTypeVoice: String
    val sendingMessageLabel: String
    val sendFailedLabel: String
    val deleteGroupAction: String
    val deleteGroupConfirmTitle: String
    val deleteGroupConfirmBody: String
    val privacyPolicyTitle: String
    val privacyPolicyAction: String
    val fullScreenCallsTitle: String
    val fullScreenCallsEnabledDesc: String
    val fullScreenCallsDisabledDesc: String
    val openSettingsAction: String
    val searchCallsPlaceholder: String
    val callsMatchSuffix: String
    val noMatchingCallsTitle: String
    val noMatchingCallsSubtitle: String

    // Offline Nearby Walkie-Talkie, Multi-Hop Mesh & SOS Beacon
    val nearbyMeshCardTitle: String
    val nearbyMeshCardSubtitle: String
    val freeOfflineBadge: String
    val nearbyMeshScreenTitle: String
    val nearbyStartMeshBtn: String
    val nearbyStopMeshBtn: String
    val nearbyPeersConnectedLabel: String
    val nearbyPeersDiscoveredLabel: String
    val nearbyHoldToTalk: String
    val nearbySpeakingNow: String
    val nearbyReceivingVoice: String
    val nearbyMeshChatPlaceholder: String
    val nearbySendPhotoAction: String
    val nearbyNoPeersHint: String
    val nearbyPermissionsTitle: String
    val nearbyPermissionsBody: String
    val nearbyGrantPermissionsBtn: String
    val sosTriggerButton: String
    val sosConfirmTitle: String
    val sosConfirmBody: String
    val sosNotePlaceholder: String
    val sosSendNowAction: String
    val sosTorchStrobeOn: String
    val sosTorchStrobeOff: String
    val sosAlertBannerTitle: String
    val sosDismissAlert: String
    val sosAttachGpsTitle: String
    val sosGpsReadyLabel: String
    val sosGpsPermissionMissing: String
    val sosGrantGpsBtn: String
    val sosOpenInMapAction: String
    val sosCoordsCopiedNotice: String

    // QR Instant Friend Connect
    val qrConnectCardTitle: String
    val qrConnectCardSubtitle: String
    val myQrCodeBtn: String
    val scanQrCodeBtn: String
    val myQrTitle: String
    val myQrSubtitle: String
    val scanQrTitle: String
    val scanQrHint: String
    val qrInvalidNotice: String
    val qrCameraPermissionBody: String
    val grantCameraPermissionBtn: String

    // Biometric Lock & Screenshot Protection
    val biometricLockTitle: String
    val biometricLockDesc: String
    val biometricUnavailableNotice: String
    val screenshotProtectionTitle: String
    val screenshotProtectionDesc: String
    val appLockedTitle: String
    val appLockedSubtitle: String
    val unlockAppButton: String

    // Group Polls & Photo Drawing Editor
    val attachPollLabel: String
    val createPollTitle: String
    val pollQuestionLabel: String
    val pollOptionPrefix: String
    val addPollOptionAction: String
    val pollSendAction: String
    val pollVotesSingular: String
    val pollVotesPlural: String
    val pollTapToVoteHint: String
    val editDrawPhotoBtn: String
    val drawPhotoTitle: String
    val drawUndoAction: String
    val drawClearAction: String
    val drawDoneAction: String
    val drawAddTextPlaceholder: String

    // Nearby File Drop, Offline Compass Radar & Morse Signal
    val nearbySendFileAction: String
    val nearbyFileTransferring: String
    val nearbyFileOpenAction: String
    val compassRadarAction: String
    val compassRadarTitle: String
    val compassTargetPrefix: String
    val compassWaitingGps: String
    val compassNoSensorHint: String
    val compassDistanceAway: String
    val morseSignalAction: String
    val morseDialogTitle: String
    val morseInputLabel: String
    val morsePlaySoundToggle: String
    val morseLoopToggle: String
    val morseSpeedLabel: String
    val morseStartBtn: String
    val morseStopBtn: String
    val morseNoFlashNotice: String

    // In-Chat Tic-Tac-Toe, Personal Saved Messages Vault & Scheduled Messages
    val attachTicTacToeLabel: String
    val ticTacToeTitle: String
    val ticTacToeYourTurn: String
    val ticTacToeWaitingTurn: String
    val ticTacToeTapToJoin: String
    val ticTacToeYouWon: String
    val ticTacToeYouLost: String
    val ticTacToeWinnerPrefix: String
    val ticTacToeDraw: String
    val ticTacToePlayAgain: String
    val savedVaultTitle: String
    val savedVaultSubtitle: String
    val savedVaultNotePlaceholder: String
    val savedVaultEmptyTitle: String
    val savedVaultEmptySubtitle: String
    val saveToVaultAction: String
    val savedToVaultNotice: String
    val savedVaultCategoryNote: String
    val savedVaultCategoryLink: String
    val savedVaultCategoryReminder: String
    val attachScheduleLabel: String
    val scheduleDialogTitle: String
    val scheduleTextLabel: String
    val schedulePreset15Min: String
    val schedulePreset1Hour: String
    val schedulePresetEvening: String
    val schedulePresetMorning: String
    val schedulePickCustomTime: String
    val scheduleConfirmBtn: String
    val scheduleSavedNotice: String
    val scheduleBannerPrefix: String
    val scheduleSendNowBtn: String

    // Blank Doodle & Sketch Pad (#2)
    val attachDoodleLabel: String
    val doodlePadTitle: String
    val doodleBgWhite: String
    val doodleBgCream: String
    val doodleBgDark: String
    val doodleBgSky: String
    val doodleEraserLabel: String
    val doodleSendBtn: String
    val doodleEmptyHint: String

    // Mini Games Hub: Connect Four, Rock-Paper-Scissors, Bilingual Trivia Quiz (#4)
    val attachGamesHubLabel: String
    val gamesPickerTitle: String
    val connect4Title: String
    val connect4Subtitle: String
    val connect4RedLabel: String
    val connect4YellowLabel: String
    val connect4TapCol: String
    val rpsTitle: String
    val rpsSubtitle: String
    val rpsRock: String
    val rpsPaper: String
    val rpsScissors: String
    val rpsLockedWait: String
    val rpsTapToPlay: String
    val rpsTie: String
    val quizTitle: String
    val quizSubtitle: String
    val quizNextLabel: String
    val quizCorrect: String
    val quizWrong: String
    val quizAnsweredCountSuffix: String

    // Live Weather & Offline GPS Sunrise/Sunset (#6)
    val weatherCardTitle: String
    val weatherLoading: String
    val weatherOfflineCached: String
    val weatherSolarOnlyNote: String
    val weatherSunriseLabel: String
    val weatherSunsetLabel: String
    val weatherDaylightLabel: String
    val weatherHumidityLabel: String
    val weatherWindLabel: String
    val weatherFeelsLikeLabel: String
    val weatherRainChanceLabel: String
    val weatherUseGpsBtn: String
    val weatherRefreshBtn: String
    val weatherCityPickerLabel: String
    val weatherForecastLabel: String
    val weatherCopySummaryBtn: String
    val weatherCopiedNotice: String

    // Offline Prayer & Sehri/Iftar Times (#5)
    val prayerCardTitle: String
    val prayerOfflineBadge: String
    val prayerFajrLabel: String
    val prayerSunriseLabel: String
    val prayerDhuhrLabel: String
    val prayerAsrLabel: String
    val prayerMaghribLabel: String
    val prayerIshaLabel: String
    val prayerSehriEndLabel: String
    val prayerIftarLabel: String
    val prayerNextWaqtPrefix: String
    val prayerHanafiAsrLabel: String
    val prayerStandardAsrLabel: String
    val prayerCopyScheduleBtn: String
    val prayerCopiedNotice: String
    val prayerTapDetailsHint: String

    // Live Event Countdown Cards in Chat (#3)
    val attachCountdownLabel: String
    val countdownDialogTitle: String
    val countdownEventTitleLabel: String
    val countdownPresetHours2: String
    val countdownPresetDays1: String
    val countdownPresetDays7: String
    val countdownPickDateTime: String
    val countdownSendBtn: String
    val countdownDaysShort: String
    val countdownHoursShort: String
    val countdownMinsShort: String
    val countdownSecsShort: String
    val countdownStartedBadge: String
    val countdownLiveBadge: String

    // Individual Chat Lock & Private Locked Folder (#7)
    val filterLocked: String
    val lockChatAction: String
    val unlockChatAction: String
    val lockedChatsFolderTitle: String
    val lockedFolderSubtitle: String
    val lockedChatGateTitle: String
    val lockedChatGateSubtitle: String
    val unlockFolderBtn: String
    val unlockChatBtn: String
    val relockFolderBtn: String
    val emptyLockedTitle: String
    val emptyLockedSubtitle: String
    val chatPinSetupTitle: String
    val chatPinSetupBody: String
    val chatPinVerifyTitle: String
    val chatPinPlaceholder: String
    val chatPinWrongError: String
    val chatPinInvalidError: String
    val chatLockedNotice: String
    val chatUnlockedNotice: String
    val changeChatPinAction: String

    // Voice Changer Studio (#1)
    val voiceStudioBtnDesc: String
    val voiceStudioTitle: String
    val voiceStudioSubtitle: String
    val voiceEffectNormal: String
    val voiceEffectRobot: String
    val voiceEffectChipmunk: String
    val voiceEffectDeep: String
    val voiceEffectEcho: String
    val voicePreviewPlay: String
    val voicePreviewStop: String
    val voiceProcessingLabel: String

    // Home Screen Widget (#2)
    val homeWidgetTitle: String
    val homeWidgetDesc: String
    val homeWidgetPinBtn: String
    val homeWidgetPinnedNotice: String
    val homeWidgetUnsupportedNotice: String

    // Chat Wrapped Stats & PDF Backup (#5)
    val chatWrappedMenu: String
    val chatWrappedTitle: String
    val chatWrappedTotalMsgs: String
    val chatWrappedMediaMsgs: String
    val chatWrappedVoiceMsgs: String
    val chatWrappedTopEmojis: String
    val chatWrappedPeakHour: String
    val chatWrappedSincePrefix: String
    val chatWrappedShareBtn: String
    val chatWrappedExportPdfBtn: String
    val chatWrappedExportTxtBtn: String
    val chatWrappedSavedNotice: String

    // Shake-to-Hide Panic Privacy Mode (#7)
    val shakeToHideTitle: String
    val shakeToHideDesc: String
    val shakeToHideTestBtn: String
    val panicDecoyTitle: String
    val panicDecoySubtitle: String
    val panicDecoyHoldHint: String

    // Classic Ludo (#8)
    val ludoTitle: String
    val ludoSubtitle: String
    val ludo1v1Tag: String
    val ludoGroupTag: String
    val ludoWaitingBadge: String
    val ludoLiveBadge: String
    val ludoFinishedBadge: String
    val ludoJoinPrefix: String
    val ludoStartGame: String
    val ludoNeedTwoPlayers: String
    val ludoPlayTurn: String
    val ludoOpenBoard: String
    val ludoRematch: String
    val ludoRollDice: String
    val ludoPickTokenHint: String
    val ludoWaitingOpponent: String
    val ludoYourTurn: String
    val ludoChatTitle: String
    val ludoChatPlaceholder: String
    val ludoPodiumTitle: String
    val ludoCapturesLabel: String
    val ludoSixesLabel: String
}

private object EnglishAppStrings : AppStrings {
    override val isBangla = false

    override val tabHome = "Home"
    override val tabChats = "Chats"
    override val tabProfile = "Profile"
    override val appTitle = "FaizoWorld"
    override val unableToLoadProfile = "Unable to load your FaizoWorld profile"
    override val okLabel = "OK"

    override val loginSubtitle = "Fast messaging, voice & video calls for Bangladesh"
    override val welcomeTitle = "Welcome to FaizoWorld"
    override val welcomeSubtitle = "Sign in or sign up instantly with your Gmail—no SMS OTP needed."
    override val signInCardTitle = "Sign In or Sign Up with Gmail"
    override val signInCardSubtitle = "One-tap Google Sign-In • Add your number in profile without OTP"
    override val checkingGmailSession = "Checking Gmail session..."
    override val signingInGmail = "Signing in with Gmail..."
    override val continueWithGmail = "Continue with Gmail"
    override val connectHassleFree = "Connect hassle-free by Gmail or saved +880 number"
    override val badgeRealTimeChat = "Real-Time Chat"
    override val badgeVoiceCall = "Voice Call"
    override val badgeVideoCall = "Video Call"
    override val badgeVoiceMessage = "Voice Message"
    override val badgePhotoSend = "Photo Send"
    override val loginFooterNote = "New users add their display name & +880 mobile number once to complete their profile—no SMS OTP required."

    override val completeProfileHeader = "Complete Profile"
    override val switchAccount = "Switch Account"
    override val finishProfileTitle = "Finish setting up your profile"
    override val finishProfileBody = "Add your display name and +880 mobile number so friends can connect with you via Gmail or saved phone number. No OTP needed."
    override val verifiedGmailAccount = "Verified Gmail Account"
    override val displayNameLabel = "Display Name"
    override val displayNamePlaceholder = "e.g. Tihan Ahmed"
    override val bdMobileLabel = "Bangladeshi Mobile (+8801...)"
    override val bdMobileSupporting = "Accepts +8801XXXXXXXXX or 01XXXXXXXXX • No OTP verification required"
    override val savingProfile = "Saving Profile..."
    override val saveProfileStartChatting = "Save Profile & Start Chatting"

    override val welcomePrefix = "Welcome,"
    override val readyToChat = "Ready to chat"
    override val unreadSingle = "unread message"
    override val unreadPlural = "unread messages"
    override val featuresHeading = "Features"
    override val availableBadge = "Available"
    override val groupChatsTitle = "Group Chats"
    override val groupChatsSubtitle = "Create lively rooms for family, campus friends, and work teams across Bangladesh."
    override val findFriendsTitle = "Find Friends"
    override val findFriendsSubtitle = "Search people privately by their +880 mobile number or email address and start chatting."
    override val inviteOthersTitle = "Invite Others"
    override val inviteOthersSubtitle = "Share your FaizoWorld invite link via SMS, WhatsApp, or Messenger in one tap."
    override val aboutFaizoTitle = "About FaizoWorld"
    override val aboutFaizoBody = "Built for effortless communication across Bangladesh. Enjoy fast messaging, voice notes, photos, and live WebRTC voice & video calls over Wi-Fi and mobile data."

    override val searchChatsPlaceholder = "Search chats, people, or keywords..."
    override val clearSearchDesc = "Clear search"
    override val searchingAllChats = "Searching all conversations & messages..."
    override val conversationsMatchSuffix = "conversations"
    override val messagesMatchSuffix = "messages"
    override val filterAll = "All"
    override val filterDirect = "Direct"
    override val filterGroups = "Groups"
    override val filterUnread = "Unread"
    override val filterArchived = "Archived"
    override val loadingConversations = "Loading conversations..."
    override val couldNotLoadChats = "Couldn't load conversations"
    override val retry = "Retry"
    override val noMatchingConversations = "No matching conversations"
    override val resetSearchFilters = "Reset Search & Filters"
    override val emptyChatsTitle = "No chats yet"
    override val emptyChatsSubtitle = "Find friends by Gmail or +880 mobile number, or create a group chat."
    override val emptyArchivedTitle = "No archived chats"
    override val emptyArchivedSubtitle = "Long-press any conversation to archive it cleanly out of your main inbox."
    override val onlineLabel = "Online"
    override val offlineLabel = "Offline"
    override val conversationsHeader = "Conversations & Participants"
    override val messagesHeader = "Messages"
    override val youPrefix = "You: "
    override val sayHelloOnFaizo = "Say hello on FaizoWorld"
    override val participantPrefix = "Participant"
    override val memberFallback = "Member"
    override val archiveChatAction = "Archive chat"
    override val unarchiveChatAction = "Unarchive chat"
    override val startNewChatDesc = "Start new chat"

    override val startConversation = "Start a conversation"
    override val newDirectChat = "New 1-on-1 Chat"
    override val newDirectChatSub = "Find a friend by +880 phone or email, or pick a saved contact."
    override val newGroupChat = "New Group Chat"
    override val newGroupChatSub = "Create a group room with multiple FaizoWorld contacts."
    override val findFriendsHint = "Connect by Gmail address, +880 mobile number, or a saved phone contact."
    override val gmailOrPhonePlaceholder = "Gmail or 017XXXXXXXX"
    override val pickPhoneContact = "Pick Saved Number from Phone Contacts"
    override val contactNoPhoneHint = "Selected contact has no phone number."
    override val contactReadErrorHint = "Couldn't read that contact. Type the +880 number or Gmail above."
    override val noContactsAppHint = "No phone contacts app found. Enter a Gmail or +880 number above."
    override val searchingDirectory = "Searching FaizoWorld directory..."
    override val startChatAction = "Chat"
    override val noFriendFoundHint = "No FaizoWorld user found for that number or email yet."
    override val inviteViaShare = "Invite via Share"
    override val sendSmsInvite = "Send SMS Invite"
    override val savedContactsTitle = "Saved Contacts"
    override val noSavedContactsYet = "Your saved friends will appear here once you find them above."
    override val noSavedContactMatchPrefix = "No saved contact matches \""
    override val noSavedContactMatchSuffix = "\". Tap Search to find them on FaizoWorld."
    override val createGroupTitle = "Create Group Chat"
    override val groupNameLabel = "Group Name"
    override val groupNamePlaceholder = "e.g. Dhaka Adda, Family Group"
    override val selectFriendsLabel = "Select Friends"
    override val selectedSuffix = "selected"
    override val noContactsYetTitle = "No contacts saved yet"
    override val noContactsYetBody = "Find at least one friend by +880 phone or email first to add them to a group."
    override val enterGroupNameError = "Please enter a group name."
    override val selectOneFriendError = "Select at least 1 friend to start a group."
    override val creatingGroup = "Creating Group..."
    override val inviteFriendsTitle = "Invite Friends to FaizoWorld"
    override val inviteFriendsSubtitle = "Bring your family and friends onto FaizoWorld."
    override val inviteShareMessage = "Assalamu Alaikum! Join me on FaizoWorld for fast chat, voice notes, photos, and live voice & video calls."
    override val copiedLabel = "Copied!"
    override val copyLabel = "Copy"
    override val shareLabel = "Share"
    override val groupInfoTitle = "Group Settings"
    override val renameGroupLabel = "Group Name"
    override val saveName = "Save Name"
    override val changeGroupPhoto = "Change Group Photo"
    override val removePhoto = "Remove Photo"
    override val addMembersTitle = "Add Friends to Group"
    override val addSelectedMembers = "Add Selected"
    override val leaveGroup = "Leave Group"
    override val leaveGroupConfirmTitle = "Leave this group?"
    override val leaveGroupConfirmBody = "You will stop receiving messages and calls from this group until someone adds you back."
    override val membersLabel = "Members"
    override val youSuffix = "You"
    override val minMembersToLeaveHint = "Groups need at least 3 members before someone can leave."

    override val backToChatsDesc = "Back to chats"
    override val conversationFallbackTitle = "Conversation"
    override val loadOlderMessages = "Load older messages"
    override val startVoiceCallDesc = "Start voice call"
    override val startVideoCallDesc = "Start 1-on-1 video call"
    override val moodStylingDesc = "Mood-adaptive styling"
    override val toggleQuietFocusDesc = "Toggle quiet focus mode"
    override val refreshSmartRepliesDesc = "Refresh Bangla and English smart replies"
    override val cameraPhotoDesc = "Take photo with camera"
    override val galleryPhotoDesc = "Choose photo from gallery"
    override val composerPlaceholder = "Message or Banglish..."
    override val tempComposerPlaceholder = "Write auto-fading note..."
    override val sendMessageDesc = "Send message"
    override val recordVoiceDesc = "Record voice note"
    override val sendVoice = "Send Voice"
    override val voiceNoteLabel = "Voice note"
    override val recordingLabel = "Recording"
    override val discardVoiceDesc = "Discard voice note"
    override val incomingCallTitle = "Incoming Voice Call"
    override val incomingVideoCallTitle = "Incoming Video Call"
    override val incomingCallSubtitle = "Calling on FaizoWorld..."
    override val incomingVideoCallSubtitle = "Video calling on FaizoWorld..."
    override val acceptCall = "Accept"
    override val declineCall = "Decline"
    override val callingViaFaizo = "Calling via FaizoWorld..."
    override val tapForCallControls = "Tap for call controls"
    override val faizoVoiceHeader = "FaizoWorld Voice"
    override val faizoVideoHeader = "FaizoWorld Video"
    override val ringingLabel = "Ringing..."
    override val webrtcConnecting = "Connecting live audio..."
    override val webrtcLiveAudio = "WebRTC Live Audio"
    override val webrtcLiveVideo = "WebRTC Live Video"
    override val webrtcReconnecting = "Reconnecting..."
    override val connectionIssue = "Connection issue"
    override val connectionFailedNetwork = "Connection failed — check network"
    override val minimizeCallDesc = "Minimize call"
    override val leaveDuringCallTitle = "End Active Call?"
    override val leaveDuringCallBody = "Leaving this chat will end your active call."
    override val endAndLeaveBtn = "End Call & Leave"
    override val muteLabel = "Mute"
    override val unmuteLabel = "Unmute"
    override val endLabel = "End"
    override val speakerLabel = "Speaker"
    override val cameraOnLabel = "Cam On"
    override val cameraOffLabel = "Cam Off"
    override val flipCameraLabel = "Flip"
    override val editedTag = "(Edited)"
    override val editingMessageLabel = "Editing message"
    override val saveEditDesc = "Save edited message"
    override val forwardedFromPrefix = "Forwarded from"
    override val editAction = "Edit"
    override val forwardAction = "Forward"
    override val deleteAction = "Delete"
    override val deleteMessageConfirmTitle = "Delete message?"
    override val deleteMessageConfirmBody = "This message will be permanently removed for everyone in this chat."
    override val forwardSheetTitle = "Forward message to"
    override val noForwardTargets = "No other conversations available yet."
    override val seenDesc = "Seen"
    override val sentDesc = "Sent"
    override val queuedOfflineDesc = "Queued offline — will send automatically"
    override val blockUserAction = "Block user"
    override val unblockUserAction = "Unblock user"
    override val blockConfirmTitle = "Block this user?"
    override val blockConfirmBody = "You won't receive call alerts from them and cannot send messages until you unblock them."
    override val blockedUserBanner = "You blocked this user. Unblock to send messages or call."
    override val clearChatAction = "Clear chat"
    override val clearChatConfirmTitle = "Clear chat for you?"
    override val clearChatConfirmBody = "Older messages in this conversation will be hidden only on your account. Other members still keep their copy."
    override val searchInChatDesc = "Search in chat"
    override val searchInChatPlaceholder = "Search messages in this chat..."
    override val noMatchesFound = "No matches"
    override val prevMatchDesc = "Previous match"
    override val nextMatchDesc = "Next match"
    override val sharedMediaAction = "Media & files"
    override val sharedMediaTitle = "Shared Media & Files"
    override val mediaTabPhotos = "Photos"
    override val mediaTabVideos = "Videos"
    override val mediaTabVoice = "Voice"
    override val mediaTabFiles = "Files"
    override val noSharedPhotos = "No shared photos yet."
    override val noSharedVideos = "No shared videos yet."
    override val noSharedVoice = "No voice notes shared yet."
    override val noSharedFiles = "No PDF or documents shared yet."
    override val attachMediaDesc = "Attach video or document"
    override val attachVideoLabel = "Video"
    override val attachDocumentLabel = "PDF / File"
    override val videoAttachmentTag = "Video"
    override val documentAttachmentTag = "Document"
    override val playVideoAction = "Play video"
    override val openDocumentAction = "Open file"
    override val uploadingMediaLabel = "Uploading media..."
    override val removeContactDesc = "Remove contact"
    override val removeContactConfirmTitle = "Remove saved contact?"
    override val removeContactConfirmBody = "They will be removed from your saved contacts list, though existing chats remain intact."
    override val missedCallNoAnswer = "No answer — call timed out"
    override val couldNotLoadMessages = "Couldn't load messages"
    override val startConversationTitle = "Start the conversation"
    override val startConversationBody = "Share messages, photos, videos, PDFs, voice notes, or start a live voice or video call."
    override val sayAssalamuAlaikum = "Say Assalamu Alaikum!"
    override val tapToDismiss = "tap to dismiss"
    override val threadAnchorLabel = "Thread Anchor"
    override val replyingToPrefix = "Replying to"
    override val quietFocusLabel = "Quiet Focus"
    override val autoFadingNoteLabel = "Auto-Fading Note"
    override val tempNoteLabel = "Temp Note"
    override val banglishPanelTitle = "Banglish → Bangla & English"
    override val craftingBanglish = "Crafting natural Bangla & English..."
    override val moodStyleTitle = "Mood-Adaptive Chat Style"
    override val moodStyleSub = "Shared in real time with everyone in this conversation."
    override val adaptMoodWithAi = "Adapt Mood Automatically with AI"
    override val activeLabel = "Active"
    override val smartRepliesTitle = "Smart Replies"
    override val smartReplyBoth = "Both"
    override val craftingSmartReplies = "Crafting 3 English & Bangla replies..."
    override val tapSendHoldEdit = "Tap send • Hold edit"
    override val fadesInPrefix = "Fades in"
    override val hideTranslation = "Hide"
    override val bnEnToggle = "BN↔EN"
    override val replyDesc = "Reply with context anchor"
    override val reactOrPinDesc = "React, edit, or forward"
    override val pinAnchorDesc = "Pin context anchor"
    override val refMessageGoneError = "Referenced message is no longer visible."
    override val cameraUnavailableError = "Camera is unavailable on this device."
    override val micPermissionRequired = "Microphone permission is required for voice notes and calls."
    override val cameraMicPermissionRequired = "Camera and microphone permissions are required for video calls."
    override val cameraPermissionRequired = "Camera permission is required to take a photo."
    override val voiceTooShortError = "Voice note was too short or failed to encode."

    override val verifiedBdAccount = "Verified Bangladeshi Account"
    override val phoneNumberLabel = "Phone Number"
    override val emailLabel = "Email"
    override val notSetLabel = "Not set"
    override val bioLabel = "Bio / Status"
    override val bioPlaceholder = "e.g. Dhaka • Designing apps & chai lover"
    override val noBioAdded = "Add a short bio so friends know what you're up to"
    override val editBioAction = "Edit Bio"
    override val privacyTitle = "Privacy"
    override val privacySubtitle = "Control who sees your live activity status"
    override val showOnlineStatusTitle = "Show Online & Last Seen"
    override val showOnlineStatusDesc = "When off, friends see 'Last seen hidden' instead of active status"
    override val lastSeenHiddenLabel = "Last seen hidden"
    override val changeProfilePhoto = "Change Photo"
    override val chooseFromGallery = "Gallery"
    override val takeCameraPhoto = "Camera"
    override val removeProfilePhoto = "Remove Photo"
    override val editNameOrNumber = "Edit Name or +880 Number"
    override val blockedUsersTitle = "Blocked Users"
    override val blockedUsersSubtitle = "Manage users you've blocked from messaging or calling"
    override val noBlockedUsers = "No blocked users."
    override val unblockAction = "Unblock"
    override val appearanceTitle = "Appearance"
    override val appearanceSubtitle = "Choose how FaizoWorld looks"
    override val themeSystemTitle = "System Default"
    override val themeSystemSub = "Follow your Android device display setting"
    override val themeLightTitle = "Light Mode"
    override val themeLightSub = "Bright Modern Indigo & Sky Blue surfaces"
    override val themeDarkTitle = "Dark Mode"
    override val themeDarkSub = "Low-glare Slate & Indigo night palette"
    override val themeBadgeSystem = "System"
    override val themeBadgeLight = "Light"
    override val themeBadgeDark = "Dark"
    override val languageTitle = "App Language"
    override val languageSubtitle = "Switch between English and বাংলা"
    override val notificationsTitle = "Call & Message Alerts"
    override val notificationsEnabledDesc = "Real-time notifications active while app runs"
    override val notificationsDisabledDesc = "Enable notification permission for incoming calls & chats"
    override val enableNotificationsBtn = "Allow Notifications"
    override val testNotificationSoundBtn = "Test Sound & Alert"
    override val openNotificationSettingsBtn = "Alert Settings"
    override val notificationChannelMutedWarning = "Message sound is muted in Android settings. Tap Alert Settings to turn sound on."
    override val notificationHeadsUpDisabledWarning = "Pop-up banners are turned off for Messages. Tap Alert Settings and enable Pop on screen."
    override val batteryOptimizationTitle = "Background Delivery"
    override val batteryOptimizationUnrestrictedDesc = "Unrestricted — alerts can arrive even when closed"
    override val batteryOptimizationRestrictedDesc = "Battery optimization may delay notifications when the app is closed. Allow Unrestricted battery access."
    override val openBatterySettingsBtn = "Battery Settings"
    override val allowUnrestrictedBatteryBtn = "Allow Unrestricted Battery"
    override val autoStartTitle = "OEM AutoStart"
    override val autoStartPendingDesc = "Enable AutoStart in phone settings so pop-up messages & calls wake up even after closing the app."
    override val autoStartConfirmedDesc = "AutoStart settings opened — tap below anytime to double-check."
    override val openAutoStartBtn = "Enable AutoStart"
    override val recheckAutoStartBtn = "Open AutoStart Settings"
    override val bgSetupDialogTitle = "Keep Alerts & Calls Instant"
    override val bgSetupDialogBody = "To receive pop-up messages and incoming call rings immediately—even when minimized or screen is off—allow these device settings:"
    override val bgSetupBatteryStepTitle = "Unrestricted Battery"
    override val bgSetupBatteryAllowedLabel = "Allowed — FaizoWorld can run smoothly in the background"
    override val bgSetupBatteryNeededLabel = "Tap to allow FaizoWorld to ignore battery optimization"
    override val bgSetupAutoStartStepTitle = "Phone AutoStart"
    override val bgSetupAutoStartGuide = "Turn ON AutoStart for FaizoWorld so alerts still arrive if the app is swiped closed."
    override val bgSetupDoneBtn = "Done"
    override val bgSetupLaterBtn = "Later"
    override val testNotificationSentBody = "FaizoWorld pop-up notification & sound are working!"
    override val backgroundNoteDesc = "Heads-up banners & push alerts support background and closed-app delivery."
    override val inAppBannerOpenAction = "Open"
    override val inAppBannerDismissDesc = "Dismiss alert"
    override val instantBgAlertsTitle = "Instant Background Alerts (Free)"
    override val instantBgAlertsDesc = "Keep a quiet live connection so pop-up alerts & calls arrive even when minimized or screen is off (no paid server needed)"
    override val versionCountryLabel = "Version 1.0 • Bangladesh"
    override val logOut = "Log Out"
    override val logoutConfirmTitle = "Log Out?"
    override val logoutConfirmBody = "You can sign back in anytime to continue your conversations."
    override val cancel = "Cancel"
    override val save = "Save"

    override val muteChatAction = "Mute notifications"
    override val unmuteChatAction = "Unmute notifications"
    override val mutedBadgeLabel = "Muted"
    override val groupCreatorBadge = "Creator"
    override val removeMemberAction = "Remove"
    override val removeMemberConfirmTitle = "Remove group member?"
    override val removeMemberConfirmBody = "They will be removed from this group and will no longer receive new messages or calls."
    override val minMembersToRemoveHint = "Groups need at least 3 members before someone can be removed."
    override val copyMessageDesc = "Copy message"
    override val messageCopiedNotice = "Message copied to clipboard"
    override val mediaCaptionDialogPhotoTitle = "Send Photo"
    override val mediaCaptionDialogVideoTitle = "Send Video"
    override val captionPlaceholder = "Add a caption (optional)..."
    override val sendAction = "Send"
    override val pdfViewerTitle = "PDF Document"
    override val pdfLoadingLabel = "Loading PDF document..."
    override val pdfPageCounterLabel = "Page"
    override val openExternallyAction = "Open externally"
    override val pdfLoadError = "Couldn't render PDF inside app. You can open it externally."
    override val deleteAccountTitle = "Delete Account"
    override val deleteAccountSubtitle = "Permanently erase your profile, contacts, presence, and login"
    override val deleteAccountConfirmTitle = "Permanently delete account?"
    override val deleteAccountConfirmBody = "This deletes your FaizoWorld profile, saved contacts, online status, and Google login access. This action cannot be undone."
    override val deletingAccountLabel = "Deleting account..."
    override val reauthRequiredTitle = "Confirm with Google"
    override val reauthRequiredBody = "For security, please verify your Google account before permanently deleting your account."
    override val reauthAndDeleteAction = "Verify & Delete"

    override val offlineBannerTitle = "Offline — waiting for connection"
    override val offlineBannerSubtitle = "Messages sync automatically once you are back online."
    override val audioRouteTitle = "Audio Output"
    override val routeBluetoothLabel = "Bluetooth"
    override val routeHeadsetLabel = "Headset"
    override val routeSpeakerLabel = "Speaker"
    override val routeEarpieceLabel = "Earpiece"
    override val groupCallMeshBadge = "4-Way Mesh Audio"
    override val groupCallFullError = "Group call already has 4 active participants."
    override val groupCallParticipantsPrefix = "Participants"
    override val peerConnectedLabel = "Connected"
    override val peerJoiningLabel = "Connecting..."
    override val uploadingPctLabel = "Uploading"
    override val uploadFailedLabel = "Upload failed"
    override val retryUploadAction = "Retry"
    override val cancelUploadAction = "Cancel"
    override val saveToDeviceAction = "Save to device"
    override val savedToDeviceNotice = "Saved to your device"
    override val saveFailedError = "Could not save file to device."
    override val shareMediaAction = "Share"
    override val scrollToBottomDesc = "Scroll to latest messages"
    override val newMessagesBadgeSuffix = "new"
    override val starredMessagesAction = "Starred messages"
    override val starredMessagesTitle = "Starred Messages"
    override val noStarredMessages = "No starred messages yet. Long-press any message and tap ★ to save it here."
    override val starMessageAction = "Star message"
    override val unstarMessageAction = "Remove star"
    override val reportUserAction = "Report user"
    override val reportMessageAction = "Report message"
    override val reportDialogTitle = "Report Abuse or Violation"
    override val reportReasonSpam = "Spam or scam"
    override val reportReasonHarassment = "Harassment or bullying"
    override val reportReasonInappropriate = "Inappropriate or harmful content"
    override val reportReasonImpersonation = "Impersonation"
    override val reportReasonOther = "Other safety concern"
    override val reportDetailsPlaceholder = "Optional details (up to 300 chars)..."
    override val submitReportAction = "Submit Report"
    override val reportSubmittedNotice = "Report submitted. Thank you for keeping FaizoWorld safe."

    override val filterCalls = "Calls"
    override val emptyCallsTitle = "No call history yet"
    override val emptyCallsSubtitle = "Your recent voice, video, and missed calls will appear here."
    override val callsRefreshAction = "Refresh"
    override val callOutcomeMissed = "Missed"
    override val callOutcomeDeclined = "Declined"
    override val callOutcomeOutgoing = "Outgoing"
    override val callOutcomeIncoming = "Incoming"
    override val callTypeVideo = "Video"
    override val callTypeVoice = "Voice"
    override val sendingMessageLabel = "Sending..."
    override val sendFailedLabel = "Message not sent"
    override val deleteGroupAction = "Delete Group"
    override val deleteGroupConfirmTitle = "Delete this group permanently?"
    override val deleteGroupConfirmBody = "This deletes the group conversation for everyone and cannot be undone."
    override val privacyPolicyTitle = "Privacy Policy & Data Safety"
    override val privacyPolicyAction = "Privacy Policy"
    override val fullScreenCallsTitle = "Lockscreen Full-Screen Calls"
    override val fullScreenCallsEnabledDesc = "Full-screen incoming call display is permitted on Android 14+"
    override val fullScreenCallsDisabledDesc = "Allow full-screen incoming call screen when phone is locked"
    override val openSettingsAction = "Allow in Settings"
    override val searchCallsPlaceholder = "Search calls by name or type..."
    override val callsMatchSuffix = "calls"
    override val noMatchingCallsTitle = "No matching calls"
    override val noMatchingCallsSubtitle = "Try another name, 'video', 'voice', or 'missed', or clear search."

    override val nearbyMeshCardTitle = "Offline Walkie-Talkie & Mesh"
    override val nearbyMeshCardSubtitle = "Free chat, voice push-to-talk, photos, and SOS beacons nearby without Wi-Fi or mobile data."
    override val freeOfflineBadge = "Free Offline"
    override val nearbyMeshScreenTitle = "Offline Walkie-Talkie & Mesh"
    override val nearbyStartMeshBtn = "Start Mesh & Discover"
    override val nearbyStopMeshBtn = "Disconnect Mesh"
    override val nearbyPeersConnectedLabel = "Connected"
    override val nearbyPeersDiscoveredLabel = "Nearby Found"
    override val nearbyHoldToTalk = "Hold to Talk (Walkie-Talkie)"
    override val nearbySpeakingNow = "Transmitting Live Audio..."
    override val nearbyReceivingVoice = "Receiving Walkie-Talkie Audio"
    override val nearbyMeshChatPlaceholder = "Offline mesh message (relays up to 5 hops)..."
    override val nearbySendPhotoAction = "Send Photo"
    override val nearbyNoPeersHint = "Tap 'Start Mesh & Discover' on two nearby devices with Bluetooth & Wi-Fi turned on—no internet or SIM data needed."
    override val nearbyPermissionsTitle = "Bluetooth, Nearby & Mic Needed"
    override val nearbyPermissionsBody = "Allow Bluetooth/Nearby and Microphone permissions so nearby devices can connect and exchange offline audio and messages."
    override val nearbyGrantPermissionsBtn = "Allow Permissions"
    override val sosTriggerButton = "SOS Beacon"
    override val sosConfirmTitle = "Broadcast Offline SOS Alert?"
    override val sosConfirmBody = "Sends a high-priority SOS alert with your battery level to all nearby mesh devices (relays up to 5 hops)."
    override val sosNotePlaceholder = "Optional emergency note (e.g. Need help near Gate 2)..."
    override val sosSendNowAction = "Broadcast SOS"
    override val sosTorchStrobeOn = "Stop Strobe"
    override val sosTorchStrobeOff = "Flash Strobe"
    override val sosAlertBannerTitle = "SOS EMERGENCY ALERT"
    override val sosDismissAlert = "Dismiss"
    override val sosAttachGpsTitle = "Include Offline GPS Location"
    override val sosGpsReadyLabel = "Uses device GPS satellite signal (works without internet)."
    override val sosGpsPermissionMissing = "Allow GPS Location permission to attach exact coordinates to SOS."
    override val sosGrantGpsBtn = "Allow GPS"
    override val sosOpenInMapAction = "Open in Map"
    override val sosCoordsCopiedNotice = "GPS coordinates copied"

    override val qrConnectCardTitle = "QR Instant Connect"
    override val qrConnectCardSubtitle = "Show your FaizoWorld QR code or scan a friend's QR to start chatting instantly."
    override val myQrCodeBtn = "My QR"
    override val scanQrCodeBtn = "Scan QR"
    override val myQrTitle = "My FaizoWorld QR"
    override val myQrSubtitle = "Let friends scan this code to find and message you right away."
    override val scanQrTitle = "Scan Friend's QR Code"
    override val scanQrHint = "Point your camera at another FaizoWorld QR code"
    override val qrInvalidNotice = "Not a valid FaizoWorld QR code."
    override val qrCameraPermissionBody = "Camera permission is required to scan a friend's QR code."
    override val grantCameraPermissionBtn = "Allow Camera"

    override val biometricLockTitle = "Biometric App Lock"
    override val biometricLockDesc = "Require fingerprint, face unlock, or device PIN when opening FaizoWorld"
    override val biometricUnavailableNotice = "Set up a screen lock, fingerprint, or face unlock in Android settings first."
    override val screenshotProtectionTitle = "Block Screenshots & Recording"
    override val screenshotProtectionDesc = "Prevent screenshots and screen recording inside FaizoWorld"
    override val appLockedTitle = "FaizoWorld is Locked"
    override val appLockedSubtitle = "Verify with fingerprint, face, or device PIN to view your chats."
    override val unlockAppButton = "Unlock FaizoWorld"

    override val attachPollLabel = "Create Poll"
    override val createPollTitle = "Create Group Poll"
    override val pollQuestionLabel = "Ask a question..."
    override val pollOptionPrefix = "Option"
    override val addPollOptionAction = "Add Option"
    override val pollSendAction = "Post Poll"
    override val pollVotesSingular = "vote"
    override val pollVotesPlural = "votes"
    override val pollTapToVoteHint = "Tap an option to vote"
    override val editDrawPhotoBtn = "Draw / Edit"
    override val drawPhotoTitle = "Draw on Photo"
    override val drawUndoAction = "Undo"
    override val drawClearAction = "Clear"
    override val drawDoneAction = "Apply"
    override val drawAddTextPlaceholder = "Optional label on photo..."

    override val nearbySendFileAction = "Send File / PDF"
    override val nearbyFileTransferring = "Transferring offline file..."
    override val nearbyFileOpenAction = "Tap to open"
    override val compassRadarAction = "Radar"
    override val compassRadarTitle = "Offline Compass Radar"
    override val compassTargetPrefix = "Target"
    override val compassWaitingGps = "Waiting for your GPS fix..."
    override val compassNoSensorHint = "No compass sensor detected; using GPS bearing"
    override val compassDistanceAway = "away"
    override val morseSignalAction = "Morse"
    override val morseDialogTitle = "Morse Code Flashlight & Beep"
    override val morseInputLabel = "Message (A-Z, 0-9)"
    override val morsePlaySoundToggle = "Play beep sound"
    override val morseLoopToggle = "Repeat continuously"
    override val morseSpeedLabel = "Speed"
    override val morseStartBtn = "Transmit Morse"
    override val morseStopBtn = "Stop Signal"
    override val morseNoFlashNotice = "No camera flash detected — blinking screen & beep"

    override val attachTicTacToeLabel = "Play Tic-Tac-Toe"
    override val ticTacToeTitle = "Tic-Tac-Toe"
    override val ticTacToeYourTurn = "Your turn"
    override val ticTacToeWaitingTurn = "Opponent's turn"
    override val ticTacToeTapToJoin = "Tap any square to join as O"
    override val ticTacToeYouWon = "You won!"
    override val ticTacToeYouLost = "You lost"
    override val ticTacToeWinnerPrefix = "Winner:"
    override val ticTacToeDraw = "Match Draw!"
    override val ticTacToePlayAgain = "Play Again"
    override val savedVaultTitle = "Saved Messages"
    override val savedVaultSubtitle = "Private cloud vault for quick notes, links, and important messages."
    override val savedVaultNotePlaceholder = "Write a private note, link, or reminder..."
    override val savedVaultEmptyTitle = "Your Saved Vault is empty"
    override val savedVaultEmptySubtitle = "Save important messages from any chat or write private notes synced to your account."
    override val saveToVaultAction = "Save to Vault"
    override val savedToVaultNotice = "Saved to your Vault"
    override val savedVaultCategoryNote = "Note"
    override val savedVaultCategoryLink = "Link"
    override val savedVaultCategoryReminder = "Reminder"
    override val attachScheduleLabel = "Schedule Message"
    override val scheduleDialogTitle = "Schedule Message"
    override val scheduleTextLabel = "Message to send later"
    override val schedulePreset15Min = "In 15 min"
    override val schedulePreset1Hour = "In 1 hour"
    override val schedulePresetEvening = "Tonight 9 PM"
    override val schedulePresetMorning = "Tomorrow 9 AM"
    override val schedulePickCustomTime = "Pick Date & Time"
    override val scheduleConfirmBtn = "Schedule"
    override val scheduleSavedNotice = "Message scheduled"
    override val scheduleBannerPrefix = "scheduled"
    override val scheduleSendNowBtn = "Send Now"

    override val attachDoodleLabel = "Draw / Doodle Pad"
    override val doodlePadTitle = "Freehand Sketch Pad"
    override val doodleBgWhite = "White"
    override val doodleBgCream = "Cream"
    override val doodleBgDark = "Board"
    override val doodleBgSky = "Sky"
    override val doodleEraserLabel = "Eraser"
    override val doodleSendBtn = "Send Doodle"
    override val doodleEmptyHint = "Draw something with your finger first"

    override val attachGamesHubLabel = "Mini Games & Quiz"
    override val gamesPickerTitle = "In-Chat Mini Games & Quiz"
    override val connect4Title = "Connect Four (4-in-a-Row)"
    override val connect4Subtitle = "Drop discs into columns to connect 4 first"
    override val connect4RedLabel = "Red"
    override val connect4YellowLabel = "Yellow"
    override val connect4TapCol = "Tap any column to drop"
    override val rpsTitle = "Rock • Paper • Scissors"
    override val rpsSubtitle = "Secret picks revealed once both players lock in"
    override val rpsRock = "Rock"
    override val rpsPaper = "Paper"
    override val rpsScissors = "Scissors"
    override val rpsLockedWait = "Locked in! Waiting for opponent..."
    override val rpsTapToPlay = "Pick your move secretly:"
    override val rpsTie = "It's a Tie!"
    override val quizTitle = "Trivia Quiz Duel"
    override val quizSubtitle = "Challenge friends with fun BD & world trivia"
    override val quizNextLabel = "New Question"
    override val quizCorrect = "Correct!"
    override val quizWrong = "Not quite!"
    override val quizAnsweredCountSuffix = "answered"

    override val weatherCardTitle = "Live Weather & Sun"
    override val weatherLoading = "Updating forecast..."
    override val weatherOfflineCached = "Saved offline"
    override val weatherSolarOnlyNote = "Offline astronomical solar times active"
    override val weatherSunriseLabel = "Sunrise"
    override val weatherSunsetLabel = "Sunset"
    override val weatherDaylightLabel = "Daylight"
    override val weatherHumidityLabel = "Humidity"
    override val weatherWindLabel = "Wind"
    override val weatherFeelsLikeLabel = "Feels like"
    override val weatherRainChanceLabel = "Rain"
    override val weatherUseGpsBtn = "My GPS"
    override val weatherRefreshBtn = "Refresh"
    override val weatherCityPickerLabel = "Choose Bangladesh City or GPS"
    override val weatherForecastLabel = "4-Day Outlook"
    override val weatherCopySummaryBtn = "Copy Weather"
    override val weatherCopiedNotice = "Weather summary copied"

    override val prayerCardTitle = "Prayer & Sehri / Iftar"
    override val prayerOfflineBadge = "Offline • Karachi"
    override val prayerFajrLabel = "Fajr"
    override val prayerSunriseLabel = "Sunrise"
    override val prayerDhuhrLabel = "Dhuhr"
    override val prayerAsrLabel = "Asr"
    override val prayerMaghribLabel = "Maghrib"
    override val prayerIftarLabel = "Iftar"
    override val prayerSehriEndLabel = "Sehri Ends"
    override val prayerIshaLabel = "Isha"
    override val prayerNextWaqtPrefix = "Next:"
    override val prayerHanafiAsrLabel = "Hanafi Asr (BD)"
    override val prayerStandardAsrLabel = "Standard Asr"
    override val prayerCopyScheduleBtn = "Copy Times"
    override val prayerCopiedNotice = "Prayer schedule copied"
    override val prayerTapDetailsHint = "Tap for full schedule & Hanafi switch"

    override val attachCountdownLabel = "Event Countdown"
    override val countdownDialogTitle = "Create Event Countdown"
    override val countdownEventTitleLabel = "Event name (e.g. Exam, Trip)"
    override val countdownPresetHours2 = "In 2 hrs"
    override val countdownPresetDays1 = "Tomorrow"
    override val countdownPresetDays7 = "In 7 days"
    override val countdownPickDateTime = "Pick Date & Time"
    override val countdownSendBtn = "Send Countdown"
    override val countdownDaysShort = "d"
    override val countdownHoursShort = "h"
    override val countdownMinsShort = "m"
    override val countdownSecsShort = "s"
    override val countdownStartedBadge = "Event Started / Reached!"
    override val countdownLiveBadge = "LIVE COUNTDOWN"

    override val filterLocked = "Locked"
    override val lockChatAction = "Lock chat"
    override val unlockChatAction = "Unlock chat"
    override val lockedChatsFolderTitle = "Private Locked Chats"
    override val lockedFolderSubtitle = "Verify fingerprint or 4-digit PIN to view your locked chats."
    override val lockedChatGateTitle = "This chat is locked"
    override val lockedChatGateSubtitle = "Verify fingerprint or 4-digit Chat PIN to read messages."
    override val unlockFolderBtn = "Unlock Private Folder"
    override val unlockChatBtn = "Unlock Chat"
    override val relockFolderBtn = "Lock Folder"
    override val emptyLockedTitle = "No locked chats yet"
    override val emptyLockedSubtitle = "Long-press any chat or use the ⋮ menu inside a chat to lock it here."
    override val chatPinSetupTitle = "Set 4-Digit Chat Lock PIN"
    override val chatPinSetupBody = "Used to lock and unlock individual private chats and your Locked folder."
    override val chatPinVerifyTitle = "Enter Chat Lock PIN"
    override val chatPinPlaceholder = "4-digit PIN (e.g. 2580)"
    override val chatPinWrongError = "Incorrect 4-digit PIN. Try again."
    override val chatPinInvalidError = "Please enter exactly 4 digits."
    override val chatLockedNotice = "Chat locked & moved to Locked folder"
    override val chatUnlockedNotice = "Chat unlocked"
    override val changeChatPinAction = "Change Chat PIN"

    override val voiceStudioBtnDesc = "Voice effects studio"
    override val voiceStudioTitle = "Voice Changer Studio"
    override val voiceStudioSubtitle = "Pick an offline sound filter and preview before sending."
    override val voiceEffectNormal = "Normal"
    override val voiceEffectRobot = "Robot"
    override val voiceEffectChipmunk = "Chipmunk"
    override val voiceEffectDeep = "Deep"
    override val voiceEffectEcho = "Echo"
    override val voicePreviewPlay = "Preview"
    override val voicePreviewStop = "Stop"
    override val voiceProcessingLabel = "Preparing audio..."

    override val homeWidgetTitle = "Home Screen Widget"
    override val homeWidgetDesc = "See next Prayer/Iftar time and unread chats right on your phone home screen."
    override val homeWidgetPinBtn = "Pin Home Widget"
    override val homeWidgetPinnedNotice = "Confirm widget placement on your home screen."
    override val homeWidgetUnsupportedNotice = "Long-press your home screen and add FaizoWorld from Widgets."

    override val chatWrappedMenu = "Chat Wrapped & PDF"
    override val chatWrappedTitle = "Chat Wrapped"
    override val chatWrappedTotalMsgs = "Messages"
    override val chatWrappedMediaMsgs = "Media"
    override val chatWrappedVoiceMsgs = "Voice"
    override val chatWrappedTopEmojis = "Top Reactions"
    override val chatWrappedPeakHour = "Peak Hour"
    override val chatWrappedSincePrefix = "Chatting since"
    override val chatWrappedShareBtn = "Share Summary"
    override val chatWrappedExportPdfBtn = "Save PDF Backup"
    override val chatWrappedExportTxtBtn = "Export .TXT"
    override val chatWrappedSavedNotice = "Backup saved in Downloads/FaizoWorld"

    override val shakeToHideTitle = "Shake-to-Hide Privacy Mode"
    override val shakeToHideDesc = "Firmly shake your phone to instantly hide chats behind a harmless Study Notes screen."
    override val shakeToHideTestBtn = "Preview Decoy Screen"
    override val panicDecoyTitle = "Quick Study & Unit Notes"
    override val panicDecoySubtitle = "Offline formulas & rough scratchpad"
    override val panicDecoyHoldHint = "Long-press lock icon in top-right to return to FaizoWorld"

    override val ludoTitle = "Classic Ludo"
    override val ludoSubtitle = "Real-time 1v1 or up to 4 players in groups"
    override val ludo1v1Tag = "1v1"
    override val ludoGroupTag = "Group 4P"
    override val ludoWaitingBadge = "WAITING"
    override val ludoLiveBadge = "LIVE"
    override val ludoFinishedBadge = "FINISHED 🏆"
    override val ludoJoinPrefix = "Join"
    override val ludoStartGame = "Start Game"
    override val ludoNeedTwoPlayers = "Need 2+ Players"
    override val ludoPlayTurn = "Play Turn 🎲"
    override val ludoOpenBoard = "Open Board"
    override val ludoRematch = "Rematch"
    override val ludoRollDice = "ROLL DICE 🎲"
    override val ludoPickTokenHint = "Tap a glowing token to move"
    override val ludoWaitingOpponent = "Waiting for turn..."
    override val ludoYourTurn = "Your Turn!"
    override val ludoChatTitle = "Match Chat"
    override val ludoChatPlaceholder = "Say something in chat..."
    override val ludoPodiumTitle = "Match Podium"
    override val ludoCapturesLabel = "Captures"
    override val ludoSixesLabel = "Sixes"
}

private object BanglaAppStrings : AppStrings {
    override val isBangla = true

    override val tabHome = "হোম"
    override val tabChats = "চ্যাট"
    override val tabProfile = "প্রোফাইল"
    override val appTitle = "FaizoWorld"
    override val unableToLoadProfile = "আপনার FaizoWorld প্রোফাইল লোড করা যায়নি"
    override val okLabel = "ঠিক আছে"

    override val loginSubtitle = "বাংলাদেশের জন্য দ্রুত মেসেজ, ভয়েস ও ভিডিও কল"
    override val welcomeTitle = "FaizoWorld-এ স্বাগতম"
    override val welcomeSubtitle = "কোনো SMS OTP ছাড়াই সরাসরি আপনার Gmail দিয়ে লগ-ইন বা সাইন-আপ করুন।"
    override val signInCardTitle = "Gmail দিয়ে লগ-ইন / সাইন-আপ"
    override val signInCardSubtitle = "এক ট্যাপেই গুগল সাইন-ইন • প্রোফাইলে OTP ছাড়াই নাম্বার যোগ করুন"
    override val checkingGmailSession = "Gmail সেশন যাচাই হচ্ছে..."
    override val signingInGmail = "Gmail দিয়ে লগ-ইন হচ্ছে..."
    override val continueWithGmail = "Gmail দিয়ে এগিয়ে যান"
    override val connectHassleFree = "Gmail বা সেভ করা +880 নাম্বার দিয়ে ঝামেলা ছাড়াই যুক্ত হোন"
    override val badgeRealTimeChat = "লাইভ চ্যাট"
    override val badgeVoiceCall = "ভয়েস কল"
    override val badgeVideoCall = "ভিডিও কল"
    override val badgeVoiceMessage = "ভয়েস মেসেজ"
    override val badgePhotoSend = "ছবি পাঠানো"
    override val loginFooterNote = "নতুন ইউজাররা একবার নাম ও +880 নাম্বার দিলেই প্রোফাইল সম্পূর্ণ হয়ে যাবে—কোনো OTP লাগবে না।"

    override val completeProfileHeader = "প্রোফাইল সম্পূর্ণ করুন"
    override val switchAccount = "অ্যাকাউন্ট বদলান"
    override val finishProfileTitle = "আপনার প্রোফাইল সেটআপ শেষ করুন"
    override val finishProfileBody = "আপনার নাম ও +880 মোবাইল নাম্বার দিন যাতে বন্ধুরা Gmail বা ফোনের সেভ করা নাম্বার দিয়ে খুঁজে পায়। কোনো OTP লাগবে না।"
    override val verifiedGmailAccount = "ভেরিফায়েড Gmail অ্যাকাউন্ট"
    override val displayNameLabel = "আপনার নাম"
    override val displayNamePlaceholder = "যেমন: তিহান আহমেদ"
    override val bdMobileLabel = "বাংলাদেশি মোবাইল (+8801...)"
    override val bdMobileSupporting = "+8801XXXXXXXXX বা 01XXXXXXXXX দিন • OTP ভেরিফিকেশন লাগবে না"
    override val savingProfile = "প্রোফাইল সেভ হচ্ছে..."
    override val saveProfileStartChatting = "প্রোফাইল সেভ করে চ্যাট শুরু করুন"

    override val welcomePrefix = "স্বাগতম,"
    override val readyToChat = "চ্যাটের জন্য প্রস্তুত"
    override val unreadSingle = "টি অপঠিত মেসেজ"
    override val unreadPlural = "টি অপঠিত মেসেজ"
    override val featuresHeading = "সুবিধাসমূহ"
    override val availableBadge = "চালু আছে"
    override val groupChatsTitle = "গ্রুপ চ্যাট"
    override val groupChatsSubtitle = "পরিবার, বন্ধু বা টিমের সাথে গ্রুপ রুম বানিয়ে চ্যাট ও কথা বলুন।"
    override val findFriendsTitle = "বন্ধু খুঁজুন"
    override val findFriendsSubtitle = "+880 মোবাইল নাম্বার, Gmail বা ফোনের কন্ট্যাক্ট দিয়ে বন্ধু খুঁজে চ্যাট শুরু করুন।"
    override val inviteOthersTitle = "বন্ধুদের আমন্ত্রণ জানান"
    override val inviteOthersSubtitle = "SMS, WhatsApp বা Messenger-এ এক ট্যাপেই FaizoWorld আমন্ত্রণ পাঠান।"
    override val aboutFaizoTitle = "FaizoWorld সম্পর্কে"
    override val aboutFaizoBody = "বাংলাদেশের মানুষের সহজ ও দ্রুত যোগাযোগের জন্য তৈরি। Wi-Fi ও মোবাইল ডেটায় দ্রুত চ্যাট, ভয়েস নোট, ছবি এবং লাইভ ভয়েস ও ভিডিও কল উপভোগ করুন।"

    override val searchChatsPlaceholder = "চ্যাট, নাম বা মেসেজ খুঁজুন..."
    override val clearSearchDesc = "সার্চ মুছুন"
    override val searchingAllChats = "সব চ্যাট ও মেসেজ খোঁজা হচ্ছে..."
    override val conversationsMatchSuffix = "টি চ্যাট"
    override val messagesMatchSuffix = "টি মেসেজ"
    override val filterAll = "সব"
    override val filterDirect = "প্রাইভেট"
    override val filterGroups = "গ্রুপ"
    override val filterUnread = "অপঠিত"
    override val filterArchived = "আর্কাইভ"
    override val loadingConversations = "চ্যাট লোড হচ্ছে..."
    override val couldNotLoadChats = "চ্যাট তালিকা লোড করা যায়নি"
    override val retry = "আবার চেষ্টা করুন"
    override val noMatchingConversations = "মিলে যাওয়া কোনো চ্যাট পাওয়া যায়নি"
    override val resetSearchFilters = "ফিল্টার রিসেট করুন"
    override val emptyChatsTitle = "এখনো কোনো চ্যাট নেই"
    override val emptyChatsSubtitle = "Gmail বা +880 মোবাইল নাম্বার দিয়ে বন্ধু খুঁজুন অথবা একটি গ্রুপ চ্যাট তৈরি করুন।"
    override val emptyArchivedTitle = "আর্কাইভ করা কোনো চ্যাট নেই"
    override val emptyArchivedSubtitle = "যেকোনো চ্যাটে লং-প্রেস করে সেটি আর্কাইভে সরিয়ে রাখতে পারবেন।"
    override val onlineLabel = "অনলাইন"
    override val offlineLabel = "অফলাইন"
    override val conversationsHeader = "চ্যাট ও অংশগ্রহণকারীরা"
    override val messagesHeader = "মেসেজসমূহ"
    override val youPrefix = "আপনি: "
    override val sayHelloOnFaizo = "FaizoWorld-এ হ্যালো বলুন"
    override val participantPrefix = "সদস্য"
    override val memberFallback = "সদস্য"
    override val archiveChatAction = "চ্যাট আর্কাইভ করুন"
    override val unarchiveChatAction = "আর্কাইভ থেকে ফেরান"
    override val startNewChatDesc = "নতুন চ্যাট শুরু করুন"

    override val startConversation = "নতুন চ্যাট শুরু করুন"
    override val newDirectChat = "১-অন-১ চ্যাট"
    override val newDirectChatSub = "+880 নাম্বার, Gmail বা সেভ করা কন্ট্যাক্ট দিয়ে বন্ধু খুঁজুন।"
    override val newGroupChat = "নতুন গ্রুপ চ্যাট"
    override val newGroupChatSub = "একাধিক বন্ধুকে নিয়ে গ্রুপ চ্যাট ও কল রুম তৈরি করুন।"
    override val findFriendsHint = "Gmail, +880 নাম্বার অথবা ফোনের সেভ করা কন্ট্যাক্ট দিয়ে খুঁজুন।"
    override val gmailOrPhonePlaceholder = "Gmail অথবা 017XXXXXXXX"
    override val pickPhoneContact = "ফোনের কন্ট্যাক্ট থেকে নাম্বার বাছাই করুন"
    override val contactNoPhoneHint = "বাছাই করা কন্ট্যাক্টে কোনো মোবাইল নাম্বার নেই।"
    override val contactReadErrorHint = "কন্ট্যাক্ট পড়া যায়নি। উপরে +880 নাম্বার বা Gmail লিখুন।"
    override val noContactsAppHint = "ফোনের কন্ট্যাক্ট অ্যাপ পাওয়া যায়নি। উপরে Gmail বা নাম্বার লিখুন।"
    override val searchingDirectory = "FaizoWorld ডিরেক্টরি খোঁজা হচ্ছে..."
    override val startChatAction = "চ্যাট"
    override val noFriendFoundHint = "এই নাম্বার বা ইমেইলে এখনো কোনো FaizoWorld অ্যাকাউন্ট নেই।"
    override val inviteViaShare = "লিংক শেয়ার করুন"
    override val sendSmsInvite = "SMS আমন্ত্রণ পাঠান"
    override val savedContactsTitle = "সেভ করা বন্ধুরা"
    override val noSavedContactsYet = "উপরে বন্ধু খুঁজলে তাদের তালিকা এখানে সেভ থাকবে।"
    override val noSavedContactMatchPrefix = "\""
    override val noSavedContactMatchSuffix = "\"-এর সাথে কোনো সেভ করা কন্ট্যাক্ট মেলেনি। উপরে সার্চ বোতামে চাপ দিন।"
    override val createGroupTitle = "নতুন গ্রুপ তৈরি করুন"
    override val groupNameLabel = "গ্রুপের নাম"
    override val groupNamePlaceholder = "যেমন: ঢাকা আড্ডা, ফ্যামিলি গ্রুপ"
    override val selectFriendsLabel = "বন্ধু বাছাই করুন"
    override val selectedSuffix = "জন নির্বাচিত"
    override val noContactsYetTitle = "এখনো কোনো কন্ট্যাক্ট সেভ নেই"
    override val noContactsYetBody = "গ্রুপে যোগ করতে আগে +880 নাম্বার বা Gmail দিয়ে অন্তত একজন বন্ধুকে খুঁজুন।"
    override val enterGroupNameError = "অনুগ্রহ করে গ্রুপের একটি নাম লিখুন।"
    override val selectOneFriendError = "গ্রুপ খুলতে অন্তত ১ জন বন্ধুকে বাছাই করুন।"
    override val creatingGroup = "গ্রুপ তৈরি হচ্ছে..."
    override val inviteFriendsTitle = "FaizoWorld-এ বন্ধুদের আমন্ত্রণ জানান"
    override val inviteFriendsSubtitle = "আপনার পরিবার ও বন্ধুদের FaizoWorld-এ নিয়ে আসুন।"
    override val inviteShareMessage = "আসসালামু আলাইকুম! দ্রুত চ্যাট, ভয়েস নোট, ছবি এবং লাইভ ভয়েস ও ভিডিও কলের জন্য আমার সাথে FaizoWorld-এ যুক্ত হোন।"
    override val copiedLabel = "কপি হয়েছে!"
    override val copyLabel = "কপি"
    override val shareLabel = "শেয়ার"
    override val groupInfoTitle = "গ্রুপ সেটিংস"
    override val renameGroupLabel = "গ্রুপের নাম"
    override val saveName = "নাম সেভ করুন"
    override val changeGroupPhoto = "গ্রুপের ছবি বদলান"
    override val removePhoto = "ছবি মুছুন"
    override val addMembersTitle = "গ্রুপে নতুন বন্ধু যোগ করুন"
    override val addSelectedMembers = "নির্বাচিতদের যোগ করুন"
    override val leaveGroup = "গ্রুপ ছাড়ুন"
    override val leaveGroupConfirmTitle = "গ্রুপ থেকে বের হবেন?"
    override val leaveGroupConfirmBody = "বের হয়ে গেলে কেউ আবার যোগ না করা পর্যন্ত এই গ্রুপের মেসেজ বা কল পাবেন না।"
    override val membersLabel = "সদস্য"
    override val youSuffix = "আপনি"
    override val minMembersToLeaveHint = "গ্রুপ ছাড়ার জন্য গ্রুপে অন্তত ৩ জন সদস্য থাকতে হবে।"

    override val backToChatsDesc = "চ্যাটে ফিরুন"
    override val conversationFallbackTitle = "চ্যাট"
    override val loadOlderMessages = "আরো পুরানো মেসেজ লোড করুন"
    override val startVoiceCallDesc = "ভয়েস কল করুন"
    override val startVideoCallDesc = "১-অন-১ ভিডিও কল করুন"
    override val moodStylingDesc = "চ্যাটের মুড ও থিম"
    override val toggleQuietFocusDesc = "নীরব ফোকাস মোড"
    override val refreshSmartRepliesDesc = "বাংলা ও ইংরেজি স্মার্ট রিপ্লাই আনুন"
    override val cameraPhotoDesc = "ক্যামেরা দিয়ে ছবি তুলুন"
    override val galleryPhotoDesc = "গ্যালারি থেকে ছবি দিন"
    override val composerPlaceholder = "মেসেজ বা Banglish লিখুন..."
    override val tempComposerPlaceholder = "অটো-ডিলিট নোট লিখুন..."
    override val sendMessageDesc = "মেসেজ পাঠান"
    override val recordVoiceDesc = "ভয়েস রেকর্ড করুন"
    override val sendVoice = "ভয়েস পাঠান"
    override val voiceNoteLabel = "ভয়েস নোট"
    override val recordingLabel = "রেকর্ড হচ্ছে"
    override val discardVoiceDesc = "ভয়েস নোট বাতিল করুন"
    override val incomingCallTitle = "ইনকামিং ভয়েস কল"
    override val incomingVideoCallTitle = "ইনকামিং ভিডিও কল"
    override val incomingCallSubtitle = "FaizoWorld থেকে কল করছেন..."
    override val incomingVideoCallSubtitle = "FaizoWorld থেকে ভিডিও কল করছেন..."
    override val acceptCall = "রিসিভ করুন"
    override val declineCall = "কেটে দিন"
    override val callingViaFaizo = "FaizoWorld-এ কল যাচ্ছে..."
    override val tapForCallControls = "কল কন্ট্রোল দেখতে ট্যাপ করুন"
    override val faizoVoiceHeader = "FaizoWorld ভয়েস"
    override val faizoVideoHeader = "FaizoWorld ভিডিও"
    override val ringingLabel = "রিং হচ্ছে..."
    override val webrtcConnecting = "লাইভ সংযোগ হচ্ছে..."
    override val webrtcLiveAudio = "WebRTC লাইভ অডিও"
    override val webrtcLiveVideo = "WebRTC লাইভ ভিডিও"
    override val webrtcReconnecting = "পুনঃসংযোগ হচ্ছে..."
    override val connectionIssue = "সংযোগে সমস্যা"
    override val connectionFailedNetwork = "সংযোগ ব্যর্থ — নেটওয়ার্ক পরীক্ষা করুন"
    override val minimizeCallDesc = "কল ছোট করুন"
    override val leaveDuringCallTitle = "চলমান কল কাটবেন?"
    override val leaveDuringCallBody = "এই চ্যাট থেকে বের হলে আপনার চলমান কলটি কেটে যাবে।"
    override val endAndLeaveBtn = "কল কেটে বের হন"
    override val muteLabel = "মিউট"
    override val unmuteLabel = "আনমিউট"
    override val endLabel = "কাটুন"
    override val speakerLabel = "স্পিকার"
    override val cameraOnLabel = "ক্যামেরা চালু"
    override val cameraOffLabel = "ক্যামেরা বন্ধ"
    override val flipCameraLabel = "ক্যামেরা ঘোরান"
    override val editedTag = "(এডিটেড)"
    override val editingMessageLabel = "মেসেজ এডিট করছেন"
    override val saveEditDesc = "এডিট সেভ করুন"
    override val forwardedFromPrefix = "ফরওয়ার্ড করা:"
    override val editAction = "এডিট"
    override val forwardAction = "ফরওয়ার্ড"
    override val deleteAction = "ডিলিট"
    override val deleteMessageConfirmTitle = "মেসেজটি ডিলিট করবেন?"
    override val deleteMessageConfirmBody = "এই মেসেজটি সবার জন্য চ্যাট থেকে স্থায়ীভাবে মুছে যাবে।"
    override val forwardSheetTitle = "কোন চ্যাটে ফরওয়ার্ড করবেন?"
    override val noForwardTargets = "ফরওয়ার্ড করার জন্য অন্য কোনো চ্যাট নেই।"
    override val seenDesc = "দেখা হয়েছে"
    override val sentDesc = "পাঠানো হয়েছে"
    override val queuedOfflineDesc = "অফলাইন কিউতে আছে — নেটওয়ার্ক ফিরলে পাঠাবে"
    override val blockUserAction = "ব্লক করুন"
    override val unblockUserAction = "আনব্লক করুন"
    override val blockConfirmTitle = "এই ব্যবহারকারীকে ব্লক করবেন?"
    override val blockConfirmBody = "ব্লক করলে তার কাছ থেকে কোনো কল অ্যালার্ট আসবে না এবং আনব্লক না করা পর্যন্ত মেসেজ পাঠানো যাবে না।"
    override val blockedUserBanner = "আপনি এই ব্যবহারকারীকে ব্লক করেছেন। কথা বলতে আনব্লক করুন।"
    override val clearChatAction = "চ্যাট ক্লিয়ার করুন"
    override val clearChatConfirmTitle = "আপনার চ্যাট ক্লিয়ার করবেন?"
    override val clearChatConfirmBody = "পুরানো মেসেজগুলো শুধু আপনার দিক থেকেই লুকানো হবে। অন্য ব্যবহারকারীর চ্যাট হিস্ট্রি অপরিবর্তিত থাকবে।"
    override val searchInChatDesc = "চ্যাটের ভেতর খুঁজুন"
    override val searchInChatPlaceholder = "এই চ্যাটে মেসেজ খুঁজুন..."
    override val noMatchesFound = "কোনো মিল নেই"
    override val prevMatchDesc = "আগের ফলাফল"
    override val nextMatchDesc = "পরের ফলাফল"
    override val sharedMediaAction = "মিডিয়া ও ফাইল"
    override val sharedMediaTitle = "শেয়ার করা মিডিয়া ও ফাইল"
    override val mediaTabPhotos = "ছবি"
    override val mediaTabVideos = "ভিডিও"
    override val mediaTabVoice = "ভয়েস"
    override val mediaTabFiles = "ফাইল"
    override val noSharedPhotos = "এখনো কোনো ছবি শেয়ার করা হয়নি।"
    override val noSharedVideos = "এখনো কোনো ভিডিও শেয়ার করা হয়নি।"
    override val noSharedVoice = "এখনো কোনো ভয়েস নোট নেই।"
    override val noSharedFiles = "এখনো কোনো PDF বা ডকুমেন্ট নেই।"
    override val attachMediaDesc = "ভিডিও বা ডকুমেন্ট যুক্ত করুন"
    override val attachVideoLabel = "ভিডিও"
    override val attachDocumentLabel = "PDF / ফাইল"
    override val videoAttachmentTag = "ভিডিও"
    override val documentAttachmentTag = "ডকুমেন্ট"
    override val playVideoAction = "ভিডিও চালু করুন"
    override val openDocumentAction = "ফাইল খুলুন"
    override val uploadingMediaLabel = "মিডিয়া আপলোড হচ্ছে..."
    override val removeContactDesc = "কন্ট্যাক্ট সরান"
    override val removeContactConfirmTitle = "সেভ করা কন্ট্যাক্ট সরাবেন?"
    override val removeContactConfirmBody = "তাকে আপনার সেভ করা তালিকা থেকে সরানো হবে, তবে আগের চ্যাট থাকবে।"
    override val missedCallNoAnswer = "রিসিভ করা হয়নি — রিং সময় শেষ"
    override val couldNotLoadMessages = "মেসেজ লোড করা যায়নি"
    override val startConversationTitle = "কথোপকথন শুরু করুন"
    override val startConversationBody = "মেসেজ, ছবি, ভিডিও, PDF, ভয়েস নোট পাঠান অথবা লাইভ ভয়েস ও ভিডিও কল করুন।"
    override val sayAssalamuAlaikum = "আসসালামু আলাইকুম বলুন!"
    override val tapToDismiss = "বাদ দিতে ট্যাপ করুন"
    override val threadAnchorLabel = "পিন করা বার্তা"
    override val replyingToPrefix = "রিপ্লাই দিচ্ছেন:"
    override val quietFocusLabel = "নীরব ফোকাস"
    override val autoFadingNoteLabel = "অটো-ডিলিট নোট"
    override val tempNoteLabel = "ক্ষণস্থায়ী নোট"
    override val banglishPanelTitle = "Banglish → বাংলা ও English"
    override val craftingBanglish = "সুন্দর বাংলা ও ইংরেজি তৈরি হচ্ছে..."
    override val moodStyleTitle = "চ্যাটের মুড ও স্টাইল"
    override val moodStyleSub = "এই চ্যাটের সবার সাথে লাইভ থিম শেয়ার হবে।"
    override val adaptMoodWithAi = "AI দিয়ে স্বয়ংক্রিয় মুড সেট করুন"
    override val activeLabel = "চালু"
    override val smartRepliesTitle = "স্মার্ট রিপ্লাই"
    override val smartReplyBoth = "উভয়"
    override val craftingSmartReplies = "৩টি বাংলা ও ইংরেজি রিপ্লাই তৈরি হচ্ছে..."
    override val tapSendHoldEdit = "ট্যাপে পাঠান • ধরে রাখলে এডিট"
    override val fadesInPrefix = "মুছে যাবে"
    override val hideTranslation = "লুকান"
    override val bnEnToggle = "বাংলা↔EN"
    override val replyDesc = "রিপ্লাই দিন"
    override val reactOrPinDesc = "রিঅ্যাক্ট, এডিট বা ফরওয়ার্ড"
    override val pinAnchorDesc = "থ্রেড হিসেবে পিন করুন"
    override val refMessageGoneError = "মূল মেসেজটি এখন আর দৃশ্যমান নয়।"
    override val cameraUnavailableError = "এই ডিভাইসে ক্যামেরা পাওয়া যাচ্ছে না।"
    override val micPermissionRequired = "ভয়েস নোট ও কলের জন্য মাইক্রোফোন অনুমতি প্রয়োজন।"
    override val cameraMicPermissionRequired = "ভিডিও কলের জন্য ক্যামেরা ও মাইক্রোফোন অনুমতি প্রয়োজন।"
    override val cameraPermissionRequired = "ছবি তুলতে ক্যামেরা অনুমতি প্রয়োজন।"
    override val voiceTooShortError = "ভয়েস নোট খুব ছোট ছিল বা রেকর্ড করা যায়নি।"

    override val verifiedBdAccount = "ভেরিফায়েড বাংলাদেশি অ্যাকাউন্ট"
    override val phoneNumberLabel = "মোবাইল নাম্বার"
    override val emailLabel = "ইমেইল"
    override val notSetLabel = "দেওয়া হয়নি"
    override val bioLabel = "বায়ো / স্ট্যাটাস"
    override val bioPlaceholder = "যেমন: ঢাকা • ডিজাইনার ও চা প্রেমী"
    override val noBioAdded = "নিজের সম্পর্কে ছোট্ট একটি বায়ো লিখুন"
    override val editBioAction = "বায়ো এডিট করুন"
    override val privacyTitle = "প্রাইভেসি"
    override val privacySubtitle = "আপনার অনলাইন ও সর্বশেষ দেখা স্ট্যাটাস কে দেখবে"
    override val showOnlineStatusTitle = "অনলাইন ও সর্বশেষ দেখা দেখান"
    override val showOnlineStatusDesc = "বন্ধ থাকলে বন্ধুরা 'সর্বশেষ দেখা গোপন' দেখতে পাবে"
    override val lastSeenHiddenLabel = "সর্বশেষ দেখা গোপন"
    override val changeProfilePhoto = "ছবি বদলান"
    override val chooseFromGallery = "গ্যালারি"
    override val takeCameraPhoto = "ক্যামেরা"
    override val removeProfilePhoto = "ছবি সরান"
    override val editNameOrNumber = "নাম বা +880 নাম্বার এডিট করুন"
    override val blockedUsersTitle = "ব্লক তালিকা"
    override val blockedUsersSubtitle = "ব্লক করা ব্যবহারকারীদের ম্যানেজ করুন"
    override val noBlockedUsers = "কেউ ব্লক করা নেই।"
    override val unblockAction = "আনব্লক করুন"
    override val appearanceTitle = "থিম ও ডিজাইন"
    override val appearanceSubtitle = "FaizoWorld দেখতে কেমন হবে বাছুন"
    override val themeSystemTitle = "সিস্টেম ডিফল্ট"
    override val themeSystemSub = "আপনার অ্যান্ড্রয়েড ফোনের থিম অনুযায়ী চলবে"
    override val themeLightTitle = "লাইট মোড"
    override val themeLightSub = "উজ্জ্বল মডার্ন ইন্ডিগো ও স্কাই-ব্লু রঙ"
    override val themeDarkTitle = "ডার্ক মোড"
    override val themeDarkSub = "চোখের আরামের জন্য স্ল্যাট ও ইন্ডিগো নাইট থিম"
    override val themeBadgeSystem = "সিস্টেম"
    override val themeBadgeLight = "লাইট"
    override val themeBadgeDark = "ডার্ক"
    override val languageTitle = "অ্যাপের ভাষা"
    override val languageSubtitle = "বাংলা এবং English-এর মধ্যে পরিবর্তন করুন"
    override val notificationsTitle = "কল ও মেসেজ নোটিফিকেশন"
    override val notificationsEnabledDesc = "অ্যাপ খোলা বা মিনিমাইজ অবস্থায় থাকলে লাইভ অ্যালার্ট চালু আছে"
    override val notificationsDisabledDesc = "ইনকামিং কল ও মেসেজ অ্যালার্টের জন্য অনুমতি দিন"
    override val enableNotificationsBtn = "নোটিফিকেশন চালু করুন"
    override val testNotificationSoundBtn = "সাউন্ড টেস্ট করুন"
    override val openNotificationSettingsBtn = "অ্যালার্ট সেটিংস"
    override val notificationChannelMutedWarning = "ফোনের সেটিংস থেকে মেসেজ সাউন্ড মিউট করা আছে। চালু করতে অ্যালার্ট সেটিংসে যান।"
    override val notificationHeadsUpDisabledWarning = "মেসেজ পপ-আপ ব্যানার বন্ধ আছে। অ্যালার্ট সেটিংস থেকে 'Pop on screen' চালু করুন।"
    override val batteryOptimizationTitle = "ব্যাকগ্রাউন্ড ডেলিভারি"
    override val batteryOptimizationUnrestrictedDesc = "আনরেস্ট্রিক্টেড — অ্যাপ বন্ধ থাকলেও নোটিফিকেশন আসবে"
    override val batteryOptimizationRestrictedDesc = "ব্যাটারি অপটিমাইজেশনের কারণে অ্যাপ বন্ধ থাকলে নোটিফিকেশন দেরিতে আসতে পারে। 'Unrestricted' অনুমতি দিন।"
    override val openBatterySettingsBtn = "ব্যাটারি সেটিংস"
    override val allowUnrestrictedBatteryBtn = "ব্যাটারি অপটিমাইজেশন বন্ধ করুন"
    override val autoStartTitle = "ফোনের AutoStart অনুমতি"
    override val autoStartPendingDesc = "অ্যাপ পুরোপুরি বন্ধ করলেও সাথে সাথে মেসেজ ও কলের পপ-আপ পেতে সেটিংস থেকে AutoStart চালু করুন।"
    override val autoStartConfirmedDesc = "AutoStart সেটিংস খোলা হয়েছে — প্রয়োজনে যেকোনো সময় আবার যাচাই করতে পারেন।"
    override val openAutoStartBtn = "AutoStart চালু করুন"
    override val recheckAutoStartBtn = "AutoStart সেটিংস খুলুন"
    override val bgSetupDialogTitle = "তাৎক্ষণিক কল ও মেসেজ অ্যালার্ট"
    override val bgSetupDialogBody = "অ্যাপ মিনিমাইজ বা স্ক্রিন বন্ধ থাকলেও হোয়াটসঅ্যাপের মতো সাথে সাথে পপ-আপ মেসেজ ও কল পেতে নিচের অনুমতিগুলো চালু রাখুন:"
    override val bgSetupBatteryStepTitle = "ব্যাটারি আনরেস্ট্রিক্টেড"
    override val bgSetupBatteryAllowedLabel = "অনুমতি দেওয়া আছে — ব্যাকগ্রাউন্ডে ঠিকমতো চলবে"
    override val bgSetupBatteryNeededLabel = "ব্যাটারি অপটিমাইজেশন বন্ধ করতে ট্যাপ করে Allow দিন"
    override val bgSetupAutoStartStepTitle = "ফোন AutoStart"
    override val bgSetupAutoStartGuide = "সেটিংস থেকে FaizoWorld-এর AutoStart চালু (ON) করে দিন, যেন অ্যাপ সোয়াইপ করে বন্ধ করলেও অ্যালার্ট আসে।"
    override val bgSetupDoneBtn = "হয়ে গেছে"
    override val bgSetupLaterBtn = "পরে করবো"
    override val testNotificationSentBody = "FaizoWorld পপ-আপ নোটিফিকেশন ও সাউন্ড ঠিকমতো কাজ করছে!"
    override val backgroundNoteDesc = "অ্যাপ খোলা বা বন্ধ থাকলেও পপ-আপ ব্যানার ও পুশ অ্যালার্ট সমর্থিত।"
    override val inAppBannerOpenAction = "খুলুন"
    override val inAppBannerDismissDesc = "বন্ধ করুন"
    override val instantBgAlertsTitle = "ইনস্ট্যান্ট ব্যাকগ্রাউন্ড অ্যালার্ট (ফ্রি)"
    override val instantBgAlertsDesc = "অ্যাপ মিনিমাইজ বা স্ক্রিন বন্ধ থাকলেও সাথে সাথে মেসেজ ও কলের পপ-আপ পেতে চালু রাখুন (কোনো খরচ ছাড়াই)"
    override val versionCountryLabel = "ভার্সন ১.০ • বাংলাদেশ"
    override val logOut = "লগ আউট"
    override val logoutConfirmTitle = "লগ আউট করবেন?"
    override val logoutConfirmBody = "আপনি যেকোনো সময় আবার লগ-ইন করে আগের চ্যাটগুলো দেখতে পারবেন।"
    override val cancel = "বাতিল"
    override val save = "সেভ করুন"

    override val muteChatAction = "নোটিফিকেশন মিউট করুন"
    override val unmuteChatAction = "মিউট বন্ধ করুন"
    override val mutedBadgeLabel = "মিউট"
    override val groupCreatorBadge = "ক্রিয়েটর"
    override val removeMemberAction = "সরান"
    override val removeMemberConfirmTitle = "গ্রুপ থেকে সদস্য সরাবেন?"
    override val removeMemberConfirmBody = "তাকে এই গ্রুপ থেকে সরানো হবে এবং সে আর এই গ্রুপের নতুন মেসেজ বা কল পাবে না।"
    override val minMembersToRemoveHint = "কোনো সদস্যকে সরাতে হলে গ্রুপে অন্তত ৩ জন সদস্য থাকতে হবে।"
    override val copyMessageDesc = "মেসেজ কপি করুন"
    override val messageCopiedNotice = "মেসেজ ক্লিপবোর্ডে কপি হয়েছে"
    override val mediaCaptionDialogPhotoTitle = "ছবি পাঠান"
    override val mediaCaptionDialogVideoTitle = "ভিডিও পাঠান"
    override val captionPlaceholder = "ক্যাপশন লিখুন (ঐচ্ছিক)..."
    override val sendAction = "পাঠান"
    override val pdfViewerTitle = "PDF ডকুমেন্ট"
    override val pdfLoadingLabel = "PDF লোড হচ্ছে..."
    override val pdfPageCounterLabel = "পৃষ্ঠা"
    override val openExternallyAction = "বাইরে খুলুন"
    override val pdfLoadError = "অ্যাপের ভেতরে PDF খোলা যায়নি। বাইরে খুলতে পারেন।"
    override val deleteAccountTitle = "অ্যাকাউন্ট ডিলিট করুন"
    override val deleteAccountSubtitle = "প্রোফাইল, কন্ট্যাক্ট ও লগ-ইন তথ্য স্থায়ীভাবে মুছে ফেলুন"
    override val deleteAccountConfirmTitle = "স্থায়ীভাবে অ্যাকাউন্ট ডিলিট করবেন?"
    override val deleteAccountConfirmBody = "এতে আপনার FaizoWorld প্রোফাইল, সেভ করা কন্ট্যাক্ট, অনলাইন স্ট্যাটাস এবং গুগল লগ-ইন স্থায়ীভাবে মুছে যাবে। কাজটি আর ফেরানো যাবে না।"
    override val deletingAccountLabel = "অ্যাকাউন্ট ডিলিট হচ্ছে..."
    override val reauthRequiredTitle = "Google দিয়ে নিশ্চিত করুন"
    override val reauthRequiredBody = "নিরাপত্তার জন্য অ্যাকাউন্ট স্থায়ীভাবে ডিলিট করার আগে আবার Google দিয়ে যাচাই করুন।"
    override val reauthAndDeleteAction = "যাচাই করে ডিলিট করুন"

    override val offlineBannerTitle = "অফলাইন — ইন্টারনেটের জন্য অপেক্ষা করছে"
    override val offlineBannerSubtitle = "নেটওয়ার্ক ফিরলেই মেসেজ ও মিডিয়া স্বয়ংক্রিয়ভাবে সিঙ্ক হবে।"
    override val audioRouteTitle = "অডিও আউটপুট"
    override val routeBluetoothLabel = "ব্লুটুথ"
    override val routeHeadsetLabel = "হেডসেট"
    override val routeSpeakerLabel = "স্পিকার"
    override val routeEarpieceLabel = "ইয়ারপিস"
    override val groupCallMeshBadge = "৪-জনের ম্যাশ অডিও"
    override val groupCallFullError = "গ্রুপ কলে ইতিমধ্যেই সর্বোচ্চ ৪ জন যুক্ত আছেন।"
    override val groupCallParticipantsPrefix = "অংশগ্রহণকারী"
    override val peerConnectedLabel = "যুক্ত"
    override val peerJoiningLabel = "যুক্ত হচ্ছে..."
    override val uploadingPctLabel = "আপলোড হচ্ছে"
    override val uploadFailedLabel = "আপলোড ব্যর্থ হয়েছে"
    override val retryUploadAction = "আবার চেষ্টা"
    override val cancelUploadAction = "বাতিল"
    override val saveToDeviceAction = "ডিভাইসে সেভ করুন"
    override val savedToDeviceNotice = "ডিভাইসে সেভ করা হয়েছে"
    override val saveFailedError = "ফাইল ডিভাইসে সেভ করা যায়নি।"
    override val shareMediaAction = "শেয়ার করুন"
    override val scrollToBottomDesc = "নিচে সর্বশেষ মেসেজে যান"
    override val newMessagesBadgeSuffix = "নতুন"
    override val starredMessagesAction = "স্টার করা মেসেজ"
    override val starredMessagesTitle = "স্টার করা মেসেজসমূহ"
    override val noStarredMessages = "এখনো কোনো স্টার করা মেসেজ নেই। যেকোনো মেসেজ ধরে ★ আইকনে ট্যাপ করলে এখানে সেভ থাকবে।"
    override val starMessageAction = "মেসেজে স্টার দিন"
    override val unstarMessageAction = "স্টার সরান"
    override val reportUserAction = "ইউজার রিপোর্ট করুন"
    override val reportMessageAction = "মেসেজ রিপোর্ট করুন"
    override val reportDialogTitle = "অভিযোগ বা রিপোর্ট পাঠান"
    override val reportReasonSpam = "স্প্যাম বা প্রতারণা"
    override val reportReasonHarassment = "হয়রানি বা গালাগালি"
    override val reportReasonInappropriate = "অনুপযুক্ত বা ক্ষতিকর কনটেন্ট"
    override val reportReasonImpersonation = "ছদ্মবেশ বা ভুয়া পরিচয়"
    override val reportReasonOther = "অন্যান্য নিরাপত্তা সমস্যা"
    override val reportDetailsPlaceholder = "বিস্তারিত লিখুন (ঐচ্ছিক, সর্বোচ্চ ৩০০ অক্ষর)..."
    override val submitReportAction = "রিপোর্ট জমা দিন"
    override val reportSubmittedNotice = "আপনার রিপোর্ট জমা হয়েছে। কমিউনিটি নিরাপদ রাখতে সাহায্যের জন্য ধন্যবাদ।"

    override val filterCalls = "কল"
    override val emptyCallsTitle = "এখনো কোনো কল হিস্ট্রি নেই"
    override val emptyCallsSubtitle = "আপনার সাম্প্রতিক ভয়েস, ভিডিও ও মিসড কল এখানে দেখা যাবে।"
    override val callsRefreshAction = "রিফ্রেশ"
    override val callOutcomeMissed = "মিসড"
    override val callOutcomeDeclined = "প্রত্যাখ্যাত"
    override val callOutcomeOutgoing = "আউটগোয়িং"
    override val callOutcomeIncoming = "ইনকামিং"
    override val callTypeVideo = "ভিডিও"
    override val callTypeVoice = "ভয়েস"
    override val sendingMessageLabel = "পাঠানো হচ্ছে..."
    override val sendFailedLabel = "মেসেজ পাঠানো যায়নি"
    override val deleteGroupAction = "গ্রুপ ডিলিট করুন"
    override val deleteGroupConfirmTitle = "গ্রুপটি স্থায়ীভাবে ডিলিট করবেন?"
    override val deleteGroupConfirmBody = "এতে সবার জন্য এই গ্রুপ চ্যাটটি স্থায়ীভাবে মুছে যাবে এবং আর ফিরিয়ে আনা যাবে না।"
    override val privacyPolicyTitle = "প্রাইভেসি পলিসি ও ডেটা নিরাপত্তা"
    override val privacyPolicyAction = "প্রাইভেসি পলিসি"
    override val fullScreenCallsTitle = "লকস্ক্রিন ফুল-স্ক্রিন কল অ্যালার্ট"
    override val fullScreenCallsEnabledDesc = "Android 14+ এ লকস্ক্রিনে ফুল-স্ক্রিন কল অ্যালার্ট চালু আছে"
    override val fullScreenCallsDisabledDesc = "ফোন লক থাকলে ফুল-স্ক্রিন ইনকামিং কল দেখাতে অনুমতি দিন"
    override val openSettingsAction = "সেটিংস থেকে চালু করুন"
    override val searchCallsPlaceholder = "নাম বা ধরন দিয়ে কল খুঁজুন..."
    override val callsMatchSuffix = "টি কল"
    override val noMatchingCallsTitle = "মিলে যাওয়া কোনো কল নেই"
    override val noMatchingCallsSubtitle = "অন্য নাম বা 'ভিডিও', 'ভয়েস' বা 'মিসড' দিয়ে খুঁজুন অথবা সার্চ মুছুন।"

    override val nearbyMeshCardTitle = "অফলাইন ওয়াকিটকি ও ম্যাশ"
    override val nearbyMeshCardSubtitle = "Wi-Fi বা MB ছাড়াই আশেপাশের ফোনে ফ্রি চ্যাট, ওয়াকিটকি ভয়েস, ছবি ও SOS এলার্ট পাঠান।"
    override val freeOfflineBadge = "ফ্রি অফলাইন"
    override val nearbyMeshScreenTitle = "অফলাইন ওয়াকিটকি ও ম্যাশ"
    override val nearbyStartMeshBtn = "ম্যাশ ও সার্চ চালু করুন"
    override val nearbyStopMeshBtn = "ম্যাশ বন্ধ করুন"
    override val nearbyPeersConnectedLabel = "যুক্ত ডিভাইস"
    override val nearbyPeersDiscoveredLabel = "কাছে পাওয়া গেছে"
    override val nearbyHoldToTalk = "চাপ দিয়ে ধরে কথা বলুন (ওয়াকিটকি)"
    override val nearbySpeakingNow = "লাইভ অডিও পাঠানো হচ্ছে..."
    override val nearbyReceivingVoice = "ওয়াকিটকি অডিও আসছে"
    override val nearbyMeshChatPlaceholder = "অফলাইন ম্যাশ মেসেজ (৫ হপ পর্যন্ত রিলে হবে)..."
    override val nearbySendPhotoAction = "ছবি পাঠান"
    override val nearbyNoPeersHint = "ইন্টারনেট বা সিমের MB ছাড়াই দুইটি ফোনে Bluetooth ও Wi-Fi অন করে 'ম্যাশ ও সার্চ চালু করুন' চাপুন।"
    override val nearbyPermissionsTitle = "Bluetooth, Nearby ও মাইক অনুমতি প্রয়োজন"
    override val nearbyPermissionsBody = "অফলাইনে আশেপাশের ফোনের সাথে অডিও ও মেসেজ আদান-প্রদানের জন্য Bluetooth/Nearby ও মাইক্রোফোন অনুমতি দিন।"
    override val nearbyGrantPermissionsBtn = "অনুমতি দিন"
    override val sosTriggerButton = "SOS বিপদ সংকেত"
    override val sosConfirmTitle = "অফলাইন SOS অ্যালার্ট পাঠাবেন?"
    override val sosConfirmBody = "আপনার ব্যাটারি লেভেলসহ একটি জরুরি SOS অ্যালার্ট আশেপাশের সব ম্যাশ ফোনে পৌঁছে যাবে (৫ হপ পর্যন্ত)।"
    override val sosNotePlaceholder = "জরুরি বার্তা (যেমন: ২নং গেটের কাছে সাহায্য প্রয়োজন)..."
    override val sosSendNowAction = "SOS পাঠান"
    override val sosTorchStrobeOn = "ফ্ল্যাশ বন্ধ করুন"
    override val sosTorchStrobeOff = "ফ্ল্যাশ সিগন্যাল"
    override val sosAlertBannerTitle = "জরুরি SOS বিপদ সংকেত"
    override val sosDismissAlert = "বন্ধ করুন"
    override val sosAttachGpsTitle = "অফলাইন GPS লোকেশন যোগ করুন"
    override val sosGpsReadyLabel = "ফোনের GPS স্যাটেলাইট ব্যবহার করবে (ইন্টারনেট ছাড়াই কাজ করে)।"
    override val sosGpsPermissionMissing = "SOS-এ সঠিক লোকেশন পাঠাতে ফোনের GPS অনুমতি দিন।"
    override val sosGrantGpsBtn = "GPS অনুমতি দিন"
    override val sosOpenInMapAction = "ম্যাপে দেখুন"
    override val sosCoordsCopiedNotice = "GPS লোকেশন কপি হয়েছে"

    override val qrConnectCardTitle = "QR দিয়ে দ্রুত যুক্ত হোন"
    override val qrConnectCardSubtitle = "আপনার FaizoWorld QR কোড দেখান অথবা বন্ধুর QR স্ক্যান করে সাথে সাথে চ্যাট শুরু করুন।"
    override val myQrCodeBtn = "আমার QR"
    override val scanQrCodeBtn = "QR স্ক্যান"
    override val myQrTitle = "আমার FaizoWorld QR"
    override val myQrSubtitle = "বন্ধুকে এই কোডটি স্ক্যান করতে বললে সাথে সাথেই আপনার সাথে চ্যাট শুরু করতে পারবে।"
    override val scanQrTitle = "বন্ধুর QR কোড স্ক্যান করুন"
    override val scanQrHint = "ক্যামেরাটি বন্ধুর FaizoWorld QR কোডের দিকে ধরুন"
    override val qrInvalidNotice = "এটি বৈধ FaizoWorld QR কোড নয়।"
    override val qrCameraPermissionBody = "বন্ধুর QR কোড স্ক্যান করতে ক্যামেরার অনুমতি প্রয়োজন।"
    override val grantCameraPermissionBtn = "ক্যামেরা অনুমতি দিন"

    override val biometricLockTitle = "বায়োমেট্রিক অ্যাপ লক"
    override val biometricLockDesc = "অ্যাপ খোলার সময় ফিঙ্গারপ্রিন্ট, ফেস লক বা ফোনের PIN চাইবে"
    override val biometricUnavailableNotice = "আগে ফোনের সেটিংস থেকে ফিঙ্গারপ্রিন্ট, ফেস লক বা স্ক্রিন লক সেট করুন।"
    override val screenshotProtectionTitle = "স্ক্রিনশট ও রেকর্ডিং সুরক্ষা"
    override val screenshotProtectionDesc = "FaizoWorld-এর ভেতরে স্ক্রিনশট বা স্ক্রিন রেকর্ড বন্ধ রাখবে"
    override val appLockedTitle = "FaizoWorld লক করা আছে"
    override val appLockedSubtitle = "আপনার চ্যাট দেখতে ফিঙ্গারপ্রিন্ট, ফেস লক বা ফোনের PIN দিয়ে আনলক করুন।"
    override val unlockAppButton = "আনলক করুন"

    override val attachPollLabel = "পোল / ভোট তৈরি করুন"
    override val createPollTitle = "গ্রুপ পোল তৈরি করুন"
    override val pollQuestionLabel = "প্রশ্ন লিখুন..."
    override val pollOptionPrefix = "বিকল্প"
    override val addPollOptionAction = "আরও বিকল্প যোগ করুন"
    override val pollSendAction = "পোল পাঠান"
    override val pollVotesSingular = "ভোট"
    override val pollVotesPlural = "ভোট"
    override val pollTapToVoteHint = "ভোট দিতে যেকোনো একটিতে ট্যাপ করুন"
    override val editDrawPhotoBtn = "আঁকুন / এডিট"
    override val drawPhotoTitle = "ছবির ওপর আঁকুন"
    override val drawUndoAction = "আনডু"
    override val drawClearAction = "মুছুন"
    override val drawDoneAction = "সেভ করুন"
    override val drawAddTextPlaceholder = "ছবির ওপর ছোট লেখা (ঐচ্ছিক)..."

    override val nearbySendFileAction = "ফাইল / PDF"
    override val nearbyFileTransferring = "অফলাইনে ফাইল যাচ্ছে..."
    override val nearbyFileOpenAction = "খুলতে ট্যাপ করুন"
    override val compassRadarAction = "কম্পাস রাডার"
    override val compassRadarTitle = "অফলাইন কম্পাস রাডার"
    override val compassTargetPrefix = "লক্ষ্য"
    override val compassWaitingGps = "আপনার GPS সিগন্যাল খুঁজছে..."
    override val compassNoSensorHint = "কম্পাস সেন্সর নেই; GPS দিক দেখানো হচ্ছে"
    override val compassDistanceAway = "দূরে"
    override val morseSignalAction = "মর্স"
    override val morseDialogTitle = "মর্স কোড ফ্ল্যাশ ও বিপার"
    override val morseInputLabel = "মেসেজ (A-Z, 0-9)"
    override val morsePlaySoundToggle = "বিপ সাউন্ড চালান"
    override val morseLoopToggle = "বারবার চালাতে থাকুন"
    override val morseSpeedLabel = "গতি"
    override val morseStartBtn = "মর্স সিগন্যাল চালান"
    override val morseStopBtn = "সিগন্যাল থামান"
    override val morseNoFlashNotice = "ক্যামেরা ফ্ল্যাশ নেই — স্ক্রিন ও বিপ দিয়ে চলছে"

    override val attachTicTacToeLabel = "কাটাকুটি গেম (Tic-Tac-Toe)"
    override val ticTacToeTitle = "কাটাকুটি গেম"
    override val ticTacToeYourTurn = "আপনার চাল"
    override val ticTacToeWaitingTurn = "প্রতিপক্ষের চাল"
    override val ticTacToeTapToJoin = "O হয়ে খেলতে ঘরে ট্যাপ করুন"
    override val ticTacToeYouWon = "আপনি জিতেছেন!"
    override val ticTacToeYouLost = "হেরে গেছেন"
    override val ticTacToeWinnerPrefix = "বিজয়ী:"
    override val ticTacToeDraw = "ম্যাচ ড্র হয়েছে!"
    override val ticTacToePlayAgain = "আবার খেলুন"
    override val savedVaultTitle = "সেভড মেসেজ ভল্ট"
    override val savedVaultSubtitle = "জরুরি লেখা, লিংক ও মেসেজ সেভ রাখার আপনার ব্যক্তিগত ক্লাউড নোটপ্যাড।"
    override val savedVaultNotePlaceholder = "ব্যক্তিগত নোট, লিংক বা রিমাইন্ডার লিখুন..."
    override val savedVaultEmptyTitle = "আপনার সেভড ভল্ট এখনো খালি"
    override val savedVaultEmptySubtitle = "যেকোনো চ্যাট থেকে জরুরি মেসেজ সেভ করুন বা ব্যক্তিগত নোট লিখে রাখুন।"
    override val saveToVaultAction = "ভল্টে সেভ করুন"
    override val savedToVaultNotice = "আপনার ভল্টে সেভ হয়েছে"
    override val savedVaultCategoryNote = "নোট"
    override val savedVaultCategoryLink = "লিংক"
    override val savedVaultCategoryReminder = "রিমাইন্ডার"
    override val attachScheduleLabel = "শিডিউল মেসেজ"
    override val scheduleDialogTitle = "সময় সেট করে মেসেজ পাঠান"
    override val scheduleTextLabel = "পরে পাঠানোর মেসেজ"
    override val schedulePreset15Min = "১৫ মিনিট পর"
    override val schedulePreset1Hour = "১ ঘণ্টা পর"
    override val schedulePresetEvening = "আজ রাত ৯টা"
    override val schedulePresetMorning = "কাল সকাল ৯টা"
    override val schedulePickCustomTime = "তারিখ ও সময় বাছুন"
    override val scheduleConfirmBtn = "শিডিউল করুন"
    override val scheduleSavedNotice = "মেসেজ শিডিউল করা হয়েছে"
    override val scheduleBannerPrefix = "টি শিডিউলড"
    override val scheduleSendNowBtn = "এখনই পাঠান"

    override val attachDoodleLabel = "ড্রয়িং / স্কেচ প্যাড"
    override val doodlePadTitle = "ফ্রিহ্যান্ড ড্রয়িং প্যাড"
    override val doodleBgWhite = "সাদা"
    override val doodleBgCream = "ক্রিম"
    override val doodleBgDark = "বোর্ড"
    override val doodleBgSky = "আকাশ"
    override val doodleEraserLabel = "ইরেজার"
    override val doodleSendBtn = "ড্রয়িং পাঠান"
    override val doodleEmptyHint = "পাঠানোর আগে আঙুল দিয়ে কিছু আঁকুন"

    override val attachGamesHubLabel = "মিনি গেম ও কুইজ"
    override val gamesPickerTitle = "চ্যাটের ভেতর গেম ও কুইজ"
    override val connect4Title = "কানেক্ট ফোর (৪-ইন-আ-রো)"
    override val connect4Subtitle = "টানা ৪টি রঙের গুটি মেলালেই জয়"
    override val connect4RedLabel = "লাল"
    override val connect4YellowLabel = "হলুদ"
    override val connect4TapCol = "গুটি ফেলতে কলামে ট্যাপ করুন"
    override val rpsTitle = "পাথর • কাগজ • কাঁচি"
    override val rpsSubtitle = "দুজনই বাছাই করলে একসাথে ফলাফল দেখাবে"
    override val rpsRock = "পাথর"
    override val rpsPaper = "কাগজ"
    override val rpsScissors = "কাঁচি"
    override val rpsLockedWait = "লক হয়েছে! প্রতিপক্ষের জন্য অপেক্ষা..."
    override val rpsTapToPlay = "গোপনে আপনার চাল বাছুন:"
    override val rpsTie = "সমান সমান (টাই)!"
    override val quizTitle = "ট্রিভিয়া কুইজ চ্যালেঞ্জ"
    override val quizSubtitle = "দেশ ও বিশ্বের মজার কুইজ দিয়ে বন্ধুদের চ্যালেঞ্জ করুন"
    override val quizNextLabel = "আরেকটি প্রশ্ন"
    override val quizCorrect = "সঠিক উত্তর!"
    override val quizWrong = "ভুল হয়েছে!"
    override val quizAnsweredCountSuffix = "জন উত্তর দিয়েছে"

    override val weatherCardTitle = "আবহাওয়া ও সূর্যোদয়-সূর্যাস্ত"
    override val weatherLoading = "তথ্য আপডেট হচ্ছে..."
    override val weatherOfflineCached = "অফলাইন সেভড"
    override val weatherSolarOnlyNote = "ইন্টারনেট ছাড়াই GPS সূর্যোদয়-সূর্যাস্ত চালু আছে"
    override val weatherSunriseLabel = "সূর্যোদয়"
    override val weatherSunsetLabel = "সূর্যাস্ত"
    override val weatherDaylightLabel = "দিনের আলো"
    override val weatherHumidityLabel = "আর্দ্রতা"
    override val weatherWindLabel = "বাতাস"
    override val weatherFeelsLikeLabel = "অনুভূত"
    override val weatherRainChanceLabel = "বৃষ্টি"
    override val weatherUseGpsBtn = "আমার GPS"
    override val weatherRefreshBtn = "রিফ্রেশ"
    override val weatherCityPickerLabel = "শহর বাছুন অথবা GPS ব্যবহার করুন"
    override val weatherForecastLabel = "৪ দিনের পূর্বাভাস"
    override val weatherCopySummaryBtn = "রিপোর্ট কপি"
    override val weatherCopiedNotice = "আবহাওয়ার সারাংশ কপি হয়েছে"

    override val prayerCardTitle = "নামাজ ও সেহরি-ইফতার"
    override val prayerOfflineBadge = "অফলাইন • করাচি"
    override val prayerFajrLabel = "ফজর"
    override val prayerSunriseLabel = "সূর্যোদয়"
    override val prayerDhuhrLabel = "যোহর"
    override val prayerAsrLabel = "আসর"
    override val prayerMaghribLabel = "মাগরিব"
    override val prayerIshaLabel = "এশা"
    override val prayerSehriEndLabel = "সেহরি শেষ"
    override val prayerIftarLabel = "ইফতার"
    override val prayerNextWaqtPrefix = "পরবর্তী:"
    override val prayerHanafiAsrLabel = "হানাফি আসর (বাংলাদেশ)"
    override val prayerStandardAsrLabel = "সাধারণ আসর"
    override val prayerCopyScheduleBtn = "সময় কপি"
    override val prayerCopiedNotice = "নামাজ ও ইফতারের সময় কপি হয়েছে"
    override val prayerTapDetailsHint = "সম্পূর্ণ সময়সূচি ও হানাফি সেটিংস দেখতে ট্যাপ করুন"

    override val attachCountdownLabel = "ইভেন্ট কাউন্টডাউন"
    override val countdownDialogTitle = "ইভেন্ট কাউন্টডাউন তৈরি করুন"
    override val countdownEventTitleLabel = "ইভেন্টের নাম (যেমন: পরীক্ষা, ট্রিপ)"
    override val countdownPresetHours2 = "২ ঘণ্টা পর"
    override val countdownPresetDays1 = "আগামীকাল"
    override val countdownPresetDays7 = "৭ দিন পর"
    override val countdownPickDateTime = "তারিখ ও সময় বাছুন"
    override val countdownSendBtn = "কাউন্টডাউন পাঠান"
    override val countdownDaysShort = "দিন"
    override val countdownHoursShort = "ঘ"
    override val countdownMinsShort = "মি"
    override val countdownSecsShort = "সে"
    override val countdownStartedBadge = "ইভেন্ট শুরু হয়েছে / সম্পন্ন!"
    override val countdownLiveBadge = "লাইভ কাউন্টডাউন"

    override val filterLocked = "লকড"
    override val lockChatAction = "চ্যাট লক করুন"
    override val unlockChatAction = "লক খুলুন"
    override val lockedChatsFolderTitle = "প্রাইভেট লকড চ্যাট"
    override val lockedFolderSubtitle = "লক করা চ্যাট দেখতে ফিঙ্গারপ্রিন্ট বা ৪-সংখ্যার পিন দিন।"
    override val lockedChatGateTitle = "এই চ্যাটটি লক করা আছে"
    override val lockedChatGateSubtitle = "মেসেজ পড়তে ফিঙ্গারপ্রিন্ট বা ৪-সংখ্যার চ্যাট পিন দিয়ে খুলুন।"
    override val unlockFolderBtn = "প্রাইভেট ফোল্ডার খুলুন"
    override val unlockChatBtn = "চ্যাট আনলক করুন"
    override val relockFolderBtn = "আবার লক করুন"
    override val emptyLockedTitle = "এখনো কোনো লক করা চ্যাট নেই"
    override val emptyLockedSubtitle = "যেকোনো চ্যাটে লং-প্রেস করে অথবা চ্যাটের ⋮ মেনু থেকে প্রাইভেট লক চালু করুন।"
    override val chatPinSetupTitle = "৪-সংখ্যার চ্যাট লক পিন দিন"
    override val chatPinSetupBody = "প্রাইভেট চ্যাট ও লকড ফোল্ডার খুলতে এই পিনটি কাজে লাগবে।"
    override val chatPinVerifyTitle = "চ্যাট লক পিন দিন"
    override val chatPinPlaceholder = "৪-সংখ্যার পিন (যেমন: 2580)"
    override val chatPinWrongError = "পিন মেলেনি। আবার চেষ্টা করুন।"
    override val chatPinInvalidError = "সঠিক ৪ সংখ্যার পিন লিখুন।"
    override val chatLockedNotice = "চ্যাট লক হয়েছে এবং লকড ফোল্ডারে গেছে"
    override val chatUnlockedNotice = "চ্যাটের লক খোলা হয়েছে"
    override val changeChatPinAction = "চ্যাট পিন বদলান"

    override val voiceStudioBtnDesc = "ভয়েস ইফেক্ট স্টুডিও"
    override val voiceStudioTitle = "ভয়েস চেঞ্জার স্টুডিও"
    override val voiceStudioSubtitle = "পাঠানোর আগে অফলাইন ইফেক্ট বাছুন ও শুনে দেখুন।"
    override val voiceEffectNormal = "সাধারণ"
    override val voiceEffectRobot = "রোবট"
    override val voiceEffectChipmunk = "চিপমাঙ্ক"
    override val voiceEffectDeep = "গম্ভীর"
    override val voiceEffectEcho = "ইকো"
    override val voicePreviewPlay = "শুনে দেখুন"
    override val voicePreviewStop = "থামান"
    override val voiceProcessingLabel = "অডিও তৈরি হচ্ছে..."

    override val homeWidgetTitle = "হোম-স্ক্রিন উইজেট"
    override val homeWidgetDesc = "অ্যাপ না খুলেই ফোনের হোম স্ক্রিনে পরবর্তী নামাজ/ইফতার ও আনরিড মেসেজ দেখুন।"
    override val homeWidgetPinBtn = "উইজেট যোগ করুন"
    override val homeWidgetPinnedNotice = "হোম স্ক্রিনে উইজেট বসানোর অনুমোদন দিন।"
    override val homeWidgetUnsupportedNotice = "ফোনের হোম স্ক্রিনে লং-প্রেস করে Widgets থেকে FaizoWorld যোগ করুন।"

    override val chatWrappedMenu = "চ্যাট র‍্যাপড ও PDF"
    override val chatWrappedTitle = "চ্যাট র‍্যাপড"
    override val chatWrappedTotalMsgs = "মোট মেসেজ"
    override val chatWrappedMediaMsgs = "মিডিয়া"
    override val chatWrappedVoiceMsgs = "ভয়েস"
    override val chatWrappedTopEmojis = "সেরা রিঅ্যাকশন"
    override val chatWrappedPeakHour = "সবচেয়ে অ্যাক্টিভ"
    override val chatWrappedSincePrefix = "কথোপকথন শুরু:"
    override val chatWrappedShareBtn = "সারাংশ শেয়ার"
    override val chatWrappedExportPdfBtn = "PDF ব্যাকআপ"
    override val chatWrappedExportTxtBtn = ".TXT এক্সপোর্ট"
    override val chatWrappedSavedNotice = "ব্যাকআপ Downloads/FaizoWorld-এ সেভ হয়েছে"

    override val shakeToHideTitle = "শেক-টু-হাইড প্রাইভেসি মোড"
    override val shakeToHideDesc = "ফোন একবার জোরে ঝাঁকালেই সাথে সাথে চ্যাট লুকিয়ে সাধারণ নোটস স্ক্রিন দেখাবে।"
    override val shakeToHideTestBtn = "প্রিভিউ দেখুন"
    override val panicDecoyTitle = "দ্রুত স্টাডি ও ইউনিট নোটস"
    override val panicDecoySubtitle = "অফলাইন ফর্মুলা ও রাফ নোটপ্যাড"
    override val panicDecoyHoldHint = "FaizoWorld-এ ফিরতে ওপরে ডানের লক আইকনে লং-প্রেস করুন"

    override val ludoTitle = "ক্লাসিক লুডো"
    override val ludoSubtitle = "১ বনাম ১ অথবা গ্রুপে ২ থেকে ৪ জন রিয়েল-টাইম খেলুন"
    override val ludo1v1Tag = "১ বনাম ১"
    override val ludoGroupTag = "গ্রুপ ৪ জন"
    override val ludoWaitingBadge = "অপেক্ষায়"
    override val ludoLiveBadge = "লাইভ"
    override val ludoFinishedBadge = "সমাপ্ত 🏆"
    override val ludoJoinPrefix = "যোগ দিন"
    override val ludoStartGame = "খেলা শুরু"
    override val ludoNeedTwoPlayers = "কমপক্ষে ২ জন দরকার"
    override val ludoPlayTurn = "আপনার দান 🎲"
    override val ludoOpenBoard = "বোর্ড খুলুন"
    override val ludoRematch = "আবার খেলুন"
    override val ludoRollDice = "ছক্কা চালুন 🎲"
    override val ludoPickTokenHint = "জ্বলজ্বলে গুটিতে ট্যাপ করুন"
    override val ludoWaitingOpponent = "অন্যের চালের অপেক্ষা..."
    override val ludoYourTurn = "আপনার চাল!"
    override val ludoChatTitle = "ম্যাচ চ্যাট"
    override val ludoChatPlaceholder = "ম্যাচ চলাকালীন মেসেজ লিখুন..."
    override val ludoPodiumTitle = "বিজয়ী তালিকা"
    override val ludoCapturesLabel = "ক্যাপচার"
    override val ludoSixesLabel = "ছক্কা"
}
