package hr.divanguz.homepanel.ha

import hr.divanguz.homepanel.settings.HaSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import kotlin.math.roundToInt

@Serializable
data class WeatherData(
    val condition: String,
    val temperature: Double?,
    val tomorrowCondition: String?,
    val tomorrowHigh: Double?,
    val aqi: String? = null,
    /** Daily forecast from today on; the widget picks the days after "today" at render time. */
    val days: List<DayForecast> = emptyList(),
    /** Where this forecast is for (the phone's location, or HA home when that's unknown). */
    val lat: Double? = null,
    val lon: Double? = null,
    /** City the forecast is for, shown under the date. */
    val place: String? = null,
    val source: String = "Home Assistant",
    /** [aqi] is the European index (0–100+) rather than US AQI. */
    val aqiEuropean: Boolean = false,
    /** Strongest official warning for this place today/tomorrow, if the provider publishes them. */
    val warning: WeatherWarning? = null,
    /** The next hours from this provider (empty when it has none; the widget then uses Open-Meteo's). */
    val hours: List<HourForecast> = emptyList(),
    /** When the current temperature was measured, if the provider says (DHMZ station readings). */
    val observedAt: Long? = null,
    /** How many providers answered when this is their average (Settings → Weather); 0 for one provider. */
    val averaged: Int = 0,
    /** The providers chosen for the average when it was fetched, so a changed choice refetches. */
    val sources: List<String> = emptyList(),
)

/**
 * Rain in the next few hours from Open-Meteo's 15-minute forecast, as absolute times so the text
 * stays right between refreshes: [startsAt] is the first wet quarter-hour (may be the current one),
 * [endsAt] the first dry one after it (null if it rains through the whole window).
 */
@Serializable
data class RainNowcast(
    val startsAt: Long? = null,
    val endsAt: Long? = null,
    val fetchedAt: Long = 0,
    /** The next hours from Open-Meteo's hourly forecast, fetched with the nowcast; the fallback. */
    val hours: List<HourForecast> = emptyList(),
    /** The 15-minute totals (mm) not yet finished when fetched, and when each slot ends (epoch millis). */
    val quarterMm: List<Double> = emptyList(),
    val quarterEnds: List<Long> = emptyList(),
)

/** How many hours ahead each provider keeps: enough for three 3-hour steps and the 6-hour strip, with room to age. */
const val HOURS_KEPT = 24

@Serializable
data class HourForecast(
    /** Start of the hour, epoch millis. */
    val time: Long,
    val temperature: Double?,
    /** Chance of precipitation, percent. */
    val rainChance: Int?,
    val condition: String,
)

@Serializable
data class WeatherWarning(
    /** 2 yellow, 3 orange, 4 red (MeteoAlarm awareness levels). */
    val level: Int,
    /** "Wind", "Fog", "Thunderstorm", … */
    val type: String,
    /** Starts tomorrow rather than today. */
    val tomorrow: Boolean,
)

@Serializable
data class DayForecast(
    /** ISO local date, e.g. 2026-10-20. */
    val date: String,
    val condition: String?,
    val high: Double?,
    val low: Double?,
)

@Serializable
data class CarData(
    val address: String?,
    val area: String?,
    val range: String?,
    /** True locked, false unlocked, null when no lock entity is known. */
    val locked: Boolean? = null,
    /** When the parked address last changed (HA's last_changed), epoch ms. */
    val since: Long? = null,
)

/** An open item on a HA to-do list (Google Tasks lists show up as todo.* entities). */
@Serializable
data class TodoTask(
    val entity: String,
    val uid: String,
    val summary: String,
    /** "2026-11-18", or a date and time with offset; null when the task has no due date. */
    val due: String? = null,
)

/** Last good values. Each part keeps its own timestamp so one failing entity doesn't age the other. */
@Serializable
data class HaSnapshot(
    val weather: WeatherData? = null,
    val weatherAt: Long = 0,
    val car: CarData? = null,
    val carAt: Long = 0,
    /** Version of the cached render; changing it makes the widget redraw with the new image. */
    val carImageVersion: String? = null,
    val rain: RainNowcast? = null,
    /** Version of the cached map; changes only when HA reports a new parked address. */
    val carMapVersion: String? = null,
    /** Open tasks from the to-do lists picked in Calendar settings. */
    val tasks: List<TodoTask> = emptyList(),
    val tasksAt: Long = 0,
    val error: String? = null,
)

private val UNUSABLE = setOf("unknown", "unavailable", "none", "")

private fun JsonObject.stateValue(): String? =
    this["state"]?.jsonPrimitive?.contentOrNull?.takeUnless { it.lowercase() in UNUSABLE }

private fun JsonObject.attr(name: String): JsonElement? = (this["attributes"] as? JsonObject)?.get(name)

private fun JsonElement?.str(): String? = (this as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
private fun JsonElement?.num(): Double? = (this as? kotlinx.serialization.json.JsonPrimitive)?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() }

object HaFetch {

    fun weather(client: HaClient, s: HaSettings, zone: ZoneId = ZoneId.systemDefault()): WeatherData {
        val st = client.state(s.weatherEntity) ?: throw HaException("${s.weatherEntity} not found")
        val condition = st.stateValue() ?: throw HaException("${s.weatherEntity} is unavailable")
        // The forecast is a nice-to-have: a failing forecast call still yields current weather.
        val days = runCatching { dailyDays(client.dailyForecast(s.weatherEntity), s.weatherEntity, zone) }
            .getOrDefault(emptyList())
        val tomorrow = LocalDate.now(zone).plusDays(1).toString().let { t -> days.firstOrNull { it.date == t } }
        // Hourly only where the integration offers it; otherwise the widget falls back to Open-Meteo.
        val hours = runCatching { hourly(client.forecast(s.weatherEntity, "hourly"), s.weatherEntity) }
            .getOrDefault(emptyList())
        val aqi = s.aqiEntity.takeIf { it.isNotBlank() }
            ?.let { id -> runCatching { client.state(id)?.let(::formatAqi) }.getOrNull() }
        return WeatherData(
            aqi = aqi,
            condition = condition,
            temperature = st.attr("temperature").num(),
            tomorrowCondition = tomorrow?.condition,
            tomorrowHigh = tomorrow?.high,
            days = days,
            hours = hours,
        )
    }

    /** `weather.get_forecasts` with type hourly → hours; empty when the entity has no hourly forecast. */
    internal fun hourly(response: JsonElement?, entityId: String): List<HourForecast> {
        val root = response as? JsonObject ?: return emptyList()
        val byEntity = (root["service_response"] as? JsonObject ?: root)[entityId] as? JsonObject ?: return emptyList()
        val items = (byEntity["forecast"] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: return emptyList()
        return items.mapNotNull { o ->
            val time = o["datetime"].str()?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }
                ?: return@mapNotNull null
            HourForecast(time, o["temperature"].num(), o["precipitation_probability"].num()?.roundToInt(), o["condition"].str() ?: "cloudy")
        }.sortedBy { it.time }.take(HOURS_KEPT)
    }

    private fun formatAqi(st: JsonObject): String? {
        val raw = st.stateValue() ?: return null
        return raw.toDoubleOrNull()?.roundToInt()?.toString() ?: raw
    }

    /** First entity with device_class aqi and a usable state, sensors first. */
    fun detectAqi(client: HaClient): String? = client.allStates()
        .filter { it.attr("device_class").str() == "aqi" && it.stateValue() != null }
        .sortedBy { if (it["entity_id"].str().orEmpty().startsWith("sensor.")) 0 else 1 }
        .firstNotNullOfOrNull { it["entity_id"].str() }

    private fun dailyDays(response: JsonElement?, entityId: String, zone: ZoneId): List<DayForecast> {
        val root = response as? JsonObject ?: return emptyList()
        val byEntity = (root["service_response"] as? JsonObject ?: root)[entityId] as? JsonObject ?: return emptyList()
        val items = (byEntity["forecast"] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: return emptyList()
        fun dateOf(o: JsonObject): LocalDate? = o["datetime"].str()?.let { dt ->
            runCatching { OffsetDateTime.parse(dt).atZoneSameInstant(zone).toLocalDate() }.getOrNull()
                ?: runCatching { LocalDate.parse(dt.take(10)) }.getOrNull()
        }
        val today = LocalDate.now(zone)
        return items.mapNotNull { o ->
            val date = dateOf(o)?.takeIf { it >= today } ?: return@mapNotNull null
            DayForecast(date.toString(), o["condition"].str(), o["temperature"].num(), o["templow"].num())
        }.distinctBy { it.date }
    }

    /** Latitude/longitude attributes of an entity, if it has both. */
    fun coordinates(client: HaClient, entityId: String): Pair<Double, Double>? {
        if (entityId.isBlank()) return null
        val attrs = client.state(entityId)?.get("attributes") as? JsonObject ?: return null
        val lat = attrs["latitude"].num() ?: return null
        val lon = attrs["longitude"].num() ?: return null
        return lat to lon
    }

    /** HA's home location from /api/config. */
    fun home(client: HaClient): Pair<Double, Double>? {
        val cfg = client.config() ?: return null
        return (cfg["latitude"].num() ?: return null) to (cfg["longitude"].num() ?: return null)
    }

    /**
     * The phone's GPS tracker reported by the HA companion app: the most recently updated
     * device_tracker with source_type gps and coordinates that isn't one of the car's entities.
     */
    fun detectPhone(client: HaClient, s: HaSettings): String? = trackerCandidates(client, s)
        // Tablets and other devices that stay at home report GPS too; prefer phone-like names.
        .filter { c -> listOf("tab", "ipad", "tv", "watch").none { c.entityId.contains(it) || c.name.lowercase().contains(it) } }
        .firstOrNull { it.gps }
        ?.entityId

    data class TrackerCandidate(val entityId: String, val name: String, val gps: Boolean, val lastUpdated: String)

    /** Every device_tracker with coordinates except the car's: GPS ones first, most recently updated first. */
    fun trackerCandidates(client: HaClient, s: HaSettings): List<TrackerCandidate> = client.allStates()
        .mapNotNull { st ->
            val id = st["entity_id"].str().orEmpty()
            if (!id.startsWith("device_tracker.") || id == s.locationEntity) return@mapNotNull null
            if (st.attr("latitude").num() == null || st.attr("longitude").num() == null) return@mapNotNull null
            TrackerCandidate(
                entityId = id,
                name = st.attr("friendly_name").str() ?: id,
                gps = st.attr("source_type").str() == "gps",
                lastUpdated = st["last_updated"].str().orEmpty(),
            )
        }
        .sortedWith(compareByDescending<TrackerCandidate> { it.gps }.thenByDescending { it.lastUpdated })

    fun car(client: HaClient, s: HaSettings): CarData {
        val parked = s.carAddressEntity.takeIf { it.isNotBlank() }?.let { client.state(it) }
        val range = listOf(s.rangeEntity, s.rangeFallbackEntity)
            .filter { it.isNotBlank() }
            .firstNotNullOfOrNull { id -> client.state(id)?.let(::formatRange) }
        if (parked == null && range == null) throw HaException("Car entities not found")
        val locked = runCatching { lockState(client, s.lockEntity) }.getOrNull()
        return CarData(
            locked = locked,
            address = parked?.stateValue(),
            area = parked?.attr("area").str()?.takeIf { it.isNotBlank() },
            range = range,
            since = s.sinceEntity.takeIf { it.isNotBlank() }
                ?.let { id -> runCatching { client.state(id) }.getOrNull()?.let(::sinceOf) }
                ?: parked?.let(::sinceOf),
        )
    }

    /** Open items of each to-do list, in the lists' own order. */
    fun tasks(client: HaClient, lists: List<String>): List<TodoTask> {
        if (lists.isEmpty()) return emptyList()
        val body = kotlinx.serialization.json.buildJsonObject {
            put("entity_id", kotlinx.serialization.json.JsonArray(lists.map { kotlinx.serialization.json.JsonPrimitive(it) }))
            put("status", kotlinx.serialization.json.JsonPrimitive("needs_action"))
        }
        val answer = client.service("todo", "get_items", body, response = true) as? JsonObject
            ?: throw HaException("No answer from todo.get_items")
        return parseTasks(answer, lists)
    }

    /** `{"service_response": {"todo.x": {"items": [...]}}}` → tasks, list by list. */
    internal fun parseTasks(answer: JsonObject, lists: List<String>): List<TodoTask> {
        val byList = answer["service_response"] as? JsonObject ?: return emptyList()
        return lists.flatMap { id ->
            ((byList[id] as? JsonObject)?.get("items") as? kotlinx.serialization.json.JsonArray).orEmpty().mapNotNull { e ->
                val o = e as? JsonObject ?: return@mapNotNull null
                if (o["status"].str() == "completed") return@mapNotNull null
                val summary = o["summary"].str()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                TodoTask(entity = id, uid = o["uid"].str() ?: summary, summary = summary, due = o["due"].str())
            }
        }
    }

    /** Marks an item done (todo.update_item takes the uid or the summary). */
    fun completeTask(client: HaClient, task: TodoTask) {
        client.service("todo", "update_item", kotlinx.serialization.json.buildJsonObject {
            put("entity_id", kotlinx.serialization.json.JsonPrimitive(task.entity))
            put("item", kotlinx.serialization.json.JsonPrimitive(task.uid))
            put("status", kotlinx.serialization.json.JsonPrimitive("completed"))
        })
    }

    /** Adds an item; [due] is a date ("2026-11-18") or null. */
    fun addTask(client: HaClient, list: String, summary: String, due: java.time.LocalDate?) {
        client.service("todo", "add_item", kotlinx.serialization.json.buildJsonObject {
            put("entity_id", kotlinx.serialization.json.JsonPrimitive(list))
            put("item", kotlinx.serialization.json.JsonPrimitive(summary))
            if (due != null) put("due_date", kotlinx.serialization.json.JsonPrimitive(due.toString()))
        })
    }

    /**
     * When an entity says the car parked: its state when that is a date and time (timestamp sensor,
     * input_datetime), otherwise when its state last changed.
     */
    internal fun sinceOf(st: JsonObject): Long? =
        st.stateValue()?.let(::parseTime) ?: st["last_changed"].str()?.let(::parseTime)

    /** ISO with offset ("…+00:00", "…Z"), or local "2026-11-07 10:20:00" / "2026-11-07T10:20". */
    internal fun parseTime(v: String): Long? =
        runCatching { java.time.OffsetDateTime.parse(v.trim().replace(' ', 'T')).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching {
                java.time.LocalDateTime.parse(v.trim().replace(' ', 'T'))
                    .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.getOrNull()

    /**
     * true = locked. lock.* and text sensors say "locked"/"unlocked"; a binary_sensor with
     * device_class lock is "on" when unlocked (HA's convention).
     */
    private fun lockState(client: HaClient, entityId: String): Boolean? {
        if (entityId.isBlank() || entityId == "none") return null
        val v = client.state(entityId)?.stateValue()?.lowercase() ?: return null
        return when (v) {
            "locked" -> true
            "unlocked", "open", "opening", "unlocking" -> false
            "off" -> if (entityId.startsWith("binary_sensor.")) true else null
            "on" -> if (entityId.startsWith("binary_sensor.")) false else null
            else -> null
        }
    }

    data class EntityOption(val entityId: String, val name: String, val state: String)

    /** Entities of the given domains ("sensor", "image", …) for pickers in settings. */
    fun entities(client: HaClient, domains: List<String>): List<EntityOption> = client.allStates()
        .mapNotNull { st ->
            val id = st["entity_id"].str().orEmpty()
            if (domains.none { id.startsWith("$it.") }) null
            else EntityOption(id, st.attr("friendly_name").str() ?: id, st["state"].str().orEmpty())
        }
        .sortedBy { it.name.lowercase() }

    data class LockCandidate(val entityId: String, val name: String, val state: String)

    /** Anything in HA that looks like a lock, the car's first. */
    fun lockCandidates(client: HaClient): List<LockCandidate> = client.allStates()
        .mapNotNull { st ->
            val id = st["entity_id"].str().orEmpty()
            val lockish = id.startsWith("lock.") ||
                (id.startsWith("binary_sensor.") && (st.attr("device_class").str() == "lock" || "lock" in id)) ||
                (id.startsWith("sensor.") && "lock" in id)
            if (!lockish) null
            else LockCandidate(id, st.attr("friendly_name").str() ?: id, st["state"].str().orEmpty())
        }
        // Real locks first; the user picks the car's one (nothing here knows which car it is).
        .sortedBy { when { it.entityId.startsWith("lock.") -> 0; it.entityId.startsWith("binary_sensor.") -> 1; else -> 2 } }

    private fun formatRange(st: JsonObject): String? {
        val raw = st.stateValue() ?: return null
        val unit = st.attr("unit_of_measurement").str().orEmpty()
        val value = raw.toDoubleOrNull()?.roundToInt()?.toString() ?: raw
        return if (unit.isBlank()) value else "$value $unit"
    }
}

/** "Main Street 1, 10000 Springfield, Country" → ("Main Street 1", "Springfield"). Unknown formats pass through. */
fun splitAddress(address: String): Pair<String, String> {
    val parts = address.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.size <= 1) return address.trim() to ""
    val rest = if (parts.size >= 3) parts.subList(1, parts.size - 1) else parts.drop(1) // drop the country
    val second = rest.joinToString(", ") { it.replace(Regex("^\\d{4,6}\\s+"), "") }
    return parts[0] to second
}

