package com.rocknrollracing.mobile

import android.os.Handler
import android.os.Looper
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Simple Wi-Fi input relay. Both devices need the exact same ROM.
 * It relays button transitions and does not provide rollback or latency compensation.
 */
class LanNetplay(
    private val host: Boolean,
    private val hostAddress: String?,
    private val onRemoteInput: (port: Int, id: Int, pressed: Boolean) -> Unit,
    private val onStatus: (String) -> Unit
) : AutoCloseable {
    companion object { const val PORT = 45678 }
    private val running = AtomicBoolean(false)
    @Volatile private var receiveSocket: DatagramSocket? = null
    @Volatile private var sendSocket: DatagramSocket? = null
    @Volatile private var peerAddress: InetAddress? = null
    @Volatile private var peerPort: Int = PORT
    private val remotePort = if (host) 1 else 0

    fun start() {
        if (!running.compareAndSet(false, true)) return
        Thread({
            try {
                val receiver = DatagramSocket(if (host) PORT else 0)
                receiveSocket = receiver
                sendSocket = DatagramSocket()
                post(if (host) "Ожидание соперника • UDP $PORT" else "Подключение к $hostAddress")
                val buffer = ByteArray(64)
                while (running.get()) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    receiver.receive(packet)
                    if (host) { peerAddress = packet.address; peerPort = packet.port }
                    val parts = String(packet.data, packet.offset, packet.length).split(',')
                    if (parts.size == 2) {
                        val id = parts[0].toIntOrNull()
                        if (id != null && id in 0..11) onRemoteInput(remotePort, id, parts[1] == "1")
                    }
                }
            } catch (e: Exception) {
                if (running.get()) post("Ошибка Wi-Fi: ${e.message}")
            }
        }, "rnr-lan-receiver").start()
    }

    fun send(id: Int, pressed: Boolean) {
        if (!running.get()) return
        try {
            val target = if (host) peerAddress else hostAddress?.let(InetAddress::getByName)
            if (target == null) return
            val port = if (host) peerPort else PORT
            val bytes = "$id,${if (pressed) 1 else 0}".toByteArray()
            sendSocket?.send(DatagramPacket(bytes, bytes.size, target, port))
        } catch (e: Exception) { post("Wi-Fi send: ${e.message}") }
    }

    private fun post(message: String) { Handler(Looper.getMainLooper()).post { onStatus(message) } }

    override fun close() {
        running.set(false)
        receiveSocket?.close(); sendSocket?.close()
        receiveSocket = null; sendSocket = null
    }
}
