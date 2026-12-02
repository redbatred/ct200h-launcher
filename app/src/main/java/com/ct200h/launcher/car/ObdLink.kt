package com.ct200h.launcher.car

import android.Manifest
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/** A paired Bluetooth device the owner can choose as the OBD plug. */
data class Plug(val address: String, val name: String)

/**
 * Talks to a standard ELM327 type OBD plug over classic Bluetooth. Everything here can
 * fail at any moment (ignition off, plug pulled, out of range); failures end [session]
 * quietly and the caller tries again later.
 */
class ObdLink(private val context: Context) {

    private val adapter
        get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    fun hasPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    /** Devices already paired in Android's Bluetooth settings. Empty when not allowed to look. */
    fun pairedPlugs(): List<Plug> = try {
        if (!hasPermission()) emptyList()
        else adapter?.bondedDevices.orEmpty()
            .map { Plug(it.address, it.name ?: it.address) }
            .sortedBy { it.name.lowercase() }
    } catch (e: SecurityException) {
        emptyList()
    }

    /**
     * Connects to the plug at [address] and reports readings through [onReadings] until
     * the connection is lost. Returns normally when it ends; never throws.
     */
    suspend fun session(address: String, onConnected: () -> Unit, onReadings: (CarReadings) -> Unit) =
        withContext(Dispatchers.IO) {
            var socket: BluetoothSocket? = null
            try {
                val device = adapter?.getRemoteDevice(address) ?: return@withContext
                socket = device.createRfcommSocketToServiceRecord(SERIAL_PORT)
                try { adapter?.cancelDiscovery() } catch (e: SecurityException) { }
                socket.connect()
                for (setup in listOf("ATZ", "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0")) ask(socket, setup, 3_000)
                ask(socket, "0100", 12_000) // the first question makes the plug find the car
                onConnected()
                poll(socket, onReadings)
            } catch (e: IOException) {
            } catch (e: SecurityException) {
            } catch (e: IllegalArgumentException) {
            } finally {
                try { socket?.close() } catch (e: IOException) { }
            }
        }

    private suspend fun poll(socket: BluetoothSocket, onReadings: (CarReadings) -> Unit) {
        val misses = mutableMapOf<Pid, Int>()
        var latest = CarReadings()
        var maf: Double? = null
        var fuelRate: Double? = null
        var silent = 0
        var round = 0

        suspend fun read(pid: Pid): Double? {
            if ((misses[pid] ?: 0) >= UNSUPPORTED_AFTER) return null
            val value = parseObd(pid, ask(socket, pid.request, 2_000))
            misses[pid] = if (value == null) (misses[pid] ?: 0) + 1 else 0
            return value
        }

        while (coroutineContext.isActive) {
            val rpm = read(Pid.RPM)
            val speed = read(Pid.SPEED)
            // A car that answers neither is switched off: give up and let the caller retry.
            silent = if (rpm == null && speed == null) silent + 1 else 0
            if (silent >= 5) return
            misses[Pid.RPM] = 0
            misses[Pid.SPEED] = 0

            fuelRate = read(Pid.FUEL_RATE)
            if (fuelRate == null) maf = read(Pid.MAF)
            latest = latest.copy(
                rpm = rpm, speedKmh = speed,
                litresPerHour = fuelLitresPerHour(fuelRate, maf, rpm),
            )
            if (round % SLOW_EVERY == 0) {
                latest = latest.copy(
                    coolantC = read(Pid.COOLANT) ?: latest.coolantC,
                    fuelPct = read(Pid.FUEL_LEVEL) ?: latest.fuelPct,
                    batteryPct = read(Pid.HYBRID_SOC) ?: latest.batteryPct,
                    volts = parseVolts(ask(socket, "ATRV", 2_000)) ?: latest.volts,
                )
            }
            round++
            onReadings(latest)
            delay(400)
        }
    }

    /** Sends one command and returns what comes back up to the plug's ">" prompt. */
    private suspend fun ask(socket: BluetoothSocket, command: String, timeoutMs: Long): String {
        val input = socket.inputStream
        while (input.available() > 0) input.read()
        socket.outputStream.write((command + "\r").toByteArray())
        socket.outputStream.flush()
        val reply = StringBuilder()
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (input.available() > 0) {
                val c = input.read()
                if (c < 0) throw IOException("closed")
                if (c.toChar() == '>') return reply.toString()
                reply.append(c.toChar())
            } else {
                delay(15)
            }
        }
        return reply.toString()
    }

    private companion object {
        val SERIAL_PORT: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        const val UNSUPPORTED_AFTER = 3
        const val SLOW_EVERY = 10
    }
}
