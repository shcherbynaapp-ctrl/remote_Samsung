package app.remo.tv.net

/** Something the TV told us. Delivered on a background thread. */
sealed interface TvEvent {
    /** The socket is open and the TV is showing its "Allow" prompt. */
    data object AwaitingApproval : TvEvent
    data class Connected(val token: String? = null) : TvEvent
    data class Denied(val reason: String) : TvEvent
    data class Disconnected(val reason: String) : TvEvent
    /** A text field got focus on the TV (Tizen only). */
    data class ImeStart(val text: String) : TvEvent
    data object ImeEnd : TvEvent
    data class Apps(val apps: List<TvApp>) : TvEvent
}

data class TvApp(val id: String, val name: String, val type: Int)

/** One connection to one TV. [connect] may be called once; create a new client to reconnect. */
interface TvClient {
    val supportsApps: Boolean get() = false
    val supportsHold: Boolean get() = false
    /** Text shows up on the TV while typing (Tizen). Otherwise it is sent once. */
    val supportsLiveText: Boolean get() = false
    /** Mouse pointer on the TV (Tizen browser and apps that show a cursor). */
    val supportsCursor: Boolean get() = false

    fun connect(listener: (TvEvent) -> Unit)
    fun sendKey(key: String)
    fun press(key: String) = sendKey(key)
    fun release(key: String) {}
    fun sendText(text: String)
    /** Replaces the text in the TV's focused field without closing its keyboard. */
    fun updateText(text: String) {}
    fun moveCursor(dx: Int, dy: Int) {}
    fun leftClick() {}
    fun requestApps() {}
    fun launchApp(app: TvApp) {}
    fun close()
}
