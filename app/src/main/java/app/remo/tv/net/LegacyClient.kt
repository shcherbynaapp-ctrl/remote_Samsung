package app.remo.tv.net

import app.remo.tv.util.tr

import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Smart TV 2010–2013 (C, D, E, F series) remote protocol on TCP port 55000.
 * The TV asks "Allow?" the first time; after that the phone is remembered by its id.
 */
class LegacyClient(
    private val ip: String,
    private val remoteId: String,
    private val remoteName: String = "Remo",
) : TvClient {
    private var socket: Socket? = null
    private var out: OutputStream? = null
    private val writer = Executors.newSingleThreadExecutor()
    private val closed = AtomicBoolean(false)
    private var listener: (TvEvent) -> Unit = {}

    override fun connect(listener: (TvEvent) -> Unit) {
        this.listener = listener
        Thread({ run() }, "legacy-tv").start()
    }

    private fun run() {
        try {
            val s = Socket()
            s.connect(InetSocketAddress(ip, PORT), 3000)
            s.soTimeout = 0
            socket = s
            out = s.getOutputStream()
            val auth = ByteArrayOutputStream().apply {
                write(byteArrayOf(0x64, 0x00))
                write(str(ip)) // description
                write(str(remoteId)) // id the TV remembers
                write(str(remoteName)) // shown in the TV prompt
            }.toByteArray()
            write(packet(auth))
            val input = DataInputStream(s.getInputStream())
            var authorised = false
            while (!closed.get()) {
                val resp = readResponse(input)
                when {
                    resp.contentEquals(byteArrayOf(0x64, 0x00, 0x01, 0x00)) -> {
                        authorised = true
                        listener(TvEvent.Connected())
                    }
                    resp.contentEquals(byteArrayOf(0x64, 0x00, 0x00, 0x00)) -> {
                        listener(TvEvent.Denied(tr("Доступ запрещён на ТВ (55000)")))
                        return
                    }
                    resp.isNotEmpty() && resp[0] == 0x0A.toByte() && !authorised -> listener(TvEvent.AwaitingApproval)
                    resp.isNotEmpty() && resp[0] == 0x65.toByte() -> {
                        listener(TvEvent.Denied(tr("Запрос на ТВ отменён или истёк")))
                        return
                    }
                    else -> Unit // key acknowledgements
                }
            }
        } catch (e: IOException) {
            if (!closed.get()) listener(TvEvent.Disconnected(e.message ?: tr("Сокет 55000 закрыт")))
        }
    }

    private fun readResponse(input: DataInputStream): ByteArray {
        input.readUnsignedByte()
        val nameLen = le16(input)
        input.skipBytes(nameLen)
        val len = le16(input)
        return ByteArray(len).also { input.readFully(it) }
    }

    private fun le16(input: DataInputStream): Int {
        val lo = input.readUnsignedByte()
        val hi = input.readUnsignedByte()
        return lo or (hi shl 8)
    }

    private fun write(bytes: ByteArray) {
        writer.execute {
            try {
                out?.write(bytes); out?.flush()
            } catch (e: IOException) {
                if (!closed.get()) listener(TvEvent.Disconnected(e.message ?: tr("Ошибка записи")))
            }
        }
    }

    override fun sendKey(key: String) {
        val payload = byteArrayOf(0x00, 0x00, 0x00) + str(key)
        write(packet(payload))
    }

    override fun sendText(text: String) {
        val payload = byteArrayOf(0x01, 0x00) + str(text)
        val app = rawStr("iphone.iapp.samsung".toByteArray())
        write(byteArrayOf(0x01) + app + rawStr(payload))
    }

    override fun close() {
        closed.set(true)
        runCatching { socket?.close() }
        writer.shutdown()
    }

    companion object {
        const val PORT = 55000

        /** Header used by every packet: type 0, empty app string, then the raw payload. */
        fun packet(payload: ByteArray): ByteArray = byteArrayOf(0x00, 0x00, 0x00) + rawStr(payload)

        fun str(s: String): ByteArray =
            rawStr(Base64.encode(s.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))

        fun rawStr(b: ByteArray): ByteArray =
            byteArrayOf((b.size and 0xFF).toByte(), ((b.size shr 8) and 0xFF).toByte()) + b

        fun isOpen(ip: String, timeoutMs: Int = 1200): Boolean = try {
            Socket().use { it.connect(InetSocketAddress(ip, PORT), timeoutMs); true }
        } catch (e: IOException) {
            false
        }
    }
}
