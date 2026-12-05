package com.example.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.firebase.ThemePreferencesRepository
import com.example.data.model.AppLanguage
import com.example.data.repository.FaizoRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val SCHED_TAG = "ScheduledMsgAlarm"

class ScheduledMessageAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ScheduledMessagesStore.ACTION_TRIGGER_SCHEDULED) return
        val userId = intent.getStringExtra(ScheduledMessagesStore.EXTRA_USER_ID).orEmpty()
        val itemId = intent.getStringExtra(ScheduledMessagesStore.EXTRA_ITEM_ID).orEmpty()
        if (userId.isBlank() || itemId.isBlank()) return

        val appCtx = context.applicationContext
        val item = ScheduledMessagesStore.tryClaimInFlight(appCtx, userId, itemId) ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val isBangla = runCatching {
                    withTimeoutOrNull(800L) {
                        ThemePreferencesRepository(appCtx).appLanguage.first() == AppLanguage.BANGLA
                    } ?: false
                }.getOrDefault(false)

                val activeUid = Firebase.auth.currentUser?.uid
                if (activeUid == userId) {
                    val repo = FaizoRepository(appCtx)
                    val result = repo.sendScheduledMessage(
                        conversationId = item.conversationId,
                        senderName = item.senderName,
                        rawText = item.text,
                        clientMessageId = "sched_${item.id}",
                    )
                    if (result.isSuccess) {
                        ScheduledMessagesStore.remove(appCtx, userId, item.id)
                        val title = if (isBangla) {
                            "⏰ শিডিউলড মেসেজ পাঠানো হয়েছে"
                        } else {
                            "⏰ Scheduled message sent"
                        }
                        val body = "${item.conversationTitle}: ${item.text.take(80)}"
                        FaizoNotificationHelper.showMessageNotification(
                            context = appCtx,
                            conversationId = item.conversationId,
                            title = title,
                            previewText = body,
                            isBangla = isBangla,
                            inAppForeground = false,
                        )
                        return@launch
                    }
                }

                // Fallback if offline or signed out: keep queued for foreground auto-flush and notify user
                val reminderTitle = if (isBangla) {
                    "⏰ পাঠানোর সময় হয়েছে • ${item.conversationTitle}"
                } else {
                    "⏰ Scheduled message due • ${item.conversationTitle}"
                }
                FaizoNotificationHelper.showMessageNotification(
                    context = appCtx,
                    conversationId = item.conversationId,
                    title = reminderTitle,
                    previewText = item.text.take(90),
                    isBangla = isBangla,
                    inAppForeground = false,
                )
            } catch (e: Exception) {
                Log.w(SCHED_TAG, "Scheduled message alarm handling failed", e)
            } finally {
                ScheduledMessagesStore.releaseInFlight(item.id)
                pendingResult.finish()
            }
        }
    }
}
