package hr.divanguz.homepanel.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import hr.divanguz.homepanel.weather.WeatherProvider
import hr.divanguz.homepanel.widget.Look

data class HaSettings(
    // Nothing personal is built in: everything below is entered or picked after installing.
    val internalUrl: String = "",
    val externalUrl: String = "",
    val token: String = "",
    val weatherEntity: String = "weather.forecast_home",
    /** Blank until "Test HA" finds a sensor with device_class aqi, or the user fills it in. */
    val aqiEntity: String = "",
    /** The phone's device_tracker from the HA companion app; blank until "Test HA" finds it. */
    val phoneEntity: String = "",
    val carAddressEntity: String = "",
    val rangeEntity: String = "",
    val rangeFallbackEntity: String = "",
    val carImageEntity: String = "",
    val locationEntity: String = "",
    /** Car lock (lock.* or a binary_sensor with device_class lock); blank until "Test" finds one. */
    val lockEntity: String = "",
    /** Where "Since …" comes from: a timestamp sensor's value, or any entity's last change. Blank: the parked address's. */
    val sinceEntity: String = "",
) {
    val isConfigured: Boolean get() = token.isNotBlank() && (internalUrl.isNotBlank() || externalUrl.isNotBlank())
}

/** All settings, the token included, live in EncryptedSharedPreferences. */
class Settings private constructor(private val prefs: SharedPreferences) {

    fun ha(): HaSettings {
        val d = HaSettings()
        return HaSettings(
            internalUrl = prefs.getString(INTERNAL_URL, d.internalUrl)!!,
            externalUrl = prefs.getString(EXTERNAL_URL, d.externalUrl)!!,
            token = prefs.getString(TOKEN, d.token)!!,
            weatherEntity = prefs.getString(WEATHER, d.weatherEntity)!!,
            aqiEntity = prefs.getString(AQI, d.aqiEntity)!!,
            phoneEntity = prefs.getString(PHONE, d.phoneEntity)!!,
            carAddressEntity = prefs.getString(CAR_ADDRESS, d.carAddressEntity)!!,
            rangeEntity = prefs.getString(RANGE, d.rangeEntity)!!,
            rangeFallbackEntity = prefs.getString(RANGE_FALLBACK, d.rangeFallbackEntity)!!,
            carImageEntity = prefs.getString(CAR_IMAGE, d.carImageEntity)!!,
            locationEntity = prefs.getString(LOCATION, d.locationEntity)!!,
            lockEntity = prefs.getString(LOCK, d.lockEntity)!!,
            sinceEntity = prefs.getString(SINCE_ENTITY, d.sinceEntity)!!,
        )
    }

    fun saveHa(s: HaSettings) {
        prefs.edit()
            .putString(INTERNAL_URL, s.internalUrl.trim().trimEnd('/'))
            .putString(EXTERNAL_URL, s.externalUrl.trim().trimEnd('/'))
            .putString(TOKEN, s.token.trim())
            .putString(WEATHER, s.weatherEntity.trim())
            .putString(AQI, s.aqiEntity.trim())
            .putString(PHONE, s.phoneEntity.trim())
            .putString(CAR_ADDRESS, s.carAddressEntity.trim())
            .putString(RANGE, s.rangeEntity.trim())
            .putString(RANGE_FALLBACK, s.rangeFallbackEntity.trim())
            .putString(CAR_IMAGE, s.carImageEntity.trim())
            .putString(LOCATION, s.locationEntity.trim())
            .putString(LOCK, s.lockEntity.trim())
            .putString(SINCE_ENTITY, s.sinceEntity.trim())
            .apply()
    }

    /** claude.ai session from the sign-in WebView. Secrets: only ever stored here. */
    var claudeSession: String?
        get() = prefs.getString(CLAUDE_SESSION, null)
        set(v) = prefs.edit().putString(CLAUDE_SESSION, v).apply()
    var claudeClearance: String?
        get() = prefs.getString(CLAUDE_CF, null)
        set(v) = prefs.edit().putString(CLAUDE_CF, v).apply()
    /** The WebView's User-Agent: cf_clearance is only honoured with the UA that earned it. */
    var claudeUserAgent: String?
        get() = prefs.getString(CLAUDE_UA, null)
        set(v) = prefs.edit().putString(CLAUDE_UA, v).apply()
    var claudeOrgId: String?
        get() = prefs.getString(CLAUDE_ORG, null)
        set(v) = prefs.edit().putString(CLAUDE_ORG, v).apply()

    fun clearClaude() {
        prefs.edit().remove(CLAUDE_SESSION).remove(CLAUDE_CF).remove(CLAUDE_UA).remove(CLAUDE_ORG).apply()
    }

    /** Shown on the widget's car label; blank shows a generic "Car". */
    var carName: String
        get() = prefs.getString(CAR_NAME, null).orEmpty()
        set(v) = prefs.edit().putString(CAR_NAME, v.trim()).apply()

    /** App opened by tapping the car (package name); blank opens Home Assistant. */
    var carApp: String
        get() = prefs.getString(CAR_APP, null).orEmpty()
        set(v) = prefs.edit().putString(CAR_APP, v).apply()

    /** App opened by tapping the weather (package name); blank opens Samsung Weather. */
    var weatherApp: String
        get() = prefs.getString(WEATHER_APP, null).orEmpty()
        set(v) = prefs.edit().putString(WEATHER_APP, v).apply()

    /** Car zone split in two tap areas: the map half opens [carApp], the text half [carApp2]. */
    var carSplitTap: Boolean
        get() = prefs.getBoolean(CAR_SPLIT_TAP, false)
        set(v) = prefs.edit().putBoolean(CAR_SPLIT_TAP, v).apply()

    /** App for the text half when the car zone is split; blank opens Home Assistant. */
    var carApp2: String
        get() = prefs.getString(CAR_APP_2, null).orEmpty()
        set(v) = prefs.edit().putString(CAR_APP_2, v).apply()

    /** "Since today 14:20" under the address: when the parked address last changed in HA. */
    var carSince: Boolean
        get() = prefs.getBoolean(CAR_SINCE, false)
        set(v) = prefs.edit().putBoolean(CAR_SINCE, v).apply()

    /** How far ahead the calendar list reaches: 7, 14 or 30 days. */
    var calendarDays: Int
        get() = prefs.getInt(CALENDAR_DAYS, 14)
        set(v) = prefs.edit().putInt(CALENDAR_DAYS, v).apply()

    /** Calendars (CalendarContract ids) left out of the widget. */
    var hiddenCalendars: Set<Long>
        get() = prefs.getString(HIDDEN_CALENDARS, null).orEmpty().split(',').mapNotNull { it.trim().toLongOrNull() }.toSet()
        set(v) = prefs.edit().putString(HIDDEN_CALENDARS, v.joinToString(",")).apply()

    /** HA to-do lists (todo.*, e.g. Google Tasks) whose open items join the calendar list. */
    var taskLists: List<String>
        get() = prefs.getString(TASK_LISTS, null).orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
        set(v) = prefs.edit().putString(TASK_LISTS, v.joinToString(",")).apply()

    /** Calendar and tasks as two columns instead of one list with an All · Calendar · Tasks switch. */
    var tasksSideBySide: Boolean
        get() = prefs.getBoolean(TASKS_SIDE_BY_SIDE, false)
        set(v) = prefs.edit().putBoolean(TASKS_SIDE_BY_SIDE, v).apply()

    /** The list the last task was added to, picked first next time. */
    var lastTaskList: String
        get() = prefs.getString(LAST_TASK_LIST, null).orEmpty()
        set(v) = prefs.edit().putString(LAST_TASK_LIST, v).apply()

    /** Weather is fetched at most this often (minutes), unless refreshed by hand or after a move. */
    var weatherEveryMin: Int
        get() = prefs.getInt(WEATHER_EVERY_MIN, 60)
        set(v) = prefs.edit().putInt(WEATHER_EVERY_MIN, v).apply()

    /** Moving this far (km) since the last forecast fetches a new one right away. */
    var weatherMoveKm: Int
        get() = prefs.getInt(WEATHER_MOVE_KM, 3)
        set(v) = prefs.edit().putInt(WEATHER_MOVE_KM, v).apply()

    /** European AQI (EAQI) instead of US AQI from Open-Meteo. */
    var aqiEuropean: Boolean
        // Unless chosen, European for Croatian users (language or phone region), US otherwise.
        get() = if (prefs.contains(AQI_EUROPEAN)) prefs.getBoolean(AQI_EUROPEAN, false)
        else language == "hr" || java.util.Locale.getDefault().country == "HR"
        set(v) = prefs.edit().putBoolean(AQI_EUROPEAN, v).apply()

    /** Official weather warnings on the widget; only providers that publish them (DHMZ) can. */
    var warnings: Boolean
        get() = prefs.getBoolean(WARNINGS, true)
        set(v) = prefs.edit().putBoolean(WARNINGS, v).apply()

    /** "Rain from 14:20" / "Rain until 15:10" under the conditions. */
    var showRain: Boolean
        get() = prefs.getBoolean(SHOW_RAIN, true)
        set(v) = prefs.edit().putBoolean(SHOW_RAIN, v).apply()

    /**
     * The next hours on the widget: "off", "strip" (six hours under the weather, tall widgets only),
     * "columns" (three hours beside two days), "list" (three hours between the temperature and three days)
     * or "sentence" (one line under the conditions). The old on/off switch maps to strip/off.
     */
    var hoursStyle: String
        get() = prefs.getString(HOURS_STYLE, null)
            ?: if (prefs.getBoolean(SHOW_HOURLY, true)) HOURS_LIST else HOURS_OFF
        set(v) = prefs.edit().putString(HOURS_STYLE, v).apply()

    /** Hours between the three slots of the compact styles: 1, 2 or 3. */
    var hoursStep: Int
        get() = prefs.getInt(HOURS_STEP, 3).coerceIn(1, 3)
        set(v) = prefs.edit().putInt(HOURS_STEP, v).apply()

    /** Search bar twice as tall (100dp), so its corners can match the panel's instead of being a pill. */
    var searchTall: Boolean
        get() = prefs.getBoolean(SEARCH_TALL, false)
        set(v) = prefs.edit().putBoolean(SEARCH_TALL, v).apply()

    /** Widget language: "en" or "hr". */
    var language: String
        get() = prefs.getString(LANGUAGE, null) ?: "en"
        set(v) = prefs.edit().putString(LANGUAGE, v).apply()

    /** Design B: today's date after the city ("City • Tue 20 Oct"). */
    var showDate: Boolean
        get() = prefs.getBoolean(SHOW_DATE, false)
        set(v) = prefs.edit().putBoolean(SHOW_DATE, v).apply()

    /** Small "Source: …" label on the widget's weather zone. */
    var showSource: Boolean
        get() = prefs.getBoolean(SHOW_SOURCE, false)
        set(v) = prefs.edit().putBoolean(SHOW_SOURCE, v).apply()

    /** OpenFreeMap style for the car map: "fiord", "dark" or "positron". */
    var mapStyle: String
        get() = prefs.getString(MAP_STYLE, null) ?: "fiord"
        set(v) = prefs.edit().putString(MAP_STYLE, v).apply()

    var mapZoom: Float
        get() = prefs.getFloat(MAP_ZOOM, 15.8f)
        set(v) = prefs.edit().putFloat(MAP_ZOOM, v).apply()

    var weatherProvider: WeatherProvider
        get() = WeatherProvider.from(prefs.getString(WEATHER_PROVIDER, null))
        set(v) = prefs.edit().putString(WEATHER_PROVIDER, v.name).apply()

    /** Weather is the average of [averageSources] instead of the one [weatherProvider]. */
    var weatherAverage: Boolean
        get() = prefs.getBoolean(WEATHER_AVERAGE, false)
        set(v) = prefs.edit().putBoolean(WEATHER_AVERAGE, v).apply()

    /** The providers averaged (stored as one comma-separated string, so the backup file carries it). */
    var averageSources: List<WeatherProvider>
        get() = (prefs.getString(AVERAGE_SOURCES, null) ?: "OPEN_METEO,MET_NO,DHMZ").split(',')
            .mapNotNull { id -> WeatherProvider.entries.firstOrNull { it.name == id } }
        set(v) = prefs.edit().putString(AVERAGE_SOURCES, WeatherProvider.entries.filter { it in v }.joinToString(",") { it.name }).apply()

    /** Temperature as an ongoing notification (status bar, lock screen). */
    var tempNotification: Boolean
        get() = prefs.getBoolean(TEMP_NOTIFICATION, false)
        set(v) = prefs.edit().putBoolean(TEMP_NOTIFICATION, v).apply()

    /** Notify when a Claude limit passes [claudeThreshold] percent, and when it resets. */
    var claudeAlerts: Boolean
        get() = prefs.getBoolean(CLAUDE_ALERTS, false)
        set(v) = prefs.edit().putBoolean(CLAUDE_ALERTS, v).apply()

    var claudeThreshold: Int
        get() = prefs.getInt(CLAUDE_THRESHOLD, 80)
        set(v) = prefs.edit().putInt(CLAUDE_THRESHOLD, v).apply()

    fun look(): Look {
        val d = Look()
        return Look(
            header = prefs.getFloat(LOOK_HEADER, d.header),
            temperatureSp = prefs.getInt(LOOK_TEMP, d.temperatureSp),
            forecast = prefs.getFloat(LOOK_FORECAST, d.forecast),
            conditions = prefs.getFloat(LOOK_CONDITIONS, d.conditions),
            calendar = prefs.getFloat(LOOK_CALENDAR, d.calendar),
            bottom = prefs.getFloat(LOOK_BOTTOM, d.bottom),
            designB = prefs.getBoolean(LOOK_DESIGN_B, d.designB),
            theme = prefs.getString(LOOK_THEME, null) ?: d.theme,
            order = hr.divanguz.homepanel.widget.Zones.parse(prefs.getString(LOOK_ORDER, null)),
            hidden = prefs.getString(LOOK_HIDDEN, null).orEmpty().split(',').filter { it.isNotBlank() }.toSet(),
            swapGrid = prefs.getBoolean(LOOK_SWAP, false),
        )
    }

    fun saveLook(look: Look) {
        prefs.edit()
            .putFloat(LOOK_HEADER, look.header)
            .putInt(LOOK_TEMP, look.temperatureSp)
            .putFloat(LOOK_FORECAST, look.forecast)
            .putFloat(LOOK_CONDITIONS, look.conditions)
            .putFloat(LOOK_CALENDAR, look.calendar)
            .putFloat(LOOK_BOTTOM, look.bottom)
            .putBoolean(LOOK_DESIGN_B, look.designB)
            .putString(LOOK_THEME, look.theme)
            .putString(LOOK_ORDER, look.order.joinToString(","))
            .putString(LOOK_HIDDEN, look.hidden.joinToString(","))
            .putBoolean(LOOK_SWAP, look.swapGrid)
            .apply()
    }

    /**
     * Every setting except secrets (token, Claude session), as JSON with each value's type, for a backup
     * file. Secrets stay only in this encrypted store; after a restore the token is entered again.
     */
    fun exportJson(): String {
        val out = org.json.JSONObject()
        for ((key, value) in prefs.all.toSortedMap()) {
            if (key == TOKEN || key.startsWith("claude_session") || key in SECRET) continue
            val typed = when (value) {
                is Boolean -> "b" to value
                is Int -> "i" to value
                is Long -> "l" to value
                is Float -> "f" to value.toDouble()
                is String -> "s" to value
                else -> continue
            }
            out.put(key, org.json.JSONObject().put("t", typed.first).put("v", typed.second))
        }
        return org.json.JSONObject().put("homepanel", 1).put("settings", out).toString(2)
    }

    /** Restores [exportJson] output; returns how many settings were applied. Secrets are never read. */
    fun importJson(text: String): Int {
        val root = org.json.JSONObject(text)
        require(root.optInt("homepanel") == 1) { "Not a HomePanel settings file" }
        val all = root.getJSONObject("settings")
        val edit = prefs.edit()
        var n = 0
        for (key in all.keys()) {
            if (key == TOKEN || key.startsWith("claude_session") || key in SECRET) continue
            val e = all.getJSONObject(key)
            when (e.getString("t")) {
                "b" -> edit.putBoolean(key, e.getBoolean("v"))
                "i" -> edit.putInt(key, e.getInt("v"))
                "l" -> edit.putLong(key, e.getLong("v"))
                "f" -> edit.putFloat(key, e.getDouble("v").toFloat())
                "s" -> edit.putString(key, e.getString("v"))
                else -> continue
            }
            n++
        }
        edit.apply()
        return n
    }

    companion object {
        private val SECRET = setOf("claude_session_key", "claude_cf_clearance", "claude_user_agent", "claude_org_id", "github_token")
        private const val WEATHER_PROVIDER = "weather_provider"
        private const val CLAUDE_SESSION = "claude_session_key"
        private const val CLAUDE_CF = "claude_cf_clearance"
        private const val CLAUDE_UA = "claude_user_agent"
        private const val CLAUDE_ORG = "claude_org_id"
        private const val LOOK_HEADER = "look_header"
        private const val LOOK_TEMP = "look_temperature_sp"
        private const val LOOK_FORECAST = "look_forecast"
        private const val LOOK_CONDITIONS = "look_conditions"
        private const val LOOK_CALENDAR = "look_calendar"
        private const val LOOK_BOTTOM = "look_bottom"
        private const val LOOK_DESIGN_B = "look_design_b"
        private const val LOOK_THEME = "look_theme"
        private const val LOOK_ORDER = "look_zone_order"
        private const val LOOK_HIDDEN = "look_zones_hidden"
        private const val LOOK_SWAP = "look_swap_grid"
        private const val INTERNAL_URL = "ha_internal_url"
        private const val EXTERNAL_URL = "ha_external_url"
        private const val TOKEN = "ha_token"
        private const val WEATHER = "ha_weather_entity"
        private const val AQI = "ha_aqi_entity"
        private const val PHONE = "ha_phone_entity"
        private const val CAR_ADDRESS = "ha_car_address_entity"
        private const val RANGE = "ha_range_entity"
        private const val RANGE_FALLBACK = "ha_range_fallback_entity"
        private const val CAR_IMAGE = "ha_car_image_entity"
        private const val LOCATION = "ha_location_entity"
        private const val LOCK = "ha_lock_entity"
        private const val SINCE_ENTITY = "ha_since_entity"
        private const val CAR_NAME = "car_name"
        private const val CAR_APP = "car_app"
        private const val CAR_APP_2 = "car_app_2"
        private const val WEATHER_APP = "weather_app"
        private const val CAR_SPLIT_TAP = "car_split_tap"
        private const val CAR_SINCE = "car_since"
        private const val TASK_LISTS = "task_lists"
        private const val TASKS_SIDE_BY_SIDE = "tasks_side_by_side"
        private const val LAST_TASK_LIST = "last_task_list"
        private const val CALENDAR_DAYS = "calendar_days"
        private const val WEATHER_EVERY_MIN = "weather_every_min"
        private const val WEATHER_AVERAGE = "weather_average"
        private const val AVERAGE_SOURCES = "average_sources"
        private const val WEATHER_MOVE_KM = "weather_move_km"
        private const val AQI_EUROPEAN = "aqi_european"
        private const val WARNINGS = "weather_warnings"
        private const val MAP_STYLE = "map_style"
        private const val SHOW_SOURCE = "show_weather_source"
        private const val SHOW_DATE = "show_date_b"
        private const val LANGUAGE = "widget_language"
        private const val SHOW_RAIN = "show_rain_nowcast"
        private const val SHOW_HOURLY = "show_hourly"
        private const val HOURS_STYLE = "hours_style"
        private const val HOURS_STEP = "hours_step"
        const val HOURS_OFF = "off"
        const val HOURS_STRIP = "strip"
        const val HOURS_COLUMNS = "columns"
        const val HOURS_LIST = "list"
        const val HOURS_SENTENCE = "sentence"
        private const val HIDDEN_CALENDARS = "hidden_calendars"
        private const val SEARCH_TALL = "search_tall"
        private const val GITHUB_TOKEN = "github_token"
        private const val MAP_ZOOM = "map_zoom"
        private const val TEMP_NOTIFICATION = "temp_notification"
        private const val CLAUDE_ALERTS = "claude_alerts"
        private const val CLAUDE_THRESHOLD = "claude_alert_threshold"

        @Volatile private var instance: Settings? = null

        fun get(context: Context): Settings = instance ?: synchronized(this) {
            instance ?: Settings(open(context.applicationContext).also { prefs ->
                // Updates no longer need a GitHub token (the repo is public); drop any saved one.
                if (prefs.contains(GITHUB_TOKEN)) prefs.edit().remove(GITHUB_TOKEN).apply()
            }).also { instance = it }
        }

        // security-crypto is deprecated upstream, but CLAUDE.md asks for EncryptedSharedPreferences.
        @Suppress("DEPRECATION")
        private fun open(context: Context): SharedPreferences {
            val key = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
            return EncryptedSharedPreferences.create(
                context,
                "homepanel_secure",
                key,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }
    }
}
