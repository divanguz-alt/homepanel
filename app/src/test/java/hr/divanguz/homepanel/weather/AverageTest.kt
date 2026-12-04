package hr.divanguz.homepanel.weather

import hr.divanguz.homepanel.ha.DayForecast
import hr.divanguz.homepanel.ha.HourForecast
import hr.divanguz.homepanel.ha.WeatherData
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class AverageTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.now(zone)
    private val tomorrow = today.plusDays(1).toString()

    private fun w(t: Double, c: String, high: Double, low: Double, hour: Double? = null, chance: Int? = null, observed: Long? = null) = WeatherData(
        condition = c, temperature = t, tomorrowCondition = null, tomorrowHigh = null,
        days = listOf(DayForecast(tomorrow, c, high, low)),
        hours = if (hour == null) emptyList() else listOf(HourForecast(1000L, hour, chance, c)),
        observedAt = observed, source = "x",
    )

    @Test fun averagesTemperaturesAndKeepsTheMeasurement() {
        val a = Average.combine(listOf(w(4.0, "cloudy", 5.0, 1.0, 3.0, 20), w(6.0, "rainy", 7.0, 3.0, 5.0, null), w(5.0, "cloudy", 6.0, 2.0)), zone)
        assertEquals(5.0, a.temperature!!, 0.001)
        assertEquals("cloudy", a.condition)
        assertEquals(6.0, a.days.single().high!!, 0.001)
        assertEquals(2.0, a.days.single().low!!, 0.001)
        assertEquals(4.0, a.hours.single().temperature!!, 0.001)
        assertEquals(20, a.hours.single().rainChance)
        assertEquals(3, a.averaged)
        assertEquals(6.0, a.tomorrowHigh!!, 0.001)

        val m = Average.combine(listOf(w(4.0, "cloudy", 5.0, 1.0), w(7.0, "cloudy", 5.0, 1.0, observed = 123L)), zone)
        assertEquals(7.0, m.temperature!!, 0.001)
        assertEquals(123L, m.observedAt)
    }

    @Test fun rainNeedsAMajority() {
        assertEquals("cloudy", Average.condition(listOf("cloudy", "rainy")))
        assertEquals("fog", Average.condition(listOf("snowy", "snowy", "fog", "cloudy", "fog")))
        assertEquals("cloudy", Average.condition(listOf("snowy", "rainy", "cloudy", "cloudy")))
        assertEquals("rainy", Average.condition(listOf("rainy", "rainy", "cloudy")))
        assertEquals("snowy", Average.condition(listOf("snowy", "snowy-rainy", "cloudy", "snowy")))
    }

    @Test fun aTieGoesToTheWetterCondition() {
        assertEquals("fog", Average.condition(listOf("cloudy", "fog")))
        assertEquals("snowy", Average.condition(listOf("rainy", "snowy", null)))
        assertEquals("sunny", Average.condition(listOf("sunny", "sunny", "rainy")))
        assertEquals(null, Average.condition(listOf(null, "")))
    }
}
