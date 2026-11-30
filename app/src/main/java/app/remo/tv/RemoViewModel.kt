package app.remo.tv

import app.remo.tv.util.tr

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkRequest
import android.net.NetworkCapabilities
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.remo.tv.data.Protocol
import app.remo.tv.data.Settings
import app.remo.tv.data.TvDevice
import app.remo.tv.net.EncryptedPairing
import app.remo.tv.net.Keys
import app.remo.tv.net.LinkState
import app.remo.tv.net.TvApp
import app.remo.tv.net.TvEvent
import app.remo.tv.ui.components.ToastMsg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { LANGUAGE, ONBOARDING, SCAN, PAIR, REMOTE, TOUCH, NUM, KBD, APPS, IR, SETTINGS, ERROR, CAST, DISCOVER }

enum class ErrorKind { WIFI, NONE, DENIED, LOST }

enum class PinState { ENTER, CHECKING, OK, FAILED }

enum class TouchMode { ARROWS, CURSOR }

val IR_DEVICE get() = TvDevice(id = "ir", name = tr("ИК-пульт"), ip = "", protocol = Protocol.IR)

class RemoViewModel(application: Application) : AndroidViewModel(application) {
    private val remo = application as RemoApp
    val settingsFlow = remo.settings.settings
    val devicesFlow = remo.devices.devices
    val linkFlow = remo.connection.link
    val appsFlow = remo.connection.apps
    val settings: Settings get() = remo.settings.value
    val irAvailable: Boolean get() = remo.ir.available

    private var lastState: LinkState = LinkState.IDLE

    // Navigation: a small back stack, enough for a single-activity remote.
    var stack by mutableStateOf(listOf(initialScreen()))
        private set
    val screen: Screen get() = stack.last()
    var forward by mutableStateOf(true)
        private set

    var errorKind by mutableStateOf(ErrorKind.NONE)
        private set
    var errorDetail by mutableStateOf("")
        private set

    var toast by mutableStateOf<ToastMsg?>(null)
        private set
    var toastVisible by mutableStateOf(false)
        private set
    private var toastJob: Job? = null
    private var toastSeq = 0L

    var scanning by mutableStateOf(false)
        private set
    val found = mutableStateListOf<TvDevice>()
    private var scanJob: Job? = null

    var imeContext by mutableStateOf<String?>(null)
        private set
    var text by mutableStateOf("")
        private set
    private var liveTextJob: Job? = null

    var touchMode by mutableStateOf(TouchMode.ARROWS)

    /** Phone's Wi‑Fi. Without it the TV is unreachable, which is not the same as "TV is off". */
    var wifiOn by mutableStateOf(true)
        private set
    private val connectivity =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifiCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            viewModelScope.launch {
                val was = wifiOn
                wifiOn = true
                val st = linkFlow.value.state
                if (!was && !linkFlow.value.isIr && (st == LinkState.TV_OFF || st == LinkState.RECONNECTING)) {
                    remo.connection.retryNow()
                }
            }
        }

        override fun onLost(network: Network) {
            viewModelScope.launch { wifiOn = isWifiConnected() }
        }
    }
    var muted by mutableStateOf(false)
        private set
    /** Bumped on every IR transmission, drives the LED flash. */
    var irFlash by mutableLongStateOf(0L)
        private set
    var source by mutableStateOf(Keys.TV)
        private set

    var pin by mutableStateOf("")
        private set
    var pinState by mutableStateOf(PinState.ENTER)
        private set
    var pinMessage by mutableStateOf<String?>(null)
        private set
    var approvalStartedAt by mutableStateOf(0L)
        private set

    init {
        wifiOn = isWifiConnected()
        runCatching {
            val req = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
                .build()
            connectivity.registerNetworkCallback(req, wifiCallback)
        }
        if (settings.onboardingDone) {
            val last = remo.devices.get(settings.lastDeviceId)
            when {
                settings.lastDeviceId == IR_DEVICE.id -> remo.connection.connect(IR_DEVICE)
                last != null -> remo.connection.connect(last)
            }
        }
        viewModelScope.launch { linkFlow.collect { onLink(it.state) } }
        viewModelScope.launch {
            remo.connection.events.collect { ev ->
                when (ev) {
                    is TvEvent.ImeStart -> {
                        imeContext = tr("ТВ ждёт текст")
                        if (screen in setOf(Screen.REMOTE, Screen.TOUCH, Screen.NUM, Screen.APPS)) go(Screen.KBD)
                    }
                    TvEvent.ImeEnd -> imeContext = null
                    else -> Unit
                }
            }
        }
    }

    /** Picks the UI language. On first launch continues to onboarding / the remote; from Settings goes back. */
    fun chooseLanguage(code: String, fromSettings: Boolean) {
        app.remo.tv.util.I18n.set(code)
        remo.settings.update { it.copy(language = code) }
        if (fromSettings) back() else reset(initialScreen())
    }

    /** Live preview while the user taps languages on the picker. */
    fun previewLanguage(code: String) { app.remo.tv.util.I18n.set(code) }

    private fun initialScreen(): Screen {
        val s = (getApplication<Application>() as RemoApp).settings.value
        if (s.language == null) return Screen.LANGUAGE
        if (!s.onboardingDone) return Screen.ONBOARDING
        if (s.lastDeviceId == IR_DEVICE.id) return Screen.IR
        return if ((getApplication<Application>() as RemoApp).devices.get(s.lastDeviceId) != null) Screen.REMOTE else Screen.SCAN
    }

    private fun onLink(state: LinkState) {
        val prev = lastState
        lastState = state
        if (state == LinkState.AWAITING_APPROVAL && prev != LinkState.AWAITING_APPROVAL) approvalStartedAt = System.currentTimeMillis()
        if (screen == Screen.PAIR) {
            when (state) {
                LinkState.CONNECTED -> {
                    val name = linkFlow.value.device?.name ?: tr("Телевизор")
                    pinState = PinState.OK
                    viewModelScope.launch {
                        delay(500)
                        reset(Screen.REMOTE)
                        showToast(tr("{0} подключён", name))
                    }
                }
                LinkState.DENIED -> showError(ErrorKind.DENIED, linkFlow.value.detail ?: "ms.channel.unauthorized")
                LinkState.TV_OFF -> showError(ErrorKind.LOST, linkFlow.value.detail ?: "")
                LinkState.NEEDS_PIN -> startPinPage()
                else -> Unit
            }
        }
    }

    // ---- navigation ----
    fun go(s: Screen) {
        if (s == screen) return
        forward = true
        stack = stack + s
        onEnter(s)
    }

    /** Replace the stack, used for the bottom tabs and after pairing. */
    fun reset(s: Screen) {
        forward = true
        stack = listOf(s)
        onEnter(s)
    }

    fun tab(s: Screen) {
        forward = s.ordinal > screen.ordinal
        stack = listOf(s)
        onEnter(s)
    }

    /** Returns false when there is nothing to go back to (activity should finish). */
    fun back(): Boolean {
        if (stack.size <= 1) {
            if (screen in setOf(Screen.TOUCH, Screen.NUM, Screen.APPS, Screen.KBD)) { tab(Screen.REMOTE); return true }
            return false
        }
        forward = false
        stack = stack.dropLast(1)
        return true
    }

    private fun onEnter(s: Screen) {
        when (s) {
            Screen.SCAN -> scan()
            Screen.APPS -> if (appsFlow.value.isEmpty()) remo.connection.requestApps()
            else -> Unit
        }
    }

    // ---- onboarding ----
    fun finishOnboarding() {
        remo.settings.update { it.copy(onboardingDone = true) }
        reset(Screen.SCAN)
    }

    // ---- discovery ----
    fun isWifiConnected(): Boolean {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return cm.allNetworks.any { n ->
            val caps = cm.getNetworkCapabilities(n) ?: return@any false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }
    }

    override fun onCleared() {
        runCatching { connectivity.unregisterNetworkCallback(wifiCallback) }
        super.onCleared()
    }

    fun scan() {
        if (!isWifiConnected()) {
            found.clear()
            showError(ErrorKind.WIFI, tr("NetworkCapabilities: TRANSPORT_WIFI отсутствует"))
            return
        }
        scanJob?.cancel()
        found.clear()
        scanning = true
        scanJob = viewModelScope.launch {
            val saved = devicesFlow.value.filter { it.protocol != Protocol.IR }.map { it.ip }
            remo.discovery.scan(timeoutMs = 6000, extraIps = saved) { d ->
                viewModelScope.launch { addFound(d) }
            }
            delay(1500) // let late probes land
            scanning = false
            if (found.isEmpty() && screen == Screen.SCAN) {
                showError(ErrorKind.NONE, tr("SSDP M-SEARCH: 0 ответов за 8 с"))
            }
        }
    }

    private fun addFound(d: TvDevice) {
        val saved = devicesFlow.value.firstOrNull { it.id == d.id || it.ip == d.ip }
        val merged = if (saved != null) {
            d.copy(
                id = saved.id, name = saved.name, token = saved.token, mac = d.mac ?: saved.mac,
                sessionId = saved.sessionId, sessionKey = saved.sessionKey, lastUsed = saved.lastUsed,
                // a probe that only saw 55000 must not downgrade a known Tizen
                protocol = if (saved.protocol == Protocol.TIZEN) Protocol.TIZEN else d.protocol,
            )
        } else d
        if (found.any { it.id == merged.id || it.ip == merged.ip }) return
        val lastId = settings.lastDeviceId
        if (merged.id == lastId) found.add(0, merged) else found.add(merged)
    }

    fun isRecent(d: TvDevice) = d.id == settings.lastDeviceId

    fun addManualIp(ip: String) {
        val clean = ip.trim()
        if (!Regex("^\\d{1,3}(\\.\\d{1,3}){3}$").matches(clean)) { showToast(tr("Неверный IP-адрес")); return }
        viewModelScope.launch {
            showToast(tr("Проверяем {0}…", clean))
            val d = remo.discovery.probe(clean)
            if (d == null) {
                showError(ErrorKind.NONE, tr("Нет ответа от {0} на портах 8001, 8002, 55000", clean))
            } else {
                addFound(d)
                pick(found.firstOrNull { it.ip == clean } ?: d)
            }
        }
    }

    fun pick(d: TvDevice) {
        scanJob?.cancel(); scanning = false
        pin = ""; pinState = PinState.ENTER; pinMessage = null
        approvalStartedAt = System.currentTimeMillis()
        remo.connection.connect(d)
        if (d.isPaired && d.protocol != Protocol.ENCRYPTED) reset(Screen.REMOTE) else go(Screen.PAIR)
    }

    fun useIr() {
        remo.connection.connect(IR_DEVICE)
        reset(Screen.IR)
    }

    fun forget(d: TvDevice) {
        remo.devices.remove(d.id)
        if (linkFlow.value.device?.id == d.id) remo.connection.disconnect()
        showToast(tr("{0} удалён", d.name))
    }

    // ---- pairing ----
    fun resendPairing() {
        approvalStartedAt = System.currentTimeMillis()
        remo.connection.retryNow()
        showToast(tr("Запрос отправлен на ТВ"))
    }

    private fun startPinPage() {
        pin = ""; pinState = PinState.ENTER; pinMessage = null
        val ip = linkFlow.value.device?.ip ?: return
        viewModelScope.launch(Dispatchers.IO) { EncryptedPairing(ip).showPin() }
    }

    fun pinDigit(d: String) {
        if (pinState == PinState.CHECKING || pinState == PinState.OK) return
        pinState = PinState.ENTER; pinMessage = null
        pin = when (d) {
            "del" -> pin.dropLast(1)
            else -> (pin + d).take(4)
        }
        if (pin.length == 4) submitPin()
    }

    fun pastePin(clip: String?) {
        val digits = clip?.filter { it.isDigit() }?.take(4).orEmpty()
        if (digits.isEmpty()) { showToast(tr("В буфере нет цифр")); return }
        pin = digits
        if (pin.length == 4) submitPin() else showToast(tr("Вставлено из буфера"))
    }

    private fun submitPin() {
        val ip = linkFlow.value.device?.ip ?: return
        pinState = PinState.CHECKING
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { EncryptedPairing(ip).pair(pin) } }
            val e = result.exceptionOrNull()
            pinState = PinState.FAILED
            pinMessage = e?.message ?: tr("Не удалось проверить PIN")
            withContext(Dispatchers.IO) { EncryptedPairing(ip).hidePin() }
        }
    }

    // ---- errors ----
    fun showError(kind: ErrorKind, detail: String) {
        errorKind = kind
        errorDetail = detail
        if (screen == Screen.ERROR) {
            stack = stack.dropLast(1) + Screen.ERROR
        } else go(Screen.ERROR)
    }

    // ---- keys ----
    /** Sends a key. Returns true if it left the phone. */
    fun sendKey(key: String, repeat: Boolean): Boolean {
        val l = linkFlow.value
        val ok = remo.connection.send(key)
        if (ok && l.isIr) irFlash++
        if (repeat) return ok
        if (!ok) {
            when {
                l.isIr && !irAvailable -> showToast(tr("Нет ИК-передатчика"))
                l.isIr -> showToast(tr("Нет ИК-кода"), key)
                l.device == null -> showToast(tr("ТВ не выбран"))
                !wifiOn -> showToast(tr("Wi‑Fi на телефоне выключен"))
                l.state == LinkState.TV_OFF && key == Keys.POWER -> showToast(tr("Нужен Wi‑Fi MAC для включения"))
                l.state == LinkState.TV_OFF -> showToast(tr("ТВ выключен"))
                else -> showToast(tr("Нет связи с ТВ"))
            }
            return false
        }
        val code = if (l.isIr) "IR $key" else key
        when (key) {
            Keys.MUTE -> { muted = !muted; showToast(if (muted) tr("Звук выключен") else tr("Звук включён"), code) }
            Keys.POWER -> showToast(if (l.state == LinkState.CONNECTED || l.isIr) tr("Питание") else tr("Сигнал Wake-on-LAN отправлен"), code)
            else -> showToast(Keys.label(key), code)
        }
        return true
    }

    fun retryNow() = remo.connection.retryNow()

    val cursorAvailable: Boolean get() = remo.connection.supportsCursor
    fun moveCursor(dx: Int, dy: Int) = remo.connection.moveCursor(dx, dy)
    fun leftClick(): Boolean {
        val ok = remo.connection.leftClick()
        if (!ok) showToast(tr("Нет связи с ТВ"))
        return ok
    }

    val liveText: Boolean get() = remo.connection.supportsLiveText

    /** On Tizen the text is mirrored to the TV while typing; "Отправить" then confirms it. */
    fun changeText(t: String) {
        text = t
        if (!remo.connection.supportsLiveText) return
        liveTextJob?.cancel()
        liveTextJob = viewModelScope.launch {
            delay(120)
            remo.connection.updateText(t)
        }
    }

    fun sendText(): Boolean {
        val t = text.trim()
        if (t.isEmpty()) return false
        liveTextJob?.cancel()
        val ok = remo.connection.sendText(t)
        if (ok) {
            remo.settings.update { s -> s.copy(recentTexts = (listOf(t) + s.recentTexts.filterNot { it == t }).take(5)) }
            showToast(tr("Отправлено на ТВ"), "SendInputString")
        } else showToast(tr("Нет связи с ТВ"))
        return ok
    }

    fun launchApp(app: TvApp) {
        if (remo.connection.launchApp(app)) showToast(tr("Запуск: {0}", app.name)) else showToast(tr("Нет связи с ТВ"))
    }

    fun togglePin(app: TvApp) {
        remo.settings.update { s ->
            val p = if (app.id in s.pinnedApps) s.pinnedApps - app.id else s.pinnedApps + app.id
            s.copy(pinnedApps = p)
        }
        showToast(if (app.id in settings.pinnedApps) tr("Закреплено: {0}", app.name) else tr("Откреплено: {0}", app.name))
    }

    fun selectSource(key: String) {
        if (sendKey(key, repeat = false)) {
            source = key
            showToast(tr("Источник переключён"), key)
        }
    }

    fun updateSettings(block: (Settings) -> Settings) = remo.settings.update(block)

    fun dismissTip(id: String) = remo.settings.update { it.copy(dismissedTips = it.dismissedTips + id) }

    fun setCursorSpeed(v: Float) = remo.settings.update { it.copy(cursorSpeed = v.coerceIn(0.4f, 3f)) }

    fun showToast(text: String, code: String? = null) {
        toast = ToastMsg(text, code, ++toastSeq)
        toastVisible = true
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(1100)
            toastVisible = false
        }
    }
}
