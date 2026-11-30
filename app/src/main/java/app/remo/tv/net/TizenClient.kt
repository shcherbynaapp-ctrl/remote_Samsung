package app.remo.tv.net

import app.remo.tv.util.tr

import android.util.Base64
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Tizen (2016+) remote control API:
 * wss://IP:8002/api/v2/channels/samsung.remote.control?name=BASE64&token=TOKEN
 * falling back to ws://IP:8001 for early Tizen models without TLS.
 */
class TizenClient(
    private val ip: String,
    private val token: String?,
    private val appName: String = "Remo",
) : TvClient {
    override val supportsApps = true
    override val supportsHold = true
    override val supportsLiveText = true
    override val supportsCursor = true

    private var ws: WebSocket? = null
    private var listener: (TvEvent) -> Unit = {}
    private val closed = AtomicBoolean(false)
    private val connected = AtomicBoolean(false)

    override fun connect(listener: (TvEvent) -> Unit) {
        this.listener = listener
        open(secure = true)
    }

    private fun url(secure: Boolean): String {
        val name = Base64.encodeToString(appName.toByteArray(), Base64.NO_WRAP)
        val base = if (secure) "wss://$ip:8002" else "ws://$ip:8001"
        val tk = if (secure && !token.isNullOrBlank()) "&token=$token" else ""
        return "$base/api/v2/channels/samsung.remote.control?name=$name$tk"
    }

    private fun open(secure: Boolean) {
        val req = Request.Builder().url(url(secure)).build()
        ws = Http.tv.newWebSocket(req, object : WebSocketListener() {
            private var opened = false

            override fun onOpen(webSocket: WebSocket, response: Response) {
                opened = true
                // If the phone is not paired yet the TV now shows "Allow / Deny".
                if (token.isNullOrBlank()) listener(TvEvent.AwaitingApproval)
            }

            override fun onMessage(webSocket: WebSocket, text: String) = handle(text)

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!closed.get()) listener(TvEvent.Disconnected(tr("WebSocket закрыт: {0} {1}", code, reason).trim()))
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (closed.get()) return
                if (!opened && secure) {
                    open(secure = false) // 2016 models: plain WS on 8001
                    return
                }
                listener(TvEvent.Disconnected(t.message ?: t.javaClass.simpleName))
            }
        })
    }

    private fun handle(text: String) {
        val msg = runCatching { JSONObject(text) }.getOrNull() ?: return
        when (msg.optString("event")) {
            "ms.channel.connect" -> {
                connected.set(true)
                val tk = msg.optJSONObject("data")?.optString("token")?.ifBlank { null }
                listener(TvEvent.Connected(tk ?: token))
            }
            "ms.channel.unauthorized" -> listener(TvEvent.Denied("ms.channel.unauthorized"))
            "ms.channel.timeOut" -> listener(TvEvent.Denied("ms.channel.timeOut"))
            "ms.remote.imeStart" -> listener(TvEvent.ImeStart(msg.optString("data")))
            "ms.remote.imeEnd" -> listener(TvEvent.ImeEnd)
            "ed.installedApp.get" -> {
                val list = msg.optJSONObject("data")?.optJSONArray("data") ?: JSONArray()
                val apps = (0 until list.length()).mapNotNull { i ->
                    val a = list.optJSONObject(i) ?: return@mapNotNull null
                    TvApp(a.optString("appId"), a.optString("name"), a.optInt("app_type", 2))
                }.filter { it.id.isNotBlank() && it.name.isNotBlank() }
                listener(TvEvent.Apps(apps))
            }
        }
    }

    private fun remote(cmd: String, key: String) {
        val params = JSONObject()
            .put("Cmd", cmd)
            .put("DataOfCmd", key)
            .put("Option", "false")
            .put("TypeOfRemote", "SendRemoteKey")
        ws?.send(JSONObject().put("method", "ms.remote.control").put("params", params).toString())
    }

    override fun sendKey(key: String) = remote("Click", key)
    override fun press(key: String) = remote("Press", key)
    override fun release(key: String) = remote("Release", key)

    override fun updateText(text: String) {
        val b64 = Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val params = JSONObject()
            .put("Cmd", b64)
            .put("DataOfCmd", "base64")
            .put("TypeOfRemote", "SendInputString")
        ws?.send(JSONObject().put("method", "ms.remote.control").put("params", params).toString())
    }

    override fun sendText(text: String) {
        updateText(text)
        val end = JSONObject().put("TypeOfRemote", "SendInputEnd")
        ws?.send(JSONObject().put("method", "ms.remote.control").put("params", end).toString())
    }

    override fun moveCursor(dx: Int, dy: Int) {
        val pos = JSONObject().put("x", dx).put("y", dy).put("Time", System.currentTimeMillis().toString())
        val params = JSONObject().put("Cmd", "Move").put("Position", pos).put("TypeOfRemote", "ProcessMouseDevice")
        ws?.send(JSONObject().put("method", "ms.remote.control").put("params", params).toString())
    }

    override fun leftClick() {
        val params = JSONObject().put("Cmd", "LeftClick").put("TypeOfRemote", "ProcessMouseDevice")
        ws?.send(JSONObject().put("method", "ms.remote.control").put("params", params).toString())
    }

    private fun emit(event: String, data: Any?) {
        val params = JSONObject().put("event", event).put("to", "host")
        if (data != null) params.put("data", data)
        ws?.send(JSONObject().put("method", "ms.channel.emit").put("params", params).toString())
    }

    override fun requestApps() = emit("ed.installedApp.get", null)

    override fun launchApp(app: TvApp) {
        val action = if (app.type == 2) "DEEP_LINK" else "NATIVE_LAUNCH"
        emit("ed.apps.launch", JSONObject().put("appId", app.id).put("action_type", action))
    }

    override fun close() {
        closed.set(true)
        ws?.close(1000, null)
        ws = null
    }
}
