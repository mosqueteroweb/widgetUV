package com.hermes.widgetuv

import com.hermes.widgetuv.data.model.UvCurrentInfo
import com.hermes.widgetuv.widget.WidgetSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NoDataTest {
    @Test fun missingForecastIsNeverShownAsLowRisk() {
        val info = UvCurrentInfo.noData()
        assertFalse(info.hasData)

        val es = WidgetSummary(info, isEnglish = false)
        assertEquals("–", es.value)
        assertEquals("SIN DATOS", es.badge)
        assertFalse(es.description.contains("bajo", ignoreCase = true))

        val en = WidgetSummary(info, isEnglish = true)
        assertEquals("NO DATA", en.badge)
        assertFalse(en.description.contains("low", ignoreCase = true))
    }
}
