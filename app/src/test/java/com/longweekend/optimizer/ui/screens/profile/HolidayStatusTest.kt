package com.longweekend.optimizer.ui.screens.profile

import com.longweekend.optimizer.repository.HolidayDataStatus
import com.longweekend.optimizer.repository.HolidayRepository
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HolidayStatusTest {
    @Test
    fun onlyCompleteFreshCoverageIsMarkedCurrent() {
        val now = 2 * HolidayRepository.UPDATE_AFTER_MS
        val complete = HolidayDataStatus(6, 6, now - HolidayRepository.UPDATE_AFTER_MS)
        assertTrue(complete.isCurrent(now))
        assertFalse(complete.isCurrent(now + 1))
        assertFalse(complete.copy(storedYears = 5).isCurrent(now))
        assertFalse(complete.copy(oldestUpdate = null).isCurrent(now))
    }
}
