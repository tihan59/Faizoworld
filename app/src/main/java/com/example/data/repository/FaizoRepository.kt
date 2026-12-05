package com.example.data.repository

import android.content.Context
import com.example.data.firebase.FirestoreProvider
import com.example.data.firebase.OperationType
import com.example.data.firebase.PhoneAndLookupUtils
import com.example.data.firebase.handleFirestoreError
import com.example.data.media.ChatStorageHelper
import com.example.data.model.CallHistoryItem
import com.example.data.model.CallIceCandidate
import com.example.data.model.CallMeshSignal
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMood
import com.example.data.model.ContactEntry
import com.example.data.model.Conversation
import com.example.data.model.ConversationSearchMatch
import com.example.data.model.MAX_GROUP_MESH_PARTICIPANTS
import com.example.data.model.MessageType
import com.example.data.model.ReportReason
import com.example.data.model.SavedNote
import com.example.data.model.UserLookup
import com.example.data.model.UserPresence
import com.example.data.model.UserProfile
import com.example.data.model.VoiceCallSession
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

private const val OFFLINE_QUEUE_WRITE_WAIT_MS = 2_500L

class FaizoRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        db = FirestoreProvider.getInstance(context)
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")
    }

    private suspend fun awaitWriteOrQueuedOffline(
        timeoutMs: Long = OFFLINE_QUEUE_WRITE_WAIT_MS,
        block: suspend () -> Unit,
    ) {
        withTimeoutOrNull(timeoutMs) {
            block()
        }
    }

    private suspend fun Query.getWithCacheFallback(serverTimeoutMs: Long = 3_000L): QuerySnapshot {
        val serverOrDefault = try {
            withTimeoutOrNull(serverTimeoutMs) { get().await() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
            ) {
                null
            } else {
                throw e
            }
        }
        return serverOrDefault ?: get(Source.CACHE).await()
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveOrUpdateUserProfile(
        name: String,
        email: String,
        rawPhone: String,
        oldPhoneNumber: String? = null,
    ): Result<UserProfile> {
        var currentPath = "users"
        return try {
            val uid = requireUserId()
            val trimmedName = name.trim()
            require(trimmedName.length in 1..50) { "Name must be between 1 and 50 characters." }
            val normalizedPhone = PhoneAndLookupUtils.normalizeBdPhone(rawPhone)
                ?: throw IllegalArgumentException("Please enter a valid Bangladeshi number (+8801XXXXXXXXX).")
            val cleanEmail = email.trim().take(120)
            val colorIndex = PhoneAndLookupUtils.avatarIndexForUid(uid)

            val userRef = db.collection("users").document(uid)
            currentPath = userRef.path
            val existingUser = userRef.get().await()

            // Verify this +880 mobile number is not already claimed by another user
            val newPhoneLookupId = PhoneAndLookupUtils.phoneLookupDocId(normalizedPhone)
            val phoneLookupRef = db.collection("userLookups").document(newPhoneLookupId)
            val existingPhoneLookup = phoneLookupRef.get().await()
            val claimedUid = existingPhoneLookup.getString("uid")
            if (existingPhoneLookup.exists() && !claimedUid.isNullOrBlank() && claimedUid != uid) {
                return Result.failure(
                    IllegalStateException("This +880 mobile number is already linked to another FaizoWorld account.")
                )
            }

            if (!existingUser.exists()) {
                val createPayload = mapOf(
                    "uid" to uid,
                    "name" to trimmedName,
                    "email" to cleanEmail,
                    "phoneNumber" to normalizedPhone,
                    "avatarColorIndex" to colorIndex,
                    "phoneVerified" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                userRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "name" to trimmedName,
                    "phoneNumber" to normalizedPhone,
                    "avatarColorIndex" to colorIndex,
                    "phoneVerified" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                userRef.update(updatePayload).await()
            }

            val existingAvatarData = existingUser.getString("avatarData")?.takeIf { it.isNotBlank() }
            val existingBio = existingUser.getString("bio")?.trim()?.take(140)?.ifBlank { null }
            val existingBlocked = (existingUser.get("blockedUids") as? List<*>)
                ?.filterIsInstance<String>()
                .orEmpty()
            val existingShowOnline = existingUser.getBoolean("showOnlineStatus") ?: true

            // Sync privacy-safe phone lookup index
            val phoneHint = PhoneAndLookupUtils.formatPhoneHint(normalizedPhone)
            upsertLookupDoc(newPhoneLookupId, uid, trimmedName, phoneHint, colorIndex, existingAvatarData, existingBio)

            if (!oldPhoneNumber.isNullOrBlank() && oldPhoneNumber != normalizedPhone) {
                val oldPhoneLookupId = PhoneAndLookupUtils.phoneLookupDocId(oldPhoneNumber)
                runCatching {
                    val oldDoc = db.collection("userLookups").document(oldPhoneLookupId).get().await()
                    if (oldDoc.exists() && oldDoc.getString("uid") == uid) {
                        db.collection("userLookups").document(oldPhoneLookupId).delete().await()
                    }
                }
            }

            // Sync hashed email lookup index if email is present
            if (cleanEmail.isNotBlank()) {
                val emailLookupId = PhoneAndLookupUtils.emailLookupDocId(cleanEmail)
                upsertLookupDoc(emailLookupId, uid, trimmedName, phoneHint, colorIndex, existingAvatarData, existingBio)
            }

            if (existingUser.exists()) {
                runCatching {
                    syncMemberProfileToConversations(uid = uid, name = trimmedName, avatarData = existingAvatarData)
                }
            }

            Result.success(
                UserProfile(
                    id = uid,
                    uid = uid,
                    name = trimmedName,
                    email = cleanEmail,
                    phoneNumber = normalizedPhone,
                    avatarColorIndex = colorIndex,
                    avatarData = existingAvatarData,
                    blockedUids = existingBlocked,
                    bio = existingBio,
                    showOnlineStatus = existingShowOnline,
                    phoneVerified = true,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileAvatar(
        currentUser: UserProfile,
        avatarData: String?,
    ): Result<Unit> {
        var docPath = "users/${currentUser.uid}"
        return try {
            val uid = requireUserId()
            require(uid == currentUser.uid) { "Authenticated user mismatch." }
            val cleanAvatar = avatarData?.trim()?.takeIf { it.isNotBlank() }
            if (cleanAvatar != null) {
                require(cleanAvatar.length <= 120_000) { "Profile photo exceeds size limit." }
            }

            val previousAvatar = currentUser.avatarData?.trim()?.takeIf { it.isNotBlank() }
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val userUpdate = mapOf<String, Any>(
                "avatarData" to (cleanAvatar ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            userRef.update(userUpdate).await()

            if (previousAvatar != null && previousAvatar != cleanAvatar) {
                runCatching { ChatStorageHelper.deleteUrlIfStorage(previousAvatar) }
            }

            val phoneHint = PhoneAndLookupUtils.formatPhoneHint(currentUser.phoneNumber)
            val colorIndex = currentUser.avatarColorIndex.coerceIn(0L, 7L)
            val safeName = currentUser.name.trim().take(50).ifBlank { "FaizoWorld User" }
            val cleanBio = currentUser.bio?.trim()?.take(140)?.ifBlank { null }
            val normalizedPhone = PhoneAndLookupUtils.normalizeBdPhone(currentUser.phoneNumber)
            if (normalizedPhone != null) {
                runCatching {
                    upsertLookupDoc(
                        lookupId = PhoneAndLookupUtils.phoneLookupDocId(normalizedPhone),
                        uid = uid,
                        name = safeName,
                        phoneHint = phoneHint,
                        colorIndex = colorIndex,
                        avatarData = cleanAvatar,
                        bio = cleanBio,
                    )
                }
            }
            if (currentUser.email.isNotBlank()) {
                runCatching {
                    upsertLookupDoc(
                        lookupId = PhoneAndLookupUtils.emailLookupDocId(currentUser.email),
                        uid = uid,
                        name = safeName,
                        phoneHint = phoneHint,
                        colorIndex = colorIndex,
                        avatarData = cleanAvatar,
                        bio = cleanBio,
                    )
                }
            }

            runCatching {
                syncMemberProfileToConversations(uid = uid, name = safeName, avatarData = cleanAvatar)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBioAndOnlinePrivacy(
        currentUser: UserProfile,
        rawBio: String?,
        showOnlineStatus: Boolean,
    ): Result<Unit> {
        var docPath = "users/${currentUser.uid}"
        return try {
            val uid = requireUserId()
            require(uid == currentUser.uid) { "Authenticated user mismatch." }
            val cleanBio = rawBio?.trim()?.take(140)?.ifBlank { null }

            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.update(
                mapOf(
                    "bio" to (cleanBio ?: FieldValue.delete()),
                    "showOnlineStatus" to showOnlineStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            val phoneHint = PhoneAndLookupUtils.formatPhoneHint(currentUser.phoneNumber)
            val colorIndex = currentUser.avatarColorIndex.coerceIn(0L, 7L)
            val safeName = currentUser.name.trim().take(50).ifBlank { "FaizoWorld User" }
            val cleanAvatar = currentUser.avatarData?.trim()?.takeIf { it.isNotBlank() && it.length <= 120_000 }
            val normalizedPhone = PhoneAndLookupUtils.normalizeBdPhone(currentUser.phoneNumber)
            if (normalizedPhone != null) {
                runCatching {
                    upsertLookupDoc(
                        lookupId = PhoneAndLookupUtils.phoneLookupDocId(normalizedPhone),
                        uid = uid,
                        name = safeName,
                        phoneHint = phoneHint,
                        colorIndex = colorIndex,
                        avatarData = cleanAvatar,
                        bio = cleanBio,
                    )
                }
            }
            if (currentUser.email.isNotBlank()) {
                runCatching {
                    upsertLookupDoc(
                        lookupId = PhoneAndLookupUtils.emailLookupDocId(currentUser.email),
                        uid = uid,
                        name = safeName,
                        phoneHint = phoneHint,
                        colorIndex = colorIndex,
                        avatarData = cleanAvatar,
                        bio = cleanBio,
                    )
                }
            }
            runCatching {
                updatePresence(online = showOnlineStatus, showOnlineStatus = showOnlineStatus)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun syncMemberProfileToConversations(
        uid: String,
        name: String,
        avatarData: String?,
    ) {
        val convDocs = db.collection("conversations")
            .whereArrayContains("memberUids", uid)
            .limit(25)
            .get()
            .await()
            .documents
        convDocs.forEach { doc ->
            runCatching {
                val updates = buildMap<String, Any> {
                    put("memberNames.$uid", name.take(50).ifBlank { "Member" })
                    put("memberAvatarData.$uid", avatarData ?: FieldValue.delete())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                doc.reference.update(updates).await()
            }
        }
    }

    suspend fun setUserBlocked(
        targetUid: String,
        blocked: Boolean,
        currentBlockedUids: List<String>,
    ): Result<Unit> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            require(targetUid.isNotBlank() && targetUid != uid) { "Cannot block yourself." }
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val nextBlocked = if (blocked) {
                (currentBlockedUids + targetUid).distinct().take(100)
            } else {
                currentBlockedUids.filterNot { it == targetUid }
            }
            userRef.update(
                mapOf(
                    "blockedUids" to nextBlocked,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertDeviceToken(token: String): Result<Unit> {
        var docPath = "users/devices"
        return try {
            val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
                ?: return Result.failure(IllegalStateException("User not signed in."))
            val cleanToken = token.trim().take(512)
            require(cleanToken.isNotBlank()) { "FCM token cannot be blank." }
            val ref = db.collection("users").document(uid)
                .collection("devices").document("fcm_primary")
            docPath = ref.path
            ref.set(
                mapOf(
                    "token" to cleanToken,
                    "platform" to "android",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (auth.currentUser != null) {
                handleFirestoreError(e, OperationType.WRITE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun deleteDeviceToken(): Result<Unit> {
        var docPath = "users/devices/fcm_primary"
        return try {
            val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
                ?: return Result.success(Unit)
            val ref = db.collection("users").document(uid)
                .collection("devices").document("fcm_primary")
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (auth.currentUser != null) {
                handleFirestoreError(e, OperationType.DELETE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun deleteCurrentUserAccountData(currentUser: UserProfile): Result<Unit> {
        var docPath = "users/${currentUser.uid}"
        return try {
            val uid = requireUserId()
            require(uid == currentUser.uid) { "Authenticated user mismatch." }

            // 1. Delete devices & contacts subcollections owned by this user
            val devicesSnap = db.collection("users").document(uid).collection("devices").get().await()
            devicesSnap.documents.forEach { doc ->
                runCatching { doc.reference.delete().await() }
            }
            val contactsSnap = db.collection("users").document(uid).collection("contacts").get().await()
            contactsSnap.documents.forEach { doc ->
                runCatching { doc.reference.delete().await() }
            }

            // 2. Delete presence document
            runCatching {
                db.collection("presence").document(uid).delete().await()
            }

            // 3. Delete own phone & email lookup records
            val normalizedPhone = PhoneAndLookupUtils.normalizeBdPhone(currentUser.phoneNumber)
            if (normalizedPhone != null) {
                val phoneLookupId = PhoneAndLookupUtils.phoneLookupDocId(normalizedPhone)
                runCatching {
                    val snap = db.collection("userLookups").document(phoneLookupId).get().await()
                    if (snap.exists() && snap.getString("uid") == uid) {
                        snap.reference.delete().await()
                    }
                }
            }
            if (currentUser.email.isNotBlank()) {
                val emailLookupId = PhoneAndLookupUtils.emailLookupDocId(currentUser.email)
                runCatching {
                    val snap = db.collection("userLookups").document(emailLookupId).get().await()
                    if (snap.exists() && snap.getString("uid") == uid) {
                        snap.reference.delete().await()
                    }
                }
            }

            // 4. Clean up Storage profile avatar if stored in Firebase Storage
            ChatStorageHelper.deleteUrlIfStorage(currentUser.avatarData)

            // 5. Delete root user profile document
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.delete().await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun upsertLookupDoc(
        lookupId: String,
        uid: String,
        name: String,
        phoneHint: String,
        colorIndex: Long,
        avatarData: String? = null,
        bio: String? = null,
    ) {
        val cleanBio = bio?.trim()?.take(140)?.ifBlank { null }
        val lookupRef = db.collection("userLookups").document(lookupId)
        val snap = lookupRef.get().await()
        if (!snap.exists()) {
            val payload = buildMap<String, Any> {
                put("uid", uid)
                put("name", name)
                put("phoneHint", phoneHint)
                put("avatarColorIndex", colorIndex)
                if (!avatarData.isNullOrBlank() && avatarData.length <= 120_000) {
                    put("avatarData", avatarData)
                }
                if (cleanBio != null) {
                    put("bio", cleanBio)
                }
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            lookupRef.set(payload).await()
        } else if (snap.getString("uid") == uid) {
            val updatePayload = buildMap<String, Any> {
                put("name", name)
                put("phoneHint", phoneHint)
                put("avatarColorIndex", colorIndex)
                put(
                    "avatarData",
                    if (!avatarData.isNullOrBlank() && avatarData.length <= 120_000) avatarData
                    else FieldValue.delete(),
                )
                put("bio", cleanBio ?: FieldValue.delete())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            lookupRef.update(updatePayload).await()
        }
    }

    suspend fun findUserByQuery(rawQuery: String): Result<UserLookup?> {
        var docPath = "userLookups"
        return try {
            requireUserId()
            val trimmed = rawQuery.trim()
            require(trimmed.isNotBlank()) { "Enter a +880 phone number or email address." }

            val lookupId = when {
                PhoneAndLookupUtils.isValidEmail(trimmed) ->
                    PhoneAndLookupUtils.emailLookupDocId(trimmed)
                else -> {
                    val normalizedPhone = PhoneAndLookupUtils.normalizeBdPhone(trimmed)
                        ?: throw IllegalArgumentException(
                            "Enter a valid Bangladeshi phone (+8801XXXXXXXXX) or email."
                        )
                    PhoneAndLookupUtils.phoneLookupDocId(normalizedPhone)
                }
            }

            val ref = db.collection("userLookups").document(lookupId)
            docPath = ref.path
            val snap = ref.get().await()
            val lookup = if (snap.exists()) {
                snap.toObject(UserLookup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            Result.success(lookup)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun findUserByLookupId(lookupId: String): Result<UserLookup?> {
        var docPath = "userLookups"
        return try {
            requireUserId()
            val cleanId = lookupId.trim()
            require(cleanId.length in 3..128 && cleanId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "Invalid QR user identifier."
            }
            val ref = db.collection("userLookups").document(cleanId)
            docPath = ref.path
            val snap = ref.get().await()
            val lookup = if (snap.exists()) {
                snap.toObject(UserLookup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            Result.success(lookup)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    fun observeContacts(userId: String): Flow<List<ContactEntry>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/contacts"
        emitAll(
            db.collection("users").document(userId).collection("contacts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ContactEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveContact(target: UserLookup): Result<Unit> {
        var docPath = "users/contacts"
        return try {
            val uid = requireUserId()
            require(target.uid.isNotBlank() && target.uid != uid) { "Cannot add yourself as a contact." }
            val ref = db.collection("users").document(uid).collection("contacts").document(target.uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = buildMap<String, Any> {
                    put("contactUid", target.uid)
                    put("name", target.name.take(50).ifBlank { "FaizoWorld User" })
                    put("phoneHint", target.phoneHint.take(24).ifBlank { "+880••••" })
                    put("avatarColorIndex", target.avatarColorIndex.coerceIn(0L, 7L))
                    if (!target.avatarData.isNullOrBlank() && target.avatarData.length <= 120_000) {
                        put("avatarData", target.avatarData)
                    }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    put("name", target.name.take(50).ifBlank { "FaizoWorld User" })
                    put("phoneHint", target.phoneHint.take(24).ifBlank { "+880••••" })
                    put("avatarColorIndex", target.avatarColorIndex.coerceIn(0L, 7L))
                    put(
                        "avatarData",
                        if (!target.avatarData.isNullOrBlank() && target.avatarData.length <= 120_000) target.avatarData
                        else FieldValue.delete(),
                    )
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteContact(contactUid: String): Result<Unit> {
        var docPath = "users/contacts"
        return try {
            val uid = requireUserId()
            require(contactUid.isNotBlank()) { "Invalid contact." }
            val ref = db.collection("users").document(uid).collection("contacts").document(contactUid)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "conversations"
        emitAll(
            db.collection("conversations")
                .whereArrayContains("memberUids", userId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(isPendingSync = doc.metadata.hasPendingWrites())
                    }.sortedByDescending { conv ->
                        (conv.lastMessageAt ?: conv.createdAt ?: Timestamp(0, 0)).toDate().time
                    }
                }
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun searchConversations(
        userId: String,
        rawQuery: String,
    ): Result<List<ConversationSearchMatch>> {
        var currentPath = "conversations"
        return try {
            val uid = requireUserId()
            require(userId == uid) { "Authenticated user mismatch." }
            val trimmed = rawQuery.trim()
            if (trimmed.isBlank()) {
                return Result.success(emptyList())
            }

            // 1. Query ALL conversations for this user from Firestore (with offline cache fallback)
            val convSnapshot = db.collection("conversations")
                .whereArrayContains("memberUids", uid)
                .getWithCacheFallback()

            val conversations = convSnapshot
                .toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { conv ->
                    (conv.lastMessageAt ?: conv.createdAt ?: Timestamp(0, 0)).toDate().time
                }

            val nowMillis = System.currentTimeMillis()

            // 2. Search across conversation metadata AND message subcollections in parallel batches
            val matches = coroutineScope {
                conversations.chunked(15).flatMap { batch ->
                    batch.map { conv ->
                        async {
                            val metadataMatch = matchConversationMetadata(conv, uid, trimmed)
                            val msgPath = "conversations/${conv.id}/messages"
                            currentPath = msgPath
                            val msgSnapshot = try {
                                db.collection("conversations")
                                    .document(conv.id)
                                    .collection("messages")
                                    .whereArrayContains("memberUids", uid)
                                    .limit(300)
                                    .getWithCacheFallback()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                handleFirestoreError(e, OperationType.LIST, msgPath)
                                throw e
                            }

                            val clearedMs = conv.clearedAtMillisFor(uid)
                            val messages = msgSnapshot
                                .toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                .sortedByDescending { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
                                .filter { msg ->
                                    val msgMs = msg.createdAt?.toDate()?.time
                                    (clearedMs == null || msgMs == null || msgMs > clearedMs) &&
                                        !(msg.isTemporaryNote() && msg.isExpired(nowMillis))
                                }

                            val matchedMessages = messages.filter { msg ->
                                matchesSearchKeywords(msg.text, trimmed) ||
                                    matchesSearchKeywords(msg.senderName, trimmed) ||
                                    matchesSearchKeywords(msg.replyToSnippet.orEmpty(), trimmed)
                            }.take(20)

                            val topMessage = matchedMessages.firstOrNull()
                            if (metadataMatch != null || topMessage != null) {
                                ConversationSearchMatch(
                                    conversation = conv,
                                    matchedMessageSnippet = topMessage?.let { msg ->
                                        val prefix = if (msg.senderId == uid) "You" else msg.senderName.ifBlank { "Member" }
                                        "$prefix: ${msg.text}"
                                    } ?: metadataMatch?.matchedMessageSnippet,
                                    matchedParticipantName = metadataMatch?.matchedParticipantName,
                                    matchedMessages = matchedMessages,
                                )
                            } else {
                                null
                            }
                        }
                    }.awaitAll().filterNotNull()
                }
            }

            Result.success(matches)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, currentPath)
            Result.failure(e)
        }
    }

    fun observeConversation(conversationId: String, currentUserId: String): Flow<Conversation?> = flow {
        require(conversationId.isNotBlank() && currentUserId.isNotBlank())
        val path = "conversations/$conversationId"
        emitAll(
            db.collection("conversations").document(conversationId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getOrCreateDirectConversation(
        currentUser: UserProfile,
        target: UserLookup,
    ): Result<String> {
        var docPath = "conversations"
        return try {
            val uid = requireUserId()
            require(target.uid.isNotBlank() && target.uid != uid) { "Select another FaizoWorld user to chat." }
            saveContact(target)

            val convId = PhoneAndLookupUtils.directConversationId(uid, target.uid)
            val convRef = db.collection("conversations").document(convId)
            docPath = convRef.path
            val existing = convRef.get().await()
            if (!existing.exists()) {
                val members = listOf(uid, target.uid).sorted()
                val memberNames = mapOf(
                    uid to currentUser.name.take(50).ifBlank { "You" },
                    target.uid to target.name.take(50).ifBlank { "Friend" },
                )
                val memberColors = mapOf(
                    uid to currentUser.avatarColorIndex.coerceIn(0L, 7L),
                    target.uid to target.avatarColorIndex.coerceIn(0L, 7L),
                )
                val memberAvatars = buildMap<String, String> {
                    currentUser.avatarData?.takeIf { it.isNotBlank() && it.length <= 120_000 }?.let { put(uid, it) }
                    target.avatarData?.takeIf { it.isNotBlank() && it.length <= 120_000 }?.let { put(target.uid, it) }
                }
                val unreadCounts = mapOf(
                    uid to 0L,
                    target.uid to 0L,
                )
                val convPayload = buildMap<String, Any> {
                    put("type", "direct")
                    put("title", "")
                    put("memberUids", members)
                    put("memberNames", memberNames)
                    put("memberColorIndices", memberColors)
                    if (memberAvatars.isNotEmpty()) put("memberAvatarData", memberAvatars)
                    put("lastMessageText", "Started a new conversation")
                    put("lastMessageType", MessageType.TEXT.raw)
                    put("lastMessageSenderId", uid)
                    put("lastMessageAt", FieldValue.serverTimestamp())
                    put("unreadCounts", unreadCounts)
                    put("createdBy", uid)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                convRef.set(convPayload).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createGroupConversation(
        currentUser: UserProfile,
        groupTitle: String,
        selectedContacts: List<ContactEntry>,
    ): Result<String> {
        var docPath = "conversations"
        return try {
            val uid = requireUserId()
            val trimmedTitle = groupTitle.trim()
            require(trimmedTitle.length in 1..60) { "Group name must be 1 to 60 characters." }
            require(selectedContacts.isNotEmpty()) { "Select at least 1 friend to create a group." }

            val convId = "group_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val convRef = db.collection("conversations").document(convId)
            docPath = convRef.path

            val memberUids = (listOf(uid) + selectedContacts.map { it.contactUid }).distinct().take(25)
            val memberNames = buildMap {
                put(uid, currentUser.name.take(50).ifBlank { "You" })
                selectedContacts.forEach { put(it.contactUid, it.name.take(50).ifBlank { "Friend" }) }
            }
            val memberColors = buildMap {
                put(uid, currentUser.avatarColorIndex.coerceIn(0L, 7L))
                selectedContacts.forEach { put(it.contactUid, it.avatarColorIndex.coerceIn(0L, 7L)) }
            }
            val memberAvatars = buildMap<String, String> {
                currentUser.avatarData?.takeIf { it.isNotBlank() && it.length <= 120_000 }?.let { put(uid, it) }
                selectedContacts.forEach { entry ->
                    entry.avatarData?.takeIf { it.isNotBlank() && it.length <= 120_000 }?.let { put(entry.contactUid, it) }
                }
            }
            val unreadCounts = memberUids.associateWith { memberUid ->
                if (memberUid == uid) 0L else 1L
            }

            val groupPayload = buildMap<String, Any> {
                put("type", "group")
                put("title", trimmedTitle)
                put("memberUids", memberUids)
                put("memberNames", memberNames)
                put("memberColorIndices", memberColors)
                if (memberAvatars.isNotEmpty()) put("memberAvatarData", memberAvatars)
                put("lastMessageText", "${currentUser.name.ifBlank { "Someone" }} created group \"$trimmedTitle\"")
                put("lastMessageType", MessageType.TEXT.raw)
                put("lastMessageSenderId", uid)
                put("lastMessageAt", FieldValue.serverTimestamp())
                put("unreadCounts", unreadCounts)
                put("createdBy", uid)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            convRef.set(groupPayload).await()

            // Create initial welcome message after parent conversation exists
            val welcomeText = "Assalamu Alaikum! Welcome to $trimmedTitle on FaizoWorld."
            val senderDisplayName = currentUser.name.take(50).ifBlank { "Member" }
            val msgRef = convRef.collection("messages").document()
            msgRef.set(
                mapOf(
                    "conversationId" to convId,
                    "senderId" to uid,
                    "senderName" to senderDisplayName,
                    "text" to welcomeText,
                    "memberUids" to memberUids,
                    "reactions" to emptyMap<String, String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeMessages(conversationId: String, currentUserId: String): Flow<List<ChatMessage>> = flow {
        require(conversationId.isNotBlank() && currentUserId.isNotBlank())
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots(MetadataChanges.INCLUDE)
                .conflate()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(isPendingSync = doc.metadata.hasPendingWrites())
                    }.sortedWith(
                        compareBy<ChatMessage>(
                            { it.createdAt?.seconds ?: (Long.MAX_VALUE / 2L) },
                            { it.createdAt?.nanoseconds ?: 0 },
                            { it.id },
                        ),
                    )
                }
                .distinctUntilChanged()
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendScheduledMessage(
        conversationId: String,
        senderName: String,
        rawText: String,
        clientMessageId: String,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("conversations").document(conversationId)
            val snap = runCatching {
                withTimeoutOrNull(3_000L) { convRef.get().await() }
            }.getOrNull()?.takeIf { it.exists() }
                ?: convRef.get(Source.CACHE).await()
            val conversation = snap.toObject(Conversation::class.java)
                ?: return Result.failure(IllegalStateException("Conversation no longer exists."))
            if (uid !in conversation.memberUids) {
                return Result.failure(IllegalStateException("Not a member of this conversation."))
            }
            sendMessage(
                conversation = conversation,
                senderName = senderName,
                rawText = rawText,
                messageType = MessageType.TEXT,
                clientMessageId = clientMessageId,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversation: Conversation,
        senderName: String,
        rawText: String,
        messageType: MessageType = MessageType.TEXT,
        mediaData: String? = null,
        mediaDurationSec: Long? = null,
        fileName: String? = null,
        fileSizeBytes: Long? = null,
        replyToMessage: ChatMessage? = null,
        ttlSeconds: Long? = null,
        clientMessageId: String? = null,
    ): Result<Unit> {
        var docPath = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            val trimmed = rawText.trim()
            require(trimmed.length in 1..1000) { "Message must be between 1 and 1000 characters." }
            if (mediaData != null) {
                require(mediaData.length <= 550_000) { "Media attachment exceeds size limit." }
            }
            val cleanFileName = fileName?.trim()?.take(140)?.ifBlank { null }
            val cleanFileSize = fileSizeBytes?.coerceIn(0L, 104_857_600L)
            if (ttlSeconds != null) {
                require(ttlSeconds in 10L..86400L) { "Temporary note duration out of range." }
            }

            val convRef = db.collection("conversations").document(conversation.id)
            val cleanClientId = clientMessageId?.trim()
                ?.takeIf { it.isNotBlank() && it.length <= 128 && it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }
            val msgRef = if (cleanClientId != null) {
                convRef.collection("messages").document(cleanClientId)
            } else {
                convRef.collection("messages").document()
            }
            docPath = msgRef.path

            if (cleanClientId != null) {
                val alreadyCachedLocally = runCatching {
                    msgRef.get(Source.CACHE).await().exists()
                }.getOrDefault(false)
                if (alreadyCachedLocally) {
                    return Result.success(Unit)
                }
                val alreadyOnServer = runCatching {
                    withTimeoutOrNull(1_500L) { msgRef.get(Source.SERVER).await().exists() } == true
                }.getOrDefault(false)
                if (alreadyOnServer) {
                    return Result.success(Unit)
                }
            }

            val nextUnread = conversation.memberUids.associateWith { memberUid ->
                if (memberUid == uid) 0L
                else ((conversation.unreadCounts[memberUid] as? Number)?.toLong() ?: 0L) + 1L
            }

            val previewText = when (messageType) {
                MessageType.IMAGE -> if (trimmed == "Shared a photo") "📷 Photo" else "📷 $trimmed"
                MessageType.VOICE -> "🎤 $trimmed"
                MessageType.VIDEO -> "🎥 ${cleanFileName?.take(60) ?: trimmed}"
                MessageType.FILE -> "📎 ${cleanFileName?.take(60) ?: trimmed}"
                MessageType.TEMP_NOTE -> "⏳ Quiet note"
                MessageType.CALL_LOG -> "📞 $trimmed"
                MessageType.POLL -> "📊 $trimmed"
                MessageType.GAME -> "🎮 Tic-Tac-Toe"
                MessageType.COUNTDOWN -> "⏳ $trimmed"
                MessageType.TEXT -> trimmed
            }.take(500)

            val safeSenderName = senderName.trim().take(50).ifBlank { "Member" }
            val safeReplyMsgId = replyToMessage?.id?.take(128)?.ifBlank { null }
            val safeReplySender = replyToMessage?.senderName?.take(50)?.ifBlank { null }
            val safeReplySnippet = replyToMessage?.text?.take(160)?.ifBlank { null }
            val safeMediaDuration = mediaDurationSec?.coerceIn(0L, 86400L)

            val msgPayload = mapOf<String, Any?>(
                "conversationId" to conversation.id,
                "senderId" to uid,
                "senderName" to safeSenderName,
                "text" to trimmed,
                "messageType" to messageType.raw,
                "mediaData" to mediaData,
                "mediaDurationSec" to safeMediaDuration,
                "fileName" to cleanFileName,
                "fileSizeBytes" to cleanFileSize,
                "replyToMessageId" to safeReplyMsgId,
                "replyToSenderName" to safeReplySender,
                "replyToSnippet" to safeReplySnippet,
                "ttlSeconds" to ttlSeconds,
                "memberUids" to conversation.memberUids,
                "reactions" to emptyMap<String, String>(),
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val convUpdatePayload = buildMap<String, Any> {
                put("lastMessageText", previewText)
                put("lastMessageType", messageType.raw)
                put("lastMessageSenderId", uid)
                put("lastMessageAt", FieldValue.serverTimestamp())
                put("unreadCounts", nextUnread)
                put("updatedAt", FieldValue.serverTimestamp())
                if (conversation.typingUpdatedAt.containsKey(uid)) {
                    put("typingUpdatedAt.$uid", FieldValue.delete())
                }
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(convRef, convUpdatePayload)
            val syncedOnServer = withTimeoutOrNull(OFFLINE_QUEUE_WRITE_WAIT_MS) {
                batch.commit().await()
                true
            } == true
            if (syncedOnServer) {
                Result.success(Unit)
            } else {
                val queuedOffline = runCatching {
                    msgRef.get(Source.CACHE).await().exists()
                }.getOrDefault(false)
                if (queuedOffline) {
                    Result.success(Unit)
                } else {
                    Result.failure(
                        IllegalStateException("Message could not be queued offline. Tap Retry.")
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun editMessage(
        conversation: Conversation,
        message: ChatMessage,
        newText: String,
    ): Result<Unit> {
        val docPath = "conversations/${conversation.id}/messages/${message.id}"
        return try {
            val uid = requireUserId()
            require(message.senderId == uid) { "Only the sender can edit a message." }
            require(message.canEdit(uid)) { "Only text or focus notes can be edited." }
            val trimmed = newText.trim()
            require(trimmed.length in 1..1000) { "Message must be between 1 and 1000 characters." }

            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document(message.id)
            val batch = db.batch()
            batch.update(
                msgRef,
                mapOf(
                    "text" to trimmed,
                    "editedAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (conversation.lastMessageSenderId == uid && conversation.lastMessageText == message.text.take(500)) {
                val convUpdates = buildMap<String, Any> {
                    put("lastMessageText", trimmed.take(500))
                    if (conversation.anchorMessageId == message.id) {
                        put("anchorText", trimmed.take(240))
                    }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.update(convRef, convUpdates)
            } else if (conversation.lastMessageSenderId == uid && conversation.anchorMessageId == message.id) {
                batch.update(
                    convRef,
                    mapOf(
                        "anchorText" to trimmed.take(240),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            awaitWriteOrQueuedOffline { batch.commit().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun forwardMessage(
        sourceMessage: ChatMessage,
        targetConversation: Conversation,
        senderName: String,
    ): Result<Unit> {
        var docPath = "conversations/${targetConversation.id}/messages"
        return try {
            val uid = requireUserId()
            val msgType = sourceMessage.resolvedType()
            val trimmedText = sourceMessage.text.trim().take(1000).ifBlank { "Forwarded message" }
            val forwardedOrigin = sourceMessage.forwardedFromName?.take(50)?.ifBlank { null }
                ?: sourceMessage.senderName.trim().take(50).ifBlank { "Member" }

            val convRef = db.collection("conversations").document(targetConversation.id)
            val msgRef = convRef.collection("messages").document()
            docPath = msgRef.path

            val nextUnread = targetConversation.memberUids.associateWith { memberUid ->
                if (memberUid == uid) 0L
                else ((targetConversation.unreadCounts[memberUid] as? Number)?.toLong() ?: 0L) + 1L
            }

            val previewText = when (msgType) {
                MessageType.IMAGE -> "↪ 📷 $trimmedText"
                MessageType.VOICE -> "↪ 🎤 $trimmedText"
                MessageType.VIDEO -> "↪ 🎥 ${sourceMessage.fileName?.take(60) ?: trimmedText}"
                MessageType.FILE -> "↪ 📎 ${sourceMessage.fileName?.take(60) ?: trimmedText}"
                else -> "↪ $trimmedText"
            }.take(500)

            val forwardedType = when (msgType) {
                MessageType.IMAGE, MessageType.VOICE, MessageType.VIDEO, MessageType.FILE -> msgType.raw
                else -> MessageType.TEXT.raw
            }
            val safeSenderName = senderName.trim().take(50).ifBlank { "Member" }
            val cleanFileName = sourceMessage.fileName?.trim()?.take(140)?.ifBlank { null }
            val cleanFileSize = sourceMessage.fileSizeBytes?.coerceIn(0L, 104_857_600L)

            val payload = mapOf<String, Any?>(
                "conversationId" to targetConversation.id,
                "senderId" to uid,
                "senderName" to safeSenderName,
                "text" to trimmedText,
                "messageType" to forwardedType,
                "mediaData" to sourceMessage.mediaData,
                "mediaDurationSec" to sourceMessage.mediaDurationSec,
                "fileName" to cleanFileName,
                "fileSizeBytes" to cleanFileSize,
                "forwardedFromName" to forwardedOrigin,
                "memberUids" to targetConversation.memberUids,
                "reactions" to emptyMap<String, String>(),
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val convUpdates = buildMap<String, Any> {
                put("lastMessageText", previewText)
                put("lastMessageType", forwardedType)
                put("lastMessageSenderId", uid)
                put("lastMessageAt", FieldValue.serverTimestamp())
                put("unreadCounts", nextUnread)
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(msgRef, payload)
            batch.update(convRef, convUpdates)
            awaitWriteOrQueuedOffline { batch.commit().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(conversationId: String, messageId: String): Result<Unit> {
        val docPath = "conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            awaitWriteOrQueuedOffline {
                db.collection("conversations")
                    .document(conversationId)
                    .collection("messages")
                    .document(messageId)
                    .delete()
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMessageAndSyncPreview(
        conversation: Conversation,
        message: ChatMessage,
        isLatestMessage: Boolean,
        fallbackPreviousMessage: ChatMessage?,
    ): Result<Unit> {
        val docPath = "conversations/${conversation.id}/messages/${message.id}"
        return try {
            val uid = requireUserId()
            require(message.senderId == uid) { "Only the sender can delete this message." }

            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document(message.id)
            val batch = db.batch()
            batch.delete(msgRef)

            val isPinnedAnchor = conversation.anchorMessageId == message.id
            val canUseAction10 = conversation.lastMessageSenderId == uid
            if (canUseAction10 && (isLatestMessage || isPinnedAnchor)) {
                val convUpdates = buildMap<String, Any> {
                    if (isLatestMessage) {
                        val nextPreview = fallbackPreviousMessage?.let { previewSnippetFor(it) } ?: "Message deleted"
                        val nextType = fallbackPreviousMessage?.resolvedType()?.raw ?: MessageType.TEXT.raw
                        val nextSender = fallbackPreviousMessage?.senderId?.take(128)?.ifBlank { uid } ?: uid
                        put("lastMessageText", nextPreview)
                        put("lastMessageType", nextType)
                        put("lastMessageSenderId", nextSender)
                    }
                    if (isPinnedAnchor) {
                        put("anchorMessageId", FieldValue.delete())
                        put("anchorText", FieldValue.delete())
                        put("anchorAuthorName", FieldValue.delete())
                    }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.update(convRef, convUpdates)
            } else if (isPinnedAnchor) {
                // Action 5 allows any conversation member to clear the pinned anchor
                batch.update(
                    convRef,
                    mapOf(
                        "anchorMessageId" to FieldValue.delete(),
                        "anchorText" to FieldValue.delete(),
                        "anchorAuthorName" to FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            awaitWriteOrQueuedOffline { batch.commit().await() }
            ChatStorageHelper.deleteUrlIfStorage(message.mediaData)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearConversationForMe(conversationId: String): Result<Unit> {
        val docPath = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            awaitWriteOrQueuedOffline {
                db.collection("conversations")
                    .document(conversationId)
                    .update(
                        mapOf(
                            "clearedAt.$uid" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleArchiveConversation(
        conversationId: String,
        archived: Boolean,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            awaitWriteOrQueuedOffline {
                db.collection("conversations").document(conversationId)
                    .update(
                        mapOf(
                            "archivedBy.$uid" to (if (archived) true else FieldValue.delete()),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleMuteConversation(
        conversationId: String,
        muted: Boolean,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            awaitWriteOrQueuedOffline {
                db.collection("conversations").document(conversationId)
                    .update(
                        mapOf(
                            "mutedBy.$uid" to (if (muted) true else FieldValue.delete()),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(conversation: Conversation): Result<Unit> {
        val docPath = "conversations/${conversation.id}"
        return try {
            val uid = requireUserId()
            val lastMsgMillis = conversation.lastMessageAt?.toDate()?.time ?: 0L
            val myLastReadMillis = conversation.lastReadAt[uid]?.toDate()?.time ?: 0L
            val needsReadUpdate = conversation.unreadFor(uid) > 0 ||
                (lastMsgMillis > 0L && myLastReadMillis < lastMsgMillis)
            if (!needsReadUpdate) return Result.success(Unit)
            awaitWriteOrQueuedOffline {
                db.collection("conversations").document(conversation.id)
                    .update(
                        mapOf(
                            "unreadCounts.$uid" to 0L,
                            "lastReadAt.$uid" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateConversationMood(conversationId: String, mood: ChatMood): Result<Unit> {
        val docPath = "conversations/$conversationId"
        return try {
            requireUserId()
            awaitWriteOrQueuedOffline {
                db.collection("conversations").document(conversationId)
                    .update(
                        mapOf(
                            "moodTheme" to mood.key,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateThreadAnchor(
        conversationId: String,
        anchorMessageId: String,
        anchorText: String,
        anchorAuthorName: String,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId"
        return try {
            requireUserId()
            awaitWriteOrQueuedOffline {
                db.collection("conversations").document(conversationId)
                    .update(
                        mapOf(
                            "anchorMessageId" to anchorMessageId.trim().take(128),
                            "anchorText" to anchorText.trim().take(240),
                            "anchorAuthorName" to anchorAuthorName.trim().take(50),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTypingStatus(
        conversationId: String,
        isTyping: Boolean,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId"
        return try {
            val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
                ?: return if (!isTyping) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException("User must be signed in before updating typing status."))
                }

            val value: Any = if (isTyping) FieldValue.serverTimestamp() else FieldValue.delete()
            awaitWriteOrQueuedOffline(1_500L) {
                db.collection("conversations")
                    .document(conversationId)
                    .update(mapOf("typingUpdatedAt.$uid" to value))
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (auth.currentUser != null) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            }
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(
        conversationId: String,
        messageId: String,
        emoji: String,
        currentUserReaction: String?,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            require(emoji.isNotBlank() && emoji.length <= 16)
            val nextEmoji = if (currentUserReaction == emoji) null else emoji
            val value: Any = nextEmoji ?: FieldValue.delete()
            awaitWriteOrQueuedOffline {
                db.collection("conversations")
                    .document(conversationId)
                    .collection("messages")
                    .document(messageId)
                    .update(mapOf("reactions.$uid" to value))
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendPollMessage(
        conversation: Conversation,
        senderName: String,
        question: String,
        options: List<String>,
    ): Result<Unit> {
        var docPath = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanQuestion = question.trim().take(200)
            require(cleanQuestion.isNotBlank()) { "Poll question cannot be blank." }
            val cleanOptions = options.map { it.trim().take(80) }.filter { it.isNotBlank() }.take(6)
            require(cleanOptions.size in 2..6) { "Polls must have between 2 and 6 options." }

            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()
            docPath = msgRef.path

            val nextUnread = conversation.memberUids.associateWith { memberUid ->
                if (memberUid == uid) 0L
                else ((conversation.unreadCounts[memberUid] as? Number)?.toLong() ?: 0L) + 1L
            }
            val safeSenderName = senderName.trim().take(50).ifBlank { "Member" }

            val msgPayload = mapOf(
                "conversationId" to conversation.id,
                "senderId" to uid,
                "senderName" to safeSenderName,
                "text" to cleanQuestion,
                "messageType" to MessageType.POLL.raw,
                "pollOptions" to cleanOptions,
                "pollVotes" to emptyMap<String, Long>(),
                "memberUids" to conversation.memberUids,
                "reactions" to emptyMap<String, String>(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            val convUpdatePayload = buildMap<String, Any> {
                put("lastMessageText", "📊 $cleanQuestion".take(500))
                put("lastMessageType", MessageType.POLL.raw)
                put("lastMessageSenderId", uid)
                put("lastMessageAt", FieldValue.serverTimestamp())
                put("unreadCounts", nextUnread)
                put("updatedAt", FieldValue.serverTimestamp())
                if (conversation.typingUpdatedAt.containsKey(uid)) {
                    put("typingUpdatedAt.$uid", FieldValue.delete())
                }
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(convRef, convUpdatePayload)
            awaitWriteOrQueuedOffline { batch.commit().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun voteOnPoll(
        conversationId: String,
        message: ChatMessage,
        optionIndex: Int?,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            require(message.isPoll()) { "Message is not an active poll." }
            if (optionIndex != null) {
                require(optionIndex in message.pollOptions.indices) { "Invalid poll option selected." }
            }
            val value: Any = optionIndex?.toLong() ?: FieldValue.delete()
            awaitWriteOrQueuedOffline {
                db.collection("conversations")
                    .document(conversationId)
                    .collection("messages")
                    .document(message.id)
                    .update(mapOf("pollVotes.$uid" to value))
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendCountdownMessage(
        conversation: Conversation,
        senderName: String,
        eventTitle: String,
        targetMillis: Long,
        emoji: String = "⏳",
    ): Result<Unit> {
        var docPath = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanTitle = eventTitle.trim().take(120)
            require(cleanTitle.isNotBlank()) { "Event name cannot be blank." }
            require(targetMillis in 946_684_800_000L..4_102_444_800_000L) {
                "Countdown date must be between 2000 and 2100."
            }
            val cleanEmoji = emoji.trim().take(16).ifBlank { "⏳" }

            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()
            docPath = msgRef.path

            val nextUnread = conversation.memberUids.associateWith { memberUid ->
                if (memberUid == uid) 0L
                else ((conversation.unreadCounts[memberUid] as? Number)?.toLong() ?: 0L) + 1L
            }
            val safeSenderName = senderName.trim().take(50).ifBlank { "Member" }

            val msgPayload = mapOf(
                "conversationId" to conversation.id,
                "senderId" to uid,
                "senderName" to safeSenderName,
                "text" to cleanTitle,
                "messageType" to MessageType.COUNTDOWN.raw,
                "countdownTargetMillis" to targetMillis,
                "countdownEmoji" to cleanEmoji,
                "memberUids" to conversation.memberUids,
                "reactions" to emptyMap<String, String>(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            val convUpdatePayload = buildMap<String, Any> {
                put("lastMessageText", "$cleanEmoji $cleanTitle".take(500))
                put("lastMessageType", MessageType.COUNTDOWN.raw)
                put("lastMessageSenderId", uid)
                put("lastMessageAt", FieldValue.serverTimestamp())
                put("unreadCounts", nextUnread)
                put("updatedAt", FieldValue.serverTimestamp())
                if (conversation.typingUpdatedAt.containsKey(uid)) {
                    put("typingUpdatedAt.$uid", FieldValue.delete())
                }
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(convRef, convUpdatePayload)
            awaitWriteOrQueuedOffline { batch.commit().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendTicTacToeGame(
        conversation: Conversation,
        senderName: String,
    ): Result<Unit> {
        var docPath = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()
            docPath = msgRef.path

            val nextUnread = conversation.memberUids.associateWith { memberUid ->
                if (memberUid == uid) 0L
                else ((conversation.unreadCounts[memberUid] as? Number)?.toLong() ?: 0L) + 1L
            }
            val safeSenderName = senderName.trim().take(50).ifBlank { "Member" }
            val prefilledOUid = if (!conversation.isGroup() && conversation.memberUids.size == 2) {
                conversation.memberUids.firstOrNull { it != uid }.orEmpty()
            } else {
                ""
            }

            val msgPayload = mapOf(
                "conversationId" to conversation.id,
                "senderId" to uid,
                "senderName" to safeSenderName,
                "text" to "🎮 Tic-Tac-Toe",
                "messageType" to MessageType.GAME.raw,
                "gameBoard" to com.example.ui.components.TicTacToeLogic.EMPTY_BOARD,
                "gameXUid" to uid,
                "gameOUid" to prefilledOUid,
                "gameTurn" to "X",
                "gameWinner" to "",
                "memberUids" to conversation.memberUids,
                "reactions" to emptyMap<String, String>(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            val convUpdatePayload = buildMap<String, Any> {
                put("lastMessageText", "🎮 Tic-Tac-Toe")
                put("lastMessageType", MessageType.GAME.raw)
                put("lastMessageSenderId", uid)
                put("lastMessageAt", FieldValue.serverTimestamp())
                put("unreadCounts", nextUnread)
                put("updatedAt", FieldValue.serverTimestamp())
                if (conversation.typingUpdatedAt.containsKey(uid)) {
                    put("typingUpdatedAt.$uid", FieldValue.delete())
                }
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(convRef, convUpdatePayload)
            withTimeout(10_000L) { batch.commit().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun makeTicTacToeMove(
        conversationId: String,
        message: ChatMessage,
        cellIndex: Int,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            require(message.isTicTacToeGame()) { "Message is not a Tic-Tac-Toe game." }
            val outcome = com.example.ui.components.TicTacToeLogic.applyMove(
                board = message.gameBoard ?: com.example.ui.components.TicTacToeLogic.EMPTY_BOARD,
                cellIndex = cellIndex,
                currentTurn = message.gameTurn.orEmpty(),
                currentUid = uid,
                gameXUid = message.gameXUid.orEmpty(),
                gameOUid = message.gameOUid.orEmpty(),
            ) ?: error("Not your turn or invalid square.")

            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(message.id)
                .update(
                    mapOf(
                        "gameBoard" to outcome.board,
                        "gameOUid" to outcome.gameOUid,
                        "gameTurn" to outcome.nextTurn,
                        "gameWinner" to outcome.winner,
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendConnectFourGame(
        conversation: Conversation,
        senderName: String,
    ): Result<Unit> {
        var docPath = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()
            docPath = msgRef.path

            val nextUnread = conversation.memberUids.associateWith { memberUid ->
                if (memberUid == uid) 0L
                else ((conversation.unreadCounts[memberUid] as? Number)?.toLong() ?: 0L) + 1L
            }
            val safeSenderName = senderName.trim().take(50).ifBlank { "Member" }
            val prefilledOUid = if (!conversation.isGroup() && conversation.memberUids.size == 2) {
                conversation.memberUids.firstOrNull { it != uid }.orEmpty()
            } else {
                ""
            }

            val msgPayload = mapOf(
                "conversationId" to conversation.id,
                "senderId" to uid,
                "senderName" to safeSenderName,
                "text" to "🔴 Connect Four",
                "messageType" to MessageType.GAME.raw,
                "gameKind" to "connect4",
                "gameBoard" to com.example.ui.components.ConnectFourLogic.EMPTY_BOARD,
                "gameXUid" to uid,
                "gameOUid" to prefilledOUid,
                "gameTurn" to "X",
                "gameWinner" to "",
                "memberUids" to conversation.memberUids,
                "reactions" to emptyMap<String, String>(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            val convUpdatePayload = buildMap<String, Any> {
                put("lastMessageText", "🔴 Connect Four")
                put("lastMessageType", MessageType.GAME.raw)
                put("lastMessageSenderId", uid)
                put("lastMessageAt", FieldValue.serverTimestamp())
                put("unreadCounts", nextUnread)
                put("updatedAt", FieldValue.serverTimestamp())
                if (conversation.typingUpdatedAt.containsKey(uid)) {
                    put("typingUpdatedAt.$uid", FieldValue.delete())
                }
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(convRef, convUpdatePayload)
            withTimeout(10_000L) { batch.commit().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun makeConnectFourMove(
        conversationId: String,
        message: ChatMessage,
        column: Int,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            require(message.isConnectFourGame()) { "Message is not a Connect Four game." }
            val outcome = com.example.ui.components.ConnectFourLogic.applyMove(
                board = message.gameBoard ?: com.example.ui.components.ConnectFourLogic.EMPTY_BOARD,
                col = column,
                currentTurn = message.gameTurn.orEmpty(),
                currentUid = uid,
                gameXUid = message.gameXUid.orEmpty(),
                gameOUid = message.gameOUid.orEmpty(),
            ) ?: error("Not your turn or column full.")

            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(message.id)
                .update(
                    mapOf(
                        "gameBoard" to outcome.board,
                        "gameOUid" to outcome.gameOUid,
                        "gameTurn" to outcome.nextTurn,
                        "gameWinner" to outcome.winner,
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendRpsGame(
        conversation: Conversation,
        senderName: String,
    ): Result<Unit> {
        var docPath = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()
            docPath = msgRef.path

            val nextUnread = conversation.memberUids.associateWith { memberUid ->
                if (memberUid == uid) 0L
                else ((conversation.unreadCounts[memberUid] as? Number)?.toLong() ?: 0L) + 1L
            }
            val safeSenderName = senderName.trim().take(50).ifBlank { "Member" }

            val msgPayload = mapOf(
                "conversationId" to conversation.id,
                "senderId" to uid,
                "senderName" to safeSenderName,
                "text" to "✊ Rock-Paper-Scissors",
                "messageType" to MessageType.GAME.raw,
                "gameKind" to "rps",
                "gamePicks" to emptyMap<String, String>(),
                "memberUids" to conversation.memberUids,
                "reactions" to emptyMap<String, String>(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            val convUpdatePayload = buildMap<String, Any> {
                put("lastMessageText", "✊ Rock-Paper-Scissors")
                put("lastMessageType", MessageType.GAME.raw)
                put("lastMessageSenderId", uid)
                put("lastMessageAt", FieldValue.serverTimestamp())
                put("unreadCounts", nextUnread)
                put("updatedAt", FieldValue.serverTimestamp())
                if (conversation.typingUpdatedAt.containsKey(uid)) {
                    put("typingUpdatedAt.$uid", FieldValue.delete())
                }
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(convRef, convUpdatePayload)
            withTimeout(10_000L) { batch.commit().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitRpsPick(
        conversationId: String,
        message: ChatMessage,
        pick: String,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            require(message.isRpsGame()) { "Message is not Rock-Paper-Scissors." }
            require(com.example.ui.components.RpsGameLogic.isValidPick(pick)) { "Invalid move." }
            require(!message.gamePicks.containsKey(uid)) { "Already locked in." }
            require(message.gamePicks.size < 2) { "Both players already locked in." }

            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(message.id)
                .update(mapOf("gamePicks.$uid" to pick))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendTriviaQuizGame(
        conversation: Conversation,
        senderName: String,
        question: String,
        options: List<String>,
        correctIndex: Int,
    ): Result<Unit> {
        var docPath = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanQuestion = question.trim().take(1000)
            val cleanOptions = options.map { it.trim().take(80) }.filter { it.isNotBlank() }
            require(cleanQuestion.isNotBlank() && cleanOptions.size == 4 && correctIndex in 0..3) {
                "Quiz needs question, 4 options, and valid answer index."
            }

            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()
            docPath = msgRef.path

            val nextUnread = conversation.memberUids.associateWith { memberUid ->
                if (memberUid == uid) 0L
                else ((conversation.unreadCounts[memberUid] as? Number)?.toLong() ?: 0L) + 1L
            }
            val safeSenderName = senderName.trim().take(50).ifBlank { "Member" }

            val msgPayload = mapOf(
                "conversationId" to conversation.id,
                "senderId" to uid,
                "senderName" to safeSenderName,
                "text" to cleanQuestion,
                "messageType" to MessageType.GAME.raw,
                "gameKind" to "quiz",
                "pollOptions" to cleanOptions,
                "gameQuizAnswer" to correctIndex.toLong(),
                "gamePicks" to emptyMap<String, String>(),
                "memberUids" to conversation.memberUids,
                "reactions" to emptyMap<String, String>(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            val convUpdatePayload = buildMap<String, Any> {
                put("lastMessageText", "🧠 $cleanQuestion".take(500))
                put("lastMessageType", MessageType.GAME.raw)
                put("lastMessageSenderId", uid)
                put("lastMessageAt", FieldValue.serverTimestamp())
                put("unreadCounts", nextUnread)
                put("updatedAt", FieldValue.serverTimestamp())
                if (conversation.typingUpdatedAt.containsKey(uid)) {
                    put("typingUpdatedAt.$uid", FieldValue.delete())
                }
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(convRef, convUpdatePayload)
            withTimeout(10_000L) { batch.commit().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitTriviaQuizAnswer(
        conversationId: String,
        message: ChatMessage,
        optionIndex: Int,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            require(message.isTriviaQuizGame()) { "Message is not a trivia quiz." }
            require(optionIndex in 0..3) { "Invalid quiz choice." }
            require(!message.gamePicks.containsKey(uid)) { "Already answered." }

            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(message.id)
                .update(mapOf("gamePicks.$uid" to optionIndex.toString()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendLudoGame(
        conversation: Conversation,
        senderName: String,
    ): Result<Unit> {
        var docPath = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()
            docPath = msgRef.path

            val nextUnread = conversation.memberUids.associateWith { memberUid ->
                if (memberUid == uid) 0L
                else ((conversation.unreadCounts[memberUid] as? Number)?.toLong() ?: 0L) + 1L
            }
            val safeSenderName = senderName.trim().take(24).ifBlank { "Member" }
            val opponentUid = if (!conversation.isGroup()) {
                conversation.memberUids.firstOrNull { it != uid }.orEmpty()
            } else {
                ""
            }
            val initialState = if (!conversation.isGroup() && opponentUid.isNotBlank()) {
                val opponentName = conversation.memberNames[opponentUid]
                    ?.trim()
                    ?.take(24)
                    ?.ifBlank { "Friend" }
                    ?: "Friend"
                com.example.ui.components.LudoGameEngine.createInitial1v1(
                    creatorUid = uid,
                    creatorName = safeSenderName,
                    opponentUid = opponentUid,
                    opponentName = opponentName,
                )
            } else {
                com.example.ui.components.LudoGameEngine.createInitialGroupLobby(
                    creatorUid = uid,
                    creatorName = safeSenderName,
                )
            }

            val msgPayload = mapOf(
                "conversationId" to conversation.id,
                "senderId" to uid,
                "senderName" to safeSenderName,
                "text" to "🎲 Classic Ludo",
                "messageType" to MessageType.GAME.raw,
                "gameKind" to "ludo",
                "gameBoard" to initialState.toJson(),
                "gameXUid" to uid,
                "gameOUid" to opponentUid,
                "gameTurn" to initialState.turnColor.key,
                "gameWinner" to "",
                "memberUids" to conversation.memberUids,
                "reactions" to emptyMap<String, String>(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            val convUpdatePayload = buildMap<String, Any> {
                put("lastMessageText", "🎲 Classic Ludo")
                put("lastMessageType", MessageType.GAME.raw)
                put("lastMessageSenderId", uid)
                put("lastMessageAt", FieldValue.serverTimestamp())
                put("unreadCounts", nextUnread)
                put("updatedAt", FieldValue.serverTimestamp())
                if (conversation.typingUpdatedAt.containsKey(uid)) {
                    put("typingUpdatedAt.$uid", FieldValue.delete())
                }
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(convRef, convUpdatePayload)
            withTimeout(10_000L) { batch.commit().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinLudoSlot(
        conversationId: String,
        messageId: String,
        color: com.example.ui.components.LudoColor,
        playerName: String,
    ): Result<Unit> = updateLudoTransaction(conversationId, messageId) { state, uid ->
        com.example.ui.components.LudoGameEngine.joinLobbySlot(
            state = state,
            color = color,
            uid = uid,
            name = playerName,
        ) ?: error("Slot unavailable or match already started.")
    }

    suspend fun startLudoMatch(
        conversationId: String,
        messageId: String,
    ): Result<Unit> = updateLudoTransaction(conversationId, messageId) { state, uid ->
        com.example.ui.components.LudoGameEngine.startGroupMatch(
            state = state,
            requesterUid = uid,
        ) ?: error("Need at least 2 players to start Ludo.")
    }

    suspend fun rollLudoDice(
        conversationId: String,
        messageId: String,
        rollValue: Int,
    ): Result<Unit> = updateLudoTransaction(conversationId, messageId) { state, uid ->
        com.example.ui.components.LudoGameEngine.applyRoll(
            state = state,
            actorUid = uid,
            roll = rollValue,
        ) ?: error("Not your turn or dice already rolled.")
    }

    suspend fun moveLudoToken(
        conversationId: String,
        messageId: String,
        tokenIndex: Int,
    ): Result<Unit> = updateLudoTransaction(conversationId, messageId) { state, uid ->
        com.example.ui.components.LudoGameEngine.applyMove(
            state = state,
            actorUid = uid,
            tokenIndex = tokenIndex,
        ) ?: error("Invalid token move or not your turn.")
    }

    private suspend fun updateLudoTransaction(
        conversationId: String,
        messageId: String,
        transform: (com.example.ui.components.LudoGameState, String) -> com.example.ui.components.LudoGameState,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val msgRef = db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(messageId)

            withTimeout(10_000L) {
                db.runTransaction { tx ->
                    val snap = tx.get(msgRef)
                    val current = snap.toObject(ChatMessage::class.java)
                        ?: error("Ludo match not found.")
                    require(current.resolvedGameKind() == "ludo") { "Not a Ludo match." }
                    val state = com.example.ui.components.LudoGameState.fromJson(current.gameBoard)
                        ?: error("Corrupted Ludo state.")
                    val nextState = transform(state, uid)
                    val winnerUid = nextState.finishOrder.firstOrNull()
                        ?.let { nextState.slot(it).uid }
                        .orEmpty()
                    tx.update(
                        msgRef,
                        mapOf(
                            "gameBoard" to nextState.toJson(),
                            "gameTurn" to if (nextState.phase == com.example.ui.components.LudoPhase.FINISHED) "DONE" else nextState.turnColor.key,
                            "gameWinner" to winnerUid,
                        ),
                    )
                }.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleMessageStar(
        conversationId: String,
        messageId: String,
        starred: Boolean,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val value: Any = if (starred) true else FieldValue.delete()
            awaitWriteOrQueuedOffline {
                db.collection("conversations")
                    .document(conversationId)
                    .collection("messages")
                    .document(messageId)
                    .update(mapOf("starredBy.$uid" to value))
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        targetUid: String,
        reason: ReportReason,
        details: String = "",
        conversationId: String? = null,
        messageId: String? = null,
        messageSnippet: String? = null,
    ): Result<Unit> {
        val reportRef = db.collection("reports").document()
        val docPath = reportRef.path
        return try {
            val uid = requireUserId()
            val cleanTarget = targetUid.trim().take(128)
            require(cleanTarget.isNotBlank() && cleanTarget != uid) {
                "Select a valid user or message to report."
            }
            val payload = buildMap<String, Any> {
                put("reporterUid", uid)
                put("targetUid", cleanTarget)
                put("reason", reason.raw)
                put("status", "submitted")
                put("createdAt", FieldValue.serverTimestamp())
                conversationId?.trim()?.take(128)?.takeIf { it.isNotBlank() }?.let {
                    put("conversationId", it)
                }
                messageId?.trim()?.take(128)?.takeIf { it.isNotBlank() }?.let {
                    put("messageId", it)
                }
                messageSnippet?.trim()?.take(240)?.takeIf { it.isNotBlank() }?.let {
                    put("messageSnippet", it)
                }
                details.trim().take(300).takeIf { it.isNotBlank() }?.let {
                    put("details", it)
                }
            }
            reportRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeActiveCalls(conversationId: String, currentUserId: String): Flow<List<VoiceCallSession>> = flow {
        require(conversationId.isNotBlank() && currentUserId.isNotBlank())
        val path = "conversations/$conversationId/calls"
        emitAll(
            db.collection("conversations")
                .document(conversationId)
                .collection("calls")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VoiceCallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.isActive() }
                        .sortedByDescending { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
                }
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun renameGroupConversation(
        conversationId: String,
        newTitle: String,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId"
        return try {
            requireUserId()
            val trimmed = newTitle.trim()
            require(trimmed.length in 1..60) { "Group name must be 1 to 60 characters." }
            db.collection("conversations").document(conversationId)
                .update(
                    mapOf(
                        "title" to trimmed,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateGroupAvatar(
        conversationId: String,
        avatarData: String?,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId"
        return try {
            requireUserId()
            val cleanAvatar = avatarData?.trim()?.takeIf { it.isNotBlank() }
            if (cleanAvatar != null) {
                require(cleanAvatar.length <= 120_000) { "Group photo exceeds size limit." }
            }
            val convRef = db.collection("conversations").document(conversationId)
            val previousAvatar = runCatching {
                convRef.get().await().getString("groupAvatarData")?.trim()?.takeIf { it.isNotBlank() }
            }.getOrNull()

            convRef.update(
                mapOf(
                    "groupAvatarData" to (cleanAvatar ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            if (previousAvatar != null && previousAvatar != cleanAvatar) {
                runCatching { ChatStorageHelper.deleteUrlIfStorage(previousAvatar) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addGroupMembers(
        conversation: Conversation,
        newContacts: List<ContactEntry>,
        actorName: String,
    ): Result<Unit> {
        val docPath = "conversations/${conversation.id}"
        return try {
            val uid = requireUserId()
            require(conversation.isGroup()) { "Members can only be added to group chats." }
            val toAdd = newContacts.filter { it.contactUid.isNotBlank() && it.contactUid !in conversation.memberUids }
            if (toAdd.isEmpty()) return Result.success(Unit)
            val capacityLeft = (25 - conversation.memberUids.size).coerceAtLeast(0)
            require(capacityLeft > 0) { "This group already reached the 25-member limit." }
            val boundedAdditions = toAdd.take(capacityLeft)

            val nextUids = (conversation.memberUids + boundedAdditions.map { it.contactUid }).distinct()
            val nextNames = conversation.memberNames.toMutableMap().apply {
                boundedAdditions.forEach { put(it.contactUid, it.name.take(50).ifBlank { "Friend" }) }
            }
            val nextColors = conversation.memberColorIndices.toMutableMap().apply {
                boundedAdditions.forEach { put(it.contactUid, it.avatarColorIndex.coerceIn(0L, 7L)) }
            }
            val nextAvatars = conversation.memberAvatarData.toMutableMap().apply {
                boundedAdditions.forEach { entry ->
                    entry.avatarData?.takeIf { it.isNotBlank() && it.length <= 120_000 }?.let {
                        put(entry.contactUid, it)
                    }
                }
            }
            val nextUnread = nextUids.associateWith { memberUid ->
                (conversation.unreadCounts[memberUid] as? Number)?.toLong() ?: 0L
            }

            val convRef = db.collection("conversations").document(conversation.id)
            val convUpdates = buildMap<String, Any> {
                put("memberUids", nextUids)
                put("memberNames", nextNames)
                put("memberColorIndices", nextColors)
                if (nextAvatars.isNotEmpty()) put("memberAvatarData", nextAvatars)
                put("unreadCounts", nextUnread)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            convRef.update(convUpdates).await()

            val addedNames = boundedAdditions.joinToString(", ") { it.name.ifBlank { "Friend" } }
            val safeActor = actorName.trim().take(50).ifBlank { "Someone" }
            val sysText = "$safeActor added $addedNames to the group."
            runCatching {
                val msgRef = convRef.collection("messages").document()
                msgRef.set(
                    mapOf(
                        "conversationId" to conversation.id,
                        "senderId" to uid,
                        "senderName" to safeActor,
                        "text" to sysText,
                        "memberUids" to nextUids,
                        "reactions" to emptyMap<String, String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveGroupConversation(
        conversation: Conversation,
    ): Result<Unit> {
        val docPath = "conversations/${conversation.id}"
        return try {
            val uid = requireUserId()
            require(conversation.isGroup()) { "Only group chats can be left." }
            require(conversation.memberUids.size >= 3) {
                "Groups require at least 3 members before someone can leave."
            }
            val nextUids = conversation.memberUids.filterNot { it == uid }
            val nextNames = conversation.memberNames.filterKeys { it != uid }
            val nextColors = conversation.memberColorIndices.filterKeys { it != uid }
            val nextAvatars = conversation.memberAvatarData.filterKeys { it != uid }
            val nextUnread = conversation.unreadCounts.filterKeys { it != uid }

            val updates = buildMap<String, Any> {
                put("memberUids", nextUids)
                put("memberNames", nextNames)
                put("memberColorIndices", nextColors)
                if (conversation.memberAvatarData.isNotEmpty() || nextAvatars.isNotEmpty()) {
                    put("memberAvatarData", nextAvatars)
                }
                put("unreadCounts", nextUnread)
                put("updatedAt", FieldValue.serverTimestamp())
            }

            db.collection("conversations").document(conversation.id)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeGroupMember(
        conversation: Conversation,
        targetUid: String,
        actorName: String,
    ): Result<Unit> {
        val docPath = "conversations/${conversation.id}"
        return try {
            val uid = requireUserId()
            require(conversation.isGroup()) { "Members can only be removed from group chats." }
            require(conversation.createdBy == uid) { "Only the group creator can remove members." }
            require(targetUid.isNotBlank() && targetUid != uid && targetUid in conversation.memberUids) {
                "Select a valid non-creator member to remove."
            }
            require(conversation.memberUids.size >= 3) {
                "Groups require at least 3 members before someone can be removed."
            }

            val removedName = conversation.memberNames[targetUid]?.trim()?.ifBlank { "Member" } ?: "Member"
            val nextUids = conversation.memberUids.filterNot { it == targetUid }
            val nextNames = conversation.memberNames.filterKeys { it != targetUid }
            val nextColors = conversation.memberColorIndices.filterKeys { it != targetUid }
            val nextAvatars = conversation.memberAvatarData.filterKeys { it != targetUid }
            val nextUnread = conversation.unreadCounts.filterKeys { it != targetUid }

            val updates = buildMap<String, Any> {
                put("memberUids", nextUids)
                put("memberNames", nextNames)
                put("memberColorIndices", nextColors)
                if (conversation.memberAvatarData.isNotEmpty() || nextAvatars.isNotEmpty()) {
                    put("memberAvatarData", nextAvatars)
                }
                put("unreadCounts", nextUnread)
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val convRef = db.collection("conversations").document(conversation.id)
            convRef.update(updates).await()

            val safeActor = actorName.trim().take(50).ifBlank { "Creator" }
            val removedText = "$safeActor removed $removedName from the group."
            runCatching {
                val msgRef = convRef.collection("messages").document()
                msgRef.set(
                    mapOf(
                        "conversationId" to conversation.id,
                        "senderId" to uid,
                        "senderName" to safeActor,
                        "text" to removedText,
                        "memberUids" to nextUids,
                        "reactions" to emptyMap<String, String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteGroupConversation(
        conversation: Conversation,
    ): Result<Unit> {
        val docPath = "conversations/${conversation.id}"
        return try {
            val uid = requireUserId()
            require(conversation.isGroup()) { "Only group chats can be deleted." }
            require(conversation.createdBy == uid) { "Only the group creator can delete this group." }

            val convRef = db.collection("conversations").document(conversation.id)

            // Best-effort cleanup of Storage group avatar and creator-owned messages/calls
            runCatching { ChatStorageHelper.deleteUrlIfStorage(conversation.groupAvatarData) }

            runCatching {
                val ownMsgs = convRef.collection("messages")
                    .whereEqualTo("senderId", uid)
                    .limit(100)
                    .get()
                    .await()
                if (!ownMsgs.isEmpty) {
                    ownMsgs.documents.forEach { doc ->
                        runCatching { ChatStorageHelper.deleteUrlIfStorage(doc.getString("mediaData")) }
                    }
                    ownMsgs.documents.chunked(250).forEach { chunk ->
                        val b = db.batch()
                        chunk.forEach { b.delete(it.reference) }
                        b.commit().await()
                    }
                }
            }

            runCatching {
                val ownCalls = convRef.collection("calls")
                    .whereEqualTo("callerId", uid)
                    .limit(50)
                    .get()
                    .await()
                if (!ownCalls.isEmpty) {
                    ownCalls.documents.chunked(250).forEach { chunk ->
                        val b = db.batch()
                        chunk.forEach { b.delete(it.reference) }
                        b.commit().await()
                    }
                }
            }

            convRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun startVoiceCall(
        conversation: Conversation,
        callerName: String,
        isVideo: Boolean = false,
    ): Result<VoiceCallSession> {
        var docPath = "conversations/${conversation.id}/calls"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("conversations").document(conversation.id)
            val callRef = convRef.collection("calls").document()
            docPath = callRef.path
            val safeCallerName = callerName.trim().take(50).ifBlank { "Member" }
            val callType = if (isVideo) "video" else "audio"

            val batch = db.batch()
            batch.set(
                callRef,
                mapOf(
                    "conversationId" to conversation.id,
                    "callerId" to uid,
                    "callerName" to safeCallerName,
                    "callType" to callType,
                    "status" to "ringing",
                    "memberUids" to conversation.memberUids,
                    "joinedUids" to listOf(uid),
                    "mutedUids" to emptyList<String>(),
                    "durationSec" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                convRef,
                mapOf(
                    "activeCallId" to callRef.id,
                    "activeCallCallerId" to uid,
                    "activeCallCallerName" to safeCallerName,
                    "activeCallStatus" to "ringing",
                    "activeCallType" to callType,
                    "activeCallUpdatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()

            Result.success(
                VoiceCallSession(
                    id = callRef.id,
                    conversationId = conversation.id,
                    callerId = uid,
                    callerName = safeCallerName,
                    callType = callType,
                    status = "ringing",
                    memberUids = conversation.memberUids,
                    joinedUids = listOf(uid),
                    mutedUids = emptyList(),
                    durationSec = 0L,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinGroupCall(
        conversationId: String,
        callId: String,
    ): Result<VoiceCallSession?> {
        val docPath = "conversations/$conversationId/calls/$callId"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("conversations").document(conversationId)
            val callRef = convRef.collection("calls").document(callId)
            val snap = callRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("This call has already ended."))
            }
            val session = snap.toObject(VoiceCallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (session == null || !session.isActive()) {
                return Result.failure(IllegalStateException("This call is no longer active."))
            }
            val currentJoined = session.activeParticipantUids().distinct()
            if (uid !in currentJoined && currentJoined.size >= MAX_GROUP_MESH_PARTICIPANTS) {
                return Result.failure(
                    IllegalStateException("Group call has reached the $MAX_GROUP_MESH_PARTICIPANTS-person limit.")
                )
            }
            val nextJoined = (currentJoined + uid).distinct().take(MAX_GROUP_MESH_PARTICIPANTS)
            val batch = db.batch()
            val callUpdates = buildMap<String, Any> {
                put("joinedUids", nextJoined)
                put("status", "connected")
                if (session.callerId != uid) {
                    put("calleeId", uid)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            batch.update(callRef, callUpdates)
            batch.update(
                convRef,
                mapOf(
                    "activeCallStatus" to "connected",
                    "activeCallUpdatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(session.copy(joinedUids = nextJoined, status = "connected"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Leaves an active group mesh call. Returns `true` if the call fully ended for everyone,
     * or `false` if 2+ participants remain connected on the call.
     */
    suspend fun leaveGroupCall(
        conversationId: String,
        callId: String,
        elapsedSeconds: Long,
    ): Result<Boolean> {
        val docPath = "conversations/$conversationId/calls/$callId"
        return try {
            val uid = requireUserId()
            val callRef = db.collection("conversations")
                .document(conversationId)
                .collection("calls")
                .document(callId)
            val snap = callRef.get().await()
            if (!snap.exists()) {
                return Result.success(true)
            }
            val session = snap.toObject(VoiceCallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(true)

            if (session.isRinging() && session.callerId == uid) {
                updateCallStatus(conversationId, callId, "missed", 0L).getOrThrow()
                return Result.success(true)
            }

            val remaining = session.activeParticipantUids().distinct().filterNot { it == uid }
            if (remaining.size <= 1) {
                updateCallStatus(conversationId, callId, "ended", elapsedSeconds).getOrThrow()
                Result.success(true)
            } else {
                callRef.update(
                    mapOf(
                        "joinedUids" to remaining,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setCallOfferSdp(
        conversationId: String,
        callId: String,
        offerSdp: String,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId/calls/$callId"
        return try {
            requireUserId()
            val bounded = offerSdp.take(30_000)
            require(bounded.isNotBlank())
            db.collection("conversations")
                .document(conversationId)
                .collection("calls")
                .document(callId)
                .update(
                    mapOf(
                        "offerSdp" to bounded,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setCallAnswerSdp(
        conversationId: String,
        callId: String,
        answerSdp: String,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId/calls/$callId"
        return try {
            val uid = requireUserId()
            val bounded = answerSdp.take(30_000)
            require(bounded.isNotBlank())
            val convRef = db.collection("conversations").document(conversationId)
            val callRef = convRef.collection("calls").document(callId)
            val batch = db.batch()
            batch.update(
                callRef,
                mapOf(
                    "calleeId" to uid,
                    "answerSdp" to bounded,
                    "status" to "connected",
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                convRef,
                mapOf(
                    "activeCallStatus" to "connected",
                    "activeCallUpdatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addCallIceCandidate(
        conversationId: String,
        callId: String,
        role: String,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String,
        memberUids: List<String>,
        targetUid: String? = null,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId/calls/$callId/candidates"
        return try {
            val uid = requireUserId()
            require(role == "offer" || role == "answer")
            val boundedCandidate = candidate.take(4096)
            if (boundedCandidate.isBlank()) return Result.success(Unit)
            val payload = buildMap<String, Any> {
                put("senderId", uid)
                targetUid?.trim()?.take(128)?.takeIf { it.isNotBlank() }?.let {
                    put("targetUid", it)
                }
                put("role", role)
                put("sdpMid", sdpMid.take(64))
                put("sdpMLineIndex", sdpMLineIndex.coerceIn(0, 32))
                put("candidate", boundedCandidate)
                put("memberUids", memberUids)
                put("createdAt", FieldValue.serverTimestamp())
            }
            db.collection("conversations")
                .document(conversationId)
                .collection("calls")
                .document(callId)
                .collection("candidates")
                .document()
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendMeshSignal(
        conversationId: String,
        callId: String,
        toUid: String,
        type: String,
        sdp: String,
        memberUids: List<String>,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId/calls/$callId/meshSignals"
        return try {
            val uid = requireUserId()
            val cleanTo = toUid.trim().take(128)
            require(cleanTo.isNotBlank() && cleanTo != uid)
            require(type == "offer" || type == "answer")
            val boundedSdp = sdp.take(30_000)
            require(boundedSdp.isNotBlank())
            db.collection("conversations")
                .document(conversationId)
                .collection("calls")
                .document(callId)
                .collection("meshSignals")
                .document()
                .set(
                    mapOf(
                        "fromUid" to uid,
                        "toUid" to cleanTo,
                        "type" to type,
                        "sdp" to boundedSdp,
                        "memberUids" to memberUids,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeMeshSignals(
        conversationId: String,
        callId: String,
        currentUserId: String,
    ): Flow<List<CallMeshSignal>> = flow {
        require(conversationId.isNotBlank() && callId.isNotBlank() && currentUserId.isNotBlank())
        val path = "conversations/$conversationId/calls/$callId/meshSignals"
        emitAll(
            db.collection("conversations")
                .document(conversationId)
                .collection("calls")
                .document(callId)
                .collection("meshSignals")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CallMeshSignal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCallIceCandidates(
        conversationId: String,
        callId: String,
        currentUserId: String,
    ): Flow<List<CallIceCandidate>> = flow {
        require(conversationId.isNotBlank() && callId.isNotBlank() && currentUserId.isNotBlank())
        val path = "conversations/$conversationId/calls/$callId/candidates"
        emitAll(
            db.collection("conversations")
                .document(conversationId)
                .collection("calls")
                .document(callId)
                .collection("candidates")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CallIceCandidate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateCallStatus(
        conversationId: String,
        callId: String,
        status: String,
        durationSec: Long = 0L,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId/calls/$callId"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("conversations").document(conversationId)
            val callRef = convRef.collection("calls").document(callId)
            val isTerminal = status in listOf("ended", "declined", "missed")

            val snap = callRef.get().await()
            val currentCallStatus = snap.getString("status")
            val canMutateCall = snap.exists() && currentCallStatus in listOf("ringing", "connected")

            if (canMutateCall) {
                val callUpdates = buildMap<String, Any> {
                    put("status", status)
                    put("durationSec", durationSec.coerceIn(0L, 86400L))
                    put("updatedAt", FieldValue.serverTimestamp())
                    if (status == "connected" && snap.getString("callerId") != uid) {
                        put("calleeId", uid)
                    }
                }
                callRef.update(callUpdates).await()
            }

            if (status == "connected") {
                convRef.update(
                    mapOf(
                        "activeCallStatus" to "connected",
                        "activeCallUpdatedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else if (isTerminal) {
                convRef.update(
                    mapOf(
                        "activeCallId" to FieldValue.delete(),
                        "activeCallCallerId" to FieldValue.delete(),
                        "activeCallCallerName" to FieldValue.delete(),
                        "activeCallStatus" to FieldValue.delete(),
                        "activeCallType" to FieldValue.delete(),
                        "activeCallUpdatedAt" to FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleCallMute(
        conversationId: String,
        call: VoiceCallSession,
    ): Result<Unit> {
        val docPath = "conversations/$conversationId/calls/${call.id}"
        return try {
            val uid = requireUserId()
            val nextMuted = if (uid in call.mutedUids) {
                call.mutedUids.filterNot { it == uid }
            } else {
                (call.mutedUids + uid).distinct().take(25)
            }
            db.collection("conversations")
                .document(conversationId)
                .collection("calls")
                .document(call.id)
                .update(
                    mapOf(
                        "mutedUids" to nextMuted,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun getVoiceCallSession(
        conversationId: String,
        callId: String,
    ): VoiceCallSession? {
        return try {
            requireUserId()
            val snap = db.collection("conversations")
                .document(conversationId)
                .collection("calls")
                .document(callId)
                .get()
                .await()
            if (!snap.exists()) null
            else snap.toObject(VoiceCallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun recordNotificationCallLog(
        conversationId: String,
        status: String,
        isVideo: Boolean,
        isBangla: Boolean,
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val convSnap = db.collection("conversations").document(conversationId).get().await()
            if (!convSnap.exists()) return Result.success(Unit)
            val conv = convSnap.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(Unit)
            val actorName = conv.memberNames[uid]?.trim()?.take(50)?.ifBlank { "Member" } ?: "Member"
            val text = when (status) {
                "declined" -> when {
                    isVideo && isBangla -> "প্রত্যাখ্যাত ভিডিও কল"
                    isVideo -> "Declined video call"
                    isBangla -> "প্রত্যাখ্যাত ভয়েস কল"
                    else -> "Declined voice call"
                }
                else -> when {
                    isVideo && isBangla -> "মিসড ভিডিও কল"
                    isVideo -> "Missed video call"
                    isBangla -> "মিসড ভয়েস কল"
                    else -> "Missed voice call"
                }
            }
            sendMessage(
                conversation = conv,
                senderName = actorName,
                rawText = text,
                messageType = MessageType.CALL_LOG,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchCallHistory(
        userId: String,
        conversations: List<Conversation>,
    ): Result<List<CallHistoryItem>> {
        val currentPath = "conversations/calls"
        return try {
            val uid = requireUserId()
            require(uid == userId) { "Authenticated user mismatch." }
            val candidateConvs = conversations.take(30)
            if (candidateConvs.isEmpty()) return Result.success(emptyList())

            val collected = coroutineScope {
                candidateConvs.chunked(6).flatMap { chunk ->
                    chunk.map { conv ->
                        async {
                            val callsSnap = runCatching {
                                db.collection("conversations")
                                    .document(conv.id)
                                    .collection("calls")
                                    .whereArrayContains("memberUids", uid)
                                    .limit(15)
                                    .get()
                                    .await()
                            }.getOrNull() ?: return@async emptyList()

                            callsSnap.toObjects(
                                VoiceCallSession::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                            ).map { session ->
                                CallHistoryItem(
                                    callId = session.id,
                                    conversationId = conv.id,
                                    conversationTitle = conv.displayTitle(uid),
                                    conversationColorIndex = conv.displayColorIndex(uid),
                                    conversationAvatarData = conv.displayAvatarData(uid),
                                    isGroup = conv.isGroup(),
                                    callerId = session.callerId,
                                    callerName = session.callerName.ifBlank {
                                        conv.memberNames[session.callerId].orEmpty()
                                    },
                                    callType = session.callType ?: "audio",
                                    status = session.status,
                                    durationSec = session.durationSec,
                                    createdAt = session.createdAt ?: session.updatedAt,
                                )
                            }
                        }
                    }.awaitAll()
                }.flatten()
            }

            val sorted = collected
                .distinctBy { "${it.conversationId}_${it.callId}" }
                .sortedByDescending { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
                .take(80)

            Result.success(sorted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, currentPath)
            Result.failure(e)
        }
    }

    suspend fun updatePresence(
        online: Boolean,
        showOnlineStatus: Boolean = true,
    ): Result<Unit> {
        var docPath = "presence"
        return try {
            val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
                ?: return if (!online) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException("User must be signed in before updating presence."))
                }

            val effectiveOnline = online && showOnlineStatus
            val ref = db.collection("presence").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "uid" to uid,
                        "online" to effectiveOnline,
                        "showOnlineStatus" to showOnlineStatus,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "online" to effectiveOnline,
                        "showOnlineStatus" to showOnlineStatus,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (auth.currentUser != null) {
                handleFirestoreError(e, OperationType.WRITE, docPath)
            }
            Result.failure(e)
        }
    }

    fun observePresence(targetUid: String): Flow<UserPresence?> {
        if (targetUid.isBlank()) return flowOf(null)
        val path = "presence/$targetUid"
        return db.collection("presence").document(targetUid)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(UserPresence::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser != null) {
                    handleFirestoreError(exceptionToLog, OperationType.GET, path)
                }
                emit(null)
            }
    }

    @OptIn(FlowPreview::class)
    fun observePresenceMap(targetUids: List<String>): Flow<Map<String, UserPresence?>> {
        val distinctUids = targetUids.filter { it.isNotBlank() }.distinct().take(25)
        if (distinctUids.isEmpty()) return flowOf(emptyMap())
        val flows = distinctUids.map { uid ->
            observePresence(uid).map { presence -> uid to presence }
        }
        return combine(flows) { entries ->
            entries.toMap()
        }
            .conflate()
            .debounce(150L)
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    fun observeSavedNotes(userId: String): Flow<List<SavedNote>> {
        if (userId.isBlank()) return flowOf(emptyList())
        val path = "users/$userId/savedNotes"
        return db.collection("users")
            .document(userId)
            .collection("savedNotes")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(200)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(SavedNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.sortedWith(
                    compareByDescending<SavedNote> { it.pinned }
                        .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
                )
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser != null) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                emit(emptyList())
            }
    }

    suspend fun addSavedNote(
        text: String,
        category: String = "note",
        sourceSenderName: String? = null,
        pinned: Boolean = false,
    ): Result<Unit> {
        var docPath = "users/savedNotes"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(2000)
            require(cleanText.isNotBlank()) { "Saved note cannot be empty." }
            val safeCategory = if (category in setOf("note", "link", "reminder")) category else "note"
            val noteRef = db.collection("users").document(uid).collection("savedNotes").document()
            docPath = noteRef.path
            val payload = buildMap<String, Any> {
                put("text", cleanText)
                put("category", safeCategory)
                put("pinned", pinned)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
                sourceSenderName?.trim()?.take(50)?.takeIf { it.isNotBlank() }?.let {
                    put("sourceSenderName", it)
                }
            }
            awaitWriteOrQueuedOffline { noteRef.set(payload).await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleSavedNotePinned(
        noteId: String,
        pinned: Boolean,
    ): Result<Unit> {
        var docPath = "users/savedNotes/$noteId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("savedNotes").document(noteId)
            docPath = ref.path
            awaitWriteOrQueuedOffline {
                ref.update(
                    mapOf(
                        "pinned" to pinned,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedNote(noteId: String): Result<Unit> {
        var docPath = "users/savedNotes/$noteId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("savedNotes").document(noteId)
            docPath = ref.path
            awaitWriteOrQueuedOffline { ref.delete().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        internal fun previewSnippetFor(message: ChatMessage): String {
            val trimmed = message.text.trim()
            return when (message.resolvedType()) {
                MessageType.IMAGE -> if (trimmed == "Shared a photo") "📷 Photo" else "📷 $trimmed"
                MessageType.VOICE -> "🎤 $trimmed"
                MessageType.VIDEO -> "🎥 ${message.fileName?.take(60) ?: trimmed}"
                MessageType.FILE -> "📎 ${message.fileName?.take(60) ?: trimmed}"
                MessageType.TEMP_NOTE -> "⏳ Quiet note"
                MessageType.CALL_LOG -> "📞 $trimmed"
                MessageType.POLL -> "📊 $trimmed"
                MessageType.GAME -> when (message.resolvedGameKind()) {
                    "connect4" -> "🔴 Connect Four"
                    "rps" -> "✊ Rock-Paper-Scissors"
                    "quiz" -> "🧠 ${trimmed.take(80)}"
                    "ludo" -> "🎲 Classic Ludo"
                    else -> "🎮 Tic-Tac-Toe"
                }
                MessageType.COUNTDOWN -> "${message.countdownEmoji?.takeIf { it.isNotBlank() } ?: "⏳"} $trimmed"
                MessageType.TEXT -> trimmed
            }.take(500).ifBlank { "Message" }
        }

        internal fun matchesSearchKeywords(text: String, query: String): Boolean {
            val trimmed = query.trim()
            if (trimmed.isBlank() || text.isBlank()) return false
            if (text.contains(trimmed, ignoreCase = true)) return true
            val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
            return tokens.size > 1 && tokens.all { token -> text.contains(token, ignoreCase = true) }
        }

        internal fun matchConversationMetadata(
            conversation: Conversation,
            currentUserId: String,
            query: String,
        ): ConversationSearchMatch? {
            val trimmed = query.trim()
            if (trimmed.isBlank()) return null

            val matchedParticipant = conversation.memberNames
                .filterKeys { it != currentUserId }
                .values
                .firstOrNull { matchesSearchKeywords(it, trimmed) }
                ?: conversation.memberNames.values.firstOrNull { matchesSearchKeywords(it, trimmed) }

            val titleMatches = matchesSearchKeywords(conversation.displayTitle(currentUserId), trimmed)
            val lastMsgMatches = matchesSearchKeywords(conversation.lastMessageText, trimmed)
            val anchorMatches = matchesSearchKeywords(conversation.anchorText.orEmpty(), trimmed)

            if (matchedParticipant == null && !titleMatches && !lastMsgMatches && !anchorMatches) {
                return null
            }

            val snippet = when {
                lastMsgMatches -> conversation.lastMessageText
                anchorMatches -> "Pinned: ${conversation.anchorText.orEmpty()}"
                else -> null
            }

            return ConversationSearchMatch(
                conversation = conversation,
                matchedMessageSnippet = snippet,
                matchedParticipantName = matchedParticipant ?: if (titleMatches) conversation.displayTitle(currentUserId) else null,
            )
        }
    }
}
