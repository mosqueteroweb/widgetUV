package com.hermes.widgetuv.ui

import com.hermes.widgetuv.data.model.DayUv
import com.hermes.widgetuv.data.model.PROTECTION_THRESHOLD
import com.hermes.widgetuv.data.model.ProtectionStatus
import com.hermes.widgetuv.data.model.ProtectionWindow
import com.hermes.widgetuv.data.model.UvRiskLevel
import com.hermes.widgetuv.data.model.UvSnapshot
import com.hermes.widgetuv.data.model.formatUv
import java.time.Duration

/**
 * Everything the app and the widgets say about the forecast, in the language chosen inside the app.
 * "17 h" is written with a no-break space, so the "h" is never left alone on the next line.
 */
class UvTexts(private val isEnglish: Boolean) {

    private fun pick(es: String, en: String) = if (isEnglish) en else es

    fun uv(value: Double) = formatUv(value, isEnglish)

    fun hour(hour: Int) = pick("$hour\u00A0h", "$hour:00")

    /** "11–17 h": the short form of the widgets. */
    fun range(window: ProtectionWindow) = "${window.startHour}–${window.endHour}\u00A0h"

    private fun fromTo(window: ProtectionWindow) = pick(
        "de ${window.startHour} a ${window.endHour}\u00A0h",
        "from ${window.startHour}:00 to ${window.endHour}:00"
    )

    private fun atHour(hour: Int) =
        if (isEnglish) "at $hour:00" else if (hour == 1) "a la 1\u00A0h" else "a las $hour\u00A0h"

    private fun untilHour(hour: Int) =
        if (isEnglish) "until $hour:00" else if (hour == 1) "hasta la 1\u00A0h" else "hasta las $hour\u00A0h"

    // region App

    fun title(snapshot: UvSnapshot): String = when (val status = snapshot.status) {
        ProtectionStatus.NoData -> pick("Sin datos de hoy", "No data for today")
        ProtectionStatus.NotNeeded -> pick("Hoy no hace falta protegerse", "No protection needed today")
        is ProtectionStatus.Before -> pick("Protégete", "Protect yourself") + "\n" + fromTo(status.window)
        is ProtectionStatus.During -> pick("Protégete", "Protect yourself") + "\n" + untilHour(status.window.endHour)
        is ProtectionStatus.After -> pick("Hoy ya no hace falta", "Not needed any more today")
    }

    fun subtitle(snapshot: UvSnapshot): String {
        val today = snapshot.today ?: return ""
        return when (val status = snapshot.status) {
            ProtectionStatus.NoData -> ""
            is ProtectionStatus.Before -> waitUntil(snapshot, status.window.startHour) + " " + peak(today, snapshot.now.hour)
            is ProtectionStatus.During -> peak(today, snapshot.now.hour)
            ProtectionStatus.NotNeeded -> pick(
                "El índice no llega a 3 en todo el día.",
                "The index stays below 3 all day."
            )
            is ProtectionStatus.After -> when {
                status.tomorrow != null -> pick("Mañana, protégete ", "Tomorrow, protect yourself ") + fromTo(status.tomorrow) + "."
                snapshot.tomorrow != null -> pick("Mañana tampoco hará falta.", "It won't be needed tomorrow either.")
                else -> pick("El índice ya está por debajo de 3.", "The index is already below 3.")
            }
        }
    }

    private fun waitUntil(snapshot: UvSnapshot, startHour: Int): String {
        val start = snapshot.now.toLocalDate().atTime(startHour, 0)
        val hours = Math.round(Duration.between(snapshot.now, start).toMinutes() / 60.0).toInt()
        return when {
            hours < 1 -> pick("Falta menos de una hora.", "Less than an hour to go.")
            hours == 1 -> pick("Falta más o menos una hora.", "About an hour to go.")
            else -> pick("Faltan unas $hours horas.", "About $hours hours to go.")
        }
    }

    private fun peak(day: DayUv, nowHour: Int): String {
        val value = uv(day.max)
        return if (nowHour > day.maxHour) {
            pick("El máximo ha sido ${atHour(day.maxHour)}, con $value.", "The peak was $value, ${atHour(day.maxHour)}.")
        } else {
            pick("El máximo es ${atHour(day.maxHour)}, con $value.", "The peak is $value, ${atHour(day.maxHour)}.")
        }
    }

    fun tomorrowTitle(tomorrow: DayUv): String {
        val window = tomorrow.window ?: return pick("Mañana no hace falta protegerse", "No protection needed tomorrow")
        return pick("Protégete", "Protect yourself") + "\n" + fromTo(window)
    }

    fun tomorrowSubtitle(tomorrow: DayUv, today: DayUv?): String {
        val window = tomorrow.window ?: return pick(
            "El índice no llega a 3 en todo el día.",
            "The index stays below 3 all day."
        )
        val peak = pick(
            "El máximo será ${atHour(tomorrow.maxHour)}, con ${uv(tomorrow.max)}.",
            "The peak will be ${uv(tomorrow.max)}, ${atHour(tomorrow.maxHour)}."
        )
        val difference = window.length - (today?.window?.length ?: return peak)
        val compared = when {
            difference == 0 -> pick("Las mismas horas que hoy.", "As many hours as today.")
            difference == 1 -> pick("Una hora más que hoy.", "One hour more than today.")
            difference == -1 -> pick("Una hora menos que hoy.", "One hour less than today.")
            difference > 0 -> pick("$difference horas más que hoy.", "$difference hours more than today.")
            else -> pick("${-difference} horas menos que hoy.", "${-difference} hours less than today.")
        }
        return "$compared $peak"
    }

    fun nowHint(snapshot: UvSnapshot): String = when {
        snapshot.status !is ProtectionStatus.During -> pick("No hace falta nada", "Nothing needed")
        // Clouds, or the first minutes of the window: low now, but not for the hours ahead.
        (snapshot.currentUv ?: 0.0) < PROTECTION_THRESHOLD -> pick("Va a subir", "It will rise")
        else -> pick("Protégete ahora", "Protect yourself now")
    }

    /** "There" when the clock of the place is not the one of the phone. */
    fun nowLabel(snapshot: UvSnapshot): String =
        (if (snapshot.isOtherTimeZone) pick("Ahora allí", "Now there") else pick("Ahora", "Now")) + ", ${snapshot.now.hour}:00"

    fun peakHint(day: DayUv): String = atHour(day.maxHour).replaceFirstChar { it.uppercase() }

    /** The single tip, always about the hours ahead and not only about this moment. */
    fun advice(status: ProtectionStatus, maxUv: Double): String {
        val level = UvRiskLevel.fromValue(maxUv)
        return when (status) {
            is ProtectionStatus.Before ->
                pick(
                    "${untilHour(status.window.startHour).replaceFirstChar { it.uppercase() }} puedes estar al sol sin protección. Después, ",
                    "You can be in the sun without protection ${untilHour(status.window.startHour)}. After that, "
                ) + measures(level)
            is ProtectionStatus.During ->
                measures(level).replaceFirstChar { it.uppercase() } +
                    pick(" Repite la crema cada 2 horas.", " Reapply sunscreen every 2 hours.")
            is ProtectionStatus.After -> pick(
                "Puedes estar al aire libre sin protección el resto del día.",
                "You can be outdoors without protection for the rest of the day."
            )
            ProtectionStatus.NotNeeded -> snow()
            ProtectionStatus.NoData -> ""
        }
    }

    fun tomorrowAdvice(tomorrow: DayUv): String {
        val window = tomorrow.window ?: return snow()
        return pick("Si vas a estar fuera ${fromTo(window)}: ", "If you will be outdoors ${fromTo(window)}: ") +
            measures(UvRiskLevel.fromValue(tomorrow.max))
    }

    private fun measures(level: UvRiskLevel): String = when (level) {
        UvRiskLevel.LOW, UvRiskLevel.MODERATE -> pick(
            "gorra, gafas de sol y crema de factor 30 o más.",
            "wear a hat, sunglasses and SPF 30 or higher."
        )
        UvRiskLevel.HIGH -> pick(
            "busca la sombra y ponte gorra, gafas de sol y crema de factor 30 o más.",
            "stay in the shade and wear a hat, sunglasses and SPF 30 or higher."
        )
        UvRiskLevel.VERY_HIGH, UvRiskLevel.EXTREME -> pick(
            "evita el sol del mediodía y, si sales, ponte camiseta, gorra, gafas de sol y crema de factor 50.",
            "avoid the midday sun and, if you go out, wear a shirt, a hat, sunglasses and SPF 50."
        )
    }

    private fun snow() = pick(
        "Puedes estar al aire libre sin protección. En la nieve, que refleja el sol, ponte gafas y crema igualmente.",
        "You can be outdoors without protection. On snow, which reflects the sun, wear sunglasses and sunscreen anyway."
    )

    // endregion

    // region Widgets

    enum class Tone { PROTECT, CALM, NEUTRAL }

    /** The three lines under the place name. */
    data class WidgetLines(val label: String, val main: String, val detail: String, val tone: Tone)

    fun widget(snapshot: UvSnapshot, isLarge: Boolean): WidgetLines {
        val today = snapshot.today
            ?: return WidgetLines("", pick("Sin datos", "No data"), pick("Abre la app", "Open the app"), Tone.NEUTRAL)
        val now = snapshot.currentUv?.let { pick("Ahora ", "Now ") + uv(it) }.orEmpty()
        val max = pick("Máx. ", "Peak ") + uv(today.max)
        val detail = when {
            snapshot.ageDays == 1 -> pick("Dato de ayer", "From yesterday")
            snapshot.ageDays > 1 -> pick("Dato antiguo", "Old data")
            isLarge && now.isNotEmpty() -> now + pick(", máximo ", ", peak ") + uv(today.max)
            snapshot.status == ProtectionStatus.NotNeeded || now.isEmpty() -> max
            else -> now
        }
        val protect = pick("Protégete", "Protect")
        val notNeeded = WidgetLines(pick("Protección", "Protection"), pick("No hace falta", "Not needed"), detail, Tone.CALM)
        return when (val status = snapshot.status) {
            is ProtectionStatus.Before -> WidgetLines(protect, range(status.window), detail, Tone.PROTECT)
            is ProtectionStatus.During ->
                WidgetLines(protect, pick("hasta ", "until ") + "${status.window.endHour}\u00A0h", detail, Tone.PROTECT)
            is ProtectionStatus.After ->
                status.tomorrow?.let { WidgetLines(pick("Mañana", "Tomorrow"), range(it), detail, Tone.NEUTRAL) } ?: notNeeded
            else -> notNeeded
        }
    }

    /** Read aloud in place of the widget. */
    fun widgetDescription(snapshot: UvSnapshot): String {
        val place = if (snapshot.placeName.isBlank()) "" else "${snapshot.placeName}. "
        val today = snapshot.today ?: return place + pick(
            "Sin datos del índice UV. Abre la app para actualizar",
            "No UV data. Open the app to update"
        )
        val now = snapshot.currentUv?.let {
            pick("Índice UV ahora ", "UV index now ") + uv(it) + ", " + UvRiskLevel.fromValue(it).getLabel(isEnglish).lowercase() + ". "
        }.orEmpty()
        return place + title(snapshot).replace("\n", " ") + ". " + subtitle(snapshot) + " " + now +
            pick("Máximo ", "Peak ") + uv(today.max) + " " + atHour(today.maxHour)
    }

    // endregion
}
