package app.remo.tv.cast

import android.content.Context
import android.net.Uri
import java.io.BufferedOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * Tiny HTTP server on the phone that the TV pulls media from (DLNA renderers fetch by URL).
 * Serves picked files with Range support, and the live screen stream as an endless MPEG-TS.
 */
class MediaServer(private val context: Context) {
    private sealed interface Item
    private data class FileItem(val uri: Uri, val mime: String, val size: Long) : Item
    private class LiveItem(val stream: LiveStream, val mime: String) : Item

    private val items = ConcurrentHashMap<String, Item>()
    private val pool = Executors.newCachedThreadPool()
    @Volatile private var server: ServerSocket? = null

    val port: Int get() = server?.localPort ?: 0

    @Synchronized
    fun start() {
        if (server != null) return
        val s = ServerSocket(0)
        server = s
        pool.execute {
            while (!s.isClosed) {
                val c = runCatching { s.accept() }.getOrNull() ?: break
                pool.execute { runCatching { handle(c) }; runCatching { c.close() } }
            }
        }
    }

    fun publishFile(uri: Uri, mime: String, ext: String): String {
        val size = runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } }.getOrNull() ?: -1L
        val path = "/m/${UUID.randomUUID()}.$ext"
        items[path] = FileItem(uri, mime, size)
        return path
    }

    fun publishLive(stream: LiveStream): String {
        val path = "/live/${UUID.randomUUID()}.ts"
        items[path] = LiveItem(stream, "video/mp2t")
        return path
    }

    fun unpublish(path: String) { items.remove(path) }

    /** URL as seen from [tvIp]: uses the phone address on the interface that routes to the TV. */
    fun urlFor(path: String, tvIp: String): String = "http://${localIpFor(tvIp)}:$port$path"

    private fun handle(sock: Socket) {
        sock.soTimeout = 15000
        val input = sock.getInputStream()
        val head = readHead(input) ?: return
        val lines = head.split("\r\n")
        val parts = lines.first().split(" ")
        if (parts.size < 2) return
        val method = parts[0]
        val path = parts[1].substringBefore('?')
        val headers = lines.drop(1).mapNotNull { l -> l.indexOf(':').takeIf { it > 0 }?.let { l.substring(0, it).trim().lowercase() to l.substring(it + 1).trim() } }.toMap()
        val out = BufferedOutputStream(sock.getOutputStream(), 64 * 1024)
        when (val item = items[path]) {
            null -> respond(out, "404 Not Found", mapOf("Content-Length" to "0"))
            is FileItem -> serveFile(out, item, method, headers["range"])
            is LiveItem -> serveLive(out, item, method)
        }
        out.flush()
    }

    private fun serveFile(out: OutputStream, item: FileItem, method: String, range: String?) {
        val total = item.size
        var start = 0L
        var end = if (total > 0) total - 1 else -1L
        var partial = false
        if (range != null && total > 0) {
            Regex("bytes=(\\d*)-(\\d*)").find(range)?.let { m ->
                val a = m.groupValues[1]; val b = m.groupValues[2]
                if (a.isNotEmpty()) { start = a.toLong(); if (b.isNotEmpty()) end = minOf(b.toLong(), total - 1) }
                else if (b.isNotEmpty()) { start = maxOf(0, total - b.toLong()) }
                partial = true
            }
        }
        val dlnaFlags = if (item.mime.startsWith("image")) "Interactive" else "Streaming"
        val h = linkedMapOf(
            "Content-Type" to item.mime,
            "Accept-Ranges" to "bytes",
            "transferMode.dlna.org" to dlnaFlags,
            "contentFeatures.dlna.org" to "DLNA.ORG_OP=01;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=01700000000000000000000000000000",
            "Connection" to "close",
        )
        if (total > 0) {
            h["Content-Length"] = (end - start + 1).toString()
            if (partial) h["Content-Range"] = "bytes $start-$end/$total"
        }
        respond(out, if (partial) "206 Partial Content" else "200 OK", h)
        if (method == "HEAD") return
        context.contentResolver.openInputStream(item.uri)?.use { ins ->
            var skip = start
            while (skip > 0) { val k = ins.skip(skip); if (k <= 0) break; skip -= k }
            var left = if (total > 0) end - start + 1 else Long.MAX_VALUE
            val buf = ByteArray(64 * 1024)
            while (left > 0) {
                val n = ins.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                if (n < 0) break
                out.write(buf, 0, n); left -= n
            }
        }
    }

    private fun serveLive(out: OutputStream, item: LiveItem, method: String) {
        respond(out, "200 OK", linkedMapOf(
            "Content-Type" to item.mime,
            "transferMode.dlna.org" to "Streaming",
            "contentFeatures.dlna.org" to "DLNA.ORG_OP=00;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=0D700000000000000000000000000000",
            "Connection" to "close",
            "Cache-Control" to "no-cache",
        ))
        out.flush()
        if (method == "HEAD") return
        val q = item.stream.subscribe()
        try {
            while (item.stream.running) {
                val chunk = q.poll(2, TimeUnit.SECONDS) ?: continue
                out.write(chunk); out.flush()
            }
        } finally { item.stream.unsubscribe(q) }
    }

    private fun respond(out: OutputStream, status: String, headers: Map<String, String>) {
        val sb = StringBuilder("HTTP/1.1 $status\r\nServer: Remo/1.0 UPnP/1.0 DLNADOC/1.50\r\n")
        headers.forEach { (k, v) -> sb.append(k).append(": ").append(v).append("\r\n") }
        sb.append("\r\n")
        out.write(sb.toString().toByteArray())
    }

    private fun readHead(input: InputStream): String? {
        val b = StringBuilder()
        var last4 = 0
        while (b.length < 16384) {
            val c = input.read()
            if (c < 0) return null
            b.append(c.toChar())
            last4 = (last4 shl 8) or c
            if (last4 == 0x0D0A0D0A) return b.toString().trimEnd()
        }
        return null
    }

    fun stop() {
        runCatching { server?.close() }
        server = null
        items.clear()
    }

    companion object {
        fun localIpFor(tvIp: String): String = runCatching {
            DatagramSocket().use { it.connect(InetAddress.getByName(tvIp), 9); it.localAddress.hostAddress }
        }.getOrNull()?.takeIf { it != "0.0.0.0" } ?: "127.0.0.1"
    }
}

/** Fan-out of live bytes to every connected TV (usually one). Each subscriber gets its own queue. */
class LiveStream {
    @Volatile var running = true
    private val subs = java.util.concurrent.CopyOnWriteArrayList<LinkedBlockingQueue<ByteArray>>()
    /** Last keyframe group header (PAT/PMT + SPS/PPS + IDR) so a new client can start cleanly. */
    @Volatile var lastKey: ByteArray? = null

    fun subscribe(): LinkedBlockingQueue<ByteArray> {
        val q = LinkedBlockingQueue<ByteArray>(600)
        lastKey?.let { q.offer(it) }
        subs.add(q); return q
    }
    fun unsubscribe(q: LinkedBlockingQueue<ByteArray>) { subs.remove(q) }
    fun push(b: ByteArray, key: Boolean) {
        if (key) lastKey = b
        for (q in subs) if (!q.offer(b)) { q.clear(); lastKey?.let { q.offer(it) } }
    }
    fun close() { running = false; subs.clear() }
}
