package app.remo.tv.net

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/** Sends a Wake-on-LAN magic packet. The TV must have "Power on with mobile" enabled. */
object WakeOnLan {
    fun parseMac(mac: String): ByteArray? {
        val hex = mac.replace(":", "").replace("-", "").trim()
        if (hex.length != 12) return null
        return runCatching { ByteArray(6) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() } }.getOrNull()
    }

    fun magicPacket(mac: ByteArray): ByteArray {
        val p = ByteArray(6 + 16 * 6)
        for (i in 0 until 6) p[i] = 0xFF.toByte()
        for (i in 0 until 16) System.arraycopy(mac, 0, p, 6 + i * 6, 6)
        return p
    }

    /** Blocking; call off the main thread. */
    fun send(mac: String, ip: String?): Boolean {
        val bytes = parseMac(mac)?.let(::magicPacket) ?: return false
        val targets = buildList {
            add("255.255.255.255")
            ip?.substringBeforeLast('.', "")?.takeIf { it.isNotEmpty() }?.let { add("$it.255") }
            ip?.let { add(it) }
        }
        return runCatching {
            DatagramSocket().use { s ->
                s.broadcast = true
                repeat(3) {
                    for (t in targets) for (port in intArrayOf(9, 7)) {
                        runCatching { s.send(DatagramPacket(bytes, bytes.size, InetAddress.getByName(t), port)) }
                    }
                    Thread.sleep(100)
                }
            }
            true
        }.getOrDefault(false)
    }
}
