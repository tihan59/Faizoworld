package com.example

import android.content.pm.ServiceInfo
import android.os.Build
import com.example.data.firebase.FirestoreProvider
import com.example.data.firebase.PhoneAndLookupUtils
import com.example.data.firebase.ReleaseAppCheckStrategy
import com.example.data.firebase.ThemePreferencesRepository
import com.example.data.firebase.resolveAppCheckStrategy
import com.google.firebase.firestore.PersistentCacheSettings
import com.example.data.media.ChatFileMetadataReader
import com.example.data.media.FaizoCallForegroundService
import com.example.data.media.VoiceEffect
import com.example.data.media.VoiceEffectsProcessor
import com.example.data.media.WebRtcMeshCallClient
import com.example.data.nearby.MeshPacketDeduplicator
import com.example.data.nearby.MeshPacketType
import com.example.data.nearby.MorseCodeCodec
import com.example.data.nearby.MorsePulseKind
import com.example.data.nearby.NearbyMeshPacket
import com.example.data.notifications.BatteryAndAutoStartHelper
import com.example.data.notifications.CallNotificationActionReceiver
import com.example.data.notifications.FaizoBackgroundAlertService
import com.example.data.notifications.OemBrandFamily
import com.example.data.notifications.ScheduledMessageItem
import com.example.data.notifications.ScheduledMessagesSerializer
import com.example.data.notifications.ScheduledSendClaimTracker
import com.example.data.qr.QrConnectUtils
import com.example.data.qr.QrFriendPayload
import com.example.data.model.AppLanguage
import com.example.data.model.AudioRouteOption
import com.example.data.model.CallHistoryItem
import com.example.data.model.ChatFilter
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMood
import com.example.data.model.ContactEntry
import com.example.data.model.Conversation
import com.example.data.model.MAX_GROUP_MESH_PARTICIPANTS
import com.example.data.model.MessageType
import com.example.data.model.PendingMediaUpload
import com.example.data.model.ReportReason
import com.example.data.model.SavedNote
import com.example.data.model.ThemeMode
import com.example.data.model.UserPresence
import com.example.data.model.UserProfile
import com.example.data.model.VoiceCallSession
import com.example.data.repository.AiChatHelperRepository
import com.example.data.repository.FaizoRepository
import com.example.data.media.WebRtcVoiceCallClient
import com.example.data.notifications.FaizoNotificationHelper
import com.example.data.weather.OpenMeteoWeatherClient
import com.example.data.weather.PrayerTimesCalculator
import com.example.data.weather.PrayerWaqt
import com.example.data.weather.SolarCalculator
import com.example.security.ShakeDetectorMath
import com.example.security.ShakeDetectorState
import com.example.ui.components.ChatAnalyticsCalculator
import com.example.ui.components.ChatBackupExporter
import com.example.ui.components.ConnectFourLogic
import com.example.ui.components.LudoColor
import com.example.ui.components.LudoGameEngine
import com.example.ui.components.LudoGameState
import com.example.ui.components.LudoMode
import com.example.ui.components.LudoPhase
import com.example.ui.components.LudoPlayerSlot
import com.example.ui.components.LudoTurnPhase
import com.example.ui.components.OfflineCompassMath
import com.example.ui.components.PRIVACY_CONTACT_EMAIL
import com.example.ui.components.RpsGameLogic
import com.example.ui.components.TicTacToeLogic
import com.example.ui.components.TriviaQuizBank
import com.example.ui.components.computeCountdownBreakdown
import com.example.ui.components.extractLinkRanges
import com.example.ui.components.isMissedOrDeclinedCallLog
import com.example.widget.FaizoHomeWidgetStore
import com.example.ui.components.isPdfDocument
import com.example.ui.components.isVideoCallLog
import com.example.ui.components.localizedCallLogDisplay
import com.example.ui.screens.SPLASH_CAPTION_TEXT
import com.example.ui.screens.SPLASH_DURATION_MS
import com.example.ui.screens.defaultSpeakerForCall
import com.example.ui.screens.isParticipatingInCall
import com.example.ui.screens.shouldAutoAcceptCall
import com.example.ui.screens.shouldKeepOrOpenCallModal
import com.example.ui.shouldManuallyPlayInAppTone
import com.example.ui.shouldNotifyInAppMessage
import com.example.ui.shouldPlayInAppMessageSound
import com.example.ui.shouldPostSilentOsNotification
import com.example.ui.theme.resolveDarkTheme
import com.example.ui.viewmodel.AuthProfileViewModel
import com.example.ui.viewmodel.ChatDetailViewModel
import com.example.ui.viewmodel.ChatsViewModel
import com.example.ui.viewmodel.DiscoveryViewModel
import com.example.ui.viewmodel.LoginViewModel
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.webrtc.CameraEnumerationAndroid
import java.util.Date

class ExampleUnitTest {
    @Test
    fun normalizeBdPhone_acceptsStandardFormats() {
        assertEquals("+8801712345678", PhoneAndLookupUtils.normalizeBdPhone("01712345678"))
        assertEquals("+8801712345678", PhoneAndLookupUtils.normalizeBdPhone("+880 1712-345678"))
        assertEquals("+8801812345678", PhoneAndLookupUtils.normalizeBdPhone("8801812345678"))
        assertEquals("+8801912345678", PhoneAndLookupUtils.normalizeBdPhone("1912345678"))
    }

    @Test
    fun normalizeBdPhone_rejectsInvalidFormats() {
        assertNull(PhoneAndLookupUtils.normalizeBdPhone("01212345678")) // 012 invalid BD operator
        assertNull(PhoneAndLookupUtils.normalizeBdPhone("+14155550123")) // non-BD
        assertNull(PhoneAndLookupUtils.normalizeBdPhone("0171234")) // too short
    }

    @Test
    fun directConversationId_isOrderIndependent() {
        val a = PhoneAndLookupUtils.directConversationId("user_b", "user_a")
        val b = PhoneAndLookupUtils.directConversationId("user_a", "user_b")
        assertEquals(a, b)
        assertEquals("direct_user_a_user_b", a)
    }

    @Test
    fun lookupDocIds_supportBothGmailAndSavedPhone() {
        val first = PhoneAndLookupUtils.emailLookupDocId("Alice@Gmail.com ")
        val second = PhoneAndLookupUtils.emailLookupDocId("alice@gmail.com")
        assertEquals(first, second)
        assertNotEquals("alice@gmail.com", first)
        assertTrue(first.matches(Regex("^email_[a-f0-9]{64}$")))

        val phoneDoc = PhoneAndLookupUtils.phoneLookupDocId("+8801712345678")
        assertEquals("phone_8801712345678", phoneDoc)
    }

    @Test
    fun chatMoodAndMessageType_resolveSafely() {
        assertEquals(ChatMood.DHAKA_SUNSET, ChatMood.fromKey("dhaka_sunset"))
        assertEquals(ChatMood.INDIGO_SKY, ChatMood.fromKey("unknown_key"))
        assertEquals(MessageType.VOICE, MessageType.fromRaw("voice"))
        assertEquals(MessageType.TEXT, MessageType.fromRaw(null))
    }

    @Test
    fun temporaryNote_calculatesRemainingAndExpiration() {
        val createdAtMillis = 1_700_000_000_000L
        val msg = ChatMessage(
            id = "m1",
            messageType = MessageType.TEMP_NOTE.raw,
            ttlSeconds = 60L,
            createdAt = Timestamp(Date(createdAtMillis)),
        )
        assertTrue(msg.isTemporaryNote())
        assertEquals(20L, msg.remainingSeconds(createdAtMillis + 40_000L))
        assertFalse(msg.isExpired(createdAtMillis + 40_000L))
        assertTrue(msg.isExpired(createdAtMillis + 65_000L))
    }

    @Test
    fun conversationSearchMetadata_matchesParticipantNameAndContent() {
        val conv = Conversation(
            id = "group_dhaka",
            type = "group",
            title = "Weekend Adda",
            memberUids = listOf("u1", "u2", "u3"),
            memberNames = mapOf(
                "u1" to "Tihan Ahmed",
                "u2" to "Nusrat Jahan",
                "u3" to "Rafiq Islam",
            ),
            lastMessageText = "Meet at Dhanmondi at 6 PM",
            anchorText = "Bring cricket bat",
        )

        val byParticipant = FaizoRepository.matchConversationMetadata(conv, "u1", "nusrat")
        assertEquals("Nusrat Jahan", byParticipant?.matchedParticipantName)

        val byMessage = FaizoRepository.matchConversationMetadata(conv, "u1", "dhanmondi")
        assertEquals("Meet at Dhanmondi at 6 PM", byMessage?.matchedMessageSnippet)

        val byAnchor = FaizoRepository.matchConversationMetadata(conv, "u1", "cricket")
        assertEquals("Pinned: Bring cricket bat", byAnchor?.matchedMessageSnippet)

        assertNull(FaizoRepository.matchConversationMetadata(conv, "u1", "sylhet"))
    }

    @Test
    fun userPresence_evaluatesOnlineStalenessAndLastSeen() {
        val now = 1_700_000_200_000L
        val freshOnline = UserPresence(
            uid = "u2",
            online = true,
            lastActiveAt = Timestamp(Date(now - 30_000L)),
        )
        assertTrue(freshOnline.isEffectivelyOnline(now))
        assertEquals("Online", freshOnline.statusLabel(nowMillis = now))
        assertEquals("সক্রিয়", freshOnline.statusLabel(isBangla = true, nowMillis = now))

        val staleOnline = UserPresence(
            uid = "u2",
            online = true,
            lastActiveAt = Timestamp(Date(now - 180_000L)),
        )
        assertFalse(staleOnline.isEffectivelyOnline(now))
        assertEquals("Last seen 3m ago", staleOnline.statusLabel(nowMillis = now))
        assertEquals("3মি আগে দেখা গেছে", staleOnline.statusLabel(isBangla = true, nowMillis = now))

        val explicitOffline = UserPresence(
            uid = "u2",
            online = false,
            lastActiveAt = Timestamp(Date(now - 20_000L)),
        )
        assertFalse(explicitOffline.isEffectivelyOnline(now))
        assertEquals("Last seen just now", explicitOffline.statusLabel(nowMillis = now))
        assertEquals("এইমাত্র দেখা গেছে", explicitOffline.statusLabel(isBangla = true, nowMillis = now))

        val direct = Conversation(
            id = "direct_u1_u2",
            type = "direct",
            memberUids = listOf("u1", "u2"),
        )
        assertEquals("u2", direct.directPartnerUid("u1"))
    }

    @Test
    fun conversationTypingStatus_handlesDirectGroupAndExpiry() {
        val now = 1_700_000_500_000L

        val directWithSelfOnly = Conversation(
            id = "direct_u1_u2",
            type = "direct",
            memberUids = listOf("u1", "u2"),
            typingUpdatedAt = mapOf("u1" to Timestamp(Date(now - 1_000L))),
        )
        assertNull(directWithSelfOnly.typingStatusLabel("u1", nowMillis = now))

        val directWithPeer = directWithSelfOnly.copy(
            typingUpdatedAt = mapOf("u2" to Timestamp(Date(now - 2_000L)))
        )
        assertEquals("typing...", directWithPeer.typingStatusLabel("u1", nowMillis = now))
        assertEquals("টাইপ করছেন...", directWithPeer.typingStatusLabel("u1", isBangla = true, nowMillis = now))
        assertNull(directWithPeer.typingStatusLabel("u1", nowMillis = now + 10_000L))

        val groupOneTyping = Conversation(
            id = "group_1",
            type = "group",
            title = "Team",
            memberUids = listOf("u1", "u2", "u3", "u4"),
            memberNames = mapOf("u1" to "Tihan", "u2" to "Nusrat Jahan", "u3" to "Rafiq", "u4" to "Mitu"),
            typingUpdatedAt = mapOf("u2" to Timestamp(Date(now - 1_500L))),
        )
        assertEquals("Nusrat is typing...", groupOneTyping.typingStatusLabel("u1", nowMillis = now))
        assertEquals("Nusrat টাইপ করছেন...", groupOneTyping.typingStatusLabel("u1", isBangla = true, nowMillis = now))

        val groupTwoTyping = groupOneTyping.copy(
            typingUpdatedAt = mapOf(
                "u2" to Timestamp(Date(now - 1_500L)),
                "u3" to Timestamp(Date(now - 2_000L)),
            )
        )
        assertEquals("Nusrat and Rafiq are typing...", groupTwoTyping.typingStatusLabel("u1", nowMillis = now))

        val groupThreeTyping = groupOneTyping.copy(
            typingUpdatedAt = mapOf(
                "u2" to Timestamp(Date(now - 1_500L)),
                "u3" to Timestamp(Date(now - 2_000L)),
                "u4" to Timestamp(Date(now - 2_500L)),
            )
        )
        assertEquals("Nusrat and 2 others are typing...", groupThreeTyping.typingStatusLabel("u1", nowMillis = now))
    }

    @Test
    fun matchesSearchKeywords_supportsExactAndMultiTokenQueries() {
        assertTrue(FaizoRepository.matchesSearchKeywords("Meet at Dhanmondi Lake around 6 PM", "dhanmondi"))
        assertTrue(FaizoRepository.matchesSearchKeywords("Meet at Dhanmondi Lake around 6 PM", "dhanmondi 6"))
        assertFalse(FaizoRepository.matchesSearchKeywords("Meet at Dhanmondi Lake around 6 PM", "dhanmondi sylhet"))
        assertFalse(FaizoRepository.matchesSearchKeywords("", "dhanmondi"))
    }

    @Test
    fun resolveDarkTheme_respectsManualAndSystemModes() {
        assertFalse(resolveDarkTheme(ThemeMode.SYSTEM, systemIsDark = false))
        assertTrue(resolveDarkTheme(ThemeMode.SYSTEM, systemIsDark = true))
        assertFalse(resolveDarkTheme(ThemeMode.LIGHT, systemIsDark = true))
        assertTrue(resolveDarkTheme(ThemeMode.DARK, systemIsDark = false))
    }

    @Test
    fun latestIncomingMessageForSmartReply_triggersOnlyForIncomingNonCallMessages() {
        assertNull(AiChatHelperRepository.latestIncomingMessageForSmartReply(emptyList(), "u1"))

        val incoming = ChatMessage(id = "m1", senderId = "u2", senderName = "Nusrat", text = "Kothay acho?")
        assertEquals(
            "m1",
            AiChatHelperRepository.latestIncomingMessageForSmartReply(listOf(incoming), "u1")?.id,
        )

        val outgoing = ChatMessage(id = "m2", senderId = "u1", senderName = "Tihan", text = "Bashay achi")
        assertNull(
            AiChatHelperRepository.latestIncomingMessageForSmartReply(listOf(incoming, outgoing), "u1"),
        )

        val incomingCallLog = ChatMessage(
            id = "m3",
            senderId = "u2",
            senderName = "Nusrat",
            text = "Voice call",
            messageType = MessageType.CALL_LOG.raw,
        )
        assertNull(
            AiChatHelperRepository.latestIncomingMessageForSmartReply(listOf(incoming, incomingCallLog), "u1"),
        )
    }

    @Test
    fun onboardingState_prefillsGmailAndDefaultsBdPhoneWithoutOtp() {
        val gmailUserState = AuthProfileViewModel.createInitialOnboardingState(
            initialDisplayName = "Tihan",
            initialPhoneNumber = "",
            userEmail = " tihan@gmail.com ",
        )
        assertEquals("Tihan", gmailUserState.displayName)
        assertEquals("tihan@gmail.com", gmailUserState.emailInput)
        assertEquals("+880", gmailUserState.phoneInput)
        assertFalse(gmailUserState.isSubmitting)

        val existingPhoneState = AuthProfileViewModel.createInitialOnboardingState(
            initialDisplayName = "Nusrat",
            initialPhoneNumber = "01712345678",
            userEmail = "nusrat@gmail.com",
        )
        assertEquals("+8801712345678", existingPhoneState.phoneInput)
    }

    @Test
    fun loginViewModel_initializesCleanlyForGmailSignIn() {
        val vm = LoginViewModel()
        assertTrue(vm.uiState.value.isCheckingAutoSignIn)
        assertFalse(vm.uiState.value.isGoogleSigningIn)
        assertNull(vm.uiState.value.errorMessage)

        vm.resetSessionUi()
        assertFalse(vm.uiState.value.isCheckingAutoSignIn)
        assertFalse(vm.uiState.value.isGoogleSigningIn)
    }

    @Test
    fun filterSavedContacts_matchesNameAndSavedPhoneDigits() {
        val contacts = listOf(
            ContactEntry(contactUid = "u2", name = "Nusrat Jahan", phoneHint = "+880••••5678"),
            ContactEntry(contactUid = "u3", name = "Rafiq Islam", phoneHint = "+880••••9012"),
        )

        assertEquals(2, DiscoveryViewModel.filterSavedContacts(contacts, "").size)
        assertEquals(listOf("u2"), DiscoveryViewModel.filterSavedContacts(contacts, "nusrat").map { it.contactUid })
        assertEquals(listOf("u3"), DiscoveryViewModel.filterSavedContacts(contacts, "01812349012").map { it.contactUid })
        assertTrue(DiscoveryViewModel.filterSavedContacts(contacts, "unknown@gmail.com").isEmpty())
    }

    @Test
    fun conversationHasIncomingCallFor_filtersSelfConnectedAndStaleCalls() {
        val now = 1_700_000_900_000L
        val ringingFromPeer = Conversation(
            id = "direct_u1_u2",
            type = "direct",
            memberUids = listOf("u1", "u2"),
            activeCallId = "call_abc",
            activeCallCallerId = "u2",
            activeCallCallerName = "Nusrat",
            activeCallStatus = "ringing",
            activeCallUpdatedAt = Timestamp(Date(now - 5_000L)),
        )
        assertTrue(ringingFromPeer.hasIncomingCallFor("u1", nowMillis = now))
        assertFalse(ringingFromPeer.hasIncomingCallFor("u2", nowMillis = now))

        val connectedCall = ringingFromPeer.copy(activeCallStatus = "connected")
        assertFalse(connectedCall.hasIncomingCallFor("u1", nowMillis = now))

        val staleCall = ringingFromPeer.copy(activeCallUpdatedAt = Timestamp(Date(now - 120_000L)))
        assertFalse(staleCall.hasIncomingCallFor("u1", nowMillis = now))

        val clearedCall = ringingFromPeer.copy(activeCallId = null, activeCallStatus = null)
        assertFalse(clearedCall.hasIncomingCallFor("u1", nowMillis = now))
    }

    @Test
    fun appLanguage_resolvesEnglishAndBanglaEntries() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.valueOf("ENGLISH"))
        assertEquals(AppLanguage.BANGLA, AppLanguage.valueOf("BANGLA"))
        assertEquals(2, AppLanguage.entries.size)
    }

    @Test
    fun messageEditForwardAndSeen_helpersBehaveAccurately() {
        val t1 = Timestamp(Date(1_700_000_000_000L))
        val t2 = Timestamp(Date(1_700_000_050_000L))

        val editableMsg = ChatMessage(
            id = "m1",
            senderId = "u1",
            text = "Kemon acho?",
            messageType = MessageType.TEXT.raw,
            editedAt = t2,
            forwardedFromName = "Rafiq",
            createdAt = t1,
        )
        assertTrue(editableMsg.isEdited())
        assertTrue(editableMsg.isForwarded())
        assertTrue(editableMsg.canEdit("u1"))
        assertFalse(editableMsg.canEdit("u2"))

        val imageMsg = editableMsg.copy(messageType = MessageType.IMAGE.raw)
        assertFalse(imageMsg.canEdit("u1"))

        val convSeen = Conversation(
            id = "direct_u1_u2",
            type = "direct",
            memberUids = listOf("u1", "u2"),
            lastReadAt = mapOf("u2" to t2),
        )
        assertTrue(convSeen.isMessageSeenByOthers(editableMsg, "u1"))
        assertFalse(convSeen.isMessageSeenByOthers(editableMsg, "u2"))

        val convUnseen = convSeen.copy(
            lastReadAt = mapOf("u2" to Timestamp(Date(1_699_999_900_000L)))
        )
        assertFalse(convUnseen.isMessageSeenByOthers(editableMsg, "u1"))
    }

    @Test
    fun blockArchiveVideoAndPagination_helpersFilterAndSliceProperly() {
        val profile = UserProfile(uid = "u1", blockedUids = listOf("u_bad"))
        assertTrue(profile.hasBlocked("u_bad"))
        assertFalse(profile.hasBlocked("u2"))
        assertFalse(profile.hasBlocked(null))

        val activeDirect = Conversation(id = "c1", type = "direct", memberUids = listOf("u1", "u2"), unreadCounts = mapOf("u1" to 2L))
        val archivedGroup = Conversation(
            id = "c2",
            type = "group",
            memberUids = listOf("u1", "u2", "u3"),
            archivedBy = mapOf("u1" to true),
            activeCallType = "video",
        )
        assertTrue(archivedGroup.isArchivedBy("u1"))
        assertFalse(archivedGroup.isArchivedBy("u2"))
        assertTrue(archivedGroup.hasIncomingVideoCall())

        val all = listOf(activeDirect, archivedGroup)
        assertEquals(listOf("c1"), ChatsViewModel.applyTypeFilter(all, ChatFilter.ALL, "u1").map { it.id })
        assertEquals(listOf("c2"), ChatsViewModel.applyTypeFilter(all, ChatFilter.ARCHIVED, "u1").map { it.id })
        assertTrue(ChatsViewModel.applyTypeFilter(all, ChatFilter.GROUP, "u1").isEmpty())

        val messages = (1..120).map { ChatMessage(id = "m$it", text = "Message $it") }
        val page1 = ChatDetailViewModel.sliceMessagesPage(messages, 50)
        assertEquals(50, page1.size)
        assertEquals("m71", page1.first().id)
        assertEquals("m120", page1.last().id)

        val page2 = ChatDetailViewModel.sliceMessagesPage(messages, 100)
        assertEquals(100, page2.size)
        assertEquals("m21", page2.first().id)
    }

    @Test
    fun privacyClearChatVideoAndDelete_helpersWorkProperly() {
        val now = 1_700_001_000_000L

        val hiddenPresence = UserPresence(
            uid = "u2",
            online = true,
            showOnlineStatus = false,
            lastActiveAt = Timestamp(Date(now - 5_000L)),
        )
        assertFalse(hiddenPresence.isEffectivelyOnline(now))
        assertEquals("Last seen hidden", hiddenPresence.statusLabel(isBangla = false, nowMillis = now))
        assertEquals("সর্বশেষ দেখা গোপন", hiddenPresence.statusLabel(isBangla = true, nowMillis = now))

        val clearedTs = Timestamp(Date(now - 60_000L))
        val oldMsg = ChatMessage(id = "old", senderId = "u2", text = "Old", createdAt = Timestamp(Date(now - 120_000L)))
        val newMsg = ChatMessage(id = "new", senderId = "u2", text = "New", createdAt = Timestamp(Date(now - 10_000L)))

        val convClearedAfterLatest = Conversation(
            id = "c1",
            type = "direct",
            memberUids = listOf("u1", "u2"),
            lastMessageText = "Old",
            lastMessageAt = Timestamp(Date(now - 120_000L)),
            clearedAt = mapOf("u1" to clearedTs),
        )
        assertTrue(convClearedAfterLatest.isClearedLatestMessage("u1"))
        assertFalse(convClearedAfterLatest.isClearedLatestMessage("u2"))

        val visibleAfterClear = ChatDetailViewModel.filterVisibleAfterClear(
            messages = listOf(oldMsg, newMsg),
            clearedAtMillis = convClearedAfterLatest.clearedAtMillisFor("u1"),
        )
        assertEquals(listOf("new"), visibleAfterClear.map { it.id })

        assertEquals(MessageType.VIDEO, MessageType.fromRaw("video"))
        assertEquals(MessageType.FILE, MessageType.fromRaw("file"))

        val myMsg = ChatMessage(id = "m1", senderId = "u1", messageType = MessageType.IMAGE.raw)
        assertTrue(myMsg.canDelete("u1"))
        assertFalse(myMsg.canDelete("u2"))
        val callLog = ChatMessage(id = "c_log", senderId = "u1", messageType = MessageType.CALL_LOG.raw)
        assertFalse(callLog.canDelete("u1"))

        assertEquals("512 B", ChatFileMetadataReader.formatFileSize(512L))
        assertEquals("2.0 KB", ChatFileMetadataReader.formatFileSize(2048L))
        assertEquals("1.5 MB", ChatFileMetadataReader.formatFileSize(1_572_864L))
    }

    @Test
    fun muteLinksAndPdfHelpers_behaveAccurately() {
        val mutedConv = Conversation(
            id = "direct_u1_u2",
            type = "direct",
            memberUids = listOf("u1", "u2"),
            mutedBy = mapOf("u1" to true, "u2" to false),
        )
        assertTrue(mutedConv.isMutedBy("u1"))
        assertFalse(mutedConv.isMutedBy("u2"))
        assertFalse(mutedConv.isMutedBy("u3"))

        val links = extractLinkRanges("Check https://faizoworld.app/docs, or www.example.com.")
        assertEquals(2, links.size)
        assertEquals("https://faizoworld.app/docs", links[0].second)
        assertEquals("https://www.example.com", links[1].second)

        assertTrue(isPdfDocument("https://storage.googleapis.com/bucket/o/invoice.pdf?alt=media", null))
        assertTrue(isPdfDocument("https://storage.googleapis.com/bucket/o/blob?alt=media", "Report_2026.PDF"))
        assertFalse(isPdfDocument("https://storage.googleapis.com/bucket/o/notes.txt", "notes.txt"))
    }

    @Test
    fun meshCallBilingualCallLogsStarAndReport_helpersBehaveAccurately() {
        assertTrue(isMissedOrDeclinedCallLog("Missed voice call"))
        assertTrue(isMissedOrDeclinedCallLog("Declined video call"))
        assertTrue(isMissedOrDeclinedCallLog("মিসড ভয়েস কল"))
        assertTrue(isMissedOrDeclinedCallLog("বাতিল কল"))
        assertTrue(isMissedOrDeclinedCallLog("প্রত্যাখ্যাত ভিডিও কল"))
        assertFalse(isMissedOrDeclinedCallLog("Voice call (01:25)"))

        assertTrue(isVideoCallLog("Missed video call"))
        assertTrue(isVideoCallLog("মিসড ভিডিও কল"))
        assertFalse(isVideoCallLog("মিসড ভয়েস কল"))

        assertTrue(WebRtcMeshCallClient.shouldInitiateOffer("uid_a", "uid_b"))
        assertFalse(WebRtcMeshCallClient.shouldInitiateOffer("uid_b", "uid_a"))
        assertFalse(WebRtcMeshCallClient.shouldInitiateOffer("uid_a", "uid_a"))

        val eligiblePeers = WebRtcMeshCallClient.filterEligibleMeshPeers(
            joinedUids = listOf("u1", "u2", "u3", "u4", "u5", "u2"),
            localUid = "u1",
        )
        assertEquals(listOf("u2", "u3", "u4"), eligiblePeers)
        assertEquals(4, MAX_GROUP_MESH_PARTICIPANTS)

        val starredMsg = ChatMessage(
            id = "m_star",
            text = "Important address",
            starredBy = mapOf("u1" to true, "u2" to false),
        )
        assertTrue(starredMsg.isStarredBy("u1"))
        assertFalse(starredMsg.isStarredBy("u2"))
        assertFalse(starredMsg.isStarredBy("u3"))

        val groupCallThreeJoined = VoiceCallSession(
            id = "call_mesh",
            callerId = "u1",
            joinedUids = listOf("u1", "u2", "u3"),
        )
        assertTrue(groupCallThreeJoined.canJoinMoreParticipants("u4"))
        assertTrue(groupCallThreeJoined.canJoinMoreParticipants("u2"))

        val groupCallFull = groupCallThreeJoined.copy(joinedUids = listOf("u1", "u2", "u3", "u4"))
        assertFalse(groupCallFull.canJoinMoreParticipants("u5"))
        assertTrue(groupCallFull.canJoinMoreParticipants("u3"))

        assertEquals(4, AudioRouteOption.entries.size)
        assertEquals("harassment", ReportReason.HARASSMENT.raw)
    }

    @Test
    fun callHistoryFilterLocalizedCallLogsAndOfflineTextQueue_workAccurately() {
        val activeConv = Conversation(id = "c1", type = "direct", memberUids = listOf("u1", "u2"))
        val archivedConv = Conversation(
            id = "c2",
            type = "group",
            memberUids = listOf("u1", "u2", "u3"),
            archivedBy = mapOf("u1" to true),
        )
        assertEquals(
            listOf("c1"),
            ChatsViewModel.applyTypeFilter(listOf(activeConv, archivedConv), ChatFilter.CALLS, "u1").map { it.id },
        )

        val outgoingVideoCall = CallHistoryItem(
            callId = "call_1",
            conversationId = "c1",
            callerId = "u1",
            callType = "video",
            status = "ended",
            durationSec = 95L,
        )
        assertTrue(outgoingVideoCall.isOutgoing("u1"))
        assertFalse(outgoingVideoCall.isOutgoing("u2"))
        assertTrue(outgoingVideoCall.isVideoCall())

        assertEquals("মিসড ভয়েস কল", localizedCallLogDisplay("Missed voice call", isBangla = true))
        assertEquals("Missed voice call", localizedCallLogDisplay("মিসড ভয়েস কল", isBangla = false))
        assertEquals("প্রত্যাখ্যাত ভিডিও কল", localizedCallLogDisplay("Declined video call", isBangla = true))
        assertEquals("Declined video call", localizedCallLogDisplay("প্রত্যাখ্যাত ভিডিও কল", isBangla = false))
        assertEquals("গ্রুপ ভয়েস কল (01:25)", localizedCallLogDisplay("Group voice call (01:25)", isBangla = true))
        assertEquals("Group voice call (01:25)", localizedCallLogDisplay("গ্রুপ ভয়েস কল (01:25)", isBangla = false))

        val queuedText = PendingMediaUpload(
            localId = "off_1",
            messageType = MessageType.TEXT,
            displayName = "Offline hello",
            rawText = "Offline hello",
        )
        val queuedNote = PendingMediaUpload(
            localId = "off_2",
            messageType = MessageType.TEMP_NOTE,
            displayName = "Disappearing",
            rawText = "Disappearing",
            ttlSeconds = 60L,
        )
        val queuedPhoto = PendingMediaUpload(
            localId = "off_3",
            messageType = MessageType.IMAGE,
            displayName = "photo.jpg",
        )
        assertTrue(queuedText.isTextBased())
        assertTrue(queuedNote.isTextBased())
        assertFalse(queuedPhoto.isTextBased())
    }

    @Test
    fun callHistorySearch_matchesNamesTypesStatusesAndBanglaKeywords() {
        val calls = listOf(
            CallHistoryItem(
                callId = "call_1",
                conversationId = "c1",
                conversationTitle = "Nusrat Jahan",
                callerId = "u2",
                callerName = "Nusrat",
                callType = "video",
                status = "missed",
            ),
            CallHistoryItem(
                callId = "call_2",
                conversationId = "c2",
                conversationTitle = "Dhaka Adda",
                isGroup = true,
                callerId = "u1",
                callerName = "Tihan",
                callType = "audio",
                status = "ended",
                durationSec = 120L,
            ),
            CallHistoryItem(
                callId = "call_3",
                conversationId = "c3",
                conversationTitle = "Rafiq Islam",
                callerId = "u3",
                callerName = "Rafiq",
                callType = "audio",
                status = "declined",
            ),
        )

        assertEquals(3, ChatsViewModel.filterCallHistory(calls, "").size)
        assertEquals(listOf("call_1"), ChatsViewModel.filterCallHistory(calls, "Nusrat").map { it.callId })
        assertEquals(listOf("call_1"), ChatsViewModel.filterCallHistory(calls, "ভিডিও").map { it.callId })
        assertEquals(listOf("call_1"), ChatsViewModel.filterCallHistory(calls, "missed video").map { it.callId })
        assertEquals(listOf("call_2"), ChatsViewModel.filterCallHistory(calls, "গ্রুপ").map { it.callId })
        assertEquals(listOf("call_3"), ChatsViewModel.filterCallHistory(calls, "প্রত্যাখ্যাত").map { it.callId })
        assertTrue(ChatsViewModel.filterCallHistory(calls, "nonexistent").isEmpty())
    }

    @Test
    fun inAppMessageNotifications_suppressCallLogPreviewsAndResolveAppCheck() {
        val regularMsgConv = Conversation(
            id = "c1",
            type = "direct",
            memberUids = listOf("u1", "u2"),
            lastMessageText = "Assalamu Alaikum",
            lastMessageType = MessageType.TEXT.raw,
            lastMessageSenderId = "u2",
        )
        assertFalse(regularMsgConv.isCallLogPreview())
        assertTrue(
            shouldNotifyInAppMessage(
                conversation = regularMsgConv,
                currentUserId = "u1",
                isAppForeground = false,
                activeChatConversationId = null,
                isBlockedSender = false,
            )
        )

        val callLogByType = regularMsgConv.copy(
            lastMessageText = "Voice call (00:32)",
            lastMessageType = MessageType.CALL_LOG.raw,
        )
        assertTrue(callLogByType.isCallLogPreview())
        assertFalse(
            shouldNotifyInAppMessage(
                conversation = callLogByType,
                currentUserId = "u1",
                isAppForeground = false,
                activeChatConversationId = null,
                isBlockedSender = false,
            )
        )

        val legacyCallLogByPrefix = regularMsgConv.copy(
            lastMessageText = "📞 Missed voice call",
            lastMessageType = null,
        )
        assertTrue(legacyCallLogByPrefix.isCallLogPreview())
        assertFalse(
            shouldNotifyInAppMessage(
                conversation = legacyCallLogByPrefix,
                currentUserId = "u1",
                isAppForeground = false,
                activeChatConversationId = null,
                isBlockedSender = false,
            )
        )

        assertEquals(ReleaseAppCheckStrategy.DEBUG_PROVIDER, resolveAppCheckStrategy(isDebugBuild = true))
        assertEquals(
            ReleaseAppCheckStrategy.PLAY_INTEGRITY_WITH_RECAPTCHA_FALLBACK,
            resolveAppCheckStrategy(isDebugBuild = false),
        )
        assertTrue(SPLASH_DURATION_MS in 4000L..4500L)
        assertEquals("Faizoworld Powered by ZenthioniX", SPLASH_CAPTION_TEXT)
    }

    @Test
    fun shouldKeepOrOpenCallModal_handlesStartingRingingMinimizedConnectedAndEnded() {
        assertTrue(
            shouldKeepOrOpenCallModal(
                call = null,
                currentUserId = "u1",
                isStartingCall = true,
                currentlyShowing = true,
                minimizedCallId = null,
            )
        )
        assertFalse(
            shouldKeepOrOpenCallModal(
                call = null,
                currentUserId = "u1",
                isStartingCall = false,
                currentlyShowing = true,
                minimizedCallId = null,
            )
        )

        val callerRinging = VoiceCallSession(
            id = "call_1",
            callerId = "u1",
            status = "ringing",
        )
        assertTrue(
            shouldKeepOrOpenCallModal(
                call = callerRinging,
                currentUserId = "u1",
                isStartingCall = false,
                currentlyShowing = false,
                minimizedCallId = null,
            )
        )
        assertFalse(
            shouldKeepOrOpenCallModal(
                call = callerRinging,
                currentUserId = "u1",
                isStartingCall = false,
                currentlyShowing = true,
                minimizedCallId = "call_1",
            )
        )

        val incomingRinging = VoiceCallSession(
            id = "call_2",
            callerId = "u2",
            status = "ringing",
        )
        assertFalse(
            shouldKeepOrOpenCallModal(
                call = incomingRinging,
                currentUserId = "u1",
                isStartingCall = false,
                currentlyShowing = false,
                minimizedCallId = null,
            )
        )

        val incomingConnected = incomingRinging.copy(status = "connected")
        assertTrue(
            shouldKeepOrOpenCallModal(
                call = incomingConnected,
                currentUserId = "u1",
                isStartingCall = false,
                currentlyShowing = false,
                minimizedCallId = null,
            )
        )
    }

    @Test
    fun shouldPlayInAppMessageSound_playsInForegroundUnlessQuietMutedBlockedSelfOrCallLog() {
        val conv = Conversation(
            id = "direct_u1_u2",
            type = "direct",
            memberUids = listOf("u1", "u2"),
            lastMessageSenderId = "u2",
            lastMessageText = "Assalamu Alaikum",
            lastMessageType = MessageType.TEXT.raw,
        )
        assertTrue(
            shouldPlayInAppMessageSound(
                conversation = conv,
                currentUserId = "u1",
                quietFocusEnabled = false,
                isBlockedSender = false,
            )
        )
        assertFalse(
            shouldPlayInAppMessageSound(
                conversation = conv,
                currentUserId = "u1",
                quietFocusEnabled = true,
                isBlockedSender = false,
            )
        )
        assertFalse(
            shouldPlayInAppMessageSound(
                conversation = conv.copy(mutedBy = mapOf("u1" to true)),
                currentUserId = "u1",
                quietFocusEnabled = false,
                isBlockedSender = false,
            )
        )
        assertFalse(
            shouldPlayInAppMessageSound(
                conversation = conv,
                currentUserId = "u1",
                quietFocusEnabled = false,
                isBlockedSender = true,
            )
        )
        assertFalse(
            shouldPlayInAppMessageSound(
                conversation = conv.copy(lastMessageSenderId = "u1"),
                currentUserId = "u1",
                quietFocusEnabled = false,
                isBlockedSender = false,
            )
        )
        assertFalse(
            shouldPlayInAppMessageSound(
                conversation = conv.copy(lastMessageType = MessageType.CALL_LOG.raw),
                currentUserId = "u1",
                quietFocusEnabled = false,
                isBlockedSender = false,
            )
        )
    }

    @Test
    fun privacyEmail_notificationChannels_andCallDefaults_matchExpectedConfig() {
        assertEquals("zenthionixhelp@gmail.com", PRIVACY_CONTACT_EMAIL)
        assertEquals("faizo_messages_v4", FaizoNotificationHelper.CHANNEL_MESSAGES)
        assertEquals("faizo_calls_v2", FaizoNotificationHelper.CHANNEL_CALLS)
        assertNotEquals(
            FaizoNotificationHelper.CHANNEL_CALLS,
            FaizoNotificationHelper.CHANNEL_CALL_ONGOING,
        )
        assertTrue(defaultSpeakerForCall(isVideo = true))
        assertFalse(defaultSpeakerForCall(isVideo = false))
    }

    @Test
    fun webRtcHelpers_parseIceUrlsAndSelectPreferredCaptureFormat() {
        val parsed = WebRtcVoiceCallClient.parseIceUrls("turn:a.example:3478, turns:b.example:5349 ; turn:a.example:3478 ; ")
        assertEquals(listOf("turn:a.example:3478", "turns:b.example:5349"), parsed)

        assertEquals(
            Triple(640, 480, 24),
            WebRtcVoiceCallClient.selectPreferredCaptureFormat(emptyList()),
        )

        val formats = listOf(
            CameraEnumerationAndroid.CaptureFormat(1920, 1080, 15000, 30000),
            CameraEnumerationAndroid.CaptureFormat(640, 480, 15000, 30000),
            CameraEnumerationAndroid.CaptureFormat(320, 240, 15, 20),
        )
        assertEquals(
            Triple(640, 480, 24),
            WebRtcVoiceCallClient.selectPreferredCaptureFormat(formats),
        )

        val cappedFpsFormats = listOf(
            CameraEnumerationAndroid.CaptureFormat(640, 480, 10, 18),
        )
        assertEquals(
            Triple(640, 480, 18),
            WebRtcVoiceCallClient.selectPreferredCaptureFormat(cappedFpsFormats),
        )
    }

    @Test
    fun callForegroundServiceType_handlesSdkLevelsAndCameraPermissionsSafely() {
        assertEquals(
            0,
            FaizoCallForegroundService.resolveForegroundServiceType(
                sdkInt = Build.VERSION_CODES.Q,
                isVideo = true,
                hasCameraPermission = true,
            ),
        )
        assertEquals(
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            FaizoCallForegroundService.resolveForegroundServiceType(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                isVideo = false,
                hasCameraPermission = true,
            ),
        )
        assertEquals(
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA,
            FaizoCallForegroundService.resolveForegroundServiceType(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                isVideo = true,
                hasCameraPermission = true,
            ),
        )
        assertEquals(
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            FaizoCallForegroundService.resolveForegroundServiceType(
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                isVideo = true,
                hasCameraPermission = false,
            ),
        )
        assertEquals("com.example.action.OPEN_CALL", CallNotificationActionReceiver.ACTION_OPEN_CALL)
    }

    @Test
    fun nearbyMeshPacket_roundTripRelayHopsGpsAndDeduplicationWorkAccurately() {
        val original = NearbyMeshPacket(
            packetId = "pkt_1234567890",
            type = MeshPacketType.SOS,
            senderUid = "uid_tihan",
            senderName = "Tihan | Ahmed",
            text = "জরুরি সাহায্য দরকার — গেট ২",
            batteryPercent = 42,
            latitude = 23.810331,
            longitude = 90.412518,
            timestampMs = 1_700_002_000_000L,
            hopCount = 0,
            maxHops = 2,
        )
        val decoded = NearbyMeshPacket.decode(original.encode())
        assertEquals(original.packetId, decoded?.packetId)
        assertEquals(MeshPacketType.SOS, decoded?.type)
        assertEquals(42, decoded?.batteryPercent)
        assertEquals(23.810331, decoded?.latitude ?: 0.0, 0.00001)
        assertEquals(90.412518, decoded?.longitude ?: 0.0, 0.00001)
        assertTrue(decoded?.hasLocation() == true)
        assertTrue(decoded?.canRelay() == true)

        assertEquals("23.81033, 90.41252", NearbyMeshPacket.formatCoordinates(23.810331, 90.412518))
        val geoUri = NearbyMeshPacket.buildGeoUri(23.810331, 90.412518, "Tihan SOS")
        assertTrue(geoUri.startsWith("geo:23.810331,90.412518?q=23.810331,90.412518("))
        assertEquals(
            "https://maps.google.com/?q=23.810331,90.412518",
            NearbyMeshPacket.buildGoogleMapsUrl(23.810331, 90.412518),
        )

        // Reject out-of-range coordinates gracefully
        assertFalse(NearbyMeshPacket.isValidCoordinates(95.0, 90.0))
        assertFalse(NearbyMeshPacket.isValidCoordinates(23.8, 190.0))
        assertFalse(NearbyMeshPacket.isValidCoordinates(Double.NaN, 90.0))

        // Backward compatibility with legacy FW1 packet (10 fields)
        val legacyFw1 = "FW1|CHAT|pkt_old|0|5|1700002000000|80|uid_a|Nusrat|Hello+Mesh".toByteArray()
        val decodedLegacy = NearbyMeshPacket.decode(legacyFw1)
        assertEquals("pkt_old", decodedLegacy?.packetId)
        assertEquals("Hello Mesh", decodedLegacy?.text)
        assertNull(decodedLegacy?.latitude)
        assertFalse(decodedLegacy?.hasLocation() == true)

        val hop1 = decoded?.nextHopPacket()
        assertEquals(1, hop1?.hopCount)
        val hop2 = hop1?.nextHopPacket()
        assertEquals(2, hop2?.hopCount)
        assertFalse(hop2?.canRelay() == true)
        assertNull(hop2?.nextHopPacket())

        assertNull(NearbyMeshPacket.decode("INVALID|DATA".toByteArray()))
        assertNull(NearbyMeshPacket.decode(ByteArray(0)))

        val dedup = MeshPacketDeduplicator(maxEntries = 3)
        assertTrue(dedup.markIfNew("p1"))
        assertFalse(dedup.markIfNew("p1"))
        assertTrue(dedup.markIfNew("p2"))
        assertTrue(dedup.markIfNew("p3"))
        assertTrue(dedup.markIfNew("p4")) // evicts p1
        assertTrue(dedup.markIfNew("p1"))
    }

    @Test
    fun qrConnectUtils_buildsAndParsesValidUrisAndRejectsInvalidOnes() {
        val userWithPhone = UserProfile(
            uid = "user_alpha_1",
            name = "তিহান আহমেদ",
            phoneNumber = "01712345678",
            email = "tihan@gmail.com",
        )
        val lookupId = QrConnectUtils.preferredLookupIdForUser(userWithPhone)
        assertEquals("phone_8801712345678", lookupId)

        val payload = QrConnectUtils.buildUserQrPayload(userWithPhone)!!
        val uri = QrConnectUtils.buildConnectUri(payload)
        assertTrue(uri.startsWith("faizoworld://connect?"))

        val parsed = QrConnectUtils.parseConnectUri(uri)
        assertEquals(payload, parsed)

        val emailFallbackUser = UserProfile(
            uid = "user_beta_2",
            name = "Nusrat",
            phoneNumber = "",
            email = "nusrat@gmail.com",
        )
        val emailLookupId = QrConnectUtils.preferredLookupIdForUser(emailFallbackUser)
        assertTrue(emailLookupId?.startsWith("email_") == true)

        assertNull(QrConnectUtils.parseConnectUri("https://example.com/connect?uid=123"))
        assertNull(QrConnectUtils.parseConnectUri("faizoworld://connect?uid=bad!id&lid=phone_88017"))
        assertNull(QrConnectUtils.parseConnectUri(""))
    }

    @Test
    fun pollChatMessage_calculatesCountsSelectionAndEditability() {
        val poll = ChatMessage(
            id = "poll_1",
            senderId = "u1",
            text = "কোথায় আড্ডা দেবো?",
            messageType = MessageType.POLL.raw,
            pollOptions = listOf("টিএসসি", "ধানমন্ডি লেক", "হাতিরঝিল"),
            pollVotes = mapOf("u1" to 1L, "u2" to 1L, "u3" to 0L),
        )
        assertTrue(poll.isPoll())
        assertFalse(poll.canEdit("u1"))
        assertEquals(3, poll.totalPollVotes())
        assertEquals(1, poll.optionVoteCount(0))
        assertEquals(2, poll.optionVoteCount(1))
        assertEquals(0, poll.optionVoteCount(2))
        assertEquals(1, poll.selectedPollOption("u1"))
        assertEquals(0, poll.selectedPollOption("u3"))
        assertNull(poll.selectedPollOption("u_other"))
    }

    @Test
    fun morseCodeCodec_encodesAndBuildsPulseTimelineAccurately() {
        assertEquals("... --- ...", MorseCodeCodec.encodeTextToMorse("sos"))
        assertEquals(".... . .-.. .--. / --- -.- -.-.--", MorseCodeCodec.encodeTextToMorse("  help   ok! "))
        assertEquals(".... . .-.. .--. / --- -.-", MorseCodeCodec.encodeTextToMorse("  help   ok "))
        assertEquals("", MorseCodeCodec.encodeTextToMorse("   "))

        val sosTimeline = MorseCodeCodec.buildTimeline("SOS")
        val signals = sosTimeline.filter { it.kind == MorsePulseKind.SIGNAL }
        assertEquals(9, signals.size)
        assertEquals(listOf(1, 1, 1, 3, 3, 3, 1, 1, 1), signals.map { it.units })
        assertEquals(2, sosTimeline.count { it.kind == MorsePulseKind.LETTER_GAP && it.units == 3 })

        val twoWords = MorseCodeCodec.buildTimeline("E T")
        assertTrue(twoWords.any { it.kind == MorsePulseKind.WORD_GAP && it.units == 7 })
        assertEquals(120L, MorseCodeCodec.unitMillisForWpm(10))
        assertEquals(60L, MorseCodeCodec.unitMillisForWpm(20))
    }

    @Test
    fun ticTacToeLogic_enforcesTurnsClaimsOAndDetectsWinsAndDraws() {
        assertEquals("_________", TicTacToeLogic.EMPTY_BOARD)

        // X (creator) goes first; cannot tap if it's O's turn
        assertTrue(
            TicTacToeLogic.canUserTapCell(
                board = TicTacToeLogic.EMPTY_BOARD,
                cellIndex = 0,
                gameTurn = "X",
                gameXUid = "uid_x",
                gameOUid = "",
                currentUid = "uid_x",
            ),
        )
        assertFalse(
            TicTacToeLogic.canUserTapCell(
                board = TicTacToeLogic.EMPTY_BOARD,
                cellIndex = 0,
                gameTurn = "X",
                gameXUid = "uid_x",
                gameOUid = "",
                currentUid = "uid_o",
            ),
        )

        // X plays cell 0 -> now O's turn, uid_o claims O seat
        val move1 = TicTacToeLogic.applyMove(
            board = TicTacToeLogic.EMPTY_BOARD,
            cellIndex = 0,
            currentTurn = "X",
            currentUid = "uid_x",
            gameXUid = "uid_x",
            gameOUid = "",
        )!!
        assertEquals("X________", move1.board)
        assertEquals("O", move1.nextTurn)
        assertEquals("", move1.winner)

        val move2 = TicTacToeLogic.applyMove(
            board = move1.board,
            cellIndex = 4,
            currentTurn = move1.nextTurn,
            currentUid = "uid_o",
            gameXUid = "uid_x",
            gameOUid = move1.gameOUid,
        )!!
        assertEquals("X___O____", move2.board)
        assertEquals("uid_o", move2.gameOUid)
        assertEquals("X", move2.nextTurn)

        // Diagonal X win
        val xWin = TicTacToeLogic.applyMove(
            board = "XOO_X____",
            cellIndex = 8,
            currentTurn = "X",
            currentUid = "uid_x",
            gameXUid = "uid_x",
            gameOUid = "uid_o",
        )!!
        assertEquals("X", xWin.winner)
        assertEquals("DONE", xWin.nextTurn)
        assertEquals(listOf(0, 4, 8), TicTacToeLogic.detectWinner(xWin.board).second)

        // Draw detection and post-DONE lock
        val (drawWinner, drawCells) = TicTacToeLogic.detectWinner("XOXOOXXXO")
        assertEquals("DRAW", drawWinner)
        assertNull(drawCells)
        assertFalse(
            TicTacToeLogic.canUserTapCell(
                board = "XOO_X___X",
                cellIndex = 3,
                gameTurn = "DONE",
                gameXUid = "uid_x",
                gameOUid = "uid_o",
                currentUid = "uid_o",
            ),
        )
    }

    @Test
    fun offlineCompassMath_calculatesDistanceBearingAndLocalizedLabels() {
        val bearingNorth = OfflineCompassMath.bearingDegreesBetween(23.8000, 90.4000, 23.8100, 90.4000)
        assertEquals(0.0, bearingNorth, 0.5)
        assertEquals("N", OfflineCompassMath.cardinalDirectionLabel(bearingNorth, isBangla = false))
        assertEquals("উত্তর", OfflineCompassMath.cardinalDirectionLabel(bearingNorth, isBangla = true))

        val bearingEast = OfflineCompassMath.bearingDegreesBetween(0.0, 90.0, 0.0, 90.01)
        assertEquals(90.0, bearingEast, 0.5)
        assertEquals("E", OfflineCompassMath.cardinalDirectionLabel(bearingEast, isBangla = false))

        assertEquals(270.0, OfflineCompassMath.relativeTargetAngle(0.0, 90.0), 0.01)

        val dist = OfflineCompassMath.distanceMetersBetween(23.8000, 90.4000, 23.8090, 90.4000)
        assertEquals(1000.0, dist, 20.0)
        assertEquals("450 m", OfflineCompassMath.formatDistance(450.2, isBangla = false))
        assertEquals("450 মি.", OfflineCompassMath.formatDistance(450.2, isBangla = true))
        assertEquals("1.50 km", OfflineCompassMath.formatDistance(1500.0, isBangla = false))
    }

    @Test
    fun gameMessageSavedNoteAndScheduledFilter_behaveAsExpected() {
        assertEquals(MessageType.GAME, MessageType.fromRaw("game"))
        val gameMsg = ChatMessage(
            id = "g1",
            senderId = "uid_x",
            messageType = MessageType.GAME.raw,
            gameBoard = TicTacToeLogic.EMPTY_BOARD,
            gameXUid = "uid_x",
            gameTurn = "X",
        )
        assertTrue(gameMsg.isTicTacToeGame())
        assertFalse(gameMsg.canEdit("uid_x"))
        assertTrue(FaizoRepository.previewSnippetFor(gameMsg).contains("Tic-Tac-Toe"))

        val note = SavedNote(id = "n1", text = "Exam at 10 AM", category = "reminder", pinned = true)
        assertEquals("reminder", note.category)
        assertTrue(note.pinned)

        val itemDueLate = ScheduledMessageItem("s2", "u1", "c1", "Chat", "Tihan", "Second", 2000L)
        val itemDueEarly = ScheduledMessageItem("s1", "u1", "c1", "Chat", "Tihan", "First", 1000L)
        val itemFuture = ScheduledMessageItem("s3", "u1", "c1", "Chat", "Tihan", "Later", 5000L)
        val due = ScheduledMessagesSerializer.filterDueItems(
            listOf(itemDueLate, itemFuture, itemDueEarly),
            nowMs = 2500L,
        )
        assertEquals(listOf("s1", "s2"), due.map { it.id })
    }

    @Test
    fun connectFourRpsAndTriviaQuiz_logicAndMessageTypesWorkAccurately() {
        assertEquals(42, ConnectFourLogic.EMPTY_BOARD.length)
        assertEquals(5, ConnectFourLogic.lowestAvailableRow(ConnectFourLogic.EMPTY_BOARD, 3))

        // X drops in col 3 -> lands bottom row (5), index 5*7+3 = 38
        val c4Move1 = ConnectFourLogic.applyMove(
            board = ConnectFourLogic.EMPTY_BOARD,
            col = 3,
            currentTurn = "X",
            currentUid = "u_x",
            gameXUid = "u_x",
            gameOUid = "",
        )!!
        assertEquals('X', c4Move1.board[38])
        assertEquals("O", c4Move1.nextTurn)

        // O drops in col 3 -> stacks at row 4, index 4*7+3 = 31, claims O UID
        val c4Move2 = ConnectFourLogic.applyMove(
            board = c4Move1.board,
            col = 3,
            currentTurn = c4Move1.nextTurn,
            currentUid = "u_o",
            gameXUid = "u_x",
            gameOUid = c4Move1.gameOUid,
        )!!
        assertEquals('O', c4Move2.board[31])
        assertEquals("u_o", c4Move2.gameOUid)
        assertEquals("X", c4Move2.nextTurn)

        // Horizontal 4-in-a-row win detection on bottom row
        val winChars = ConnectFourLogic.EMPTY_BOARD.toCharArray()
        for (c in 1..4) winChars[5 * ConnectFourLogic.COLS + c] = 'X'
        val (c4Winner, winCells) = ConnectFourLogic.detectWinner(String(winChars))
        assertEquals("X", c4Winner)
        assertEquals(listOf(36, 37, 38, 39), winCells)

        // Rock-Paper-Scissors outcomes
        assertEquals("u1", RpsGameLogic.resolveOutcome("u1", RpsGameLogic.ROCK, "u2", RpsGameLogic.SCISSORS))
        assertEquals("u2", RpsGameLogic.resolveOutcome("u1", RpsGameLogic.ROCK, "u2", RpsGameLogic.PAPER))
        assertEquals("DRAW", RpsGameLogic.resolveOutcome("u1", RpsGameLogic.PAPER, "u2", RpsGameLogic.PAPER))
        assertNull(RpsGameLogic.resolveOutcome("u1", "INVALID", "u2", RpsGameLogic.ROCK))

        // Trivia quiz bank integrity (30 questions, 4 options each EN+BN, valid answer index)
        assertTrue(TriviaQuizBank.questions.size >= 30)
        TriviaQuizBank.questions.forEach { q ->
            assertTrue(q.questionEn.isNotBlank() && q.questionBn.isNotBlank())
            assertEquals(4, q.optionsEn.size)
            assertEquals(4, q.optionsBn.size)
            assertTrue(q.optionsEn.all { it.isNotBlank() })
            assertTrue(q.optionsBn.all { it.isNotBlank() })
            assertTrue(q.correctIndex in 0..3)
        }

        // ChatMessage subtype resolution + snippet previews
        val c4Msg = ChatMessage(
            id = "g_c4",
            senderId = "u_x",
            text = "Connect Four",
            messageType = MessageType.GAME.raw,
            gameKind = "connect4",
            gameBoard = ConnectFourLogic.EMPTY_BOARD,
            gameXUid = "u_x",
            gameTurn = "X",
        )
        assertTrue(c4Msg.isConnectFourGame())
        assertFalse(c4Msg.isTicTacToeGame())
        assertTrue(FaizoRepository.previewSnippetFor(c4Msg).contains("Connect Four"))

        val rpsMsg = ChatMessage(
            id = "g_rps",
            senderId = "u_x",
            text = "RPS",
            messageType = MessageType.GAME.raw,
            gameKind = "rps",
        )
        assertTrue(rpsMsg.isRpsGame())
        assertTrue(FaizoRepository.previewSnippetFor(rpsMsg).contains("Rock-Paper-Scissors"))

        val quizMsg = ChatMessage(
            id = "g_quiz",
            senderId = "u_x",
            text = "Capital?",
            messageType = MessageType.GAME.raw,
            gameKind = "quiz",
            pollOptions = listOf("A", "B", "C", "D"),
            gameQuizAnswer = 2L,
        )
        assertTrue(quizMsg.isTriviaQuizGame())
        assertTrue(FaizoRepository.previewSnippetFor(quizMsg).contains("Capital?"))
    }

    @Test
    fun solarCalculatorAndOpenMeteoHelpers_computeAccurateDhakaSunTimesOffline() {
        val dhakaTz = java.util.TimeZone.getTimeZone("GMT+06:00")
        val cal = java.util.Calendar.getInstance(dhakaTz).apply {
            set(2026, java.util.Calendar.MARCH, 21, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val solar = SolarCalculator.calculateSunTimes(
            latitude = 23.8103,
            longitude = 90.4125,
            epochMillis = cal.timeInMillis,
            timeZone = dhakaTz,
        )
        // Around March 21 equinox in Dhaka: sunrise ~ 6:00 AM (360 min), sunset ~ 6:08 PM (1088 min)
        assertTrue(solar.sunriseMinutesLocal in 330.0..390.0)
        assertTrue(solar.sunsetMinutesLocal in 1055.0..1115.0)
        assertTrue(solar.daylightMinutes in 700..740)
        assertTrue(solar.isDaytime)
        assertTrue(solar.sunProgressFraction in 0.4f..0.6f)
        assertTrue(SolarCalculator.formatMinutesAmPm(365.0) == "6:05 AM")
        assertTrue(SolarCalculator.formatDaylightDuration(725, isBangla = false) == "12h 5m")
        assertTrue(SolarCalculator.formatDaylightDuration(725, isBangla = true) == "12ঘ 5মি")

        assertEquals(6, SolarCalculator.BD_PRESETS.size)
        val (emoji, condBn) = OpenMeteoWeatherClient.describeWeatherCode(95, isDay = true, isBangla = true)
        assertEquals("⛈️", emoji)
        assertTrue(condBn.contains("বজ্র"))
    }

    @Test
    fun offlinePrayerCalculator_computesDhakaWaqtOrderHanafiAsrAndSehriIftar() {
        val dhakaTz = java.util.TimeZone.getTimeZone("GMT+06:00")
        val noonCal = java.util.Calendar.getInstance(dhakaTz).apply {
            set(2026, java.util.Calendar.MARCH, 21, 13, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val hanafi = PrayerTimesCalculator.calculate(
            latitude = 23.8103,
            longitude = 90.4125,
            hanafiAsr = true,
            epochMillis = noonCal.timeInMillis,
            timeZone = dhakaTz,
        )
        val standard = PrayerTimesCalculator.calculate(
            latitude = 23.8103,
            longitude = 90.4125,
            hanafiAsr = false,
            epochMillis = noonCal.timeInMillis,
            timeZone = dhakaTz,
        )

        assertTrue(hanafi.fajrMinutesLocal < hanafi.sunriseMinutesLocal)
        assertTrue(hanafi.sunriseMinutesLocal < hanafi.dhuhrMinutesLocal)
        assertTrue(hanafi.dhuhrMinutesLocal < standard.asrMinutesLocal)
        assertTrue(standard.asrMinutesLocal < hanafi.asrMinutesLocal)
        assertTrue(hanafi.asrMinutesLocal < hanafi.maghribMinutesLocal)
        assertTrue(hanafi.maghribMinutesLocal < hanafi.ishaMinutesLocal)

        // At 1:00 PM in Dhaka during equinox, next prayer is ASR and daytime fasting counts toward Iftar
        assertEquals(PrayerWaqt.ASR, hanafi.nextWaqt)
        assertTrue(hanafi.isFastingWindowDay)
        assertTrue(hanafi.minutesUntilNextWaqt > 0)
        assertTrue(hanafi.minutesUntilIftarOrSehri > hanafi.minutesUntilNextWaqt)

        // Late night (10:30 PM) -> next prayer wraps to Fajr / Sehri end
        val nightCal = java.util.Calendar.getInstance(dhakaTz).apply {
            set(2026, java.util.Calendar.MARCH, 21, 22, 30, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val nightSnap = PrayerTimesCalculator.calculate(
            latitude = 23.8103,
            longitude = 90.4125,
            hanafiAsr = true,
            epochMillis = nightCal.timeInMillis,
            timeZone = dhakaTz,
        )
        assertEquals(PrayerWaqt.FAJR, nightSnap.nextWaqt)
        assertFalse(nightSnap.isFastingWindowDay)
        assertTrue(nightSnap.minutesUntilIftarOrSehri in 240..500)
    }

    @Test
    fun countdownHelperAndMessagePreview_computeBreakdownAndReachedState() {
        val now = 1_770_000_000_000L
        val target = now + ((2L * 86_400L) + (3L * 3_600L) + (15L * 60L) + 42L) * 1000L
        val active = computeCountdownBreakdown(targetMillis = target, nowMillis = now)
        assertFalse(active.isReached)
        assertEquals(2L, active.days)
        assertEquals(3L, active.hours)
        assertEquals(15L, active.minutes)
        assertEquals(42L, active.seconds)

        val reached = computeCountdownBreakdown(targetMillis = now - 5000L, nowMillis = now)
        assertTrue(reached.isReached)
        assertEquals(0L, reached.days)
        assertEquals(0L, reached.seconds)

        val countdownMsg = ChatMessage(
            id = "cd_1",
            senderId = "u1",
            text = "Cox's Bazar Tour",
            messageType = MessageType.COUNTDOWN.raw,
            countdownTargetMillis = target,
            countdownEmoji = "✈️",
        )
        assertTrue(countdownMsg.isCountdownCard())
        val snippet = FaizoRepository.previewSnippetFor(countdownMsg)
        assertTrue(snippet.contains("✈️"))
        assertTrue(snippet.contains("Cox's Bazar Tour"))
    }

    @Test
    fun chatLockPinAndFilter_hideLockedFromNormalTabsAndHashPin() {
        assertTrue(ThemePreferencesRepository.isValidPinFormat("2580"))
        assertFalse(ThemePreferencesRepository.isValidPinFormat("258"))
        assertFalse(ThemePreferencesRepository.isValidPinFormat("258a"))

        val hash1 = ThemePreferencesRepository.hashChatPin("2580")
        val hash2 = ThemePreferencesRepository.hashChatPin("2580")
        val hashOther = ThemePreferencesRepository.hashChatPin("1357")
        assertEquals(64, hash1.length)
        assertEquals(hash1, hash2)
        assertNotEquals(hash1, hashOther)

        val directUnlocked = Conversation(id = "c_open", type = "direct", memberUids = listOf("u1", "u2"), unreadCounts = mapOf("u1" to 2L))
        val directLocked = Conversation(id = "c_secret", type = "direct", memberUids = listOf("u1", "u3"), unreadCounts = mapOf("u1" to 5L))
        val archivedChat = Conversation(id = "c_arch", type = "direct", memberUids = listOf("u1", "u4"), archivedBy = mapOf("u1" to true))
        val allList = listOf(directUnlocked, directLocked, archivedChat)
        val lockedIds = setOf("c_secret")

        assertEquals(
            listOf("c_open"),
            ChatsViewModel.applyTypeFilter(allList, ChatFilter.ALL, "u1", lockedIds).map { it.id },
        )
        assertEquals(
            listOf("c_open"),
            ChatsViewModel.applyTypeFilter(allList, ChatFilter.UNREAD, "u1", lockedIds).map { it.id },
        )
        assertEquals(
            listOf("c_arch"),
            ChatsViewModel.applyTypeFilter(allList, ChatFilter.ARCHIVED, "u1", lockedIds).map { it.id },
        )
        assertEquals(
            listOf("c_secret"),
            ChatsViewModel.applyTypeFilter(allList, ChatFilter.LOCKED, "u1", lockedIds).map { it.id },
        )
    }

    @Test
    fun voiceEffectsProcessor_appliesAllFiltersAndBuildsValidWavHeader() {
        val sampleRate = VoiceEffectsProcessor.SAMPLE_RATE_16K
        val pcm = ShortArray(sampleRate / 2) { i ->
            (kotlin.math.sin(2.0 * Math.PI * 440.0 * i / sampleRate) * 12_000.0).toInt().toShort()
        }

        val normal = VoiceEffectsProcessor.applyEffect(pcm, VoiceEffect.NORMAL)
        assertEquals(pcm.size, normal.size)

        val robot = VoiceEffectsProcessor.applyEffect(pcm, VoiceEffect.ROBOT)
        assertEquals(pcm.size, robot.size)

        val chipmunk = VoiceEffectsProcessor.applyEffect(pcm, VoiceEffect.CHIPMUNK)
        assertTrue(chipmunk.size < pcm.size)

        val deep = VoiceEffectsProcessor.applyEffect(pcm, VoiceEffect.DEEP)
        assertTrue(deep.size > pcm.size)

        val echo = VoiceEffectsProcessor.applyEffect(pcm, VoiceEffect.ECHO)
        assertTrue(echo.size > pcm.size)

        val wav = VoiceEffectsProcessor.buildWavBytes(robot, sampleRate)
        assertEquals(44 + robot.size * 2, wav.size)
        assertEquals("wav", VoiceEffectsProcessor.decodeBase64AudioHeaderSniff(wav))
        assertEquals("m4a", VoiceEffectsProcessor.decodeBase64AudioHeaderSniff(byteArrayOf(0, 0, 0, 24)))
    }

    @Test
    fun homeWidgetStore_computesPrayerFastingAndPrivacyUnreadBadge() {
        val dhakaTz = java.util.TimeZone.getTimeZone("GMT+06:00")
        val noonCal = java.util.Calendar.getInstance(dhakaTz).apply {
            set(2026, java.util.Calendar.MARCH, 21, 13, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val publicSnap = FaizoHomeWidgetStore.buildWidgetDisplaySnapshot(
            cityKey = "dhaka",
            latitude = 23.8103,
            longitude = 90.4125,
            hanafiAsr = true,
            unreadCount = 4,
            isBangla = false,
            isPrivacyLocked = false,
            nowMillis = noonCal.timeInMillis,
            timeZone = dhakaTz,
        )
        assertTrue(publicSnap.cityLabel.contains("Dhaka"))
        assertEquals("4 unread", publicSnap.unreadBadge)
        assertEquals("Next: Asr", publicSnap.nextWaqtTitle)
        assertEquals("Iftar", publicSnap.fastingLabel)

        val lockedSnap = FaizoHomeWidgetStore.buildWidgetDisplaySnapshot(
            cityKey = "chattogram",
            latitude = 22.3569,
            longitude = 91.7832,
            hanafiAsr = true,
            unreadCount = 9,
            isBangla = true,
            isPrivacyLocked = true,
            nowMillis = noonCal.timeInMillis,
            timeZone = dhakaTz,
        )
        assertTrue(lockedSnap.cityLabel.contains("চট্টগ্রাম"))
        assertEquals("লকড", lockedSnap.unreadBadge)
    }

    @Test
    fun chatAnalyticsAndBackupExporter_summarizeCountsReactionsAndTranscript() {
        val dhakaTz = java.util.TimeZone.getTimeZone("GMT+06:00")
        val cal = java.util.Calendar.getInstance(dhakaTz).apply {
            set(2026, java.util.Calendar.MAY, 10, 21, 15, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val ts = com.google.firebase.Timestamp(java.util.Date(cal.timeInMillis))
        val msgs = listOf(
            ChatMessage(
                id = "m1",
                senderId = "u1",
                senderName = "Tihan",
                text = "Assalamu Alaikum",
                messageType = MessageType.TEXT.raw,
                reactions = mapOf("u2" to "❤️", "u3" to "🔥"),
                createdAt = ts,
            ),
            ChatMessage(
                id = "m2",
                senderId = "u2",
                senderName = "Mahib",
                text = "",
                messageType = MessageType.IMAGE.raw,
                reactions = mapOf("u1" to "❤️"),
                createdAt = ts,
            ),
            ChatMessage(
                id = "m3",
                senderId = "u1",
                senderName = "Tihan",
                text = "",
                messageType = MessageType.VOICE.raw,
                mediaDurationSec = 7L,
                createdAt = ts,
            ),
        )
        val stats = ChatAnalyticsCalculator.compute(
            messages = msgs,
            conversationTitle = "Dhaka Adda",
            memberNames = mapOf("u1" to "Tihan", "u2" to "Mahib"),
            isBangla = false,
            timeZone = dhakaTz,
        )
        assertEquals(3, stats.totalMessages)
        assertEquals(1, stats.mediaCount)
        assertEquals(1, stats.voiceCount)
        assertEquals("Tihan" to 2, stats.senderLeaderboard.first())
        assertEquals("❤️" to 2, stats.topReactions.first())
        assertEquals(21, stats.peakHour24)
        assertEquals("9:00 PM", stats.peakHourLabel)
        assertEquals("10 May 2026", stats.firstMessageDateLabel)

        val txt = ChatBackupExporter.buildPlainTextTranscript(
            conversationTitle = "Dhaka Adda",
            messages = msgs,
            memberNames = mapOf("u1" to "Tihan", "u2" to "Mahib"),
            isBangla = false,
            timeZone = dhakaTz,
        )
        assertTrue(txt.contains("FaizoWorld Chat Backup"))
        assertTrue(txt.contains("Assalamu Alaikum"))
        assertTrue(txt.contains("[Photo]"))
        assertTrue(txt.contains("[Voice Note 7s]"))
    }

    @Test
    fun shakeDetector_ignoresCalmMotionTriggersOnDoubleSpikeAndRespectsCooldown() {
        assertEquals(1.0f, ShakeDetectorMath.computeGForce(0f, 9.80665f, 0f), 0.01f)

        val detector = ShakeDetectorState(
            thresholdG = 2.65f,
            requiredSpikes = 2,
            windowMs = 750L,
            cooldownMs = 1_500L,
            minSpikeSpacingMs = 120L,
        )

        // Normal resting / gentle tilt should not trigger
        assertFalse(detector.onAcceleration(0.2f, 9.8f, 0.3f, 1_000L))
        assertFalse(detector.onAcceleration(1.5f, 9.9f, 1.2f, 1_200L))

        // First hard spike alone does not trigger
        assertFalse(detector.onAcceleration(28f, 0f, 0f, 2_000L))
        // Too-soon duplicate reading (< 120ms) is debounced
        assertFalse(detector.onAcceleration(28f, 0f, 0f, 2_050L))
        // Second distinct spike within 750ms window triggers panic decoy
        assertTrue(detector.onAcceleration(0f, 30f, 0f, 2_250L))

        // Cooldown prevents immediate retrigger
        assertFalse(detector.onAcceleration(30f, 0f, 0f, 2_500L))
        assertFalse(detector.onAcceleration(30f, 0f, 0f, 2_700L))
    }

    @Test
    fun ludoGameEngine_geometryLobbyTurnLockCaptureSafeStarsAndFinishWork() {
        // Board geometry: 52 unique outer coordinates inside 0..14 grid
        assertEquals(52, LudoGameEngine.OUTER_TRACK_COORDS.size)
        assertEquals(52, LudoGameEngine.OUTER_TRACK_COORDS.toSet().size)
        assertTrue(LudoGameEngine.OUTER_TRACK_COORDS.all { (r, c) -> r in 0..14 && c in 0..14 })

        // Safe global track indices include 4 colored starts + 4 stars = 8
        assertEquals(8, LudoGameEngine.SAFE_GLOBAL_INDICES.size)

        // 1v1 starts immediately in PLAYING with Red & Yellow
        val oneVOne = LudoGameEngine.createInitial1v1("u1", "Rahim", "u2", "Karim")
        assertEquals(LudoMode.ONE_VS_ONE, oneVOne.mode)
        assertEquals(LudoPhase.PLAYING, oneVOne.phase)
        assertEquals(LudoColor.RED, oneVOne.turnColor)
        assertEquals(2, oneVOne.joinedSlotsInOrder().size)

        // Group lobby requires >=2 players and prevents hijacking occupied seats
        val lobby = LudoGameEngine.createInitialGroupLobby("u1", "Rahim")
        assertEquals(LudoPhase.WAITING, lobby.phase)
        assertNull(LudoGameEngine.startGroupMatch(lobby, "u1"))
        assertNull(LudoGameEngine.joinLobbySlot(lobby, LudoColor.RED, "u2", "Karim"))

        val joinedGreen = LudoGameEngine.joinLobbySlot(lobby, LudoColor.GREEN, "u2", "Karim")!!
        val joinedBlue = LudoGameEngine.joinLobbySlot(joinedGreen, LudoColor.BLUE, "u3", "Nusrat")!!
        val started = LudoGameEngine.startGroupMatch(joinedBlue, "u1")!!
        assertEquals(LudoPhase.PLAYING, started.phase)
        assertEquals(LudoColor.RED, started.turnColor)

        // Turn lock: u2 cannot roll on u1's turn
        assertNull(LudoGameEngine.applyRoll(started, "u2", 6))

        // Rolling <6 with all tokens in base auto-passes to next player (Green / u2)
        val autoPassed = LudoGameEngine.applyRoll(started, "u1", 4)!!
        assertEquals(LudoColor.GREEN, autoPassed.turnColor)
        assertEquals(LudoTurnPhase.NEED_ROLL, autoPassed.turnPhase)

        // u2 rolls 6 -> unlocks token 0 from -1 to 0 & gets bonus roll
        val u2Rolled6 = LudoGameEngine.applyRoll(autoPassed, "u2", 6)!!
        assertEquals(LudoTurnPhase.NEED_MOVE, u2Rolled6.turnPhase)
        val u2Unlocked = LudoGameEngine.applyMove(u2Rolled6, "u2", 0)!!
        assertEquals(0, u2Unlocked.slot(LudoColor.GREEN).tokens[0])
        assertEquals(LudoColor.GREEN, u2Unlocked.turnColor)
        assertEquals(LudoTurnPhase.NEED_ROLL, u2Unlocked.turnPhase)

        // Three consecutive 6s forfeit turn
        val s1 = LudoGameEngine.applyMove(LudoGameEngine.applyRoll(started, "u1", 6)!!, "u1", 0)!!
        val s2 = LudoGameEngine.applyMove(LudoGameEngine.applyRoll(s1, "u1", 6)!!, "u1", 0)!!
        val s3 = LudoGameEngine.applyRoll(s2, "u1", 6)!!
        assertEquals(LudoColor.GREEN, s3.turnColor)
        assertEquals(0, s3.consecutiveSixes)

        // Capture test: Red at relative step 10 (global 10, non-safe) vs Green at relative step 49 -> global (13+49)%52 = 10
        val captureSetup = LudoGameState(
            mode = LudoMode.ONE_VS_ONE,
            phase = LudoPhase.PLAYING,
            hostUid = "u1",
            slots = mapOf(
                LudoColor.RED to LudoPlayerSlot(LudoColor.RED, "u1", "Rahim", listOf(5, -1, -1, -1)),
                LudoColor.GREEN to LudoPlayerSlot(LudoColor.GREEN),
                LudoColor.YELLOW to LudoPlayerSlot(LudoColor.YELLOW, "u2", "Karim", listOf(36, -1, -1, -1)), // global (26+36)%52 = 10
                LudoColor.BLUE to LudoPlayerSlot(LudoColor.BLUE),
            ),
            turnColor = LudoColor.RED,
            turnPhase = LudoTurnPhase.NEED_ROLL,
        )
        val rolled5 = LudoGameEngine.applyRoll(captureSetup, "u1", 5)!!
        val capturedState = LudoGameEngine.applyMove(rolled5, "u1", 0)!!
        assertEquals(10, capturedState.slot(LudoColor.RED).tokens[0])
        assertEquals(-1, capturedState.slot(LudoColor.YELLOW).tokens[0]) // Sent back to base
        assertEquals(1, capturedState.slot(LudoColor.RED).captures)
        assertEquals(LudoColor.RED, capturedState.turnColor) // Bonus roll after capture!

        // Safe star protection: Yellow at relative step 34 -> global (26+34)%52 = 8 (STAR), Red moves from 3 to 8 -> NO capture
        val safeStarSetup = captureSetup.copy(
            slots = mapOf(
                LudoColor.RED to LudoPlayerSlot(LudoColor.RED, "u1", "Rahim", listOf(3, -1, -1, -1)),
                LudoColor.GREEN to LudoPlayerSlot(LudoColor.GREEN),
                LudoColor.YELLOW to LudoPlayerSlot(LudoColor.YELLOW, "u2", "Karim", listOf(34, -1, -1, -1)), // global 8
                LudoColor.BLUE to LudoPlayerSlot(LudoColor.BLUE),
            ),
        )
        val rolled5Safe = LudoGameEngine.applyRoll(safeStarSetup, "u1", 5)!!
        val afterSafeMove = LudoGameEngine.applyMove(rolled5Safe, "u1", 0)!!
        assertEquals(8, afterSafeMove.slot(LudoColor.RED).tokens[0])
        assertEquals(34, afterSafeMove.slot(LudoColor.YELLOW).tokens[0]) // Protected by star!
        assertEquals(0, afterSafeMove.slot(LudoColor.RED).captures)

        // Exact roll to enter HOME (56) and finish 1v1 match
        val nearWinSetup = captureSetup.copy(
            slots = mapOf(
                LudoColor.RED to LudoPlayerSlot(LudoColor.RED, "u1", "Rahim", listOf(56, 56, 56, 54)),
                LudoColor.GREEN to LudoPlayerSlot(LudoColor.GREEN),
                LudoColor.YELLOW to LudoPlayerSlot(LudoColor.YELLOW, "u2", "Karim", listOf(10, -1, -1, -1)),
                LudoColor.BLUE to LudoPlayerSlot(LudoColor.BLUE),
            ),
        )
        // Rolling 4 cannot move token 3 (54 + 4 > 56) -> no valid move -> passes
        assertEquals(LudoColor.YELLOW, LudoGameEngine.applyRoll(nearWinSetup, "u1", 4)!!.turnColor)
        val winState = LudoGameEngine.applyMove(LudoGameEngine.applyRoll(nearWinSetup, "u1", 2)!!, "u1", 3)!!
        assertEquals(LudoPhase.FINISHED, winState.phase)
        assertEquals(listOf(LudoColor.RED, LudoColor.YELLOW), winState.finishOrder)

        val ludoMsg = ChatMessage(
            id = "ludo_1",
            messageType = MessageType.GAME.raw,
            gameKind = "ludo",
            text = "🎲 Classic Ludo",
        )
        assertTrue(ludoMsg.isLudoGame())
        assertEquals("🎲 Classic Ludo", FaizoRepository.previewSnippetFor(ludoMsg))
    }

    @Test
    fun notificationHeadsUpRoutingAndDeduplication_workAcrossForegroundAndBackground() {
        FaizoNotificationHelper.resetDedupCacheForTesting()
        assertTrue(FaizoNotificationHelper.markIfNewNotification("msg_c1_1001"))
        assertFalse(FaizoNotificationHelper.markIfNewNotification("msg_c1_1001"))
        assertTrue(FaizoNotificationHelper.markIfNewNotification("msg_c1_1002"))
        assertTrue(FaizoNotificationHelper.markIfNewNotification(""))

        FaizoNotificationHelper.updateForegroundState(
            isForeground = true,
            activeConversationId = "c1",
            quietFocus = false,
            inCall = false,
        )
        assertTrue(FaizoNotificationHelper.shouldSkipForegroundNotification("c1"))
        assertFalse(FaizoNotificationHelper.shouldSkipForegroundNotification("c2"))

        FaizoNotificationHelper.updateForegroundState(
            isForeground = false,
            activeConversationId = "c1",
            quietFocus = false,
            inCall = false,
        )
        assertFalse(FaizoNotificationHelper.shouldSkipForegroundNotification("c1"))

        assertFalse(shouldPostSilentOsNotification(quietFocusEnabled = false, isInActiveCall = false))
        assertTrue(shouldPostSilentOsNotification(quietFocusEnabled = true, isInActiveCall = false))
        assertTrue(shouldPostSilentOsNotification(quietFocusEnabled = false, isInActiveCall = true))

        // Avoid double chime when OS heads-up channel already plays notification sound
        assertFalse(
            shouldManuallyPlayInAppTone(
                isAppForeground = true,
                shouldPlaySound = true,
                isInActiveCall = false,
                didShowOsNotification = true,
                isOsChannelAudible = true,
            )
        )
        // Still play crisp chime inside open active chat or when OS channel is muted
        assertTrue(
            shouldManuallyPlayInAppTone(
                isAppForeground = true,
                shouldPlaySound = true,
                isInActiveCall = false,
                didShowOsNotification = false,
                isOsChannelAudible = true,
            )
        )
        assertTrue(
            shouldManuallyPlayInAppTone(
                isAppForeground = true,
                shouldPlaySound = true,
                isInActiveCall = false,
                didShowOsNotification = true,
                isOsChannelAudible = false,
            )
        )
    }

    @Test
    fun backgroundAlertService_resolvesRemoteMessagingTypeOnApi34Plus() {
        assertEquals(0, FaizoBackgroundAlertService.resolveServiceType(Build.VERSION_CODES.TIRAMISU))
        assertEquals(
            ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING,
            FaizoBackgroundAlertService.resolveServiceType(Build.VERSION_CODES.UPSIDE_DOWN_CAKE),
        )
        assertEquals("faizo_bg_listener", FaizoNotificationHelper.CHANNEL_BACKGROUND_LISTENER)
    }

    @Test
    fun batteryAndAutoStartHelper_detectsOemBrandsAndCandidateComponents() {
        assertEquals(
            OemBrandFamily.XIAOMI,
            BatteryAndAutoStartHelper.detectOemBrand(manufacturer = "Xiaomi", brand = "Redmi"),
        )
        assertEquals(
            OemBrandFamily.OPPO_REALME,
            BatteryAndAutoStartHelper.detectOemBrand(manufacturer = "realme", brand = "realme"),
        )
        assertEquals(
            OemBrandFamily.VIVO,
            BatteryAndAutoStartHelper.detectOemBrand(manufacturer = "vivo", brand = "iQOO"),
        )
        assertEquals(
            OemBrandFamily.TRANSSION,
            BatteryAndAutoStartHelper.detectOemBrand(manufacturer = "INFINIX", brand = "Infinix"),
        )
        assertEquals(
            OemBrandFamily.STOCK_OTHER,
            BatteryAndAutoStartHelper.detectOemBrand(manufacturer = "Google", brand = "Pixel"),
        )

        assertEquals(
            "Xiaomi / Redmi / POCO",
            BatteryAndAutoStartHelper.oemDisplayName(OemBrandFamily.XIAOMI),
        )
        assertTrue(
            BatteryAndAutoStartHelper.candidateAutoStartComponents(OemBrandFamily.XIAOMI)
                .any { it.first == "com.miui.securitycenter" },
        )
        assertTrue(
            BatteryAndAutoStartHelper.candidateAutoStartComponents(OemBrandFamily.OPPO_REALME)
                .any { it.first == "com.coloros.safecenter" },
        )
        assertTrue(
            BatteryAndAutoStartHelper.candidateAutoStartComponents(OemBrandFamily.STOCK_OTHER).isEmpty(),
        )
    }

    @Test
    fun isParticipatingInCall_distinguishesCallerCalleeAndEndedCalls() {
        assertFalse(isParticipatingInCall(null, "u1"))

        val ringingDirect = VoiceCallSession(
            id = "call1",
            callerId = "u1",
            status = "ringing",
            memberUids = listOf("u1", "u2"),
            joinedUids = listOf("u1"),
        )
        assertTrue(isParticipatingInCall(ringingDirect, "u1"))
        assertFalse(isParticipatingInCall(ringingDirect, "u2"))

        val connectedDirect = ringingDirect.copy(status = "connected", joinedUids = listOf("u1", "u2"))
        assertTrue(isParticipatingInCall(connectedDirect, "u1"))
        assertTrue(isParticipatingInCall(connectedDirect, "u2"))

        val endedDirect = connectedDirect.copy(status = "ended")
        assertFalse(isParticipatingInCall(endedDirect, "u1"))
        assertFalse(isParticipatingInCall(endedDirect, "u2"))

        val groupRinging = VoiceCallSession(
            id = "gcall1",
            callerId = "u1",
            status = "connected",
            memberUids = listOf("u1", "u2", "u3"),
            joinedUids = listOf("u1", "u2"),
        )
        assertTrue(isParticipatingInCall(groupRinging, "u1"))
        assertTrue(isParticipatingInCall(groupRinging, "u2"))
        assertFalse(isParticipatingInCall(groupRinging, "u3"))
    }

    @Test
    fun firestoreProvider_configuresPersistentDiskCacheSettings() {
        val settings = FirestoreProvider.buildPersistentSettings()
        val cacheSettings = settings.cacheSettings as? PersistentCacheSettings
        assertTrue(cacheSettings != null)
        assertEquals(100L * 1024L * 1024L, cacheSettings?.sizeBytes)
    }

    @Test
    fun pendingUploads_deduplicateAgainstOfflineCachedFirestoreMessages() {
        val queuedText = PendingMediaUpload(
            localId = "msg_offline_1",
            messageType = MessageType.TEXT,
            displayName = "Assalamu Alaikum",
            isFailed = false,
        )
        val staleFailedText = PendingMediaUpload(
            localId = "msg_offline_2",
            messageType = MessageType.TEXT,
            displayName = "Already in Firestore cache",
            isFailed = true,
        )
        val failedVideoStillNeedsStorage = PendingMediaUpload(
            localId = "video_offline_3",
            messageType = MessageType.VIDEO,
            displayName = "clip.mp4",
            isFailed = true,
        )
        val visibleFromCache = listOf(
            ChatMessage(id = "msg_offline_1", text = "Assalamu Alaikum", isPendingSync = true),
            ChatMessage(id = "msg_offline_2", text = "Already in Firestore cache", isPendingSync = false),
        )

        val remaining = ChatDetailViewModel.filterDisplayablePendingUploads(
            pendingUploads = listOf(queuedText, staleFailedText, failedVideoStillNeedsStorage),
            visibleMessages = visibleFromCache,
        )
        assertEquals(listOf("video_offline_3"), remaining.map { it.localId })
        assertTrue(visibleFromCache.first().isPendingSync)
        assertFalse(visibleFromCache.last().isPendingSync)

        val pendingConv = Conversation(id = "c1", lastMessageText = "Hi", isPendingSync = true)
        assertTrue(pendingConv.isPendingSync)
        assertFalse(Conversation(id = "c2").isPendingSync)
    }

    @Test
    fun recoverLoadedPendingUploads_marksInterruptedItemsRetryableAndSkipsSynced() {
        val synced = PendingMediaUpload(
            localId = "m_synced",
            messageType = MessageType.TEXT,
            displayName = "Done",
            isFailed = false,
        )
        val interrupted = PendingMediaUpload(
            localId = "m_paused",
            messageType = MessageType.IMAGE,
            displayName = "Photo",
            isFailed = false,
        )
        val alreadyFailed = PendingMediaUpload(
            localId = "m_failed",
            messageType = MessageType.VIDEO,
            displayName = "Video",
            isFailed = true,
            errorMessage = "Offline",
        )

        val recovered = ChatDetailViewModel.recoverLoadedPendingUploads(
            saved = listOf(synced, interrupted, alreadyFailed),
            visibleMessageIds = setOf("m_synced"),
            inFlightIds = emptySet(),
            existingIds = emptySet(),
        )
        assertEquals(listOf("m_paused", "m_failed"), recovered.map { it.localId })
        assertTrue(recovered[0].isFailed)
        assertEquals("Offline", recovered[1].errorMessage)
    }

    @Test
    fun groupCall_modalAndAutoAccept_respectParticipationState() {
        val groupConnected = VoiceCallSession(
            id = "g_call_99",
            callerId = "u1",
            status = "connected",
            memberUids = listOf("u1", "u2", "u3"),
            joinedUids = listOf("u1", "u2"),
        )

        // Non-joined 3rd group member opening the chat must NOT get an unjoined dead call modal
        assertFalse(
            shouldKeepOrOpenCallModal(
                call = groupConnected,
                currentUserId = "u3",
                isStartingCall = false,
                currentlyShowing = false,
                minimizedCallId = null,
            )
        )
        // Joined member DOES get the modal (unless minimized)
        assertTrue(
            shouldKeepOrOpenCallModal(
                call = groupConnected,
                currentUserId = "u2",
                isStartingCall = false,
                currentlyShowing = false,
                minimizedCallId = null,
            )
        )

        // Notification "Accept" should still auto-accept for u3 even after u2 already turned status to connected
        assertTrue(
            shouldAutoAcceptCall(
                call = groupConnected,
                targetCallId = "g_call_99",
                currentUserId = "u3",
                autoAcceptedDone = false,
            )
        )
        // Already-joined member or caller or already-done should NOT re-trigger auto-accept
        assertFalse(
            shouldAutoAcceptCall(
                call = groupConnected,
                targetCallId = "g_call_99",
                currentUserId = "u2",
                autoAcceptedDone = false,
            )
        )
        assertFalse(
            shouldAutoAcceptCall(
                call = groupConnected,
                targetCallId = "g_call_99",
                currentUserId = "u1",
                autoAcceptedDone = false,
            )
        )
        assertFalse(
            shouldAutoAcceptCall(
                call = groupConnected,
                targetCallId = "g_call_99",
                currentUserId = "u3",
                autoAcceptedDone = true,
            )
        )
    }

    @Test
    fun scheduledSendClaimTracker_preventsConcurrentDuplicateClaimsUntilReleased() {
        val tracker = ScheduledSendClaimTracker()
        assertFalse(tracker.tryClaim(""))
        assertTrue(tracker.tryClaim("sched_1"))
        assertFalse(tracker.tryClaim("sched_1"))
        assertTrue(tracker.tryClaim("sched_2"))

        tracker.release("sched_1")
        assertTrue(tracker.tryClaim("sched_1"))
    }

    @Test
    fun voiceEffects_boundedFallbackWavStaysWithinFirestoreSizeCap() {
        val shortSamples = ShortArray(16_000) { (it % 300).toShort() }
        val shortWav = VoiceEffectsProcessor.buildBoundedFallbackWavBytes(shortSamples)
        assertEquals(44 + shortSamples.size * 2, shortWav.size)
        assertEquals("wav", VoiceEffectsProcessor.decodeBase64AudioHeaderSniff(shortWav))

        // 90s PCM stretched with DEEP effect (~1.89M samples) must stay strictly <= MAX_OUTPUT_BYTES
        val ninetySecSamples = ShortArray(16_000 * 90) { ((it * 7) % 12000).toShort() }
        val deepStretched = VoiceEffectsProcessor.applyEffect(ninetySecSamples, VoiceEffect.DEEP)
        val boundedDeepWav = VoiceEffectsProcessor.buildBoundedFallbackWavBytes(deepStretched)
        assertTrue(boundedDeepWav.size <= VoiceEffectsProcessor.MAX_OUTPUT_BYTES)
        assertEquals("wav", VoiceEffectsProcessor.decodeBase64AudioHeaderSniff(boundedDeepWav))
        val estimatedBase64Len = ((boundedDeepWav.size + 2) / 3) * 4
        assertTrue(estimatedBase64Len <= 550_000)
    }
}
