package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val avatarColorIndex: Long = 0L,
    val avatarData: String? = null,
    val blockedUids: List<String> = emptyList(),
    val bio: String? = null,
    val showOnlineStatus: Boolean = true,
    val phoneVerified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun hasBlocked(targetUid: String?): Boolean = !targetUid.isNullOrBlank() && targetUid in blockedUids
}

@Keep
@IgnoreExtraProperties
data class UserLookup(
    @DocumentId val id: String = "",
    val uid: String = "",
    val name: String = "",
    val phoneHint: String = "",
    val avatarColorIndex: Long = 0L,
    val avatarData: String? = null,
    val bio: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ContactEntry(
    @DocumentId val id: String = "",
    val contactUid: String = "",
    val name: String = "",
    val phoneHint: String = "",
    val avatarColorIndex: Long = 0L,
    val avatarData: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class ChatMood(
    val key: String,
    val label: String,
    val subtitle: String,
    val labelBn: String,
    val subtitleBn: String,
) {
    INDIGO_SKY(
        key = "indigo_sky",
        label = "Indigo Sky",
        subtitle = "Signature modern clarity",
        labelBn = "ইন্ডিগো স্কাই",
        subtitleBn = "পরিচ্ছন্ন ও আধুনিক মূল থিম",
    ),
    DHAKA_SUNSET(
        key = "dhaka_sunset",
        label = "Dhaka Sunset",
        subtitle = "Warm golden evening energy",
        labelBn = "ঢাকা সূর্যাস্ত",
        subtitleBn = "উষ্ণ সোনালি সন্ধ্যার আমেজ",
    ),
    EMERALD_TEA(
        key = "emerald_tea",
        label = "Sylhet Tea",
        subtitle = "Fresh calm green breeze",
        labelBn = "সিলেট চা-বাগান",
        subtitleBn = "সতেজ ও প্রশান্ত সবুজ আবহ",
    ),
    LAVENDER_CALM(
        key = "lavender_calm",
        label = "Soft Dusk",
        subtitle = "Gentle reflective tone",
        labelBn = "নরম গোধূলি",
        subtitleBn = "কোমল ও শান্ত অনুভূতি",
    ),
    MIDNIGHT_FOCUS(
        key = "midnight_focus",
        label = "Quiet Focus",
        subtitle = "Minimal distraction mode",
        labelBn = "নীরব ফোকাস",
        subtitleBn = "কম বিভ্রান্তিকর গভীর মনোযোগ",
    );

    fun localizedLabel(isBangla: Boolean): String = if (isBangla) labelBn else label
    fun localizedSubtitle(isBangla: Boolean): String = if (isBangla) subtitleBn else subtitle

    companion object {
        fun fromKey(raw: String?): ChatMood =
            entries.firstOrNull { it.key == raw } ?: INDIGO_SKY
    }
}

enum class MessageType(val raw: String) {
    TEXT("text"),
    IMAGE("image"),
    VOICE("voice"),
    VIDEO("video"),
    FILE("file"),
    TEMP_NOTE("temp_note"),
    CALL_LOG("call_log"),
    POLL("poll"),
    GAME("game"),
    COUNTDOWN("countdown");

    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.raw == raw } ?: TEXT
    }
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val type: String = "direct",
    val title: String = "",
    val groupAvatarData: String? = null,
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val memberColorIndices: Map<String, Long> = emptyMap(),
    val memberAvatarData: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageType: String? = null,
    val lastMessageSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val unreadCounts: Map<String, Long> = emptyMap(),
    val lastReadAt: Map<String, Timestamp> = emptyMap(),
    val archivedBy: Map<String, Boolean> = emptyMap(),
    val mutedBy: Map<String, Boolean> = emptyMap(),
    val clearedAt: Map<String, Timestamp> = emptyMap(),
    val typingUpdatedAt: Map<String, Timestamp> = emptyMap(),
    val moodTheme: String? = null,
    val anchorMessageId: String? = null,
    val anchorText: String? = null,
    val anchorAuthorName: String? = null,
    val activeCallId: String? = null,
    val activeCallCallerId: String? = null,
    val activeCallCallerName: String? = null,
    val activeCallStatus: String? = null,
    val activeCallType: String? = null,
    @ServerTimestamp val activeCallUpdatedAt: Timestamp? = null,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @get:Exclude val isPendingSync: Boolean = false,
) {
    fun isGroup(): Boolean = type == "group"

    fun resolvedMood(): ChatMood = ChatMood.fromKey(moodTheme)

    fun hasActiveAnchor(): Boolean = !anchorMessageId.isNullOrBlank() && !anchorText.isNullOrBlank()

    fun isCallLogPreview(): Boolean =
        lastMessageType == MessageType.CALL_LOG.raw || lastMessageText.trimStart().startsWith("📞")

    fun isArchivedBy(uid: String): Boolean = archivedBy[uid] == true

    fun isMutedBy(uid: String): Boolean = mutedBy[uid] == true

    fun clearedAtMillisFor(uid: String): Long? = clearedAt[uid]?.toDate()?.time

    fun isClearedLatestMessage(uid: String): Boolean {
        val clearedMs = clearedAtMillisFor(uid) ?: return false
        val lastMs = lastMessageAt?.toDate()?.time ?: return false
        return lastMs <= clearedMs
    }

    fun hasIncomingVideoCall(): Boolean = activeCallType == "video"

    fun hasIncomingCallFor(
        currentUid: String,
        nowMillis: Long = System.currentTimeMillis(),
        staleMs: Long = 90_000L,
    ): Boolean {
        if (activeCallId.isNullOrBlank()) return false
        if (activeCallStatus != "ringing") return false
        if (activeCallCallerId.isNullOrBlank() || activeCallCallerId == currentUid) return false
        val updatedMillis = activeCallUpdatedAt?.toDate()?.time ?: return true
        return (nowMillis - updatedMillis) <= staleMs
    }

    fun displayTitle(currentUid: String, isBangla: Boolean = false): String {
        if (isGroup()) return title.ifBlank { if (isBangla) "গ্রুপ চ্যাট" else "Group Chat" }
        val otherUid = memberUids.firstOrNull { it != currentUid } ?: currentUid
        val fallback = if (isBangla) "FaizoWorld ব্যবহারকারী" else "FaizoWorld User"
        return memberNames[otherUid]?.ifBlank { fallback } ?: fallback
    }

    fun displayColorIndex(currentUid: String): Long {
        if (isGroup()) {
            return (memberColorIndices[createdBy] ?: 0L)
        }
        val otherUid = memberUids.firstOrNull { it != currentUid } ?: currentUid
        return memberColorIndices[otherUid] ?: 0L
    }

    fun displayAvatarData(currentUid: String): String? {
        if (isGroup()) return groupAvatarData?.takeIf { it.isNotBlank() }
        val otherUid = memberUids.firstOrNull { it != currentUid } ?: currentUid
        return memberAvatarData[otherUid]?.takeIf { it.isNotBlank() }
    }

    fun unreadFor(uid: String): Int = (unreadCounts[uid] as? Number)?.toInt() ?: 0

    fun directPartnerUid(currentUid: String): String? {
        if (isGroup()) return null
        return memberUids.firstOrNull { it != currentUid }
    }

    fun isMessageSeenByOthers(message: ChatMessage, currentUid: String): Boolean {
        if (message.senderId != currentUid) return false
        val msgMillis = message.createdAt?.toDate()?.time ?: return false
        return lastReadAt.entries.any { (uid, readTs) ->
            uid != currentUid &&
                uid in memberUids &&
                readTs.toDate().time >= msgMillis
        }
    }

    fun activeTypingUids(
        currentUid: String,
        nowMillis: Long = System.currentTimeMillis(),
        staleMs: Long = TYPING_STALE_MS,
    ): List<String> {
        return typingUpdatedAt.entries
            .asSequence()
            .filter { (uid, ts) ->
                uid != currentUid &&
                    uid in memberUids &&
                    (nowMillis - ts.toDate().time) <= staleMs
            }
            .map { it.key }
            .toList()
    }

    fun typingStatusLabel(
        currentUid: String,
        isBangla: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
        staleMs: Long = TYPING_STALE_MS,
    ): String? {
        val activeUids = activeTypingUids(currentUid, nowMillis, staleMs)
        if (activeUids.isEmpty()) return null
        if (!isGroup()) return if (isBangla) "টাইপ করছেন..." else "typing..."

        val someone = if (isBangla) "কেউ" else "Someone"
        val names = activeUids.map { uid ->
            memberNames[uid]?.trim()?.substringBefore(" ")?.ifBlank { someone } ?: someone
        }
        return if (isBangla) {
            when (names.size) {
                1 -> "${names[0]} টাইপ করছেন..."
                2 -> "${names[0]} ও ${names[1]} টাইপ করছেন..."
                else -> "${names[0]} এবং আরও ${names.size - 1} জন টাইপ করছেন..."
            }
        } else {
            when (names.size) {
                1 -> "${names[0]} is typing..."
                2 -> "${names[0]} and ${names[1]} are typing..."
                else -> "${names[0]} and ${names.size - 1} others are typing..."
            }
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val messageType: String? = null,
    val mediaData: String? = null,
    val mediaDurationSec: Long? = null,
    val fileName: String? = null,
    val fileSizeBytes: Long? = null,
    val replyToMessageId: String? = null,
    val replyToSenderName: String? = null,
    val replyToSnippet: String? = null,
    val forwardedFromName: String? = null,
    @ServerTimestamp val editedAt: Timestamp? = null,
    val ttlSeconds: Long? = null,
    val memberUids: List<String> = emptyList(),
    val reactions: Map<String, String> = emptyMap(),
    val starredBy: Map<String, Boolean> = emptyMap(),
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, Long> = emptyMap(),
    val gameKind: String? = null,
    val gameBoard: String? = null,
    val gameXUid: String? = null,
    val gameOUid: String? = null,
    val gameTurn: String? = null,
    val gameWinner: String? = null,
    val gamePicks: Map<String, String> = emptyMap(),
    val gameQuizAnswer: Long? = null,
    val countdownTargetMillis: Long? = null,
    val countdownEmoji: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @get:Exclude val isPendingSync: Boolean = false,
) {
    fun resolvedType(): MessageType = MessageType.fromRaw(messageType)

    fun isStarredBy(uid: String): Boolean = starredBy[uid] == true

    fun hasReplyAnchor(): Boolean = !replyToMessageId.isNullOrBlank() && !replyToSnippet.isNullOrBlank()

    fun isEdited(): Boolean = editedAt != null

    fun isForwarded(): Boolean = !forwardedFromName.isNullOrBlank()

    fun canEdit(currentUid: String): Boolean =
        senderId == currentUid && (resolvedType() == MessageType.TEXT || resolvedType() == MessageType.TEMP_NOTE)

    fun canDelete(currentUid: String): Boolean =
        senderId == currentUid && resolvedType() != MessageType.CALL_LOG

    fun isTemporaryNote(): Boolean = resolvedType() == MessageType.TEMP_NOTE && (ttlSeconds ?: 0L) > 0L

    fun isPoll(): Boolean = resolvedType() == MessageType.POLL && pollOptions.size >= 2

    fun resolvedGameKind(): String = gameKind?.takeIf { it.isNotBlank() } ?: "ttt"

    fun isTicTacToeGame(): Boolean =
        resolvedType() == MessageType.GAME && resolvedGameKind() == "ttt" && (gameBoard?.length == 9) && !gameXUid.isNullOrBlank()

    fun isConnectFourGame(): Boolean =
        resolvedType() == MessageType.GAME && resolvedGameKind() == "connect4" && (gameBoard?.length == 42) && !gameXUid.isNullOrBlank()

    fun isRpsGame(): Boolean =
        resolvedType() == MessageType.GAME && resolvedGameKind() == "rps"

    fun isTriviaQuizGame(): Boolean =
        resolvedType() == MessageType.GAME && resolvedGameKind() == "quiz" && pollOptions.size == 4 && gameQuizAnswer != null

    fun isLudoGame(): Boolean =
        resolvedType() == MessageType.GAME && resolvedGameKind() == "ludo"

    fun isCountdownCard(): Boolean =
        resolvedType() == MessageType.COUNTDOWN && (countdownTargetMillis ?: 0L) > 0L

    fun totalPollVotes(): Int = pollVotes.size

    fun optionVoteCount(optionIndex: Int): Int =
        pollVotes.values.count { it.toInt() == optionIndex }

    fun selectedPollOption(uid: String): Int? =
        pollVotes[uid]?.toInt()?.takeIf { it in pollOptions.indices }

    fun remainingSeconds(nowMillis: Long): Long? {
        val ttl = ttlSeconds ?: return null
        if (ttl <= 0L) return null
        val createdMillis = createdAt?.toDate()?.time ?: return ttl
        val expiresAtMillis = createdMillis + ttl * 1000L
        return ((expiresAtMillis - nowMillis) / 1000L).coerceAtLeast(0L)
    }

    fun isExpired(nowMillis: Long): Boolean {
        val remaining = remainingSeconds(nowMillis) ?: return false
        return remaining <= 0L
    }
}

@Keep
@IgnoreExtraProperties
data class VoiceCallSession(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val calleeId: String? = null,
    val callType: String? = null,
    val status: String = "ringing",
    val offerSdp: String? = null,
    val answerSdp: String? = null,
    val memberUids: List<String> = emptyList(),
    val joinedUids: List<String> = emptyList(),
    val mutedUids: List<String> = emptyList(),
    val durationSec: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun isRinging(): Boolean = status == "ringing"
    fun isConnected(): Boolean = status == "connected"
    fun isActive(): Boolean = status == "ringing" || status == "connected"
    fun isVideoCall(): Boolean = callType == "video"
    fun activeParticipantUids(): List<String> =
        if (joinedUids.isNotEmpty()) joinedUids else listOf(callerId).filter { it.isNotBlank() }
    fun canJoinMoreParticipants(currentUid: String): Boolean {
        val current = activeParticipantUids()
        return currentUid in current || current.size < MAX_GROUP_MESH_PARTICIPANTS
    }
}

@Keep
@IgnoreExtraProperties
data class CallIceCandidate(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val targetUid: String? = null,
    val role: String = "offer",
    val sdpMid: String = "",
    val sdpMLineIndex: Int = 0,
    val candidate: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CallMeshSignal(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val type: String = "offer",
    val sdp: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class BanglishAssistResult(
    val banglaScript: String,
    val naturalEnglish: String,
    val polishedBanglish: String,
)

enum class SmartReplyLanguage(val code: String, val badge: String) {
    BANGLA("bn", "বাংলা"),
    ENGLISH("en", "EN"),
}

data class SmartReplySuggestion(
    val text: String,
    val language: SmartReplyLanguage,
)

data class SmartReplyPair(
    val id: String,
    val englishText: String,
    val banglaText: String,
    val tone: String = "",
)

data class ConversationSearchMatch(
    val conversation: Conversation,
    val matchedMessageSnippet: String? = null,
    val matchedParticipantName: String? = null,
    val matchedMessages: List<ChatMessage> = emptyList(),
)

data class MessageSearchHit(
    val conversationId: String,
    val conversationTitle: String,
    val isGroup: Boolean,
    val avatarColorIndex: Long,
    val message: ChatMessage,
)

const val PRESENCE_STALE_MS = 90_000L
const val TYPING_STALE_MS = 7_000L

@Keep
@IgnoreExtraProperties
data class UserPresence(
    @DocumentId val id: String = "",
    val uid: String = "",
    val online: Boolean = false,
    val showOnlineStatus: Boolean = true,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun isEffectivelyOnline(
        nowMillis: Long = System.currentTimeMillis(),
        staleMs: Long = PRESENCE_STALE_MS,
    ): Boolean {
        if (!showOnlineStatus || !online) return false
        val lastMs = lastActiveAt?.toDate()?.time ?: updatedAt?.toDate()?.time ?: return false
        return (nowMillis - lastMs) <= staleMs
    }

    fun statusLabel(
        isBangla: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        if (!showOnlineStatus) return if (isBangla) "সর্বশেষ দেখা গোপন" else "Last seen hidden"
        if (isEffectivelyOnline(nowMillis)) return if (isBangla) "সক্রিয়" else "Online"
        val ts = lastActiveAt ?: updatedAt ?: return if (isBangla) "অফলাইন" else "Offline"
        val diffMillis = (nowMillis - ts.toDate().time).coerceAtLeast(0L)
        val minutes = diffMillis / 60_000L
        val hours = minutes / 60L
        return if (isBangla) {
            when {
                minutes < 1L -> "এইমাত্র দেখা গেছে"
                minutes < 60L -> "${minutes}মি আগে দেখা গেছে"
                hours < 24L -> "${hours}ঘ আগে দেখা গেছে"
                else -> "অফলাইন"
            }
        } else {
            when {
                minutes < 1L -> "Last seen just now"
                minutes < 60L -> "Last seen ${minutes}m ago"
                hours < 24L -> "Last seen ${hours}h ago"
                else -> "Offline"
            }
        }
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class AppLanguage(val label: String) {
    ENGLISH("English"),
    BANGLA("বাংলা"),
}

enum class ChatFilter {
    ALL,
    DIRECT,
    GROUP,
    UNREAD,
    CALLS,
    ARCHIVED,
    LOCKED,
}

const val MAX_GROUP_MESH_PARTICIPANTS = 4

enum class AudioRouteOption {
    BLUETOOTH,
    WIRED_HEADSET,
    SPEAKER,
    EARPIECE,
}

enum class ReportReason(val raw: String) {
    SPAM("spam"),
    HARASSMENT("harassment"),
    INAPPROPRIATE("inappropriate"),
    IMPERSONATION("impersonation"),
    OTHER("other"),
}

@Keep
data class CallHistoryItem(
    val callId: String = "",
    val conversationId: String = "",
    val conversationTitle: String = "",
    val conversationColorIndex: Long = 0L,
    val conversationAvatarData: String? = null,
    val isGroup: Boolean = false,
    val callerId: String = "",
    val callerName: String = "",
    val callType: String = "audio",
    val status: String = "ended",
    val durationSec: Long = 0L,
    val createdAt: Timestamp? = null,
) {
    fun isVideoCall(): Boolean = callType == "video"
    fun isOutgoing(currentUid: String): Boolean = callerId == currentUid
}

data class PendingMediaUpload(
    val localId: String,
    val messageType: MessageType,
    val displayName: String,
    val caption: String = "",
    val rawText: String = "",
    val uriString: String? = null,
    val base64Fallback: String? = null,
    val durationSec: Long? = null,
    val ttlSeconds: Long? = null,
    val replyToMessageId: String? = null,
    val replyToSenderName: String? = null,
    val replyToSnippet: String? = null,
    val progress: Float = 0f,
    val isFailed: Boolean = false,
    val errorMessage: String? = null,
) {
    fun isTextBased(): Boolean = messageType == MessageType.TEXT || messageType == MessageType.TEMP_NOTE
}

@Keep
@IgnoreExtraProperties
data class SavedNote(
    @DocumentId val id: String = "",
    val text: String = "",
    val category: String = "note",
    val sourceSenderName: String? = null,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)


