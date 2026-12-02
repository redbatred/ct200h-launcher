package com.ct200h.launcher.car

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** How things stand with the OBD plug. */
enum class Link { NOT_SET, NO_PERMISSION, CONNECTING, CONNECTED }

data class CarState(
    val link: Link = Link.NOT_SET,
    val readings: CarReadings = CarReadings(),
    val drive: Drive = Drive.UNKNOWN,
    val trip: Trip = Trip(),
)

/**
 * Keeps the car's live values and the trip totals. Runs for as long as the screen is on,
 * whichever app is in front, so the trip keeps counting while navigating.
 *
 * @param plugAddress the chosen OBD plug, null when none is chosen
 * @param gpsSpeedKmh road speed from GPS, used for the trip when the car is not answering
 */
class CarRepository(
    private val link: ObdLink,
    plugAddress: Flow<String?>,
    private val gpsSpeedKmh: () -> Double?,
    scope: CoroutineScope,
    private val onTripEnded: (Trip) -> Unit = {},
) {
    private val _state = MutableStateFlow(CarState())
    val state: StateFlow<CarState> = _state

    @Volatile private var live = CarReadings()
    @Volatile private var linkState = Link.NOT_SET

    init {
        scope.launch {
            plugAddress.distinctUntilChanged().collectLatest { address ->
                live = CarReadings()
                if (address == null) {
                    linkState = Link.NOT_SET
                    return@collectLatest
                }
                while (true) {
                    if (!link.hasPermission()) {
                        linkState = Link.NO_PERMISSION
                    } else {
                        linkState = Link.CONNECTING
                        link.session(address, onConnected = { linkState = Link.CONNECTED }) { live = it }
                        live = CarReadings()
                        linkState = Link.CONNECTING
                    }
                    delay(RETRY_MS)
                }
            }
        }
        scope.launch {
            var last = SystemClock.elapsedRealtime()
            var previousSpeed: Double? = null
            var idleMs = 0L
            while (true) {
                delay(1000)
                val now = SystemClock.elapsedRealtime()
                val demo = demoReadings?.invoke()
                val readings = demo ?: live
                val speed = readings.speedKmh ?: gpsSpeedKmh()
                val before = _state.value
                // a parked car with no trip begun is not timed, so nothing changes and nothing is redrawn
                val counting = underWay(before.trip, speed, carOn = readings.rpm != null)
                _state.value = CarState(
                    link = if (demo != null) Link.CONNECTED else linkState,
                    readings = readings,
                    drive = inferDrive(readings.rpm, readings.speedKmh, previousSpeed),
                    trip = if (counting) before.trip.advance(now - last, speed, readings.litresPerHour, engineOn = readings.rpm?.let { it > 300.0 }) else before.trip,
                )
                // a trip ends by itself once the car has stood still for a while; one too short to keep is simply cleared
                idleMs = if ((speed ?: 0.0) < 1.0) idleMs + (now - last).coerceAtMost(5_000) else 0L
                if (tripOver(idleMs) && _state.value.trip != Trip()) {
                    if (worthKeeping(_state.value.trip)) onTripEnded(_state.value.trip)
                    _state.value = _state.value.copy(trip = Trip())
                }
                previousSpeed = readings.speedKmh
                last = now
            }
        }
    }

    fun resetTrip() {
        onTripEnded(_state.value.trip)
        _state.value = _state.value.copy(trip = Trip())
    }

    companion object {
        private const val RETRY_MS = 15_000L

        /** Test builds can supply made up readings here to show the screen without a car. */
        @Volatile var demoReadings: (() -> CarReadings)? = null
    }
}
