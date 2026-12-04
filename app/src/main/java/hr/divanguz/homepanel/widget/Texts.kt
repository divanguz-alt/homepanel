package hr.divanguz.homepanel.widget

import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

/**
 * Every word the widget shows, in English and Croatian (Settings → Appearance → Language).
 * [locale] also formats dates and weekdays ("Tue 20 Oct" / "Uto 20 lis").
 */
/** What falls: decides the word of the rain line. Below 0 °C rain is freezing rain (glaze). */
enum class Precip { RAIN, SNOW, SLEET, FREEZING }

private val EN_PRECIP = mapOf(Precip.RAIN to "Rain", Precip.SNOW to "Snow", Precip.SLEET to "Sleet", Precip.FREEZING to "Freezing rain")
private val HR_PRECIP = mapOf(Precip.RAIN to "Kiša", Precip.SNOW to "Snijeg", Precip.SLEET to "Susnježica", Precip.FREEZING to "Ledena kiša")

data class Texts(
    val locale: Locale,
    internal val conditions: Map<String, String>,
    val now: (String) -> String,
    val tomorrow: (condition: String, high: String) -> String,
    val waitingHa: String,
    val noDate: String,
    val noTasks: String,
    val noEvents: String,
    /** Hour labels in the compact hourly styles: 15 → "15h". */
    val hourLabel: (Int) -> String,
    /** Outlook line pieces: "up to 8° at 15h", "4° at 21h", rain/snow spans. */
    val upTo: (String, Int) -> String,
    val tempAt: (String, Int) -> String,
    val wetThrough: (snow: Boolean) -> String,
    val wetUntil: (snow: Boolean, Int) -> String,
    val wetFrom: (snow: Boolean, Int) -> String,
    val wetBetween: (snow: Boolean, Int, Int) -> String,
    /** The list switch: all, calendar, tasks. */
    val filters: List<String>,
    /** Car parked since: (day word or date, time). */
    val since: (String, String) -> String,
    val todayWord: String,
    /** Start of the rain bars' axis. */
    val nowWord: String,
    val yesterdayWord: String,
    val sinceDate: String,
    val setUpHa: String,
    val waitingWeather: String,
    val tapToSetUp: String,
    val source: (String) -> String,
    /** The source label of an average of n providers: "Avg 4". */
    val average: (Int) -> String,
    /** "Rain from 14:20" / "Snow from 00:00": the word follows the kind of precipitation. */
    val rainFrom: (Precip, String) -> String,
    val rainUntil: (Precip, String) -> String,
    val rainHours: (Precip) -> String,
    private val warningTypes: Map<String, String>,
    val warning: (type: String, tomorrow: Boolean) -> String,
    val comingUp: String,
    val todayNoEvents: String,
    val nothingToday: String,
    val today: String,
    val allDay: String,
    val allowCalendar: String,
    val loading: String,
    val nothingNext: (days: Int) -> String,
    val claudeTitle: String,
    val fiveHours: String,
    val week: String,
    val resetsIn: (String) -> String,
    val resetsNow: String,
    val updating: String,
    val signedOut: String,
    /** The last fetch failed; the numbers shown are older. */
    val notUpdated: String,
    val tapToSignIn: String,
    val toShowUsage: String,
    /** Car label when no name is set. */
    val car: String,
    /** Search widget hint. */
    val searchWeb: String,
) {
    /** HA condition name → words; unknown ones are prettified. */
    fun condition(key: String): String =
        conditions[key] ?: key.replace('-', ' ').replaceFirstChar { it.uppercase(locale) }

    /** DHMZ warning type ("Wind", "Snow ice", …) in this language. */
    fun warningType(type: String): String = warningTypes[type.lowercase()] ?: type

    companion object {
        val EN = Texts(
            locale = Locale.UK,
            conditions = mapOf(
                "sunny" to "Sunny", "clear-night" to "Clear", "partlycloudy" to "Partly cloudy", "cloudy" to "Cloudy",
                "rainy" to "Rain", "pouring" to "Heavy rain", "snowy" to "Snow", "snowy-rainy" to "Sleet", "hail" to "Hail",
                "fog" to "Fog", "lightning" to "Thunderstorms", "lightning-rainy" to "Thunderstorms", "windy" to "Windy",
                "windy-variant" to "Windy", "exceptional" to "Unusual weather",
            ),
            now = { "$it now" },
            tomorrow = { c, high -> "Tomorrow ${c.lowercase(Locale.UK)}$high" },
            waitingHa = "Waiting for Home Assistant",
            noDate = "No date",
            noTasks = "No open tasks",
            noEvents = "No events",
            hourLabel = { "${it}h" },
            upTo = { t, h -> "up to $t at ${h}h" },
            tempAt = { t, h -> "$t at ${h}h" },
            wetThrough = { if (it) "snow throughout" else "rain throughout" },
            wetUntil = { snow, h -> (if (snow) "snow" else "rain") + " until ${h}h" },
            wetFrom = { snow, h -> (if (snow) "snow" else "rain") + " from ${h}h" },
            wetBetween = { snow, a, b -> (if (snow) "snow" else "rain") + " $a–${b}h" },
            filters = listOf("All", "Calendar", "Tasks"),
            since = { d, t -> "Since $d $t" },
            todayWord = "today",
            nowWord = "now",
            yesterdayWord = "yesterday",
            sinceDate = "d MMM",
            setUpHa = "Tap to set up Home Assistant",
            waitingWeather = "Waiting for weather",
            tapToSetUp = "Tap to set up",
            source = { "Source: $it" },
            average = { "Avg $it" },
            rainFrom = { k, t -> "${EN_PRECIP.getValue(k)} from $t" },
            rainUntil = { k, t -> "${EN_PRECIP.getValue(k)} until $t" },
            rainHours = { k -> "${EN_PRECIP.getValue(k)} for the next hours" },
            warningTypes = emptyMap(),
            warning = { type, tomorrow -> if (tomorrow) "$type tomorrow" else "$type warning" },
            comingUp = "Coming up",
            todayNoEvents = "Today: no events",
            nothingToday = "Nothing today",
            today = "Today",
            allDay = "all",
            allowCalendar = "Tap to allow calendar access",
            loading = "Loading…",
            nothingNext = { "Nothing in the next $it days" },
            claudeTitle = "Claude usage",
            fiveHours = "5 hours",
            week = "Week",
            resetsIn = { "resets in $it" },
            resetsNow = "resets now",
            updating = "updating…",
            signedOut = "signed out · tap to sign in",
            notUpdated = "not updated · tap to retry",
            tapToSignIn = "Tap to sign in",
            toShowUsage = "to show your plan usage",
            car = "Car",
            searchWeb = "Search the web",
        )

        val HR = Texts(
            locale = Locale.forLanguageTag("hr-HR"),
            conditions = mapOf(
                "sunny" to "Sunčano", "clear-night" to "Vedro", "partlycloudy" to "Djelomično oblačno", "cloudy" to "Oblačno",
                "rainy" to "Kiša", "pouring" to "Jaka kiša", "snowy" to "Snijeg", "snowy-rainy" to "Susnježica", "hail" to "Tuča",
                "fog" to "Magla", "lightning" to "Grmljavina", "lightning-rainy" to "Grmljavina", "windy" to "Vjetrovito",
                "windy-variant" to "Vjetrovito", "exceptional" to "Neobično vrijeme",
            ),
            now = { "Trenutno ${it.lowercase(Locale.forLanguageTag("hr-HR"))}" },
            tomorrow = { c, high -> "Sutra ${c.lowercase(Locale.forLanguageTag("hr-HR"))}$high" },
            waitingHa = "Čekam Home Assistant",
            noDate = "Bez datuma",
            noTasks = "Nema otvorenih zadataka",
            noEvents = "Nema događaja",
            hourLabel = { "${it}h" },
            upTo = { t, h -> "do $t u ${h}h" },
            tempAt = { t, h -> "$t u ${h}h" },
            wetThrough = { if (it) "snijeg cijelo vrijeme" else "kiša cijelo vrijeme" },
            wetUntil = { snow, h -> (if (snow) "snijeg" else "kiša") + " do ${h}h" },
            wetFrom = { snow, h -> (if (snow) "snijeg" else "kiša") + " od ${h}h" },
            wetBetween = { snow, a, b -> (if (snow) "snijeg" else "kiša") + " $a–${b}h" },
            filters = listOf("Sve", "Kalendar", "Zadaci"),
            since = { d, t -> "Od $d $t" },
            todayWord = "danas",
            nowWord = "sad",
            yesterdayWord = "jučer",
            sinceDate = "d. MMM",
            setUpHa = "Dodirni za postavljanje Home Assistanta",
            waitingWeather = "Čekam prognozu",
            tapToSetUp = "Dodirni za postavljanje",
            source = { "Izvor: $it" },
            average = { "Prosjek $it" },
            rainFrom = { k, t -> "${HR_PRECIP.getValue(k)} od $t" },
            rainUntil = { k, t -> "${HR_PRECIP.getValue(k)} do $t" },
            rainHours = { k -> "${HR_PRECIP.getValue(k)} idućih sati" },
            warningTypes = mapOf(
                "wind" to "vjetar", "fog" to "magla", "thunderstorm" to "grmljavina", "snow ice" to "snijeg i led",
                "high temperature" to "vrućina", "low temperature" to "hladnoća", "rain" to "kiša",
            ),
            warning = { type, tomorrow -> if (tomorrow) "Sutra: $type" else "Upozorenje: $type" },
            comingUp = "Nadolazeće",
            todayNoEvents = "Danas: ništa",
            nothingToday = "Danas ništa",
            today = "Danas",
            allDay = "cijeli",
            allowCalendar = "Dodirni za pristup kalendaru",
            loading = "Učitavam…",
            nothingNext = { "Ništa u idućih $it dana" },
            claudeTitle = "Potrošnja Claudea",
            fiveHours = "5 sati",
            week = "Tjedan",
            resetsIn = { "reset za $it" },
            resetsNow = "reset upravo",
            updating = "osvježavam…",
            signedOut = "odjavljeno · dodirni za prijavu",
            notUpdated = "nije osvježeno · dodirni opet",
            tapToSignIn = "Dodirni za prijavu",
            toShowUsage = "za prikaz potrošnje",
            car = "Auto",
            searchWeb = "Pretraži web",
        )

        fun of(language: String): Texts = if (language == "hr") HR else EN
    }
}

val LocalTexts = staticCompositionLocalOf { Texts.EN }
