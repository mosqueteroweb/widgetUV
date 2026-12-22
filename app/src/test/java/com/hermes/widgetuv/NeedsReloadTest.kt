package com.hermes.widgetuv

import com.hermes.widgetuv.ui.needsReload
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class NeedsReloadTest {
    private val load = LocalDateTime.of(2026, 12, 22, 11, 7)

    @Test fun staysQuietJustAfterLoadingOrBeforeTheFirstLoad() {
        assertFalse(needsReload(load, load.plusMinutes(5)))
        assertFalse(needsReload(null, load))
    }

    @Test fun reloadsOnNewHourNewDayOrOldData() {
        assertTrue(needsReload(load, load.plusMinutes(10)))
        assertTrue(needsReload(LocalDateTime.of(2026, 12, 22, 11, 58), LocalDateTime.of(2026, 12, 22, 12, 1)))
        assertTrue(needsReload(load, load.plusDays(1)))
    }
}
