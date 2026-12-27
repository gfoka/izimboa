package com.izimboa.app

import com.izimboa.app.data.RentalCar
import com.izimboa.app.data.RentalPeriod
import com.izimboa.app.data.RentalUnit
import com.izimboa.app.ui.fcfa
import com.izimboa.app.ui.formatPhone
import com.izimboa.app.ui.isCameroonPhone
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatTest {
    @Test fun montantsEnFcfa() {
        assertEquals("1 725 FCFA", fcfa(1725))
        assertEquals("15 000 FCFA", fcfa(15000))
    }

    @Test fun numerosCamerounais() {
        assertTrue(isCameroonPhone("6 99 78 65 14"))
        assertTrue(isCameroonPhone("+237699786514"))
        assertTrue(isCameroonPhone("237 699-78-65-14"))
        assertFalse(isCameroonPhone("69978651"))
        assertFalse(isCameroonPhone("599786514"))
        assertEquals("+237 6 99 78 65 14", formatPhone("699786514"))
    }

    @Test fun estimationDUneLocation() {
        val car = RentalCar("v", "Prado", city = "Douala", dayPriceXaf = 60000, driverDayXaf = 10000)
        assertEquals(180000L, car.estimate(RentalUnit.DAY, 3, withDriver = false))
        assertEquals(210000L, car.estimate(RentalUnit.DAY, 3, withDriver = true))
        assertEquals(null, car.estimate(RentalUnit.MONTH, 1, withDriver = false))
        assertEquals("2027-01-04T07:00:00Z", RentalPeriod(RentalUnit.DAY, 3, LocalDate.of(2027, 1, 4), 8).startAt.toString())
    }
}
