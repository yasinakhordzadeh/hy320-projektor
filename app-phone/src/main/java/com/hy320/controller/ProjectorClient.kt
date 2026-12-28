package com.hy320.controller

import com.hy320.shared.AgentResponse
import com.hy320.shared.NetworkConfig
import com.hy320.shared.RemoteCommand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

data class DiscoveredProjector(
    val model: String,
    val ip: String
)

class ProjectorClient {
    private val sendMutex = Mutex()
    private var socket: Socket? = null
    private var reader: BufferedReader? = null
    private var writer: PrintWriter? = null

    val isConnected: Boolean
        get() = socket?.let { it.isConnected && !it.isClosed } == true

    suspend fun discoverProjectors(timeoutMs: Int = 1200): List<DiscoveredProjector> =
        withContext(Dispatchers.IO) {
            val found = linkedMapOf<String, DiscoveredProjector>()
            runCatching {
                DatagramSocket().use { udp ->
                    udp.broadcast = true
                    udp.soTimeout = timeoutMs
                    val msg = NetworkConfig.DISCOVERY_MAGIC.toByteArray()
                    val packet = DatagramPacket(
                        msg,
                        msg.size,
                        InetAddress.getByName("255.255.255.255"),
                        NetworkConfig.DISCOVERY_UDP_PORT
                    )
                    udp.send(packet)

                    val buf = ByteArray(1024)
                    val endAt = System.currentTimeMillis() + timeoutMs
                    while (System.currentTimeMillis() < endAt) {
                        val reply = DatagramPacket(buf, buf.size)
                        try {
                            udp.receive(reply)
                        } catch (_: Exception) {
                            break
                        }
                        val text = String(reply.data, 0, reply.length).trim()
                        if (text.startsWith(NetworkConfig.DISCOVERY_REPLY_PREFIX)) {
                            val parts = text.removePrefix(NetworkConfig.DISCOVERY_REPLY_PREFIX).split("|")
                            val model = parts.getOrNull(0).orEmpty().ifBlank { "HY320" }
                            val ip = parts.getOrNull(1).orEmpty().ifBlank { reply.address.hostAddress.orEmpty() }
                            if (ip.isNotBlank()) {
                                found[ip] = DiscoveredProjector(model, ip)
                            }
                        }
                    }
                }
            }
            found.values.toList()
        }

    suspend fun connect(ip: String): AgentResponse? = withContext(Dispatchers.IO) {
        sendMutex.withLock {
            disconnectInternal()
            val s = Socket()
            s.connect(InetSocketAddress(ip.trim(), NetworkConfig.CONTROL_TCP_PORT), 2500)
            s.soTimeout = 3000
            socket = s
            reader = BufferedReader(InputStreamReader(s.getInputStream()))
            writer = PrintWriter(s.getOutputStream(), true)
            writer?.println(RemoteCommand.Ping.toJsonString())
            val line = reader?.readLine()
            line?.let { AgentResponse.parse(it) }
        }
    }

    suspend fun send(command: RemoteCommand): AgentResponse? = withContext(Dispatchers.IO) {
        sendMutex.withLock {
            val w = writer ?: return@withLock null
            val r = reader ?: return@withLock null
            runCatching {
                w.println(command.toJsonString())
                val line = r.readLine() ?: return@runCatching null
                AgentResponse.parse(line)
            }.onFailure {
                disconnectInternal()
            }.getOrNull()
        }
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        sendMutex.withLock {
            disconnectInternal()
        }
    }

    private fun disconnectInternal() {
        runCatching { writer?.close() }
        runCatching { reader?.close() }
        runCatching { socket?.close() }
        writer = null
        reader = null
        socket = null
    }
}
