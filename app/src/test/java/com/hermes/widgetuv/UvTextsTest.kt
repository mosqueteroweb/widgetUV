package com.hermes.widgetuv

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.hermes.widgetuv.ui.UvTexts
import com.hermes.widgetuv.widget.WidgetScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UvTextsTest {
    private val es = UvTexts(isEnglish = false)
    private val en = UvTexts(isEnglish = true)

    private fun main(texts: UvTexts, hour: Int) = texts.widget(snapshot(SUNNY, MILD, hour), isLarge = false)

    @Test fun widgetSaysWhatMattersAtEachMoment() {
        assertEquals("11–17\u00A0h", main(es, 9).main)
        assertEquals("Ahora 0,8", main(es, 9).detail)
        assertEquals("hasta 17\u00A0h", main(es, 13).main)
        assertEquals("until 17\u00A0h", main(en, 13).main)
        assertEquals("Mañana", main(es, 18).label)
        val winter = es.widget(snapshot(WINTER, WINTER, 9), isLarge = false)
        assertEquals("No hace falta", winter.main)
        assertEquals("Máx. 1,9", winter.detail)
        assertEquals("Dato de ayer", es.widget(snapshot(SUNNY, null, 9, daysLater = 1), isLarge = false).detail)
    }

    @Test fun missingForecastIsNeverShownAsNoRisk() {
        val empty = snapshot(null, null, 9)
        listOf(es to "Sin datos", en to "No data").forEach { (texts, expected) ->
            assertEquals(expected, texts.widget(empty, isLarge = false).main)
            assertTrue(texts.widgetDescription(empty).contains("dat", ignoreCase = true))
        }
        assertFalse(es.widgetDescription(empty).contains("falta"))
    }

    @Test fun appTexts() {
        val morning = snapshot(SUNNY, MILD, 9)
        assertEquals("Protégete\nde 11 a 17\u00A0h", es.title(morning))
        assertEquals("Faltan unas 2 horas. El máximo es a las 14\u00A0h, con 7,1.", es.subtitle(morning))
        assertEquals("Protect yourself\nuntil 17:00", en.title(snapshot(SUNNY, MILD, 13)))
        assertEquals("El máximo ha sido a las 14\u00A0h, con 7,1.", es.subtitle(snapshot(SUNNY, MILD, 15)))
        assertEquals("Mañana tampoco hará falta.", es.subtitle(snapshot(SUNNY, WINTER, 19)))
        assertEquals(
            "Hasta las 11\u00A0h puedes estar al sol sin protección. Después, busca la sombra y ponte gorra, gafas de sol y crema de factor 30 o más.",
            es.advice(morning.status, 7.1)
        )
    }

    @Test fun aLowIndexInsideTheWindowIsNotCalledSafe() {
        val cloudy = SUNNY.toMutableList().also { it[13] = 1.7 }
        assertEquals("Va a subir", es.nowHint(snapshot(cloudy, MILD, 13)))
        assertEquals("Protégete ahora", es.nowHint(snapshot(SUNNY, MILD, 13)))
        assertEquals("No hace falta nada", es.nowHint(snapshot(SUNNY, MILD, 9)))
    }

    @Test fun widgetTextNeverOutgrowsItsCell() {
        val design = DpSize(80.dp, 80.dp)
        assertEquals(1f, WidgetScale.factor(design, design, 1.5f), 0f)
        assertEquals(1.7f, WidgetScale.factor(DpSize(200.dp, 200.dp), design, 1f), 0f)
        assertEquals(2.5f, WidgetScale.factor(DpSize(200.dp, 200.dp), design, 1.5f), 0f)
        assertEquals(0.75f, WidgetScale.factor(DpSize(60.dp, 70.dp), design, 1f), 0f)
    }
}
