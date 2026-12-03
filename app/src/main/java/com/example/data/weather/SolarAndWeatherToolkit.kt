package com.example.data.weather

import android.content.Context
import com.example.widget.FaizoHomeWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

data class CityLocationPreset(
    val key: String,
    val nameEn: String,
    val nameBn: String,
    val lat: Double,
    val lon: Double,
)

data class SolarTimes(
    val sunriseMinutesLocal: Double,
    val sunsetMinutesLocal: Double,
    val solarNoonMinutesLocal: Double,
    val daylightMinutes: Int,
    val sunProgressFraction: Float,
    val isDaytime: Boolean,
)

data class DailyForecastPoint(
    val dateIso: String,
    val weatherCode: Int,
    val tempMaxC: Double,
    val tempMinC: Double,
    val precipProbMax: Int,
)

data class LiveWeatherSnapshot(
    val locationLabel: String,
    val latitude: Double,
    val longitude: Double,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidityPercent: Int,
    val windKmh: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val rainChancePercent: Int,
    val dailyForecast: List<DailyForecastPoint>,
    val fetchedAtMillis: Long,
    val isFromCache: Boolean = false,
)

object SolarCalculator {
    val BD_PRESETS: List<CityLocationPreset> = listOf(
        CityLocationPreset("dhaka", "Dhaka", "ঢাকা", 23.8103, 90.4125),
        CityLocationPreset("chattogram", "Chattogram", "চট্টগ্রাম", 22.3569, 91.7832),
        CityLocationPreset("sylhet", "Sylhet", "সিলেট", 24.8949, 91.8687),
        CityLocationPreset("rajshahi", "Rajshahi", "রাজশাহী", 24.3745, 88.6042),
        CityLocationPreset("khulna", "Khulna", "খুলনা", 22.8456, 89.5403),
        CityLocationPreset("coxsbazar", "Cox's Bazar", "কক্সবাজার", 21.4272, 92.0058),
    )

    fun calculateSunTimes(
        latitude: Double,
        longitude: Double,
        epochMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): SolarTimes {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = epochMillis
        }
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val tzOffsetMinutes = timeZone.getOffset(epochMillis) / 60_000.0
        val currentLocalMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60.0 +
            cal.get(Calendar.MINUTE) +
            cal.get(Calendar.SECOND) / 60.0

        val gamma = (2.0 * Math.PI / 365.0) * (dayOfYear - 1)
        val eqTime = 229.18 * (
            0.000075 +
                0.001868 * cos(gamma) -
                0.032077 * sin(gamma) -
                0.014615 * cos(2.0 * gamma) -
                0.040849 * sin(2.0 * gamma)
            )
        val decl = 0.006918 -
            0.399912 * cos(gamma) +
            0.070257 * sin(gamma) -
            0.006758 * cos(2.0 * gamma) +
            0.000907 * sin(2.0 * gamma) -
            0.002697 * cos(3.0 * gamma) +
            0.00148 * sin(3.0 * gamma)

        val latRad = Math.toRadians(latitude.coerceIn(-66.0, 66.0))
        val cosHa = (cos(Math.toRadians(90.833)) / (cos(latRad) * cos(decl))) -
            tan(latRad) * tan(decl)
        val clampedCosHa = cosHa.coerceIn(-1.0, 1.0)
        val haDeg = Math.toDegrees(acos(clampedCosHa))

        val sunriseUtc = 720.0 - 4.0 * (longitude + haDeg) - eqTime
        val sunsetUtc = 720.0 - 4.0 * (longitude - haDeg) - eqTime
        val noonUtc = 720.0 - 4.0 * longitude - eqTime

        val sunriseLocal = wrapMinutes(sunriseUtc + tzOffsetMinutes)
        val sunsetLocal = wrapMinutes(sunsetUtc + tzOffsetMinutes)
        val noonLocal = wrapMinutes(noonUtc + tzOffsetMinutes)

        val daylightMins = ((sunsetLocal - sunriseLocal + 1440.0) % 1440.0).roundToInt().coerceIn(0, 1440)
        val isDay = currentLocalMinutes in sunriseLocal..sunsetLocal
        val progress = when {
            daylightMins <= 0 -> 0f
            currentLocalMinutes <= sunriseLocal -> 0f
            currentLocalMinutes >= sunsetLocal -> 1f
            else -> ((currentLocalMinutes - sunriseLocal) / daylightMins.toDouble()).toFloat().coerceIn(0f, 1f)
        }

        return SolarTimes(
            sunriseMinutesLocal = sunriseLocal,
            sunsetMinutesLocal = sunsetLocal,
            solarNoonMinutesLocal = noonLocal,
            daylightMinutes = daylightMins,
            sunProgressFraction = progress,
            isDaytime = isDay,
        )
    }

    private fun wrapMinutes(mins: Double): Double {
        val mod = mins % 1440.0
        return if (mod < 0.0) mod + 1440.0 else mod
    }

    fun formatMinutesAmPm(minutes: Double): String {
        val rounded = minutes.roundToInt().coerceIn(0, 1439)
        val h24 = rounded / 60
        val m = rounded % 60
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%d:%02d %s", h12, m, amPm)
    }

    fun formatDaylightDuration(minutes: Int, isBangla: Boolean): String {
        val h = minutes / 60
        val m = minutes % 60
        return if (isBangla) "${h}ঘ ${m}মি" else "${h}h ${m}m"
    }
}

enum class PrayerWaqt {
    FAJR,
    DHUHR,
    ASR,
    MAGHRIB,
    ISHA,
}

data class PrayerTimesSnapshot(
    val fajrMinutesLocal: Double,
    val sunriseMinutesLocal: Double,
    val dhuhrMinutesLocal: Double,
    val asrMinutesLocal: Double,
    val maghribMinutesLocal: Double,
    val ishaMinutesLocal: Double,
    val hanafiAsr: Boolean,
    val nextWaqt: PrayerWaqt,
    val minutesUntilNextWaqt: Int,
    val isFastingWindowDay: Boolean,
    val minutesUntilIftarOrSehri: Int,
)

object PrayerTimesCalculator {
    private const val FAJR_ISHA_DEPRESSION_DEG = 18.0 // Karachi / Islamic Foundation BD

    fun calculate(
        latitude: Double,
        longitude: Double,
        hanafiAsr: Boolean = true,
        epochMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): PrayerTimesSnapshot {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = epochMillis
        }
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val tzOffsetMinutes = timeZone.getOffset(epochMillis) / 60_000.0
        val currentLocalMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60.0 +
            cal.get(Calendar.MINUTE) +
            cal.get(Calendar.SECOND) / 60.0

        val gamma = (2.0 * Math.PI / 365.0) * (dayOfYear - 1)
        val eqTime = 229.18 * (
            0.000075 +
                0.001868 * cos(gamma) -
                0.032077 * sin(gamma) -
                0.014615 * cos(2.0 * gamma) -
                0.040849 * sin(2.0 * gamma)
            )
        val decl = 0.006918 -
            0.399912 * cos(gamma) +
            0.070257 * sin(gamma) -
            0.006758 * cos(2.0 * gamma) +
            0.000907 * sin(2.0 * gamma) -
            0.002697 * cos(3.0 * gamma) +
            0.00148 * sin(3.0 * gamma)

        val latRad = Math.toRadians(latitude.coerceIn(-66.0, 66.0))
        val noonUtc = 720.0 - 4.0 * longitude - eqTime
        val noonLocal = wrapMinutes(noonUtc + tzOffsetMinutes)

        fun hourAngleMinutesForAltitude(altitudeDeg: Double): Double {
            val cosHa = (sin(Math.toRadians(altitudeDeg)) - sin(latRad) * sin(decl)) /
                (cos(latRad) * cos(decl))
            val clamped = cosHa.coerceIn(-1.0, 1.0)
            return Math.toDegrees(acos(clamped)) * 4.0
        }

        val sunriseSpan = hourAngleMinutesForAltitude(-0.833)
        val fajrIshaSpan = hourAngleMinutesForAltitude(-FAJR_ISHA_DEPRESSION_DEG)

        val shadowFactor = if (hanafiAsr) 2.0 else 1.0
        val asrAltDeg = Math.toDegrees(
            kotlin.math.atan(1.0 / (shadowFactor + tan(kotlin.math.abs(latRad - decl))))
        )
        val asrSpan = hourAngleMinutesForAltitude(asrAltDeg)

        val fajrLocal = wrapMinutes(noonLocal - fajrIshaSpan)
        val sunriseLocal = wrapMinutes(noonLocal - sunriseSpan)
        val dhuhrLocal = wrapMinutes(noonLocal + 2.0)
        val asrLocal = wrapMinutes(noonLocal + asrSpan)
        val sunsetLocal = wrapMinutes(noonLocal + sunriseSpan)
        val maghribLocal = wrapMinutes(sunsetLocal + 1.0)
        val ishaLocal = wrapMinutes(noonLocal + fajrIshaSpan)

        val schedule = listOf(
            PrayerWaqt.FAJR to fajrLocal,
            PrayerWaqt.DHUHR to dhuhrLocal,
            PrayerWaqt.ASR to asrLocal,
            PrayerWaqt.MAGHRIB to maghribLocal,
            PrayerWaqt.ISHA to ishaLocal,
        )
        val nextPair = schedule.firstOrNull { (_, timeMin) -> timeMin > currentLocalMinutes }
        val (nextWaqt, minsUntilNext) = if (nextPair != null) {
            nextPair.first to (nextPair.second - currentLocalMinutes).roundToInt().coerceAtLeast(1)
        } else {
            PrayerWaqt.FAJR to ((1440.0 - currentLocalMinutes) + fajrLocal).roundToInt().coerceAtLeast(1)
        }

        val isFastingDay = currentLocalMinutes >= fajrLocal && currentLocalMinutes < maghribLocal
        val minsToIftarOrSehri = if (isFastingDay) {
            (maghribLocal - currentLocalMinutes).roundToInt().coerceAtLeast(1)
        } else if (currentLocalMinutes < fajrLocal) {
            (fajrLocal - currentLocalMinutes).roundToInt().coerceAtLeast(1)
        } else {
            ((1440.0 - currentLocalMinutes) + fajrLocal).roundToInt().coerceAtLeast(1)
        }

        return PrayerTimesSnapshot(
            fajrMinutesLocal = fajrLocal,
            sunriseMinutesLocal = sunriseLocal,
            dhuhrMinutesLocal = dhuhrLocal,
            asrMinutesLocal = asrLocal,
            maghribMinutesLocal = maghribLocal,
            ishaMinutesLocal = ishaLocal,
            hanafiAsr = hanafiAsr,
            nextWaqt = nextWaqt,
            minutesUntilNextWaqt = minsUntilNext,
            isFastingWindowDay = isFastingDay,
            minutesUntilIftarOrSehri = minsToIftarOrSehri,
        )
    }

    private fun wrapMinutes(mins: Double): Double {
        val mod = mins % 1440.0
        return if (mod < 0.0) mod + 1440.0 else mod
    }
}

object OpenMeteoWeatherClient {
    private const val PREFS_NAME = "faizo_weather_cache"
    private const val KEY_JSON = "cached_json"
    private const val KEY_LABEL = "cached_label"
    private const val KEY_PRESET_KEY = "selected_preset_key"
    private const val KEY_LAT = "cached_lat"
    private const val KEY_LON = "cached_lon"
    private const val KEY_FETCHED_AT = "cached_fetched_at"
    private const val KEY_HANAFI_ASR = "prayer_hanafi_asr"

    private val _locationFlow = kotlinx.coroutines.flow.MutableStateFlow(
        Triple("dhaka", 23.8103, 90.4125)
    )
    val locationFlow: kotlinx.coroutines.flow.StateFlow<Triple<String, Double, Double>> = _locationFlow

    private val _hanafiAsrFlow = kotlinx.coroutines.flow.MutableStateFlow(true)
    val hanafiAsrFlow: kotlinx.coroutines.flow.StateFlow<Boolean> = _hanafiAsrFlow

    fun loadSavedLocation(context: Context): Triple<String, Double, Double> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val presetKey = prefs.getString(KEY_PRESET_KEY, "dhaka") ?: "dhaka"
        val lat = prefs.getFloat(KEY_LAT, 23.8103f).toDouble()
        val lon = prefs.getFloat(KEY_LON, 90.4125f).toDouble()
        val triple = Triple(presetKey, lat, lon)
        _locationFlow.value = triple
        return triple
    }

    fun saveSelectedLocation(context: Context, keyOrCustom: String, lat: Double, lon: Double) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_PRESET_KEY, keyOrCustom)
            .putFloat(KEY_LAT, lat.toFloat())
            .putFloat(KEY_LON, lon.toFloat())
            .apply()
        _locationFlow.value = Triple(keyOrCustom, lat, lon)
        runCatching { FaizoHomeWidgetProvider.refreshAllWidgets(context.applicationContext) }
    }

    fun loadHanafiAsr(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_HANAFI_ASR, true)
        _hanafiAsrFlow.value = enabled
        return enabled
    }

    fun saveHanafiAsr(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_HANAFI_ASR, enabled)
            .apply()
        _hanafiAsrFlow.value = enabled
        runCatching { FaizoHomeWidgetProvider.refreshAllWidgets(context.applicationContext) }
    }

    fun loadCachedWeather(context: Context): LiveWeatherSnapshot? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_JSON, null) ?: return null
        val label = prefs.getString(KEY_LABEL, "Dhaka") ?: "Dhaka"
        val lat = prefs.getFloat(KEY_LAT, 23.8103f).toDouble()
        val lon = prefs.getFloat(KEY_LON, 90.4125f).toDouble()
        val fetchedAt = prefs.getLong(KEY_FETCHED_AT, 0L)
        return parseOpenMeteoResponse(
            jsonText = raw,
            locationLabel = label,
            latitude = lat,
            longitude = lon,
            fetchedAtMillis = fetchedAt,
            isFromCache = true,
        )
    }

    suspend fun fetchLiveWeather(
        context: Context,
        locationLabel: String,
        latitude: Double,
        longitude: Double,
    ): Result<LiveWeatherSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&forecast_days=4&timezone=auto",
                latitude,
                longitude,
            )
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9_000
                readTimeout = 9_000
                requestMethod = "GET"
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("Weather HTTP $code")
                }
                val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                val now = System.currentTimeMillis()
                val parsed = parseOpenMeteoResponse(
                    jsonText = body,
                    locationLabel = locationLabel,
                    latitude = latitude,
                    longitude = longitude,
                    fetchedAtMillis = now,
                    isFromCache = false,
                ) ?: error("Invalid weather payload")

                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                    .putString(KEY_JSON, body)
                    .putString(KEY_LABEL, locationLabel)
                    .putFloat(KEY_LAT, latitude.toFloat())
                    .putFloat(KEY_LON, longitude.toFloat())
                    .putLong(KEY_FETCHED_AT, now)
                    .apply()
                parsed
            } finally {
                conn.disconnect()
            }
        }
    }

    internal fun parseOpenMeteoResponse(
        jsonText: String,
        locationLabel: String,
        latitude: Double,
        longitude: Double,
        fetchedAtMillis: Long,
        isFromCache: Boolean,
    ): LiveWeatherSnapshot? {
        return runCatching {
            val root = JSONObject(jsonText)
            val current = root.getJSONObject("current")
            val temp = current.optDouble("temperature_2m", 0.0)
            val feels = current.optDouble("apparent_temperature", temp)
            val humidity = current.optInt("relative_humidity_2m", 0)
            val wind = current.optDouble("wind_speed_10m", 0.0)
            val wCode = current.optInt("weather_code", 0)
            val isDay = current.optInt("is_day", 1) == 1

            val dailyObj = root.optJSONObject("daily")
            val dailyList = mutableListOf<DailyForecastPoint>()
            var todayRainChance = 0
            if (dailyObj != null) {
                val times = dailyObj.optJSONArray("time")
                val codes = dailyObj.optJSONArray("weather_code")
                val maxArr = dailyObj.optJSONArray("temperature_2m_max")
                val minArr = dailyObj.optJSONArray("temperature_2m_min")
                val rainArr = dailyObj.optJSONArray("precipitation_probability_max")
                val count = times?.length() ?: 0
                for (i in 0 until count) {
                    val rainPct = rainArr?.optInt(i, 0) ?: 0
                    if (i == 0) todayRainChance = rainPct
                    dailyList += DailyForecastPoint(
                        dateIso = times?.optString(i, "") ?: "",
                        weatherCode = codes?.optInt(i, 0) ?: 0,
                        tempMaxC = maxArr?.optDouble(i, temp) ?: temp,
                        tempMinC = minArr?.optDouble(i, temp) ?: temp,
                        precipProbMax = rainPct,
                    )
                }
            }

            LiveWeatherSnapshot(
                locationLabel = locationLabel,
                latitude = latitude,
                longitude = longitude,
                temperatureC = temp,
                feelsLikeC = feels,
                humidityPercent = humidity,
                windKmh = wind,
                weatherCode = wCode,
                isDay = isDay,
                rainChancePercent = todayRainChance,
                dailyForecast = dailyList,
                fetchedAtMillis = fetchedAtMillis,
                isFromCache = isFromCache,
            )
        }.getOrNull()
    }

    fun describeWeatherCode(code: Int, isDay: Boolean, isBangla: Boolean): Pair<String, String> {
        return when (code) {
            0 -> (if (isDay) "☀️" else "🌙") to (if (isBangla) "পরিষ্কার আকাশ" else "Clear sky")
            1, 2 -> (if (isDay) "🌤️" else "☁️") to (if (isBangla) "আংশিক মেঘলা" else "Partly cloudy")
            3 -> "☁️" to (if (isBangla) "ঘন মেঘলা" else "Overcast")
            45, 48 -> "🌫️" to (if (isBangla) "কুয়াশাচ্ছন্ন" else "Foggy")
            51, 53, 55, 56, 57 -> "🌦️" to (if (isBangla) "গুঁড়ি গুঁড়ি বৃষ্টি" else "Light drizzle")
            61, 63, 65, 66, 67 -> "🌧️" to (if (isBangla) "বৃষ্টিপাত" else "Rain")
            71, 73, 75, 77 -> "❄️" to (if (isBangla) "তুষারপাত" else "Snow")
            80, 81, 82 -> "🌦️" to (if (isBangla) "দমকা বৃষ্টি" else "Rain showers")
            95, 96, 99 -> "⛈️" to (if (isBangla) "বজ্রসহ ঝড়বৃষ্টি" else "Thunderstorm")
            else -> (if (isDay) "⛅" else "🌙") to (if (isBangla) "স্বাভাবিক আবহাওয়া" else "Mild weather")
        }
    }
}
