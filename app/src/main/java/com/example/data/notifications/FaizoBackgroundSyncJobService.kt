package com.example.data.notifications

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.firebase.ThemePreferencesRepository
import com.example.data.model.AppLanguage
import com.example.data.model.Conversation
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

private const val BG_JOB_TAG = "FaizoBgSyncJob"
private const val BG_SYNC_JOB_ID = 44012

/**
 * Play-policy compliant periodic JobScheduler fallback (zero cost, zero extra permissions)
 * that checks for unread conversations every 15 minutes when the app process is closed.
 */
class FaizoBackgroundSyncJobService : JobService() {

    private val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var isJobStopped = false

    override fun onStartJob(params: JobParameters?): Boolean {
        isJobStopped = false
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (uid.isNullOrBlank() || !FaizoNotificationHelper.hasNotificationPermission(applicationContext)) {
            return false
        }

        jobScope.launch {
            var shouldReschedule = false
            try {
                val appCtx = applicationContext
                val db = FirebaseFirestore.getInstance(appCtx.getString(R.string.firestore_database_id))
                val isBangla = runCatching {
                    withTimeoutOrNull(800L) {
                        ThemePreferencesRepository(appCtx).appLanguage.first() == AppLanguage.BANGLA
                    } ?: false
                }.getOrDefault(false)

                val blockedUids = runCatching {
                    withTimeoutOrNull(5_000L) {
                        db.collection("users").document(uid).get(Source.SERVER).await()
                            .toObject(UserProfile::class.java)?.blockedUids?.toSet()
                    }
                }.getOrNull() ?: emptySet()

                val convSnap = withTimeoutOrNull(10_000L) {
                    db.collection("conversations")
                        .whereArrayContains("memberUids", uid)
                        .get(Source.SERVER)
                        .await()
                }

                if (convSnap != null) {
                    val batchSeed = mutableMapOf<String, Long>()
                    convSnap.documents.mapNotNull { doc ->
                        runCatching {
                            doc.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.copy(id = doc.id)
                        }.getOrNull()
                    }.forEach { conv ->
                        val msgTime = conv.lastMessageAt?.toDate()?.time ?: 0L
                        if (msgTime > 0L) {
                            val lastSeen = FaizoNotificationHelper.getLastNotifiedTimestamp(appCtx, uid, conv.id)
                            if (lastSeen == 0L) {
                                batchSeed[conv.id] = msgTime
                            } else if (msgTime > lastSeen) {
                                FaizoNotificationHelper.recordNotifiedTimestamp(appCtx, uid, conv.id, msgTime)
                                val senderId = conv.lastMessageSenderId
                                val isBlocked = senderId in blockedUids ||
                                    (!conv.isGroup() && conv.directPartnerUid(uid) in blockedUids)
                                val shouldNotify = senderId.isNotBlank() &&
                                    senderId != uid &&
                                    !isBlocked &&
                                    !conv.isMutedBy(uid) &&
                                    !conv.isClearedLatestMessage(uid) &&
                                    conv.unreadFor(uid) > 0 &&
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
                                    FaizoNotificationHelper.showMessageNotification(
                                        context = appCtx,
                                        conversationId = conv.id,
                                        title = conv.displayTitle(uid, isBangla),
                                        previewText = preview,
                                        isBangla = isBangla,
                                        inAppForeground = FaizoNotificationHelper.quietFocusActive || FaizoNotificationHelper.inActiveCall,
                                        messageTimestampMillis = msgTime,
                                        dedupKey = "msg_${conv.id}_$msgTime",
                                    )
                                }
                            }
                        }
                    }
                    if (batchSeed.isNotEmpty()) {
                        FaizoNotificationHelper.recordNotifiedTimestampsBatch(appCtx, uid, batchSeed)
                    }
                }
            } catch (e: Exception) {
                Log.w(BG_JOB_TAG, "Periodic notification sync failed", e)
                shouldReschedule = true
            } finally {
                if (!isJobStopped) {
                    jobFinished(params, shouldReschedule)
                }
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        isJobStopped = true
        jobScope.cancel()
        return true
    }

    companion object {
        fun schedule(context: Context) {
            val appCtx = context.applicationContext
            val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            if (scheduler.getPendingJob(BG_SYNC_JOB_ID) != null) return

            val info = JobInfo.Builder(
                BG_SYNC_JOB_ID,
                ComponentName(appCtx, FaizoBackgroundSyncJobService::class.java),
            )
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(15L * 60_000L)
                .build()
            runCatching { scheduler.schedule(info) }
        }

        fun cancel(context: Context) {
            val appCtx = context.applicationContext
            val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            runCatching { scheduler.cancel(BG_SYNC_JOB_ID) }
        }
    }
}
