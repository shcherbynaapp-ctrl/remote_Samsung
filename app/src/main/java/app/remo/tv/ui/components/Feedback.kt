package app.remo.tv.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import app.remo.tv.util.Haptic

/** What a key does when pressed. Provided once at the root, so every key stays dumb. */
interface RemoteActions {
    /** Sends a key, plays its haptic and shows the command toast. Returns false if nothing was sent. */
    fun key(key: String, haptic: Haptic = Haptic.TAP, repeat: Boolean = false): Boolean
    fun haptic(h: Haptic)
    fun toast(text: String, code: String? = null)
}

object NoopActions : RemoteActions {
    override fun key(key: String, haptic: Haptic, repeat: Boolean) = false
    override fun haptic(h: Haptic) {}
    override fun toast(text: String, code: String?) {}
}

val LocalActions = staticCompositionLocalOf<RemoteActions> { NoopActions }

/** Phone's Wi‑Fi state, so screens can say "no Wi‑Fi" instead of "TV is off". */
val LocalWifiOn = staticCompositionLocalOf { true }

/** Opens the cast screen from the device header; null hides the button. */
val LocalOpenCast = staticCompositionLocalOf<(() -> Unit)?> { null }
