package app.remo.tv.net

import app.remo.tv.util.tr

import app.remo.tv.data.DeviceStore
import app.remo.tv.data.Protocol
import app.remo.tv.data.SettingsStore
import app.remo.tv.data.TvDevice
import app.remo.tv.ir.IrRemote
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LinkState {
    IDLE,
    CONNECTING,
    /** TV shows "Allow / Deny"; waiting for the user to press Allow with the TV remote. */
    AWAITING_APPROVAL,
    CONNECTED,
    /** Lost the link; retrying in the background, the remote stays on screen. */
    RECONNECTING,
    /** Retries exhausted: the TV is asleep or off. Power wakes it via Wake-on-LAN. */
    TV_OFF,
    DENIED,
    /** H/J series that refuse the open protocol: a PIN from the TV screen is needed. */
    NEEDS_PIN,
}

data class Link(
    val device: TvDevice? = null,
    val state: LinkState = LinkState.IDLE,
    val attempt: Int = 0,
    val detail: String? = null,
) {
    val isIr get() = device?.protocol == Protocol.IR
}

/** Keeps exactly one live connection, reconnects quietly, and routes keys to Wi‑Fi or IR. */
class ConnectionManager(
    private val devices: DeviceStore,
    private val settings: SettingsStore,
    private val ir: IrRemote,
    private val remoteId: String,
) {
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val _link = MutableStateFlow(Link())
    val link: StateFlow<Link> = _link.asStateFlow()

    private val _events = MutableSharedFlow<TvEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<TvEvent> = _events.asSharedFlow()

    private val _apps = MutableStateFlow<List<TvApp>>(emptyList())
    val apps: StateFlow<List<TvApp>> = _apps.asStateFlow()

    private var client: TvClient? = null
    private var generation = 0
    private var retryJob: Job? = null
    private var everConnected = false

    val supportsApps get() = client?.supportsApps == true && _link.value.state == LinkState.CONNECTED

    @Synchronized
    fun connect(device: TvDevice) {
        retryJob?.cancel()
        everConnected = false
        _apps.value = emptyList()
        settings.update { it.copy(lastDeviceId = device.id) }
        if (device.protocol == Protocol.IR) {
            closeClient()
            _link.value = Link(device, LinkState.CONNECTED)
            return
        }
        _link.value = Link(device, LinkState.CONNECTING)
        open(device)
    }

    @Synchronized
    private fun open(device: TvDevice) {
        closeClient()
        val gen = ++generation
        if (device.protocol == Protocol.ENCRYPTED && device.sessionKey == null) {
            // Many 2014 H-series sets still accept the open 55000 protocol. Try that first.
            scope.launch {
                if (LegacyClient.isOpen(device.ip)) {
                    start(gen, device, LegacyClient(device.ip, remoteId))
                } else if (gen == generation) {
                    _link.update { it.copy(state = LinkState.NEEDS_PIN, detail = tr("Порт 55000 закрыт, нужен PIN")) }
                }
            }
            return
        }
        val c: TvClient = when (device.protocol) {
            Protocol.TIZEN -> TizenClient(device.ip, device.token)
            else -> LegacyClient(device.ip, remoteId)
        }
        start(gen, device, c)
    }

    @Synchronized
    private fun start(gen: Int, device: TvDevice, c: TvClient) {
        if (gen != generation) return
        client = c
        c.connect { ev -> onEvent(gen, ev) }
    }

    private fun onEvent(gen: Int, ev: TvEvent) {
        if (gen != generation) return
        val current = _link.value.device ?: return
        when (ev) {
            TvEvent.AwaitingApproval -> _link.update { it.copy(state = LinkState.AWAITING_APPROVAL) }
            is TvEvent.Connected -> {
                everConnected = true
                val saved = current.copy(
                    token = ev.token ?: current.token,
                    lastUsed = System.currentTimeMillis(),
                )
                devices.upsert(saved)
                _link.value = Link(saved, LinkState.CONNECTED)
                if (client?.supportsApps == true) client?.requestApps()
            }
            is TvEvent.Denied -> _link.update { it.copy(state = LinkState.DENIED, detail = ev.reason) }
            is TvEvent.Disconnected -> scheduleRetry(gen, ev.reason)
            is TvEvent.Apps -> _apps.value = ev.apps
            else -> Unit
        }
        _events.tryEmit(ev)
    }

    private fun scheduleRetry(gen: Int, reason: String) {
        val l = _link.value
        if (l.state == LinkState.DENIED || l.device == null) return
        val attempt = l.attempt + 1
        if (attempt > MAX_ATTEMPTS) {
            _link.value = l.copy(state = LinkState.TV_OFF, detail = reason)
            return
        }
        _link.value = l.copy(state = LinkState.RECONNECTING, attempt = attempt, detail = reason)
        retryJob?.cancel()
        retryJob = scope.launch {
            delay(if (attempt == 1) 1000L else 4000L)
            if (gen == generation) _link.value.device?.let { open(it) }
        }
    }

    /** Immediately retries (the "Сейчас" button on the banner). */
    fun retryNow() {
        val d = _link.value.device ?: return
        retryJob?.cancel()
        _link.update { it.copy(state = LinkState.CONNECTING, attempt = 0) }
        open(d)
    }

    fun disconnect() {
        retryJob?.cancel()
        closeClient()
        _link.value = Link()
    }

    @Synchronized
    private fun closeClient() {
        generation++
        client?.close()
        client = null
    }

    /** Returns false when the key could not be sent (no link, or no IR code). */
    fun send(key: String): Boolean {
        val l = _link.value
        if (l.isIr) return ir.send(key, settings.value.irCodeSet)
        if (key == Keys.POWER && l.state != LinkState.CONNECTED) return wake()
        if (l.state != LinkState.CONNECTED) return false
        client?.sendKey(key) ?: return false
        return true
    }

    fun press(key: String): Boolean {
        val l = _link.value
        if (l.isIr) return ir.send(key, settings.value.irCodeSet)
        if (l.state != LinkState.CONNECTED) return false
        val c = client ?: return false
        if (c.supportsHold) c.press(key) else c.sendKey(key)
        return true
    }

    fun release(key: String) {
        if (_link.value.state == LinkState.CONNECTED) client?.release(key)
    }

    fun sendText(text: String): Boolean {
        if (_link.value.state != LinkState.CONNECTED || _link.value.isIr) return false
        client?.sendText(text) ?: return false
        return true
    }

    private val wifiLink get() = _link.value.state == LinkState.CONNECTED && !_link.value.isIr

    val supportsLiveText get() = wifiLink && client?.supportsLiveText == true
    val supportsCursor get() = wifiLink && client?.supportsCursor == true

    fun updateText(text: String) { if (supportsLiveText) client?.updateText(text) }

    fun moveCursor(dx: Int, dy: Int): Boolean {
        if (!supportsCursor) return false
        client?.moveCursor(dx, dy)
        return true
    }

    fun leftClick(): Boolean {
        if (!supportsCursor) return false
        client?.leftClick()
        return true
    }

    fun requestApps() = client?.requestApps()

    fun launchApp(app: TvApp): Boolean {
        if (!supportsApps) return false
        client?.launchApp(app)
        return true
    }

    /** Wake-on-LAN, then keep trying to connect for about 20 s. */
    fun wake(): Boolean {
        val d = _link.value.device ?: return false
        val mac = d.mac
        if (mac == null || !settings.value.wakeOnLan) {
            retryNow()
            return false
        }
        scope.launch {
            WakeOnLan.send(mac, d.ip)
            _link.update { it.copy(state = LinkState.RECONNECTING, attempt = 0, detail = "Wake-on-LAN") }
            delay(3000)
            open(d)
        }
        return true
    }

    /** Stores the keys of a finished H/J PIN pairing. */
    fun saveEncryptedSession(sessionId: String, key: String) {
        val d = _link.value.device ?: return
        val saved = d.copy(sessionId = sessionId, sessionKey = key, lastUsed = System.currentTimeMillis())
        devices.upsert(saved)
        connect(saved)
    }

    companion object {
        const val MAX_ATTEMPTS = 5
    }
}
