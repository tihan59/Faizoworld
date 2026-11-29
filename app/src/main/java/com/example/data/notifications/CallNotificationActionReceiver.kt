package com.example.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.R
import com.example.data.firebase.ThemePreferencesRepository
import com.example.data.media.FaizoCallForegroundService
import com.example.data.media.IncomingRingtoneCoordinator
import com.example.data.model.AppLanguage
import com.example.data.repository.FaizoRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val RECEIVER_TAG = "CallNotifAction"

class CallNotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val conversationId = intent.getStringExtra(FaizoNotificationHelper.EXTRA_CONVERSATION_ID).orEmpty()
        val callId = intent.getStringExtra(FaizoNotificationHelper.EXTRA_CALL_ID).orEmpty()

        IncomingRingtoneCoordinator.stopActiveRingtone()

        if (callId.isNotBlank()) {
            FaizoNotificationHelper.cancelCallNotification(context.applicationContext, callId)
        }
        if (action == ACTION_END_CALL) {
            FaizoCallForegroundService.stop(context.applicationContext)
        }

        if (conversationId.isBlank() || callId.isBlank()) return
        val currentUserUid = Firebase.auth.currentUser?.uid ?: return

        val isDecline = action == ACTION_DECLINE_CALL
        val isEnd = action == ACTION_END_CALL
        if (!isDecline && !isEnd) return

        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = FirebaseFirestore.getInstance(
                    appCtx.getString(R.string.firestore_database_id)
                )
                val repo = FaizoRepository(db)
                val isBangla = runCatching {
                    withTimeoutOrNull(800L) {
                        ThemePreferencesRepository(appCtx).appLanguage.first() == AppLanguage.BANGLA
                    } ?: false
                }.getOrDefault(false)

                val session = repo.getVoiceCallSession(conversationId, callId)
                val isGroupCall = session != null && session.memberUids.size > 2
                val isVideo = session?.isVideoCall() == true

                if (isDecline) {
                    if (isGroupCall && session != null && session.activeParticipantUids().size >= 2) {
                        // Multiple peers remain on the mesh call — dismiss locally without terminating it
                        return@launch
                    }
                    val result = repo.updateCallStatus(
                        conversationId = conversationId,
                        callId = callId,
                        status = "declined",
                        durationSec = 0L,
                    )
                    if (result.isSuccess) {
                        repo.recordNotificationCallLog(
                            conversationId = conversationId,
                            status = "declined",
                            isVideo = isVideo,
                            isBangla = isBangla,
                        )
                    }
                } else {
                    if (isGroupCall) {
                        val didEndCompletely = repo.leaveGroupCall(
                            conversationId = conversationId,
                            callId = callId,
                            elapsedSeconds = 0L,
                        ).getOrNull() == true
                        if (didEndCompletely && session?.isRinging() == true && session.callerId == currentUserUid) {
                            repo.recordNotificationCallLog(
                                conversationId = conversationId,
                                status = "missed",
                                isVideo = isVideo,
                                isBangla = isBangla,
                            )
                        }
                    } else {
                        val nextStatus = if (session?.isRinging() == true && session.callerId == currentUserUid) {
                            "missed"
                        } else {
                            "ended"
                        }
                        val result = repo.updateCallStatus(
                            conversationId = conversationId,
                            callId = callId,
                            status = nextStatus,
                            durationSec = 0L,
                        )
                        if (result.isSuccess && nextStatus == "missed") {
                            repo.recordNotificationCallLog(
                                conversationId = conversationId,
                                status = "missed",
                                isVideo = isVideo,
                                isBangla = isBangla,
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(RECEIVER_TAG, "Failed to handle call notification action $action", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_ACCEPT_CALL = "com.example.action.ACCEPT_CALL"
        const val ACTION_DECLINE_CALL = "com.example.action.DECLINE_CALL"
        const val ACTION_END_CALL = "com.example.action.END_CALL"
    }
}
