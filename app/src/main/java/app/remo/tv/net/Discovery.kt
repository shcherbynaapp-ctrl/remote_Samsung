package app.remo.tv.net

import android.content.Context
import android.net.wifi.WifiManager
import app.remo.tv.data.Protocol
import app.remo.tv.data.TvDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.SocketTimeoutException
import java.net.URLDecoder

/**
 * Finds Samsung TVs: SSDP M-SEARCH on 239.255.255.250:1900, then a probe of each responder
 * to tell Tizen (api/v2 on 8001), H/J (ms/1.0 on 8001) and C–F (port 55000) apart.
 */
class Discovery(private val context: Context) {

    private val searchTargets = listOf(
        "urn:samsung.com:device:RemoteControlReceiver:1",
        "urn:dial-multiscreen-org:service:dial:1",
        "urn:samsung.com:service:MultiScreenService:1",
        "urn:schemas-upnp-org:device:MediaRenderer:1",
    )

    /** Runs for about [timeoutMs] and reports each TV once, as soon as it is identified. */
    suspend fun scan(timeoutMs: Int = 5000, extraIps: Collection<String> = emptyList(), onFound: (TvDevice) -> Unit) =
        coroutineScope {
            val seen = HashSet<String>()
            val lock = Mutex()
            suspend fun consider(ip: String, location: String?, server: String?) {
                if (!lock.withLock { seen.add(ip) }) return
                launch(Dispatchers.IO) { probe(ip, location, server)?.let(onFound) }
            }
            for (ip in extraIps) consider(ip, null, null)
            withContext(Dispatchers.IO) {
                ssdp(timeoutMs) { ip, location, server -> launch { consider(ip, location, server) } }
            }
        }

    private fun ssdp(timeoutMs: Int, onResponse: (ip: String, location: String?, server: String?) -> Unit) {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val lock = wifi?.createMulticastLock("remo-ssdp")?.apply { setReferenceCounted(false); acquire() }
        try {
            MulticastSocket(null as java.net.SocketAddress?).use { sock ->
                sock.reuseAddress = true
                sock.bind(InetSocketAddress(0))
                sock.soTimeout = 400
                val group = InetAddress.getByName("239.255.255.250")
                val deadline = System.currentTimeMillis() + timeoutMs
                var nextSend = 0L
                var sends = 0
                val buf = ByteArray(2048)
                while (System.currentTimeMillis() < deadline) {
                    if (sends < 3 && System.currentTimeMillis() >= nextSend) {
                        for (st in searchTargets) {
                            val msg = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n" +
                                "MAN: \"ssdp:discover\"\r\nMX: 2\r\nST: $st\r\n\r\n"
                            val b = msg.toByteArray()
                            runCatching { sock.send(DatagramPacket(b, b.size, group, 1900)) }
                        }
                        sends++
                        nextSend = System.currentTimeMillis() + 1200
                    }
                    try {
                        val p = DatagramPacket(buf, buf.size)
                        sock.receive(p)
                        val text = String(p.data, 0, p.length)
                        val headers = text.split("\r\n").mapNotNull { line ->
                            val i = line.indexOf(':')
                            if (i <= 0) null else line.substring(0, i).trim().uppercase() to line.substring(i + 1).trim()
                        }.toMap()
                        val server = headers["SERVER"].orEmpty()
                        val st = headers["ST"].orEmpty()
                        val looksSamsung = server.contains("samsung", true) || st.contains("samsung", true) ||
                            server.contains("tizen", true) || st.contains("dial", true)
                        if (looksSamsung) onResponse(p.address.hostAddress ?: continue, headers["LOCATION"], server)
                    } catch (_: SocketTimeoutException) {
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { lock?.release() }
        }
    }

    /** Identifies one IP. Also used for manual IP entry. */
    suspend fun probe(ip: String, location: String? = null, server: String? = null): TvDevice? =
        withContext(Dispatchers.IO) {
            tizenInfo(ip)?.let { return@withContext it }
            val (fallbackName, fallbackModel) = location?.let(::upnpInfo) ?: (null to null)
            val year = ModelInfo.year(fallbackModel)
            val checks = listOf(
                async { EncryptedPairing.isEncryptedTv(ip) },
                async { LegacyClient.isOpen(ip) },
            ).awaitAll()
            val protocol = when {
                checks[0] -> Protocol.ENCRYPTED
                checks[1] -> Protocol.LEGACY
                year != null -> ModelInfo.protocolForYear(year)
                server?.contains("samsung", true) == true -> Protocol.LEGACY
                else -> null
            } ?: return@withContext null
            TvDevice(
                id = "ip:$ip",
                name = cleanName(fallbackName) ?: "Samsung TV",
                model = fallbackModel.orEmpty(),
                year = year,
                ip = ip,
                protocol = protocol,
            )
        }

    private fun tizenInfo(ip: String): TvDevice? = runCatching {
        Http.probe.newCall(Request.Builder().url("http://$ip:8001/api/v2/").build()).execute().use { r ->
            if (!r.isSuccessful) return null
            val json = JSONObject(r.body?.string() ?: return null)
            val dev = json.optJSONObject("device") ?: JSONObject()
            val model = dev.optString("modelName").ifBlank { json.optString("name") }
            val name = runCatching { URLDecoder.decode(dev.optString("name").ifBlank { json.optString("name") }, "UTF-8") }
                .getOrDefault("Samsung TV")
            val mac = dev.optString("wifiMac").ifBlank { null }
            TvDevice(
                id = mac?.let { "mac:" + it.lowercase() } ?: "ip:$ip",
                name = cleanName(name) ?: "Samsung TV",
                model = model,
                year = ModelInfo.year(model),
                ip = ip,
                mac = mac,
                protocol = Protocol.TIZEN,
            )
        }
    }.getOrNull()

    private fun upnpInfo(location: String): Pair<String?, String?>? = runCatching {
        Http.probe.newCall(Request.Builder().url(location).build()).execute().use { r ->
            val xml = r.body?.string() ?: return null
            fun tag(t: String) = Regex("<$t>([^<]*)</$t>").find(xml)?.groupValues?.get(1)
            tag("friendlyName") to (tag("modelName") ?: tag("modelNumber"))
        }
    }.getOrNull()

    private fun cleanName(name: String?): String? =
        name?.removePrefix("[TV]")?.removePrefix("[TV] ")?.trim()?.ifBlank { null }
}
