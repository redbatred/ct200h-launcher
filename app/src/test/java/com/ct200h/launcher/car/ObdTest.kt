package com.ct200h.launcher.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ObdTest {
    @Test fun rpm() = assertEquals(1726.0, parseObd(Pid.RPM, "41 0C 1A F8 \r\r>")!!, 0.01)
    @Test fun speed() = assertEquals(60.0, parseObd(Pid.SPEED, "410D3C")!!, 0.01)
    @Test fun coolantHasOffset() = assertEquals(88.0, parseObd(Pid.COOLANT, "41 05 80")!!, 0.01)
    @Test fun fuelLevelIsPercent() = assertEquals(50.2, parseObd(Pid.FUEL_LEVEL, "41 2F 80")!!, 0.1)
    @Test fun hybridBatteryIsPercent() = assertEquals(60.0, parseObd(Pid.HYBRID_SOC, "41 5B 99")!!, 0.1)
    @Test fun maf() = assertEquals(12.34, parseObd(Pid.MAF, "41 10 04 D2")!!, 0.001)
    @Test fun fuelRate() = assertEquals(2.5, parseObd(Pid.FUEL_RATE, "41 5E 00 32")!!, 0.001)
    @Test fun echoAndSearchingAreIgnored() =
        assertEquals(60.0, parseObd(Pid.SPEED, "010D\rSEARCHING...\r41 0D 3C\r\r>")!!, 0.01)
    @Test fun multiLineHeadersOffTakesFirstMatch() =
        assertEquals(60.0, parseObd(Pid.SPEED, "41 0D 3C\r41 0D 3C\r>")!!, 0.01)
    @Test fun noDataIsNull() {
        assertNull(parseObd(Pid.FUEL_LEVEL, "NO DATA\r>")); assertNull(parseObd(Pid.RPM, "?\r>"))
        assertNull(parseObd(Pid.RPM, "")); assertNull(parseObd(Pid.RPM, "UNABLE TO CONNECT"))
    }
    @Test fun answerForAnotherPidIsNull() = assertNull(parseObd(Pid.RPM, "41 0D 3C"))
    @Test fun truncatedAnswerIsNull() = assertNull(parseObd(Pid.RPM, "41 0C 1A"))
    @Test fun garbageIsNull() = assertNull(parseObd(Pid.SPEED, "41 0D ZZ"))

    @Test fun plugVoltage() = assertEquals(12.6, parseVolts("12.6V\r\r>")!!, 0.001)
    @Test fun plugVoltageAfterItsEcho() = assertEquals(14.1, parseVolts("ATRV\r14.1V\r>")!!, 0.001)
    @Test fun plugVoltageThatMakesNoSenseIsNull() {
        assertNull(parseVolts("?\r>")); assertNull(parseVolts("")); assertNull(parseVolts("0.0V")); assertNull(parseVolts("99.9V"))
    }
}
