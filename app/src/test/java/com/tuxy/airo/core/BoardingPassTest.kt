package com.tuxy.airo.core

import com.tuxy.airo.core.model.BarcodeFormat
import com.tuxy.airo.core.model.BoardingPassParser
import com.tuxy.airo.core.model.CabinClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class BoardingPassTest {

    private val sample = "M1" + "DOE/JOHN".padEnd(20) + "E" + "ABC123 ".padEnd(7) +
        "SIN" + "LHR" + "SQ" + "00318" + "344" + "Y" + "012A" + "00001" + "1" + "000"

    @Test
    fun `parses a standard BCBP record`() {
        val pass = BoardingPassParser.parse(sample, BarcodeFormat.Aztec, LocalDate.of(2026, 12, 9))
        assertNotNull(pass)
        assertEquals("DOE/JOHN", pass!!.passengerName)
        assertEquals("John Doe", pass.displayName)
        assertEquals("ABC123", pass.bookingReference)
        assertEquals("SIN", pass.from)
        assertEquals("LHR", pass.to)
        assertEquals("SQ", pass.carrier)
        assertEquals("318", pass.flightNumber)
        assertEquals(LocalDate.of(2026, 12, 10), pass.travelDate)
        assertEquals("012A", pass.seat)
        assertEquals(CabinClass.Economy, pass.cabin)
        assertEquals(true, pass.electronicTicket)
    }

    @Test
    fun `rejects short or non-BCBP input`() {
        assertNull(BoardingPassParser.parse("hello", BarcodeFormat.QrCode))
        assertNull(BoardingPassParser.parse("M1" + "X".repeat(20), BarcodeFormat.QrCode))
    }

    @Test
    fun `year inference chooses the nearest year`() {
        assertEquals(
            LocalDate.of(2026, 12, 10),
            BoardingPassParser.julianToDate(344, LocalDate.of(2026, 12, 9)),
        )
        assertEquals(
            LocalDate.of(2027, 1, 2),
            BoardingPassParser.julianToDate(2, LocalDate.of(2026, 12, 30)),
        )
        assertNull(BoardingPassParser.julianToDate(0, LocalDate.of(2026, 1, 1)))
    }

    @Test
    fun `display name handles surname-only records`() {
        val raw = "M1" + "SMITH".padEnd(20) + "E" + "XYZ789 ".padEnd(7) +
            "SIN" + "LHR" + "BA" + "00015" + "344" + "J" + "001B" + "00002" + "1" + "000"
        val pass = BoardingPassParser.parse(raw, BarcodeFormat.Pdf417, LocalDate.of(2026, 12, 9))!!
        assertEquals("Smith", pass.displayName)
        assertEquals(CabinClass.Business, pass.cabin)
    }
}
