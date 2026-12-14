package com.tuxy.airo.background

import org.junit.Assert.assertEquals
import org.junit.Test

class LiveUpdateTextTest {
    @Test
    fun `title uses to between airports`() {
        assertEquals("SQ 318: SIN to LHR", LiveUpdateText.title("SQ 318", "SIN", "LHR"))
    }

    @Test
    fun `body keeps duration format consistent with chip`() {
        assertEquals("Lands 19:20: 1h 53m remaining", LiveUpdateText.body("19:20", "1h 53m"))
    }

    @Test
    fun `chip formats minutes and landed state`() {
        assertEquals("45m", LiveUpdateText.chipText(45, "Landing"))
        assertEquals("1h 53m", LiveUpdateText.chipText(113, "Landing"))
        assertEquals("Landing", LiveUpdateText.chipText(0, "Landing"))
    }
}
