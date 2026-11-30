package app.remo.tv.cast

import app.remo.tv.net.Http
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.SocketTimeoutException
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/** UPnP AVTransport control of the TV's DLNA media renderer (Samsung DMR, usually port 9197). */
object Dlna {
    private const val AVT = "urn:schemas-upnp-org:service:AVTransport:1"
    private val cache = ConcurrentHashMap<String, String>()
    private val client by lazy {
        Http.probe.newBuilder().readTimeout(8, java.util.concurrent.TimeUnit.SECONDS).connectTimeout(3, java.util.concurrent.TimeUnit.SECONDS).build()
    }

    /** Finds the AVTransport control URL of the renderer at [tvIp], or null. Blocking. */
    fun controlUrl(tvIp: String): String? {
        cache[tvIp]?.let { return it }
        val locations = buildList {
            ssdpLocation(tvIp)?.let { add(it) }
            add("http://$tvIp:9197/dmr")
        }
        for (loc in locations) {
            val url = runCatching { parseControl(loc) }.getOrNull() ?: continue
            cache[tvIp] = url
            return url
        }
        return null
    }

    private fun ssdpLocation(tvIp: String): String? = runCatching {
        MulticastSocket(null as java.net.SocketAddress?).use { sock ->
            sock.reuseAddress = true
            sock.bind(InetSocketAddress(0))
            sock.soTimeout = 500
            val msg = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: $AVT\r\n\r\n".toByteArray()
            val group = InetAddress.getByName("239.255.255.250")
            val deadline = System.currentTimeMillis() + 2500
            val buf = ByteArray(2048)
            var sent = 0
            while (System.currentTimeMillis() < deadline) {
                if (sent < 2) { sock.send(DatagramPacket(msg, msg.size, group, 1900)); sent++ }
                try {
                    val p = DatagramPacket(buf, buf.size)
                    sock.receive(p)
                    if (p.address.hostAddress != tvIp) continue
                    val text = String(p.data, 0, p.length)
                    text.split("\r\n").firstOrNull { it.lowercase().startsWith("location:") }?.let { return@use it.substringAfter(':').trim() }
                } catch (_: SocketTimeoutException) { }
            }
            null
        }
    }.getOrNull()

    private fun parseControl(location: String): String? {
        val xml = Http.probe.newCall(Request.Builder().url(location).build()).execute().use { if (it.isSuccessful) it.body?.string() else null } ?: return null
        val services = Regex("<service>(.*?)</service>", RegexOption.DOT_MATCHES_ALL).findAll(xml)
        for (s in services) {
            val body = s.groupValues[1]
            if (!body.contains("AVTransport")) continue
            val ctrl = Regex("<controlURL>(.*?)</controlURL>").find(body)?.groupValues?.get(1)?.trim() ?: continue
            val base = Regex("<URLBase>(.*?)</URLBase>").find(xml)?.groupValues?.get(1)?.trim() ?: location
            return URL(URL(base), ctrl).toString()
        }
        return null
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    fun didl(url: String, mime: String, title: String, live: Boolean): String {
        val cls = when {
            mime.startsWith("image") -> "object.item.imageItem.photo"
            mime.startsWith("audio") -> "object.item.audioItem.musicTrack"
            else -> "object.item.videoItem"
        }
        val pn = if (live) "DLNA.ORG_OP=00;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=0D700000000000000000000000000000"
        else "DLNA.ORG_OP=01;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=01700000000000000000000000000000"
        return "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\" " +
            "xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\"><item id=\"remo\" parentID=\"0\" restricted=\"1\">" +
            "<dc:title>${esc(title)}</dc:title><upnp:class>$cls</upnp:class>" +
            "<res protocolInfo=\"http-get:*:$mime:$pn\">${esc(url)}</res></item></DIDL-Lite>"
    }

    private fun soap(control: String, action: String, args: String): Boolean {
        val body = "<?xml version=\"1.0\" encoding=\"utf-8\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" " +
            "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body><u:$action xmlns:u=\"$AVT\">" +
            "<InstanceID>0</InstanceID>$args</u:$action></s:Body></s:Envelope>"
        val req = Request.Builder().url(control)
            .header("SOAPACTION", "\"$AVT#$action\"")
            .post(body.toRequestBody("text/xml; charset=\"utf-8\"".toMediaType()))
            .build()
        return runCatching { client.newCall(req).execute().use { it.isSuccessful } }.getOrDefault(false)
    }

    fun play(control: String, url: String, mime: String, title: String, live: Boolean = false): Boolean {
        soap(control, "Stop", "")
        val ok = soap(control, "SetAVTransportURI", "<CurrentURI>${esc(url)}</CurrentURI><CurrentURIMetaData>${esc(didl(url, mime, title, live))}</CurrentURIMetaData>")
        if (!ok) return false
        return soap(control, "Play", "<Speed>1</Speed>")
    }

    fun stop(control: String) = soap(control, "Stop", "")
}
