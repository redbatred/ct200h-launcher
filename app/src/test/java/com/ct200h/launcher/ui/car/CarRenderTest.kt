package com.ct200h.launcher.ui.car

import com.ct200h.launcher.R
import com.ct200h.launcher.car.Drive
import org.junit.Assert.assertEquals
import org.junit.Test

class CarRenderTest {
    @Test fun eachWayOfDrivingHasItsOwnPicture() {
        assertEquals(R.drawable.car_electric, renderFor(Drive.ELECTRIC))
        assertEquals(R.drawable.car_engine, renderFor(Drive.ENGINE))
        assertEquals(R.drawable.car_regen, renderFor(Drive.REGEN))
        assertEquals(R.drawable.car_charging, renderFor(Drive.CHARGING))
    }
    @Test fun readyAndUnknownShowTheUnlitCar() {
        assertEquals(R.drawable.car_ready, renderFor(Drive.READY))
        assertEquals(R.drawable.car_ready, renderFor(Drive.UNKNOWN))
    }
}
