package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.weather.OpenMeteoWeatherClient
import com.example.data.weather.PrayerTimesCalculator
import com.example.data.weather.PrayerWaqt
import com.example.data.weather.SolarCalculator
import java.util.TimeZone

data class HomeWidgetDisplaySnapshot(
    val cityLabel: String,
    val unreadBadge: String,
    val nextWaqtTitle: String,
    val nextWaqtCountdown: String,
    val fastingLabel: String,
    val fastingCountdown: String,
    val footerText: String,
)

object FaizoHomeWidgetStore {
    private const val PREFS_NAME = "faizo_widget_cache"
    private const val KEY_UNREAD_COUNT = "unread_count"
    private const val KEY_IS_BANGLA = "is_bangla"
    private const val KEY_PRIVACY_LOCKED = "is_privacy_locked"

    fun updateCacheAndRefresh(
        context: Context,
        unreadCount: Int? = null,
        isBangla: Boolean? = null,
        isPrivacyLocked: Boolean? = null,
    ) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            if (unreadCount != null) putInt(KEY_UNREAD_COUNT, unreadCount.coerceAtLeast(0))
            if (isBangla != null) putBoolean(KEY_IS_BANGLA, isBangla)
            if (isPrivacyLocked != null) putBoolean(KEY_PRIVACY_LOCKED, isPrivacyLocked)
        }.apply()
        FaizoHomeWidgetProvider.refreshAllWidgets(appContext)
    }

    fun loadDisplaySnapshot(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): HomeWidgetDisplaySnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val unreadCount = prefs.getInt(KEY_UNREAD_COUNT, 0).coerceAtLeast(0)
        val isBangla = prefs.getBoolean(KEY_IS_BANGLA, false)
        val isPrivacyLocked = prefs.getBoolean(KEY_PRIVACY_LOCKED, false)
        val (cityKey, lat, lon) = OpenMeteoWeatherClient.loadSavedLocation(context)
        val hanafiAsr = OpenMeteoWeatherClient.loadHanafiAsr(context)
        return buildWidgetDisplaySnapshot(
            cityKey = cityKey,
            latitude = lat,
            longitude = lon,
            hanafiAsr = hanafiAsr,
            unreadCount = unreadCount,
            isBangla = isBangla,
            isPrivacyLocked = isPrivacyLocked,
            nowMillis = nowMillis,
            timeZone = timeZone,
        )
    }

    fun buildWidgetDisplaySnapshot(
        cityKey: String,
        latitude: Double,
        longitude: Double,
        hanafiAsr: Boolean,
        unreadCount: Int,
        isBangla: Boolean,
        isPrivacyLocked: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): HomeWidgetDisplaySnapshot {
        val preset = SolarCalculator.BD_PRESETS.firstOrNull { it.key == cityKey }
        val cityName = when {
            preset != null -> if (isBangla) preset.nameBn else preset.nameEn
            cityKey == "gps" -> if (isBangla) "জিপিএস অবস্থান" else "GPS Location"
            else -> if (isBangla) "ঢাকা" else "Dhaka"
        }

        val prayer = PrayerTimesCalculator.calculate(
            latitude = latitude,
            longitude = longitude,
            hanafiAsr = hanafiAsr,
            epochMillis = nowMillis,
            timeZone = timeZone,
        )

        val nextWaqtName = when (prayer.nextWaqt) {
            PrayerWaqt.FAJR -> if (isBangla) "ফজর" else "Fajr"
            PrayerWaqt.DHUHR -> if (isBangla) "যোহর" else "Dhuhr"
            PrayerWaqt.ASR -> if (isBangla) "আসর" else "Asr"
            PrayerWaqt.MAGHRIB -> if (isBangla) "মাগরিব" else "Maghrib"
            PrayerWaqt.ISHA -> if (isBangla) "এশা" else "Isha"
        }
        val nextWaqtLocalMin = when (prayer.nextWaqt) {
            PrayerWaqt.FAJR -> prayer.fajrMinutesLocal
            PrayerWaqt.DHUHR -> prayer.dhuhrMinutesLocal
            PrayerWaqt.ASR -> prayer.asrMinutesLocal
            PrayerWaqt.MAGHRIB -> prayer.maghribMinutesLocal
            PrayerWaqt.ISHA -> prayer.ishaMinutesLocal
        }

        val nextTitle = if (isBangla) "পরবর্তী: $nextWaqtName" else "Next: $nextWaqtName"
        val nextCountdown = "${SolarCalculator.formatMinutesAmPm(nextWaqtLocalMin)} • ${formatShortCountdown(prayer.minutesUntilNextWaqt, isBangla)}"

        val fastingLabel = if (prayer.isFastingWindowDay) {
            if (isBangla) "ইফতার" else "Iftar"
        } else {
            if (isBangla) "সেহরি শেষ" else "Sehri Ends"
        }
        val fastingMin = if (prayer.isFastingWindowDay) prayer.maghribMinutesLocal else prayer.fajrMinutesLocal
        val fastingCountdown = "${SolarCalculator.formatMinutesAmPm(fastingMin)} • ${formatShortCountdown(prayer.minutesUntilIftarOrSehri, isBangla)}"

        val unreadBadge = when {
            isPrivacyLocked -> if (isBangla) "লকড" else "Private"
            unreadCount <= 0 -> if (isBangla) "সব পড়া হয়েছে" else "All caught up"
            isBangla -> "$unreadCount আনরিড"
            else -> "$unreadCount unread"
        }

        val footerText = if (isBangla) {
            "ট্যাপ করে চ্যাট ও নামাজের সম্পূর্ণ সময়সূচি দেখুন"
        } else {
            "Tap to open FaizoWorld chats & prayer schedule"
        }

        return HomeWidgetDisplaySnapshot(
            cityLabel = if (isBangla) "$cityName • অফলাইন নামাজ" else "$cityName • Offline Prayer",
            unreadBadge = unreadBadge,
            nextWaqtTitle = nextTitle,
            nextWaqtCountdown = nextCountdown,
            fastingLabel = fastingLabel,
            fastingCountdown = fastingCountdown,
            footerText = footerText,
        )
    }

    private fun formatShortCountdown(totalMins: Int, isBangla: Boolean): String {
        val safe = totalMins.coerceAtLeast(1)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && isBangla -> "${h}ঘ ${m}মি পর"
            h > 0 -> "in ${h}h ${m}m"
            isBangla -> "${m}মি পর"
            else -> "in ${m}m"
        }
    }
}

class FaizoHomeWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        updateWidgetIds(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_WIDGET) {
            refreshAllWidgets(context)
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.example.widget.ACTION_REFRESH_WIDGET"

        fun refreshAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, FaizoHomeWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                updateWidgetIds(context, manager, ids)
            }
        }

        fun requestPinWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val manager = AppWidgetManager.getInstance(context) ?: return false
            if (!manager.isRequestPinAppWidgetSupported) return false
            val provider = ComponentName(context, FaizoHomeWidgetProvider::class.java)
            return manager.requestPinAppWidget(provider, null, null)
        }

        private fun updateWidgetIds(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
        ) {
            val snap = FaizoHomeWidgetStore.loadDisplaySnapshot(context)
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                9101,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val refreshIntent = Intent(context, FaizoHomeWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                9102,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.faizo_home_widget).apply {
                    setTextViewText(R.id.widget_city_text, snap.cityLabel)
                    setTextViewText(R.id.widget_unread_badge, snap.unreadBadge)
                    setTextViewText(R.id.widget_prayer_title, snap.nextWaqtTitle)
                    setTextViewText(R.id.widget_prayer_countdown, snap.nextWaqtCountdown)
                    setTextViewText(R.id.widget_fasting_label, snap.fastingLabel)
                    setTextViewText(R.id.widget_fasting_time, snap.fastingCountdown)
                    setTextViewText(R.id.widget_footer_text, snap.footerText)
                    setOnClickPendingIntent(R.id.widget_root, openPending)
                    setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPending)
                }
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
