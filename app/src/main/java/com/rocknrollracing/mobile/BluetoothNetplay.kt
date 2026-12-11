package com.rocknrollracing.mobile

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.os.Handler
import android.os.Looper
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/** Bluetooth RFCOMM joypad relay. Devices must be paired in Android settings first. */
class BluetoothNetplay(
    private val host: Boolean,
    private val remoteAddress: String?,
    private val onRemoteInput: (port: Int, id: Int, pressed: Boolean) -> Unit,
    private val onStatus: (String) -> Unit
) : AutoCloseable {
    companion object {
        private val SERVICE_ID: UUID = UUID.fromString("5d2c7f34-1c7e-4f6b-9a61-6c3a2b55d9e1")
        private const val SERVICE_NAME = "RockNRollRacing"
    }
    private val running = AtomicBoolean(false)
    @Volatile private var socket: BluetoothSocket? = null
    @Volatile private var serverSocket: BluetoothServerSocket? = null
    @Volatile private var output: DataOutputStream? = null
    private val remotePort = if (host) 1 else 0

    fun start() {
        if (!running.compareAndSet(false, true)) return
        Thread({
            try {
                val adapter = BluetoothAdapter.getDefaultAdapter() ?: error("Bluetooth недоступен")
                val connected = if (host) {
                    post("Ожидание Bluetooth-соперника")
                    val server = adapter.listenUsingRfcommWithServiceRecord(SERVICE_NAME, SERVICE_ID)
                    serverSocket = server
                    val client = server.accept()
                    server.close()
                    serverSocket = null
                    client
                } else {
                    post("Подключение по Bluetooth")
                    val device = adapter.getRemoteDevice(remoteAddress ?: error("Не выбран телефон"))
                    device.createRfcommSocketToServiceRecord(SERVICE_ID).also { socket = it; it.connect() }
                }
                socket = connected
                output = DataOutputStream(connected.outputStream)
                post("Bluetooth-соперник подключён")
                val input = DataInputStream(connected.inputStream)
                while (running.get()) {
                    val id = input.readUnsignedByte()
                    val down = input.readUnsignedByte() != 0
                    if (id in 0..11) onRemoteInput(remotePort, id, down)
                }
            } catch (e: Exception) {
                if (running.get()) post("Ошибка Bluetooth: ${e.message}")
            }
        }, "rnr-bt-netplay").start()
    }

    @Synchronized fun send(id: Int, pressed: Boolean) {
        if (!running.get() || id !in 0..11) return
        try {
            val stream = output ?: return
            stream.writeByte(id); stream.writeByte(if (pressed) 1 else 0); stream.flush()
        } catch (e: Exception) { post("Bluetooth send: ${e.message}") }
    }

    private fun post(message: String) { Handler(Looper.getMainLooper()).post { onStatus(message) } }

    override fun close() {
        running.set(false)
        try { serverSocket?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        serverSocket = null; socket = null; output = null
    }
}
