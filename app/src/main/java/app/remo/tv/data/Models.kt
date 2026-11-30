package app.remo.tv.data

/** How the phone talks to a TV. Each mode is labelled honestly in the UI. */
enum class Protocol(val badge: String) {
    /** Tizen 2016+: WebSocket on 8001 / 8002 (TLS), pairing via "Allow" on the TV, token. */
    TIZEN("Tizen"),

    /** Smart TV C–F series 2010–2013: binary TCP protocol on port 55000, "Allow" on the TV. */
    LEGACY("Legacy"),

    /** H / J series 2014–2015: encrypted pairing with a PIN shown on the TV. */
    ENCRYPTED("Legacy · PIN"),

    /** Phone's infrared blaster, Samsung32 codes. */
    IR("ИК");

    val label: String get() = app.remo.tv.util.tr(badge)
}

data class TvDevice(
    val id: String,
    val name: String,
    val model: String = "",
    val year: Int? = null,
    val ip: String,
    val mac: String? = null,
    val protocol: Protocol,
    val token: String? = null,
    /** Session id + AES key for the encrypted (H/J) protocol, hex. */
    val sessionId: String? = null,
    val sessionKey: String? = null,
    val lastUsed: Long = 0L,
) {
    val subtitle: String
        get() = listOfNotNull(model.ifBlank { null }, year?.toString(), ip.ifBlank { null }).joinToString(" · ")

    val isPaired: Boolean
        get() = when (protocol) {
            Protocol.TIZEN -> token != null
            Protocol.ENCRYPTED -> sessionKey != null
            else -> lastUsed > 0
        }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class HapticLevel { OFF, LIGHT, STRONG }

enum class IrCodeSet(private val titleRu: String) {
    SAMSUNG32("Samsung32 · E0E0"),
    SAMSUNG32_REPEAT("Samsung32 · E0E0, повтор ×2"),
    ;

    val title: String get() = app.remo.tv.util.tr(titleRu)
}

data class Settings(
    val onboardingDone: Boolean = false,
    /** UI language code; null until the user picks one on first launch. */
    val language: String? = null,
    val theme: ThemeMode = ThemeMode.DARK,
    val bigButtons: Boolean = false,
    val leftHanded: Boolean = false,
    val haptics: HapticLevel = HapticLevel.LIGHT,
    val clickSound: Boolean = false,
    val volumeKeys: Boolean = true,
    val keepAwake: Boolean = true,
    val notificationRemote: Boolean = false,
    val wakeOnLan: Boolean = true,
    val irCodeSet: IrCodeSet = IrCodeSet.SAMSUNG32,
    val lastDeviceId: String? = null,
    val pinnedApps: Set<String> = emptySet(),
    val recentTexts: List<String> = emptyList(),
    /** Cursor sensitivity multiplier for the touchpad, 0.4–3.0. */
    val cursorSpeed: Float = 1.2f,
    val tipsEnabled: Boolean = true,
    val dismissedTips: Set<String> = emptySet(),
)
