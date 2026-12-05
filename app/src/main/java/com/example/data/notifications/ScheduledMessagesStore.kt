package com.example.data.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ScheduledMessageItem(
    val id: String,
    val userId: String,
    val conversationId: String,
    val conversationTitle: String,
    val senderName: String,
    val text: String,
    val scheduledAtMillis: Long,
)

object ScheduledMessagesSerializer {
    fun toJsonString(items: List<ScheduledMessageItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("userId", item.userId)
            obj.put("conversationId", item.conversationId)
            obj.put("conversationTitle", item.conversationTitle)
            obj.put("senderName", item.senderName)
            obj.put("text", item.text)
            obj.put("scheduledAtMillis", item.scheduledAtMillis)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun fromJsonString(raw: String): List<ScheduledMessageItem> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val userId = obj.optString("userId").trim()
                    val conversationId = obj.optString("conversationId").trim()
                    val text = obj.optString("text")
                    val scheduledAt = obj.optLong("scheduledAtMillis", 0L)
                    if (id.isNotBlank() && userId.isNotBlank() && conversationId.isNotBlank() && text.isNotBlank() && scheduledAt > 0L) {
                        add(
                            ScheduledMessageItem(
                                id = id,
                                userId = userId,
                                conversationId = conversationId,
                                conversationTitle = obj.optString("conversationTitle", "Chat"),
                                senderName = obj.optString("senderName", "Member"),
                                text = text,
                                scheduledAtMillis = scheduledAt,
                            )
                        )
                    }
                }
            }.sortedBy { it.scheduledAtMillis }
        }.getOrDefault(emptyList())
    }

    fun filterDueItems(items: List<ScheduledMessageItem>, nowMs: Long): List<ScheduledMessageItem> =
        items.filter { it.scheduledAtMillis <= nowMs }.sortedBy { it.scheduledAtMillis }
}

internal class ScheduledSendClaimTracker {
    private val lock = Any()
    private val inFlightIds = mutableSetOf<String>()

    fun tryClaim(itemId: String): Boolean = synchronized(lock) {
        if (itemId.isBlank()) return false
        inFlightIds.add(itemId)
    }

    fun release(itemId: String) = synchronized(lock) {
        inFlightIds.remove(itemId)
    }
}

object ScheduledMessagesStore {
    const val EXTRA_USER_ID = "extra_sched_user_id"
    const val EXTRA_ITEM_ID = "extra_sched_item_id"
    const val ACTION_TRIGGER_SCHEDULED = "com.example.action.SEND_SCHEDULED_MESSAGE"

    private val lock = Any()
    private val claimTracker = ScheduledSendClaimTracker()
    private val _changes = MutableStateFlow(0L)
    val changes: StateFlow<Long> = _changes.asStateFlow()

    fun schedule(context: Context, item: ScheduledMessageItem) {
        val appCtx = context.applicationContext
        synchronized(lock) {
            val existing = readItemsLocked(appCtx, item.userId)
                .filterNot { it.id == item.id }
            val updated = (existing + item).sortedBy { it.scheduledAtMillis }
            writeItemsLocked(appCtx, item.userId, updated)
        }
        scheduleAlarm(appCtx, item)
        _changes.value = _changes.value + 1L
    }

    fun listForUser(context: Context, userId: String): List<ScheduledMessageItem> {
        if (userId.isBlank()) return emptyList()
        synchronized(lock) {
            return readItemsLocked(context.applicationContext, userId)
        }
    }

    fun listForConversation(
        context: Context,
        userId: String,
        conversationId: String,
    ): List<ScheduledMessageItem> {
        if (userId.isBlank() || conversationId.isBlank()) return emptyList()
        return listForUser(context, userId).filter { it.conversationId == conversationId }
    }

    fun getById(
        context: Context,
        userId: String,
        itemId: String,
    ): ScheduledMessageItem? = listForUser(context, userId).firstOrNull { it.id == itemId }

    fun dueItemsForUser(
        context: Context,
        userId: String,
        nowMs: Long = System.currentTimeMillis(),
    ): List<ScheduledMessageItem> = ScheduledMessagesSerializer.filterDueItems(listForUser(context, userId), nowMs)

    fun tryClaimInFlight(
        context: Context,
        userId: String,
        itemId: String,
    ): ScheduledMessageItem? {
        if (userId.isBlank() || itemId.isBlank()) return null
        val appCtx = context.applicationContext
        synchronized(lock) {
            val item = readItemsLocked(appCtx, userId).firstOrNull { it.id == itemId } ?: return null
            if (!claimTracker.tryClaim(itemId)) return null
            return item
        }
    }

    fun releaseInFlight(itemId: String) {
        if (itemId.isBlank()) return
        synchronized(lock) {
            claimTracker.release(itemId)
        }
    }

    fun remove(context: Context, userId: String, itemId: String) {
        val appCtx = context.applicationContext
        synchronized(lock) {
            claimTracker.release(itemId)
            val current = readItemsLocked(appCtx, userId)
            val filtered = current.filterNot { it.id == itemId }
            if (filtered.size != current.size) {
                writeItemsLocked(appCtx, userId, filtered)
            }
        }
        cancelAlarm(appCtx, userId, itemId)
        _changes.value = _changes.value + 1L
    }

    private fun scheduleAlarm(context: Context, item: ScheduledMessageItem) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context, item.userId, item.id)
        val triggerAt = item.scheduledAtMillis.coerceAtLeast(System.currentTimeMillis() + 5_000L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } else {
            runCatching {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }
    }

    private fun cancelAlarm(context: Context, userId: String, itemId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildPendingIntent(context, userId, itemId)
        runCatching { alarmManager.cancel(pi) }
    }

    private fun buildPendingIntent(
        context: Context,
        userId: String,
        itemId: String,
    ): PendingIntent {
        val intent = Intent(context, ScheduledMessageAlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_SCHEDULED
            putExtra(EXTRA_USER_ID, userId)
            putExtra(EXTRA_ITEM_ID, itemId)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, itemId.hashCode(), intent, flags)
    }

    private fun storeFile(context: Context, userId: String): File {
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifBlank { "default" }
        return File(context.filesDir, "scheduled_messages_$safeUid.json")
    }

    private fun readItemsLocked(context: Context, userId: String): List<ScheduledMessageItem> {
        val file = storeFile(context, userId)
        if (!file.exists()) return emptyList()
        val raw = runCatching { file.readText() }.getOrDefault("")
        return ScheduledMessagesSerializer.fromJsonString(raw)
    }

    private fun writeItemsLocked(
        context: Context,
        userId: String,
        items: List<ScheduledMessageItem>,
    ) {
        val file = storeFile(context, userId)
        runCatching {
            file.writeText(ScheduledMessagesSerializer.toJsonString(items))
        }
    }
}
