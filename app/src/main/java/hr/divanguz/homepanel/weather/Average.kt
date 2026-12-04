package hr.divanguz.homepanel.weather

import hr.divanguz.homepanel.ha.DayForecast
import hr.divanguz.homepanel.ha.HourForecast
import hr.divanguz.homepanel.ha.WeatherData
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Several providers' weather combined into one (Settings → Weather → "Average of the chosen"):
 * temperatures and rain chances are means, conditions are what most providers say. Rain or snow needs more
 * than half of the providers saying so; otherwise the most common dry condition (a tie goes to the wetter). A measured temperature (DHMZ station) is kept as it is rather than averaged with models.
 */
object Average {
    /** [WeatherData.source] of a combined forecast; the widget shows "Avg 4" from [WeatherData.averaged]. */
    const val SOURCE = "Average"

    /** Wettest first: breaks a tie between equally common conditions. */
    private val WETNESS = listOf(
        "lightning-rainy", "lightning", "hail", "snowy-rainy", "snowy", "pouring", "rainy", "exceptional",
        "fog", "windy-variant", "windy", "cloudy", "partlycloudy", "sunny", "clear-night",
    )

    /** Rain, snow, hail, thunder with rain: what a single model often over-calls in fog or a stray shower. */
    private val FALLING = setOf("lightning-rainy", "hail", "snowy-rainy", "snowy", "pouring", "rainy")

    /**
     * Wet only when more than half say something falls (then the most common of those); else the most common
     * of the rest. A tie goes to the wettest. One model's "snow grains" against three dry ones stays dry.
     * Null when nobody said anything.
     */
    fun condition(all: List<String?>): String? {
        val said = all.filterNotNull().filter { it.isNotBlank() }
        if (said.isEmpty()) return null
        val falling = said.filter { it in FALLING }
        val pool = if (falling.size * 2 > said.size) falling else said.filter { it !in FALLING }
        val counts = pool.groupingBy { it }.eachCount()
        val top = counts.values.max()
        return counts.filterValues { it == top }.keys.minBy { c -> WETNESS.indexOf(c).let { if (it < 0) WETNESS.size else it } }
    }

    private fun mean(values: List<Double?>): Double? = values.filterNotNull().takeIf { it.isNotEmpty() }?.average()

    fun combine(members: List<WeatherData>, zone: ZoneId = ZoneId.systemDefault()): WeatherData {
        require(members.isNotEmpty()) { "Nothing to average" }
        val measured = members.firstOrNull { it.observedAt != null && it.temperature != null }
        val days = members.flatMap { m -> m.days.map { it.date } }.distinct().sorted().map { date ->
            val same = members.mapNotNull { m -> m.days.firstOrNull { it.date == date } }
            DayForecast(date, condition(same.map { it.condition }), mean(same.map { it.high }), mean(same.map { it.low }))
        }
        val hours = members.flatMap { m -> m.hours.map { it.time } }.distinct().sorted().map { time ->
            val same = members.mapNotNull { m -> m.hours.firstOrNull { it.time == time } }
            HourForecast(
                time = time,
                temperature = mean(same.map { it.temperature }),
                rainChance = same.mapNotNull { it.rainChance }.takeIf { it.isNotEmpty() }?.average()?.roundToInt(),
                condition = condition(same.map { it.condition }) ?: "cloudy",
            )
        }
        val tomorrow = days.firstOrNull { it.date == LocalDate.now(zone).plusDays(1).toString() }
        val first = members.first()
        return WeatherData(
            condition = condition(members.map { it.condition }) ?: first.condition,
            temperature = measured?.temperature ?: mean(members.map { it.temperature }),
            tomorrowCondition = tomorrow?.condition,
            tomorrowHigh = tomorrow?.high,
            aqi = members.firstNotNullOfOrNull { it.aqi },
            aqiEuropean = first.aqiEuropean,
            days = days,
            lat = first.lat,
            lon = first.lon,
            warning = members.mapNotNull { it.warning }.maxByOrNull { it.level },
            hours = hours,
            observedAt = measured?.observedAt,
            source = SOURCE,
            averaged = members.size,
        )
    }
}
