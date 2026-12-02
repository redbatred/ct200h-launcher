package com.ct200h.launcher.car

/** The standard readings asked of the car, each with how many data bytes its answer carries. */
enum class Pid(val code: String, val bytes: Int) {
    RPM("0C", 2),
    SPEED("0D", 1),
    COOLANT("05", 1),
    FUEL_LEVEL("2F", 1),
    HYBRID_SOC("5B", 1),
    MAF("10", 2),
    FUEL_RATE("5E", 2);

    val request: String get() = "01$code"
}

/**
 * Reads one value out of whatever the plug sent back. Returns null for anything that is not
 * a clean answer to [pid]: "NO DATA", an error, an answer cut short, or noise.
 */
fun parseObd(pid: Pid, raw: String): Double? {
    val marker = "41" + pid.code
    for (line in raw.uppercase().split('\r', '\n', '>')) {
        val hex = line.filterNot { it.isWhitespace() }
        val at = hex.indexOf(marker)
        if (at < 0) continue
        val data = hex.substring(at + marker.length)
        if (data.length < pid.bytes * 2) return null
        val values = (0 until pid.bytes).map { data.substring(it * 2, it * 2 + 2).toIntOrNull(16) ?: return null }
        return decode(pid, values)
    }
    return null
}

private fun decode(pid: Pid, v: List<Int>): Double = when (pid) {
    Pid.RPM -> (v[0] * 256 + v[1]) / 4.0
    Pid.SPEED -> v[0].toDouble()
    Pid.COOLANT -> v[0] - 40.0
    Pid.FUEL_LEVEL -> v[0] * 100.0 / 255.0
    Pid.HYBRID_SOC -> v[0] * 100.0 / 255.0
    Pid.MAF -> (v[0] * 256 + v[1]) / 100.0
    Pid.FUEL_RATE -> (v[0] * 256 + v[1]) / 20.0
}

private val VOLTS = Regex("""(\d{1,2}\.\d)V""")

/** The 12 V battery voltage from the plug's answer to "ATRV", or null if it is not a believable reading. */
fun parseVolts(raw: String): Double? =
    VOLTS.find(raw.uppercase().filterNot { it == ' ' })?.groupValues?.get(1)?.toDoubleOrNull()?.takeIf { it in 6.0..18.0 }
